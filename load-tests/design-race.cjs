const assert = require('node:assert/strict')

module.exports = async function designRace({call,tag,password,cycles,sql,block}) {
  const account = {email:'design-'+tag+'@example.invalid',password}
  await call(1,'GET','/auth')
  await call(2,'POST','/auth/signup',{...account,nickname:'Designer'})
  await call(3,'POST','/auth/login',account)
  await call(1,'GET','/auth')
  const subdomain = 'design-'+tag
  const {id,homeDocumentId} = await call(6,'POST','/blogs/create',{subdomain,name:'Design',visibility:'PUBLIC'})
  assert(Number.isSafeInteger(id))
  const blog = '/blogs/'+id, docs = blog+'/documents'
  const publish = (releaseNote='Test') => call(19,'POST',blog+'/design/publish',{releaseNote})
  const state = () => sql(`SELECT b.design_version,r.design_version,r.release_number,
    p.current_release_id,(SELECT count(*) FROM design_releases WHERE blog_id=b.blog_id),
    (SELECT count(*) FROM design_release_documents WHERE design_release_id=p.current_release_id)
    FROM blogs b JOIN blog_publications p USING(blog_id)
    JOIN design_releases r ON r.design_release_id=p.current_release_id WHERE b.blog_id=${id}`)
  let number=0, version=1
  async function check(documentCount){
    const replies = await Promise.all([publish(),publish(),publish()])
    const first = replies[0]
    assert.equal(first.releaseNumber,++number)
    for(const response of replies)assert.deepEqual(response,first)
    assert.deepEqual(await publish('Retry'),first)
    assert.deepEqual(state().split('|').map(Number),[version,version,number,first.releaseId,number,documentCount])
    return first
  }
  const original = await check(1)
  const page = await call(14,'POST',docs,{type:'PAGE',title:'More',slug:'more'})
  version++
  const second = await check(2)
  const path = docs+'/'+page.documentId
  await call(15,'PATCH',path,{title:'Label',slug:'more'})
  assert.deepEqual(await publish(),second)
  await call(15,'PATCH',path,{title:'Label',slug:'changed'})
  version++
  await check(2)
  const modal = await call(14,'POST',docs,{type:'MODAL',title:'Popup'})
  version++
  await check(3)
  for(let i=0;i<cycles;i++){
    const draft = docs+'/'+[homeDocumentId,page.documentId,modal.documentId][i%3]+'/draft'
    const {draftVersion} = await call(17,'GET',draft)
    const payload = {baseVersion:draftVersion,schemaVersion:1,canvas:{width:1440,height:3000},blocks:[block(i,'TEXT')]}
    await call(18,'PUT',draft,payload)
    await call(0,'PUT',draft,payload,false,409)
    version++
    await check(3)
  }
  await call(16,'DELETE',docs+'/'+modal.documentId)
  version++
  const latest = await check(2)
  const before = state()
  assert(Number.isSafeInteger(original.releaseId))
  sql('UPDATE blog_publications SET current_release_id='+original.releaseId+' WHERE blog_id='+id)
  for(const response of await Promise.all([publish(),publish(),publish()]))assert.deepEqual(response,latest)
  assert.equal(state(),before)
  const visible = await call(0,'GET','/public/blogs/'+subdomain+'/pages/changed')
  assert.equal(visible.releaseNumber,number)
  await call(0,'GET','/public/blogs/'+subdomain+'/modals/'+modal.documentId,undefined,false,404)
  console.log('DesignRace passed:',number,'versions,',number*4+4,'publish requests')
}
