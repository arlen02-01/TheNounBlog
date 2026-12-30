const assert=require('node:assert/strict')

// Runs only against the suite-owned clone.
module.exports=async function catalogChecks({call,draft,block,sql,base,docs}){
  const route='/block-definitions'
  const get=()=>call(0,'GET',draft)
  const catalog=()=>call(0,'GET',route)
  const publicResponse=await fetch(base+route,{redirect:'manual'})
  assert.equal(publicResponse.status,401)
  const entries=await catalog()
  assert.deepEqual(entries.map(d=>d.code),['TEXT','BUTTON','SHAPE','POST_LIST','IMAGE','CONTAINER'])
  const item=block(9,'BUTTON')
  const body=(blocks,d)=>({blocks,baseVersion:d.draftVersion,canvas:{},schemaVersion:1})
  async function write(blocks){
    await call(0,'PUT',draft,body(blocks,await get()))
    return get()
  }
  async function reject(blocks,code){
    const before=await get()
    const problem=await call(0,'PUT',draft,body(blocks,before),false,422)
    assert.equal(problem.code,code)
    assert.deepEqual(await get(),before)
  }

  const legacyParent={...block(1,'TEXT'),props:{text:'legacy',previousSetting:true}}
  const legacyChild={...block(2,'TEXT'),parentKey:legacyParent.key}
  const legacyDocument=(await get()).documentId
  assert.ok(Number.isSafeInteger(legacyDocument))
  sql("update design_drafts set blocks_json='"+JSON.stringify([legacyParent,legacyChild])+
    "'::jsonb where design_document_id="+legacyDocument)
  const preserved=await write([legacyParent,legacyChild])
  assert.equal(preserved.blocks[0].props.previousSetting,true)
  await reject([{...legacyParent,props:{previousSetting:false}},legacyChild],'INVALID_BLOCK_PROPS')
  await reject([legacyParent,legacyChild,{...legacyChild,key:'another'}],'BLOCK_CHILDREN_NOT_ALLOWED')

  const seeded = entries.map((d,i)=>({...block(i,d.rendererType),definitionCode:d.code,
    definitionVersion:d.version,props:d.defaultProps}))
  assert.equal((await write(seeded)).blocks.length,6)
  const legacy=(await write([item])).blocks[0]
  assert.equal(legacy.definitionCode,'BUTTON')
  assert.equal(legacy.definitionVersion,1)
  for(const patch of [{definitionCode:'TEXT'},{definitionVersion:1},{definitionCode:'UNKNOWN',definitionVersion:1},
    {definitionCode:'IMAGE',definitionVersion:1},{definitionCode:'BUTTON',definitionVersion:999}])
    await reject([{...item,...patch}],'INVALID_BLOCK_DEFINITION')
  for(const props of [{unknown:1},{text:7},{fontSize:121},{fontSize:7},{fontSize:8.1},{color:'red'},
    {textAlign:'bad'},{textVertical:null},{text:'x'.repeat(50001)}])
    await reject([{...item,props}],'INVALID_BLOCK_PROPS')
  const child={...block(10,'TEXT'),parentKey:item.key}
  await reject([item,child],'BLOCK_CHILDREN_NOT_ALLOWED')
  await write([child,block(9,'CONTAINER')])
  await reject([{...block(1,'TEXT'),props:{style:{padding:[1,2,-1]}}}],'INVALID_BLOCK_PROPS')

  sql(`insert into block_definitions(code,version,renderer_type,name,category,sort_order,
      default_layout,default_props,props_schema)
    values ('BUTTON_TEST',1,'BUTTON','Test','BASIC',0,'{"width":180,"height":36}',
      '{"text":"first"}','{"type":"object","required":["text"],"properties":{"text":{"type":"string"}},"additionalProperties":false}')`)
  const custom=(await catalog())[0]
  assert.equal(custom.code,'BUTTON_TEST')
  const preset={...item,definitionCode:custom.code,definitionVersion:1,props:custom.defaultProps}
  await reject([{...preset,props:{}}],'INVALID_BLOCK_PROPS')
  await write([preset])
  sql(`update block_definitions set is_active=false where code='BUTTON_TEST';
    insert into block_definitions(code,version,renderer_type,name,category,sort_order,default_layout,default_props,props_schema)
    select code,2,renderer_type,name,category,sort_order,default_layout,'{"text":"second"}',props_schema
    from block_definitions where code='BUTTON_TEST' and version=1`)
  assert.deepEqual((await catalog()).filter(d=>d.code===custom.code).map(d=>d.version),[2])
  assert.equal((await get()).blocks[0].props.text,'first')
  await write([{...preset,props:{text:'edited'}}])
  await reject([preset,{...preset,key:'new-key'}],'INACTIVE_BLOCK_DEFINITION')
  await write([preset,{...preset,key:'new-key',definitionVersion:2,props:{text:'second'}}])
  await call(0,'POST',docs.replace(/\/documents$/,'')+'/design/publish',{releaseNote:'Catalog'})
  await write([])
  await reject([preset],'INACTIVE_BLOCK_DEFINITION')
  console.log('Catalog versions, defaults, compatibility, permissions and rollback passed')
}
