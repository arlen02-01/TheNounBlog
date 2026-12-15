package com.arlen.api_user.blog;

import com.arlen.api_user.auth.dto.response.SignUpResponse;
import com.arlen.api_user.blog.dto.request.*;
import com.arlen.api_user.blog.dto.response.*;
import com.arlen.persistence.entity.Blog;
import com.arlen.persistence.enums.DesignDocumentType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.Parameter;
import org.springframework.data.repository.query.Param;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/blogs")
@RequiredArgsConstructor
public class BlogController {
    private final BlogService blogService;

    @PostMapping("/create")
    public ResponseEntity<BlogCreateResponse> createBlog(
            @Valid
            @RequestBody
            BlogCreateRequest req,
            @AuthenticationPrincipal
            Long userId
    ) {
        BlogCreateResponse blogCreateResponse = blogService.createBlog(req, userId);
        return ResponseEntity.status(201).body(blogCreateResponse);
    }

    @GetMapping
    public ResponseEntity<BlogListResponse> getBlog(
            @AuthenticationPrincipal
            Long userId
    ){
        BlogListResponse blogListResponse = blogService.getBlogList(userId);
        return ResponseEntity.status(200).body(blogListResponse);
    }

    @GetMapping("/{blogId}/documents/{designDocumentId}/draft")
    public ResponseEntity<DesignDraftResponse> getDraft(
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "designDocumentId")
            Long designDocumentId,
            @AuthenticationPrincipal
            Long userId
    ){
        DesignDraftResponse designDraftResponse = blogService.getDraft(blogId, designDocumentId, userId);
        return ResponseEntity.status(200).body(designDraftResponse);

    }

    @PutMapping("/{blogId}/documents/{documentId}/draft")
    public ResponseEntity<DesignDraftSaveResponse> saveDraft(
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "documentId")
            Long documentId,
            @AuthenticationPrincipal
            Long userId,
            @Valid
            @RequestBody
            DesignDraftSaveRequest request
    ){
        DesignDraftSaveResponse designDraftSaveResponse = blogService.saveDraft(
                blogId,
                documentId,
                userId,
                request
        );
        return ResponseEntity.status(200).body(designDraftSaveResponse);
    }

    @PostMapping("/{blogId}/design/publish")
    public ResponseEntity<DesignPublishResponse> publishBlog(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @Valid
            @RequestBody
            DesignPublishedRequest req
    ){
        DesignPublishResponse designPublishResponse = blogService.publishDesign(blogId,userId,req);
        return ResponseEntity.status(201).body(designPublishResponse);
    }

    @GetMapping("/{blogId}")
    public ResponseEntity<BlogDetailResponse> getBlogDetail(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId
    ){
        BlogDetailResponse blogDetailResponse = blogService.getBlogDetail(userId, blogId);
        return ResponseEntity.status(200).body(blogDetailResponse);
    }

    @PatchMapping("/{blogId}")
    public ResponseEntity<BlogDetailResponse> updateBlogDetail(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @Valid
            @RequestBody
            BlogDetailUpdateRequest req
    ){
        BlogDetailResponse blogDetailResponse = blogService.updateBlogDetail(userId, blogId, req);
        return ResponseEntity.status(200).body(blogDetailResponse);
    }

    @GetMapping("/{blogId}/settings")
    public ResponseEntity<BlogSettingsResponse> getBlogSettings(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable
            Long blogId
    ){
        BlogSettingsResponse blogSettingsResponse = blogService.getBlogSettings(userId, blogId);
        return ResponseEntity.status(200).body(blogSettingsResponse);
    }

    @PatchMapping("/{blogId}/settings")
    public ResponseEntity<BlogSettingsResponse> updateBlogSettings(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @Valid
            @RequestBody
            BlogSettingsUpdateRequest req
    ){
        BlogSettingsResponse blogSettingsResponse = blogService.updateBlogSettings(userId, blogId, req);
        return ResponseEntity.status(200).body(blogSettingsResponse);
    }

    @DeleteMapping("/{blogId}")
    public ResponseEntity<Void> deleteBlog(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId
    ){
        blogService.deleteBlog(userId, blogId);
        return ResponseEntity.status(204).build();
    }

    @GetMapping("/{blogId}/documents")
    public ResponseEntity<List<DesignDocumentResponse>> getDesignDocuments(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @RequestParam(name = "type", required = false)
            DesignDocumentType type
    ){
        List<DesignDocumentResponse> designDocumentResponseList = blogService.getDesignDocuments(userId, blogId, type);
        return  ResponseEntity.status(200).body(designDocumentResponseList);
    }

    @PostMapping("/{blogId}/documents")
    public ResponseEntity<DesignDocumentResponse> createDesignDocument(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @Valid
            @RequestBody
            DesignDocumentCreateRequest req
    ){
        DesignDocumentResponse designDocumentResponse = blogService.createDesignDocument(userId, blogId, req);
        return ResponseEntity.status(201).body(designDocumentResponse);
    }

    @PatchMapping("/{blogId}/documents/{documentId}")
    public ResponseEntity<DesignDocumentResponse> updateDesignDocument(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "documentId")
            Long documentId,
            @Valid
            @RequestBody
            DesignDocumentUpdateRequest req
    ){
        DesignDocumentResponse res = blogService.updateDesignDocument(userId, blogId, documentId, req);
        return ResponseEntity.status(200).body(res);
    }

    @DeleteMapping("/{blogId}/documents/{documentId}")
    public ResponseEntity<Void> deleteDesignDocument(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "documentId")
            Long documentId
    ){
        blogService.deleteDesignDocument(userId, blogId, documentId);
        return ResponseEntity.status(204).build();
    }

}
