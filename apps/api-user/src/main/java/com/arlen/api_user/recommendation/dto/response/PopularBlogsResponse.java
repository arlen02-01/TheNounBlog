package com.arlen.api_user.recommendation.dto.response;

import java.time.LocalDate;
import java.util.List;

public record PopularBlogsResponse(
        List<PopularBlogItemResponse> blogs
) {
}
