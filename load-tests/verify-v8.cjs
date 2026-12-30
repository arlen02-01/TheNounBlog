const assert = require('node:assert/strict')

// Hash locally inside PostgreSQL so that no draft content is written to reports.
function snapshot(sql, legacy) {
  const schema = sql("select max(version::int),to_regclass('public.design_blocks') is null from flyway_schema_history where success")
  assert.equal(schema,legacy?'5|f':'8|t')
  const counts=JSON.parse(sql(`select json_build_object(
    'users',(select count(*) from users), 'blogs',(select count(*) from blogs),
    'posts',(select count(*) from posts), 'documents',(select count(*) from design_documents),
    'drafts',(select count(*) from design_drafts), 'releases',(select count(*) from design_release_documents),
    'postDays',(select count(*) from post_daily_stats),'postViews',(select sum(page_view_count) from post_daily_stats),
    'blogDays',(select count(*) from blog_daily_stats),'blogViews',(select sum(page_view_count) from blog_daily_stats),
    'blocks',(${legacy?'select count(*) from design_blocks':'select coalesce(sum(jsonb_array_length(blocks_json)),0) from design_drafts'})
    )`))
  const blocks=legacy?`select b.design_draft_id,b.block_key,p.block_key parent_key,b.block_type,
    b.pos_x,b.pos_y,b.width_px,b.height_px,b.z_index,b.sort_order,b.props_json,b.media_asset_id,
    b.action_type,b.target_document_id,b.external_url
    from design_blocks b left join design_blocks p on b.parent_block_id=p.design_block_id`
    :`select d.design_draft_id,j->>'key',j->>'parentKey',j->>'type',
    (j#>>'{layout,x}')::numeric(12,2),(j#>>'{layout,y}')::numeric(12,2),
    (j#>>'{layout,width}')::numeric(12,2),(j#>>'{layout,height}')::numeric(12,2),
    (j#>>'{layout,zIndex}')::int,(j#>>'{layout,sortOrder}')::int,j->'props',(j->>'mediaAssetId')::bigint,
    j#>>'{action,type}',(j#>>'{action,targetDocumentId}')::bigint,j#>>'{action,url}'
    from design_drafts d cross join lateral jsonb_array_elements(d.blocks_json) j`
  const hashes=sql(`select md5(row(x.*)::text) from (${blocks}) x order by 1`)
  const documents=sql(`select md5(string_agg(md5(row(design_draft_id, design_document_id, draft_version,
    schema_version,canvas_props_json,updated_at)::text),'' order by design_draft_id)) from design_drafts;
    select md5(string_agg(md5(r::text),'' order by design_release_document_id)) from design_release_documents r;`)
  return {counts,hashes,documents}
}
module.exports={snapshot}
