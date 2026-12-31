ALTER TABLE post_revisions ADD COLUMN draft_version bigint;

-- Historical revisions without a known draft version remain NULL.
UPDATE post_revisions AS r
SET draft_version = pub.published_draft_version
FROM post_publications AS pub
WHERE r.post_id = pub.post_id
  AND r.post_revision_id = pub.current_revision_id
  AND pub.published_draft_version IS NOT NULL;

ALTER TABLE post_revisions
    ADD CONSTRAINT uq_post_revisions_post_draft UNIQUE (post_id, draft_version);

ALTER TABLE post_publications DROP COLUMN published_draft_version;
