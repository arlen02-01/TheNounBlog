package com.arlen.api_user.statistics;

import com.arlen.api_user.statistics.dto.response.DailyPageViewResponse;
import com.arlen.api_user.statistics.dto.response.StatsOverviewResponse;
import com.arlen.api_user.statistics.dto.response.StatsPostItemResponse;
import com.arlen.persistence.entity.Blog;
import com.arlen.persistence.entity.BlogDailyStat;
import com.arlen.persistence.entity.PostDailyStat;
import com.arlen.persistence.repository.BlogDailyStatRepository;
import com.arlen.persistence.repository.BlogRepository;
import com.arlen.persistence.repository.PostDailyStatRepository;
import com.arlen.persistence.repository.UserRepository;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.auth.AuthErrorCode;
import com.arlen.weberror.blog.BlogErrorCode;
import com.arlen.weberror.statistics.StatisticsErrorCode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ViewService {
    private final BlogDailyStatRepository blogDailyStatRepository;
    private final BlogRepository blogRepository;
    private final UserRepository userRepository;
    private final PostDailyStatRepository postDailyStatRepository;

    @Transactional
    public void incPageView(Long blogId){
        blogDailyStatRepository.incrementBlogView(blogId, LocalDate.now(ZoneId.of("Asia/Seoul")));
    }

    public StatsOverviewResponse getStatsOverview(Long userId, Long blogId, LocalDate from, LocalDate to){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //from to 검증
        if(from.isAfter(to)){
            throw new ApiException(StatisticsErrorCode.INVALID_STATS_DATE_RANGE);
        }

        //조회수 조회.
        List<BlogDailyStat> dailyStatList = blogDailyStatRepository
                .findByBlogIdAndStatDateBetweenOrderByStatDateAsc(blogId, from, to);

        long totalPageViews = 0;
        List<DailyPageViewResponse> daily = new ArrayList<>();

        for (BlogDailyStat stat : dailyStatList){
            totalPageViews+=stat.getPageViewCount();
            daily.add(new DailyPageViewResponse(
                    stat.getStatDate(),
                    stat.getPageViewCount()
            ));
        }

        return new StatsOverviewResponse(
                from,
                to,
                totalPageViews,
                daily
        );
    }

    @Transactional
    public void recordPostPageView(Long blogId, Long postId){
        LocalDate statDate = LocalDate.now(ZoneId.of("Asia/Seoul"));
        blogDailyStatRepository.incrementBlogView(blogId, statDate);
        postDailyStatRepository.incrementPostView(postId, statDate);
    }

    public List<StatsPostItemResponse> getPostStats(Long userId, Long blogId, LocalDate from, LocalDate to){
        //사용자 검증
        userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .filter(account-> "ACTIVE".equals(account.getStatus()))
                .orElseThrow(()-> new ApiException(AuthErrorCode.AUTHENTICATION_REQUIRED));
        //블로그 검증
        Blog blog = blogRepository.findByBlogIdAndDeletedAtIsNull(blogId)
                .orElseThrow(()-> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 owner 사용자 일치 검증
        if(!Objects.equals(blog.getOwnerUserId(), userId)){
            throw new ApiException(BlogErrorCode.BLOG_ACCESS_DENIED);
        }
        //from to 검증
        if(from.isAfter(to)){
            throw new ApiException(StatisticsErrorCode.INVALID_STATS_DATE_RANGE);
        }

        //포스트 조회수 리스트 조회
        return postDailyStatRepository
                .findPostPageViewTotals(blogId, from, to)
                .stream()
                .map(item -> new StatsPostItemResponse(
                        item.getPostId(),
                        item.getTitle(),
                        item.getPageViews()
                ))
                .toList();

    }
}
