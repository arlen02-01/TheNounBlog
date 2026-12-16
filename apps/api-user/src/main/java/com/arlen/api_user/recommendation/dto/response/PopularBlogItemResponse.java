package com.arlen.api_user.recommendation.dto.response;

public record PopularBlogItemResponse(
        Long blogId,
        String name,
        String subdomain,
        Long pageViews
) {
}
