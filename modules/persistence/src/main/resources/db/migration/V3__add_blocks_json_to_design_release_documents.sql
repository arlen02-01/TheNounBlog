ALTER TABLE design_release_documents
    ADD COLUMN blocks_json jsonb NOT NULL DEFAULT '[]'::jsonb;
