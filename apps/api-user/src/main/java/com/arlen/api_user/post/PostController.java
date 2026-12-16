package com.arlen.api_user.post;

import com.arlen.api_user.post.dto.request.PostCreateRequest;
import com.arlen.api_user.post.dto.request.PostUpdateRequest;
import com.arlen.api_user.post.dto.response.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/blogs/{blogId}/posts")
@RequiredArgsConstructor
public class PostController {
    private final PostService postService;

    @PostMapping
    public ResponseEntity<PostWriteResponse> createPost(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @Valid
            @RequestBody
            PostCreateRequest req) {

        PostWriteResponse postCreateResponse = postService.createPostDraft(userId,blogId,req);
        return ResponseEntity.status(201).body(postCreateResponse);
    }

    @GetMapping("/{postId}")
    public ResponseEntity<PostDraftResponse> getPostDraft(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "postId")
            Long postId
    ){
        PostDraftResponse postDraftResponse = postService.getPostDraft(userId, blogId, postId);
        return ResponseEntity.status(200).body(postDraftResponse);
    }

    @PutMapping("/{postId}")
    public ResponseEntity<PostWriteResponse> updatePostDraft(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "postId")
            Long postId,
            @Valid
            @RequestBody
            PostUpdateRequest req
    ){
        PostWriteResponse postWriteResponse = postService.updatePostDraft(userId, blogId, postId, req);
        return  ResponseEntity.status(200).body(postWriteResponse);
    }

    @PostMapping("/{postId}/publish")
    public ResponseEntity<PostPublishResponse> publishPost(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "postId")
            Long postId
    ){
        PostPublishResponse postPublishResponse = postService.publishPost(userId, blogId, postId);
        return ResponseEntity.status(200).body(postPublishResponse);
    }

    @GetMapping
    public ResponseEntity<PostListResponse<PostListItemResponse>> getposts(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @RequestParam(name = "status", defaultValue = "ALL")
            String status,
            @RequestParam(name = "q", required = false)
            String keyword,
            @RequestParam(name = "page", defaultValue = "0")
            int page,
            @RequestParam(name = "size", defaultValue = "20")
            int size
    ) {
        return ResponseEntity.ok(
                postService.getPosts(userId, blogId, status, keyword, page, size)
        );
    }

    @DeleteMapping("/{postId}")
    public ResponseEntity<Void> deletePost(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "postId")
            Long postId
    ){
        postService.deletePost(userId, blogId, postId);
        return ResponseEntity.noContent().build();
    }
}
