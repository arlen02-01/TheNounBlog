package com.arlen.api_user.blog;

import com.arlen.api_user.blog.dto.block.DesignBlockDto;
import com.arlen.api_user.blog.dto.request.*;
import com.arlen.api_user.blog.dto.response.*;
import com.arlen.api_user.statistics.ViewService;
import com.arlen.persistence.entity.*;
import com.arlen.persistence.enums.BlogVisibility;
import com.arlen.persistence.enums.BlogLifecycleStatus;
import com.arlen.persistence.enums.DesignBlockActionType;
import com.arlen.persistence.enums.DesignDocumentType;
import com.arlen.persistence.repository.*;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.design.DesignErrorCode;
import com.arlen.weberror.auth.AuthErrorCode;
import com.arlen.weberror.blog.BlogErrorCode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BlogService {
    public final BlogRepository blogRepository;
    public final UserRepository userRepository;
    public final BlogSettingsRepository blogSettingsRepository;
    public final DesignDocumentRepository designDocumentRepository;
    public final DesignDraftRepository designDraftRepository;
    public final DesignBlockRepository designBlockRepository;
    public final MediaAssetRepository mediaAssetRepository;
    public final DesignReleaseRepository designReleaseRepository;
    public final DesignReleaseDocumentRepository designReleaseDocumentRepository;
    public final BlogPublicationRepository blogPublicationRepository;

    private final JsonMapper jsonMapper;

    @Value("${app.blog.public-domain}")
    private String publicDomain;

    @Transactional
    public BlogCreateResponse createBlog(BlogCreateRequest req, Long userId) {
        userRepository.findByIdForUpdate(userId)
                .filter(account -> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));

        Long blogCount = blogRepository.countByOwnerUserIdAndDeletedAtIsNull(userId);
        if(blogCount>=3){ //블로그 갯수 제한 확인
            throw new ApiException(BlogErrorCode.BLOG_LIMIT_REACHED);
        }

        Blog blog = new Blog();
        blog.setOwnerUserId(userId);
        if(!blogRepository.existsBySubdomain(req.subdomain())){
            blog.setSubdomain(req.subdomain());
        }else{
            throw new ApiException(BlogErrorCode.DUPLICATE_SUBDOMAIN);
        }
        blog.setName(req.name());
        if(req.description() != null){
            blog.setDescription(req.description());
        }
        blog.setVisibility(req.visibility());

        Long blogId;
        try{
            blogId = blogRepository.save(blog).getBlogId();
        }catch (DataIntegrityViolationException e){//동시 생성 등으로 DB의 서브도메인 고유 제약에 걸리면 DUPLICATE_SUBDOMAIN을 반환한다.
            if(isSubdomainUniqueViolation(e)){
                throw new ApiException(BlogErrorCode.DUPLICATE_SUBDOMAIN);
            }
            throw e;
        }

        //--blog settings--
        createBlogSettings(blogId);
        //--degin documents--
        Long designDocumentId = createHomeDocument(blogId);
        //--degin drafts--
        createDesignDraft(designDocumentId);

        return new BlogCreateResponse(blogId, designDocumentId);
    }
    private void createBlogSettings(Long blogId){
        BlogSettings settings = new BlogSettings();
        settings.setBlogId(blogId);
        blogSettingsRepository.save(settings);
    }
    private Long createHomeDocument(Long blogId){
        DesignDocument designDocument = new DesignDocument();
        designDocument.setBlogId(blogId);
        designDocument.setDocumentType(DesignDocumentType.PAGE);
        designDocument.setTitle("홈");
        designDocument.setIsHome(true);
        return designDocumentRepository.save(designDocument).getDesignDocumentId();
    }

    private void createDesignDraft(Long designDocumentId){
        DesignDraft designDraft = new DesignDraft();
        designDraft.setDesignDocumentId(designDocumentId);
        designDraftRepository.save(designDraft);
    }

    private boolean isSubdomainUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "blogs_subdomain_key".equals(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }

    public BlogListResponse getBlogList(Long userId) {
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account -> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow( () -> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));

        List<BlogInfo> blogInfoList = blogRepository.findBlogWithHomeDocumentIdByOwnerUserId(userId)
                .stream()
                .map(blogWithHomeDocumentId->new BlogInfo(
                        blogWithHomeDocumentId.getBlogId(),
                        blogWithHomeDocumentId.getName(),
                        blogWithHomeDocumentId.getSubdomain(),
                        blogWithHomeDocumentId.getVisibility(),
                        blogWithHomeDocumentId.getHomeDocumentId()
                )).toList();
        int blogCount = blogInfoList.size();

        return new BlogListResponse(
                blogInfoList,
                3,
                blogCount,
                Math.max(0,3-blogCount)
        );

    }

    public DesignDraftResponse getDraft(Long blogId, Long designDocumentId, Long userId) {
        //--검증--
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account -> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()->new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        if(!Objects.equals(blog.getOwnerUserId(), userId)){//다른 사람 소유의 블로그인 경우
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        designDocumentRepository.findByDesignDocumentIdAndBlogIdAndDeletedAtIsNull(designDocumentId, blogId)
                .orElseThrow(()-> new ApiException(DesignErrorCode.DOCUMENT_NOT_FOUND));

        DesignDraft designDraft = designDraftRepository.findDesignDraftByDesignDocumentId(designDocumentId)
                .orElseThrow(()->new ApiException(DesignErrorCode.DRAFT_NOT_FOUND));

        //--로직--
        Map<String,Object> canvas = designDraft.getCanvasPropsJson();
        List<com.arlen.persistence.entity.DesignBlock> blocks = designBlockRepository
                .findAllByDesignDraftId(designDraft.getDesignDraftId());

        Map<Long,String> blockKeysById = blocks.stream()
                .collect(Collectors.toMap(
                        com.arlen.persistence.entity.DesignBlock::getDesignBlockId,
                        com.arlen.persistence.entity.DesignBlock::getBlockKey
                ));

        List<DesignBlockDto> blockResponses = blocks.stream()
                .map(block -> toBlockResponse(block,blockKeysById))
                .toList();

        return new DesignDraftResponse(
                designDocumentId,
                designDraft.getDraftVersion(),
                designDraft.getSchemaVersion(),
                canvas,
                blockResponses
        );

    }

    private DesignBlockDto toBlockResponse(
            DesignBlock block,
            Map<Long,String> blockKeysById
    ){
        Long parentBlockId = block.getParentBlockId();
        String parentKey = parentBlockId == null?
                null :  blockKeysById.get(parentBlockId);
        BlockLayoutResponse layout = new BlockLayoutResponse(
                block.getPosX(),
                block.getPosY(),
                block.getWidthPx(),
                block.getHeightPx(),
                block.getZIndex(),
                block.getSortOrder()
        );

        BlockActionResponse action = block.getActionType() == null
                ? null
                : new BlockActionResponse(
                        block.getActionType(),
                        block.getTargetDocumentId(),
                        block.getExternalUrl()
                );

        return new DesignBlockDto(
                block.getBlockKey(),
                parentKey,
                block.getBlockType(),
                layout,
                block.getPropsJson() == null? Map.of() : block.getPropsJson(),
                block.getMediaAssetId(),
                action
        );
    }

    @Transactional
    public DesignDraftSaveResponse saveDraft(
            Long blogId,
            Long designDocumentId,
            Long userId,
            DesignDraftSaveRequest req
    ) {
        //--검증--
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account -> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        if(!Objects.equals(blog.getOwnerUserId(), userId)){//다른 사람 소유의 블로그인 경우
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        DesignDocument designDocument =
                designDocumentRepository.findByDesignDocumentIdAndBlogIdAndDeletedAtIsNull(designDocumentId, blogId)
                        .orElseThrow(() -> new ApiException(DesignErrorCode.DOCUMENT_NOT_FOUND));

        DesignDraft designDraft = designDraftRepository.findDesignDraftByDesignDocumentId(designDocumentId)
                .orElseThrow(()->new ApiException(DesignErrorCode.DRAFT_NOT_FOUND));

        //블록 검증
        Map<String, DesignBlockDto> blocksByKey = new HashMap<>();

        for (DesignBlockDto block : req.blocks()) {
            if (blocksByKey.putIfAbsent(block.key(), block) != null) {
                throw new ApiException(DesignErrorCode.DUPLICATE_BLOCK_KEY);
            }
        }
        for (DesignBlockDto block : req.blocks()) {
            String parentKey = block.parentKey();
            if (parentKey != null && !blocksByKey.containsKey(parentKey)) {
                throw new ApiException(DesignErrorCode.INVALID_BLOCK_PARENT);
            }
        }

        validateBlockCycles(blocksByKey);

        //버전 검사. 현재는 SchemaVersion 1 고정. 이는 추후 변경 가능.
        if (!Integer.valueOf(1).equals(req.schemaVersion())) {
            throw new ApiException(DesignErrorCode.UNSUPPORTED_SCHEMA_VERSION);
        }

        //mediaAsset이 현재 블로그에 속한것이 맞는지 검증
        validateMediaReferences(blogId, req.blocks());

        //block.action.targetDocumentId가 유효한지 검사.
        validateActionDocumentReferences(blogId, req.blocks());

        //externalUrl 검증
        validateExternalUrls(req.blocks());

        //prop검사.   추후 개발필요. 검증 안되고 있음.
        validateBlockProps(req.blocks());

        //--로직--
        Long draftId = designDraft.getDesignDraftId();
        Instant updatedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        int updatedRows = designDraftRepository
                .updateDraftIfVersionMatches(
                        draftId,
                        req.baseVersion(),
                        req.canvas(),
                        updatedAt);

        if (updatedRows == 0) {
            throw new ApiException(DesignErrorCode.DRAFT_VERSION_CONFLICT);
        }

        saveDraftBlocks(draftId, req.blocks());

        return new DesignDraftSaveResponse(
                designDocumentId,
                req.baseVersion()+1,
                updatedAt
        );
    }

    @Transactional
    public DesignPublishResponse publishDesign(Long blogId, Long userId, DesignPublishedRequest req){
        //--사용자 검증--
        userRepository.findByIdForUpdate(userId)
                .filter(account -> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //--블로그 검증--
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //사용자와 블로그 개설자 일치 확인
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        //--홈이 1개인지 검증--
        List<DesignDocument> designDocumentList = designDocumentRepository.findAllByBlogIdAndDeletedAtIsNull(blogId);

        long homePageCount = designDocumentList.stream()
                .filter(document -> Boolean.TRUE.equals(document.getIsHome()))
                .filter(document-> document.getDocumentType() == DesignDocumentType.PAGE)
                .count();

        if(homePageCount != 1){
            throw new ApiException(DesignErrorCode.INVALID_PUBLISH_HOME);
        }

        //--누락 작업본 검증--
        List<Long> documentIds = designDocumentList.stream()
                .map(DesignDocument::getDesignDocumentId)
                .toList();

        Map<Long, DesignDraft> draftsByDocumentId = new HashMap<>();
        Map<Long, List<DesignBlock>> blocksByDraftId = new HashMap<>();

        for(var row : designDraftRepository.findAllWithBlocksByDocumentIds(documentIds)){
            DesignDraft draft = row.getDesignDraft();
            draftsByDocumentId.putIfAbsent(draft.getDesignDocumentId(), draft);

            DesignBlock block = row.getDesignBlock();
            if(block != null){
                blocksByDraftId
                        .computeIfAbsent(draft.getDesignDraftId(), id-> new ArrayList<>())
                        .add(block);
            }
        }

        if(draftsByDocumentId.size() != documentIds.size()){
            throw new ApiException(DesignErrorCode.PUBLISH_DRAFT_MISSING);
        }

        //로직 저장을 위해 필요한 block들 매핑
        List<DesignReleaseDocument> snapshots = new ArrayList<>();
        List<DesignBlockDto> allBlockDtos = new ArrayList<>();

        for(DesignDocument document : designDocumentList){
            DesignDraft designDraft = draftsByDocumentId.get(document.getDesignDocumentId());

            List<DesignBlock> blocks = blocksByDraftId.getOrDefault(
                    designDraft.getDesignDraftId(), List.of()
            );

            DesignReleaseDocument snapshot = new DesignReleaseDocument();
            snapshot.setDesignDocumentId(document.getDesignDocumentId());
            snapshot.setDocumentType(document.getDocumentType());
            snapshot.setRouteSlug(document.getSlug());
            snapshot.setIsHome(document.getIsHome());
            snapshot.setSchemaVersion(designDraft.getSchemaVersion());
            snapshot.setCanvasJson(
                    designDraft.getCanvasPropsJson() == null
                        ? Map.of()
                        :designDraft.getCanvasPropsJson()
            );

            Map<Long,String> blockKeysById = blocks.stream()
                            .collect(Collectors.toMap(
                                    DesignBlock::getDesignBlockId,
                                    DesignBlock::getBlockKey
                            ));
            List<DesignBlockDto> blockDtos = blocks.stream()
                    .map(block -> toBlockResponse(block, blockKeysById))
                    .toList();

            Map<String, DesignBlockDto> blocksByKey = blockDtos.stream()
                            .collect(Collectors.toMap(DesignBlockDto::key, block -> block));

            validateBlockCycles(blocksByKey);
            allBlockDtos.addAll(blockDtos);

            snapshot.setBlockJson(jsonMapper.convertValue(
                    blockDtos,
                    new TypeReference<List<Map<String, Object>>>() {}
            ));
            snapshots.add(snapshot);
        }//end for

        //위에서 만든 스넵샷 저장
        validateMediaReferences(blogId, allBlockDtos);
        validateActionDocumentReferences(blogId, allBlockDtos);

        Integer nextReleaseNumber = designReleaseRepository
                .findMaxReleaseNumberByBlogId(blogId)
                .orElse(0)+1;
        DesignRelease designRelease = new DesignRelease();
        designRelease.setBlogId(blogId);
        designRelease.setReleaseNumber(nextReleaseNumber);
        designRelease.setReleaseNote(req.releaseNote());

        DesignRelease savedRelease = designReleaseRepository.save(designRelease);
        Long savedReleaseId = savedRelease.getDesignReleaseId();

        for(DesignReleaseDocument snapshot : snapshots){
            snapshot.setDesignReleaseId(savedReleaseId);
        }
        designReleaseDocumentRepository.saveAll(snapshots);

        //publication 발행
        BlogPublication blogPublication = blogPublicationRepository.findById(blogId)
                .orElseGet(() -> {
                    BlogPublication newBlogPublication = new BlogPublication();
                    newBlogPublication.setBlogId(blogId);
                    return newBlogPublication;
                });

        blogPublication.setCurrentReleaseId(savedReleaseId);
        blogPublicationRepository.save(blogPublication);

        String publicUrl = "https://" + blog.getSubdomain()+"."+ publicDomain;
        return new DesignPublishResponse(
                savedReleaseId,
                savedRelease.getReleaseNumber(),
                savedRelease.getPublishedAt(),
                blog.getSubdomain()

        );
    }

    public PublicPageResponse getPublicPage(String subdomain, String slug){
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus() == BlogLifecycleStatus.ACTIVE)
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        BlogPublication publication = blogPublicationRepository.findById(blog.getBlogId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignRelease release = designReleaseRepository.findById(publication.getCurrentReleaseId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignReleaseDocument snapshot;
        if(slug.equals("home")){
            snapshot = designReleaseDocumentRepository
                    .findByDesignReleaseIdAndDocumentTypeAndIsHomeTrue(
                            release.getDesignReleaseId(), DesignDocumentType.PAGE)
                    .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));
        }else{
            snapshot = designReleaseDocumentRepository
                    .findByDesignReleaseIdAndDocumentTypeAndIsHomeFalseAndRouteSlug(
                            release.getDesignReleaseId(), DesignDocumentType.PAGE, slug)
                    .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));
        }

        return new PublicPageResponse(
                blog.getBlogId(),
                blog.getSubdomain(),
                release.getReleaseNumber(),
                snapshot.getDesignDocumentId(),
                DesignDocumentType.PAGE,
                blog.getName(),
                snapshot.getSchemaVersion(),
                snapshot.getCanvasJson(),
                snapshot.getBlockJson()
        );
    }

    public BlogDetailResponse getBlogDetail(Long userId, Long blogId){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        return new BlogDetailResponse(
                blogId,
                blog.getName(),
                blog.getDescription(),
                blog.getSubdomain(),
                blog.getVisibility()
        );
    }

    @Transactional
    public BlogDetailResponse updateBlogDetail(Long userId, Long blogId, BlogDetailUpdateRequest req){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        blog.setName(req.name());
        blog.setDescription(req.description());
        blog.setVisibility(req.visibility());

        return new BlogDetailResponse(
                blog.getBlogId(),
                blog.getName(),
                blog.getDescription(),
                blog.getSubdomain(),
                blog.getVisibility()
        );
    }

    public BlogSettingsResponse getBlogSettings(Long  userId, Long blogId){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        BlogSettings blogSettings = blogSettingsRepository.findById(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_SETTINGS_NOT_FOUND));

        return new BlogSettingsResponse(
                blogSettings.getAllowSearchIndexing(),
                blogSettings.getSeoTitle(),
                blogSettings.getSeoDescription(),
                blogSettings.getTimezone()
        );
    }

    @Transactional
    public BlogSettingsResponse updateBlogSettings(Long userId, Long blogId, BlogSettingsUpdateRequest req){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        BlogSettings blogSettings = blogSettingsRepository.findById(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_SETTINGS_NOT_FOUND));

        blogSettings.setAllowSearchIndexing(req.allowSearchIndexing());
        blogSettings.setSeoTitle(req.seoTitle());
        blogSettings.setSeoDescription(req.seoDescription());

        try {
            ZoneId.of(req.timezone());
        }catch (DateTimeException e){
                throw new ApiException(BlogErrorCode.INVALID_TIMEZONE);
        }
        blogSettings.setTimezone(req.timezone());

        return new BlogSettingsResponse(
                blogSettings.getAllowSearchIndexing(),
                blogSettings.getSeoTitle(),
                blogSettings.getSeoDescription(),
                blogSettings.getTimezone()
        );
    }

    @Transactional
    public void deleteBlog(Long userId, Long blogId){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        blog.setDeletedAt(Instant.now());

    }

    public List<DesignDocumentResponse> getDesignDocuments(Long userId, Long blogId, DesignDocumentType type){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        return designDocumentRepository.findDocumentSummaries(blogId, type)
                .stream()
                .map(document -> new DesignDocumentResponse(
                        document.getDocumentId(),
                        document.getBlogId(),
                        document.getType(),
                        document.getTitle(),
                        document.getSlug(),
                        document.getIsHome(),
                        document.getDraftVersion()
                ))
                .toList();
    }

    @Transactional
    public DesignDocumentResponse createDesignDocument(Long userId, Long blogId, DesignDocumentCreateRequest req){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        //req.slug 검증
        if(req.type() == DesignDocumentType.PAGE){
            //slug 비거나 null금지. 형식 확인
            if (req.slug() == null
                    || req.slug().isBlank()
                    || "home".equals(req.slug())
                    || !req.slug().matches("[a-z0-9]+(?:-[a-z0-9]+)*")
            ) {
                throw new ApiException(DesignErrorCode.INVALID_PAGE_SLUG);
            }
            //중복 slug인지 검사
            boolean isDuplicate= designDocumentRepository
                    .existsByBlogIdAndDocumentTypeAndSlugAndDeletedAtIsNull(blogId, req.type(), req.slug());
            if(isDuplicate){
                throw new ApiException(DesignErrorCode.DUPLICATE_PAGE_SLUG);
            }
        } else if (req.type() == DesignDocumentType.MODAL && req.slug() != null) {
            throw new ApiException(DesignErrorCode.MODAL_SLUG_NOT_ALLOWED);
        }


        DesignDocument designDocument = new DesignDocument();
        designDocument.setBlogId(blogId);
        designDocument.setDocumentType(req.type());
        designDocument.setTitle(req.title());
        designDocument.setSlug(req.slug());
        designDocument.setIsHome(false);

        Long designDocumentId = designDocumentRepository.save(designDocument).getDesignDocumentId();

        DesignDraft designDraft = new DesignDraft();
        designDraft.setDesignDocumentId(designDocumentId);

        designDraftRepository.save(designDraft);

        return new DesignDocumentResponse(
                designDocumentId,
                blogId,
                req.type(),
                req.title(),
                req.slug(),
                false,
                designDraft.getDraftVersion()
        );
    }

    public PublicPageResponse getPublicModal(String subdomain, Long documentId){
        //블로그 조회
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus() == BlogLifecycleStatus.ACTIVE)
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 공개 확인
        BlogPublication publication = blogPublicationRepository.findById(blog.getBlogId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignRelease release = designReleaseRepository.findById(publication.getCurrentReleaseId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignReleaseDocument snapshot = designReleaseDocumentRepository
                .findByDesignReleaseIdAndDesignDocumentIdAndDocumentType(
                        release.getDesignReleaseId(),
                        documentId,
                        DesignDocumentType.MODAL
                )
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        return new PublicPageResponse(
                blog.getBlogId(),
                blog.getSubdomain(),
                release.getReleaseNumber(),
                snapshot.getDesignDocumentId(),
                DesignDocumentType.MODAL,
                null,
                snapshot.getSchemaVersion(),
                snapshot.getCanvasJson(),
                snapshot.getBlockJson()
        );
    }

    @Transactional
    public DesignDocumentResponse updateDesignDocument(
            Long userId,
            Long blogId,
            Long documentId,
            DesignDocumentUpdateRequest req
    ){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        DesignDocument document = designDocumentRepository
                .findByDesignDocumentIdAndBlogIdAndDeletedAtIsNull(documentId, blogId)
                .orElseThrow(()->new ApiException(DesignErrorCode.DOCUMENT_NOT_FOUND));


        document.setTitle(req.title());

        if(document.getDocumentType() == DesignDocumentType.PAGE && !document.getIsHome()){
            if(req.slug() == null
                    || "home".equals(req.slug())
                    || !req.slug().matches("[a-z0-9]+(?:-[a-z0-9]+)*")
            ){
                throw new ApiException(DesignErrorCode.INVALID_PAGE_SLUG);
            }
            if(!Objects.equals(document.getSlug(),req.slug())
            && designDocumentRepository
                    .existsByBlogIdAndDocumentTypeAndSlugAndDeletedAtIsNull(
                            blogId, DesignDocumentType.PAGE,req.slug()
                    )
            ){
                throw new ApiException(DesignErrorCode.DUPLICATE_PAGE_SLUG);
            }
            document.setSlug(req.slug());
        }else if(!Objects.equals(document.getSlug(),req.slug())){
            throw new ApiException(DesignErrorCode.DOCUMENT_SLUG_CHANGE_NOT_ALLOWED);
        }

        DesignDraft draft= designDraftRepository.findDesignDraftByDesignDocumentId(documentId)
                .orElseThrow(()-> new ApiException(DesignErrorCode.DRAFT_NOT_FOUND));

        return new DesignDocumentResponse(
                document.getDesignDocumentId(),
                document.getBlogId(),
                document.getDocumentType(),
                document.getTitle(),
                document.getSlug(),
                document.getIsHome(),
                draft.getDraftVersion()
        );
    }

    @Transactional
    public void deleteDesignDocument(Long userId, Long blogId, Long documentId){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> com.arlen.persistence.enums.UserStatus.ACTIVE.equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findForUpdateByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //document 조회
        DesignDocument document = designDocumentRepository
                .findByDesignDocumentIdAndBlogIdAndDeletedAtIsNull(documentId, blogId)
                .orElseThrow(()->new ApiException(DesignErrorCode.DOCUMENT_NOT_FOUND));

        if(document.getIsHome()){
            throw new ApiException(DesignErrorCode.HOME_DOCUMENT_DELETE_NOT_ALLOWED);
        }
        if (designBlockRepository.existsActiveDocumentReference(
                blogId,
                documentId,
                Set.of(DesignBlockActionType.OPEN_MODAL, DesignBlockActionType.NAVIGATE))){
            throw new ApiException(DesignErrorCode.DESIGN_DOCUMENT_IN_USE);
        }
        document.setDeletedAt(Instant.now());
    }

    private void saveDraftBlocks(Long draftId, List<DesignBlockDto> blockDtos) {
        Map<String, DesignBlockDto> blocksByKey = new HashMap<>();

        Map<String, DesignBlock> remainingByKey = new HashMap<>();
        for (DesignBlock block : designBlockRepository.findAllByDesignDraftId(draftId)) {
            remainingByKey.put(block.getBlockKey(), block);
        }

        Map<String, DesignBlock> savedByKey = new HashMap<>();

        //기존 블록 수정, 새 블록 저장
        for (DesignBlockDto dto : blockDtos) {
            DesignBlock block = remainingByKey.remove(dto.key());

            if (block == null) {
                block = new DesignBlock();
                block.setDesignDraftId(draftId);
                block.setBlockKey(dto.key());

                applyBlockFields(block, dto);
                block = designBlockRepository.save(block);
            } else {
                applyBlockFields(block, dto);
            }

            savedByKey.put(dto.key(), block);

        }//end for

        //parentKey를 db상의 parentId로 변환 및 업데이트
        for (DesignBlockDto dto : blockDtos) {
            DesignBlock child = savedByKey.get(dto.key());
            Long parentId = null;

            if (dto.parentKey() != null) {
                DesignBlock parent = savedByKey.get(dto.parentKey());
                parentId = parent.getDesignBlockId();
            }

            child.setParentBlockId(parentId);
        }//end for

        //remainingByKey의 남은 것들은 삭제 대상이므로 삭제
        if (!remainingByKey.isEmpty()) {
            remainingByKey.values().forEach(block -> block.setParentBlockId(null));
            designBlockRepository.flush();
            designBlockRepository.deleteAll(remainingByKey.values());
        }
    }

    private void applyBlockFields(DesignBlock block, DesignBlockDto dto) {
        BlockLayoutResponse layout = dto.layout();
        block.setBlockType(dto.type());
        block.setPosX(layout.x());
        block.setPosY(layout.y());
        block.setWidthPx(layout.width());
        block.setHeightPx(layout.height());
        block.setZIndex(layout.zIndex() == null ? 0 : layout.zIndex());
        block.setSortOrder(layout.sortOrder() == null ? 0 : layout.sortOrder());
        block.setPropsJson(dto.props());
        block.setMediaAssetId(dto.mediaAssetId());

        var action = dto.action();
        block.setActionType(action == null ? null : action.type());
        block.setTargetDocumentId(action == null ? null : action.targetDocumentId());
        block.setExternalUrl(action == null ? null : action.url());
    }

    private void validateBlockCycles(Map<String, DesignBlockDto> blocksByKey) {
        Set<String> checked = new HashSet<>();

        for (String key : blocksByKey.keySet()) {
            Set<String> path = new HashSet<>();
            String currentKey = key;

            while (currentKey != null && !checked.contains(currentKey)) {
                if (!path.add(currentKey)) {
                    throw new ApiException(DesignErrorCode.BLOCK_PARENT_CYCLE);
                }
                currentKey = blocksByKey.get(currentKey).parentKey();
            }

            checked.addAll(path);
        }
    }

    private void validateMediaReferences(Long blogId, List<DesignBlockDto> blocks) {
        Set<Long> mediaAssetIds = blocks.stream()
                .map(DesignBlockDto::mediaAssetId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (mediaAssetIds.isEmpty()) {
            return;
        }

        long validCount = mediaAssetRepository
                .countByBlogIdAndDeletedAtIsNullAndMediaAssetIdIn(blogId, mediaAssetIds);

        if (validCount != mediaAssetIds.size()) {
            throw new ApiException(DesignErrorCode.INVALID_MEDIA_REFERENCE);
        }
    }

    private void validateActionDocumentReferences(Long blogId, List<DesignBlockDto> blocks) {
        Set<Long> documentIds = new HashSet<>();
        Set<Long> modalIds = new HashSet<>();
        Set<Long> pageIds = new HashSet<>();

        for (DesignBlockDto block : blocks) {
            var action = block.action();
            if (action == null) {
                continue;
            }

            Long targetId = action.targetDocumentId();
            if (action.type() == DesignBlockActionType.OPEN_MODAL) {
                if (targetId == null) {
                    throw new ApiException(DesignErrorCode.INVALID_ACTION_DOCUMENT);
                }
                modalIds.add(targetId);
            }
            if (action.type() == DesignBlockActionType.NAVIGATE) {
                if (targetId == null) {
                    throw new ApiException(DesignErrorCode.INVALID_ACTION_DOCUMENT);
                }
                pageIds.add(targetId);
            }

            if (targetId != null) {
                documentIds.add(targetId);
            }
        }

        if (documentIds.isEmpty()) {
            return;
        }

        List<DesignDocument> documents = designDocumentRepository
                .findAllByBlogIdAndDeletedAtIsNullAndDesignDocumentIdIn(blogId, documentIds);

        if (documents.size() != documentIds.size()) {
            throw new ApiException(DesignErrorCode.INVALID_ACTION_DOCUMENT);
        }

        for (DesignDocument document : documents) {
            if (modalIds.contains(document.getDesignDocumentId())
                    && document.getDocumentType() != DesignDocumentType.MODAL) {
                throw new ApiException(DesignErrorCode.INVALID_ACTION_DOCUMENT);
            }
            if (pageIds.contains(document.getDesignDocumentId())
                    && document.getDocumentType() != DesignDocumentType.PAGE) {
                throw new ApiException(DesignErrorCode.INVALID_ACTION_DOCUMENT);
            }
        }
    }

    private void validateExternalUrls(List<DesignBlockDto> blocks) {
        for (DesignBlockDto block : blocks) {
            var action = block.action();
            if (action != null
                    && action.type() == DesignBlockActionType.EXTERNAL_URL
                    && !isHttpUrl(action.url())) {
                throw new ApiException(DesignErrorCode.INVALID_EXTERNAL_URL);
            }
        }
    }

    private boolean isHttpUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }

        try {
            URI uri = new URI(url);
            return ("https".equalsIgnoreCase(uri.getScheme())
                    || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    private void validateBlockProps(List<DesignBlockDto> blocks) {
        for (DesignBlockDto block : blocks) {
            switch (block.type()) {
                case TEXT -> validateTextProps(block.props());
                default -> {}
            }
        }
    }

    private void validateTextProps(Map<String, Object> props) {
        if(props.containsKey("text") && !(props.get("text") instanceof String)) {
            throw new ApiException(DesignErrorCode.INVALID_BLOCK_PROPS);
        }
    }

}
