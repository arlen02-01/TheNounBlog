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
  const state = () => sql(`SELECT r.draft_version,r.revision_number,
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
  if(cycles>1){
    const latest = state().split('|').slice(0,4)
    // Simulate pointing at an earlier release without modifying the draft.
    sql(`UPDATE post_publications SET current_revision_id=(
      SELECT post_revision_id FROM post_revisions WHERE post_id=${postId} AND revision_number=1
    ) WHERE post_id=${postId}`)
    assert.equal((await read()).title,draft.title)
    for(const reply of await Promise.all([publish(),publish(),publish()]))assert.deepEqual(reply,initial)
    assert.deepEqual(state().split('|').slice(0,4),latest)
    assert.equal((await read()).title,'Version '+cycles)
    sql(`DO $$
    BEGIN
      UPDATE post_revisions SET draft_version=${draftVersion}
      WHERE post_id=${postId} AND revision_number=2;
      RAISE EXCEPTION 'Duplicate draft version accepted';
    EXCEPTION WHEN unique_violation THEN
      IF position('uq_post_revisions_post_draft' in SQLERRM)=0 THEN RAISE; END IF;
    END $$;`)
  }
  console.log('PublishRace passed:',cycles,'versions,',cycles*4+(cycles>1?3:0),'requests')
}
