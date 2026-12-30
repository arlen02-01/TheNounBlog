-- NounBlog three-year recommendation benchmark fixture. This replaces application data.
BEGIN;
SET LOCAL TIME ZONE 'Asia/Seoul';
SET LOCAL lock_timeout = '10s';

DO $guard$
DECLARE
    versions text[];
BEGIN
    SELECT array_agg(version::text ORDER BY installed_rank)
      INTO versions FROM public.flyway_schema_history WHERE success;
    IF current_database() <> 'thenounblog_benchmark'
       OR (versions IS DISTINCT FROM ARRAY['1', '2', '3', '4', '5']
           AND versions IS DISTINCT FROM ARRAY['1', '2', '3', '4', '5', '6']
           AND versions IS DISTINCT FROM ARRAY['1', '2', '3', '4', '5', '6', '7']
           AND versions IS DISTINCT FROM ARRAY['1', '2', '3', '4', '5', '6', '7', '8']) THEN
        RAISE EXCEPTION 'Expected local thenounblog_benchmark with Flyway V1 through V5, V6, V7 or V8';
    END IF;
    EXECUTE 'TRUNCATE TABLE aggregation_status, post_view_summary, post_view_aggregation_history,
    auth_identities, blog_daily_stats, blog_publications, blog_settings,
    blog_slot_entitlements, blog_slot_orders, blog_topic_links, blogs,
    design_documents, design_drafts, design_release_documents, design_releases,
    media_assets, post_categories, post_comments, post_daily_stats, post_publications,
    post_revisions, post_tag_links, posts, tags, topics, users, visit_events
    ' || CASE WHEN versions[array_length(versions, 1)] = '8' THEN '' ELSE ', design_blocks' END
      || ' RESTART IDENTITY';
END
$guard$;

INSERT INTO aggregation_status (aggregation_type, last_aggregation_date) VALUES ('POST_VIEW', NULL);

CREATE TEMP TABLE seed_days ON COMMIT DROP AS
SELECT day_index, CURRENT_DATE - 1094 + day_index AS stat_date
FROM generate_series(0, 1094) AS days(day_index);

CREATE TEMP TABLE seed_blogs ON COMMIT DROP AS
SELECT (day_index * 5 + slot)::bigint AS blog_id, stat_date,
       slot <= 4 AS is_public
FROM seed_days CROSS JOIN generate_series(1, 5) AS slots(slot);

INSERT INTO users (user_id, email, nickname, created_at, updated_at)
SELECT blog_id, 'benchmark-' || blog_id || '@example.invalid',
       'Benchmark author ' || blog_id, stat_date + TIME '08:00', stat_date + TIME '08:00'
FROM seed_blogs ORDER BY blog_id;

INSERT INTO blogs (blog_id, owner_user_id, subdomain, name, description, visibility, created_at, updated_at)
SELECT blog_id, blog_id, 'benchmark-blog-' || blog_id, 'Benchmark blog ' || blog_id,
       'Synthetic blog for the recommendation benchmark',
       CASE WHEN is_public THEN 'PUBLIC' ELSE 'PRIVATE' END,
       stat_date + TIME '09:00', stat_date + TIME '09:00'
FROM seed_blogs ORDER BY blog_id;

INSERT INTO blog_settings (blog_id, allow_search_indexing, updated_at)
SELECT blog_id, is_public, stat_date + TIME '09:00' FROM seed_blogs ORDER BY blog_id;

INSERT INTO design_documents (design_document_id, blog_id, document_type, title, slug, is_home, created_at, updated_at)
SELECT blog_id, blog_id, 'PAGE', 'Home', 'home', TRUE, stat_date + TIME '09:00', stat_date + TIME '09:00'
FROM seed_blogs ORDER BY blog_id;

INSERT INTO design_drafts (design_document_id, updated_at)
SELECT blog_id, stat_date + TIME '09:00' FROM seed_blogs ORDER BY blog_id;

