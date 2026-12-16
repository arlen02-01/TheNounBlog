package com.arlen.api_user.recommendation.dto.response;

public record PopularPostItemResponse(
        Long postId,
        String title,
        String subdomain,
        String slug,
        Long pageViews
) {
}
