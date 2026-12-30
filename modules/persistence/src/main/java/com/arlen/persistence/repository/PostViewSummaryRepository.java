package com.arlen.persistence.repository;

import com.arlen.persistence.entity.PostViewSummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PostViewSummaryRepository extends JpaRepository<PostViewSummary, Long> {
    String TOTALS = """
            SELECT post_id,
                   COALESCE(SUM(page_view_count) FILTER (WHERE stat_date >= CAST(:targetDate AS date) - 5), 0) AS views_6d,
                   COALESCE(SUM(page_view_count) FILTER (WHERE stat_date >= CAST(:targetDate AS date) - 28), 0) AS views_29d,
                   SUM(page_view_count) AS views_all
            FROM post_daily_stats
            WHERE stat_date <= :targetDate
            """;

    String UPSERT = """
            ON CONFLICT (post_id) DO UPDATE SET
                views_6d = EXCLUDED.views_6d,
                views_29d = EXCLUDED.views_29d,
                views_all = EXCLUDED.views_all
            """;

    @Modifying
    @Query(value = """
            INSERT INTO post_view_summary (post_id, views_6d, views_29d, views_all)
            """ + TOTALS + " GROUP BY post_id " + UPSERT, nativeQuery = true)
    int initializeSummary(@Param("targetDate") LocalDate targetDate);

    // Apply once per date, after locking the status row and repairing history through the previous day.
    @Modifying
    @Query(value = """
            WITH changes AS (
                SELECT post_id, page_view_count AS added, 0 AS expired_6d, 0 AS expired_29d
                FROM post_daily_stats
                WHERE stat_date = :targetDate
                UNION ALL
                SELECT post_id, 0, page_view_count, 0
                FROM post_view_aggregation_history
                WHERE stat_date = CAST(:targetDate AS date) - 6
                UNION ALL
                SELECT post_id, 0, 0, page_view_count
                FROM post_view_aggregation_history
                WHERE stat_date = CAST(:targetDate AS date) - 29
            ), delta AS (
                SELECT post_id, SUM(added) AS added,
                       SUM(expired_6d) AS expired_6d, SUM(expired_29d) AS expired_29d
                FROM changes
                GROUP BY post_id
            )
            INSERT INTO post_view_summary (post_id, views_6d, views_29d, views_all)
            SELECT d.post_id,
                   COALESCE(s.views_6d, 0) + d.added - d.expired_6d,
                   COALESCE(s.views_29d, 0) + d.added - d.expired_29d,
                   COALESCE(s.views_all, 0) + d.added
            FROM delta d
            LEFT JOIN post_view_summary s ON s.post_id = d.post_id
            """ + UPSERT, nativeQuery = true)
    int aggregateDaily(@Param("targetDate") LocalDate targetDate);

    @Query(value = "WITH expected AS (" + TOTALS + """
            GROUP BY post_id
            )
            SELECT COALESCE(e.post_id, s.post_id)
            FROM expected e
            FULL JOIN post_view_summary s ON s.post_id = e.post_id
            WHERE s.post_id IS NULL
               OR s.views_6d <> COALESCE(e.views_6d, 0)
               OR s.views_29d <> COALESCE(e.views_29d, 0)
               OR s.views_all <> COALESCE(e.views_all, 0)
            """, nativeQuery = true)
    List<Long> findInconsistentPostIds(@Param("targetDate") LocalDate targetDate);

    @Modifying
    @Query(value = "WITH expected AS (" + TOTALS + """
              AND post_id IN (:postIds)
            GROUP BY post_id
            )
            INSERT INTO post_view_summary (post_id, views_6d, views_29d, views_all)
            SELECT p.post_id, COALESCE(e.views_6d, 0), COALESCE(e.views_29d, 0), COALESCE(e.views_all, 0)
            FROM posts p
            LEFT JOIN expected e ON e.post_id = p.post_id
            WHERE p.post_id IN (:postIds)
            """ + UPSERT, nativeQuery = true)
    int recalculatePosts(@Param("targetDate") LocalDate targetDate, @Param("postIds") List<Long> postIds);
}
