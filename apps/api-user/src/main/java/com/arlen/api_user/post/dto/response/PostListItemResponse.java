package com.arlen.api_user.post.dto.response;

import java.time.Instant;

public record PostListItemResponse(
        Long postId,
        String title,
        String slug,
        Instant publishedAt,
        String postStatus
) {
}
