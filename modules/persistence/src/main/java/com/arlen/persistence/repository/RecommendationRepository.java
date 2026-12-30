package com.arlen.persistence.repository;

import com.arlen.persistence.entity.Blog;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface RecommendationRepository extends Repository<Blog, Long> {

    @Query(value = """ 
              SELECT b.blog_id AS "blogId", 
                     b.name AS name, 
                     b.subdomain AS subdomain, 
                     CAST(SUM(s.page_view_count) AS bigint) AS "pageViews" 
              FROM blog_daily_stats s 
              JOIN blogs b ON b.blog_id = s.blog_id 
              JOIN blog_settings bs ON bs.blog_id = b.blog_id 
              JOIN blog_publications bp ON bp.blog_id = b.blog_id 
              WHERE b.visibility = 'PUBLIC' 
                AND b.lifecycle_status = 'ACTIVE' 
                AND b.deleted_at IS NULL 
                AND bs.allow_search_indexing = TRUE 
                AND (CAST(:from AS date) IS NULL OR s.stat_date >= CAST(:from AS date)) 
                AND s.stat_date <= :to 
                AND EXISTS ( 
                    SELECT 1 
                    FROM design_release_documents d 
                    WHERE d.design_release_id = bp.current_release_id 
                      AND d.document_type = 'PAGE' 
                      AND d.is_home = TRUE 
                ) 
              GROUP BY b.blog_id, b.name, b.subdomain 
              ORDER BY "pageViews" DESC, b.blog_id ASC 
              LIMIT 5 
              """, nativeQuery = true)
    List<PopularBlogRow> findPopularBlogs(
            @Param("from")LocalDate from,
            @Param("to")LocalDate to
            );

    // Use one snapshot for the cutoff and counts. Only one branch contributes rows.
    @Query(value = """
            WITH requested AS (
                SELECT CAST(:from AS date) AS start_date, CAST(:to AS date) AS end_date
            ),
            ready AS (
                SELECT EXISTS (
                    SELECT 1 FROM aggregation_status a, requested r
                    WHERE a.aggregation_type = 'BLOG_VIEW'
                      AND a.last_aggregation_date = r.end_date - 1
                      AND (r.start_date IS NULL OR r.end_date - r.start_date IN (6, 29))
                ) AS use_summary
            ),
            period_summary AS (
                SELECT blog_id, views_6d AS page_views
                FROM blog_view_summary
                WHERE views_6d > 0 AND (SELECT end_date - start_date FROM requested) = 6
                UNION ALL
                SELECT blog_id, views_29d AS page_views
                FROM blog_view_summary
                WHERE views_29d > 0 AND (SELECT end_date - start_date FROM requested) = 29
                UNION ALL
                SELECT blog_id, views_all AS page_views
                FROM blog_view_summary
                WHERE views_all > 0 AND (SELECT start_date FROM requested) IS NULL
            ),
            historical AS (
                SELECT blog_id, page_views FROM period_summary
                UNION ALL
                -- Keep zero-only entries eligible just as in the original GROUP BY.
                SELECT DISTINCT z.blog_id, 0
                FROM blog_daily_stats z
                WHERE z.page_view_count = 0
                  AND z.stat_date >= COALESCE((SELECT start_date FROM requested), DATE '-infinity')
                  AND z.stat_date < (SELECT end_date FROM requested)
                  AND NOT EXISTS (SELECT 1 FROM period_summary p WHERE p.blog_id = z.blog_id)
            ),
            blog_views AS (
                SELECT COALESCE(s.blog_id, d.blog_id) AS blog_id,
                       COALESCE(s.page_views, 0) + COALESCE(d.page_view_count, 0) AS page_views
                FROM historical s
                FULL OUTER JOIN (
                    SELECT blog_id, page_view_count
                    FROM blog_daily_stats
                    WHERE stat_date = (SELECT end_date FROM requested)
                ) d ON d.blog_id = s.blog_id
                WHERE (SELECT use_summary FROM ready)

                UNION ALL

                SELECT blog_id, CAST(SUM(page_view_count) AS bigint) AS page_views
                FROM blog_daily_stats
                WHERE NOT (SELECT use_summary FROM ready)
                  AND stat_date >= COALESCE((SELECT start_date FROM requested), DATE '-infinity')
                  AND stat_date <= (SELECT end_date FROM requested)
                GROUP BY blog_id
            )
              SELECT b.blog_id AS "blogId",
                     b.name AS name,
                     b.subdomain AS subdomain,
                     s.page_views AS "pageViews"
              FROM blog_views s
              JOIN blogs b ON b.blog_id = s.blog_id
              JOIN blog_settings bs ON bs.blog_id = b.blog_id
              JOIN blog_publications bp ON bp.blog_id = b.blog_id
              WHERE b.visibility = 'PUBLIC'
                AND b.lifecycle_status = 'ACTIVE'
                AND b.deleted_at IS NULL
                AND bs.allow_search_indexing = TRUE
                AND EXISTS (
                    SELECT 1
                    FROM design_release_documents d
                    WHERE d.design_release_id = bp.current_release_id
                      AND d.document_type = 'PAGE'
                      AND d.is_home = TRUE
                )
              ORDER BY "pageViews" DESC, b.blog_id ASC
              LIMIT 5
              """, nativeQuery = true)
    List<PopularBlogRow> findPopularBlogsBySummary(
            @Param("from")LocalDate from,
            @Param("to")LocalDate to
            );

    interface PopularBlogRow {

        Long getBlogId();
        String getName();
        String getSubdomain();
        Long getPageViews();
    }

    @Query(value = """
            WITH post_views AS (
                SELECT s.post_id,
                       CAST(SUM(s.page_view_count) AS bigint) AS page_views
                FROM post_daily_stats s
                WHERE (CAST(:from AS date) IS NULL
                       OR s.stat_date >= CAST(:from AS date))
                  AND s.stat_date <= :to
                GROUP BY s.post_id
            ),
            top_posts AS (
                SELECT p.post_id,
                       p.slug,
                       b.subdomain,
                       pub.current_revision_id,
                       s.page_views
                FROM post_views s
                JOIN posts p ON p.post_id = s.post_id
                JOIN blogs b ON b.blog_id = p.blog_id
                JOIN blog_settings bs ON bs.blog_id = b.blog_id
                JOIN post_publications pub ON pub.post_id = p.post_id
                WHERE b.visibility = 'PUBLIC'
                  AND b.lifecycle_status = 'ACTIVE'
                  AND b.deleted_at IS NULL
                  AND bs.allow_search_indexing = TRUE
                  AND p.visibility = 'PUBLIC'
                  AND p.post_status = 'PUBLISHED'
                  AND p.published_at IS NOT NULL
                  AND p.deleted_at IS NULL
                ORDER BY s.page_views DESC, p.post_id ASC
                LIMIT 5
            )
            SELECT t.post_id AS "postId",
                   r.title_snapshot AS title,
                   t.subdomain AS subdomain,
                   t.slug AS slug,
                   t.page_views AS "pageViews"
            FROM top_posts t
            JOIN post_revisions r ON r.post_id = t.post_id
                                 AND r.post_revision_id = t.current_revision_id
            ORDER BY t.page_views DESC, t.post_id ASC
            """, nativeQuery = true)
    List<PopularPostRow> findPopularPosts(
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    // Use one snapshot for the cutoff and counts. Only one branch contributes rows.
    @Query(value = """
            WITH requested AS (
                SELECT CAST(:from AS date) AS start_date, CAST(:to AS date) AS end_date
            ),
            ready AS (
                SELECT EXISTS (
                    SELECT 1 FROM aggregation_status a, requested r
                    WHERE a.aggregation_type = 'POST_VIEW'
                      AND a.last_aggregation_date = r.end_date - 1
                      AND (r.start_date IS NULL OR r.end_date - r.start_date IN (6, 29))
                ) AS use_summary
            ),
            period_summary AS (
                SELECT post_id, views_6d AS page_views
                FROM post_view_summary
                WHERE views_6d > 0 AND (SELECT end_date - start_date FROM requested) = 6
                UNION ALL
                SELECT post_id, views_29d AS page_views
                FROM post_view_summary
                WHERE views_29d > 0 AND (SELECT end_date - start_date FROM requested) = 29
                UNION ALL
                SELECT post_id, views_all AS page_views
                FROM post_view_summary
                WHERE views_all > 0 AND (SELECT start_date FROM requested) IS NULL
            ),
            post_views AS (
                SELECT COALESCE(s.post_id, d.post_id) AS post_id,
                       COALESCE(s.page_views, 0) + COALESCE(d.page_view_count, 0) AS page_views
                FROM period_summary s
                FULL OUTER JOIN (
                    SELECT post_id, page_view_count
                    FROM post_daily_stats
                    WHERE stat_date = (SELECT end_date FROM requested)
                ) d ON d.post_id = s.post_id
                WHERE (SELECT use_summary FROM ready)

                UNION ALL

                SELECT post_id, CAST(SUM(page_view_count) AS bigint) AS page_views
                FROM post_daily_stats
                WHERE NOT (SELECT use_summary FROM ready)
                  AND stat_date >= COALESCE((SELECT start_date FROM requested), DATE '-infinity')
                  AND stat_date <= (SELECT end_date FROM requested)
                GROUP BY post_id
            ),
            top_posts AS (
                SELECT p.post_id,
                       p.slug,
                       b.subdomain,
                       pub.current_revision_id,
                       s.page_views
                FROM post_views s
                JOIN posts p ON p.post_id = s.post_id
                JOIN blogs b ON b.blog_id = p.blog_id
                JOIN blog_settings bs ON bs.blog_id = b.blog_id
                JOIN post_publications pub ON pub.post_id = p.post_id
                WHERE s.page_views > 0
                  AND b.visibility = 'PUBLIC'
                  AND b.lifecycle_status = 'ACTIVE'
                  AND b.deleted_at IS NULL
                  AND bs.allow_search_indexing = TRUE
                  AND p.visibility = 'PUBLIC'
                  AND p.post_status = 'PUBLISHED'
                  AND p.published_at IS NOT NULL
                  AND p.deleted_at IS NULL
                ORDER BY s.page_views DESC, p.post_id ASC
                LIMIT 5
            )
            SELECT t.post_id AS "postId",
                   r.title_snapshot AS title,
                   t.subdomain AS subdomain,
                   t.slug AS slug,
                   t.page_views AS "pageViews"
            FROM top_posts t
            JOIN post_revisions r ON r.post_id = t.post_id
                                 AND r.post_revision_id = t.current_revision_id
            ORDER BY t.page_views DESC, t.post_id ASC
            """, nativeQuery = true)
    List<PopularPostRow> findPopularPostsBySummary(
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );

    interface PopularPostRow {
        Long getPostId();
        String getTitle();
        String getSubdomain();
        String getSlug();
        Long getPageViews();
    }
}
