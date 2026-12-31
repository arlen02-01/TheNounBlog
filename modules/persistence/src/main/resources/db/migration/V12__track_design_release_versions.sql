ALTER TABLE blogs ADD COLUMN design_version bigint NOT NULL DEFAULT 1;
ALTER TABLE design_releases ADD COLUMN design_version bigint;

-- Reuse the current release only when the entire active document set matches.
UPDATE design_releases AS r
SET design_version = 1
FROM blog_publications AS pub
WHERE r.blog_id = pub.blog_id AND r.design_release_id = pub.current_release_id
  AND EXISTS (SELECT 1 FROM design_documents d
              WHERE d.blog_id = r.blog_id AND d.deleted_at IS NULL AND d.is_home)
  AND NOT EXISTS (
      SELECT 1 FROM design_documents d
      LEFT JOIN design_drafts t ON t.design_document_id = d.design_document_id
      LEFT JOIN design_release_documents s ON s.design_release_id = r.design_release_id
          AND s.design_document_id = d.design_document_id
      WHERE d.blog_id = r.blog_id AND d.deleted_at IS NULL
        AND (t.design_draft_id IS NULL OR s.design_release_document_id IS NULL
          OR s.document_type <> d.document_type OR s.route_slug IS DISTINCT FROM d.slug
          OR s.is_home <> d.is_home OR s.schema_version <> t.schema_version
          OR s.canvas_json <> COALESCE(t.canvas_props_json, '{}'::jsonb)
          OR s.blocks_json <> t.blocks_json)
  )
  AND NOT EXISTS (
      SELECT 1 FROM design_release_documents s
      JOIN design_documents d ON d.design_document_id = s.design_document_id
      WHERE s.design_release_id = r.design_release_id
        AND (d.blog_id <> r.blog_id OR d.deleted_at IS NOT NULL)
  );

ALTER TABLE design_releases
    ADD CONSTRAINT uq_design_releases_blog_version UNIQUE (blog_id, design_version);
