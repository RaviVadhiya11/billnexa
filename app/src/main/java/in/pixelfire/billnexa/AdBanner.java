package in.pixelfire.billnexa;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.nativead.AdChoicesView;
import com.google.android.gms.ads.nativead.MediaView;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.WeakHashMap;

/** Optional Google ads. Never send bill contents or customer data to the SDK. */
final class AdBanner {
    private static final String BANNER = "ca-app-pub-9813341758678162/8008542321";
    private static final String NATIVE = "ca-app-pub-9813341758678162/1407620742";
    private static final String INTERSTITIAL = "ca-app-pub-9813341758678162/5693395821";
    private static final String REWARDED = "ca-app-pub-9813341758678162/7579670053";
    private static final String TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712";
    private static final String TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917";
    private static final long AD_BREAK_MS=30*60_000L, MIN_SESSION_MS=3*60_000L,
        FULLSCREEN_GAP_MS=5*60_000L, MAX_AGE_MS=55*60_000L, RETRY_MS=30_000L;
    private static final String TEST_BANNER = "ca-app-pub-3940256099942544/9214589741";
    private static final String TEST_NATIVE = "ca-app-pub-3940256099942544/2247696110";
    private static final String POLICY = "https://policies.google.com/technologies/ads";
    private static final String SLOT = "billnexa-ad-slot";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final WeakHashMap<Activity,Session> sessions = new WeakHashMap<>();
    private static boolean sdkStarting, sdkReady;
    private static String lastStatus = "Not requested in this session";
    private static final class Session {
        boolean consentChecked, consentWorking, paused, showing, loadingInterstitial, loadingRewarded;
        int generation, homeReturns, interstitials;
        final long started=SystemClock.elapsedRealtime();
        long lastFullscreen=-FULLSCREEN_GAP_MS, interstitialAt, rewardedAt, retryInterstitial, retryRewarded;
        InterstitialAd interstitial;
        RewardedAd rewarded;
        final ArrayList<Runnable> waiting = new ArrayList<>();
        final ArrayList<Runnable> sdkWaiting = new ArrayList<>();
        final HashSet<AdView> banners = new HashSet<>();
        final HashSet<NativeAd> nativeAds = new HashSet<>();
        final HashSet<View> adSlots = new HashSet<>();
    }
    private static Session session(Activity a) {
        Session s = sessions.get(a);
        if (s == null) { s = new Session(); sessions.put(a,s); }
        return s;
    }
    private static SharedPreferences prefs(Context c) {
        // Do not transfer the previous provider's opt-in to Google.
        return c.getSharedPreferences("billnexa_admob_preferences", Context.MODE_PRIVATE);
    }
    static boolean allowed(Context c) { return prefs(c).getBoolean("allowed",false); }
    private static void set(Activity a, boolean allow) {
        prefs(a).edit().putBoolean("allowed",allow).apply();
        status(allow ? "Waiting for privacy check" : "Disabled by preference");
        Session s=session(a);
        if (!allow) clearAds(s);
        else s.consentChecked=false;
    }
    private static void clearAds(Session s) {
        s.waiting.clear();
        s.sdkWaiting.clear();
        s.generation++;
        s.interstitial=null;s.rewarded=null;
        s.loadingInterstitial=false;s.loadingRewarded=false;
        // Detach first: slot listeners own their registered resources.
        for (View slot : new ArrayList<>(s.adSlots)) {
            if (slot.getParent() instanceof android.view.ViewGroup)
                ((android.view.ViewGroup) slot.getParent()).removeView(slot);
        }
        s.adSlots.clear();
        for (AdView banner : new ArrayList<>(s.banners))
            if(s.banners.remove(banner)) banner.destroy();
        for (NativeAd ad : new ArrayList<>(s.nativeAds))
            if(s.nativeAds.remove(ad)) ad.destroy();
    }
    static String status(Context c) { return allowed(c) ? (BuildConfig.DEBUG ? "Test mode · " : "Live mode · ")+lastStatus : "Disabled by preference"; }
    private static void status(String v) { lastStatus=v; android.util.Log.d("BillNexaAds",v); }
    static boolean eligible(String screen) {
        return java.util.Arrays.asList("home","invoices","customers","products","productstudio","inventory","reports","quotes","ledger").contains(screen);
    }
    private static int dp(Context c,float n) { return Math.round(c.getResources().getDisplayMetrics().density*n); }
    private static boolean alive(Activity a) { return !a.isFinishing() && !a.isDestroyed(); }
    private static ConsentInformation consent(Activity a) { return UserMessagingPlatform.getConsentInformation(a); }
    private static boolean canRequest(Activity a) { return alive(a) && allowed(a) && consent(a).canRequestAds(); }
    static boolean adBreak(Context c){return prefs(c).getLong("ad_break_until",0)>System.currentTimeMillis();}
    static String adBreakStatus(Context c){
        long remaining=prefs(c).getLong("ad_break_until",0)-System.currentTimeMillis();
        return remaining>0?"Ad break active · "+((remaining+59_999L)/60_000L)+" min left":"Watch one optional ad for 30 minutes without automatic ads.";
    }
    private static boolean automaticAds(Activity a){return canRequest(a)&&!adBreak(a);}
    private static boolean foreground(Activity a,Session s){
        return sessions.get(a)==s && alive(a) && !s.paused && a.hasWindowFocus();
    }
    private static boolean privacyOptionsRequired(Activity a) {
        return consent(a).getPrivacyOptionsRequirementStatus() == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }
    static void preferences(Activity a,Runnable refresh) {
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle("Advertising preferences")
            .setMessage("All BillNexa features are free, with or without advertising. Google AdMob provides optional banner, native, interstitial and opt-in rewarded ads. Google may process device and advertising identifiers, IP address, diagnostics and ad interactions. No bills, customer records or signatures are sent to the ad SDK. Billing works offline and without ads. Google may request additional privacy choices. Disable ads at any time here.")
            .setNegativeButton("Disable ads",(d,w)->{set(a,false);refresh.run();})
            .setPositiveButton("Enable ads",(d,w)->{set(a,true);refresh.run();});
        if (privacyOptionsRequired(a)) {
            b.setNeutralButton("Privacy options",(d,w)->{
                UserMessagingPlatform.showPrivacyOptionsForm(a,error->{
                    if(!alive(a))return;
                    if(error!=null)status("Privacy options unavailable");
                    Session current=sessions.get(a);
                    if(current!=null)clearAds(current);
                    refresh.run();
                });
            });
        } else {
            b.setNeutralButton("Google ad privacy",(d,w)->{
                try { a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(POLICY))); }
                catch(RuntimeException ignored){}
            });
        }
        b.show();
    }
    private static void consentFinished(Activity a, Session s, boolean success) {
        if(sessions.get(a)!=s)return;
        s.consentWorking=false;
        s.consentChecked=success;
        ArrayList<Runnable> tasks=new ArrayList<>(s.waiting);
        s.waiting.clear();
        if(!success || !canRequest(a)){ status("Ads paused: privacy choice or network unavailable"); return; }
        for(Runnable task:tasks)task.run();
    }
    private static void withConsent(Activity a,Runnable task) {
        if(!alive(a)||!allowed(a))return;
        Session s=session(a);
        if(s.consentChecked) { if(canRequest(a))task.run(); return; }
        s.waiting.add(task);
        if(s.consentWorking)return;
        s.consentWorking=true;
        try {
            consent(a).requestConsentInfoUpdate(a,new ConsentRequestParameters.Builder().build(),()->{
                if(sessions.get(a)!=s||!alive(a)||!allowed(a)){consentFinished(a,s,false);return;}
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(a,error->consentFinished(a,s,error==null));
            },error->consentFinished(a,s,false));
        }catch(RuntimeException e){consentFinished(a,s,false);}
    }
    private static void withSdk(Activity a,Runnable task) {
        if(!canRequest(a))return;
        if(sdkReady){task.run();return;}
        session(a).sdkWaiting.add(task);
        if(sdkStarting)return;
        sdkStarting=true;
        Context context=a.getApplicationContext();
        new Thread(()->{
            try {
                MobileAds.initialize(context,initializationStatus->MAIN.post(()->finishSdk(true)));
            } catch(RuntimeException|LinkageError e){ MAIN.post(()->finishSdk(false)); }
        },"BillNexa-admob-init").start();
    }
    private static void finishSdk(boolean success){
        sdkReady=success;sdkStarting=false;
        for(Session s:new ArrayList<>(sessions.values())) {
            ArrayList<Runnable> tasks=new ArrayList<>(s.sdkWaiting);s.sdkWaiting.clear();
            if(success)for(Runnable task:tasks)task.run();
        }
        if(!success)status("Ad SDK unavailable");
    }
    static void pause(Activity a){Session s=sessions.get(a);if(s!=null){s.paused=true;for(AdView banner:new ArrayList<>(s.banners))banner.pause();}}
    static void resume(Activity a){Session s=sessions.get(a);if(s!=null){s.paused=false;if(canRequest(a))for(AdView banner:new ArrayList<>(s.banners))banner.resume();}}
    static void destroy(Activity a){Session s=sessions.remove(a);if(s!=null)clearAds(s);}

    // Preload only after UMP and SDK initialization. Never display from a load callback.
    private static void preloadInterstitial(Activity a,Session s){
        long now=SystemClock.elapsedRealtime();
        if(!automaticAds(a)||s.paused||s.showing||s.interstitials>=3)return;
        if(s.interstitial!=null && now-s.interstitialAt>=MAX_AGE_MS)s.interstitial=null;
        if(s.interstitial!=null||s.loadingInterstitial||now<s.retryInterstitial)return;
        s.loadingInterstitial=true;int generation=s.generation;
        try{
            InterstitialAd.load(a,BuildConfig.DEBUG?TEST_INTERSTITIAL:INTERSTITIAL,
                new AdRequest.Builder().build(),new InterstitialAdLoadCallback(){
                @Override public void onAdLoaded(InterstitialAd ad){
                    if(sessions.get(a)!=s||s.generation!=generation)return;
                    s.loadingInterstitial=false;
                    if(automaticAds(a)){s.interstitial=ad;s.interstitialAt=SystemClock.elapsedRealtime();}
                }
                @Override public void onAdFailedToLoad(LoadAdError error){
                    if(sessions.get(a)!=s||s.generation!=generation)return;
                    s.loadingInterstitial=false;s.retryInterstitial=SystemClock.elapsedRealtime()+RETRY_MS;
                }
            });
        }catch(RuntimeException|LinkageError e){s.loadingInterstitial=false;s.retryInterstitial=now+RETRY_MS;}
    }
    // Called ONLY by explicit navigation from a browsing screen to the Home tab.
    static void returnHome(Activity a,String from,Runnable next){
        Session s=sessions.get(a);
        if(s==null||!eligible(from)||"home".equals(from)||!automaticAds(a)||!foreground(a,s)){
            next.run();return;
        }
        if(s.showing)return;
        s.homeReturns++;
        long now=SystemClock.elapsedRealtime();
        if(s.interstitial!=null && now-s.interstitialAt>=MAX_AGE_MS)s.interstitial=null;
        if(s.homeReturns<3||now-s.started<MIN_SESSION_MS||now-s.lastFullscreen<FULLSCREEN_GAP_MS||
            s.interstitials>=3||s.interstitial==null){
            next.run();preloadInterstitial(a,s);return;
        }
        InterstitialAd ad=s.interstitial;s.interstitial=null;s.showing=true;
        s.homeReturns=0;s.lastFullscreen=now;s.interstitials++;
        final boolean[] completed={false};
        Runnable finish=()->{
            if(completed[0])return;completed[0]=true;
            s.showing=false;
            if(sessions.get(a)==s&&alive(a))next.run();
        };
        try{
            ad.setFullScreenContentCallback(new FullScreenContentCallback(){
                @Override public void onAdDismissedFullScreenContent(){finish.run();}
                @Override public void onAdFailedToShowFullScreenContent(AdError error){finish.run();}
            });
            ad.show(a);
        }catch(RuntimeException|LinkageError e){finish.run();}
    }
    private static void toast(Activity a,String message){
        if(alive(a))Toast.makeText(a,message,Toast.LENGTH_LONG).show();
    }
    static void rewardedChoice(Activity a){
        if(!allowed(a)){toast(a,"Enable optional ads in Advertising preferences first, if you wish.");return;}
        if(adBreak(a)){toast(a,adBreakStatus(a));return;}
        Session s=session(a);
        if(s.showing||!foreground(a,s))return;
        long now=SystemClock.elapsedRealtime();
        if(s.rewarded!=null&&now-s.rewardedAt>=MAX_AGE_MS)s.rewarded=null;
        if(s.rewarded!=null&&s.consentChecked&&canRequest(a)){
            RewardedAd ad=s.rewarded;s.rewarded=null;s.showing=true;s.lastFullscreen=now;
            final boolean[] earned={false};
            try{
                ad.setFullScreenContentCallback(new FullScreenContentCallback(){
                    @Override public void onAdDismissedFullScreenContent(){s.showing=false;}
                    @Override public void onAdFailedToShowFullScreenContent(AdError error){s.showing=false;toast(a,"Video unavailable. All features remain free.");}
                });
                ad.show(a,reward->{
                    if(earned[0])return;earned[0]=true;
                    prefs(a.getApplicationContext()).edit().putLong("ad_break_until",System.currentTimeMillis()+AD_BREAK_MS).apply();
                    Session active=sessions.get(a);if(active!=null)clearAds(active);
                    toast(a,"30-minute ad break activated.");
                });
            }catch(RuntimeException|LinkageError e){s.showing=false;toast(a,"Video unavailable. All features remain free.");}
            return;
        }
        if(s.loadingRewarded){toast(a,"Video is loading. Tap again when ready.");return;}
        if(now<s.retryRewarded){toast(a,"Video currently unavailable. Try later.");return;}
        toast(a,"Preparing optional video. Tap again when ready.");
        withConsent(a,()->withSdk(a,()->{
            if(sessions.get(a)!=s||!canRequest(a)||adBreak(a)||s.loadingRewarded||s.rewarded!=null)return;
            s.loadingRewarded=true;int generation=s.generation;
            try{
                RewardedAd.load(a,BuildConfig.DEBUG?TEST_REWARDED:REWARDED,
                    new AdRequest.Builder().build(),new RewardedAdLoadCallback(){
                    @Override public void onAdLoaded(RewardedAd ad){
                        if(sessions.get(a)!=s||s.generation!=generation)return;
                        s.loadingRewarded=false;
                        if(canRequest(a)&&!adBreak(a)){s.rewarded=ad;s.rewardedAt=SystemClock.elapsedRealtime();if(foreground(a,s))toast(a,"Video ready. Tap the reward button again to watch.");}
                    }
                    @Override public void onAdFailedToLoad(LoadAdError error){
                        if(sessions.get(a)!=s||s.generation!=generation)return;
                        s.loadingRewarded=false;s.retryRewarded=SystemClock.elapsedRealtime()+RETRY_MS;
                        if(foreground(a,s))toast(a,"Video unavailable. All features remain free.");
                    }
                });
            }catch(RuntimeException|LinkageError e){s.loadingRewarded=false;s.retryRewarded=SystemClock.elapsedRealtime()+RETRY_MS;}
        }));
    }

    static void attach(Activity a,LinearLayout parent,String screen){
        if(!eligible(screen)||parent.findViewWithTag(SLOT)!=null)return;
        if(!allowed(a)){
            if(!"home".equals(screen)||prefs(a).contains("allowed"))return;
            TextView choice=label(a,"BillNexa is free · Choose ad preferences",13,0xff53627a,false);
            choice.setTag(SLOT);choice.setGravity(Gravity.CENTER);choice.setMinHeight(dp(a,48));
            choice.setFocusable(true);choice.setOnClickListener(v->preferences(a,()->{parent.removeView(choice);attach(a,parent,screen);}));
            parent.addView(choice,0,new LinearLayout.LayoutParams(-1,-2));return;
        }
        if(adBreak(a))return;
        parent.post(()->{
            if(adBreak(a)||!parent.isAttachedToWindow()||!parent.isShown()||!alive(a)||!allowed(a)||parent.findViewWithTag(SLOT)!=null)return;
            int width=(int)((parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight())/a.getResources().getDisplayMetrics().density);
            if(width<250){status("Screen too narrow for ads");return;}
            LinearLayout slot=new LinearLayout(a);slot.setTag(SLOT);slot.setOrientation(LinearLayout.VERTICAL);slot.setGravity(Gravity.CENTER_HORIZONTAL);
            slot.setPadding(0,dp(a,20),0,dp(a,20));slot.setVisibility(View.GONE);
            parent.addView(slot,new LinearLayout.LayoutParams(-1,-2));
            Session current=session(a);
            current.adSlots.add(slot);
            slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){}
                public void onViewDetachedFromWindow(View v){current.adSlots.remove(slot);}
            });
            withConsent(a,()->withSdk(a,()->{
                if(!slot.isAttachedToWindow()||!automaticAds(a))return;
                preloadInterstitial(a,current);
                try {
                    if("products".equals(screen))loadNative(a,slot);else loadBanner(a,slot,width);
                }catch(RuntimeException|LinkageError e){slot.setVisibility(View.GONE);status("Ad unavailable");}
            }));
        });
    }
    private static TextView label(Activity a,String text,int sp,int color,boolean bold){
        TextView t=new TextView(a);t.setText(text);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private static void add(LinearLayout col,View v){col.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private static void loadBanner(Activity a,LinearLayout slot,int width){
        TextView attribution=label(a,BuildConfig.DEBUG?"Advertisement · Test":"Advertisement",11,0xff53627a,false);
        attribution.setGravity(Gravity.CENTER);attribution.setPadding(0,0,0,dp(a,8));add(slot,attribution);
        AdView banner=new AdView(a);
        banner.setAdSize(AdSize.getInlineAdaptiveBannerAdSize(width,100));
        banner.setAdUnitId(BuildConfig.DEBUG?TEST_BANNER:BANNER);
        Session s=session(a);s.banners.add(banner);
        slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){if(s.banners.remove(banner))banner.destroy();}
        });
        banner.setAdListener(new AdListener(){
            @Override public void onAdLoaded(){if(s.banners.contains(banner)&&slot.isAttachedToWindow()&&automaticAds(a)){slot.setVisibility(View.VISIBLE);status("Banner received");if(s.paused)banner.pause();}}
            @Override public void onAdFailedToLoad(LoadAdError error){slot.setVisibility(View.GONE);status("Banner unavailable: "+error.getCode());}
            @Override public void onAdImpression(){status("Banner impression reported");}
        });
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.gravity=Gravity.CENTER_HORIZONTAL;
        slot.addView(banner,bp);status("Requesting banner");banner.loadAd(new AdRequest.Builder().build());
    }
    private static GradientDrawable surface(Activity a,int fill,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(a,14));
        if(border!=0)d.setStroke(dp(a,1),border);return d;
    }
    private static void asset(LinearLayout col,TextView view,String value){
        view.setText(value==null?"":value);view.setVisibility(value==null||value.isEmpty()?View.GONE:View.VISIBLE);
        view.setPadding(0,dp((Activity)col.getContext(),3),0,dp((Activity)col.getContext(),3));add(col,view);
    }
    private static void loadNative(Activity a,LinearLayout slot){
        status("Requesting native ad");
        final NativeAd[] held={null};
        final NativeAdView[] rendered={null};
        Session current=session(a);
        slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){
                if(rendered[0]!=null){rendered[0].destroy();rendered[0]=null;}
                if(held[0]!=null){if(current.nativeAds.remove(held[0]))held[0].destroy();held[0]=null;}
            }
        });
        new AdLoader.Builder(a,BuildConfig.DEBUG?TEST_NATIVE:NATIVE)
            .forNativeAd(ad->{
                if(!slot.isAttachedToWindow()||!automaticAds(a)){ad.destroy();return;}
                held[0]=ad;current.nativeAds.add(ad);
                try{
                    NativeAdView view=new NativeAdView(a);rendered[0]=view;
                    LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(a,14),dp(a,10),dp(a,14),dp(a,14));
                    card.setBackground(surface(a,Color.WHITE,0xffdfe5ee));view.addView(card,new FrameLayout.LayoutParams(-1,-2));
                    FrameLayout top=new FrameLayout(a); add(card,top);
                    TextView attribution=label(a,BuildConfig.DEBUG?"Ad · Test":"Ad",12,0xff53627a,true);
                    attribution.setPadding(dp(a,5),dp(a,3),dp(a,5),dp(a,3));attribution.setBackground(surface(a,0xffeef1f6,0xffdfe5ee));
                    top.addView(attribution,new FrameLayout.LayoutParams(-2,-2,Gravity.START|Gravity.CENTER_VERTICAL));
                    AdChoicesView choices=new AdChoicesView(a);top.addView(choices,new FrameLayout.LayoutParams(dp(a,32),dp(a,32),Gravity.END|Gravity.TOP));view.setAdChoicesView(choices);
                    MediaView media=new MediaView(a);card.addView(media,new LinearLayout.LayoutParams(-1,dp(a,170)));view.setMediaView(media);
                    if(ad.getMediaContent()!=null)media.setMediaContent(ad.getMediaContent());else media.setVisibility(View.GONE);
                    LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);add(card,row);
                    ImageView icon=new ImageView(a);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);row.addView(icon,new LinearLayout.LayoutParams(dp(a,48),dp(a,48)));view.setIconView(icon);
                    if(ad.getIcon()!=null)icon.setImageDrawable(ad.getIcon().getDrawable());else icon.setVisibility(View.GONE);
                    LinearLayout copy=new LinearLayout(a);copy.setOrientation(LinearLayout.VERTICAL);copy.setPadding(dp(a,8),0,0,0);row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
                    TextView headline=label(a,"",17,0xff10223e,true);asset(copy,headline,ad.getHeadline());view.setHeadlineView(headline);
                    TextView advertiser=label(a,"",12,0xff53627a,false);asset(copy,advertiser,ad.getAdvertiser());view.setAdvertiserView(advertiser);
                    TextView body=label(a,"",14,0xff10223e,false);asset(card,body,ad.getBody());view.setBodyView(body);
                    TextView store=label(a,"",12,0xff53627a,false);asset(card,store,ad.getStore());view.setStoreView(store);
                    TextView price=label(a,"",12,0xff53627a,false);asset(card,price,ad.getPrice());view.setPriceView(price);
                    TextView rating=label(a,"",12,0xff53627a,false);asset(card,rating,ad.getStarRating()==null?null:String.valueOf(ad.getStarRating())+" / 5");view.setStarRatingView(rating);
                    TextView cta=label(a,"",14,Color.WHITE,true);asset(card,cta,ad.getCallToAction());cta.setGravity(Gravity.CENTER);cta.setMinHeight(dp(a,48));cta.setBackground(surface(a,0xff17365c,0));view.setCallToActionView(cta);
                    view.setNativeAd(ad);add(slot,view);slot.setVisibility(View.VISIBLE);status("Native ad received");
                }catch(RuntimeException e){if(rendered[0]!=null)rendered[0].destroy();rendered[0]=null;if(current.nativeAds.remove(ad))ad.destroy();held[0]=null;slot.setVisibility(View.GONE);status("Native ad unavailable");}
            })
            .withAdListener(new AdListener(){
                @Override public void onAdFailedToLoad(LoadAdError e){slot.setVisibility(View.GONE);status("Native ad unavailable: "+e.getCode());}
                @Override public void onAdImpression(){status("Native ad impression reported");}
            }).build().loadAd(new AdRequest.Builder().build());
    }
}
