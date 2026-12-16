package com.arlen.api_user.blog.dto.response;

import java.time.Instant;

public record DesignPublishResponse(
        Long releaseId,
        Integer releaseNumber,
        Instant publishedAt,
        String publicUrl
) {
}
