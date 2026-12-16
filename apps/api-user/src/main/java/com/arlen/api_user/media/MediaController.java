package com.arlen.api_user.media;

import com.arlen.api_user.media.dto.response.MediaContent;
import com.arlen.api_user.media.dto.response.MediaUploadResponse;
import lombok.RequiredArgsConstructor;;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/blogs/{blogId}/media")
@RequiredArgsConstructor
public class MediaController {
    public final MediaService mediaService;

    @PostMapping
    public ResponseEntity<MediaUploadResponse> uploadImage(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @RequestPart("file")
            MultipartFile file
    ){
        MediaUploadResponse mediaUploadResponse = mediaService.uploadImage(userId, blogId, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(mediaUploadResponse);
    }

    @GetMapping("/{assetId}/content")
    public ResponseEntity<Resource> getMediaContent(
            @AuthenticationPrincipal
            Long userId,
            @PathVariable(name = "blogId")
            Long blogId,
            @PathVariable(name = "assetId")
            Long assetId
    ){
        MediaContent mediaContent = mediaService.getMediaContent(userId, blogId, assetId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mediaContent.mimeType()))
                .contentLength(mediaContent.byteSize())
                .body(mediaContent.resource());
    }
}
