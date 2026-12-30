const assert=require('node:assert/strict')

// Only called for the suite's private V5 clone, before Flyway runs.
function seed(sql){
  sql(`
    insert into media_assets(media_asset_id,blog_id,uploaded_by_user_id,object_key,mime_type,byte_size)
    values (88888,1,1,'migration-fixture','image/png',68);
    update design_drafts set draft_version=9,canvas_props_json='{"width":1440}' where design_document_id=1;
    insert into design_blocks(design_block_id,design_draft_id,block_key,block_type,width_px,height_px,props_json,sort_order)
    select 88888,design_draft_id,'box','CONTAINER',300,90,'{}',1 from design_drafts where design_document_id=1;
    insert into design_blocks(design_draft_id,block_key,block_type,parent_block_id,pos_x,width_px,height_px,
                              props_json,media_asset_id,action_type,target_document_id,sort_order)
    select design_draft_id,'photo','IMAGE',88888,12.75,100,50,'{"nested":[1,true]}',88888,'NAVIGATE',1,0
    from design_drafts where design_document_id=1;`)
}
function check(sql){
  const row=JSON.parse(sql(`select jsonb_build_array(draft_version,canvas_props_json,blocks_json)
      from design_drafts where design_document_id=1`))
  assert.deepEqual(row,[9,{width:1440},[
    {key:'photo',parentKey:'box',type:'IMAGE',layout:{x:12.75,y:0,width:100,height:50,zIndex:0,sortOrder:0},
      props:{nested:[1,true]},mediaAssetId:88888,action:{type:'NAVIGATE',targetDocumentId:1,url:null}},
    {key:'box',parentKey:null,type:'CONTAINER',layout:{x:0,y:0,width:300,height:90,zIndex:0,sortOrder:1},
      props:{},mediaAssetId:null,action:null}
  ]])
  assert.equal(sql('select blocks_json from design_drafts where design_document_id=2'),'[]')
  assert.equal(sql("select to_regclass('public.design_blocks') is null"),'t')
  assert.equal(sql('select blocks_json from design_release_documents where design_document_id=1'),'[]')
  console.log('V5 draft conversion and release isolation passed')
}
async function lifecycle({call,draft,docs,modal,block,pub}){
  const get=()=>call(0,'GET',draft)
  const current=await get()
  const write=(baseVersion,blocks)=>call(0,'PUT',draft,{baseVersion,blocks,canvas:{},schemaVersion:1})
  const item=block(1,'TEXT')
  item.action={type:'OPEN_MODAL',targetDocumentId:modal}
  delete item.layout.zIndex
  delete item.layout.sortOrder
  const race=await Promise.allSettled([write(current.draftVersion,[item]),write(current.draftVersion,[item])])
  assert.equal(race.filter(x=>x.status==='fulfilled').length,1)
  assert.match(race.find(x=>x.status==='rejected').reason.message,/HTTP 409/)
  const saved=await get()
  assert.equal(saved.draftVersion,current.draftVersion+1)
  assert.equal(saved.blocks[0].layout.zIndex,0)
  assert.equal(saved.blocks[0].layout.sortOrder,0)
  const denied=await call(0,'DELETE',docs+'/'+modal,undefined,false,409)
  assert.equal(denied.code,'DESIGN_DOCUMENT_IN_USE')
  await write(saved.draftVersion,[])
  assert.equal((await get()).blocks.length,0)
  const page=await call(0,'GET',pub+'/pages/home',undefined,true)
  assert.equal(page.blocks.length,50)
  console.log('Concurrent save, defaults, document reference and release isolation passed')
}
module.exports={seed,check,lifecycle}
