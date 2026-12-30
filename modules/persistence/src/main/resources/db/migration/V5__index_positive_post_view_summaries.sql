CREATE INDEX idx_post_view_summary_6d
    ON post_view_summary (post_id) INCLUDE (views_6d)
    WHERE views_6d > 0;

CREATE INDEX idx_post_view_summary_29d
    ON post_view_summary (post_id) INCLUDE (views_29d)
    WHERE views_29d > 0;
