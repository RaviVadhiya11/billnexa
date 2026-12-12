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
import com.startapp.sdk.adsbase.StartAppSDK;

/** One banner on an eligible browsing screen; billing data is never passed to the ad SDK. */
final class AdBanner {
    private static final String ID = "211789405";
    private static boolean initialized;
    private static boolean accountBlocked=true;
    private static final java.util.WeakHashMap<LinearLayout,Banner> activeSlots=new java.util.WeakHashMap<>();
    static void accountAdGate(boolean blocked){accountBlocked=blocked;if(blocked){for(java.util.Map.Entry<LinearLayout,Banner> e:new java.util.ArrayList<>(activeSlots.entrySet())){try{e.getValue().hideBanner();e.getKey().setVisibility(View.GONE);}catch(RuntimeException ignored){}}activeSlots.clear();}}
    private static boolean attempted;
    private static java.lang.ref.WeakReference<AlertDialog> currentChoice=new java.lang.ref.WeakReference<>(null);
    private static String lastStatus="Not requested in this session";
    static String status(Context c) { if(accountBlocked)return "Ads paused · account status";return allowed(c)?(BuildConfig.DEBUG?"Test mode · ":"Live mode · ")+lastStatus:prefs(c).contains("allowed")?"Privacy choice: advertising declined":"Privacy choice pending"; }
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
        if (initialized && !allow) {
            try { StartAppSDK.setUserConsent(a,"pas",System.currentTimeMillis(),false); }
            catch (RuntimeException | LinkageError ignored) {}
        }
    }
    private static int dp(Context c,int n) { return Math.round(c.getResources().getDisplayMetrics().density*n); }
    static boolean init(Activity a) {
        if (!allowed(a)) return false;
        if (initialized) return true;
        if (attempted) return false;
        attempted=true;
        try {
            StartAppSDK.setTestAdsEnabled(BuildConfig.DEBUG);
            StartAppSDK.init(a,ID);
            StartAppSDK.setUserConsent(a,"pas",prefs(a).getLong("choice_time",System.currentTimeMillis()),false);
            initialized=true;
        } catch (RuntimeException | LinkageError e) {
            status("SDK initialization unavailable");
            android.util.Log.w("BillNexaAds","Ad initialization unavailable",e);
        }
        return initialized;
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
    // Inline, non-modal first-time choice. No SDK initialization until permission.
    static boolean needsChoice(Context c){return !accountBlocked&&!prefs(c).contains("allowed");}
    static void inlineChoice(Activity a,LinearLayout parent,Runnable refresh){
        if(!needsChoice(a))return;
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(a,14),dp(a,12),dp(a,14),dp(a,12));
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(0xffffffff);shape.setCornerRadius(dp(a,14));shape.setStroke(dp(a,1),0xffdfe5ee);card.setBackground(shape);
        TextView heading=new TextView(a);heading.setText("Advertising privacy");heading.setTextColor(0xff10223e);heading.setTextSize(15);heading.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
        card.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        TextView detail=new TextView(a);detail.setText("BillNexa uses Start.io for banner and occasional full-screen ads. Device identifiers, IP address and ad interactions may be used for advertising and measurement. Billing works without ads. Change your choice anytime in More.");detail.setTextSize(12);detail.setTextColor(0xff53627a);detail.setPadding(0,dp(a,6),0,dp(a,6));card.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        TextView link=new TextView(a);link.setText("Start.io privacy policy");link.setTextColor(0xff315c8b);link.setTextSize(12);link.setMinHeight(dp(a,40));link.setGravity(Gravity.CENTER_VERTICAL);link.setOnClickListener(v->policy(a));link.setFocusable(true);card.addView(link,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=new LinearLayout(a);row.setOrientation(LinearLayout.HORIZONTAL);
        for(boolean allow:new boolean[]{false,true}){
            TextView b=new TextView(a);b.setText(allow?"Allow":"Decline");b.setTextSize(14);b.setTextColor(0xff10223e);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(a,48));
            android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xffe6edf6);bg.setCornerRadius(dp(a,10));b.setBackground(bg);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(a,3),0,dp(a,3),0);row.addView(b,lp);
            b.setFocusable(true);b.setOnClickListener(v->{set(a,allow);parent.removeView(card);refresh.run();});
        }
        card.addView(row,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(a,12);parent.addView(card,cp);
    }
    static void attach(Activity a,LinearLayout parent,String screen) {attach(a,parent,screen,0);}
    private static void attach(Activity a,LinearLayout parent,String screen,int retry) {
        if(!eligible(screen))return;
        final String tag="billnexa-ad-slot";
        if(parent.findViewWithTag(tag)!=null)return;
        if (!allowed(a)) return;
        parent.post(()->{
            if (!parent.isAttachedToWindow() || !parent.isShown() || a.isFinishing() || !allowed(a) || parent.findViewWithTag(tag)!=null) return;
            if(parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight()<dp(a,320)){status("Screen too narrow for standard banner");return;}
            if(!init(a))return;
            status("Requesting banner");
            try {
                LinearLayout slot=new LinearLayout(a);slot.setTag(tag);slot.setOrientation(LinearLayout.VERTICAL);slot.setGravity(Gravity.CENTER_HORIZONTAL);
                slot.setPadding(0,dp(a,8),0,dp(a,10));slot.setBackgroundColor(0xfff7f9fc);
                TextView label=new TextView(a);label.setText(BuildConfig.DEBUG?"Advertisement · Test":"Advertisement");label.setTextColor(0xff53627a);label.setTextSize(11);label.setGravity(Gravity.CENTER);label.setPadding(0,0,0,dp(a,6));label.setVisibility(View.GONE);
                slot.addView(label,new LinearLayout.LayoutParams(-1,-2));
                Banner banner=new Banner(a,new BannerListener(){
                    @Override public void onReceiveAd(View v){parent.post(()->{if(slot.isAttachedToWindow()&&allowed(a)){slot.setVisibility(View.VISIBLE);label.setVisibility(View.VISIBLE);status("Banner received");}});}
                    @Override public void onFailedToReceiveAd(View v){parent.post(()->{if(slot.isAttachedToWindow()){slot.setVisibility(View.GONE);status("No banner returned (network or inventory)");if(retry<1)parent.postDelayed(()->{if(parent.isAttachedToWindow()&&parent.getWindowVisibility()==View.VISIBLE&&parent.isShown()&&allowed(a)&&!a.isFinishing()&&slot.getVisibility()==View.GONE){parent.removeView(slot);attach(a,parent,screen,retry+1);}},60000);}});}
                    @Override public void onImpression(View v){if(slot.isAttachedToWindow())status("Banner impression reported");}
                    @Override public void onClick(View v){}
                });
                LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.gravity=Gravity.CENTER_HORIZONTAL;
                slot.addView(banner,bp);parent.addView(slot,new LinearLayout.LayoutParams(-1,-2));activeSlots.put(slot,banner);
                slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                    public void onViewAttachedToWindow(View v){}
                    public void onViewDetachedFromWindow(View v){activeSlots.remove(slot);try{banner.hideBanner();}catch(RuntimeException ignored){}}
                });
            } catch(RuntimeException | LinkageError e){status("Banner unavailable");android.util.Log.w("BillNexaAds","Banner unavailable",e);}
        });
    }
}
