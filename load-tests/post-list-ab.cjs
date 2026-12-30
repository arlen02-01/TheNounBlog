const fs=require('node:fs')
const assert=require('node:assert/strict')
function compile(work,java,javaArgs){
  const read=file=>fs.readFileSync(file+'.java','utf8').replaceAll('\r','')
  const root='apps/api-user/src/main/java/com/arlen/api_user/post/'
  const repo=read('modules/persistence/src/main/java/com/arlen/persistence/repository/PostRepository')
  const method=repo.slice(repo.lastIndexOf('@Query',repo.indexOf('findPostsForManagement')),repo.indexOf('interface ManagementPostSummary'))
  const baseline=method.replace(/select p\.postId as postId[\s\S]*?from Post p/,'select p from Post p').replace('Page<ManagementPostSummary>','Page<Post>')
  assert.match(baseline,/select p from Post p/)
  const service=read(root+'PostService')
  const controller=read(root+'PostController')
  const sources={
    BaselinePostRepository:repo.split('public interface')[0]+'public interface BaselinePostRepository extends JpaRepository<Post, Long> {\n'+baseline+'}',
    BaselinePostService:service.split('public PostWriteResponse')[0].split('public final UserRepository')[0]+
      'private final com.arlen.persistence.repository.BaselinePostRepository postRepository;\n'+
      'private final BlogOwnershipValidator blogOwnershipValidator;\n'+
      service.match(/public PostListResponse<PostListItemResponse> getPosts\([\s\S]*?\n    }/)[0]+'\n}',
    BaselinePostController:controller.split('@PostMapping')[0]+controller.match(/@GetMapping\n    public ResponseEntity<PostListResponse[\s\S]*?\n    }/)[0]
      .replace('@GetMapping','@GetMapping(params="baseline")')+'\n}'
  }
  require('./compile-post-baseline.cjs')(work,java,javaArgs,sources)
}

async function compare({fixture,load,save,seconds,sql}){
  const {id,postId,reads,call}=fixture
  assert(Number.isSafeInteger(id)&&Number.isSafeInteger(postId))
  sql("INSERT INTO posts(blog_id,author_user_id,slug,post_status,visibility,title,draft_body_json,created_at,updated_at) SELECT blog_id,author_user_id,'list-test-'||i,'DRAFT',visibility,'List test '||i,'{}',now(),now() FROM posts CROSS JOIN generate_series(1,50) i WHERE post_id="+postId)
  const route=reads[28],urls={A:route+'&baseline=1',B:route}
  const results=[]
  for(const kib of [1,10,100]){
    sql("UPDATE posts p SET draft_body_json=jsonb_build_object('text',(SELECT string_agg(md5(p.post_id::text||':'||g),'' ORDER BY g) FROM generate_series(1,"+kib*32+") g)) WHERE blog_id="+id)
    for(const [url,count] of [[route,51],[route+'&status=DRAFT',50],[route+'&status=PUBLISHED',1],[route+'&q=LiSt',50],[route+'&q=nonexistent',0],[route.replace('page=0','page=2'),51]]){
      const b=await call(0,'GET',url)
      assert.deepEqual(await call(0,'GET',url+'&baseline=1'),b)
      assert.equal(b.totalElements,count)
      if(url===route)assert.equal(b.items.length,20)
    }
    for(const x of 'AB')await load(28,urls[x],5)
    for(const x of 'ABBA'){
      const r=await load(28,urls[x],+seconds)
      results.push({kib,x,...r})
      save('comparison.json',JSON.stringify(results,null,2))
      console.log(kib,x,r.success,r.trend.avg,r.trend['p(95)'])
    }
  }
}
module.exports={compile,compare}
