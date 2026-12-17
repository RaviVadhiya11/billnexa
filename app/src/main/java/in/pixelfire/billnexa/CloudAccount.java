package in.pixelfire.billnexa;

import android.os.Handler;
import android.os.Looper;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import static in.pixelfire.billnexa.NativeStore.*;

/** Account-scoped backups; only the refresh token is persisted, encrypted by Android Keystore. */
final class CloudAccount {
    private final NativeApp app;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private String token="", userId="", email="", status="Sign in to protect your records";
    private final SessionVault vault;
    private String refresh="",expectedOwner="";
    private boolean premium=false,premiumKnown=false,premiumChecking=false;
    private String premiumPlan="",premiumUntil="";
    private int premiumGeneration=0;
    private final Runnable premiumTask=()->checkPremium();
    boolean isPremium(){return signedIn()&&premiumKnown&&premium;}
    String premiumStatus(){if(!signedIn())return "Sign in to check your membership";if(!premiumKnown)return "Checking membership · ads paused";return premium?"Premium active · "+premiumPlan+" · until "+premiumUntil:"Free plan";}
    private boolean paypalBusy=false, paypalAwaitingReturn=false;
    void paypalCheckout(String plan,boolean refreshOnly){
        if(paypalBusy){tell("A PayPal request is already in progress.");return;}
        if(!canUseSession())return;
        final String auth=token,owner=userId;
        paypalBusy=true;
        tell(refreshOnly?"Checking PayPal membership":"Connecting securely to PayPal");
        io.execute(()->{
            String message="Could not verify PayPal. Try Refresh membership.";
            String url="";
            try{
                JSONObject r=new JSONObject(request("POST","/functions/v1/billnexa-paypal-checkout",auth,obj("action",refreshOnly?"refresh":"start","plan",plan).toString()));
                message=r.optString("message",r.optBoolean("active")?"Payment verified. Refreshing Premium.":"APPROVAL_PENDING".equals(r.optString("status"))?"PayPal approval is pending. Complete checkout, then refresh membership.":"No verified active payment yet.");
                for(String key:new String[]{"diagnostic","monthly_detail","yearly_detail","webhook_detail","missing"})if(r.has(key)&&!r.isNull(key))message+="\n"+key.replace("_"," ")+": "+r.optString(key);
                url=r.optString("approval_url","");
            }catch(IOException e){message=e.getMessage()==null?"PayPal network unavailable. Refresh membership before retrying.":e.getMessage();}catch(Exception ignored){}
            final String text=message,link=url;
            main.post(()->{
                paypalBusy=false;
                if(closed||!owner.equals(userId))return;
                tell(text);
                boolean opened=false;
                if(!refreshOnly&&!link.isEmpty()){
                    android.net.Uri u=android.net.Uri.parse(link);
                    if("https".equals(u.getScheme())&&("www.paypal.com".equals(u.getHost())||"paypal.com".equals(u.getHost()))&&u.getUserInfo()==null){opened=app.a.openExternal(link);paypalAwaitingReturn=opened;if(!opened)tell("No browser available. Install a compatible browser to complete PayPal checkout.");}
                }
                app.paypalResult(plan,text,refreshOnly,opened);
                checkPremium();
            });
        });
    }
    void checkPayPalSetup(){
        if(!canUseSession())return;
        final String auth=token,owner=userId;
        io.execute(()->{
            String message="Unable to check PayPal setup.";
            try{
                JSONObject r=new JSONObject(request("POST","/functions/v1/billnexa-paypal-status",auth,"{}"));
                message=r.optString("message",message);
                if(r.has("missing"))message+="\nMissing configuration: "+r.optJSONArray("missing");
                if(r.has("checkout_enabled"))message+="\nLive checkout: "+(r.optBoolean("checkout_enabled")?"Enabled":"Disabled");
                if(r.has("monthly"))message+="\nMonthly plan: "+r.optString("monthly_detail",r.optBoolean("monthly")?"Verified":"Not verified")+"\nYearly plan: "+r.optString("yearly_detail",r.optBoolean("yearly")?"Verified":"Not verified")+"\nWebhook: "+r.optString("webhook_detail",r.optBoolean("webhook")?"Verified":"Not verified");
            }catch(Exception ignored){}
            final String result=message;
            main.post(()->{if(!closed&&owner.equals(userId))new android.app.AlertDialog.Builder(app.a).setTitle("PayPal connection").setMessage(result).setPositiveButton("OK",null).show();});
        });
    }
    void checkPremium(){
        if(closed||!signedIn()||premiumChecking)return;
        final String auth=token,owner=userId;final int generation=++premiumGeneration;
        premiumChecking=true;
        io.execute(()->{
            JSONObject result=null;
            try{result=new JSONObject(request("POST","/rest/v1/rpc/billnexa_premium_status",auth,"{}"));}catch(Exception ignored){}
            final JSONObject answer=result;
            main.post(()->{
                if(closed||generation!=premiumGeneration||!owner.equals(userId))return;
                premiumChecking=false;
                if(answer!=null&&answer.has("active")){
                    premiumKnown=true;premium=answer.optBoolean("active",false);
                    premiumPlan=answer.optString("plan","");premiumUntil=answer.optString("valid_until","");
                }else premiumKnown=false;
                AdBanner.accountAdGate(!premiumKnown||premium);
                main.removeCallbacks(premiumTask);main.postDelayed(premiumTask,premiumKnown?300000:60000);
                app.membershipChanged();
            });
        });
    }
    private void resetPremium(boolean block){
        premiumGeneration++;premiumChecking=false;premium=false;premiumKnown=false;premiumPlan="";premiumUntil="";
        main.removeCallbacks(premiumTask);AdBanner.accountAdGate(block);
    }
    private long expiryElapsed=0,nextRefreshAttempt=0;
    private boolean restoring=false;
    private final Runnable refreshTask=()->refreshSession();
    private void scheduleRefresh(long delay){main.removeCallbacks(refreshTask);if(!closed&&!refresh.isEmpty())main.postDelayed(refreshTask,Math.max(1000,delay));}
    void start(){
        try{JSONObject saved=vault.load();if(saved==null){resetPremium(false);app.membershipChanged();return;}refresh=saved.getString("refresh");expectedOwner=saved.getString("owner");refreshSession();}
        catch(Exception e){vault.clear();resetPremium(false);status="Saved sign-in could not be opened. Sign in again.";changed();app.membershipChanged();}
    }
    void resume(){
        if(!closed&&!busy&&!refresh.isEmpty()&&android.os.SystemClock.elapsedRealtime()>=nextRefreshAttempt&&(!signedIn()||expiryElapsed-android.os.SystemClock.elapsedRealtime()<120000))refreshSession();
        if(paypalAwaitingReturn&&!closed&&!busy&&!paypalBusy&&signedIn()){paypalAwaitingReturn=false;paypalCheckout("",true);}
    }
    private void refreshSession(){
        if(closed||refresh.isEmpty())return;
        if(busy){scheduleRefresh(5000);return;}
        if(!configured())return;
        restoring=true;busy=true;status="Restoring secure sign-in…";changed();
        final String old=refresh,owner=expectedOwner;
        io.execute(()->{
            try{
                JSONObject j=new JSONObject(request("POST","/auth/v1/token?grant_type=refresh_token","",obj("refresh_token",old).toString()));
                JSONObject u=j.optJSONObject("user");
                if(u==null||!owner.equals(u.optString("id"))||j.optString("access_token").isEmpty()||j.optString("refresh_token").isEmpty())throw new SessionRejected();
                // Persist rotated token before the UI callback, including when Activity is closing.
                boolean stored=true;try{vault.save(j.getString("refresh_token"),owner);}catch(Exception ex){stored=false;vault.clear();}
                final boolean persisted=stored;
                main.post(()->{if(closed)return;busy=false;restoring=false;try{applySession(j,"",false);if(!persisted)status="Signed in for this session only: secure storage unavailable.";}catch(Exception e){clearSession();status="Sign in again to restore your account.";}changed();});
            }catch(Exception e){
                final boolean rejected=e instanceof SessionRejected;
                main.post(()->{if(closed)return;busy=false;restoring=false;
                    if(rejected){clearSession();status="Saved sign-in expired or revoked. Sign in again.";}
                    else{status="Could not refresh sign-in. Local bills are safe.";nextRefreshAttempt=android.os.SystemClock.elapsedRealtime()+60000;scheduleRefresh(60000);}
                    changed();
                });
            }
        });
    }
    private static final class SessionRejected extends IOException {}
    private void clearSession(){paypalAwaitingReturn=false;resetPremium(false);main.removeCallbacks(refreshTask);auto=false;pending=null;main.removeCallbacks(scheduled);token="";refresh="";expectedOwner="";userId="";email="";expiryElapsed=0;vault.clear();}
    boolean canUseSession(){if(!signedIn()||busy)return false;if(expiryElapsed-android.os.SystemClock.elapsedRealtime()<30000){refreshSession();tell("Refreshing your sign-in. Try again when ready.");return false;}return true;}
    private boolean busy=false, auto=false, closed=false;
    private String pending=null;
    private String verificationEmail="", lastEmail="";
    private boolean recoveryFlow=false;
    private long lastCodeRequest=-60000;
    boolean awaitingCode(){return !verificationEmail.isEmpty()&&!signedIn();}
    boolean recovering(){return recoveryFlow;}
    String codeEmail(){return verificationEmail;}
    String lastEmail(){return lastEmail;}
    long resendSeconds(){return Math.max(0,(60000-(android.os.SystemClock.elapsedRealtime()-lastCodeRequest)+999)/1000);}
    void cancelCode(){if(busy)return;verificationEmail="";recoveryFlow=false;status="Sign in to protect your records";changed();}
    void openCode(String address,boolean recovery){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){tell("Enter your valid account email first");return;}
        lastEmail=address;verificationEmail=address;recoveryFlow=recovery;
        status=recovery?"Request a recovery code to change your password.":"Enter the verification code from your email.";
        changed();
    }
    private void acceptSession(JSONObject j,String address)throws Exception{
        applySession(j,address,true);
        if(!app.resumePremiumAfterAuth())main.post(()->{if(!closed&&signedIn()&&!busy)lookup();});
    }
    private void applySession(JSONObject j,String address,boolean fresh)throws Exception{
        JSONObject u=j.optJSONObject("user");String access=j.optString("access_token",""),next=j.optString("refresh_token","");
        String id=u==null?"":u.optString("id","");
        long seconds=j.optLong("expires_in",0);
        if(access.isEmpty()||next.isEmpty()||!id.matches("[0-9a-fA-F-]{36}")||seconds<=0)throw new IOException("No valid account session returned");
        if(fresh||!id.equals(userId)){resetPremium(true);}token=access;refresh=next;expectedOwner=id;userId=id;email=u.optString("email",address);lastEmail=email;
        expiryElapsed=android.os.SystemClock.elapsedRealtime()+Math.min(seconds,86400L)*1000L;nextRefreshAttempt=0;
        if(fresh){auto=false;pending=null;try{vault.save(refresh,id);}catch(Exception e){vault.clear();tell("Secure storage unavailable. Login will last only for this session.");}}
        verificationEmail="";recoveryFlow=false;status=fresh?"Signed in. Checking for previous backups.":"Secure session restored";
        scheduleRefresh(Math.max(1000,expiryElapsed-android.os.SystemClock.elapsedRealtime()-120000));checkPremium();
    }
    private final Runnable scheduled=()->{if(auto&&pending!=null&&!busy&&!closed){String data=pending;pending=null;upload(data,true);}};
    CloudAccount(NativeApp app){this.app=app;vault=new SessionVault(app.a);}
    static boolean configured(){return BuildConfig.CLOUD_URL.matches("https://[a-z0-9]+\\.supabase\\.co")&&!BuildConfig.CLOUD_KEY.isEmpty();}
    boolean signedIn(){return !token.isEmpty();}
    boolean busy(){return busy;}
    boolean automatic(){return auto;}
    String description(){return (signedIn()?email+" · ":"")+status;}
    private void changed(){if(!closed&&("cloudaccount".equals(app.screen)||"home".equals(app.screen)))app.show(app.screen);}
    private void tell(String message){if(!closed)app.a.tell(message);}
    private interface Work {String run()throws Exception;}
    private interface Done {void run(String raw)throws Exception;}
    private void run(Work work,Done done){
        if(closed||busy)return;
        if(!configured()){tell("Cloud service is not configured in this build");return;}
        busy=true;changed();
        io.execute(()->{
            String result=null,error=null;
            try{result=work.run();}catch(Exception e){error=e instanceof IOException?e.getMessage():"Cloud response could not be processed";}
            final String response=result, failure=error;
            main.post(()->{
                if(closed)return;busy=false;
                if(failure!=null){status=failure;auto=false;pending=null;
                    if(failure.startsWith("Email not verified")&&!lastEmail.isEmpty()&&!signedIn()){
                        verificationEmail=lastEmail;recoveryFlow=false;
                        // Require an explicit resend to avoid SMTP throttling and invalidating an existing code.
                    }
                    tell(failure);}
                else try{done.run(response);}catch(Exception e){status="Cloud response could not be processed";auto=false;pending=null;tell(status);}
                changed();if(auto&&pending!=null){main.removeCallbacks(scheduled);main.postDelayed(scheduled,3000);}
            });
        });
    }
    private static String request(String method,String path,String auth,String data)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BuildConfig.CLOUD_URL+path).openConnection();
        try{
            c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(path.startsWith("/functions/v1/billnexa-paypal-")?120000:30000);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("apikey",BuildConfig.CLOUD_KEY);
            c.setRequestProperty("Accept","application/json");
            if(!auth.isEmpty())c.setRequestProperty("Authorization","Bearer "+auth);
            if(path.startsWith("/rest/"))c.setRequestProperty("Prefer","return=minimal");
            if(data!=null){byte[] bytes=data.getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}}
            int code=c.getResponseCode();
            if(code<200||code>=300){
                if(path.contains("grant_type=refresh_token")&&(code==400||code==401||code==403))throw new SessionRejected();
                if(code==401){if(path.contains("grant_type=password"))throw new IOException("Email or password is incorrect. Check your details or reset your password.");throw new IOException("Sign-in expired or credentials not accepted. Sign out and sign in again.");}
                if(code==429)throw new IOException("Too many requests. Wait before requesting a new code or retrying.");
                if(path.startsWith("/functions/v1/billnexa-paypal-")&&code>=500)throw new IOException("PayPal service could not confirm the request. Check membership status before retrying; contact support if it remains pending.");
                if(code==400||code==403||code==422||code==500){
                    String reason="";try(InputStream in=c.getErrorStream()){if(in!=null){JSONObject e=new JSONObject(NativeStore.read(in,16384));reason=e.optString("error_code",e.optString("code",""));}}catch(Exception ignored){}
                    if("email_not_confirmed".equals(reason))throw new IOException("Email not verified. Enter your code or request a new one.");
                    if("otp_expired".equals(reason))throw new IOException("The code is incorrect or expired. Request a new code and enter the complete code from the latest email.");
                    if("invalid_credentials".equals(reason))throw new IOException("Email or password is incorrect.");
                    if(code==403&&path.contains("/functions/v1/delete-billnexa-account"))throw new IOException("Account deletion not authorized. Check your password and try again.");
                    if(code==403)throw new IOException("Verification failed or access not authorized. Check your code.");
                    if("over_email_send_rate_limit".equals(reason))throw new IOException("Email rate limit reached. Try again later.");
                    if("email_address_not_authorized".equals(reason))throw new IOException("Email service has not authorized this address.");
                    if(code==500)throw new IOException("Email or cloud service error. Contact support.");
                    throw new IOException("Request not accepted. Check credentials or verification code.");
                }
                throw new IOException("Cloud service unavailable (HTTP "+code+"). Local bills remain safe.");
            }
            try(InputStream in=c.getInputStream()){return NativeStore.read(in,12_000_000);}
        }catch(SocketTimeoutException|UnknownHostException e){throw new IOException("Cloud network unavailable. Local bills remain safe.");}
        finally{c.disconnect();}
    }
    void login(String address,String password,boolean signup){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||(signup?password.length()<8:password.isEmpty())){tell(signup?"Enter a valid email and at least 8 password characters":"Enter your email and password");return;}
        if(!refresh.isEmpty()&&!signedIn())clearSession();
        lastEmail=address;verificationEmail="";recoveryFlow=false;
        final String payload=obj("email",address,"password",password).toString();
        run(()->request("POST",signup?"/auth/v1/signup":"/auth/v1/token?grant_type=password","",payload),raw->{
            JSONObject j=new JSONObject(raw);
            if(signup&&j.optString("access_token","").isEmpty()){
                verificationEmail=address;recoveryFlow=false;lastCodeRequest=android.os.SystemClock.elapsedRealtime();
                status="Check your inbox and spam for a verification code. If you already have a verified account, go back and sign in.";tell(status);return;
            }
            acceptSession(j,address);
        });
    }
    private boolean maySendCode(String address){
        if(busy||signedIn())return false;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){tell("Enter your account email");return false;}
        if(resendSeconds()>0){tell("Please wait "+resendSeconds()+" seconds before requesting another code");return false;}
        lastEmail=address;lastCodeRequest=android.os.SystemClock.elapsedRealtime();return true;
    }
    void resendVerification(String address){
        if(!maySendCode(address))return;
        verificationEmail=address;recoveryFlow=false;
        run(()->request("POST","/auth/v1/resend","",obj("email",address,"type","signup").toString()),raw->{
            status="Verification email requested. Enter the newest code from Inbox or Spam.";tell(status);
        });
    }
    void requestRecovery(String address){
        if(!maySendCode(address))return;
        verificationEmail=address;recoveryFlow=true;
        run(()->request("POST","/auth/v1/recover","",obj("email",address).toString()),raw->{
            status="If this account exists, a recovery email will be sent. Enter the code and your new password.";tell(status);
        });
    }
    static boolean validEmailCode(String code){return code!=null&&code.matches("[0-9]{6,8}");}
    void verifyEmail(String address,String code){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||!validEmailCode(code)){tell("Enter your email and the complete verification code");return;}
        lastEmail=address;verificationEmail=address;recoveryFlow=false;
        run(()->request("POST","/auth/v1/verify","",obj("email",address,"token",code,"type","email").toString()),raw->{
            acceptSession(new JSONObject(raw),address);tell("Email verified. Welcome to BillNexa Cloud!");
        });
    }
    void resetPassword(String address,String code,String password){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||!validEmailCode(code)||password.length()<8){tell("Enter your email, recovery code and a new password of at least 8 characters");return;}
        lastEmail=address;verificationEmail=address;recoveryFlow=true;
        run(()->{
            JSONObject j=new JSONObject(request("POST","/auth/v1/verify","",obj("email",address,"token",code,"type","recovery").toString()));
            String recovery=j.optString("access_token","");
            if(recovery.isEmpty())throw new IOException("Recovery session unavailable");
            try{return request("PUT","/auth/v1/user",recovery,obj("password",password).toString());}
            catch(Exception e){throw new IOException("Password change failed. Request a new recovery code and try again.");}
        },raw->{verificationEmail="";recoveryFlow=false;status="Password updated. Sign in with your new password.";tell(status);});
    }
    private void lookup(){
        final String auth=token;
        run(()->request("GET","/rest/v1/billnexa_backups?select=created_at&order=created_at.desc,id.desc&limit=1",auth,null),raw->{
            JSONArray rows=new JSONArray(raw);
            status=rows.length()==0?"No cloud backup yet. Save your first backup.":"Backup available · "+rows.getJSONObject(0).optString("created_at");
            if(rows.length()>0&&"cloudaccount".equals(app.screen)){
                new android.app.AlertDialog.Builder(app.a).setTitle("Previous backup found").setMessage("Restore the last saved backup? Existing local data will not be replaced without a second confirmation.").setNegativeButton("Later",null).setPositiveButton("Review backup",(d,w)->restore()).show();
            }
        });
    }
    void manualBackup(){if(!canUseSession())return;
        final String snapshot=app.db().toString();
        app.confirm("Save to your account?","Upload this device's bills, customer details, shop profile, inventory and signatures to "+email+". Only upload records you are authorized to store. Existing cloud backups are retained.",()->upload(snapshot,false));
    }
    private void upload(String snapshot,boolean automatic){
        if(!canUseSession())return;
        if(snapshot.getBytes(StandardCharsets.UTF_8).length>4_000_000){auto=false;status="Backup exceeds the 4 MB cloud limit. Use Drive export.";changed();tell(status);return;}
        final String auth=token,owner=userId;
        run(()->request("POST","/rest/v1/billnexa_backups",auth,obj("user_id",owner,"snapshot",new JSONObject(snapshot)).toString()),raw->{
            status="Cloud backup saved · "+new java.text.SimpleDateFormat("dd MMM, HH:mm",java.util.Locale.getDefault()).format(new java.util.Date());
            if(!automatic)tell("Cloud backup saved");
        });
    }
    void restore(){
        if(!canUseSession())return;auto=false;pending=null;main.removeCallbacks(scheduled);
        final String auth=token;
        run(()->request("GET","/rest/v1/billnexa_backups?select=snapshot,created_at&order=created_at.desc,id.desc&limit=1",auth,null),raw->{
            JSONArray rows=new JSONArray(raw);if(rows.length()==0){status="No cloud backup available";tell(status);return;}
            JSONObject entry=rows.getJSONObject(0),snapshot=entry.getJSONObject("snapshot");NativeStore.validate(snapshot);
            status="Backup downloaded · "+entry.optString("created_at");
            if("cloudaccount".equals(app.screen)){app.restore(snapshot.toString());}
            else tell("Backup downloaded. Return to Cloud Account to restore.");
        });
    }
    void enableAuto(){
        if(!signedIn()||busy)return;
        app.confirm("Enable automatic backups?","Future saved changes on this device will be uploaded to "+email+" while signed in. This is backup, not multi-device editing sync. Restore the correct workspace first. Existing backups are retained.",()->{auto=true;status="Auto-backup on for this session";onCommit(app.db().toString());changed();});
    }
    void disableAuto(){auto=false;pending=null;main.removeCallbacks(scheduled);status="Automatic backup paused";changed();}
    void onCommit(String snapshot){if(auto&&signedIn()&&!closed){pending=snapshot;main.removeCallbacks(scheduled);main.postDelayed(scheduled,3000);}}
    void logout(){
        if(busy)return;app.drive.disableAuto();final String access=token;clearSession();status="Signed out. Local data remains on this device.";changed();
        if(!access.isEmpty())io.execute(()->{try{request("POST","/auth/v1/logout?scope=local",access,null);}catch(Exception ignored){main.post(()->tell("Signed out locally. Server logout could not be confirmed."));}});
    }
    void deleteAccount(String password,String confirmation){
        if(!canUseSession()||!"DELETE".equals(confirmation)||password.isEmpty())return;
        if(app.drive.busy()){tell("Finish pending Drive operations first");return;}
        auto=false;pending=null;main.removeCallbacks(scheduled);app.drive.disableAuto();
        final String access=token;
        run(()->request("POST","/functions/v1/delete-billnexa-account",access,obj("password",password,"confirm","DELETE").toString()),raw->{
            if(!new JSONObject(raw).optBoolean("deleted",false))throw new IOException("Account deletion not confirmed");
            clearSession();app.drive.disconnect();lastEmail="";verificationEmail="";status="Cloud account deleted. Local bills and exported copies remain.";
            tell(status);
        });
    }
    void deleteBackups(){if(!canUseSession())return;app.confirm("Delete all cloud backups?","This removes all BillNexa cloud snapshots for "+email+". Local and Google Drive files remain. This does not delete your account.",()->{
        auto=false;pending=null;main.removeCallbacks(scheduled);final String auth=token,id=userId;
        run(()->request("DELETE","/rest/v1/billnexa_backups?user_id=eq."+id,auth,null),raw->{status="Cloud backups deleted";tell(status);});
    });}
    void close(){closed=true;resetPremium(true);auto=false;token="";userId="";email="";pending=null;main.removeCallbacksAndMessages(null);io.shutdown();}
}
