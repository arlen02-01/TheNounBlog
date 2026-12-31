const assert = require('node:assert/strict')

// Each pair uses a fresh category. Explicit orders check both legal outcomes
// even when the local scheduler consistently favours one request.
module.exports = async function categoryRace({call, tag, password, cycles, sql, save}) {
  const account = {email:'race-'+tag+'@example.invalid', password}
  await call(1,'GET','/auth')
  await call(2,'POST','/auth/signup',{...account,nickname:'Race tester'})
  await call(3,'POST','/auth/login',account)
  await call(1,'GET','/auth')
  const {id} = await call(6,'POST','/blogs/create',{
    subdomain:'race-'+tag,name:'Race blog',visibility:'PUBLIC'
  })
  const cats = '/blogs/'+id+'/categories'
  const posts = '/blogs/'+id+'/posts'
  const outcome = (method,url,data) => call(0,method,url,data,false,'outcome')
  const results = []
  for(const kind of ['create','update','child']){
    for(let i=-2;i<cycles;i++){
      const name = kind+'-'+(i+2)
      const {categoryId} = await call(33,'POST',cats,{name,sortOrder:0})
      const post = {slug:name,title:name,body:{text:'Example'}}
      const draft = kind==='update' ? await call(24,'POST',posts,post) : null
      const remove = () => outcome('DELETE',cats+'/'+categoryId)
      const write = () => {
        if(kind==='child')return outcome('POST',cats,{name:'child-'+name,parentCategoryId:categoryId})
        if(draft)return outcome('PUT',posts+'/'+draft.postId,{...post,categoryId,baseVersion:draft.draftVersion})
        return outcome('POST',posts,{...post,categoryId})
      }
      let del, ref
      if(i===-2){del=await remove(); ref=await write()}
      else if(i===-1){ref=await write(); del=await remove()}
      else if(i%2===0)[del,ref]=await Promise.all([remove(),write()])
      else [ref,del]=await Promise.all([write(),remove()])
      const removed = del.status===204 && ref.status===422 &&
        ref.code===(kind==='child'?'INVALID_PARENT_CATEGORY':'INVALID_POST_CATEGORY')
      const used = del.status===409 && del.code==='CATEGORY_IN_USE' && ref.status===(draft?200:201)
      const ok = i===-2 ? removed : i===-1 ? used : removed||used
      results.push({kind,i,categoryId,del,ref,ok})
    }
  }
  save('category-race.json',JSON.stringify(results,null,2))
  const failures = results.filter(r=>!r.ok)
  console.log('Category races:',3*cycles,'ordered controls: 6, failures:',failures.length)
  assert.deepEqual(failures.slice(0,3),[])
  const refs = sql(`SELECT category_id FROM (
    SELECT post_category_id AS category_id FROM posts
    UNION ALL SELECT parent_category_id FROM post_categories
  ) r WHERE category_id IS NOT NULL ORDER BY category_id`)
  const expected = results.filter(r=>r.del.status===409).map(r=>r.categoryId).sort((a,b)=>a-b)
  assert.equal(refs,expected.join('\n'))
  assert.equal(sql('SELECT post_category_id FROM post_categories WHERE parent_category_id IS NULL ORDER BY post_category_id'),refs)
}
