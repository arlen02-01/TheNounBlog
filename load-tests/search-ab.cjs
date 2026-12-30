// Compile the pre-pagination search under distinct class names in the suite's disposable directory.
const fs=require('node:fs')
const path=require('node:path')
const {execFileSync}=require('node:child_process')
const assert=require('node:assert/strict')
const ref='da59b9f6129245f0751097e6a547f409b7911b47'
function compile(work,java,javaArgs){
  const args=fs.readFileSync(javaArgs,'utf8')
  const cp=args.match(/-cp "([^"]+)"/)[1]
  const files=[]
  for(const file of ['PublicSearchController','PublicSearchService','provider/PublicSearch','provider/PublicSearchPostgreSqlImpl','dto/response/SearchResultResponse']){
    const src=execFileSync('git',['show',ref+':apps/api-user/src/main/java/com/arlen/api_user/search/'+file+'.java'],{encoding:'utf8',windowsHide:true})
    const legacy=src.replace(/PublicSearch(?!Request)|SearchResultResponse/g,'Baseline$&')
      .replace(/^import lombok\..*$/gm,'').replace('@RequiredArgsConstructor','')
      .replace('@GetMapping','@GetMapping(params="baseline")')
      .replace(/public class (\w+)[^{]*\{\s*private final (\w+) (\w+);/, '$&\n    public $1($2 dependency){this.$3=dependency;}')
    const target=path.join(work,'Baseline'+path.basename(file)+'.java')
    fs.writeFileSync(target,legacy)
    files.push(target)
  }
  const classes=path.join(work,'classes')
  fs.mkdirSync(classes)
  const norm=s=>'"'+s.replaceAll('\\','/')+'"'
  const params=path.join(work,'compile.args')
  fs.writeFileSync(params,['-encoding UTF-8 -proc:none -cp',norm(cp),'-d',norm(classes),...files.map(norm)].join('\n'))
  execFileSync(path.join(path.dirname(java),'javac.exe'),['@'+params],{windowsHide:true})
  fs.writeFileSync(javaArgs,args.replace(cp,classes.replaceAll('\\','/')+';'+cp))
}
async function compare({base,load,save,seconds,sql,db,tag}){
  const route='/search?q=Benchmark&type=ALL&page=0&size=20'
  const urls={A:route+'&baseline=1',B:route}
  for(const [scope,page] of [['ALL',0],['BLOG',4],['POST',1],['BLOG',218],['BLOG',219]]){
    const [a,b]=await Promise.all(Object.values(urls).map(async url=>{
      const res=await fetch(base+url.replace('ALL',scope).replace('page=0','page='+page))
      assert.equal(res.status,200)
      return res.json()
    }))
    assert.ok(a.totalPages>0 && !('totalPages' in b))
    assert.deepEqual(a.items,b.items)
    assert.equal(b.hasNext,page+1<a.totalPages)
  }
  console.log('Search A/B parity passed')
  for(const url of Object.values(urls))await load(38,url,15)
  const result=[]
  const started=new Date(Date.now()-2000).toISOString()
  const mark=i=>sql("DO $$ BEGIN RAISE LOG 'ab_"+tag+"_"+i+"'; END $$;",'postgres')
  for(const variant of 'ABBA'){
    mark(result.length)
    const r=await load(38,urls[variant],+seconds)
    result.push({variant,...r})
    save('comparison.json',JSON.stringify(result,null,2))
    console.log(variant,r.success,r.trend.avg,r.trend['p(95)'],r.dropped)
  }
  mark(4)
  const pids=sql("SELECT pid FROM pg_stat_activity WHERE datname=current_database() AND pid<>pg_backend_pid()").split(/\s+/)
  const logs=execFileSync('docker',['compose','logs','--no-color','--no-log-prefix','--since',started,'postgres'],{encoding:'utf8',maxBuffer:64*1024*1024,windowsHide:true})
  let i=-1
  const stats=result.map(()=>({count:0,ms:0}))
  for(const line of logs.split(/\r?\n/)){
    const marker=line.match(new RegExp('LOG:\\s+ab_'+tag+'_(\\d+)'))
    if(marker)i=+marker[1]
    const m=line.match(/\[(\d+)\]\s+LOG:\s+duration: ([\d.]+) ms\s+execute [^:]+:\s+SELECT (?:type,|'BLOG'|COUNT\(\*\))/i)
    if(m&&stats[i]&&pids.includes(m[1])){
      stats[i].count++
      stats[i].ms+=Number(m[2])
    }
  }
  for(const [j,r] of result.entries()){
    r.sqlCount=stats[j].count
    if(r.sqlCount===r.success*(r.variant==='A'?3:1))r.sqlMsPerRequest=stats[j].ms/r.success
    console.log(r.variant,r.sqlCount,r.sqlMsPerRequest)
  }
  save('comparison.json',JSON.stringify(result,null,2))
}
module.exports={compile,compare}
