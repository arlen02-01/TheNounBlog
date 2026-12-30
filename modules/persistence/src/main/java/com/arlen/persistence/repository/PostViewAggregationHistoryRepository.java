package com.arlen.persistence.repository;

import com.arlen.persistence.entity.PostViewAggregationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PostViewAggregationHistoryRepository extends JpaRepository<PostViewAggregationHistory, PostViewAggregationHistory.Key> {
    String INSERT_HISTORY = """
            INSERT INTO post_view_aggregation_history (stat_date, post_id, page_view_count)
            SELECT stat_date, post_id, page_view_count
            FROM post_daily_stats
            """;

    String HISTORY_WINDOW = """
            WHERE stat_date BETWEEN CAST(:targetDate AS date) - 28 AND :targetDate
            """;

    String UPSERT_HISTORY = """
            ON CONFLICT (stat_date, post_id) DO UPDATE SET page_view_count = EXCLUDED.page_view_count
            """;

    @Modifying
    @Query(value = INSERT_HISTORY + HISTORY_WINDOW + UPSERT_HISTORY, nativeQuery = true)
    int initializeHistory(@Param("targetDate") LocalDate targetDate);

    @Modifying
    @Query(value = INSERT_HISTORY + " WHERE stat_date = :targetDate " + UPSERT_HISTORY, nativeQuery = true)
    int saveDailyHistory(@Param("targetDate") LocalDate targetDate);

    @Query(value = """
            WITH original AS (
                SELECT stat_date, post_id, page_view_count
                FROM post_daily_stats
                WHERE stat_date IN (CAST(:targetDate AS date) - 6, CAST(:targetDate AS date) - 29)
            ), history AS (
                SELECT stat_date, post_id, page_view_count
                FROM post_view_aggregation_history
                WHERE stat_date IN (CAST(:targetDate AS date) - 6, CAST(:targetDate AS date) - 29)
            )
            SELECT DISTINCT COALESCE(o.post_id, h.post_id)
            FROM original o
            FULL JOIN history h ON h.stat_date = o.stat_date AND h.post_id = o.post_id
            WHERE o.page_view_count IS DISTINCT FROM h.page_view_count
            """, nativeQuery = true)
    List<Long> findMismatchedPostIds(@Param("targetDate") LocalDate targetDate);

    @Modifying
    @Query(value = """
            WITH removed AS (
                DELETE FROM post_view_aggregation_history h
                WHERE h.post_id IN (:postIds)
                  AND h.stat_date BETWEEN CAST(:targetDate AS date) - 28 AND :targetDate
                  AND NOT EXISTS (
                      SELECT 1 FROM post_daily_stats s
                      WHERE s.stat_date = h.stat_date AND s.post_id = h.post_id
                  )
            )
            """ + INSERT_HISTORY + HISTORY_WINDOW + " AND post_id IN (:postIds) " + UPSERT_HISTORY, nativeQuery = true)
    void refreshHistory(@Param("targetDate") LocalDate targetDate, @Param("postIds") List<Long> postIds);

    // Prune only after the daily subtraction has consumed the oldest history.
    @Modifying
    @Query(value = """
            DELETE FROM post_view_aggregation_history
            WHERE stat_date < CAST(:targetDate AS date) - 28
            """, nativeQuery = true)
    int deleteExpiredHistory(@Param("targetDate") LocalDate targetDate);
}
