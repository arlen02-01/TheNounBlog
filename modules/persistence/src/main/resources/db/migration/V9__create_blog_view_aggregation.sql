-- BlogViewSummary
CREATE TABLE blog_view_summary (
    blog_id BIGINT PRIMARY KEY,
    views_6d BIGINT NOT NULL DEFAULT 0,
    views_29d BIGINT NOT NULL DEFAULT 0,
    views_all BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (blog_id) REFERENCES blogs (blog_id),
    CHECK (views_6d >= 0),
    CHECK (views_29d >= 0),
    CHECK (views_all >= 0)
);

-- BlogViewAggregationHistory
CREATE TABLE blog_view_aggregation_history (
    stat_date DATE NOT NULL,
    blog_id BIGINT NOT NULL,
    page_view_count BIGINT NOT NULL,
    PRIMARY KEY (stat_date, blog_id),
    FOREIGN KEY (blog_id) REFERENCES blogs (blog_id),
    CHECK (page_view_count >= 0)
);

-- 3. 초기 데이터 삽입
INSERT INTO aggregation_status (
    aggregation_type,
    last_aggregation_date
) VALUES (
    'BLOG_VIEW',
    NULL
);

CREATE INDEX idx_blog_view_summary_6d
    ON blog_view_summary (blog_id) INCLUDE (views_6d)
    WHERE views_6d > 0;

CREATE INDEX idx_blog_view_summary_29d
    ON blog_view_summary (blog_id) INCLUDE (views_29d)
    WHERE views_29d > 0;

CREATE INDEX idx_blog_daily_stats_zero_views
    ON blog_daily_stats (stat_date, blog_id)
    WHERE page_view_count = 0;
