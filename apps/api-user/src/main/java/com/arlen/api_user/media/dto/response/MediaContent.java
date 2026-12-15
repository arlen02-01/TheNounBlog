package com.arlen.api_user.media.dto.response;


import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;

public record MediaContent(
        Resource resource,
        String mimeType,
        long byteSize
) {
}
