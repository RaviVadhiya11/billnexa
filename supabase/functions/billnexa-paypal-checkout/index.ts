const env=(k:string)=>Deno.env.get(k)||"";
const base="https://api-m.paypal.com";
const reply=(v:unknown,status=200)=>Response.json(v,{status,headers:{"Cache-Control":"no-store"}});
// Only fixed diagnostic codes and HTTP statuses are logged or returned. Never log tokens, IDs or provider payloads.
class CheckoutError extends Error {constructor(public code:string, public providerHttp?:number){super(code);}}
const fail=(code:string,http?:number):never=>{throw new CheckoutError(code,http);};
async function ppToken(){
 const id=env("PAYPAL_CLIENT_ID"),secret=env("PAYPAL_CLIENT_SECRET");
 if(!id||!secret)throw Error("configuration_pending");
 const r=await fetch(base+"/v1/oauth2/token",{method:"POST",headers:{Authorization:"Basic "+btoa(id+":"+secret),"Content-Type":"application/x-www-form-urlencoded"},body:"grant_type=client_credentials",signal:AbortSignal.timeout(15000)});
 if(!r.ok)fail("paypal_auth_failed",r.status);
 const j=await r.json();if(typeof j.access_token!=="string")throw Error("paypal_auth_failed");return j.access_token as string;
}
async function pp(token:string,path:string,method="GET",body?:unknown,requestId?:string){
 const r=await fetch(base+path,{method,headers:{Authorization:"Bearer "+token,"Content-Type":"application/json",...(requestId?{"PayPal-Request-Id":requestId}:{})},body:body===undefined?undefined:JSON.stringify(body),signal:AbortSignal.timeout(15000)});
 if(!r.ok){const stage=method==="POST"?"paypal_create_failed":path.includes("/transactions?")?"paypal_transactions_failed":"paypal_subscription_lookup_failed";fail(stage,r.status);}return await r.json();
}
async function db(path:string,method="GET",body?:unknown,prefer="return=representation"){
 const key=env("SUPABASE_SERVICE_ROLE_KEY");
 if(!key)throw Error("configuration_pending");
 const r=await fetch(env("SUPABASE_URL")+"/rest/v1/"+path,{method,headers:{apikey:key,Authorization:"Bearer "+key,"Content-Type":"application/json",Prefer:prefer},body:body===undefined?undefined:JSON.stringify(body),signal:AbortSignal.timeout(10000)});
 if(!r.ok)fail(path.startsWith("rpc/")?"membership_reconciliation_failed":"storage_unavailable",r.status);const raw=await r.text();return raw?JSON.parse(raw):null;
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
 if(sub.id!==sid)fail("subscription_id_mismatch");
 if(sub.custom_id!==row.request_id)fail("subscription_billing_reference_mismatch");
 if(sub.plan_id!==planId(row.plan))fail("subscription_plan_mismatch");
 if(sub.plan_overridden===true||Number(sub.quantity||1)!==1)fail("subscription_terms_mismatch");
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
Deno.serve(async(req)=>{
 if(req.method==="GET")return new Response("<!doctype html><meta name='viewport' content='width=device-width'><title>BillNexa</title><h1>Return to BillNexa</h1><p>Open the app and select Refresh membership. Your payment will be verified by the server. This page does not confirm payment.</p>",{headers:{"Content-Type":"text/html; charset=utf-8","Cache-Control":"no-store","Content-Security-Policy":"default-src 'none'"}});
 if(req.method!=="POST")return reply({error:"method"},405);
 const auth=req.headers.get("Authorization")||"";
 if(!auth.startsWith("Bearer "))return reply({error:"unauthorized"},401);
 try{
  const u=await fetch(env("SUPABASE_URL")+"/auth/v1/user",{headers:{apikey:env("SUPABASE_ANON_KEY"),Authorization:auth},signal:AbortSignal.timeout(10000)});
  if(!u.ok)return reply({error:"unauthorized"},401);
  const user=(await u.json()).id;if(!user)return reply({error:"unauthorized"},401);
  const body=await req.json();const action=body.action;
  let row=(await db(rows+"?user_id=eq."+eq(user)+"&select=*"))[0];
  if(action==="refresh"){
   if(!row?.provider_id)return reply({active:false,message:"No PayPal subscription recorded"});
   const {approval_url:_,...info}=await reconcile(row,await ppToken());
   return reply({...info,message:info.active?"Payment verified. Refreshing membership.":info.status==="APPROVAL_PENDING"?"Your "+row.plan+" PayPal agreement is awaiting approval. No paid membership is verified.":"No verified active payment yet."});
  }
  if(action!=="start"||!["monthly","yearly"].includes(body.plan))return reply({error:"invalid_request"},400);
  if(env("PAYPAL_CHECKOUT_ENABLED")!=="true")return reply({message:"PayPal checkout is not enabled yet. No payment was started."});
  const check=await fetch(env("SUPABASE_URL")+"/functions/v1/billnexa-paypal-status",{method:"POST",headers:{Authorization:auth,apikey:env("SUPABASE_ANON_KEY"),"Content-Type":"application/json"},body:"{}",signal:AbortSignal.timeout(45000)});
  const config=check.ok?await check.json():null;
  if(!config?.ready)return reply({message:"PayPal setup incomplete. No payment was started.",diagnostic:config?.message||("Configuration check HTTP "+check.status),monthly_detail:config?.monthly_detail,yearly_detail:config?.yearly_detail,webhook_detail:config?.webhook_detail,missing:config?.missing});
  const token=await ppToken();
  if(row?.provider_id){
   const info=await reconcile(row,token);
   if(info.approval_url&&row.plan===body.plan)return reply({approval_url:info.approval_url,message:"Continue existing "+row.plan+" checkout. Review the selected plan in PayPal before approving."});
   // Never send an approval URL for a different plan, or silently replace a previous agreement.
   const {approval_url:_,...safeInfo}=info;
   if(info.status==="APPROVAL_PENDING")return reply({...safeInfo,message:row.plan===body.plan?"Your existing "+row.plan+" agreement is awaiting approval; its checkout link is unavailable. Contact support.":"Your previous "+row.plan+" checkout is still awaiting approval. Select the same plan to resume it, or contact support to resolve it before changing plans."});
   return reply({...safeInfo,message:info.active?"Your existing subscription is active.":"An existing PayPal agreement needs review before a new purchase."});
  }
  if(!row){
   await db(rows+"?on_conflict=user_id","POST",{user_id:user,plan:body.plan},"resolution=ignore-duplicates,return=minimal");
   row=(await db(rows+"?user_id=eq."+eq(user)+"&select=*"))[0];
  }
  if(!row||row.plan!==body.plan||Date.now()-Date.parse(row.created_at)>3600000)return reply({message:"Existing checkout needs review. Contact support."});
  if(row.provider_id){const info=await reconcile(row,token);return reply(info);}
  const ret=env("SUPABASE_URL")+"/functions/v1/billnexa-paypal-checkout";
  const sub=await pp(token,"/v1/billing/subscriptions","POST",{plan_id:planId(row.plan),custom_id:row.request_id,quantity:"1",application_context:{brand_name:"BillNexa",user_action:"SUBSCRIBE_NOW",shipping_preference:"NO_SHIPPING",return_url:ret,cancel_url:ret}},row.request_id);
  if(!/^I-[A-Z0-9]+$/.test(sub.id||""))throw Error("invalid_provider_id");
  await db(rows+"?user_id=eq."+eq(user)+"&request_id=eq."+eq(row.request_id)+"&provider_id=is.null","PATCH",{provider_id:sub.id,provider_status:sub.status});
  const saved=(await db(rows+"?user_id=eq."+eq(user)+"&select=*"))[0];
  if(saved?.provider_id!==sub.id)throw Error("binding_failed");
  const url=approveLink(sub);return reply({approval_url:url,message:url?"Continue to PayPal":"Refresh membership or contact support"});
 }catch(e){
   const known=new Set(["configuration_pending","paypal_auth_failed","paypal_create_failed","paypal_transactions_failed","paypal_subscription_lookup_failed","subscription_id_mismatch","subscription_billing_reference_mismatch","subscription_plan_mismatch","subscription_terms_mismatch","membership_reconciliation_failed","storage_unavailable","transaction_list_unavailable","transaction_pagination_review","invalid_provider_id","binding_failed"]);
   const candidate=e instanceof Error?e.message:"";const code=known.has(candidate)?candidate:"unexpected_checkout_error";const http=e instanceof CheckoutError?e.providerHttp:undefined;
   console.warn("BillNexa checkout diagnostic",JSON.stringify({code,provider_http:http??null}));
   const message=code==="paypal_subscription_lookup_failed"?"Unable to retrieve your previous PayPal agreement. Do not start another subscription until support verifies the existing agreement.":code.startsWith("subscription_")?"The existing PayPal agreement does not match the saved billing details. Support must verify it before another checkout.":code==="membership_reconciliation_failed"?"PayPal agreement was retrieved, but membership status could not be saved. Do not repeat payment.":"Unable to complete the PayPal request. No new payment should be attempted until status is checked.";
   // Handled, unsuccessful checkout response is intentionally 200 for older app clients: no approval URL, no active entitlement.
   return reply({active:false,message,diagnostic:code+(http===undefined?"":" (HTTP "+http+")")});
 }
});