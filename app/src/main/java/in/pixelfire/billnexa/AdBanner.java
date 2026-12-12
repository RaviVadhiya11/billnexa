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
    private static boolean attempted;
    private static String lastStatus="Not requested in this session";
    static String status(Context c) { return allowed(c)?(BuildConfig.DEBUG?"Test mode · ":"Live mode · ")+lastStatus:"Disabled by preference"; }
    private static void status(String value){lastStatus=value;android.util.Log.d("BillNexaAds",value);}
    static boolean eligible(String screen){return java.util.Arrays.asList("home","invoices","customers","products","productstudio","inventory","reports","quotes","ledger","templates","ready").contains(screen);}
    private static final String POLICY = "https://www.start.io/policy/privacy-policy/";
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("billnexa_ad_preferences", Context.MODE_PRIVATE);
    }
    static boolean allowed(Context c) { return prefs(c).getBoolean("allowed", false); }
    private static void set(Activity a, boolean allow) {
        if(!allow)status("Disabled by preference");else status("Waiting for a banner request");
        prefs(a).edit().putBoolean("allowed",allow).putLong("choice_time",System.currentTimeMillis()).apply();
        if (initialized && !allow) {
            try { StartAppSDK.setUserConsent(a,"pas",System.currentTimeMillis(),false); }
            catch (RuntimeException | LinkageError ignored) {}
        }
    }
    private static int dp(Context c,int n) { return Math.round(c.getResources().getDisplayMetrics().density*n); }
    private static boolean init(Activity a) {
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
        new AlertDialog.Builder(a).setTitle("Advertising preferences")
            .setMessage("Optional Start.io banner ads help support BillNexa. If enabled, Start.io may process device identifiers, IP address, app/device information and ad interactions. We request non-personalized ads and do not send bills, customer records or signatures to the ad SDK. Billing works without ads. Disable anytime here. After disabling, fully close the app to stop the initialized SDK for future sessions.")
            .setNeutralButton("Start.io privacy policy",(d,w)->policy(a))
            .setNegativeButton("Disable ads",(d,w)->{set(a,false);refresh.run();})
            .setPositiveButton("Enable ads",(d,w)->{set(a,true);refresh.run();}).show();
    }
    static void attach(Activity a,LinearLayout parent,String screen) {attach(a,parent,screen,0);}
    private static void attach(Activity a,LinearLayout parent,String screen,int retry) {
        if(!eligible(screen))return;
        final String tag="billnexa-ad-slot";
        if(parent.findViewWithTag(tag)!=null)return;
        if (!allowed(a)) {
            if (!"home".equals(screen)||prefs(a).contains("allowed")) return;
            TextView choice=new TextView(a);choice.setTag(tag);choice.setText("Support BillNexa with optional banner ads  ·  Choose preferences");
            choice.setTextColor(0xff53627a);choice.setTextSize(13);choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(a,12),dp(a,12),dp(a,12),dp(a,12));choice.setMinHeight(dp(a,48));
            choice.setFocusable(true);choice.setOnClickListener(v->preferences(a,()->{
                parent.removeView(choice);attach(a,parent,screen);
            }));
            parent.addView(choice,new LinearLayout.LayoutParams(-1,-2));return;
        }
        parent.post(()->{
            if (!parent.isAttachedToWindow() || !parent.isShown() || a.isFinishing() || !allowed(a) || parent.findViewWithTag(tag)!=null) return;
            if(parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight()<dp(a,320)){status("Screen too narrow for standard banner");return;}
            if(!init(a))return;
            status("Requesting banner");
            try {
                LinearLayout slot=new LinearLayout(a);slot.setTag(tag);slot.setOrientation(LinearLayout.VERTICAL);slot.setGravity(Gravity.CENTER_HORIZONTAL);
                slot.setPadding(0,dp(a,16),0,dp(a,16));
                TextView label=new TextView(a);label.setText(BuildConfig.DEBUG?"Advertisement · Test":"Advertisement");label.setTextColor(0xff53627a);label.setTextSize(11);label.setGravity(Gravity.CENTER);label.setPadding(0,0,0,dp(a,6));label.setVisibility(View.GONE);
                slot.addView(label,new LinearLayout.LayoutParams(-1,-2));
                Banner banner=new Banner(a,new BannerListener(){
                    @Override public void onReceiveAd(View v){parent.post(()->{if(slot.isAttachedToWindow()&&allowed(a)){slot.setVisibility(View.VISIBLE);label.setVisibility(View.VISIBLE);status("Banner received");}});}
                    @Override public void onFailedToReceiveAd(View v){parent.post(()->{if(slot.isAttachedToWindow()){slot.setVisibility(View.GONE);status("No banner returned (network or inventory)");if(retry<1)parent.postDelayed(()->{if(parent.isAttachedToWindow()&&parent.getWindowVisibility()==View.VISIBLE&&allowed(a)&&!a.isFinishing()&&slot.getVisibility()==View.GONE){parent.removeView(slot);attach(a,parent,screen,retry+1);}},60000);}});}
                    @Override public void onImpression(View v){if(slot.isAttachedToWindow())status("Banner impression reported");}
                    @Override public void onClick(View v){}
                });
                LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.gravity=Gravity.CENTER_HORIZONTAL;
                slot.addView(banner,bp);parent.addView(slot,new LinearLayout.LayoutParams(-1,-2));
                slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                    public void onViewAttachedToWindow(View v){}
                    public void onViewDetachedFromWindow(View v){try{banner.hideBanner();}catch(RuntimeException ignored){}}
                });
            } catch(RuntimeException | LinkageError e){status("Banner unavailable");android.util.Log.w("BillNexaAds","Banner unavailable",e);}
        });
    }
}
