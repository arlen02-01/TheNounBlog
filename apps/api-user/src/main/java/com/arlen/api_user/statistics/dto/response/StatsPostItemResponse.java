package com.arlen.api_user.statistics.dto.response;

public record StatsPostItemResponse(
        Long postId,
        String title,
        Long pageViews
) {
}