INSERT INTO design_releases (design_release_id, blog_id, release_number, published_at)
SELECT blog_id, blog_id, 1, stat_date + TIME '10:00' FROM seed_blogs WHERE is_public ORDER BY blog_id;

INSERT INTO design_release_documents (design_release_id, design_document_id, document_type, route_slug, is_home, canvas_json)
SELECT blog_id, blog_id, 'PAGE', 'home', TRUE, '{}'::jsonb FROM seed_blogs WHERE is_public ORDER BY blog_id;

INSERT INTO blog_publications (blog_id, current_release_id, updated_at)
SELECT blog_id, blog_id, stat_date + TIME '10:00' FROM seed_blogs WHERE is_public ORDER BY blog_id;

CREATE TEMP TABLE seed_posts ON COMMIT DROP AS
WITH daily_posts AS (
    SELECT day_index, stat_date, slot, (day_index * 30 + slot)::bigint AS post_id
    FROM seed_days CROSS JOIN generate_series(1, 30) AS slots(slot)
)
SELECT post_id, stat_date, slot <= 24 AS is_published,
       (CASE WHEN slot % 4 = 0 THEN day_index
             ELSE (hashtextextended(post_id::text, 20261215) & 2147483647) % (day_index + 1)
        END) * 5 + 1 + (hashtextextended(post_id::text, 20261216) & 3) AS blog_id
FROM daily_posts;

INSERT INTO posts (post_id, blog_id, author_user_id, slug, post_status, visibility, title,
                   draft_body_json, published_at, created_at, updated_at)
SELECT post_id, blog_id, blog_id, 'benchmark-post-' || post_id,
       CASE WHEN is_published THEN 'PUBLISHED' ELSE 'DRAFT' END, 'PUBLIC',
       'Benchmark post ' || post_id, jsonb_build_object('text', 'Synthetic post ' || post_id),
       CASE WHEN is_published THEN stat_date + TIME '12:00' END,
       stat_date + TIME '11:00', stat_date + TIME '12:00'
FROM seed_posts ORDER BY post_id;

INSERT INTO post_revisions (post_revision_id, post_id, revision_number, created_by_user_id,
                            title_snapshot, body_json, created_at)
SELECT post_id, post_id, 1, author_user_id, title, draft_body_json, published_at
FROM posts WHERE post_status = 'PUBLISHED' ORDER BY post_id;

INSERT INTO post_publications (post_id, current_revision_id, updated_at)
SELECT post_id, post_revision_id, created_at FROM post_revisions ORDER BY post_id;

CREATE TEMP TABLE seed_blog_visits ON COMMIT DROP AS
SELECT b.blog_id, d.stat_date,
       (1 + ((hashtextextended(b.blog_id || '/' || d.day_index, 20261218) & 2147483647) % 30))
           * CASE WHEN (hashtextextended(b.blog_id::text, 20261219) & 2147483647) % 20 = 0
                  THEN 10 ELSE 1 END AS home_views
FROM seed_blogs b
JOIN seed_days d ON d.stat_date >= b.stat_date
WHERE b.is_public
  AND (hashtextextended(b.blog_id || '/' || d.day_index, 20261217) & 2147483647) % 5 = 0;

CREATE INDEX ON seed_blog_visits (blog_id, stat_date);
ANALYZE seed_blog_visits;

INSERT INTO post_daily_stats (stat_date, post_id, page_view_count)
SELECT v.stat_date, p.post_id,
       (1 + ((hashtextextended(p.post_id || '/' || (v.stat_date - CURRENT_DATE), 20261221) & 2147483647) % 20))
           * CASE WHEN (hashtextextended(p.post_id::text, 20261222) & 2147483647) % 20 = 0
                  THEN 10 ELSE 1 END
FROM seed_posts p
JOIN seed_blog_visits v ON v.blog_id = p.blog_id AND v.stat_date >= p.stat_date
WHERE p.is_published
  AND (hashtextextended(p.post_id || '/' || (v.stat_date - CURRENT_DATE), 20261220) & 3) = 0
