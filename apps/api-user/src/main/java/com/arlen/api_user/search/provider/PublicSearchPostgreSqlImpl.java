package com.arlen.api_user.search.provider;

import com.arlen.api_user.search.SearchItemType;
import com.arlen.api_user.search.SearchScope;
import lombok.RequiredArgsConstructor;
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

    private static final String BLOG_SQL = """
            SELECT 'BLOG' AS type, b.blog_id AS id, b.name AS title,
                   b.subdomain, CAST(NULL AS varchar) AS slug
            """ + BLOG_FILTER;
    private static final String POST_SQL = """
            SELECT 'POST' AS type, p.post_id AS id, r.title_snapshot AS title,
                   b.subdomain, p.slug
            """ + POST_FILTER;

    @Override
    public List<Hit> search(String keyword, SearchScope scope, long offset, int limit) {
        String source = switch (scope) {
            case BLOG -> BLOG_SQL;
            case POST -> POST_SQL;
            case ALL -> BLOG_SQL + " UNION ALL " + POST_SQL;
        };
        String sql = source + " ORDER BY title ASC, type ASC, id ASC LIMIT :limit OFFSET :offset";

        return jdbcClient.sql(sql)
                .param("keyword", keyword)
                .param("limit", limit)
                .param("offset", offset)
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
