ALTER TABLE post_publications ADD COLUMN published_draft_version bigint;

-- Only mark a legacy draft as published if its snapshot still matches.
UPDATE post_publications AS pub
SET published_draft_version = p.draft_version
FROM posts AS p
JOIN post_revisions AS r ON r.post_id = p.post_id
WHERE pub.post_id = p.post_id
  AND pub.current_revision_id = r.post_revision_id
  AND p.title = r.title_snapshot
  AND p.summary IS NOT DISTINCT FROM r.summary_snapshot
  AND p.draft_body_json = r.body_json;