ORDER BY v.stat_date, p.post_id;

INSERT INTO blog_daily_stats (stat_date, blog_id, page_view_count)
SELECT v.stat_date, v.blog_id, v.home_views + COALESCE(p.post_views, 0)
FROM seed_blog_visits v
LEFT JOIN (
    SELECT s.stat_date, p.blog_id, SUM(s.page_view_count)::bigint AS post_views
    FROM post_daily_stats s JOIN posts p ON p.post_id = s.post_id
    GROUP BY s.stat_date, p.blog_id
) p ON p.stat_date = v.stat_date AND p.blog_id = v.blog_id
ORDER BY v.stat_date, v.blog_id;

ALTER TABLE users ALTER COLUMN user_id RESTART WITH 5476;
ALTER TABLE blogs ALTER COLUMN blog_id RESTART WITH 5476;
ALTER TABLE design_documents ALTER COLUMN design_document_id RESTART WITH 5476;
ALTER TABLE design_releases ALTER COLUMN design_release_id RESTART WITH 5476;
ALTER TABLE posts ALTER COLUMN post_id RESTART WITH 32851;
ALTER TABLE post_revisions ALTER COLUMN post_revision_id RESTART WITH 32851;

DO $validate$
BEGIN
    IF (SELECT count(*) FROM users) <> 5475
       OR (SELECT count(*) FROM blogs) <> 5475
       OR (SELECT count(*) FROM blog_publications) <> 4380
       OR NOT EXISTS (SELECT 1 FROM post_daily_stats WHERE stat_date = CURRENT_DATE)
       OR (SELECT count(*) FROM posts) <> 32850
       OR (SELECT count(*) FROM post_publications) <> 26280
       OR (SELECT count(*) FROM blog_daily_stats) <> 480429
       OR (SELECT sum(page_view_count) FROM blog_daily_stats) <> 22204715
       OR (SELECT count(*) FROM post_daily_stats) <> 721827
       OR (SELECT sum(page_view_count) FROM post_daily_stats) <> 11035261 THEN
       RAISE EXCEPTION 'Benchmark fixture row counts failed verification';
    END IF;

    IF EXISTS (
        SELECT 1 FROM blog_daily_stats s JOIN blogs b USING (blog_id)
        WHERE b.visibility <> 'PUBLIC' OR s.stat_date < (b.created_at AT TIME ZONE 'Asia/Seoul')::date
    ) OR EXISTS (
        SELECT 1 FROM post_daily_stats s JOIN posts p USING (post_id)
        WHERE p.post_status <> 'PUBLISHED' OR s.stat_date < (p.published_at AT TIME ZONE 'Asia/Seoul')::date
    ) THEN
       RAISE EXCEPTION 'Benchmark statistics precede publication or reference non-public content';
    END IF;
END
$validate$;

SELECT 'dataset_range' AS metric, min(stat_date)::text || ' to ' || max(stat_date)::text AS value FROM seed_days
UNION ALL SELECT 'today_rows', count(*)::text FROM post_daily_stats WHERE stat_date = CURRENT_DATE
UNION ALL SELECT 'week_rows', count(*)::text FROM post_daily_stats WHERE stat_date >= CURRENT_DATE - 6
UNION ALL SELECT 'month_rows', count(*)::text FROM post_daily_stats WHERE stat_date >= CURRENT_DATE - 29
UNION ALL SELECT 'users', count(*)::text FROM users
UNION ALL SELECT 'blogs', count(*)::text FROM blogs
UNION ALL SELECT 'public_blogs', count(*)::text FROM blog_publications
UNION ALL SELECT 'posts', count(*)::text FROM posts
UNION ALL SELECT 'published_posts', count(*)::text FROM post_publications
UNION ALL SELECT 'blog_daily_stats', count(*)::text FROM blog_daily_stats
UNION ALL SELECT 'post_daily_stats', count(*)::text FROM post_daily_stats;

ANALYZE;
COMMIT;
