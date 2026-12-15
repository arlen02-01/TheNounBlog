package com.arlen.api_user.blog.dto.request;

import com.arlen.persistence.enums.BlogVisibility;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BlogCreateRequest(
        @NotBlank
        @Size(min = 1, max = 30)
        @Pattern(
                regexp = "[a-z0-9](?:[a-z0-9-]*[a-z0-9])?",
                message = "서브도메인은 소문자 영문, 숫자, 하이픈만 사용할 수 있으며 하이픈으로 시작하거나 끝날 수 없습니다.")
        String subdomain,
        @NotBlank
        @Size(min = 1, max = 120)
        String name,
        @Nullable
        String description,
        @NotNull
        BlogVisibility visibility
) {
}
