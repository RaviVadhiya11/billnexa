const base="https://api-m.paypal.com";
const env=(k:string)=>Deno.env.get(k)||"";
const reply=(data:unknown,status=200)=>Response.json(data,{status,headers:{"Cache-Control":"no-store"}});
async function ppToken(){
 const id=env("PAYPAL_CLIENT_ID"),secret=env("PAYPAL_CLIENT_SECRET");
 if(!id||!secret)throw Error("missing_configuration");
 const r=await fetch(base+"/v1/oauth2/token",{method:"POST",headers:{Authorization:"Basic "+btoa(id+":"+secret),"Content-Type":"application/x-www-form-urlencoded"},body:"grant_type=client_credentials",signal:AbortSignal.timeout(15000)});
 if(!r.ok)throw Error("paypal_auth_failed");
 const j=await r.json();if(typeof j.access_token!=="string")throw Error("paypal_auth_failed");return j.access_token;
}
const types=new Set(["PAYMENT.SALE.COMPLETED","PAYMENT.SALE.REFUNDED","PAYMENT.SALE.REVERSED","BILLING.SUBSCRIPTION.ACTIVATED","BILLING.SUBSCRIPTION.CANCELLED","BILLING.SUBSCRIPTION.SUSPENDED","BILLING.SUBSCRIPTION.EXPIRED","BILLING.SUBSCRIPTION.PAYMENT.FAILED","BILLING.SUBSCRIPTION.UPDATED","BILLING.SUBSCRIPTION.CREATED"]);
Deno.serve(async(req)=>{
 if(req.method!=="POST")return reply({error:"method"},405);
 const headers=["paypal-auth-algo","paypal-cert-url","paypal-transmission-id","paypal-transmission-sig","paypal-transmission-time"];
 if(headers.some(k=>!req.headers.get(k)))return reply({error:"missing_signature"},400);
 const webhookId=env("PAYPAL_WEBHOOK_ID");
 if(!webhookId)return reply({error:"configuration_pending"},503);
 try{
  const raw=await req.text();if(raw.length>262144)return reply({error:"too_large"},413);
  const event=JSON.parse(raw);
  if(typeof event.id!=="string"||event.id.length>200||typeof event.event_type!=="string")return reply({error:"invalid_event"},400);
  const token=await ppToken();
  const verify=await fetch(base+"/v1/notifications/verify-webhook-signature",{method:"POST",headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},body:JSON.stringify({auth_algo:req.headers.get(headers[0]),cert_url:req.headers.get(headers[1]),transmission_id:req.headers.get(headers[2]),transmission_sig:req.headers.get(headers[3]),transmission_time:req.headers.get(headers[4]),webhook_id:webhookId,webhook_event:event}),signal:AbortSignal.timeout(15000)});
  if(!verify.ok)return reply({error:"verification_unavailable"},503);
  if((await verify.json()).verification_status!=="SUCCESS")return reply({error:"invalid_signature"},400);
  if(!types.has(event.event_type))return reply({received:true});
  const resource=event.resource||{};
  const clean=(v:unknown)=>typeof v==="string"&&v.length<=200?v:null;
  const subscription=event.event_type.startsWith("BILLING.SUBSCRIPTION.")?clean(resource.id):clean(resource.billing_agreement_id);
  const service=env("SUPABASE_SERVICE_ROLE_KEY");
  if(!service)return reply({error:"configuration_pending"},503);
  const write=await fetch(env("SUPABASE_URL")+"/rest/v1/billnexa_paypal_events?on_conflict=event_id",{method:"POST",headers:{apikey:service,Authorization:"Bearer "+service,"Content-Type":"application/json",Prefer:"resolution=ignore-duplicates,return=minimal"},body:JSON.stringify({event_id:event.id,event_type:event.event_type,resource_id:clean(resource.id),subscription_id:subscription,provider_created_at:clean(event.create_time)}),signal:AbortSignal.timeout(10000)});
  if(!write.ok)return reply({error:"storage_unavailable"},503);
  // Inbox only: never grant access solely from a webhook or approval redirect.
  return reply({received:true});
 }catch(_){return reply({error:"processing_unavailable"},503);}
});