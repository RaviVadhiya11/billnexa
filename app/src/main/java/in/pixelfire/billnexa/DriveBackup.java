package in.pixelfire.billnexa;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.auth.api.identity.ClearTokenRequest;
import com.google.android.gms.common.api.Scope;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static in.pixelfire.billnexa.NativeStore.*;

/** Reconnects only to a previously authorized Drive account; automatic upload stays opt-in. */
final class DriveBackup {
    static final int REQUEST=106;
    static final String SCOPE="https://www.googleapis.com/auth/drive.file";
    private static final String API="https://www.googleapis.com/drive/v3";
    private final NativeApp app;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private String token="",folder="",account="",status="Not connected";
    private boolean auto=false,connecting=false,closed=false;
    private int pending=0;
    private long lastBackup=0;
    private final android.content.SharedPreferences prefs;
    private boolean silent=false;
    private String rememberedEmail="",rememberedId="";
    private long lastAttempt=0;
    DriveBackup(NativeApp app){this.app=app;prefs=app.a.getSharedPreferences("billnexa_drive_connection",Context.MODE_PRIVATE);rememberedEmail=prefs.getString("email","");rememberedId=prefs.getString("permissionId","");lastBackup=prefs.getLong("lastBackup",0);}
    void resume(){if(!app.cloud.isPremium())return;if(!closed&&!busy()&&!connected()&&!rememberedEmail.isEmpty()&&!rememberedId.isEmpty()&&(lastAttempt==0||android.os.SystemClock.elapsedRealtime()-lastAttempt>60000))connectInternal(true);}
    boolean remembersAccount(){return !rememberedEmail.isEmpty()&&!rememberedId.isEmpty();}
    void forget(){if(busy())return;prefs.edit().clear().apply();rememberedEmail="";rememberedId="";lastBackup=0;auto=false;status="Saved connection removed";changed();}
    boolean connected(){return !token.isEmpty()&&!folder.isEmpty();}
    boolean busy(){return connecting||pending>0;}
    boolean automatic(){return auto;}
    String description(){return status;}
    String account(){return account;}
    String lastSaved(){return lastBackup==0?"No successful backup recorded":new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm",Locale.getDefault()).format(new Date(lastBackup));}
    void changed(){if(!closed&&"drivesettings".equals(app.screen))app.show("drivesettings");}
    void tell(String s){if(!closed)app.a.tell(s);}
    void connect(){if(app.premiumRequired("Google Drive Studio"))connectInternal(false);}
    private void connectInternal(boolean quiet){
        if(closed||busy()||connected())return;
        silent=quiet;lastAttempt=android.os.SystemClock.elapsedRealtime();
        connecting=true;status=quiet?"Reconnecting saved Google Drive account…":"Requesting Google Drive permission…";changed();
        AuthorizationRequest.Builder builder=AuthorizationRequest.builder().setRequestedScopes(Collections.singletonList(new Scope(SCOPE)));
        if(quiet)builder.setAccount(new android.accounts.Account(rememberedEmail,"com.google"));
        AuthorizationRequest request=builder.build();
        Identity.getAuthorizationClient(app.a).authorize(request).addOnSuccessListener(app.a,result->{
            if(closed)return;
            if(result.hasResolution()){
                if(quiet){failConnect("Google Drive needs permission again. Tap Connect.");return;}
                try{app.a.startIntentSenderForResult(result.getPendingIntent().getIntentSender(),REQUEST,null,0,0,0);}
                catch(Exception e){failConnect("Could not open Google account permission");}
            }else accept(result);
        }).addOnFailureListener(app.a,e->failConnect("Google Drive authorization failed. Check OAuth configuration and Google Play services."));
    }
    void activityResult(int result,Intent data){
        if(closed)return;
        if(result!=Activity.RESULT_OK||data==null){failConnect("Google Drive permission was cancelled");return;}
        try{accept(Identity.getAuthorizationClient(app.a).getAuthorizationResultFromIntent(data));}
        catch(Exception e){failConnect("Google Drive permission was not granted");}
    }
    private void failConnect(String message){boolean quiet=silent;silent=false;connecting=false;auto=false;token="";folder="";account="";status=message;changed();if(!quiet)tell(message);}
    private void accept(AuthorizationResult result){
        if(closed)return;
        final String access=result.getAccessToken();final boolean quiet=silent;final String expected=rememberedId;
        if(access==null||access.isEmpty()){failConnect("Google Drive access token unavailable");return;}
        worker.execute(()->{
            try{
                JSONObject about=new JSONObject(request(access,"GET",API+"/about?fields=user(displayName,emailAddress,permissionId)",null,null,100000));
                JSONObject user=about.getJSONObject("user");
                String label=user.optString("emailAddress",""),pid=user.optString("permissionId","");
                if(label.isEmpty()||pid.isEmpty())throw new IOException("Google Drive account could not be identified");
                if(quiet&&!expected.equals(pid))throw new IOException("Google account changed. Connect manually to select your account.");
                final String id=findOrCreateFolder(access);
                main.post(()->{if(closed)return;if(!pid.equals(rememberedId))lastBackup=0;rememberedEmail=label;rememberedId=pid;
                    prefs.edit().putString("email",label).putString("permissionId",pid).putLong("lastBackup",lastBackup).apply();
                    token=access;folder=id;account=label;connecting=false;silent=false;auto=false;status=quiet?"Reconnected · automatic upload paused":"Connected · BillNexa folder ready";changed();if(!quiet)tell("Google Drive connected");});
            }catch(Exception e){main.post(()->{if(!closed)failConnect(message(e));});}
        });
    }
    static String message(Exception e){return e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Google Drive operation failed. Local bills remain safe.";}
    static String enc(String value)throws Exception{return URLEncoder.encode(value,"UTF-8");}
    static String id(String value)throws IOException{if(!value.matches("[A-Za-z0-9_-]+"))throw new IOException("Invalid Google Drive file reference");return value;}
    static String request(String token,String method,String url,String type,byte[] data,int limit)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try{
            c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(45000);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Authorization","Bearer "+token);
            if(data!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type",type);c.setFixedLengthStreamingMode(data.length);try(OutputStream out=c.getOutputStream()){out.write(data);}}
            int code=c.getResponseCode();
            if(code==401)throw new IOException("Google Drive session expired. Reconnect Drive.");
            if(code==403)throw new IOException("Google Drive access denied or storage limit reached. Check permission and quota.");
            if(code==429)throw new IOException("Google Drive request limit reached. Try again later.");
            if(code<200||code>=300)throw new IOException("Google Drive request failed (HTTP "+code+"). Local bills remain safe.");
            try(InputStream in=c.getInputStream()){return NativeStore.read(in,limit);}
        }catch(SocketTimeoutException|UnknownHostException e){throw new IOException("Google Drive network unavailable. Local bills remain safe.");}
        finally{c.disconnect();}
    }
    static String findOrCreateFolder(String access)throws Exception{
        String q="trashed = false and mimeType = 'application/vnd.google-apps.folder' and appProperties has { key='billnexaFolder' and value='v1' }";
        JSONObject result=new JSONObject(request(access,"GET",API+"/files?q="+enc(q)+"&fields=files(id),nextPageToken&pageSize=10",null,null,100000));
        JSONArray rows=result.getJSONArray("files");if(rows.length()>0)return id(rows.getJSONObject(0).getString("id"));
        JSONObject body=obj("name","BillNexa","mimeType","application/vnd.google-apps.folder","appProperties",obj("billnexaFolder","v1"));
        JSONObject created=new JSONObject(request(access,"POST",API+"/files?fields=id","application/json",body.toString().getBytes(StandardCharsets.UTF_8),100000));
        return id(created.getString("id"));
    }
    static String upload(String access,String parent,String name,String mime,byte[] data,String kind)throws Exception{
        if(data.length>5_000_000)throw new IOException("File exceeds the 5 MB direct Drive limit. Use Save to Drive / Files instead.");
        String boundary="billnexa_"+UUID.randomUUID().toString().replace("-","");
        JSONObject metadata=obj("name",name,"parents",row(parent),"mimeType",mime,"appProperties",obj("billnexaKind",kind));
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        body.write(("--"+boundary+"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+metadata+"\r\n--"+boundary+"\r\nContent-Type: "+mime+"\r\n\r\n").getBytes(StandardCharsets.UTF_8));body.write(data);body.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
        JSONObject response=new JSONObject(request(access,"POST","https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id","multipart/related; boundary="+boundary,body.toByteArray(),100000));
        return id(response.getString("id"));
    }
    static String stamp(){return new java.text.SimpleDateFormat("yyyyMMdd-HHmmss-SSS",Locale.US).format(new Date());}
    interface Work {String run(String access,String parent)throws Exception;}
    interface Done {void accept(String result);}
    private void perform(Work task,Done done,boolean background){
        if(closed||!app.cloud.isPremium())return;
        if(!connected()){tell("Connect Google Drive first");return;}
        if(pending>=3||(!background&&busy())){auto=false;status="Drive busy; automatic backup paused. Use Backup now after current saves.";changed();tell(status);return;}
        final String access=token,parent=folder;pending++;status="Saving or reading Google Drive…";changed();
        worker.execute(()->{
            try{String result=task.run(access,parent);main.post(()->{if(closed)return;pending--;status=pending>0?"Drive operations pending":"Connected · operation complete";done.accept(result);changed();});}
            catch(Exception e){String error=message(e);main.post(()->{if(closed)return;pending--;auto=false;status=error;
                if(error.startsWith("Google Drive session expired")){token="";folder="";account="";Identity.getAuthorizationClient(app.a).clearToken(ClearTokenRequest.builder().setToken(access).build()).addOnCompleteListener(app.a,t->{if(!closed&&!busy()){lastAttempt=0;resume();}});}
                changed();tell(error);});}
        });
    }
    void enableAuto(){if(!app.premiumRequired("Automatic Drive backup"))return;
        if(!connected()||busy())return;
        app.confirm("Save new bills automatically?","Newly saved or edited bills will be copied as PDF and a complete JSON backup to "+account+" while this Drive connection is active. Copies remain in your Drive. This is not continuous background synchronization.",()->{auto=true;status="Automatic bill backup enabled for this session";changed();});
    }
    void disableAuto(){auto=false;status=connected()?"Automatic backup paused":"Not connected";changed();}
    void billSaved(JSONObject bill,String snapshot){if(app.cloud.isPremium()&&auto&&connected()){final String pdf=payload(bill).toString();save(pdf,snapshot,true);}}
    void saveBill(JSONObject bill){if(!app.premiumRequired("Save PDF to Google Drive"))return;
        if(!connected()){app.a.tell("Connect Drive in Google Drive Studio, or use Download PDF and choose Drive.");app.navigate("drivesettings");return;}
        final String pdf=payload(bill).toString();save(pdf,null,false);
    }
    void backupNow(){if(!app.premiumRequired("Google Drive backup"))return;final String snapshot=app.db().toString();app.confirm("Back up to Google Drive?","Save all local bills and business records to "+account+". Keep this Drive folder private.",()->save(null,snapshot,false));}
    private void save(String pdf,String snapshot,boolean background){
        perform((access,parent)->{
            String time=stamp();
            if(pdf!=null){JSONObject data=new JSONObject(pdf);String n=data.optString("number","invoice").replaceAll("[^A-Za-z0-9_.-]","_");if(n.length()>70)n=n.substring(0,70);
                ByteArrayOutputStream out=new ByteArrayOutputStream();InvoicePdf.write(data,out,null);upload(access,parent,"BillNexa-"+n+"-"+time+".pdf","application/pdf",out.toByteArray(),"invoice");}
            if(snapshot!=null)upload(access,parent,"BillNexa-backup-"+time+".json","application/json",snapshot.getBytes(StandardCharsets.UTF_8),"backup");
            return snapshot!=null?(pdf!=null?"Bill PDF and full backup saved":"Full backup saved"):"Bill PDF saved";
        },result->{lastBackup=System.currentTimeMillis();prefs.edit().putLong("lastBackup",lastBackup).apply();status=result;if(!background&&!app.a.isFinishing()&&!app.a.isDestroyed())new AlertDialog.Builder(app.a).setTitle("✓ Saved to Google Drive").setMessage(result+" in your BillNexa folder.\n"+account).setPositiveButton("Done",null).show();else tell(result);},background);
    }
    void restoreLatest(){if(!app.premiumRequired("Direct Drive restore"))return;
        if(!connected()||busy())return;auto=false;
        perform((access,parent)->{
            String q="'"+id(parent)+"' in parents and trashed = false and appProperties has { key='billnexaKind' and value='backup' }";
            JSONObject response=new JSONObject(request(access,"GET",API+"/files?q="+enc(q)+"&orderBy=createdTime%20desc&pageSize=1&fields=files(id,name)",null,null,100000));
            JSONArray files=response.getJSONArray("files");if(files.length()==0)throw new IOException("No BillNexa Drive backup found");
            String file=id(files.getJSONObject(0).getString("id"));String raw=request(access,"GET",API+"/files/"+file+"?alt=media",null,null,6_000_000);
            NativeStore.validate(new JSONObject(raw));return raw;
        },raw->{status="Backup downloaded. Review restore confirmation.";if("drivesettings".equals(app.screen))app.restore(raw);else tell("Return to Google Drive Studio to restore.");},false);
    }
    void openFolder(){if(connected())app.a.openExternal("https://drive.google.com/drive/folders/"+folder);}
    void disconnect(){
        if(busy()){tell("Finish pending Drive operations first");return;}
        final String access=token;auto=false;token="";folder="";account="";rememberedEmail="";rememberedId="";prefs.edit().clear().apply();status="Disconnected on this device";lastBackup=0;changed();
        if(!access.isEmpty())Identity.getAuthorizationClient(app.a).clearToken(ClearTokenRequest.builder().setToken(access).build());
        tell("Drive disconnected. Existing Drive files were not deleted.");
    }
    void close(){closed=true;auto=false;token="";folder="";worker.shutdownNow();main.removeCallbacksAndMessages(null);}
}
