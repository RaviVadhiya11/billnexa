package in.pixelfire.billnexa;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.startapp.sdk.ads.banner.Banner;
import com.startapp.sdk.ads.banner.BannerListener;
import com.startapp.sdk.ads.banner.BannerRequest;
import com.startapp.sdk.ads.banner.BannerFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import com.startapp.sdk.adsbase.StartAppSDK;

/** One banner on an eligible browsing screen; billing data is never passed to the ad SDK. */
final class AdBanner {
    private static final String ID = "211789405";
    private static boolean initialized,initializing;
    private static long nextInitAttempt;
    private static int initGeneration;
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static boolean accountBlocked=true;
    private static final java.util.WeakHashMap<LinearLayout,View> activeSlots=new java.util.WeakHashMap<>();
    static void accountAdGate(boolean blocked){
        accountBlocked=blocked;
        if(blocked)hideAll();
    }
    private static void hideAll(){
        for(LinearLayout slot:new java.util.ArrayList<>(activeSlots.keySet())){
            if(slot==null)continue;
            try{discardCreative(slot);slot.setVisibility(View.GONE);}catch(RuntimeException ignored){}
        }
        activeSlots.clear();
    }
    private static void discardCreative(LinearLayout slot){
        View previous=activeSlots.get(slot);
        if(previous instanceof Banner){try{((Banner)previous).hideBanner();}catch(RuntimeException ignored){}}
        if(previous!=null&&previous.getParent()==slot)slot.removeView(previous);
        if(activeSlots.containsKey(slot))activeSlots.put(slot,null);
    }
    private static java.lang.ref.WeakReference<AlertDialog> currentChoice=new java.lang.ref.WeakReference<>(null);
    private static String lastStatus="Not requested in this session";
    static String status(Context c) {
        if(accountBlocked)return "Ads paused · Premium or membership check";
        if(!prefs(c).contains("allowed"))return "Privacy choice pending";
        if(!prefs(c).getBoolean("allowed",false))return "Advertising declined";
        return (BuildConfig.DEBUG?"Test ads · ":"Live ads · ")+lastStatus;
    }
    private static void status(String value){lastStatus=value;android.util.Log.d("BillNexaAds",value);}
    static boolean eligible(String screen){return java.util.Arrays.asList("home","invoices","customers","products","productstudio","inventory","reports","quotes","ledger","templates","ready").contains(screen);}
    private static final String POLICY = "https://www.start.io/policy/privacy-policy/";
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("billnexa_ad_preferences", Context.MODE_PRIVATE);
    }
    static boolean allowed(Context c) { return !accountBlocked&&prefs(c).getBoolean("allowed", false); }
    private static void set(Activity a, boolean allow) {
        if(!allow)status("Disabled by preference");else status("Waiting for a banner request");
        prefs(a).edit().putBoolean("allowed",allow).putLong("choice_time",System.currentTimeMillis()).apply();
        if(!allow)hideAll();
        if (initialized && !allow) {
            try { StartAppSDK.setUserConsent(a,"pas",System.currentTimeMillis(),false); }
            catch (RuntimeException | LinkageError ignored) {}
        }
    }
    private static int dp(Context c,int n) { return Math.round(c.getResources().getDisplayMetrics().density*n); }
    static boolean init(Activity a) {
        if(!allowed(a))return false;
        if(initialized)return true;
        if(initializing||SystemClock.elapsedRealtime()<nextInitAttempt)return false;
        initializing=true;
        final int generation=++initGeneration;
        Context ctx=a.getApplicationContext();
        try {
            StartAppSDK.setTestAdsEnabled(BuildConfig.DEBUG);
            // Do not request a banner/interstitial until the SDK's ready callback.
            status("Initializing Start.io");
            StartAppSDK.initParams(ctx,ID)
                .setReturnAdsEnabled(false)
                .setCallback(()->MAIN.post(()->{
                    if(generation!=initGeneration)return;
                    try{
                        // Always request non-personalized advertising, even when ads are allowed.
                        StartAppSDK.setUserConsent(ctx,"pas",prefs(ctx).getLong("choice_time",System.currentTimeMillis()),false);
                        initialized=true;status("SDK ready");
                    }catch(RuntimeException|LinkageError e){
                        nextInitAttempt=SystemClock.elapsedRealtime()+60000L;
                        status("SDK consent setup unavailable");
                    }finally{initializing=false;}
                })).init();
            MAIN.postDelayed(()->{
                if(initializing&&initGeneration==generation&&!initialized){
                    initializing=false;initGeneration++;nextInitAttempt=SystemClock.elapsedRealtime()+30000L;
                    status("SDK readiness timed out · will retry");
                }
            },40000L);
        } catch(RuntimeException|LinkageError e){
            initializing=false;nextInitAttempt=SystemClock.elapsedRealtime()+60000L;
            status("SDK initialization unavailable");
        }
        return initialized;
    }
    private static boolean online(Context c){
        try{
            ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni=cm==null?null:cm.getActiveNetworkInfo();
            return ni!=null&&ni.isConnected();
        }catch(RuntimeException e){return true;}
    }
    private static void policy(Activity a) {
        try { a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(POLICY))); }
        catch (RuntimeException ignored) {}
    }
    static void preferences(Activity a,Runnable refresh) {
        choice(a,refresh,false);
    }
    private static void choice(Activity a,Runnable refresh,boolean first){
        AlertDialog existing=currentChoice.get();
        if(existing!=null&&existing.isShowing())return;
        if(a.isFinishing()||a.isDestroyed()||(first&&prefs(a).contains("allowed")))return;
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(first?"Your privacy choices":"Advertising privacy")
            .setMessage("BillNexa is supported by Start.io banner and occasional full-screen display or video advertising. Start.io may process device and advertising identifiers, IP address, app/device information and ad interactions for advertising and measurement. We request non-personalized ads and do not share bills, customer records or signatures with the ad SDK. You can decline and still use billing. Change your choice later in More → Advertising privacy.")
            .setNegativeButton("Decline", (d,w)->{set(a,false);refresh.run();})
            .setPositiveButton("Allow", (d,w)->{set(a,true);refresh.run();})
            .setNeutralButton("Privacy policy",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b->policy(a)));
        dialog.setOnCancelListener(v->{if(first){set(a,false);refresh.run();}});
        currentChoice=new java.lang.ref.WeakReference<>(dialog);dialog.show();
    }
    // A single non-blocking choice in the normal banner area, never a dashboard card.
    static boolean needsChoice(Context c){return !accountBlocked&&!prefs(c).contains("allowed");}
    static void inlineChoice(Activity a,LinearLayout parent,Runnable refresh){
        if(!needsChoice(a))return;
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(a,10),dp(a,6),dp(a,10),dp(a,4));card.setBackgroundColor(0xfff7f9fc);
        TextView detail=new TextView(a);detail.setText("Allow non-personalized Start.io ads? Start.io may process device/advertising IDs, IP address, app/device details and ad interactions for advertising and measurement. Billing works without ads.");detail.setTextSize(12);detail.setTextColor(0xff334660);card.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        TextView link=new TextView(a);link.setText("Ad privacy details · change in More");link.setTextColor(0xff315c8b);link.setTextSize(12);link.setMinHeight(dp(a,48));link.setGravity(Gravity.CENTER_VERTICAL);link.setOnClickListener(v->policy(a));link.setFocusable(true);card.addView(link,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=new LinearLayout(a);row.setOrientation(LinearLayout.HORIZONTAL);
        for(boolean allow:new boolean[]{false,true}){
            TextView b=new TextView(a);b.setText(allow?"Allow ads":"No thanks");b.setTextSize(13);b.setTextColor(0xff10223e);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(a,48));
            PremiumUi.action(b,0xffe6edf6,10);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(a,3),0,dp(a,3),0);row.addView(b,lp);
            b.setFocusable(true);b.setOnClickListener(v->{if(!needsChoice(a))return;set(a,allow);parent.removeView(card);refresh.run();});
        }
        card.addView(row,new LinearLayout.LayoutParams(-1,-2));
        parent.addView(card,new LinearLayout.LayoutParams(-1,-2));
    }
    static void attach(Activity a,LinearLayout parent,String screen){
        if(!eligible(screen)||!allowed(a)||parent.findViewWithTag("billnexa-ad-slot")!=null)return;
        LinearLayout slot=new LinearLayout(a);slot.setTag("billnexa-ad-slot");slot.setOrientation(LinearLayout.VERTICAL);
        slot.setGravity(Gravity.CENTER_HORIZONTAL);slot.setPadding(0,dp(a,6),0,dp(a,6));
        slot.setBackgroundColor(0xfff7f9fc);slot.setVisibility(View.GONE);
        TextView label=new TextView(a);label.setText(BuildConfig.DEBUG?"Advertisement · Test":"Advertisement");
        label.setTextColor(0xff53627a);label.setTextSize(11);label.setGravity(Gravity.CENTER);
        slot.addView(label,new LinearLayout.LayoutParams(-1,-2));
        activeSlots.put(slot,null);
        slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){activeSlots.remove(slot);}
        });
        parent.addView(slot,new LinearLayout.LayoutParams(-1,-2));
        parent.post(()->load(a,parent,slot,0,0));
    }
    private static boolean current(Activity a,LinearLayout parent,LinearLayout slot){
        return !a.isFinishing()&&!a.isDestroyed()&&allowed(a)&&activeSlots.containsKey(slot)
            &&slot.getParent()==parent&&parent.isAttachedToWindow()&&parent.isShown();
    }
    private static void retry(Activity a,LinearLayout parent,LinearLayout slot,int attempt){
        if(attempt>=2)return;
        parent.postDelayed(()->{
            if(current(a,parent,slot)&&slot.getVisibility()!=View.VISIBLE)load(a,parent,slot,attempt+1,0);
        },attempt==0?60000L:120000L);
    }
    private static String errorStatus(String error){
        String e=error==null?"":error.toLowerCase(java.util.Locale.US);
        if(e.contains("no fill")||e.contains("no ad")||e.contains("no inventory"))return "No ad available from Start.io";
        if(e.contains("network")||e.contains("connect")||e.contains("timeout"))return "Ad network unavailable";
        if(e.contains("size")||e.contains("width"))return "Banner size unavailable";
        if(e.contains("initializ"))return "Ad SDK not ready";
        return "Start.io could not return a banner";
    }
    private static void load(Activity a,LinearLayout parent,LinearLayout slot,int attempt,int wait){
        if(!current(a,parent,slot))return;
        int width=parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight();
        if(width<=0&&wait<30){parent.postDelayed(()->load(a,parent,slot,attempt,wait+1),250L);return;}
        if(width<dp(a,320)){status("Screen too narrow for 320 dp banner");return;}
        if(!online(a)){status("Offline · waiting for internet");retry(a,parent,slot,attempt);return;}
        if(!init(a)){
            if(wait<30){parent.postDelayed(()->load(a,parent,slot,attempt,wait+1),1000L);return;}
            status("Ad SDK not ready · will retry");retry(a,parent,slot,attempt);return;
        }
        status("Requesting banner");
        try{
            // Use the SDK's load-then-create API; the hidden slot never hides a genuinely loaded ad.
            new BannerRequest(a.getApplicationContext()).setAdFormat(BannerFormat.BANNER).load((creator,error)->parent.post(()->{
                if(!current(a,parent,slot))return;
                if(creator==null){
                    status(errorStatus(error));slot.setVisibility(View.GONE);retry(a,parent,slot,attempt);return;
                }
                try{
                    View ad=creator.create(a,new BannerListener(){
                        @Override public void onReceiveAd(View v){if(current(a,parent,slot))status("Banner received");}
                        @Override public void onFailedToReceiveAd(View v){parent.post(()->{
                            if(current(a,parent,slot)&&activeSlots.get(slot)==v){
                                discardCreative(slot);slot.setVisibility(View.GONE);status("Banner display unavailable");retry(a,parent,slot,attempt);
                            }
                        });}
                        @Override public void onImpression(View v){if(current(a,parent,slot))status("Banner impression reported");}
                        @Override public void onClick(View v){}
                    });
                    if(ad==null){status("Banner view unavailable");retry(a,parent,slot,attempt);return;}
                    if(!current(a,parent,slot))return;
                    discardCreative(slot);activeSlots.put(slot,ad);
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
                    lp.gravity=Gravity.CENTER_HORIZONTAL;slot.addView(ad,lp);slot.setVisibility(View.VISIBLE);
                    status("Banner loaded");
                }catch(RuntimeException|LinkageError e){
                    discardCreative(slot);slot.setVisibility(View.GONE);status("Banner rendering unavailable");retry(a,parent,slot,attempt);
                }
            }));
        }catch(RuntimeException|LinkageError e){status("Banner request unavailable");retry(a,parent,slot,attempt);}
    }
}
