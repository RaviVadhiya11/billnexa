// Account deletion requires a verified current session AND fresh password authentication.
// No user ID is accepted from the caller. Never log request bodies or credentials.
const reply = (status:number, body:Record<string,unknown>) =>
  new Response(JSON.stringify(body), {status,headers:{"Content-Type":"application/json","Cache-Control":"no-store"}});
Deno.serve(async (req:Request) => {
  if(req.method!=="POST") return reply(405,{error:"method_not_allowed"});
  const bearer=req.headers.get("Authorization")||"";
  if(!/^Bearer [A-Za-z0-9_.-]+$/.test(bearer)||bearer.length>8192) return reply(401,{error:"unauthorized"});
  const url=Deno.env.get("SUPABASE_URL"), anon=Deno.env.get("SUPABASE_ANON_KEY"), service=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url||!anon||!service) return reply(503,{error:"configuration_unavailable"});
  try {
    const current=await fetch(url+"/auth/v1/user",{headers:{apikey:anon,Authorization:bearer}});
    if(!current.ok) return reply(401,{error:"unauthorized"});
    const user=await current.json();
    if(!user.id||!user.email||!user.email_confirmed_at) return reply(403,{error:"verified_email_required"});
    const raw=await req.text();
    if(raw.length>4096) return reply(400,{error:"invalid_request"});
    let data;try{data=JSON.parse(raw)}catch{return reply(400,{error:"invalid_request"})}
    if(data?.confirm!=="DELETE"||typeof data.password!=="string"||!data.password||data.password.length>1024)return reply(400,{error:"confirmation_required"});
    const fresh=await fetch(url+"/auth/v1/token?grant_type=password",{method:"POST",headers:{apikey:anon,"Content-Type":"application/json"},body:JSON.stringify({email:user.email,password:data.password})});
    if(fresh.status===429)return reply(429,{error:"rate_limited"});
    if(!fresh.ok)return reply(403,{error:"reauthentication_failed"});
    const session=await fresh.json();
    if(session.user?.id!==user.id||typeof session.access_token!=="string")return reply(403,{error:"reauthentication_failed"});
    // Revoke refresh sessions before deleting. Access tokens can remain valid until expiry.
    const revoked=await fetch(url+"/auth/v1/logout?scope=global",{method:"POST",headers:{apikey:anon,Authorization:"Bearer "+session.access_token}});
    if(!revoked.ok)return reply(503,{error:"revocation_failed"});
    const deleted=await fetch(url+"/auth/v1/admin/users/"+encodeURIComponent(user.id),{method:"DELETE",headers:{apikey:service,Authorization:"Bearer "+service}});
    if(!deleted.ok)return reply(503,{error:"deletion_failed"});
    return reply(200,{deleted:true});
  }catch{return reply(503,{error:"service_unavailable"});}
});
