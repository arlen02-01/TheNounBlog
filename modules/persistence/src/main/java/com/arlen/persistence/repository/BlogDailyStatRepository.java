package com.arlen.persistence.repository;

import com.arlen.persistence.entity.BlogDailyStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface BlogDailyStatRepository extends JpaRepository<BlogDailyStat, BlogDailyStat.Key> {
    List<BlogDailyStat> findByBlogIdAndStatDateBetweenOrderByStatDateAsc(
            Long blogId, LocalDate from, LocalDate to
    );

    @Modifying
    @Query(value = """ 
          INSERT INTO blog_daily_stats (stat_date, blog_id, page_view_count) 
          VALUES (:statDate, :blogId, 1) 
          ON CONFLICT (stat_date, blog_id) 
          DO UPDATE SET page_view_count = blog_daily_stats.page_view_count + 1 
          """, nativeQuery = true)
    void incrementBlogView (
            @Param("blogId") Long blogId,
            @Param("statDate") LocalDate statDate);
}
