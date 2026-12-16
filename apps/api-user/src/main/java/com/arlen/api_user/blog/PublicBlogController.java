package com.arlen.api_user.blog;

import com.arlen.api_user.blog.dto.response.PublicPageResponse;
import com.arlen.api_user.media.MediaService;
import com.arlen.api_user.media.dto.response.MediaContent;
import com.arlen.api_user.statistics.ViewService;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/public/blogs")
@RequiredArgsConstructor
@Slf4j
public class PublicBlogController {
    private final BlogService blogService;
    private final MediaService mediaService;
    private final ViewService viewService;

    @GetMapping("/{subdomain}/pages/{slug}")
    public ResponseEntity<PublicPageResponse> getPublicPage(
            @PathVariable(name ="subdomain")
            String subdomain,
            @PathVariable(name = "slug")
            String slug,
            HttpServletRequest request
    ){
        PublicPageResponse publicPageResponse = blogService.getPublicPage(subdomain, slug);

        //페이지 방문 수 증가.
        if("GET".equals(request.getMethod())){
            try{
                viewService.incPageView(publicPageResponse.blogId());
            }catch(DataAccessException | TransactionException e){
                log.warn("공개페이지 조회수 기록 실패. blogId = {}", publicPageResponse.blogId(), e);
            }
        }


        return ResponseEntity.status(200).body(publicPageResponse);
    }

    @GetMapping("/{subdomain}/pages/{slug}/media/{assetId}/content")
    public ResponseEntity<Resource> getPublicPageMediaContent(
            @PathVariable(name = "subdomain")
            String subdomain,
            @PathVariable(name = "slug")
            String slug,
            @PathVariable(name = "assetId")
            Long assetId
    ){
        MediaContent mediaContent = mediaService.getPublicPageMediaContent(subdomain, slug, assetId);
        return ResponseEntity.status(200)
                .contentType(MediaType.parseMediaType(mediaContent.mimeType()))
                .contentLength(mediaContent.byteSize())
                .body(mediaContent.resource());
    }

    @GetMapping("/{subdomain}/modals/{documentId}")
    public ResponseEntity<PublicPageResponse> getPublicModal(
            @PathVariable(name = "subdomain")
            String subdomain,
            @PathVariable(name = "documentId")
            Long documentId
    ){
        PublicPageResponse modal = blogService.getPublicModal(subdomain, documentId);
        return  ResponseEntity.status(200).body(modal);
    }

    @GetMapping("/{subdomain}/modals/{documentId}/media/{assetId}/content")
    public ResponseEntity<Resource> getPublicModalMediaContent(
            @PathVariable(name = "subdomain")
            String subdomain,
            @PathVariable(name = "documentId")
            Long documentId,
            @PathVariable(name = "assetId")
            Long assetId
    ){
        MediaContent mediaContent = mediaService.getPublicModalContent(subdomain, documentId, assetId);
        return ResponseEntity.status(200)
                .contentType(MediaType.parseMediaType(mediaContent.mimeType()))
                .contentLength(mediaContent.byteSize())
                .body(mediaContent.resource());
    }

}
