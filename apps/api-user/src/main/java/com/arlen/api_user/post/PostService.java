package com.arlen.api_user.post;

import com.arlen.api_user.post.dto.request.PostCreateRequest;
import com.arlen.api_user.post.dto.request.PostUpdateRequest;
import com.arlen.api_user.post.dto.response.*;
import com.arlen.persistence.entity.*;
import com.arlen.persistence.enums.BlogVisibility;
import com.arlen.persistence.repository.*;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.CommonErrorCode;
import com.arlen.weberror.auth.AuthErrorCode;
import com.arlen.weberror.blog.BlogErrorCode;
import com.arlen.weberror.post.PostErrorCode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PostService {
    public final UserRepository userRepository;
    public final BlogRepository blogRepository;
    public final PostRepository postRepository;
    public final PostCategoryRepository postCategoryRepository;
    public final PostRevisionRepository postRevisionRepository;
    public final PostPublicationRepository postPublicationRepository;
    public final PostDailyStatRepository postDailyStatRepository;

    public PostWriteResponse createPostDraft(
            Long userId,
            Long blogId,
            PostCreateRequest req) {
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        //포스트 검증
        Post post = new Post();
        post.setBlogId(blogId);
        post.setAuthorUserId(userId);
        //카테고리 검증
        if(req.categoryId()!=null && !postCategoryRepository.existsByPostCategoryIdAndBlogId(req.categoryId(), blogId)){
            throw new ApiException(PostErrorCode.INVALID_POST_CATEGORY);
        }
        post.setPostCategoryId(req.categoryId());
        //slug검증
        if(!postRepository.existsBySlugAndBlogId(req.slug(), blogId)){
            post.setSlug(req.slug());
        }else{
            throw new ApiException(PostErrorCode.DUPLICATE_POST_SLUG);
        }
        post.setTitle(req.title());
        post.setSummary(req.summary());
        post.setDraftBodyJson(req.body());

        //포스트 저장
        try {
            Long postId = postRepository.save(post).getPostId();
        }catch (DataIntegrityViolationException e){
            if(isSlugUniqueViolation(e)){
                throw new ApiException(PostErrorCode.DUPLICATE_POST_SLUG);
            }
            throw e;
        }


        return new PostWriteResponse(
                post.getPostId(),
                post.getDraftVersion(),
                post.getPostStatus()
        );
    }

    public PostDraftResponse getPostDraft(Long userId, Long blogId, Long postId) {
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //포스트 검증
        Post post = postRepository.findByBlogIdAndPostIdAndDeletedAtIsNull(blogId, postId)
                .orElseThrow(()->new ApiException(PostErrorCode.POST_NOT_FOUND));

        return new PostDraftResponse(
                post.getPostId(),
                post.getBlogId(),
                post.getSlug(),
                post.getTitle(),
                post.getSummary(),
                post.getPostCategoryId(),
                post.getDraftBodyJson(),
                post.getDraftVersion(),
                post.getPostStatus(),
                post.getPublishedAt()
        );
    }

    @Transactional
    public PostWriteResponse updatePostDraft(Long userId, Long blogId, Long postId, PostUpdateRequest req) {
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //포스트 검증
        Post post = postRepository.findByBlogIdAndPostIdAndDeletedAtIsNull(blogId, postId)
                .orElseThrow(()->new ApiException(PostErrorCode.POST_NOT_FOUND));

        //카테고리 검증
        if(req.categoryId() !=null && !postCategoryRepository.existsByPostCategoryIdAndBlogId(req.categoryId(), blogId)){
            throw new ApiException(PostErrorCode.INVALID_POST_CATEGORY);
        }

        int updated;
        try {
            updated = postRepository.updateDraftIfVersionMatches(
                    postId,
                    blogId,
                    req.baseVersion(),
                    req.title(),
                    req.summary(),
                    req.categoryId(),
                    req.slug(),
                    req.body(),
                    Instant.now()
            );
        }catch (DataIntegrityViolationException e){
            if(isSlugUniqueViolation(e)){
                throw new ApiException(PostErrorCode.DUPLICATE_POST_SLUG);
            }
            throw e;
        }

        if(updated == 0){
            Post currentPost = postRepository
                    .findByBlogIdAndPostIdAndDeletedAtIsNull(blogId, postId)
                    .orElseThrow(()-> new ApiException(PostErrorCode.POST_NOT_FOUND));

            if(!Objects.equals(currentPost.getDraftVersion(), req.baseVersion())){
                throw new ApiException(PostErrorCode.POST_DRAFT_VERSION_CONFLICT);
            }
            if (currentPost.getPublishedAt() != null
                    && !Objects.equals(currentPost.getSlug(), req.slug())) {
                throw new ApiException(PostErrorCode.POST_SLUG_LOCKED);
            }

            throw new ApiException(PostErrorCode.POST_DRAFT_VERSION_CONFLICT);
        }

        return new PostWriteResponse(
                postId,
                req.baseVersion()+1,
                post.getPostStatus()
        );
    }

    @Transactional
    public PostPublishResponse publishPost(Long userId, Long blogId, Long postId) {
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //포스트 검증
        Post post = postRepository.findForPublish(blogId, postId)
                .orElseThrow(()->new ApiException(PostErrorCode.POST_NOT_FOUND));

        //공개 발행전 revision 저장
        int nextRevisionNumber = postRevisionRepository.findMaxRevisionNumber(postId)
                .orElse(0)+1;

        PostRevision postRevision = new PostRevision();
        postRevision.setPostId(postId);
        postRevision.setRevisionNumber(nextRevisionNumber);
        postRevision.setCreatedByUserId(userId);
        postRevision.setTitleSnapshot(post.getTitle());
        postRevision.setSummarySnapshot(post.getSummary());
        postRevision.setBodyJson(post.getDraftBodyJson());

        postRevisionRepository.save(postRevision);

        //공개발행
        PostPublication postPublication = postPublicationRepository.findByPostId(postId)
                .orElseGet(PostPublication::new);
        postPublication.setPostId(postId);
        postPublication.setCurrentRevisionId(postRevision.getPostRevisionId());
        postPublicationRepository.save(postPublication);

        //공개발행 성공 후 post 발행 상태 시각 갱신
        post.setPostStatus("PUBLISHED");
        if(post.getPublishedAt() == null){
            post.setPublishedAt(Instant.now());
        }

        return new PostPublishResponse(
                postId,
                post.getPostStatus(),
                post.getPublishedAt()
        );
    }

    public PublicPostResponse getPublishedPost(String subdomain, String slug) {

        //블로그 활성 및 공개 상태 검증
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus().equals("ACTIVE"))
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        Post post = postRepository.findByBlogIdAndSlugAndDeletedAtIsNull(blog.getBlogId(), slug)
                .filter(p->p.getPostStatus().equals("PUBLISHED"))
                .filter(p->p.getPublishedAt()!=null)
                .filter(p->p.getVisibility().equals("PUBLIC"))
                .orElseThrow( () -> new ApiException(PostErrorCode.POST_NOT_FOUND));

        PostPublication postPublication = postPublicationRepository.findByPostId(post.getPostId())
                .orElseThrow( () -> new ApiException(PostErrorCode.POST_NOT_FOUND));

        PostRevision postRevision = postRevisionRepository.findById(postPublication.getCurrentRevisionId())
                .orElseThrow( () -> new ApiException(PostErrorCode.POST_NOT_FOUND));

        Long postView = postDailyStatRepository.sumPageViewsByPostId(post.getPostId());

        return new PublicPostResponse(
                blog.getBlogId(),
                postRevision.getPostId(),
                postRevision.getTitleSnapshot(),
                slug,
                postRevision.getBodyJson(),
                post.getPublishedAt(),
                postView+1
        );
    }

    public PostListResponse<PublicPostListItemResponse> getPublishedPosts(String subdomain, int page, int size) {
        //블로그 활성 및 공개 상태 검증
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus().equals("ACTIVE"))
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));


        var result = postRepository.findPublishedPostSummaries(
                blog.getBlogId(),
                PageRequest.of(page,size)
        );

        List<PublicPostListItemResponse> items = result.getContent().stream()
                .map(row-> new PublicPostListItemResponse(
                        row.getPostId(),
                        row.getTitle(),
                        row.getSlug(),
                        row.getPublishedAt()
                ))
                .toList();

        return new PostListResponse<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    public PostListResponse<PostListItemResponse> getPosts(Long userId, Long blogId, String status, String keyword, int page, int size) {
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }

        //페이지 사이즈 검증
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(CommonErrorCode.VALIDATION_FAILED);
        }
        //status 검증 *****추후 이넘으로 리펙토링 예정
        if (!Set.of("ALL", "DRAFT", "PUBLISHED").contains(status)) {
            throw new ApiException(CommonErrorCode.VALIDATION_FAILED);
        }

        //keyword 검증
        String normalizedKeyword = keyword ==null || keyword.isBlank()
                ?"%"
                :keyword.strip();

        var postList = postRepository
                .findPostsForManagement(
                        blogId,
                        status.equals("ALL")?null:status,
                        normalizedKeyword,
                        PageRequest.of(page,size));

        List<PostListItemResponse> items = postList
                .getContent()
                .stream()
                .map(post -> new PostListItemResponse(
                        post.getPostId(),
                        post.getTitle(),
                        post.getSlug(),
                        post.getPublishedAt(),
                        post.getPostStatus()
                ))
                .toList();

        return new PostListResponse<>(
                items,
                postList.getNumber(),
                postList.getSize(),
                postList.getTotalElements(),
                postList.getTotalPages()
        );
    }

    @Transactional
    public void deletePost(Long userId, Long blogId, Long postId) {
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //포스트 검증
        Post post = postRepository.findForPublish(blogId, postId)
                .orElseThrow(()->new ApiException(PostErrorCode.POST_NOT_FOUND));

        post.setDeletedAt(Instant.now());
    }

    private boolean isSlugUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "posts_blog_id_slug_key".equals(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
