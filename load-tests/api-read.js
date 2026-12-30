import http from 'k6/http'
import { check } from 'k6'
import { Counter } from 'k6/metrics'

const bytes = new Counter('response_body_bytes')
const url = __ENV.SUITE_BASE + __ENV.SUITE_PATH
const auth = __ENV.SUITE_AUTH === 'yes'
const duration = Number(__ENV.SUITE_DURATION)
export const options = {
  scenarios: { read: {executor:'constant-arrival-rate', rate:10, timeUnit:'1s',
    duration:duration+'s', preAllocatedVUs:20, maxVUs:20} },
  summaryTrendStats:['avg','min','med','p(95)','p(99)','max'],
  thresholds: { checks:['rate==1'] }
}

export function setup(){
  if(!auth)return ''
  const res=http.get(__ENV.SUITE_BASE+'/auth')
  const c=res.json()
  const login=http.post(__ENV.SUITE_BASE+'/auth/login',
    JSON.stringify({email:__ENV.SUITE_EMAIL,password:__ENV.SUITE_PASSWORD}),
    {headers:{'Content-Type':'application/json',[c.headerName]:c.token}})
  if(login.status!==204)throw new Error('Test session failed')
  return http.cookieJar().cookiesForURL(url).JSESSIONID[0]
}

import { Trend } from 'k6/metrics'
const latency=new Trend('api_ms',true)
export default function(sessionId){
  const r=http.get(url,{cookies:auth?{JSESSIONID:{value:sessionId,replace:true}}:{},
    redirects:0,responseType:'binary',timeout:'30s'})
  check(r,{'GET 200':x=>x.status===200})
  latency.add(r.timings.duration)
  bytes.add(r.body ? r.body.byteLength : 0)
}

export function handleSummary(data){
  const m=data.metrics
  const get=(name)=>m[name]?m[name].values:{}
  const checks=get('checks')
  return {stdout:JSON.stringify({trend:get('api_ms'),success:checks.passes,failed:checks.fails,
    dropped:get('dropped_iterations').count||0,bytes:get('response_body_bytes').count,
    iterations:get('iterations'),duration})}
}
