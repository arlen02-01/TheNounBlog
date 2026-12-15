package com.arlen.api_user.blog.dto.response;

import java.time.Instant;

public record DesignDraftSaveResponse(
        Long documentId,
        Long draftVersion,
        Instant updatedAt
) {
}
