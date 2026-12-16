package com.arlen.api_user.category.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CategoryCreateRequest(
        @NotBlank
        @Size(max = 100)
        String name,
        @PositiveOrZero
        Integer sortOrder,
        @Positive
        Long parentCategoryId
) {
}
