-- PostViewSummary
CREATE TABLE post_view_summary (
    post_id BIGINT PRIMARY KEY,
    views_6d BIGINT NOT NULL DEFAULT 0,
    views_29d BIGINT NOT NULL DEFAULT 0,
    views_all BIGINT NOT NULL DEFAULT 0,
    FOREIGN KEY (post_id) REFERENCES posts (post_id),
    CHECK (views_6d >= 0),
    CHECK (views_29d >= 0),
    CHECK (views_all >= 0)
);

-- AggregationStatus
CREATE TABLE aggregation_status (
    aggregation_type VARCHAR(50) PRIMARY KEY,
    last_aggregation_date DATE
);

-- PostViewAggregationHistory
CREATE TABLE post_view_aggregation_history (
    stat_date DATE NOT NULL,
    post_id BIGINT NOT NULL,
    page_view_count BIGINT NOT NULL,
    PRIMARY KEY (stat_date, post_id),
    FOREIGN KEY (post_id) REFERENCES posts (post_id),
    CHECK (page_view_count >= 0)
);

-- 3. 초기 데이터 삽입
INSERT INTO aggregation_status (
    aggregation_type,
    last_aggregation_date
) VALUES (
    'POST_VIEW',
    NULL
);
