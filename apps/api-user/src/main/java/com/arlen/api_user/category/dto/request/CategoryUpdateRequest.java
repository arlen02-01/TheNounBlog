package com.arlen.api_user.category.dto.request;

import jakarta.validation.constraints.*;

public record CategoryUpdateRequest(
        @NotBlank
        @Size(max = 100)
        String name,
        @NotNull
        @PositiveOrZero
        Integer sortOrder,
        @Positive
        Long parentCategoryId
) {
}
