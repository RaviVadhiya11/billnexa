package in.pixelfire.billnexa;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import com.startapp.sdk.adsbase.Ad;
import com.startapp.sdk.adsbase.StartAppAd;
import com.startapp.sdk.adsbase.adlisteners.AdEventListener;
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener;

/** Full-screen display/video ads are optional, preloaded, and shown only at a completed bill transition. */
final class BillCompletionAds {
    private static final long INTERVAL=180000L, LOAD_INTERVAL=120000L, SESSION_WARMUP=60000L;
    private static final int BILLS_PER_AD=3, DAILY_CAP=3;
    private final Activity activity;
    private final SharedPreferences prefs;
    private final long started=SystemClock.elapsedRealtime();
    private long lastLoad=-LOAD_INTERVAL;
    private int completed=0;
    private boolean loading=false,ready=false,showing=false,closed=false;
    private StartAppAd cached;
    BillCompletionAds(Activity activity){this.activity=activity;prefs=activity.getSharedPreferences("billnexa_ad_frequency",Context.MODE_PRIVATE);}
    private void log(String message){android.util.Log.d("BillNexaAds",message);}
    private boolean available(){return !closed&&!activity.isFinishing()&&!activity.isDestroyed()&&AdBanner.allowed(activity);}
    private String day(){return new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(new java.util.Date());}
    private int dailyCount(){return day().equals(prefs.getString("day",""))?prefs.getInt("shown",0):0;}
    void billSaved(){
        if(!available())return;
        completed=Math.min(BILLS_PER_AD,completed+1);
        preload();
    }
    private void preload(){
        if(!available()||loading||ready||showing||dailyCount()>=DAILY_CAP||!AdBanner.init(activity))return;
        long now=SystemClock.elapsedRealtime();if(now-lastLoad<LOAD_INTERVAL)return;
        lastLoad=now;loading=true;
        try{
            final StartAppAd next=new StartAppAd(activity);cached=next;
            // Automatic supports display and video creatives. Alternate with an explicit video request.
            final StartAppAd.AdMode mode=(dailyCount()%2==0)?StartAppAd.AdMode.AUTOMATIC:StartAppAd.AdMode.VIDEO;
            next.loadAd(mode,new AdEventListener(){
                @Override public void onReceiveAd(Ad ad){activity.runOnUiThread(()->{if(cached!=next||closed)return;loading=false;ready=available();log("Completion interstitial loaded");});}
                @Override public void onFailedToReceiveAd(Ad ad){activity.runOnUiThread(()->{if(cached!=next||closed)return;loading=false;ready=false;log("Completion interstitial unavailable");});}
            });
        }catch(RuntimeException|LinkageError ex){loading=false;ready=false;cached=null;log("Completion interstitial load unavailable");}
    }
    // Never called from a load callback, on app launch, during editing, export, or a timer.
    void afterBillListTransition(){
        if(!available()||showing||!activity.hasWindowFocus())return;
        long wall=System.currentTimeMillis(),last=prefs.getLong("last",0);
        if(completed<BILLS_PER_AD||SystemClock.elapsedRealtime()-started<SESSION_WARMUP||dailyCount()>=DAILY_CAP||(last>0&&(wall<last||wall-last<INTERVAL)))return;
        if(!ready||cached==null){preload();return;}
        final StartAppAd ad=cached;cached=null;ready=false;showing=true;
        // Count the attempt before display to prevent rapid repetition, even on failure.
        completed=0;prefs.edit().putString("day",day()).putInt("shown",dailyCount()+1).putLong("last",wall).apply();
        try{
            boolean shown=ad.showAd(new AdDisplayListener(){
                @Override public void adDisplayed(Ad value){log("Completion interstitial displayed");}
                @Override public void adHidden(Ad value){activity.runOnUiThread(()->{showing=false;log("Completion interstitial closed");});}
                @Override public void adNotDisplayed(Ad value){activity.runOnUiThread(()->{showing=false;log("Completion interstitial not displayed");});}
                @Override public void adClicked(Ad value){}
            });
            if(!shown)showing=false;
        }catch(RuntimeException|LinkageError ex){showing=false;log("Completion interstitial skipped");}
    }
    void close(){closed=true;cached=null;ready=false;loading=false;}
}
