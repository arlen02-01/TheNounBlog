const fs=require('node:fs')
const path=require('node:path')
const assert=require('node:assert/strict')

// The pre-signing endpoint already used the single-query public design projection.
function compile(work,java,javaArgs){
  require('./compile-post-baseline.cjs')(work,java,javaArgs,{
    UnsignedPageController:`package com.arlen.api_user.blog;
import com.arlen.api_user.statistics.ViewService;
import com.arlen.persistence.repository.DesignReleaseDocumentRepository;
import com.arlen.persistence.enums.DesignDocumentType;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.List;

@RestController
public class UnsignedPageController {
    private final DesignReleaseDocumentRepository documents;
    private final ViewService views;
    public record Page(Long blogId, String subdomain, Integer releaseNumber, Long documentId,
                       DesignDocumentType type, String title, Integer schemaVersion,
                       Map<String,Object> canvas, List<Map<String,Object>> blocks) {}

    @GetMapping(value="/public/blogs/{subdomain}/pages/{slug}",params="baseline")
    public Page read(@PathVariable String subdomain, @PathVariable String slug) {
        var d=documents.findPublicPage(subdomain,slug).orElseThrow();
        if(d.getDocumentId()==null) throw new IllegalStateException();
        var page=new Page(d.getBlogId(),d.getSubdomain(),d.getReleaseNumber(),d.getDocumentId(),
                DesignDocumentType.PAGE,d.getBlogName(),d.getSchemaVersion(),d.getCanvas(),d.getBlocks());
        views.incPageView(page.blogId());
        return page;
    }
}`
  })
}

// Generate deterministic, distinct PNG fixtures without using any real user files.
function makeImage(i){
  const {crc32,deflateSync}=require('node:zlib')
  const u32=n=>{const b=Buffer.alloc(4); b.writeUInt32BE(n);return b}
  function chunk(type,bytes){
    const body=Buffer.concat([Buffer.from(type),bytes])
    return Buffer.concat([u32(bytes.length),body,u32(crc32(body))])
  }
  const pixels=Buffer.alloc(160*601)
  let seed=i+1
  for(let j=0;j<pixels.length;j++){
    seed=(Math.imul(seed,1664525)+1013904223)>>>0
    if(j%601)pixels[j]=seed>>>24
  }
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
    chunk('IHDR',Buffer.concat([u32(200),u32(160),Buffer.from([8,2,0,0,0])])),
    chunk('IDAT',deflateSync(pixels)),chunk('IEND',Buffer.alloc(0))])
}

async function compare({fixture,base,save,sql,block,cycles}){
  const {chromium}=require(process.env.PLAYWRIGHT_CORE||'playwright-core')
  const dist=process.env.FRONTEND_DIST||path.resolve('../NounBlog-Frontend/dist')
  const {id,reads,call}=fixture
  const pagePath=reads[20]
  const subdomain=pagePath.split('/')[3]
  assert(Number.isSafeInteger(id))
  const assets=[]
  for(let i=0;i<20;i++){
    const form=new FormData(),bytes=makeImage(i)
    form.append('file',new Blob([bytes],{type:'image/png'}),'page-'+i+'.png')
    const {assetId}=await call(36,'POST','/blogs/'+id+'/media',form)
    assets.push({assetId,size:bytes.length})
  }
  assert.equal(new Set(assets.map(a=>a.assetId)).size,20)
  const browser=await chromium.launch({channel:'chrome',headless:true})
  try{
    const page=await browser.newPage({viewport:{width:1440,height:1100},serviceWorkers:'block'})
    let variant,legacy,signed
    await page.route('**/*',route=>{
      const url=new URL(route.request().url())
      if(url.origin!==base)return route.abort()
      if(url.pathname==='/')return route.fulfill({path:path.join(dist,'index.html'),contentType:'text/html'})
      if(/^\/assets\/[\w.-]+$/.test(url.pathname))return route.fulfill({path:path.join(dist,url.pathname)})
      if(url.pathname===pagePath&&variant==='A')return route.continue({url:base+pagePath+'?baseline=1'})
      if(url.pathname==='/public/blogs/media/content')signed++
      else if(url.pathname.includes('/media/'))legacy++
      return route.continue()
    })
    const results=[]
    const views=()=>Number(sql('SELECT sum(page_view_count) FROM blog_daily_stats WHERE blog_id='+id))
    const before=views()
    let visits=0
    for(const count of [1,5,20]){
      const draft=await call(0,'GET',reads[17])
      const blocks=assets.slice(0,count).map(({assetId},i)=>{
        const b=block(i,'IMAGE',assetId)
        Object.assign(b.layout,{x:10+(i%5)*270,y:10+Math.floor(i/5)*210,width:200,height:160})
        return b
      })
      await call(0,'PUT',reads[17],{baseVersion:draft.draftVersion,schemaVersion:1,canvas:{width:1440,height:960},blocks})
      await call(0,'POST','/blogs/'+id+'/design/publish',{releaseNote:'Browser fixture '+count})
      for(let i=-4;i<cycles;i++){
        for(variant of i%2?'BA':'AB'){
          legacy=signed=0
          await page.goto(base+'/?subdomain='+subdomain,{waitUntil:'domcontentloaded'})
          visits++
          const metrics=await page.evaluate(async ({count,pagePath})=>{
            const frame=()=>new Promise(resolve=>requestAnimationFrame(resolve))
            while(true){
              const imgs=[...document.images]
              if(imgs.length===count&&imgs.every(img=>img.complete&&img.naturalWidth===200&&getComputedStyle(img).visibility==='visible')){
                await Promise.all(imgs.map(img=>img.decode()))
                await frame()
                await frame()
                const visible=performance.now()
                const entries=performance.getEntriesByType('resource')
                const doc=entries.find(e=>new URL(e.name).pathname===pagePath)
                const images=entries.filter(e=>e.initiatorType==='img')
                if(!doc||images.length!==count)throw Error('Missing timing samples')
                return {visible,fromApi:visible-doc.startTime,documentMs:doc.duration,
                  lastByte:Math.max(...images.map(e=>e.responseEnd))-doc.startTime,
                  imageBytes:images.reduce((sum,e)=>sum+e.decodedBodySize,0)}
              }
              if(performance.now()>10000)throw Error('Image rendering timeout, count='+imgs.length)
              await frame()
            }
          },{count,pagePath})
          assert.equal(legacy,variant==='A'?count:0)
          assert.equal(signed,variant==='B'?count:0)
          assert.equal(metrics.imageBytes,assets.slice(0,count).reduce((sum,a)=>sum+a.size,0))
          if(i>=0)results.push({count,variant,...metrics})
        }
      }
      assert.equal(views(),before+visits)
      save('page-media.json',JSON.stringify({browser:browser.version(),results},null,2))
      console.log('Verified page loads',count,cycles*2)
    }
  }finally{await browser.close()}
}
module.exports={compile,compare}
