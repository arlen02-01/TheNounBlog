package com.arlen.api_user.recommendation.provider;

import com.arlen.api_user.recommendation.dto.response.PopularBlogItemResponse;
import com.arlen.api_user.recommendation.dto.response.PopularPostItemResponse;
import com.arlen.persistence.repository.RecommendationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@RequiredArgsConstructor
@Component
public class RecommendationProviderPostgreSqlImpl implements RecommendationProvider {
    private final RecommendationRepository recommendationRepository;

    @Override
    public List<PopularBlogItemResponse> findPopularBlogs(LocalDate from, LocalDate to){
        var blogs = to.equals(from)
                ? recommendationRepository.findPopularBlogs(from, to)
                : recommendationRepository.findPopularBlogsBySummary(from, to);

        return blogs.stream()
                .map(row -> new PopularBlogItemResponse(
                        row.getBlogId(),
                        row.getName(),
                        row.getSubdomain(),
                        row.getPageViews()
                )).toList();
    }

    @Override
    public List<PopularPostItemResponse> findPopularPosts(LocalDate from, LocalDate to){
        List<RecommendationRepository.PopularPostRow> posts =
                to.equals(from)
                        ? recommendationRepository.findPopularPosts(from, to)
                        : recommendationRepository.findPopularPostsBySummary(from, to);

        return posts.stream()
                .map(row -> new PopularPostItemResponse(
                        row.getPostId(),
                        row.getTitle(),
                        row.getSubdomain(),
                        row.getSlug(),
                        row.getPageViews()
                )).toList();
    }

}
