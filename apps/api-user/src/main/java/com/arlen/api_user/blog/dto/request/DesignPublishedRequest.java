package com.arlen.api_user.blog.dto.request;

import jakarta.validation.constraints.Size;

public record DesignPublishedRequest(
        @Size(max = 300)
        String releaseNote
) {
}
