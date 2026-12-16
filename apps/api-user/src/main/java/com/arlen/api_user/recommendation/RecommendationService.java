package com.arlen.api_user.recommendation;

import com.arlen.api_user.recommendation.dto.response.PopularBlogItemResponse;
import com.arlen.api_user.recommendation.dto.response.PopularBlogsResponse;
import com.arlen.api_user.recommendation.dto.response.PopularPostsResponse;
import com.arlen.api_user.recommendation.provider.RecommendationProvider;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.recommendation.RecommendationErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecommendationService {
    private final RecommendationProvider recommendationProvider;

    public PopularBlogsResponse getPopularBlogs(String periodValue){
        //period검증
        RecommendationPeriod period;
        try{
            period = RecommendationPeriod.valueOf(periodValue);
        }catch(IllegalArgumentException e){
            throw new ApiException(RecommendationErrorCode.INVALID_RECOMMENDATION_PERIOD);
        }

        LocalDate to = LocalDate.now(ZoneId.of("Asia/Seoul"));
        LocalDate from = period.resolveFrom(to);

        return new PopularBlogsResponse(
                recommendationProvider.findPopularBlogs(from, to)
        );
    }

    public PopularPostsResponse getPopularPosts(String periodValue){
        //period검증
        RecommendationPeriod period;
        try{
            period = RecommendationPeriod.valueOf(periodValue);
        }catch(IllegalArgumentException e){
            throw new ApiException(RecommendationErrorCode.INVALID_RECOMMENDATION_PERIOD);
        }

        LocalDate to = LocalDate.now(ZoneId.of("Asia/Seoul"));
        LocalDate from = period.resolveFrom(to);

        return new PopularPostsResponse(
                recommendationProvider.findPopularPosts(from, to)
        );
    }
}
