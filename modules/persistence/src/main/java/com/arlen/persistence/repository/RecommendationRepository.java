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

    interface PopularBlogRow {
        Long getBlogId();
        String getName();
        String getSubdomain();
        Long getPageViews();
    }

    @Query(value = """ 
          SELECT p.post_id AS "postId", 
                 r.title_snapshot AS title, 
                 b.subdomain AS subdomain, 
                 p.slug AS slug, 
                 CAST(SUM(s.page_view_count) AS bigint) AS "pageViews" 
          FROM post_daily_stats s 
          JOIN posts p ON p.post_id = s.post_id 
          JOIN blogs b ON b.blog_id = p.blog_id 
          JOIN blog_settings bs ON bs.blog_id = b.blog_id 
          JOIN post_publications pub ON pub.post_id = p.post_id 
          JOIN post_revisions r ON r.post_id = pub.post_id 
                               AND r.post_revision_id = pub.current_revision_id 
          WHERE b.visibility = 'PUBLIC' 
            AND b.lifecycle_status = 'ACTIVE' 
            AND b.deleted_at IS NULL 
            AND bs.allow_search_indexing = TRUE 
            AND p.visibility = 'PUBLIC' 
            AND p.post_status = 'PUBLISHED' 
            AND p.published_at IS NOT NULL 
            AND p.deleted_at IS NULL 
            AND (CAST(:from AS date) IS NULL OR s.stat_date >= CAST(:from AS date)) 
            AND s.stat_date <= :to 
          GROUP BY p.post_id, r.title_snapshot, b.subdomain, p.slug 
          ORDER BY "pageViews" DESC, p.post_id ASC 
          LIMIT 5 
          """, nativeQuery = true)
    List<PopularPostRow> findPopularPosts(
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
