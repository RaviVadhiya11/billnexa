package in.pixelfire.billnexa;

import android.os.Handler;
import android.os.Looper;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import static in.pixelfire.billnexa.NativeStore.*;

/** Account-scoped, append-only backups. No passwords or tokens written to disk. */
final class CloudAccount {
    private final NativeApp app;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private String token="", userId="", email="", status="Sign in to protect your records";
    private boolean busy=false, auto=false, closed=false;
    private String pending=null;
    private final Runnable scheduled=()->{if(auto&&pending!=null&&!busy&&!closed){String data=pending;pending=null;upload(data,true);}};
    CloudAccount(NativeApp app){this.app=app;}
    static boolean configured(){return BuildConfig.CLOUD_URL.matches("https://[a-z0-9]+\\.supabase\\.co")&&!BuildConfig.CLOUD_KEY.isEmpty();}
    boolean signedIn(){return !token.isEmpty();}
    boolean busy(){return busy;}
    boolean automatic(){return auto;}
    String description(){return (signedIn()?email+" · ":"")+status;}
    private void changed(){if(!closed&&"cloudaccount".equals(app.screen))app.show("cloudaccount");}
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
                if(failure!=null){status=failure;auto=false;pending=null;tell(failure);}
                else try{done.run(response);}catch(Exception e){status="Cloud response could not be processed";auto=false;pending=null;tell(status);}
                changed();if(auto&&pending!=null){main.removeCallbacks(scheduled);main.postDelayed(scheduled,3000);}
            });
        });
    }
    private static String request(String method,String path,String auth,String data)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BuildConfig.CLOUD_URL+path).openConnection();
        try{
            c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("apikey",BuildConfig.CLOUD_KEY);
            c.setRequestProperty("Accept","application/json");
            if(!auth.isEmpty())c.setRequestProperty("Authorization","Bearer "+auth);
            if(path.startsWith("/rest/"))c.setRequestProperty("Prefer","return=minimal");
            if(data!=null){byte[] bytes=data.getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}}
            int code=c.getResponseCode();
            if(code<200||code>=300){
                if(code==401)throw new IOException("Sign-in expired or credentials not accepted. Sign out and sign in again.");
                if(code==429)throw new IOException("Too many requests. Try again later.");
                if(code==403)throw new IOException("Cloud access not authorized.");
                if(code==400||code==422||code==500){
                    String reason="";try(InputStream in=c.getErrorStream()){if(in!=null){JSONObject e=new JSONObject(NativeStore.read(in,16384));reason=e.optString("error_code",e.optString("code",""));}}catch(Exception ignored){}
                    if("email_not_confirmed".equals(reason))throw new IOException("Email not verified. Open Verify email code or resend the code.");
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
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||password.length()<8){tell("Enter a valid email and at least 8 password characters");return;}
        final String payload=obj("email",address,"password",password).toString();
        run(()->request("POST",signup?"/auth/v1/signup":"/auth/v1/token?grant_type=password","",payload),raw->{
            JSONObject j=new JSONObject(raw);JSONObject u=j.optJSONObject("user");
            String access=j.optString("access_token","");String id=u==null?"":u.optString("id","");
            if(access.isEmpty()||!id.matches("[0-9a-fA-F-]{36}")){
                status=signup?"Verification requested. Check Inbox and Spam, or use Resend code.":"No active session returned";tell(status);return;
            }
            token=access;userId=id;email=u.optString("email",address);auto=false;pending=null;
            status="Signed in. Checking for previous backups.";
            main.post(()->{if(!closed&&signedIn()&&!busy)lookup();});
        });
    }
    void resendVerification(String address){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){tell("Enter your account email");return;}
        run(()->request("POST","/auth/v1/resend","",obj("email",address,"type","signup").toString()),raw->{status="Verification email requested. Check Inbox and Spam.";tell(status);});
    }
    void requestRecovery(String address){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){tell("Enter your account email");return;}
        run(()->request("POST","/auth/v1/recover","",obj("email",address).toString()),raw->{
            status="If this account exists, a recovery email will be sent. Enter the code from your email.";
            tell(status);
        });
    }
    void verifyEmail(String address,String code){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||!code.matches("[0-9]{6,10}")){tell("Enter your email and verification code");return;}
        run(()->request("POST","/auth/v1/verify","",obj("email",address,"token",code,"type","email").toString()),raw->{
            JSONObject j=new JSONObject(raw);String access=j.optString("access_token","");
            if(access.isEmpty()){status="Email verification response did not include a session";tell(status);return;}
            status="Email verified. Sign in with your password.";tell(status);
        });
    }
    void resetPassword(String address,String code,String password){
        if(busy||signedIn())return;
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||!code.matches("[0-9]{6,10}")||password.length()<8){tell("Enter your email, recovery code and a new password of at least 8 characters");return;}
        run(()->{
            JSONObject j=new JSONObject(request("POST","/auth/v1/verify","",obj("email",address,"token",code,"type","recovery").toString()));
            String recovery=j.optString("access_token","");
            if(recovery.isEmpty())throw new IOException("Recovery session unavailable");
            return request("PUT","/auth/v1/user",recovery,obj("password",password).toString());
        },raw->{status="Password updated. Sign in with your new password.";tell(status);});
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
    void manualBackup(){if(!signedIn()||busy)return;
        final String snapshot=app.db().toString();
        app.confirm("Save to your account?","Upload this device's bills, customer details, shop profile, inventory and signatures to "+email+". Only upload records you are authorized to store. Existing cloud backups are retained.",()->upload(snapshot,false));
    }
    private void upload(String snapshot,boolean automatic){
        if(!signedIn()||busy)return;
        if(snapshot.getBytes(StandardCharsets.UTF_8).length>4_000_000){auto=false;status="Backup exceeds the 4 MB cloud limit. Use Drive export.";changed();tell(status);return;}
        final String auth=token,owner=userId;
        run(()->request("POST","/rest/v1/billnexa_backups",auth,obj("user_id",owner,"snapshot",new JSONObject(snapshot)).toString()),raw->{
            status="Cloud backup saved · "+new java.text.SimpleDateFormat("dd MMM, HH:mm",java.util.Locale.getDefault()).format(new java.util.Date());
            if(!automatic)tell("Cloud backup saved");
        });
    }
    void restore(){
        if(!signedIn()||busy)return;auto=false;pending=null;main.removeCallbacks(scheduled);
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
        if(busy)return;disableAuto();token="";userId="";email="";status="Signed out. Local data remains on this device.";changed();
    }
    void deleteBackups(){if(!signedIn()||busy)return;app.confirm("Delete all cloud backups?","This removes all BillNexa cloud snapshots for "+email+". Local and Google Drive files remain. This does not delete your account.",()->{
        auto=false;pending=null;main.removeCallbacks(scheduled);final String auth=token,id=userId;
        run(()->request("DELETE","/rest/v1/billnexa_backups?user_id=eq."+id,auth,null),raw->{status="Cloud backups deleted";tell(status);});
    });}
    void close(){closed=true;auto=false;token="";userId="";email="";pending=null;main.removeCallbacksAndMessages(null);io.shutdownNow();}
}
