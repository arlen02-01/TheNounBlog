package com.arlen.api_user.post.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record PostCreateRequest(
        @NotBlank
        @Size(max = 250)
        String title,
        @NotBlank
        @Size(max = 180)
        String slug,
        @Positive
        Long categoryId,
        @NotNull
        Map<String, Object> body,
        @Size(max = 500)
        String summary
) {
}
