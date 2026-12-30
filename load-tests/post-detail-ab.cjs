const fs=require('node:fs')
const assert=require('node:assert/strict')

// Preserve the pre-join implementation in the isolated benchmark server only.
function compile(work,java,javaArgs){
  const read=name=>fs.readFileSync('apps/api-user/src/main/java/com/arlen/api_user/post/'+name+'.java','utf8').replaceAll('\r','')
  const service=read('PostService').split('    public PostWriteResponse')[0]
  const controller=read('PublicPostController').split('    @GetMapping("/{subdomain}/posts")')[0]
  require('./compile-post-baseline.cjs')(work,java,javaArgs,{
    BaselinePostService:service+'    '+`public PublicPostResponse getPublishedPost(String subdomain, String slug) {

        //블로그 활성 및 공개 상태 검증
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus() == BlogLifecycleStatus.ACTIVE)
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        Post post = postRepository.findByBlogIdAndSlugAndDeletedAtIsNull(blog.getBlogId(), slug)
                .filter(p -> p.getPostStatus() == PostStatus.PUBLISHED)
                .filter(p->p.getPublishedAt()!=null)
                .filter(p -> p.getVisibility() == com.arlen.persistence.enums.PostVisibility.PUBLIC)
                .orElseThrow( () -> new ApiException(PostErrorCode.POST_NOT_FOUND));

        PostPublication postPublication = postPublicationRepository.findByPostId(post.getPostId())
                .orElseThrow( () -> new ApiException(PostErrorCode.POST_NOT_FOUND));

        PostRevision postRevision = postRevisionRepository.findById(postPublication.getCurrentRevisionId())
                .orElseThrow( () -> new ApiException(PostErrorCode.POST_NOT_FOUND));

        Long postView = postDailyStatRepository.sumPageViewsByPostId(post.getPostId());

        return new PublicPostResponse(
                blog.getBlogId(),
                postRevision.getPostId(),
                postRevision.getTitleSnapshot(),
                slug,
                postRevision.getBodyJson(),
                post.getPublishedAt(),
                postView+1
        );
    }
}`,
    BaselinePublicPostController:controller.replace('@GetMapping("','@GetMapping(params="baseline",value="')
      .replace(/^import lombok.extern.*$/gm,'').replace('@Slf4j','')
      .replace('log.warn','org.slf4j.LoggerFactory.getLogger(getClass()).warn')+'}'
  })
}

async function compare({fixture,load,save,seconds,sql}){
  const {id,postId,reads,call}=fixture
  assert(Number.isSafeInteger(id)&&Number.isSafeInteger(postId))
  const urls={A:reads[31]+'?baseline=1',B:reads[31]}
  const views=()=>Number(sql('SELECT coalesce(sum(page_view_count),0) FROM post_daily_stats WHERE post_id='+postId))
  const before=views()
  async function missing(route,code){
    for(const suffix of ['', '?baseline=1']){
      const error=await call(0,'GET',route+suffix,undefined,true,404)
      assert.equal(error.code||error.error?.code,code)
    }
  }
  await missing(urls.B+'-missing','POST_NOT_FOUND')
  await missing(urls.B.replace(/blogs\/[^/]+/,'blogs/missing-suite'),'BLOG_NOT_FOUND')
  const blog='UPDATE blogs SET ',post='UPDATE posts SET '
  for(const [table,change,restore,where,code] of [
    [blog,"visibility='PRIVATE'","visibility='PUBLIC'",'blog_id='+id,'BLOG_NOT_FOUND'],
    [blog,'deleted_at=now()','deleted_at=null','blog_id='+id,'BLOG_NOT_FOUND'],
    [post,'deleted_at=now()','deleted_at=null','post_id='+postId,'POST_NOT_FOUND'],
    [post,"post_status='DRAFT',published_at=null","post_status='PUBLISHED',published_at=created_at",'post_id='+postId,'POST_NOT_FOUND']
  ]){
    sql(table+change+' WHERE '+where)
    await missing(urls.B,code)
    sql(table+restore+' WHERE '+where)
  }
  assert.equal(views(),before)
  const results=[]
  let expected=before
  for(const kib of [1,10,100]){
    sql("UPDATE posts SET draft_body_json=jsonb_build_object('text',(SELECT string_agg(md5(g::text),'') FROM generate_series(1,"+kib*32+") g)) WHERE post_id="+postId)
    const a=await call(0,'GET',urls.A,undefined,true)
    const b=await call(0,'GET',urls.B,undefined,true)
    assert.equal(a.pageViews,++expected)
    assert.deepEqual(b,{...a,pageViews:++expected})
    assert.equal(b.body.text,'content '.repeat(128))
    assert.equal(b.title,'Edited entry')
    for(const x of 'ABABBA'){
      const warm=results.filter(r=>r.kib===kib).length<2
      const r=await load(31,urls[x],warm?5:+seconds)
      expected+=r.success
      assert.equal(views(),expected)
      results.push({kib,x,warm,...r})
      save('comparison.json',JSON.stringify(results,null,2))
      if(!warm)console.log(kib,x,r.success,r.trend.avg,r.trend['p(95)'])
    }
  }
  sql('DELETE FROM post_publications WHERE post_id='+postId)
  await missing(urls.B,'POST_NOT_FOUND')
  assert.equal(views(),expected)
}
module.exports={compile,compare}
