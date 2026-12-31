const assert = require('node:assert/strict')

module.exports = async function publishRace({call,tag,password,cycles,sql}) {
  const account = {email:'publish-'+tag+'@example.invalid',password}
  await call(1,'GET','/auth')
  await call(2,'POST','/auth/signup',{...account,nickname:'Publisher'})
  await call(3,'POST','/auth/login',account)
  await call(1,'GET','/auth')
  const subdomain = 'pub-'+tag
  const {id} = await call(6,'POST','/blogs/create',{subdomain,name:'Publishing',visibility:'PUBLIC'})
  const posts = '/blogs/'+id+'/posts'
  const draft = {slug:'example',title:'First',body:{text:'Hello'}}
  const {postId,draftVersion} = await call(24,'POST',posts,draft)
  assert(Number.isSafeInteger(postId))
  const url = posts+'/'+postId
  const publish = () => call(27,'POST',url+'/publish')
  const read = () => call(31,'GET','/public/blogs/'+subdomain+'/posts/example')
  const state = () => sql(`SELECT pub.published_draft_version,r.revision_number,
    (SELECT count(*) FROM post_revisions WHERE post_id=${postId}),pub.current_revision_id,pub.updated_at
    FROM post_publications pub JOIN post_revisions r ON pub.current_revision_id=r.post_revision_id
    WHERE pub.post_id=${postId} AND r.post_id=pub.post_id`)
  let initial
  for(let i=0;i<cycles;i++){
    const title = 'Version '+(i+1)
    if(i){
      await call(26,'PUT',url,{...draft,title,baseVersion:draftVersion+i-1})
      assert.equal((await read()).title,i===1 ? draft.title : 'Version '+i)
    }
    const replies = await Promise.all([publish(),publish(),publish()])
    initial ??= replies[0]
    assert.equal(initial.postStatus,'PUBLISHED')
    assert.ok(initial.publishedAt)
    for(const reply of replies)assert.deepEqual(reply,initial)
    const before = state()
    assert.deepEqual(before.split('|').slice(0,3).map(Number),[draftVersion+i,i+1,i+1])
    assert.deepEqual(await publish(),initial)
    assert.equal(state(),before)
    assert.equal((await read()).title,i ? title : draft.title)
  }
  console.log('PublishRace passed:',cycles,'versions,',cycles*4,'requests')
}
