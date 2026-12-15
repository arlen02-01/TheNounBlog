package com.arlen.api_user.blog.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BlogSettingsUpdateRequest(
        @NotNull
        Boolean allowSearchIndexing,
        @Size(max = 180)
        String seoTitle,
        @Size(max = 300)
        String seoDescription,
        @NotBlank
        @Size(max = 40)
        String timezone
) {
}
