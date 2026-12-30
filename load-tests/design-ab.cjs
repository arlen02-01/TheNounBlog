const assert=require('node:assert/strict')
const fs=require('node:fs')

function compile(work,java,javaArgs){
  const src=fs.readFileSync('apps/api-user/src/main/java/com/arlen/api_user/blog/PublicBlogController.java','utf8').replaceAll('\r','')
  const endpoints=src.split('    @GetMapping')
  const controller=(endpoints[0]+[1,3].map(n=>'    @GetMapping'+endpoints[n]).join('')+'}')
    .replaceAll('PublicBlogController','BaselinePublicBlogController')
    .replaceAll('BlogService','BaselineBlogService')
    .replaceAll('@GetMapping("','@GetMapping(params="baseline",value="')
    .replace('@Slf4j','').replace('log.warn','org.slf4j.LoggerFactory.getLogger(getClass()).warn')
  const service=`package com.arlen.api_user.blog;
import com.arlen.api_user.blog.dto.response.PublicPageResponse;
import com.arlen.persistence.entity.*;
import com.arlen.persistence.enums.*;
import com.arlen.persistence.repository.*;
import com.arlen.weberror.ApiException;
import com.arlen.weberror.design.DesignErrorCode;
import com.arlen.weberror.blog.BlogErrorCode;

@org.springframework.stereotype.Service
public class BaselineBlogService {
    private final BlogRepository blogRepository;
    private final BlogPublicationRepository blogPublicationRepository;
    private final DesignReleaseRepository designReleaseRepository;
    private final DesignReleaseDocumentRepository designReleaseDocumentRepository;

    public PublicPageResponse getPublicPage(String subdomain, String slug){
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus() == BlogLifecycleStatus.ACTIVE)
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));

        BlogPublication publication = blogPublicationRepository.findById(blog.getBlogId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignRelease release = designReleaseRepository.findById(publication.getCurrentReleaseId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignReleaseDocument snapshot;
        if(slug.equals("home")){
            snapshot = designReleaseDocumentRepository
                    .findByDesignReleaseIdAndDocumentTypeAndIsHomeTrue(
                            release.getDesignReleaseId(), DesignDocumentType.PAGE)
                    .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));
        }else{
            snapshot = designReleaseDocumentRepository
                    .findByDesignReleaseIdAndDocumentTypeAndIsHomeFalseAndRouteSlug(
                            release.getDesignReleaseId(), DesignDocumentType.PAGE, slug)
                    .orElseThrow( () -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));
        }

        return new PublicPageResponse(
                blog.getBlogId(),
                blog.getSubdomain(),
                release.getReleaseNumber(),
                snapshot.getDesignDocumentId(),
                DesignDocumentType.PAGE,
                blog.getName(),
                snapshot.getSchemaVersion(),
                snapshot.getCanvasJson(),
                snapshot.getBlockJson(), java.util.Map.of()
        );
    }

    public PublicPageResponse getPublicModal(String subdomain, Long documentId){
        //블로그 조회
        Blog blog = blogRepository.findBySubdomainAndDeletedAtIsNull(subdomain)
                .filter( blogEntity -> blogEntity.getVisibility() == BlogVisibility.PUBLIC)
                .filter(blogEntity -> blogEntity.getLifecycleStatus() == BlogLifecycleStatus.ACTIVE)
                .orElseThrow( () -> new ApiException(BlogErrorCode.BLOG_NOT_FOUND));
        //블로그 공개 확인
        BlogPublication publication = blogPublicationRepository.findById(blog.getBlogId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignRelease release = designReleaseRepository.findById(publication.getCurrentReleaseId())
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        DesignReleaseDocument snapshot = designReleaseDocumentRepository
                .findByDesignReleaseIdAndDesignDocumentIdAndDocumentType(
                        release.getDesignReleaseId(),
                        documentId,
                        DesignDocumentType.MODAL
                )
                .orElseThrow(() -> new ApiException(DesignErrorCode.PUBLIC_PAGE_NOT_FOUND));

        return new PublicPageResponse(
                blog.getBlogId(),
                blog.getSubdomain(),
                release.getReleaseNumber(),
                snapshot.getDesignDocumentId(),
                DesignDocumentType.MODAL,
                null,
                snapshot.getSchemaVersion(),
                snapshot.getCanvasJson(),
                snapshot.getBlockJson(), java.util.Map.of()
        );
    }
}`
  require('./compile-post-baseline.cjs')(work,java,javaArgs,{
    BaselineBlogService:service,BaselinePublicBlogController:controller
  })
}

