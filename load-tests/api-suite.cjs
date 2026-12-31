// Run via run-suite.ps1. Each run owns only its freshly cloned database.
const fs = require('node:fs')
const path = require('node:path')
const {spawn, spawnSync} = require('node:child_process')
const {randomBytes} = require('node:crypto')
const {setTimeout: sleep} = require('node:timers/promises')
const [mode, port, seconds, cycles, work, java, javaArgs, endpoint] = process.argv.slice(2)
const tag = randomBytes(8).toString('hex')
const db = 'noun_suite_' + tag
const base = 'http://127.0.0.1:' + port
const report = path.join(__dirname,'results','api-suite', new Date().toISOString().replace(/[:.]/g,'-')+'-'+mode)
const draftMode=mode==='DraftPlans'||mode==='DraftMeasure'
const diagnostic = mode === 'Plans'||mode==='DraftPlans'
const started = new Date(Date.now()-5000).toISOString()
const password = randomBytes(24).toString('hex')
const stats = new Map(), created = new Set([2,6,14,19,24,33,36]), noContent = new Set([3,5,12,16,29,35])
let server, monitor, owned=false, traced=false, phase='setup'
const pad = n=>String(n).padStart(2,'0')
const save = (file, data)=>fs.writeFileSync(path.join(report,file),data.trimEnd().replace(/\r?\n/g,'\r\n')+'\r\n')
const csv = rows=>rows.map(row=>row.join(',')).join('\n')
const sql = (query, name=db)=>{
  const r=spawnSync('docker',['compose','exec','-T','postgres','sh','-c',
      'psql -X -qAt -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d '+name],
      {input:query+'\n', encoding:'utf8',windowsHide:true,timeout:360000})
  if(r.status!==0) throw Error('Local test DB operation failed: '+(r.stderr||'').split('\n').find(l=>l.includes('ERROR:')))
  return r.stdout.trim()
}
async function launch(){
  if (!/^127\.0\.0\.1:\d+$/.test(endpoint)) throw Error('Unexpected DB')
  const free=require('node:net').createServer()
  await new Promise((ok,fail)=>free.on('error',fail).listen(+port,'127.0.0.1',()=>free.close(ok)))
  if(mode==='PageMediaAB')require('./page-media-ab.cjs').compile(work,java,javaArgs)
  if(mode==='DesignAB')require('./design-ab.cjs').compile(work,java,javaArgs)
  if(mode==='PostDetailAB')require('./post-detail-ab.cjs').compile(work,java,javaArgs)
  if(mode==='PostListAB')require('./post-list-ab.cjs').compile(work,java,javaArgs)
  if(mode==='SearchAB')require('./search-ab.cjs').compile(work,java,javaArgs)
  if(mode==='PrepareV8'||mode==='CategoryRace'||mode==='PublishRace'||mode==='DesignRace'){
    sql('CREATE DATABASE '+db+' TEMPLATE template0;', 'postgres')
    owned=true
    return startServer('0')
  }
  if(mode==='MigrationCheck'){
    const template=process.env.SUITE_RESTORED_DB||''
    if(!/^noun_verify_[a-z0-9_]+$/.test(template))throw Error('Restored DB name required')
    sql('CREATE DATABASE '+db+' TEMPLATE '+template+';', 'postgres')
    owned=true
    beforeMigration=require('./verify-v8.cjs').snapshot(sql,true)
    return startServer('5')
  }
  const source=process.env.SUITE_USE_V8==='1'?'thenounblog_benchmark_v8':'thenounblog_benchmark'
  const date=sql("select max(stat_date)||'|'||count(*) from post_daily_stats;",source)
  const version=sql("select max(version::int) from flyway_schema_history where success;",source)
  if(!date.endsWith('|721827')||!['5','6','7','8'].includes(version))throw Error('Expected seeded V5 to V8 benchmark')
  if(mode==='DraftPlans'&&version!=='5')console.log('Already V6 or later: skipping V5 migration fixture')
  sql('CREATE DATABASE '+db+' TEMPLATE '+source+';', 'postgres')
  owned=true
  console.log('Run',report,db,date)
  const today=sql("select (now() at time zone 'Asia/Seoul')::date;")
  if(!date.startsWith(today+'|')){
    // The original benchmark and development databases are never reseeded.
    const seed=fs.readFileSync(path.join(__dirname,'seed-3-year.sql'),'utf8')
    if(!owned||!/^noun_suite_[a-f0-9]{16}$/.test(db)||!seed.includes("current_database() <> 'thenounblog_benchmark'"))throw Error('Invalid clone guard')
    console.log('Refreshing relative dates on private clone')
    save('seed.txt',sql(seed.replaceAll('thenounblog_benchmark',db)))
  }
  if(sql('select max(stat_date) from post_daily_stats;')!==today)throw Error('Unexpected date')
  save('as-of.txt',today)
  save('dataset.txt',sql(`select min(stat_date),max(stat_date),count(*),
    (select count(*) from blog_daily_stats),(select count(*) from blogs),
    (select count(*) from posts) from post_daily_stats;`))
  if(mode==='DraftPlans'&&version==='5')require('./draft-migration.cjs').seed(sql)
  return startServer(version)
}
let beforeMigration
async function startServer(version){
  if(mode==='SearchAB'){
    sql("ALTER DATABASE "+db+" SET log_parameter_max_length = 0; ALTER DATABASE "+db+" SET log_parameter_max_length_on_error = 0; ALTER DATABASE "+db+" SET log_min_duration_statement = 0;",'postgres')
  }
  if(diagnostic) {
    for(const [key,value] of Object.entries({session_preload_libraries:'auto_explain',
      'auto_explain.log_min_duration':'0','auto_explain.log_parameter_max_length':'0',
      'auto_explain.log_analyze':'on','auto_explain.log_buffers':'on','auto_explain.log_timing':'off',
      log_parameter_max_length:'0',log_parameter_max_length_on_error:'0'})){
      sql("ALTER DATABASE "+db+" SET "+key+" = '"+value+"';",'postgres')
    }
  }
  const baseline=mode==='DraftMeasure' && process.env.SUITE_TARGET_V7==='1'
  if(baseline&&!['5','6','7'].includes(version))throw Error('V7 baseline requires a pre-V8 template')
  const fd=fs.openSync(path.join(work,'api.log'),'w')
  server=spawn(java,['@'+javaArgs,...(baseline?['--spring.flyway.target=7']:['PrepareV8','MigrationCheck'].includes(mode)?['--spring.flyway.target=8']:[]),'--server.address=127.0.0.1','--server.port='+port,
    '--spring.datasource.url=jdbc:postgresql://'+endpoint+'/'+db,'--media.storage.type=local',
    '--media.storage.local-root='+path.join(work,'media')],{windowsHide:true,stdio:['ignore',fd,fd]})
  fs.closeSync(fd)
  for(let i=0;i<240;i++){
    if(server.exitCode!==null)throw Error('Server failed: '+(fs.readFileSync(path.join(work,'api.log'),'utf8').match(/(?:Caused by: )[\w.$]+/g)||[]).slice(-3))
    if(fs.readFileSync(path.join(work,'api.log'),'utf8').includes('Started ApiUserApplication')){
      const ok=await fetch(base+'/auth').catch(()=>null)
      if(ok?.ok){await ok.arrayBuffer()
        if(mode==='PrepareV8'||mode==='MigrationCheck')return version
        for(let check=0;check<60;check++){
          const ready=sql("SELECT count(*) FROM aggregation_status WHERE aggregation_type IN ('POST_VIEW','BLOG_VIEW') AND last_aggregation_date = (now() AT TIME ZONE 'Asia/Seoul')::date - 1;")
          if(ready===(baseline?'1':'2'))return version
          await sleep(1000)
        }
        throw Error('Aggregation timeout')}
    }
    await sleep(500)
  }
  throw Error('Server startup timeout')
}
async function stopServer(){
  if(monitor)monitor.kill()
  if(server?.pid && server.exitCode===null && server.signalCode===null){
    const done=new Promise(resolve=>server.once('exit',resolve))
    server.kill()
    await done
  }
}
async function stop(){
  await stopServer()
  if(owned && /^noun_suite_[0-9a-f]{16}$/.test(db)){
    sql('DROP DATABASE '+db+' WITH (FORCE);','postgres')
    owned=false
  }
}
function mark(id){
  if(!traced)return
  sql("DO $$ BEGIN RAISE LOG 'suite_"+tag+"_"+pad(id)+"'; END $$;",'postgres')
}
function record(id,method,route,status,ms,bytes){
  if(!id||phase==='setup')return
  if(!stats.has(id))stats.set(id,{id,method,route,status,ms:[],bytes:[],errors:0})
  const x=stats.get(id)
  x.ms.push(ms); x.bytes.push(bytes)
  if(status!==(draftMode?200:created.has(id)?201:noContent.has(id)?204:200))x.errors++
}
function session(){
  let cookie='',csrf
  return async function call(id, method, route, data, anonymous=false,expectedError){
    const headers={}
    if(!anonymous&&cookie)headers.Cookie=cookie
    if(method!=='GET'&&csrf)headers[csrf.headerName]=csrf.token
    let body
    if(data instanceof FormData)body=data
    else if(data!==undefined){headers['Content-Type']='application/json';body=JSON.stringify(data)}
    if(traced)mark(id||0)
    const start=performance.now()
    const res=await fetch(base+route,{method,body,headers,redirect:'manual',signal:AbortSignal.timeout(30000)})
    const bytes=await res.arrayBuffer(),ms=performance.now()-start
    if(!anonymous)for(const c of res.headers.getSetCookie())if(c.startsWith('JSESSIONID='))cookie=c.split(';')[0]
    let obj={}
    if(res.headers.get('content-type')?.includes('json'))obj=JSON.parse(Buffer.from(bytes).toString('utf8'))
    record(id,method,route,res.status,ms,bytes.byteLength)
    if(expectedError==='outcome')return {status:res.status,code:obj.code||obj.error?.code}
    if(expectedError){
      if(res.status!==expectedError)throw Error('Expected '+expectedError+', got '+res.status+' '+(obj.code||''))
      return obj
    }
    const expected=draftMode&&route.endsWith('/draft')?200:created.has(id)?201:noContent.has(id)?204:200
    if((id&&res.status!==expected)||!res.ok)throw Error('API '+id+' '+method+' '+route+' HTTP '+res.status+' '+String(obj.code||obj.error?.code||''))
    if(route==='/auth')csrf=obj
    if(route==='/auth/login')csrf=null
    if(!draftMode&&[21,23,37].includes(id)&&bytes.byteLength!==png.length)throw Error('Image size mismatch')
    return obj
  }
}
const png=Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=','base64')
function block(key,type,mediaAssetId){
  return {key:'test'+key,type,layout:{x:10,y:30*key,width:320,height:25,zIndex:1,sortOrder:key},
    props:type==='TEXT'?{text:'Sample text '+key}:{},mediaAssetId}
}
async function workflow(i, keep=false){
  const call=session(), sub='suite-'+tag+'-'+i
  const account={email:sub+'@example.invalid',password}
  await call(mode==='Measure'&&!keep?0:1,'GET','/auth')
  await call(2,'POST','/auth/signup',{...account,nickname:'Suite '+i})
  await call(3,'POST','/auth/login',account)
  await call(0,'GET','/auth')
  const info={name:'Sample blog',description:'API measurement',visibility:'PUBLIC'}
  const {id,homeDocumentId:home}=await call(6,'POST','/blogs/create',{...info,subdomain:sub})
  const b='/blogs/'+id, pub='/public/blogs/'+sub
  await call(9,'PATCH',b,{...info,name:'Updated blog'})
  await call(11,'PATCH',b+'/settings',{allowSearchIndexing:true,timezone:'Asia/Seoul',seoTitle:'Test',seoDescription:'Test page'})
  const docs=b+'/documents', cats=b+'/categories'
  const {documentId:modal}=await call(14,'POST',docs,{type:'MODAL',title:'Popup'})
  await call(15,'PATCH',docs+'/'+modal,{title:'Updated popup'})
  const file=new FormData()
  file.append('file',new Blob([png],{type:'image/png'}),'demo.png')
  const {assetId}=await call(36,'POST',b+'/media',file)
  const draft=docs+'/'+home+'/draft'
  if(draftMode)return require('./draft-cases.cjs')({
    call,draft,home,modal,assetId,block,diagnostic,save,sql,iterations:diagnostic?1:+cycles,
    begin(){phase='draft';traced=diagnostic},
    async finish(cases){
      mark(99)
      summary('endpoints.csv')
      if(diagnostic)await plans(cases)
      save('draft-samples.json',JSON.stringify([...stats.values()]))
      console.log('Draft checks passed',cases.size)
    }
  })
  const makeDraft=async (doc,n,num)=>{
    const current=await call(0,'GET',doc)
    const blocks=[block(0,'IMAGE',assetId),...Array.from({length:n-1},(_,j)=>block(j+1,'TEXT'))]
    await call(num,'PUT',doc,{baseVersion:current.draftVersion,schemaVersion:1,canvas:{width:1440,height:3000},blocks})
  }
  await makeDraft(docs+'/'+modal+'/draft',3,0)
  await makeDraft(draft,50,18)
  await call(19,'POST',b+'/design/publish',{releaseNote:'Suite'})
  const {categoryId}=await call(33,'POST',cats,{name:'Category',sortOrder:0})
  await call(34,'PUT',cats+'/'+categoryId,{name:'Edited',sortOrder:1})
  const post={slug:'sample',title:'Sample entry',body:{text:'content '.repeat(128)},summary:'Sample'}
  const posts=b+'/posts'
  const {postId,draftVersion}=await call(24,'POST',posts,post)
  await call(26,'PUT',posts+'/'+postId,{...post,title:'Edited entry',baseVersion:draftVersion})
  await call(27,'POST',posts+'/'+postId+'/publish')
  const end=fs.readFileSync(path.join(report,'as-of.txt'),'utf8').trim()
  const span='?from='+new Date(Date.parse(end)-29*86400000).toISOString().slice(0,10)+'&to='+end
  const reads={1:'/auth',4:'/auth/me',7:'/blogs',8:b,10:b+'/settings',13:docs,17:draft,
    20:pub+'/pages/home',21:pub+'/pages/home/media/'+assetId+'/content',22:pub+'/modals/'+modal,
    23:pub+'/modals/'+modal+'/media/'+assetId+'/content',25:posts+'/'+postId,28:posts+'?page=0&size=20',
    30:pub+'/posts?page=0&size=20',31:pub+'/posts/sample',32:cats,37:b+'/media/'+assetId+'/content',
    38:'/search?q=Benchmark&type=ALL&page=0&size=20',39:'/public/blogs/popular?period=LAST_7_DAYS',
    40:'/public/posts/popular?period=LAST_7_DAYS',41:b+'/stats/overview'+span,42:b+'/stats/posts'+span,43:'/block-definitions'}
  if(mode!=='Measure'||keep){
    for(const [key,route] of Object.entries(reads)){
      const num=+key, result=await call(num,'GET',route,undefined,route.startsWith('/public/')||num===38)
      if([17,20,22].includes(num)&&result.blocks?.length!==(num===22?3:50))throw Error('Incorrect block count '+key)
      if(mode==='Plans' && (num===20||num===22)){
        const signed=result.mediaUrls?.[assetId]
        if(!signed?.startsWith('/public/blogs/media/content?token='))throw Error('Expected signed image')
        mark(44)
        const image=await fetch(base+signed)
        if(image.status!==200 || !Buffer.from(await image.arrayBuffer()).equals(png))throw Error('Signed image mismatch')
        mark(0)
      }
      if(num===31&&result.postId!==postId)throw Error('Post mismatch')
      if(num===40&&result.posts?.length!==5)throw Error('Recommendation mismatch')
    }
  }
  if(keep)return {reads,account,id,postId,call}
  if(mode==='Smoke')await require('./draft-migration.cjs').lifecycle({call,draft,docs,modal,block,pub})
  if(mode==='Smoke')await require('./block-definitions.cjs')({call,draft,block,sql,base,docs})
  if(mode==='Plans'){
    const assert=require('node:assert/strict')
    assert(owned && /^noun_suite_[0-9a-f]{16}$/.test(db))
    assert([id,postId,categoryId].every(Number.isSafeInteger))
    const url=cats+'/'+categoryId
    const blocked=async()=>{
      const error=await call(0,'DELETE',url,undefined,false,409)
      assert.equal(error.code||error.error?.code,'CATEGORY_IN_USE')
    }
    const child=await call(0,'POST',cats,{name:'Child',sortOrder:2,parentCategoryId:categoryId})
    await blocked()
    await call(0,'DELETE',cats+'/'+child.categoryId,undefined,false,204)
    sql('UPDATE posts SET post_category_id='+categoryId+' WHERE blog_id='+id+' AND post_id='+postId)
    await blocked()
    await call(29,'DELETE',posts+'/'+postId)
    await blocked()
    sql('UPDATE posts SET post_category_id=NULL WHERE blog_id='+id+' AND post_id='+postId)
    await call(0,'DELETE',cats+'/'+child.categoryId,undefined,false,404)
    console.log('Category deletion: child, active post, soft-deleted post and missing category passed')
  }else await call(29,'DELETE',posts+'/'+postId)
  await call(35,'DELETE',cats+'/'+categoryId)
  await call(16,'DELETE',docs+'/'+modal)
  await call(12,'DELETE',b)
  await call(5,'POST','/auth/logout')
  if(traced)mark(99)
}
function summary(file){
  const rows=[['id','method','path','status','n','failures','mean_ms','min_ms','p50_ms','p95_ms','p99_ms','max_ms','mean_bytes']]
  for(const s of [...stats.values()].sort((a,b)=>a.id-b.id)){
    const ts=s.ms.slice().sort((a,b)=>a-b),avg=a=>a.reduce((v,n)=>v+n,0)/a.length
    const percentile=p=>ts[Math.ceil(p*ts.length)-1].toFixed(3)
    rows.push([s.id,s.method,s.route,s.status,ts.length,s.errors,avg(ts).toFixed(3),ts[0].toFixed(3),
      percentile(.5),percentile(.95),percentile(.99),percentile(1),Math.round(avg(s.bytes))])
  }
  save(file,csv(rows))
}
async function run(){
  fs.mkdirSync(report,{recursive:true})
  try {
    const sourceVersion=await launch()
    if(mode==='DesignRace'){
      return await require('./design-race.cjs')({call:session(),tag,password,cycles:+cycles,sql,block})
    }
    if(mode==='PublishRace'){
      return await require('./publish-race.cjs')({call:session(),tag,password,cycles:+cycles,sql})
    }
    if(mode==='CategoryRace'){
      return await require('./category-race.cjs')({call:session(),tag,password,cycles:+cycles,sql,save})
    }
    if(mode==='PrepareV8'){
      await stopServer()
      if(!owned||!/^noun_suite_[0-9a-f]{16}$/.test(db))throw Error('Not an owned test DB')
      const seed=fs.readFileSync(path.join(__dirname,'seed-3-year.sql'),'utf8')
      if(!seed.includes("current_database() <> 'thenounblog_benchmark'"))throw Error('Missing seed guard')
      save('seed.txt',sql(seed.replaceAll('thenounblog_benchmark',db)))
      if(sql("select to_regclass('design_blocks') is null and (select count(*) from block_definitions)=6")!=='t')throw Error('Unexpected schema')
      sql('CREATE DATABASE thenounblog_benchmark_v8 TEMPLATE '+db,'postgres')
      console.log('Fresh thenounblog_benchmark_v8 ready')
      return
    }
    if(mode==='MigrationCheck'){
      const after=require('./verify-v8.cjs').snapshot(sql,false)
      require('node:assert/strict').deepEqual(after,beforeMigration)
      save('verified.json',JSON.stringify(after.counts))
      console.log('Migration verified',after.counts)
      return
    }
    if(mode==='PageMediaAB'){
      const fixture=await workflow(0,true)
      return await require('./page-media-ab.cjs').compare({fixture,base,save,sql,block,cycles:+cycles})
    }
    if(mode==='MediaAB'){
      const fixture=await workflow(0,true)
      return await require('./media-ab.cjs')({fixture,base,save,png,cycles:+cycles})
    }
    if(mode==='StatsCheck'){
      if(!owned||!/^noun_suite_[0-9a-f]{16}$/.test(db))throw Error('Not an owned test DB')
      return await require('./stats-check.cjs')({fixture:await workflow(0,true),sql,save,cycles:+cycles})
    }
    if(mode==='BlogCheck'){
      if(!owned||!/^noun_suite_[0-9a-f]{16}$/.test(db))throw Error('Not an owned test DB')
      return await require('./blog-check.cjs')({base,sql,save,stopServer,restart:()=>startServer('9')})
    }
    if(mode==='DraftPlans' && sourceVersion==='5')require('./draft-migration.cjs').check(sql)
    if(draftMode)await workflow(0)
    else if(mode==='Measure'||mode==='SearchAB'||mode==='PostListAB'||mode==='PostDetailAB'||mode==='DesignAB')await measure()
    else{
      phase='trace';traced=diagnostic
      await workflow(0)
      summary('endpoints.csv')
      if(stats.size!==43)throw Error('Missing routes '+stats.size)
      console.log('All 43 API calls passed')
      if(diagnostic)await plans()
    }
  } finally {
    if(stats.size)summary('requests.csv')
    await stop()
  }
}
run().catch(e=>{console.error(e.message);process.exitCode=1})
function startMonitor(){
  const fd=fs.openSync(path.join(report,'jvm.csv'),'wx')
  const script=`$ErrorActionPreference='Stop'
    [Console]::WriteLine('epoch_ms,cpu_total_ms,rss_bytes')
    while ($true) {
      $p=Get-Process -Id ${server.pid}
      [Console]::WriteLine(([DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds().ToString()+','+[long]$p.TotalProcessorTime.TotalMilliseconds+','+$p.WorkingSet64))
      Start-Sleep -Milliseconds 500
    }`
  monitor=spawn('powershell.exe',['-NoProfile','-NonInteractive','-Command',script],{windowsHide:true,stdio:['ignore',fd,'ignore']})
  fs.closeSync(fd)
}
async function measure(){
  if(mode==='SearchAB'){
    startMonitor()
    return require('./search-ab.cjs').compare({base,load,save,seconds,sql,db,tag})
  }
  const fixture=await workflow(0,true)
  const {reads,account}=fixture
  const results=[]
  startMonitor()
  async function load(id,route,duration){
    const auth=!(route.startsWith('/public/')||id===1||id===38)
    const start=Date.now()
    const r=spawnSync('k6',['run','--quiet','--no-color','--no-usage-report',path.join(__dirname,'api-read.js')],
      {windowsHide:true,encoding:'utf8',timeout:(duration+80)*1000,
       env:{...process.env,SUITE_BASE:base,SUITE_PATH:route,SUITE_AUTH:auth?'yes':'no',
         SUITE_EMAIL:auth?account.email:'',SUITE_PASSWORD:auth?password:'',SUITE_DURATION:String(duration)}})
    let m
    try{m=JSON.parse(r.stdout)}catch{throw Error('Invalid k6 response for '+id+' exit='+r.status+' '+String(r.stderr).slice(0,170).replaceAll(password,'[redacted]'))}
    if(r.status!==0||!(m.success>0)||m.failed||!Number.isFinite(m.trend['p(99)']))throw Error('k6 GET '+id+' '+JSON.stringify(m))
    return {id,route,start,end:Date.now(),...m}
  }
  if(mode==='DesignAB')return require('./design-ab.cjs').compare({fixture,load,save,seconds,sql})
  if(mode==='PostDetailAB')return require('./post-detail-ab.cjs').compare({fixture,load,save,seconds,sql})
  if(mode==='PostListAB')return require('./post-list-ab.cjs').compare({fixture,load,save,seconds,sql})
  const searchOnly=process.env.SUITE_SEARCH_ONLY==='1'
  if(searchOnly){
    // Benchmark seed has 4,380 matching public blogs, exactly 219 full pages.
    for(const [scope,page,size,start,end,n,next] of [
      ['ALL',0,20,0,4,20,true],['POST',1,20,0,4,20,true],
      ['BLOG',4,20,2,6,20,true],['BLOG',217,20,215,218,20,true],
      ['BLOG',218,20,216,218,20,false],['BLOG',219,20,0,-1,0,false],
      ['BLOG',87,50,85,87,30,false],['BLOG',0,1,0,4,1,true],
      ['BLOG',2147483647,100,0,-1,0,false]
    ]){
      const r=await fetch(base+'/search?q=Benchmark&type='+scope+'&page='+page+'&size='+size)
      const body=await r.json()
      if(!r.ok||body.page!==page||body.size!==size||body.startPage!==start||body.endPage!==end||
        body.items?.length!==n||body.hasNext!==next||'totalElements' in body||'totalPages' in body||
        body.items.some(x=>scope!=='ALL'&&x.type!==scope))throw Error('Pagination '+scope+' '+page)
    }
    const assert=require('node:assert/strict')
    async function search(params,status=200){
      const r=await fetch(base+'/search?'+new URLSearchParams(params))
      assert.equal(r.status,status,JSON.stringify(params))
      if(status===200)return r.json()
    }
    const defaults=await search({q:'  bEnChMaRk  '})
    assert.deepEqual(defaults,await search({q:'Benchmark',type:'ALL',page:0,size:20}))
    assert.equal(defaults.items.length,20)
    const key=x=>x.type+':'+x.id
    for(const type of ['ALL','POST','BLOG']){
      const first=await search({q:'Benchmark',type,page:0,size:10})
      const second=await search({q:'Benchmark',type,page:1,size:10})
      const full=await search({q:'Benchmark',type,size:20})
      assert.deepEqual([...first.items,...second.items],full.items)
      assert.equal(new Set(full.items.map(key)).size,20)
    }
    for(const q of ['Benchmark blog 5475','Benchmark post 32850','no-such-title-xyz']){
      const empty=await search({q})
      assert.deepEqual(empty,{items:[],page:0,size:20,startPage:0,endPage:-1,hasNext:false})
    }
    for(const [q,type,id] of [['Benchmark blog 5474','BLOG',5474],['Benchmark post 32844','POST',32844]]){
      const one=await search({q})
      assert.equal(one.items.length,1)
      assert.equal(key(one.items[0]),type+':'+id)
      assert.equal(one.endPage,0)
      assert.equal(one.hasNext,false)
      assert.equal((await search({q,type:type==='BLOG'?'POST':'BLOG'})).items.length,0)
    }
    for(const params of [{},{q:'  '},{q:'x',page:-1},{q:'x',size:0},{q:'x',size:101},{q:'x',type:'UNKNOWN'}]){
      await search(params,400)
    }
    console.log('Search pagination, visibility, validation and ordering checks passed')
  }
  const designOnly=process.env.SUITE_DESIGN_ONLY==='1'
  if(designOnly&&searchOnly)throw Error('Choose only one measurement filter')
  const warmup=Math.min(+seconds,15)
  for(const id of [38,20,31,39,40,17,28,30,41,42,43,22,21,23,37,25,13,32,7,8,10,4,1]){
    if(searchOnly&&id!==38)continue
    if(designOnly&&id!==17&&id!==43)continue
    const route=reads[id]
    console.log('Read',id,route)
    const warm=await load(id,route,warmup)
    const measured=await load(id,route,+seconds)
    results.push({warm,measured})
    save('reads.json',JSON.stringify(results,null,2))
    console.log('GET',id,'n',measured.success,'p95',measured.trend['p(95)'].toFixed(2),'dropped',measured.dropped)
  }
  if(searchOnly||designOnly)return
  const views=sql('SELECT (SELECT sum(page_view_count) FROM blog_daily_stats WHERE blog_id='+fixture.id+'),(SELECT sum(page_view_count) FROM post_daily_stats WHERE post_id='+fixture.postId+');')
  save('view-counts.txt',views)
  const start=Date.now()
  phase='writes'
  for(let i=1;i<=+cycles+5;i++){
    if(i===6)stats.clear()
    await workflow(i)
    if(i>5&&i%10===5)summary('writes.csv')
    if(i%10===5)console.log('Completed write cycles',i-5)
  }
  summary('writes.csv')
  save('write-samples.json',JSON.stringify({start,end:Date.now(),warmup:5,cycles:+cycles,samples:[...stats.values()]},null,2))
}

