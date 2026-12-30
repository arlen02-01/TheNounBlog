package com.arlen.api_user.blog.dto.response;

import com.arlen.persistence.enums.DesignDocumentType;

import java.util.List;
import java.util.Map;

public record PublicPageResponse(
        Long blogId,
        String subdomain,
        Integer releaseNumber,
        Long documentId,
        DesignDocumentType type,
        String title,
        Integer schemaVersion,
        Map<String, Object> canvas,
        List<Map<String,Object>> blocks,
        Map<Long, String> mediaUrls
) {
}