async function compare({fixture,load,save,seconds,sql}){
  const {id,reads,call}=fixture
  assert(Number.isSafeInteger(id))
  const page=reads[20],modal=reads[22]
  const views=()=>Number(sql('SELECT coalesce(sum(page_view_count),0) FROM blog_daily_stats WHERE blog_id='+id))
  let expected=views()
  const results=[]
  async function parity(route,error){
    const values=[]
    for(const suffix of ['?baseline=1','']){
      const body=await call(0,'GET',route+suffix,undefined,true,error?404:200)
      if(error)assert.equal(body.code||body.error?.code,error)
      else { delete body.mediaUrls; values.push(body) }
    }
    if(error)return
    assert.deepEqual(values[0],values[1])
    if(route.includes('/pages/'))expected+=2
    return values[1]
  }
  const release='design_release_id=(SELECT current_release_id FROM blog_publications WHERE blog_id='+id+')'
  const home=release+' AND is_home'
  const first=await parity(page)
  assert.equal(first.type,'PAGE')
  assert.equal(first.blocks.length,50)
  const popup=await parity(modal)
  assert.equal(popup.type,'MODAL')
  assert.equal(popup.title,null)
  await parity(modal.replace(/\d+$/,String(first.documentId)),'PUBLIC_PAGE_NOT_FOUND')
  await parity(page+'-missing','PUBLIC_PAGE_NOT_FOUND')
  await parity(page.replace(/blogs\/[^/]+/,'blogs/missing-suite'),'BLOG_NOT_FOUND')
  sql("UPDATE design_release_documents SET is_home=false, route_slug='about' WHERE "+home)
  await parity(page,'PUBLIC_PAGE_NOT_FOUND')
  assert.deepEqual(await parity(page.replace('/home','/about')),first)
  sql("UPDATE design_release_documents SET is_home=true,route_slug=null WHERE "+release+" AND route_slug='about'")
  for(const change of ["visibility='PRIVATE'",'deleted_at=now()']){
    sql('UPDATE blogs SET '+change+' WHERE blog_id='+id)
    for(const url of [page,modal])await parity(url,'BLOG_NOT_FOUND')
    sql("UPDATE blogs SET visibility='PUBLIC',deleted_at=null WHERE blog_id="+id)
  }
  assert.equal(views(),expected)
  for(const [api,n] of [[20,50],[22,3],[20,300]]){
    if(n===300){
      const draft=reads[17]
      const current=await call(0,'GET',draft)
      const blocks=Array.from({length:n},(_,i)=>({
        key:'text'+i,type:'TEXT',props:{text:'Sample text '+i},
        layout:{x:10,y:30*i,width:320,height:25,zIndex:1,sortOrder:i}
      }))
      await call(0,'PUT',draft,{baseVersion:current.draftVersion,schemaVersion:1,canvas:{width:1440,height:10000},blocks})
      await call(0,'POST','/blogs/'+id+'/design/publish',{releaseNote:'Large page'})
    }
    const route=reads[api]
    assert.equal((await parity(route)).blocks.length,n)
    for(const [i,x] of [...'ABABBA'].entries()){
      const warm=i<2
      const r=await load(api,route+(x==='A'?'?baseline=1':''),warm?5:+seconds)
      if(api===20)expected+=r.success
      assert.equal(views(),expected)
      results.push({n,x,warm,...r})
      save('comparison.json',JSON.stringify(results,null,2))
      if(!warm)console.log(n,x,r.success,r.trend.avg)
    }
  }
  sql('DELETE FROM blog_publications WHERE blog_id='+id)
  for(const url of [page,modal])await parity(url,'PUBLIC_PAGE_NOT_FOUND')
  assert.equal(views(),expected)
}
module.exports={compile,compare}
