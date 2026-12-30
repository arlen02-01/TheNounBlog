const assert=require('node:assert/strict')

module.exports=async function statsCheck({fixture,sql,save,cycles}){
  const {id,postId,call,reads}=fixture
  assert(Number.isSafeInteger(id)&&Number.isSafeInteger(postId))
  const end=reads[42].split('&to=')[1]
  assert.match(end,/^\d{4}-\d\d-\d\d$/)
  const date=i=>new Date(Date.parse(end)-i*86400000).toISOString().slice(0,10)
  const results=[]
  let existing=1
  for(const count of [100,1000]){
    // Populate one row per post per day, ordered by day then post.
    sql(`BEGIN;
      INSERT INTO posts(blog_id,author_user_id,slug,post_status,visibility,title,draft_body_json,published_at,created_at,updated_at)
      SELECT blog_id,author_user_id,'scale-'||i,'PUBLISHED','PUBLIC','Statistics '||i,'{}',DATE '${end}'-1095,DATE '${end}'-1095,now()
      FROM posts CROSS JOIN generate_series(${existing+1},${count}) i WHERE post_id=${postId};
      INSERT INTO post_daily_stats(stat_date,post_id,page_view_count)
      SELECT DATE '${end}'-d,p.post_id,1+p.post_id%10
      FROM posts p CROSS JOIN generate_series(0,1094) d
      WHERE p.blog_id=${id} AND (p.post_id=${postId} OR substring(p.slug from '[0-9]+$')::int > ${existing})
      AND (${existing}=1 OR p.post_id<>${postId})
      ORDER BY 1,2 ON CONFLICT(stat_date,post_id) DO UPDATE SET page_view_count=excluded.page_view_count;
      INSERT INTO blog_daily_stats(stat_date,blog_id,page_view_count)
      SELECT DATE '${end}'-d,${id},(SELECT sum(1+post_id%10) FROM posts WHERE blog_id=${id})
      FROM generate_series(0,1094) d ON CONFLICT(stat_date,blog_id) DO UPDATE SET page_view_count=excluded.page_view_count;
      COMMIT; ANALYZE posts; ANALYZE post_daily_stats; ANALYZE blog_daily_stats;`)
    existing=count
    const ids=sql('SELECT post_id FROM posts WHERE blog_id='+id+' ORDER BY post_id%10 DESC,post_id').split(/\s+/).map(Number)
    assert.equal(ids.length,count)
    const daily=ids.reduce((s,k)=>s+1+k%10,0)
    const cases=[]
    for(const days of [30,365,1095]){
      const from=date(days-1)
      for(const api of [41,42]){
        if(api===41&&count!==100)continue
        const route=reads[api].split('?')[0]+'?from='+from+'&to='+end
        const range=" between DATE '"+from+"' and DATE '"+end+"'"
        const stmt=api===41?'select * from blog_daily_stats where blog_id='+id+' and stat_date'+range+' order by stat_date':
          'select p.post_id,p.title,sum(s.page_view_count) from post_daily_stats s join posts p on p.post_id=s.post_id where p.blog_id='+id+' and p.deleted_at is null and s.stat_date'+range+' group by p.post_id,p.title order by sum(s.page_view_count) desc,p.post_id'
        save('plan-'+api+'-'+count+'-'+days+'.txt',sql('EXPLAIN (ANALYZE,BUFFERS,TIMING OFF) '+stmt))
        cases.push({api,route,days,count,samples:[]})
      }
    }
    for(let i=-5;i<cycles;i++){
      for(const c of (i%2?cases:[...cases].reverse())){
        const start=performance.now()
        const r=await call(0,'GET',c.route)
        const ms=performance.now()-start
        if(c.api===41){
          assert.equal(r.totalPageViews,daily*c.days)
          assert.equal(r.daily.length,c.days)
          r.daily.forEach((v,j)=>assert(v.date===date(c.days-j-1)&&v.pageViews===daily))
        }else{
          assert.equal(r.length,count)
          r.forEach((v,j)=>assert(v.postId===ids[j]&&v.pageViews===c.days*(1+ids[j]%10)))
        }
        if(i>=0)c.samples.push(ms)
      }
    }
    for(const c of cases){
      const sorted=[...c.samples].sort((a,b)=>a-b)
      c.avg=sorted.reduce((s,t)=>s+t,0)/cycles
      c.p95=sorted[Math.ceil(cycles*.95)-1]
      console.log(c.api,count,c.days,c.avg.toFixed(2),c.p95.toFixed(2))
      results.push(c)
    }
    save('stats.json',JSON.stringify(results,null,2))
  }
}