async function plans(cases){
  const pids=sql("SELECT pid FROM pg_stat_activity WHERE datname=current_database() AND pid<>pg_backend_pid()").split(/\s+/)
  const r=spawnSync('docker',['compose','logs','--no-color','--no-log-prefix','--since',started,'postgres'],
      {encoding:'utf8',maxBuffer:32*1024*1024,windowsHide:true})
  if(r.status!==0)throw Error('Cannot read postgres diagnostic log')
  const byId=new Map()
  let current=0,lines
  const tagPattern=new RegExp('LOG:\\s+suite_'+tag+'_(\\d+)')
  for(let line of r.stdout.split(/\r?\n/)){
    const mark=tagPattern.exec(line)
    if(mark){lines=null;current=+mark[1];continue}
    const entry=/\[(\d+)\]\s+\w+:\s+(.*)$/.exec(line)
    if(entry){
      lines=null
      if(!pids.includes(entry[1])||(!stats.has(current)&&current!==44)||!/^duration: [\d.]+ ms\s+plan:/.test(entry[2]))continue
      if(!byId.has(current))byId.set(current,[])
      lines=[entry[2]]
      byId.get(current).push(lines)
    } else if(lines&&/^\s+\S/.test(line)&&!line.includes('Query Parameters:')){
      lines.push(line.replace(/^\t/,'').replaceAll(password,'[hidden]').replace(/\$2[aby]\$[\w./$]{56}/g,'[hidden]'))
    }
  }
  const rows=[['id','plans','sum_exec_ms','slowest_ms','seq_nodes','index_nodes','buffer_lines']]
  if(cases){
    const counts=[['id','case','total','block_insert','block_update','block_delete','exec_ms']]
    for(const [name,id] of cases){
      const entries=byId.get(id)||[]
      const count=re=>entries.filter(e=>re.test(e.join(' '))).length
      if(!count(/Query Text: update design_drafts /i))throw Error('Missing draft update '+name)
      counts.push([id,name,entries.length,count(/Query Text: insert into design_blocks /i),
        count(/Query Text: update design_blocks /i),count(/Query Text: delete from design_blocks /i),
        entries.reduce((sum,e)=>sum+Number(e[0].split(' ')[1]),0).toFixed(3)])
    }
    save('draft-sql.csv',csv(counts))
  }
  for(let i=1;i<=(cases?.size??43);i++){
    const entries=byId.get(i)||[]
    const details=entries.map(x=>x.join('\n')).join('\n\n')
    const ms=entries.map(x=>Number(x[0].split(' ')[1]))
    rows.push([i,ms.length,ms.reduce((a,b)=>a+b,0).toFixed(3),Math.max(0,...ms),
      (details.match(/Seq Scan/g)||[]).length,(details.match(/Index (Only )?Scan/g)||[]).length,
      (details.match(/Buffers:/g)||[]).length])
    save('plan-'+pad(i)+'.txt',details||'No SQL plan observed for this call.')
  }
  if(mode==='Plans'){
    const signedCount=byId.get(44)?.length??0
    if(signedCount!==0)throw Error('Unexpected signed media SQL')
    save('signed-media.txt','Signed image requests: 2, SQL statements observed: '+signedCount)
  }
  save('sql-summary.csv',csv(rows))
  console.log('Plan coverage',byId.size,rows.filter(r=>r[1]===0).map(r=>r[0]))
  if(!cases&&!byId.get(38)?.some(x=>x.join(' ').includes('Query Text:')))throw Error('Plan capture check failed')
}
