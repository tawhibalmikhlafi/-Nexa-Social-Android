import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const buckets = new Set(["post-media","group-media","clips-media","clip-covers","story-media","world-media"]);
function respond(status: number, body: object) {
  return new Response(JSON.stringify(body), {status,headers:{"Content-Type":"application/json"}});
}
Deno.serve(async (req) => {
  if(req.method!=="POST") return respond(405,{error:"method"});
  const workerKey=req.headers.get("x-nexa-cleanup-key")??"";
  if(!/^[a-f0-9]{64}$/.test(workerKey)) return respond(401,{error:"unauthorized"});
  const url=Deno.env.get("SUPABASE_URL")?.replace(/\/$/,"");
  const service=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")??Deno.env.get("SUPABASE_SECRET_KEY");
  if(!url||!service) return respond(503,{error:"configuration"});
  const headers={apikey:service,Authorization:`Bearer ${service}`,"Content-Type":"application/json"};
  async function rpc(name:string, body:object){
    return await fetch(`${url}/rest/v1/rpc/${name}`,{method:"POST",headers,body:JSON.stringify(body)});
  }
  const claimed=await rpc("nexa_cleanup_claim",{p_key:workerKey});
  if(!claimed.ok) return respond(403,{error:"unauthorized_or_unavailable"});
  const jobs=await claimed.json();
  if(!Array.isArray(jobs)) return respond(502,{error:"invalid_jobs"});
  let done=0,failed=0;
  for(const job of jobs){
    let ok=false;
    try{
      if(buckets.has(job.bucket)&&typeof job.path==="string"&&/^[a-zA-Z0-9_./-]+$/.test(job.path)&&!job.path.includes("..")){
        const r=await fetch(`${url}/storage/v1/object/${encodeURIComponent(job.bucket)}`,{method:"DELETE",headers,body:JSON.stringify({prefixes:[job.path]})});
        ok=r.ok;
      }
    }catch{ok=false;}
    try{
      const result=await rpc("nexa_cleanup_finish",{p_key:workerKey,p_id:job.id,p_lease:job.lease,p_ok:ok});
      if(result.ok && ok) done++;else failed++;
    }catch{failed++;}
  }
  return respond(200,{claimed:jobs.length,done,failed});
});
