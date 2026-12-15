package com.arlen.api_user.recommendation;

import com.arlen.api_user.recommendation.dto.response.PopularBlogsResponse;
import com.arlen.api_user.recommendation.dto.response.PopularPostsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.RequestEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequiredArgsConstructor
@RequestMapping("/public")
public class RecommendationController {
    public final RecommendationService recommendationService;

    @GetMapping("/blogs/popular")
    public ResponseEntity<PopularBlogsResponse> getPopularBlogs(
        @RequestParam(name = "period", defaultValue = "LAST_7_DAYS")
        String period
    ){
        PopularBlogsResponse response = recommendationService.getPopularBlogs(period);
        return ResponseEntity.ok(response);
    }


    @GetMapping("/posts/popular")
    public ResponseEntity<PopularPostsResponse> getPopularPosts(
            @RequestParam(name = "period", defaultValue = "LAST_7_DAYS")
            String period
    ){
        PopularPostsResponse response = recommendationService.getPopularPosts(period);
        return ResponseEntity.ok(response);
    }
}
