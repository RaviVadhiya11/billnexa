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
Deno.serve(async(req)=>{
 if(req.method!=="POST")return reply({error:"method"},405);
 const auth=req.headers.get("Authorization")||"";
 if(!auth.startsWith("Bearer "))return reply({error:"unauthorized"},401);
 try{
  const u=await fetch(env("SUPABASE_URL")+"/auth/v1/user",{headers:{apikey:env("SUPABASE_ANON_KEY"),Authorization:auth},signal:AbortSignal.timeout(10000)});
  if(!u.ok)return reply({error:"unauthorized"},401);
  const missing=["PAYPAL_CLIENT_ID","PAYPAL_CLIENT_SECRET","PAYPAL_MONTHLY_PLAN_ID","PAYPAL_YEARLY_PLAN_ID","PAYPAL_WEBHOOK_ID"].filter(k=>!env(k));
  if(missing.length)return reply({ready:false,checkout_enabled:false,message:"PayPal setup incomplete",missing});
  let token:string;try{token=await ppToken();}catch(_){return reply({ready:false,checkout_enabled:false,message:"PayPal Live authentication failed. Check BillNexa Live Client ID and Secret."});}
  async function valid(key:string,unit:string,price:string){
   const id=env(key);if(!/^P-[A-Z0-9]+$/.test(id))return "Invalid plan ID format";
   const r=await fetch(base+"/v1/billing/plans/"+id,{headers:{Authorization:"Bearer "+token},signal:AbortSignal.timeout(15000)});
   if(!r.ok)return "PayPal plan lookup HTTP "+r.status;
   const p=await r.json(),c=p.billing_cycles;
   const valid=p.status==="ACTIVE"&&Array.isArray(c)&&c.length===1&&c[0].tenure_type==="REGULAR"&&c[0].total_cycles===0&&c[0].frequency?.interval_unit===unit&&c[0].frequency?.interval_count===1&&c[0].pricing_scheme?.fixed_price?.currency_code==="USD"&&Number(c[0].pricing_scheme?.fixed_price?.value)===Number(price)&&Number(p.payment_preferences?.setup_fee?.value||0)===0;
   return valid?"Verified":"Plan must be active, USD "+price+", every 1 "+unit.toLowerCase()+", unlimited cycles, no trial or setup fee";
  }
  const [monthly_detail,yearly_detail]=await Promise.all([valid("PAYPAL_MONTHLY_PLAN_ID","MONTH","1.99"),valid("PAYPAL_YEARLY_PLAN_ID","YEAR","14.99")]);
  const w=await fetch(base+"/v1/notifications/webhooks/"+encodeURIComponent(env("PAYPAL_WEBHOOK_ID")),{headers:{Authorization:"Bearer "+token},signal:AbortSignal.timeout(15000)});
  const wh=w.ok?await w.json():null;
  const expected=env("SUPABASE_URL")+"/functions/v1/billnexa-paypal-webhook";
  const required=["PAYMENT.SALE.COMPLETED","PAYMENT.SALE.REFUNDED","PAYMENT.SALE.REVERSED","BILLING.SUBSCRIPTION.ACTIVATED","BILLING.SUBSCRIPTION.CANCELLED","BILLING.SUBSCRIPTION.SUSPENDED","BILLING.SUBSCRIPTION.EXPIRED","BILLING.SUBSCRIPTION.PAYMENT.FAILED","BILLING.SUBSCRIPTION.UPDATED"];
  const names=(wh?.event_types||[]).map((e:{name:string})=>e.name);
  const missing_events=required.filter(n=>!names.includes(n));
  const webhook=wh?.url===expected&&(names.includes("*")||missing_events.length===0);
  const webhook_detail=!w.ok?"Webhook lookup HTTP "+w.status:wh?.url!==expected?"Webhook URL differs from BillNexa endpoint":webhook?"Verified":"Missing events: "+missing_events.join(", ");
  const monthly=monthly_detail==="Verified",yearly=yearly_detail==="Verified";
  return reply({ready:monthly&&yearly&&webhook,monthly,yearly,webhook,monthly_detail,yearly_detail,webhook_detail,checkout_enabled:monthly&&yearly&&webhook&&env("PAYPAL_CHECKOUT_ENABLED")==="true",message:monthly&&yearly&&webhook?"PayPal plans and webhook verified":"Check plan and webhook configuration"});
 }catch(_){return reply({ready:false,checkout_enabled:false,message:"Unable to verify PayPal configuration"});}
});