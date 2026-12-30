const assert=require('node:assert/strict')

async function verifyDrafts({call,draft,home,modal,assetId,block,iterations,diagnostic,sql,begin,finish,save}){
  const cases=new Map()
  const canvas={width:1440,height:10000}
  const get=(id=0)=>call(!diagnostic&&id?100+id:0,'GET',draft)
  let version=(await get()).draftVersion
  const request=blocks=>({baseVersion:version,schemaVersion:1,canvas,blocks})
  const flat=n=>Array.from({length:n},(_,i)=>block(i,'TEXT'))
  const byKey=blocks=>Object.fromEntries(blocks.map(b=>[b.key,{
    parent:b.parentKey??null,type:b.type,layout:b.layout,props:b.props,asset:b.mediaAssetId??null,
    action:b.action&&[b.action.type,b.action.targetDocumentId??null,b.action.url??null]||null
  }]))
  async function verify(blocks,id){
    const current=await get(id)
    assert.equal(current.draftVersion,version)
    assert.equal(current.documentId,home)
    assert.deepEqual(current.canvas,canvas)
    assert.equal(current.blocks.length,blocks.length)
    assert.deepEqual(byKey(current.blocks),byKey(blocks))
  }
  async function put(blocks,id=0){
    const r=await call(id,'PUT',draft,request(blocks))
    assert.equal(r.draftVersion,++version)
    await verify(blocks,id)
  }
  async function test(name,blocks){
    if(!cases.has(name))cases.set(name,cases.size+1)
    await put(blocks,cases.get(name))
  }
  async function cycle(){
    for(const n of [10,50,100,300]){
      await put([])
      await test('insert-'+n,flat(n))
    }
    await put([])
    const data=flat(50)
    data[0]=block(0,'IMAGE',assetId)
    await test('insert-media-50',data)
    await test('unchanged-media-50',data)
    data[1].props.text='Changed'
    await test('edit-one-of-50',data)
    for(const b of data)b.layout.x+=5
    await test('move-all-50',data)
    await test('delete-50',[])
    const tree=flat(50)
    tree[0]=block(0,'CONTAINER')
    for(const b of tree.slice(1))b.parentKey=tree[0].key
    tree.reverse()
    await test('insert-tree-50',tree)
    await test('unchanged-tree-50',tree)
    await test('delete-tree-50',[])
    const nested=flat(1)
    nested[0].props.style={opacity:0.75,padding:[1,2,3],enabled:true}
    await put(nested)
    await test('unchanged-nested-json',nested)
    await put([{...one,parentKey:'test1'},block(1,'CONTAINER')])
    await test('replace-parent',[{...one,parentKey:'test2'},block(2,'CONTAINER')])
    await test('detach-child',[one])
  }

  const valid=flat(3)
  valid[0].action={type:'NAVIGATE',targetDocumentId:home}
  valid[1].action={type:'OPEN_MODAL',targetDocumentId:modal}
  valid[2].action={type:'EXTERNAL_URL',url:'https://example.org/path'}
  await put(valid)
  const one=flat(1)[0]
  const invalid=[
    [409,{baseVersion:version-1}],
    [422,{schemaVersion:2}],
    [422,{blocks:[one,one]}],
    [422,{blocks:[{...one,parentKey:'missing'}]}],
    [422,{blocks:[{...one,parentKey:one.key}]}],
    [422,{blocks:[{...one,props:{text:1}}]}],
    [422,{blocks:[block(0,'IMAGE',999999999)]}],
    [422,{blocks:[{...one,action:{type:'OPEN_MODAL',targetDocumentId:home}}]}],
    [422,{blocks:[{...one,action:{type:'NAVIGATE',targetDocumentId:modal}}]}],
    [422,{blocks:[{...one,action:{type:'EXTERNAL_URL',url:'ftp://example.org'}}]}],
    [422,{blocks:[{...one,action:{type:'OPEN_MODAL'}}]}],
    [422,{blocks:[{...one,action:{type:'NAVIGATE',targetDocumentId:999999999}}]}],
    [400,{blocks:null}]
  ]
  for(const [status,patch] of invalid){
    await call(0,'PUT',draft,{...request([]),...patch},false,status)
    await verify(valid)
  }
  console.log('Invalid writes preserved draft:',invalid.length)
  if(!diagnostic)for(let i=0;i<3;i++)await cycle()
  const versionDb=sql('select max(version::int) from flyway_schema_history where success')
  if(!diagnostic){
    await put(flat(300))
    const storage=versionDb==='5'
      ? 'coalesce(sum(pg_column_size(b)),0) from design_blocks b join design_drafts d using (design_draft_id)'
      : 'pg_column_size(d.blocks_json) from design_drafts d'
    save('storage.txt',versionDb+'|'+sql('select '+storage+' where d.design_document_id='+home))
  }
  const lsn=sql("select pg_current_wal_insert_lsn()")
  begin()
  for(let i=0;i<iterations;i++){
    await cycle()
    if((i+1)%5===0)console.log('Draft cycles',i+1)
  }
  save('cases.csv','id,name\n'+[...cases].map(([name,id])=>id+','+name).join('\n'))
  save('wal-bytes.txt',sql("select pg_wal_lsn_diff(pg_current_wal_insert_lsn(),'"+lsn+"')"))
  await finish(cases)
}
module.exports=verifyDrafts
