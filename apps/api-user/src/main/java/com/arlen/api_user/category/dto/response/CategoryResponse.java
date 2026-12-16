package com.arlen.api_user.category.dto.response;

public record CategoryResponse(
        Long categoryId,
        Long blogId,
        String name,
        Integer sortOrder,
        Long parentCategoryId
) {
}
