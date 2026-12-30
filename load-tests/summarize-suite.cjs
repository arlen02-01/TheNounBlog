// node load-tests/summarize-suite.cjs <Measure directory> <Plans directory>
const fs=require('node:fs')
const path=require('node:path')
const [measure,plans]=process.argv.slice(2)
const read=(dir,name)=>fs.readFileSync(path.join(dir,name),'utf8').trim()
const json=name=>JSON.parse(read(measure,name))
function table(dir,name){
  // Suite exports only fixed fields and comma-free fixture URLs.
  const [keys,...rows]=read(dir,name).split(/\r?\n/).map(line=>line.split(','))
  return rows.map(row=>{
    if(row.length!==keys.length)throw Error(name)
    return Object.fromEntries(keys.map((k,i)=>[k,row[i]]))
  })
}
if(read(measure,'dataset.txt')!==read(plans,'dataset.txt'))throw Error('Dataset mismatch')
const reads=json('reads.json').map(x=>x.measured)
const writes=table(measure,'writes.csv')
const samples=table(measure,'jvm.csv')
const queries=table(plans,'sql-summary.csv')
const routes=table(plans,'endpoints.csv')
const fmt=n=>n.toFixed(3)
function usage(r){
  const rows=samples.filter(x=>+x.epoch_ms>=r.start&&+x.epoch_ms<=r.end)
  const a=rows[0], b=rows.at(-1)
  if(rows.length<2)return ['','']
  return [fmt(100*(b.cpu_total_ms-a.cpu_total_ms)/(b.epoch_ms-a.epoch_ms)),
    fmt(Math.max(...rows.map(x=>+x.rss_bytes))/1048576)]
}
const out=[['id','method','example_path','status','n','failed','dropped','rps','avg_ms','min_ms','p50_ms','p95_ms','p99_ms','max_ms','avg_bytes','cpu_pct_one_core','peak_rss_MiB','plans','sql_sum_ms','slowest_sql_ms','plan_file']]
if(![42,43].includes(routes.length)||reads.length!==routes.length-20||writes.length!==20)throw Error('Incomplete suite')
for(const {id,method,path:url,status} of routes){
  const r=reads.find(x=>x.id===+id), w=writes.find(x=>x.id===id)
  const q=queries.find(x=>x.id===id)
  if(Boolean(r)===Boolean(w)||!q)throw Error('Missing or duplicate '+id)
  const t=r?.trend
  const values=r?[r.success,r.failed,r.dropped,fmt(r.iterations.rate),
    ...[t.avg,t.min,t.med,t['p(95)'],t['p(99)'],t.max,r.bytes/r.success].map(fmt),...usage(r)]:
    [w.n,w.failures,'','',w.mean_ms,w.min_ms,w.p50_ms,w.p95_ms,w.p99_ms,w.max_ms,w.mean_bytes,'','']
  out.push([id,method,url,status,...values,q.plans,q.sum_exec_ms,q.slowest_ms,
    path.relative(measure,path.join(plans,'plan-'+id.padStart(2,'0')+'.txt')).replaceAll('\\','/')])
}
fs.writeFileSync(path.join(measure,'summary.csv'),out.map(row=>row.join(',')).join('\r\n')+'\r\n')
console.log('Write batch including warmup: CPU %, peak RSS MiB',usage(json('write-samples.json')))
