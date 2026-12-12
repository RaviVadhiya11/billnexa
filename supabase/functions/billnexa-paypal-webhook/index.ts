const env=(k:string)=>Deno.env.get(k)||"";
const base="https://api-m.paypal.com";
const reply=(v:unknown,status=200)=>Response.json(v,{status,headers:{"Cache-Control":"no-store"}});
async function ppToken(){
 const id=env("PAYPAL_CLIENT_ID"),secret=env("PAYPAL_CLIENT_SECRET");
 if(!id||!secret)throw Error("configuration_pending");
 const r=await fetch(base+"/v1/oauth2/token",{method:"POST",headers:{Authorization:"Basic "+btoa(id+":"+secret),"Content-Type":"application/x-www-form-urlencoded"},body:"grant_type=client_credentials",signal:AbortSignal.timeout(15000)});
 if(!r.ok)throw Error("paypal_auth_failed");
 const j=await r.json();if(typeof j.access_token!=="string")throw Error("paypal_auth_failed");return j.access_token as string;
}
async function pp(token:string,path:string,method="GET",body?:unknown,requestId?:string){
 const r=await fetch(base+path,{method,headers:{Authorization:"Bearer "+token,"Content-Type":"application/json",...(requestId?{"PayPal-Request-Id":requestId}:{})},body:body===undefined?undefined:JSON.stringify(body),signal:AbortSignal.timeout(15000)});
 if(!r.ok)throw Error("paypal_request_failed");return await r.json();
}
async function db(path:string,method="GET",body?:unknown,prefer="return=representation"){
 const key=env("SUPABASE_SERVICE_ROLE_KEY");
 if(!key)throw Error("configuration_pending");
 const r=await fetch(env("SUPABASE_URL")+"/rest/v1/"+path,{method,headers:{apikey:key,Authorization:"Bearer "+key,"Content-Type":"application/json",Prefer:prefer},body:body===undefined?undefined:JSON.stringify(body),signal:AbortSignal.timeout(10000)});
 if(!r.ok)throw Error("storage_unavailable");const raw=await r.text();return raw?JSON.parse(raw):null;
}
const planId=(plan:string)=>env(plan==="yearly"?"PAYPAL_YEARLY_PLAN_ID":"PAYPAL_MONTHLY_PLAN_ID");
const price=(plan:string)=>plan==="yearly"?14.99:1.99;
const rows="billnexa_paypal_subscriptions";
const eq=(v:string)=>encodeURIComponent(v);
function approveLink(d:any){
 const href=d.links?.find((l:any)=>l.rel==="approve")?.href;
 if(!href)return null;
 const u=new URL(href);
 if(u.protocol!=="https:"||!["www.paypal.com","paypal.com"].includes(u.hostname)||u.username||u.password)return null;
 return u.href;
}
function addPeriod(t:number,months:number){
 const d=new Date(t),day=d.getUTCDate();d.setUTCDate(1);d.setUTCMonth(d.getUTCMonth()+months);
 const last=new Date(Date.UTC(d.getUTCFullYear(),d.getUTCMonth()+1,0)).getUTCDate();d.setUTCDate(Math.min(day,last));return d.getTime();
}
async function reconcile(row:any,token:string){
 const checked=new Date().toISOString();
 const sid=row.provider_id;if(!/^I-[A-Z0-9]+$/.test(sid||""))return {active:false,status:"PENDING"};
 const sub=await pp(token,"/v1/billing/subscriptions/"+sid);
 if(sub.id!==sid||sub.custom_id!==row.request_id||sub.plan_id!==planId(row.plan)||sub.plan_overridden===true||Number(sub.quantity||1)!==1)throw Error("subscription_mismatch");
 let paidUntil:number|null=null;
 if(["ACTIVE","CANCELLED","EXPIRED","SUSPENDED"].includes(sub.status)){
  const months=row.plan==="yearly"?12:1,now=Date.now(),start=Math.max(Date.parse(row.created_at)-86400000,now-(months===12?367:34)*86400000);
  const end=new Date(now).toISOString(),from=new Date(start).toISOString();
  const q=await pp(token,"/v1/billing/subscriptions/"+sid+"/transactions?start_time="+eq(from)+"&end_time="+eq(end));
  if(!Array.isArray(q.transactions))throw Error("transaction_list_unavailable");
  if(q.links?.some((x:any)=>x.rel==="next"))throw Error("transaction_pagination_review");
  const latest=q.transactions.filter((t:any)=>Number.isFinite(Date.parse(t.time))).sort((a:any,b:any)=>Date.parse(b.time)-Date.parse(a.time))[0];
  // Do not fall back to older payments after refund/reversal/failure of latest payment.
  const amount=latest?.amount_with_breakdown?.gross_amount;
  if(latest?.status==="COMPLETED"&&amount?.currency_code==="USD"&&Number(amount.value)===price(row.plan)&&Date.parse(latest.time)<=now){
   paidUntil=addPeriod(Date.parse(latest.time),months);
   const next=Date.parse(sub.billing_info?.next_billing_time||"");
   if(sub.status==="ACTIVE"&&Number.isFinite(next))paidUntil=Math.min(paidUntil,next);
  }
 }
 const until=paidUntil!==null&&paidUntil>Date.now()?new Date(paidUntil).toISOString():null;
 await db("rpc/billnexa_apply_paypal_check","POST",{p_id:sid,p_status:sub.status,p_paid_until:until,p_checked_at:checked});
 return {active:!!until,status:sub.status,valid_until:until,approval_url:sub.status==="APPROVAL_PENDING"?approveLink(sub):null};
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
  // Verify subscription against provider; signed notification alone is not proof of paid access.
  if(subscription&&/^I-[A-Z0-9]+$/.test(subscription)){
    const row=(await db(rows+"?provider_id=eq."+eq(subscription)+"&select=*"))[0];
    if(row)await reconcile(row,token);
  }
  return reply({received:true});
 }catch(_){return reply({error:"processing_unavailable"},503);}
});