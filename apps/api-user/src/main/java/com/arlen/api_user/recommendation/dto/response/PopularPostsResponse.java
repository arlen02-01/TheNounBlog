package com.arlen.api_user.recommendation.dto.response;

import java.util.List;

public record PopularPostsResponse(
        List<PopularPostItemResponse> posts
) {
}
