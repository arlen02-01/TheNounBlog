package com.arlen.api_user.blog.dto.response;

import com.arlen.persistence.enums.BlogVisibility;

public record BlogDetailResponse(
        Long blogId,
        String name,
        String description,
        String subdomain,
        BlogVisibility visibility
) {
}
