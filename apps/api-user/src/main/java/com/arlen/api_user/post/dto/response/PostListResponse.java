package com.arlen.api_user.post.dto.response;

import java.util.List;

public record PostListResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
