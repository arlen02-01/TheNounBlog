package com.arlen.api_user.blog.dto.response;

public record BlogSettingsResponse(
        boolean allowSearchIndexing,
        String seoTitle,
        String seoDescription,
        String timezone
) {
}
