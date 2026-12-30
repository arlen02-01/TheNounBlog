const assert=require('node:assert/strict')

// Never include bearer URLs in saved results, assertion messages or the request log.
module.exports=async function compare({fixture,base,save,png,cycles}){
  const {reads,call,id}=fixture
  const rows=[]
  const issued=[]
  async function image(path,status=200){
    const start=performance.now()
    const res=await fetch(base+path,{redirect:'manual'})
    const bytes=Buffer.from(await res.arrayBuffer())
    const elapsed=performance.now()-start
    assert.equal(res.status,status)
    if(status===200){
      assert.equal(res.headers.get('content-type'),'image/png')
      assert.equal(Number(res.headers.get('content-length')),png.length)
      assert(bytes.equals(png))
    }
    return elapsed
  }
  for(const pageId of [20,22]){
    const doc=await call(0,'GET',reads[pageId],undefined,true)
    const urls=Object.values(doc.mediaUrls)
    assert.equal(urls.length,1)
    const signed=urls[0]
    assert(signed.startsWith('/public/blogs/media/content?token='))
    issued.push(signed)
    await image(signed.split('?')[0],404)
    await image(signed.slice(0,-1)+(signed.endsWith('a')?'b':'a'),404)
    const routes={legacy:reads[pageId+1],signed}
    const samples={legacy:[],signed:[]}
    for(let i=-5;i<cycles;i++){
      for(const kind of i%2?['legacy','signed']:['signed','legacy']){
        const ms=await image(routes[kind])
        if(i>=0)samples[kind].push(ms)
      }
    }
    for(const [kind,values] of Object.entries(samples)){
      const avg=values.reduce((a,b)=>a+b,0)/values.length
      const p95=[...values].sort((a,b)=>a-b)[Math.ceil(values.length*.95)-1]
      rows.push({pageId,kind,avg,p95,values})
      console.log(pageId,kind,avg,p95)
    }
  }
  await call(12,'DELETE','/blogs/'+id)
  for(const pageId of [20,22]){
    await call(0,'GET',reads[pageId],undefined,true,404)
    await image(reads[pageId+1],404)
  }
  for(const url of issued)await image(url)
  save('media.json',JSON.stringify(rows,null,2))
}
