package com.arlen.api_user.blog.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DesignDocumentUpdateRequest(
        @NotBlank
        @Size(max = 150)
        String title,
        @Size(max =120)
        String slug
) {
}
