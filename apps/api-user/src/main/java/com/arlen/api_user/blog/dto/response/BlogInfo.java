package com.arlen.api_user.blog.dto.response;

import com.arlen.persistence.enums.BlogVisibility;
import jakarta.validation.constraints.NotNull;

public record BlogInfo(
        @NotNull
        Long blogId,
        @NotNull
        String name,
        @NotNull
        String subdomain,
        @NotNull
        BlogVisibility visibility,
        Long homeDocumentId
) {
}
