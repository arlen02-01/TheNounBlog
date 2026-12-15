package com.arlen.api_user.blog.dto.request;

import com.arlen.persistence.enums.DesignDocumentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DesignDocumentCreateRequest(
        @NotNull
        DesignDocumentType type,
        @NotBlank
        @Size(max = 150)
        String title,
        @Size(max = 120)
        String slug
) {
}
