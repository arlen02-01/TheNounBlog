package com.arlen.api_user.search.dto.request;

import com.arlen.api_user.search.SearchScope;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record PublicSearchRequest(
        @NotBlank
        String q,
        SearchScope type,
        @Min(0)
        Integer page,
        @Min(1)
        @Max(100)
        Integer size
) {
    public PublicSearchRequest {
        q = q == null ? null : q.strip();
        type = type == null ? SearchScope.ALL : type;
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
