package com.arlen.api_user.recommendation.provider;

import com.arlen.api_user.recommendation.dto.response.PopularBlogItemResponse;
import com.arlen.api_user.recommendation.dto.response.PopularPostItemResponse;

import java.time.LocalDate;
import java.util.List;

public interface RecommendationProvider {
    List<PopularBlogItemResponse> findPopularBlogs(LocalDate from, LocalDate to);
    List<PopularPostItemResponse> findPopularPosts(LocalDate from, LocalDate to);
}
