package com.arlen.persistence.repository;

import com.arlen.persistence.entity.PostDailyStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PostDailyStatRepository extends JpaRepository<PostDailyStat,PostDailyStat.Key> {
    @Query(""" 
          select coalesce(sum(stat.pageViewCount), 0) 
          from PostDailyStat stat 
          where stat.postId = :postId 
          """)
    long sumPageViewsByPostId(@Param("postId") Long postId);

    @Modifying
    @Query(value = """ 
              INSERT INTO post_daily_stats (stat_date, post_id, page_view_count) 
              VALUES (:statDate, :postId, 1) 
              ON CONFLICT (stat_date, post_id) 
              DO UPDATE SET page_view_count = post_daily_stats.page_view_count + 1 
              """, nativeQuery = true)
    void incrementPostView(
            @Param("postId") Long postId,
            @Param("statDate") LocalDate statDate
    );

    @Query(""" 
          select p.postId as postId, 
                 p.title as title, 
                 sum(s.pageViewCount) as pageViews 
          from PostDailyStat s 
          join Post p on p.postId = s.postId 
          where p.blogId = :blogId 
            and p.deletedAt is null 
            and s.statDate between :from and :to 
          group by p.postId, p.title 
          order by sum(s.pageViewCount) desc, p.postId asc 
          """)
    List<statsPostItem> findPostPageViewTotals(
            @Param("blogId") Long blogId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );
    interface statsPostItem{
        Long getPostId();
        String getTitle();
        Long getPageViews();
    }
}
