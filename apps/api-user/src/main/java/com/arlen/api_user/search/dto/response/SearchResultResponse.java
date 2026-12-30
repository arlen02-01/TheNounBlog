package com.arlen.api_user.search.dto.response;

import java.util.List;

public record SearchResultResponse(
        List<SearchItemResponse> items,
        int page,
        int size,
        int startPage,
        int endPage,
        boolean hasNext
) {
}
