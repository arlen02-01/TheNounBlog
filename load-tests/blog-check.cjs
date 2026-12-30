const assert=require('node:assert/strict')
const fs=require('node:fs')

module.exports=async function check({base,sql,save,stopServer,restart}){
  const date=sql("SELECT (now() AT TIME ZONE 'Asia/Seoul')::date")
  assert.match(date,/^\d{4}-\d{2}-\d{2}$/)
  const today="DATE '"+date+"'"
  const repo=fs.readFileSync('modules/persistence/src/main/java/com/arlen/persistence/repository/RecommendationRepository.java','utf8')
  const queries=[...repo.matchAll(/@Query\(value = """([\s\S]*?)""", nativeQuery = true\)\s+List<PopularBlogRow>/g)]
  assert.equal(queries.length,2)
  const periods={TODAY:0,LAST_7_DAYS:6,LAST_30_DAYS:29,ALL_TIME:null}
  function query(index,days){
    return queries[index][1].replaceAll(':from',days===null?'NULL':today+' - '+days).replaceAll(':to',today)
  }
  async function compare(){
    for(const [period,days] of Object.entries(periods)){
      const expected=JSON.parse(sql("SELECT coalesce(json_agg(t),'[]') FROM ("+query(0,days)+") t"))
      const response=await fetch(base+'/public/blogs/popular?period='+period)
      assert.equal(response.status,200)
      assert.deepEqual((await response.json()).blogs,expected,period)
    }
  }
  function verify(){
    assert.equal(sql(`WITH expected AS (
      SELECT blog_id,coalesce(sum(page_view_count) FILTER(WHERE stat_date>=${today}-6),0) a,
        coalesce(sum(page_view_count) FILTER(WHERE stat_date>=${today}-29),0) b,sum(page_view_count) c
      FROM blog_daily_stats WHERE stat_date<${today} GROUP BY blog_id)
      SELECT count(*) FROM expected FULL JOIN blog_view_summary USING(blog_id)
      WHERE (a,b,c) IS DISTINCT FROM (views_6d,views_29d,views_all)`),'0')
    assert.equal(sql(`SELECT count(*) FROM (SELECT * FROM blog_view_aggregation_history) h
      FULL JOIN (SELECT stat_date,blog_id,page_view_count FROM blog_daily_stats WHERE stat_date BETWEEN ${today}-29 AND ${today}-1) d
      USING(stat_date,blog_id) WHERE h.page_view_count IS DISTINCT FROM d.page_view_count`),'0')
  }
  verify()
  await compare()
  const timings={}
  for(const [period,days] of Object.entries(periods)){
    if(days===0)continue
    const order='ABABBAABBA'
    const output=sql([...order].map(x=>'EXPLAIN (ANALYZE,TIMING OFF) '+query(x==='A'?0:1,days)+';').join('\n'))
    const times=[...output.matchAll(/Execution Time: ([\d.]+)/g)].map(m=>Number(m[1]))
    assert.equal(times.length,order.length)
    timings[period]=[...order].map((x,i)=>({x,ms:times[i]})).slice(2)
  }
  save('execution.json',JSON.stringify(timings,null,2))
  // Only the suite-owned disposable clone reaches this fixture.
  const ids=sql('SELECT "blogId" FROM ('+query(0,null)+') t').split(/\s+/).map(Number)
  assert.equal(ids.length,5)
  assert(ids.every(Number.isSafeInteger))
  const [a,b,c,d,e]=ids
  sql(`BEGIN;
    TRUNCATE blog_view_aggregation_history,blog_view_summary,blog_daily_stats;
    INSERT INTO blog_daily_stats(stat_date,blog_id,page_view_count) VALUES
      (${today}-31,${a},3),(${today}-30,${b},4),(${today}-29,${a},5),
      (${today}-8,${b},6),(${today}-7,${a},7),(${today}-6,${b},2),
      (${today}-3,${e},0),(${today}-2,${c},8),(${today}-1,${a},1),
      (${today},${d},10),(${today},${b},8);
    UPDATE aggregation_status SET last_aggregation_date=${today}-3 WHERE aggregation_type='BLOG_VIEW';
    INSERT INTO blog_view_summary VALUES (${a},7,15,15),(${b},8,12,12),(${e},0,0,0);
    INSERT INTO blog_view_aggregation_history SELECT stat_date,blog_id,page_view_count
      FROM blog_daily_stats WHERE stat_date BETWEEN ${today}-31 AND ${today}-3;
    UPDATE blog_view_aggregation_history SET page_view_count=99 WHERE stat_date=${today}-8;
    DELETE FROM blog_view_aggregation_history WHERE stat_date=${today}-30;
    COMMIT;`)
  await compare()
  await stopServer()
  await restart()
  verify()
  await compare()
  console.log('Blog aggregation: initialization, fallback, two-day recovery, history repair and four periods passed')
}
