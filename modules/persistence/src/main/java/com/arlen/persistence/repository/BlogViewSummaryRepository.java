package com.arlen.persistence.repository;

import com.arlen.persistence.entity.BlogViewSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface BlogViewSummaryRepository extends JpaRepository<BlogViewSummary, Long> {
    String TOTALS = """
            SELECT blog_id,
                   COALESCE(SUM(page_view_count) FILTER (WHERE stat_date >= CAST(:targetDate AS date) - 5), 0) AS views_6d,
                   COALESCE(SUM(page_view_count) FILTER (WHERE stat_date >= CAST(:targetDate AS date) - 28), 0) AS views_29d,
                   SUM(page_view_count) AS views_all
            FROM blog_daily_stats
            WHERE stat_date <= :targetDate
            """;

    String UPSERT = """
            ON CONFLICT (blog_id) DO UPDATE SET
                views_6d = EXCLUDED.views_6d,
                views_29d = EXCLUDED.views_29d,
                views_all = EXCLUDED.views_all
            """;

    @Modifying
    @Query(value = """
            INSERT INTO blog_view_summary (blog_id, views_6d, views_29d, views_all)
            """ + TOTALS + " GROUP BY blog_id " + UPSERT, nativeQuery = true)
    int initializeSummary(@Param("targetDate") LocalDate targetDate);

    // Apply once per date, after locking the status row and repairing history through the previous day.
    @Modifying
    @Query(value = """
            WITH changes AS (
                SELECT blog_id, page_view_count AS added, 0 AS expired_6d, 0 AS expired_29d
                FROM blog_daily_stats
                WHERE stat_date = :targetDate
                UNION ALL
                SELECT blog_id, 0, page_view_count, 0
                FROM blog_view_aggregation_history
                WHERE stat_date = CAST(:targetDate AS date) - 6
                UNION ALL
                SELECT blog_id, 0, 0, page_view_count
                FROM blog_view_aggregation_history
                WHERE stat_date = CAST(:targetDate AS date) - 29
            ), delta AS (
                SELECT blog_id, SUM(added) AS added,
                       SUM(expired_6d) AS expired_6d, SUM(expired_29d) AS expired_29d
                FROM changes
                GROUP BY blog_id
            )
            INSERT INTO blog_view_summary (blog_id, views_6d, views_29d, views_all)
            SELECT d.blog_id,
                   COALESCE(s.views_6d, 0) + d.added - d.expired_6d,
                   COALESCE(s.views_29d, 0) + d.added - d.expired_29d,
                   COALESCE(s.views_all, 0) + d.added
            FROM delta d
            LEFT JOIN blog_view_summary s ON s.blog_id = d.blog_id
            """ + UPSERT, nativeQuery = true)
    int aggregateDaily(@Param("targetDate") LocalDate targetDate);

    @Query(value = "WITH expected AS (" + TOTALS + """
            GROUP BY blog_id
            )
            SELECT COALESCE(e.blog_id, s.blog_id)
            FROM expected e
            FULL JOIN blog_view_summary s ON s.blog_id = e.blog_id
            WHERE s.blog_id IS NULL
               OR s.views_6d <> COALESCE(e.views_6d, 0)
               OR s.views_29d <> COALESCE(e.views_29d, 0)
               OR s.views_all <> COALESCE(e.views_all, 0)
            """, nativeQuery = true)
    List<Long> findInconsistentBlogIds(@Param("targetDate") LocalDate targetDate);

    @Modifying
    @Query(value = "WITH expected AS (" + TOTALS + """
              AND blog_id IN (:blogIds)
            GROUP BY blog_id
            )
            INSERT INTO blog_view_summary (blog_id, views_6d, views_29d, views_all)
            SELECT p.blog_id, COALESCE(e.views_6d, 0), COALESCE(e.views_29d, 0), COALESCE(e.views_all, 0)
            FROM blogs p
            LEFT JOIN expected e ON e.blog_id = p.blog_id
            WHERE p.blog_id IN (:blogIds)
            """ + UPSERT, nativeQuery = true)
    int recalculateBlogs(@Param("targetDate") LocalDate targetDate, @Param("blogIds") List<Long> blogIds);
}
