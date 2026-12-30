-- Run with V5 writers stopped. Keep the original rows for migration verification.
ALTER TABLE design_drafts
    ADD COLUMN blocks_json jsonb NOT NULL DEFAULT '[]'::jsonb,
    ADD CONSTRAINT ck_design_drafts_blocks_array CHECK (jsonb_typeof(blocks_json) = 'array');

WITH migrated AS (
    SELECT b.design_draft_id,
           jsonb_agg(
               jsonb_build_object(
                   'key', b.block_key,
                   'parentKey', parent.block_key,
                   'type', b.block_type,
                   'layout', jsonb_build_object(
                       'x', b.pos_x, 'y', b.pos_y,
                       'width', b.width_px, 'height', b.height_px,
                       'zIndex', b.z_index, 'sortOrder', b.sort_order
                   ),
                   'props', b.props_json,
                   'mediaAssetId', b.media_asset_id,
                   'action', CASE WHEN b.action_type IS NOT NULL THEN
                       jsonb_build_object(
                           'type', b.action_type,
                           'targetDocumentId', b.target_document_id,
                           'url', b.external_url
                       )
                   END
               ) ORDER BY b.sort_order, b.design_block_id
           ) AS blocks
    FROM design_blocks b
    LEFT JOIN design_blocks parent
           ON parent.design_draft_id = b.design_draft_id
          AND parent.design_block_id = b.parent_block_id
    GROUP BY b.design_draft_id
)
UPDATE design_drafts d
SET blocks_json = migrated.blocks
FROM migrated
WHERE d.design_draft_id = migrated.design_draft_id;
