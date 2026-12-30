package com.arlen.api_user.post.dto.response;

import com.arlen.persistence.enums.PostStatus;

import java.time.Instant;

public record PostPublishResponse(
        Long postId,
        PostStatus postStatus,
        Instant publishedAt
) {
}
