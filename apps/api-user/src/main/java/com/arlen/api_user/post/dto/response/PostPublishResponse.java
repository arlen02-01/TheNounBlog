package com.arlen.api_user.post.dto.response;

import java.time.Instant;

public record PostPublishResponse(
        Long postId,
        String postStatus,
        Instant publishedAt
) {
}
