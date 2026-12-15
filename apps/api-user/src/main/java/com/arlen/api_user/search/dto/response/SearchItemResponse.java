package com.arlen.api_user.search.dto.response;

import com.arlen.api_user.search.SearchItemType;

public record SearchItemResponse(
        SearchItemType type,
        Long id,
        String title,
        String url
) {
}
