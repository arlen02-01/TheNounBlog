package com.arlen.api_user.post;


import com.arlen.api_user.post.dto.response.PostListResponse;
import com.arlen.api_user.post.dto.response.PublicPostListItemResponse;
import com.arlen.api_user.post.dto.response.PublicPostResponse;
import com.arlen.api_user.statistics.ViewService;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.CommonErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/public/blogs")
@RequiredArgsConstructor
@Slf4j
public class PublicPostController {
    private final PostService postService;
    private final ViewService viewService;

    @GetMapping("/{subdomain}/posts/{slug}")
    public ResponseEntity<PublicPostResponse> getPublishedPost(
            @PathVariable(name = "subdomain")
            String subdomain,
            @PathVariable(name = "slug")
            String slug,
            HttpServletRequest request
    ) {
        PublicPostResponse postPublishResponse = postService.getPublishedPost(subdomain, slug);
        //페이지 방문 수 증가.
        if("GET".equals(request.getMethod())){
            try{
                viewService.recordPostPageView(postPublishResponse.blogId(),postPublishResponse.postId());
            }catch(DataAccessException | TransactionException e){
                postPublishResponse = postPublishResponse.decPageViews();
                log.warn("공개페이지 조회수 기록 실패. blogId = {}", postPublishResponse.blogId(), e);
            }
        }
        return ResponseEntity.status(200).body(postPublishResponse);
    }

    @GetMapping("/{subdomain}/posts")
    public ResponseEntity<PostListResponse<PublicPostListItemResponse>> getPublishedPosts(
            @PathVariable(name = "subdomain")
            String subdomain,
            @RequestParam(name = "page", defaultValue = "0")
            int page,
            @RequestParam(name = "size", defaultValue = "20")
            int size
    ){
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(CommonErrorCode.VALIDATION_FAILED);
        }

        return ResponseEntity.ok(
                postService.getPublishedPosts(subdomain, page, size)
        );
    }
}
