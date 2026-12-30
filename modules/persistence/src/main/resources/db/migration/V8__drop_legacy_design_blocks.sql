-- V6 migrated the block arrays. Later saves and deletions only update blocks_json.
-- Do not replay stale V5 rows over newer drafts. Refuse unexpected dependencies.
DROP TABLE design_blocks;
