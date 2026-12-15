package com.arlen.api_user.blog.dto.request;

import com.arlen.persistence.enums.BlogVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BlogDetailUpdateRequest(
        @NotBlank
        @Size(max = 120)
        String name,
        String description,
        @NotNull
        BlogVisibility visibility
) {
}
