package com.arlen.api_user.blog.dto.response;

import com.arlen.persistence.enums.DesignDocumentType;

public record DesignDocumentResponse(
        Long documentId,
        Long blogId,
        DesignDocumentType type,
        String title,
        String slug,
        Boolean isHome,
        Long draftVersion
) {
}
