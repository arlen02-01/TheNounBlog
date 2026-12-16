package com.arlen.api_user.search.provider;

import com.arlen.api_user.search.SearchItemType;
import com.arlen.api_user.search.SearchScope;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class PublicSearchPostgreSqlImpl implements PublicSearch {
    private final JdbcClient jdbcClient;

    private static final String BLOG_FILTER = """ 
          FROM blogs b 
          JOIN blog_settings s ON s.blog_id = b.blog_id 
          WHERE b.visibility = 'PUBLIC' 
            AND b.lifecycle_status = 'ACTIVE' 
            AND b.deleted_at IS NULL 
            AND s.allow_search_indexing = true 
            AND strpos(lower(b.name), lower(:keyword)) > 0 
          """;
    private static final String POST_FILTER = """ 
          FROM posts p 
          JOIN blogs b ON b.blog_id = p.blog_id 
          JOIN blog_settings s ON s.blog_id = b.blog_id 
          JOIN post_publications pub ON pub.post_id = p.post_id 
          JOIN post_revisions r ON r.post_id = p.post_id 
                               AND r.post_revision_id = pub.current_revision_id 
          WHERE b.visibility = 'PUBLIC' 
            AND b.lifecycle_status = 'ACTIVE' 
            AND b.deleted_at IS NULL 
            AND s.allow_search_indexing = true 
            AND p.visibility = 'PUBLIC' 
            AND p.post_status = 'PUBLISHED' 
            AND p.published_at IS NOT NULL 
            AND p.deleted_at IS NULL 
            AND strpos(lower(r.title_snapshot), lower(:keyword)) > 0 
          """;

    @Override
    public Result search(String keyword, SearchScope scope, int page, int size) {
        if (scope == SearchScope.BLOG) {
            return new Result(
                    searchBlogs(keyword, page, size),
                    countBlogs(keyword)
            );
        }
        if (scope == SearchScope.POST) {
            return new Result(searchPosts(keyword, page, size), countPosts(keyword));
        }
        return new Result(
                searchAll(keyword, page, size),
                countBlogs(keyword) + countPosts(keyword)
        );
    }

    private List<Hit> searchBlogs(String keyword, int page, int size) {
        return jdbcClient.sql(""" 
              SELECT b.blog_id, b.name, b.subdomain 
              FROM blogs b 
              JOIN blog_settings s ON s.blog_id = b.blog_id 
              WHERE b.visibility = 'PUBLIC' 
                AND b.lifecycle_status = 'ACTIVE' 
                AND b.deleted_at IS NULL 
                AND s.allow_search_indexing = true 
                AND strpos(lower(b.name), lower(:keyword)) > 0 
              ORDER BY b.name ASC, b.blog_id ASC 
              LIMIT :size OFFSET :offset 
              """)
            .param("keyword", keyword)
            .param("size", size)
            .param("offset", (long) page * size)
            .query((rs, rowNum) -> new Hit(
                    SearchItemType.BLOG,
                    rs.getLong("blog_id"),
                    rs.getString("name"),
                    rs.getString("subdomain"),
                    null
            )).list();
    }

    private long countBlogs(String keyword){
        return jdbcClient.sql(""" 
              SELECT COUNT(*) 
              FROM blogs b 
              JOIN blog_settings s ON s.blog_id = b.blog_id 
              WHERE b.visibility = 'PUBLIC' 
                AND b.lifecycle_status = 'ACTIVE' 
                AND b.deleted_at IS NULL 
                AND s.allow_search_indexing = true 
                AND strpos(lower(b.name), lower(:keyword)) > 0 
              """)
                .param("keyword", keyword)
                .query(Long.class)
                .single();
    }

    private List<Hit> searchPosts(String keyword, int page, int size) {
        return jdbcClient.sql("""
                SELECT p.post_id, r.title_snapshot AS title, b.subdomain, p.slug
                  FROM posts p
                  JOIN blogs b ON b.blog_id = p.blog_id
                  JOIN blog_settings s ON s.blog_id = b.blog_id
                  JOIN post_publications pub ON pub.post_id = p.post_id
                  JOIN post_revisions r ON r.post_id = p.post_id
                                       AND r.post_revision_id = pub.current_revision_id
                  WHERE b.visibility = 'PUBLIC'
                    AND b.lifecycle_status = 'ACTIVE'
                    AND b.deleted_at IS NULL
                    AND s.allow_search_indexing = true
                    AND p.visibility = 'PUBLIC'
                    AND p.post_status = 'PUBLISHED'
                    AND p.published_at IS NOT NULL
                    AND p.deleted_at IS NULL
                    AND strpos(lower(r.title_snapshot), lower(:keyword)) > 0
                  ORDER BY r.title_snapshot ASC, p.post_id ASC
                  LIMIT :size OFFSET :offset
                  """)
                .param("keyword", keyword)
                .param("size", size)
                .param("offset", (long) page * size)
                .query((rs, rowNum) -> new Hit(
                        SearchItemType.POST,
                        rs.getLong("post_id"),
                        rs.getString("title"),
                        rs.getString("subdomain"),
                        rs.getString("slug")
                ))
                .list();
    }

    private long countPosts(String keyword) {
        return jdbcClient.sql(""" 
                        SELECT COUNT(*) 
                        FROM posts p 
                        JOIN blogs b ON b.blog_id = p.blog_id 
                        JOIN blog_settings s ON s.blog_id = b.blog_id 
                        JOIN post_publications pub ON pub.post_id = p.post_id 
                        JOIN post_revisions r ON r.post_id = p.post_id 
                        AND r.post_revision_id = pub.current_revision_id
                        WHERE b.visibility = 'PUBLIC'
                        AND b.lifecycle_status = 'ACTIVE'
                        AND b.deleted_at IS NULL
                        AND s.allow_search_indexing = true
                        AND p.visibility = 'PUBLIC'
                        AND p.post_status = 'PUBLISHED'
                        AND p.published_at IS NOT NULL
                        AND p.deleted_at IS NULL
                        AND strpos(lower(r.title_snapshot), lower(:keyword)) > 0
                        """)
                .param("keyword", keyword)
                .query(Long.class)
                .single();
    }

    private List<Hit> searchAll(String keyword, int page, int size) {
        String sql = """ 
          SELECT type, id, title, subdomain, slug 
          FROM ( 
              SELECT 'BLOG' AS type, b.blog_id AS id, b.name AS title, 
                     b.subdomain, CAST(NULL AS varchar) AS slug 
              %s 
              UNION ALL 
              SELECT 'POST' AS type, p.post_id AS id, r.title_snapshot AS title, 
                     b.subdomain, p.slug 
              %s 
          ) AS results 
          ORDER BY title ASC, type ASC, id ASC 
          LIMIT :size OFFSET :offset 
          """.formatted(BLOG_FILTER, POST_FILTER);

        return jdbcClient.sql(sql)
                .param("keyword", keyword)
                .param("size", size)
                .param("offset", (long) page * size)
                .query((rs, rowNum) -> new Hit(
                        SearchItemType.valueOf(rs.getString("type")),
                        rs.getLong("id"),
                        rs.getString("title"),
                        rs.getString("subdomain"),
                        rs.getString("slug")
                ))
                .list();
    }
}
