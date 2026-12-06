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

/** Home-only advertising; billing data is never passed to the ad SDK. */
final class AdBanner {
    private static final String ID = "211789405";
    private static boolean initialized;
    private static boolean attempted;
    private static final String POLICY = "https://www.start.io/policy/privacy-policy/";
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("billnexa_ad_preferences", Context.MODE_PRIVATE);
    }
    static boolean allowed(Context c) { return prefs(c).getBoolean("allowed", false); }
    private static void set(Activity a, boolean allow) {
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
    static void attach(Activity a,LinearLayout parent) {
        if (!allowed(a)) {
            if (prefs(a).contains("allowed")) return;
            TextView choice=new TextView(a);choice.setText("Support BillNexa with optional banner ads  ·  Choose preferences");
            choice.setTextColor(0xff53627a);choice.setTextSize(13);choice.setGravity(Gravity.CENTER);
            choice.setPadding(dp(a,12),dp(a,12),dp(a,12),dp(a,12));choice.setMinHeight(dp(a,48));
            choice.setFocusable(true);choice.setOnClickListener(v->preferences(a,()->{
                parent.removeView(choice);attach(a,parent);
            }));
            parent.addView(choice,new LinearLayout.LayoutParams(-1,-2));return;
        }
        parent.post(()->{
            if (!parent.isAttachedToWindow() || !parent.isShown() || a.isFinishing() || parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight()<dp(a,320) || !init(a)) return;
            try {
                LinearLayout slot=new LinearLayout(a);slot.setOrientation(LinearLayout.VERTICAL);slot.setGravity(Gravity.CENTER_HORIZONTAL);
                slot.setPadding(0,dp(a,12),0,dp(a,12));
                TextView label=new TextView(a);label.setText(BuildConfig.DEBUG?"Advertisement · Test":"Advertisement");label.setTextColor(0xff53627a);label.setTextSize(11);label.setGravity(Gravity.CENTER);label.setVisibility(View.GONE);
                slot.addView(label,new LinearLayout.LayoutParams(-1,-2));
                Banner banner=new Banner(a,new BannerListener(){
                    @Override public void onReceiveAd(View v){a.runOnUiThread(()->{if(slot.isAttachedToWindow()&&allowed(a))label.setVisibility(View.VISIBLE);});}
                    @Override public void onFailedToReceiveAd(View v){a.runOnUiThread(()->label.setVisibility(View.GONE));}
                    @Override public void onImpression(View v){}
                    @Override public void onClick(View v){}
                });
                LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.gravity=Gravity.CENTER_HORIZONTAL;
                slot.addView(banner,bp);parent.addView(slot,new LinearLayout.LayoutParams(-1,-2));
                slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                    public void onViewAttachedToWindow(View v){}
                    public void onViewDetachedFromWindow(View v){try{banner.hideBanner();}catch(RuntimeException ignored){}}
                });
            } catch(RuntimeException | LinkageError e){android.util.Log.w("BillNexaAds","Banner unavailable",e);}
        });
    }
}
