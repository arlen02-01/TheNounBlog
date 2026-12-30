package com.arlen.api_user.post.dto.response;

import com.arlen.persistence.enums.PostStatus;

import java.time.Instant;

public record PostListItemResponse(
        Long postId,
        String title,
        String slug,
        Instant publishedAt,
        PostStatus postStatus
) {
}
