package com.arlen.api_user.post.dto.response;

import com.arlen.persistence.enums.PostStatus;

import java.time.Instant;
import java.util.Map;

public record PostDraftResponse(
        Long postId,
        Long blogId,
        String slug,
        String title,
        String summary,
        Long categoryId,
        Map<String, Object> body,
        Long draftVersion,
        PostStatus postStatus,
        Instant publishedAt
) {
}
