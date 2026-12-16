package com.arlen.api_user.media;

import com.arlen.api_user.media.dto.response.MediaContent;
import com.arlen.api_user.media.dto.response.MediaUploadResponse;
import com.arlen.api_user.media.strorage.MediaStorage;
import com.arlen.persistence.entity.Blog;
import com.arlen.persistence.entity.BlogPublication;
import com.arlen.persistence.entity.DesignReleaseDocument;
import com.arlen.persistence.entity.MediaAsset;
import com.arlen.persistence.enums.BlogVisibility;
import com.arlen.persistence.enums.DesignDocumentType;
import com.arlen.persistence.enums.MimeType;
import com.arlen.persistence.repository.*;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.auth.AuthErrorCode;
import com.arlen.weberror.blog.BlogErrorCode;
import com.arlen.weberror.design.DesignErrorCode;
import com.arlen.weberror.media.MediaErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MediaService {
    public final BlogRepository blogRepository;
    public final UserRepository userRepository;
    public final MediaAssetRepository mediaAssetRepository;
    public final MediaStorage mediaStorage;
    public final BlogPublicationRepository blogPublicationRepository;
    public final DesignReleaseDocumentRepository designReleaseDocumentRepository;

    public MediaUploadResponse uploadImage(Long userId, Long blogId, MultipartFile file) {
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

        //파일 검증
        if(file.isEmpty()){
            throw new ApiException(MediaErrorCode.EMPTY_MEDIA_FILE);
        }
        long maxBytes = 10L * 1024 * 1024;
        if(file.getSize() > maxBytes){
            throw new ApiException(MediaErrorCode.MEDIA_FILE_TOO_LARGE);
        }
        MimeType mimeType = MimeType.fromValue(file.getContentType())
                .orElseThrow(()->new ApiException(MediaErrorCode.UNSUPPORTED_MEDIA_TYPE));
        MimeType detectedMimeType = detectMimeType(file);

        if(detectedMimeType != mimeType){
            throw new ApiException(MediaErrorCode.UNSUPPORTED_MEDIA_TYPE);
        }

        MediaAsset mediaAsset = new MediaAsset();
        mediaAsset.setBlogId(blog.getBlogId());
        mediaAsset.setUploadedByUserId(userId);
        String objectKey = "blogs/" + blog.getBlogId() + "/" + UUID.randomUUID();
        mediaAsset.setObjectKey(objectKey);
        mediaAsset.setOriginalFilename(file.getOriginalFilename());
        mediaAsset.setMimeType(mimeType);
        mediaAsset.setByteSize(file.getSize());

        try(InputStream content = file.getInputStream()){
            mediaStorage.put(objectKey, content, file.getSize(), detectedMimeType.getValue());
        }catch (IOException e){
            throw new ApiException(MediaErrorCode.MEDIA_STORAGE_FAILED);
        }

        Long mediaAssetId;
        try {
            mediaAssetId = mediaAssetRepository.save(mediaAsset).getMediaAssetId();
        }catch (RuntimeException saveError){
            try{
                mediaStorage.delete(objectKey);
            }catch(IOException cleanUpError){
                saveError.addSuppressed(cleanUpError);
            }

            throw new ApiException(MediaErrorCode.MEDIA_METADATA_SAVE_FAILED);
        }

        return new MediaUploadResponse(
                mediaAssetId,
                file.getOriginalFilename(),
                detectedMimeType.getValue(),
                file.getSize(),
                "/blogs/" + blogId + "/media/" + mediaAssetId + "/content"
        );
    }

    public MediaContent getMediaContent(Long userId, Long blogId, Long assetId) {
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

        //mediaAssset조회
        MediaAsset mediaAsset = mediaAssetRepository.findByMediaAssetIdAndBlogIdAndDeletedAtIsNull(assetId, blog.getBlogId())
                .orElseThrow(()-> new ApiException(MediaErrorCode.MEDIA_NOT_FOUND));
        //로컬 파일조회
        String mimeType = mediaAsset.getMimeType().getValue();
        long byteSize = mediaAsset.getByteSize();

        try {
            InputStream content = mediaStorage.open(mediaAsset.getObjectKey());
            return new MediaContent(new InputStreamResource(content), mimeType, byteSize);
        } catch (IOException e) {
            throw new ApiException(MediaErrorCode.MEDIA_READ_FAILED);
        }

    }

    public MediaContent getPublicPageMediaContent(String subdomain, String slug, Long assetId){
        //블로그 검증
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus().equals("ACTIVE"))
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        //공개본 조회
        BlogPublication publication = blogPublicationRepository.findById(blog.getBlogId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        Long currentReleaseId = publication.getCurrentReleaseId();

        //스넵샷 조회
        DesignReleaseDocument snapshot;
        if(slug.equals("home")){
            snapshot = designReleaseDocumentRepository
                    .findByDesignReleaseIdAndDocumentTypeAndIsHomeTrue(
                            currentReleaseId, "PAGE")
                    .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));
        }else{
            snapshot = designReleaseDocumentRepository
                    .findByDesignReleaseIdAndDocumentTypeAndIsHomeFalseAndRouteSlug(
                            currentReleaseId, "PAGE", slug)
                    .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));
        }

        //스넵샷.blockJson 안에 이미지 확인
        boolean referencesImage = snapshot.getBlockJson().stream()
                .anyMatch(block ->
                        "IMAGE".equals(block.get("type"))
                        && block.get("mediaAssetId") instanceof Number id
                        && assetId.toString().equals(id.toString()));

        if(!referencesImage){
            throw new ApiException(MediaErrorCode.MEDIA_NOT_FOUND);
        }

        //mediaAssset조회
        MediaAsset mediaAsset = mediaAssetRepository.findByMediaAssetIdAndBlogIdAndDeletedAtIsNull(assetId, blog.getBlogId())
                .orElseThrow(()-> new ApiException(MediaErrorCode.MEDIA_NOT_FOUND));
        //로컬 파일조회
        String mimeType = mediaAsset.getMimeType().getValue();
        long byteSize = mediaAsset.getByteSize();

        try {
            InputStream content = mediaStorage.open(mediaAsset.getObjectKey());
            return new MediaContent(new InputStreamResource(content), mimeType, byteSize);
        } catch (IOException e) {
            throw new ApiException(MediaErrorCode.MEDIA_READ_FAILED);
        }
    }

    public MediaContent getPublicModalContent(String subdomain, Long documentId, Long assetId) {
        //블로그 검증
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus().equals("ACTIVE"))
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        //공개 여부 검증
        BlogPublication publication = blogPublicationRepository.findById(blog.getBlogId())
                .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignReleaseDocument snapshot = designReleaseDocumentRepository
                .findByDesignReleaseIdAndDesignDocumentIdAndDocumentType(
                        publication.getCurrentReleaseId(),
                        documentId,
                        DesignDocumentType.MODAL.name())
                .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        boolean referenceImage = snapshot.getBlockJson().stream()
                .anyMatch(block -> "IMAGE".equals(block.get("type"))
                && block.get("mediaAssetId") instanceof Number id
                && assetId.toString().equals(id.toString()));

        if(!referenceImage){
            throw new ApiException(MediaErrorCode.MEDIA_NOT_FOUND);
        }

        //mediaAssset조회
        MediaAsset mediaAsset = mediaAssetRepository.findByMediaAssetIdAndBlogIdAndDeletedAtIsNull(assetId, blog.getBlogId())
                .orElseThrow(()-> new ApiException(MediaErrorCode.MEDIA_NOT_FOUND));

        //로컬 파일조회
        String mimeType = mediaAsset.getMimeType().getValue();
        long byteSize = mediaAsset.getByteSize();

        try {
            InputStream content = mediaStorage.open(mediaAsset.getObjectKey());
            return new MediaContent(new InputStreamResource(content), mimeType, byteSize);
        } catch (IOException e) {
            throw new ApiException(MediaErrorCode.MEDIA_READ_FAILED);
        }
    }

    private MimeType detectMimeType(MultipartFile file){
        try (InputStream input = file.getInputStream()) {
            String header = HexFormat.of().formatHex(input.readNBytes(12));

            if (header.startsWith("89504e470d0a1a0a")) {
                return MimeType.PNG;
            }
            if (header.startsWith("ffd8ff")) {
                return MimeType.JPEG;
            }
            if (header.startsWith("474946383761") || header.startsWith("474946383961")) {
                return MimeType.GIF;
            }
            if (header.length() == 24
                    && header.startsWith("52494646")
                    && header.endsWith("57454250")) {
                return MimeType.WEBP;
            }
        } catch (IOException e) {
            throw new ApiException(MediaErrorCode.MEDIA_STORAGE_FAILED);
        }

        throw new ApiException(MediaErrorCode.UNSUPPORTED_MEDIA_TYPE);
    }
}
