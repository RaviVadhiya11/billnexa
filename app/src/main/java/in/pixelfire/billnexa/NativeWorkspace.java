package in.pixelfire.billnexa;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import org.json.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

/** Native Android workspace. All data is supplied by the native local store. */
final class NativeWorkspace extends LinearLayout {
    interface Actions { void run(String command); }
    private static final int NAVY=0xff07162e, GOLD=0xfff5c65e, INK=0xff10223e, MUTED=0xff53627a, BG=0xfff2f6f8, WHITE=Color.WHITE, BORDER=0xffdfe5ee;
    private final Activity activity;
    private final Actions actions;
    private LinearLayout body,bar,results,filters;
    private JSONObject data=new JSONObject();
    private String screen="",query="",filter="all",sort="recent";
    private int limit=40;
    NativeWorkspace(Activity a,Actions callback){
        super(a);activity=a;actions=callback;setOrientation(VERTICAL);setBackgroundColor(BG);setFocusableInTouchMode(true);
    }
    boolean supports(String s){return "home".equals(s)||"invoices".equals(s)||"ledger".equals(s)||"settings".equals(s);}
    void keyboardVisible(boolean visible){if(bar!=null)bar.setVisibility(visible?View.GONE:View.VISIBLE);}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private void surface(View v,int color,int radius,int stroke){v.setBackground(shape(color,radius,stroke));}
    private void clickable(View v,int color,int radius,Runnable click){PremiumUi.action(v,color,radius);v.setOnClickListener(w->click.run());v.setFocusable(true);}
    private LinearLayout col(){LinearLayout l=new LinearLayout(activity);l.setOrientation(VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(activity);l.setOrientation(HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String value,int sp,int color,boolean bold){TextView t=new TextView(activity);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private void add(LinearLayout p,View v){p.addView(v,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));}
    private void weight(LinearLayout p,View v){p.addView(v,new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));}
    private void gap(LinearLayout p,int n){View v=new View(activity);if(p.getOrientation()==HORIZONTAL)p.addView(v,new LayoutParams(dp(n),1));else p.addView(v,new LayoutParams(1,dp(n)));}
    private void pad(View v,int n){v.setPadding(dp(n),dp(n),dp(n),dp(n));}
    private void route(String s){actions.run("go("+JSONObject.quote(s)+")");}
    private void openBill(String id){actions.run("openInvoice("+JSONObject.quote(id)+")");}
    private TextView button(String label,boolean primary,Runnable action){
        TextView t=text(label,14,primary?NAVY:INK,true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));t.setPadding(dp(8),dp(10),dp(8),dp(10));clickable(t,primary?GOLD:0xffe6edf6,13,action);return t;
    }
    private LinearLayout card(LinearLayout parent){LinearLayout c=col();pad(c,15);StudioDesign.card(c);add(parent,c);gap(parent,12);return c;}
    private void heading(LinearLayout parent,String title,String sub){add(parent,text(title,25,INK,true));if(!sub.isEmpty()){gap(parent,4);add(parent,text(sub,13,MUTED,false));}gap(parent,14);}
    private void section(LinearLayout parent,String title){add(parent,text(title,18,INK,true));gap(parent,10);}
    private JSONArray rows(){JSONArray a=data.optJSONArray("rows");return a==null?new JSONArray():a;}
    private ArrayList<JSONObject> records(){ArrayList<JSONObject> list=new ArrayList<>();JSONArray a=rows();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)list.add(o);}return list;}
    private void pair(LinearLayout p,String l1,boolean primary,Runnable a,String l2,Runnable b){LinearLayout r=row();weight(r,button(l1,primary,a));gap(r,8);weight(r,button(l2,false,b));add(p,r);gap(p,8);}
    private void metric(LinearLayout parent,String label,String amount,int color){
        LinearLayout c=col();pad(c,12);surface(c,color,14,0);add(c,text(label,12,MUTED,true));gap(c,6);add(c,text(amount,20,INK,true));weight(parent,c);
    }
    private void metrics(String fourth){
        LinearLayout first=row();metric(first,"Total sales",data.optString("sales"),0xffe2ecfb);gap(first,8);metric(first,"Received",data.optString("paid"),0xffddf5e9);add(body,first);gap(body,8);
        LinearLayout second=row();metric(second,"Outstanding",data.optString("due"),0xffffede4);gap(second,8);metric(second,fourth,"home".equals(screen)?data.optString("count","0"):String.valueOf(rows().length()),0xfffff3d7);add(body,second);gap(body,14);
    }
    // Compact action toolbar: all controls remain accessible without large secondary rows.
    private void compactHeader(){
        LinearLayout shell=col();
        GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff07162e,0xff122947,0xff091a32});shell.setBackground(gradient);
        LinearLayout header=row();header.setPadding(dp(10),dp(8),dp(8),dp(8));header.setMinimumHeight(dp(64));
        int width=getResources().getConfiguration().screenWidthDp;
        ImageView logo=new ImageView(activity);logo.setImageResource(R.drawable.billnexa_logo);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if(width>=390){header.addView(logo,new LayoutParams(dp(32),dp(32)));gap(header,5);}
        LinearLayout brand=col();TextView name=text("BILLNEXA",width>=400?18:15,GOLD,true);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(android.os.Build.VERSION.SDK_INT>=26)name.setAutoSizeTextTypeUniformWithConfiguration(10,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        add(brand,name);TextView sub=text("BUSINESS BILLING",8,0xffc5d4ea,true);sub.setSingleLine(true);sub.setEllipsize(android.text.TextUtils.TruncateAt.END);add(brand,sub);weight(header,brand);gap(header,3);
        boolean signed=data.optBoolean("signedIn");
        String currency=data.optString("currency","INR");
        header.addView(topAction("account",signed?"Account":"Sign in",signed?"My Cloud Account":"Login or sign up",false,()->actions.run("cloudPopup()")),new LayoutParams(dp(48),dp(52)));gap(header,3);
        header.addView(topAction("currency",currency,"Currency settings, "+currency,false,()->actions.run("currencySettings()")),new LayoutParams(dp(48),dp(52)));gap(header,3);

        header.addView(topAction("new","New bill","Create new bill",false,()->actions.run("newInvoice()")),new LayoutParams(dp(48),dp(52)));
        add(shell,header);
        View accent=new View(activity);GradientDrawable goldLine=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff9e6d22,0xfff5c65e,0xffffe8a3,0xffb78431});accent.setBackground(goldLine);shell.addView(accent,new LayoutParams(-1,dp(2)));add(this,shell);
    }
    private LinearLayout topAction(String icon,String label,String description,boolean premium,Runnable action){
        LinearLayout chip=col();chip.setGravity(Gravity.CENTER);chip.setPadding(dp(1),dp(4),dp(1),dp(4));chip.setMinimumHeight(dp(48));
        GradientDrawable tile=new GradientDrawable(GradientDrawable.Orientation.TL_BR,premium?new int[]{0xff5a3d19,0xff29304a}:new int[]{0xff233c5c,0xff12253e});tile.setCornerRadius(dp(12));tile.setStroke(dp(1),premium?GOLD:0xff405675);
        chip.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),tile,null));chip.setContentDescription(description);chip.setFocusable(true);chip.setClickable(true);chip.setOnClickListener(v->action.run());
        ToolbarGlyph glyph=new ToolbarGlyph(activity,icon,premium?GOLD:0xffe0ebfa);chip.addView(glyph,new LayoutParams(dp(23),dp(23)));
        TextView caption=text(label,10,premium?GOLD:0xffe0ebfa,true);caption.setGravity(Gravity.CENTER);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);add(chip,caption);
        return chip;
    }
    private static final class ToolbarGlyph extends View{
        final String kind;final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ToolbarGlyph(Activity a,String type,int color){super(a);kind=type;paint.setColor(color);paint.setStrokeWidth(1.8f);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            super.onDraw(canvas);float size=Math.min(getWidth(),getHeight());canvas.save();canvas.translate((getWidth()-size)/2f,(getHeight()-size)/2f);canvas.scale(size/24f,size/24f);paint.setStyle(android.graphics.Paint.Style.STROKE);
            if("account".equals(kind)){canvas.drawCircle(12,7,3.7f,paint);canvas.drawRoundRect(4,13,20,22,4,4,paint);}
            else if("currency".equals(kind)){canvas.drawCircle(12,12,9,paint);canvas.drawOval(8,3,16,21,paint);canvas.drawLine(3,12,21,12,paint);}
            else if("premium".equals(kind)){android.graphics.Path crown=new android.graphics.Path();crown.moveTo(3,6);crown.lineTo(8,11);crown.lineTo(12,3);crown.lineTo(16,11);crown.lineTo(21,6);crown.lineTo(19,18);crown.lineTo(5,18);crown.close();paint.setStyle(android.graphics.Paint.Style.FILL);canvas.drawPath(crown,paint);canvas.drawRoundRect(5,20,19,22,1,1,paint);}
            else{canvas.drawRoundRect(5,3,19,21,3,3,paint);canvas.drawLine(8,12,16,12,paint);canvas.drawLine(12,8,12,16,paint);}
            canvas.restore();
        }
    }
    void show(JSONObject snapshot){
        data=snapshot;String next=snapshot.optString("screen");
        if(!next.equals(screen)){query="";filter="all";sort="recent";limit=40;}
        if(pendingOnly&&"invoices".equals(next)){filter="Due";pendingOnly=false;}
        screen=next;results=null;removeAllViews();
        compactHeader();
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(true);scroll.setClipToPadding(false);body=col();pad(body,14);scroll.addView(body,new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));addView(scroll,new LayoutParams(LayoutParams.MATCH_PARENT,0,1));
        if("home".equals(screen))home();else if("invoices".equals(screen))history();else if("ledger".equals(screen))ledger();else settings();
        TextView credit=text("Development by Ravi Vadhiya",11,MUTED,false);credit.setGravity(Gravity.CENTER);credit.setMinHeight(dp(48));credit.setContentDescription("Development by Ravi Vadhiya, open Instagram profile");credit.setOnClickListener(v->actions.run("openDeveloperProfile()"));add(body,credit);
        AdBanner.attach(activity,body,screen);
        bar=StudioDesign.nav(activity,screen,this::route);add(this,bar);
    }
    private LinearLayout toolTile(String icon,String title,String detail,int tint,Runnable action){
        LinearLayout tile=col();pad(tile,12);StudioDesign.card(tile);tile.setMinimumHeight(dp(98));tile.setGravity(Gravity.TOP);tile.setFocusable(true);tile.setContentDescription(title+", "+detail);tile.setOnClickListener(v->action.run());
        tile.setForeground(new RippleDrawable(ColorStateList.valueOf(0x2207162e),null,shape(WHITE,18,0)));
        LinearLayout top=row();StudioDesign.Icon symbol=new StudioDesign.Icon(activity,icon,tint);symbol.setBackground(shape((tint&0x00ffffff)|0x14000000,10,0));symbol.setPadding(dp(5),dp(5),dp(5),dp(5));top.addView(symbol,new LayoutParams(dp(32),dp(32)));View space=new View(activity);top.addView(space,new LayoutParams(0,1,1));top.addView(new StudioDesign.Icon(activity,"arrow",MUTED),new LayoutParams(dp(16),dp(16)));add(tile,top);gap(tile,7);add(tile,text(title,14,INK,true));add(tile,text(detail,11,MUTED,false));return tile;
    }
    private void toolPair(LinearLayout p,LinearLayout a,LinearLayout b){if(narrow()){add(p,a);gap(p,8);add(p,b);gap(p,8);return;}LinearLayout r=row();r.setGravity(Gravity.TOP);weight(r,a);gap(r,8);weight(r,b);add(p,r);gap(p,8);}
    boolean pendingOnly;
    private boolean narrow(){
        android.content.res.Configuration c=getResources().getConfiguration();
        return c.screenWidthDp / Math.max(1f,c.fontScale)<345;
    }
    private void weekly(LinearLayout hero){
        JSONArray days=data.optJSONArray("week");
        if(days==null||days.length()!=7)return;
        double peak=0;
        for(int i=0;i<7;i++)peak=Math.max(peak,days.optJSONObject(i).optDouble("value",0));
        if(peak<=0){
            add(hero,text("Your 7-day chart will appear here after a sale.",13,0xffc6dbeb,false));
            return;
        }
        LinearLayout chart=row();
        TextView detail=text("Last 7 days   ·   "+data.optString("weekTotal"),13,0xffd6f5ee,true);
        detail.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        for(int i=0;i<7;i++){
            JSONObject day=days.optJSONObject(i);
            int height=Math.max(3,(int)Math.round(54*day.optDouble("value",0)/peak));
            LinearLayout barCell=col();barCell.setGravity(Gravity.CENTER_HORIZONTAL);
            gap(barCell,56-height);
            View column=new View(activity);
            surface(column,height==3?0xff506881:i==6?GOLD:0xff65dfc5,5,0);
            barCell.addView(column,new LayoutParams(dp(16),dp(height)));
            gap(barCell,4);
            TextView label=text(day.optString("day"),11,0xffe7f3fc,false);
            label.setGravity(Gravity.CENTER);
            add(barCell,label);
            String description=day.optString("date")+"   ·   "+day.optString("amount");
            barCell.setContentDescription(description);
            barCell.setFocusable(true);
            barCell.setOnClickListener(v->detail.setText(description));
            weight(chart,barCell);
        }
        add(hero,detail);gap(hero,6);add(hero,chart);
    }
    private void home(){
        String business=data.optString("business").trim();
        String code=data.optString("currency","INR");
        LinearLayout hero=col();pad(hero,18);
        hero.setBackground(StudioDesign.gradient(activity,24,0xff091a34,0xff123956,0xff105251));
        LinearLayout heading=row();
        weight(heading,text(business.isEmpty()?"Sales overview":business,18,WHITE,true));
        TextView tag=text(code,12,0xffb1f5e6,true);
        tag.setPadding(dp(10),dp(6),dp(10),dp(6));surface(tag,0x263ddaba,10,0);
        heading.addView(tag);add(hero,heading);gap(hero,14);
        add(hero,text("TODAY   /   "+data.optInt("todayCount")+(data.optInt("todayCount")==1?" BILL":" BILLS"),11,GOLD,true));
        add(hero,text(data.optString("todaySales"),narrow()?24:30,WHITE,true));
        gap(hero,10);weekly(hero);gap(hero,16);
        add(hero,button("+  Create invoice",true,()->actions.run("newInvoice()")));
        add(body,hero);gap(body,16);
        LinearLayout summary=card(body);
        add(summary,text("All-time sales  ·  "+code,12,MUTED,true));
        add(summary,text(data.optString("sales"),23,INK,true));gap(summary,12);
        LinearLayout amounts=narrow()?col():row();
        if(narrow()){
            add(amounts,text("Received  "+data.optString("paid"),15,0xff08784f,true));gap(amounts,6);
            add(amounts,text("Outstanding  "+data.optString("due"),15,0xff994112,true));
        }else{
            metric(amounts,"Received",data.optString("paid"),0xffe0f7ef);gap(amounts,8);
            metric(amounts,"Outstanding",data.optString("due"),0xfffff1dd);
        }
        add(summary,amounts);gap(summary,10);
        int pending=data.optInt("unpaidCount");
        if(pending>0)add(summary,button("Review "+pending+" outstanding "+(pending==1?"bill":"bills")+"  ›",false,()->actions.run("pendingBills")));
        else add(summary,text(data.optInt("count")==0?"No invoices yet in "+code:"All invoices paid in "+code,13,0xff087057,true));
        LinearLayout shortcuts=row();
        weight(shortcuts,button("Bill history",false,()->route("invoices")));gap(shortcuts,8);
        weight(shortcuts,button("Quotations",false,()->route("quotes")));add(body,shortcuts);gap(body,16);
section(body,"Quick tools");
        toolPair(body,toolTile("plus","Product Bill Studio","Create from catalogue",0xff24579a,()->route("productstudio")),toolTile("chart","Sales reports","Track performance",0xff08784f,()->route("reports")));
        toolPair(body,toolTile("people","Customers","Contacts and billing",0xff24579a,()->route("customers")),toolTile("box","Inventory","Stock and products",0xff8c621b,()->route("inventory")));
        toolPair(body,toolTile("template","Templates","All 30 designs",0xff7348a8,()->route("templates")),toolTile("cloud","Google Drive","Manage backup",0xff24579a,()->route("drivesettings")));
        LinearLayout recent=card(body);section(recent,"Recent bills");ArrayList<JSONObject> list=records();if(list.isEmpty()){add(recent,text("No bills yet",16,INK,true));add(recent,text("Create your first invoice to start tracking sales.",13,MUTED,false));}for(JSONObject o:list)billRow(recent,o);gap(recent,8);add(recent,button("View all bills",false,()->route("invoices")));
        section(body,"Business management");LinearLayout quick=card(body);
        pair(quick,"Sales reports",false,()->route("reports"),"Customer ledger",()->route("ledger"));
        pair(quick,"Products & services",false,()->route("products"),"Business profile",()->route("profile"));
        pair(quick,"Backup & restore",false,()->route("backupsettings"),"Cloud account",()->route("cloudaccount"));
        
    }
    private void billRow(LinearLayout p,JSONObject o){
        LinearLayout r=row();pad(r,12);surface(r,0xfff7f9fc,12,BORDER);LinearLayout left=col();add(left,text(o.optString("number"),15,INK,true));gap(left,4);add(left,text(o.optString("customer"),14,INK,false));add(left,text(o.optString("date"),12,MUTED,false));String status=o.optString("status");TextView state=text(status,11,"Paid".equals(status)?0xff08784f:"Partial".equals(status)?0xff956315:0xffa12b13,true);state.setPadding(dp(7),dp(3),dp(7),dp(3));surface(state,"Paid".equals(status)?0xffdcf7eb:0xffffebdc,8,0);left.addView(state);weight(r,left);gap(r,8);LinearLayout right=col();TextView amount=text(o.optString("total"),15,INK,true);amount.setGravity(Gravity.END);add(right,amount);
        if(o.optDouble("dueAmount",0)>0){
            TextView balance=text("Due "+o.optString("balance"),12,0xff943b1b,true);
            balance.setGravity(Gravity.END);add(right,balance);
        }
        TextView view=text("View bill ›",12,0xff956315,true);view.setGravity(Gravity.END);add(right,view);weight(r,right);r.setOnClickListener(v->openBill(o.optString("id")));r.setFocusable(true);add(p,r);gap(p,8);
    }
    private void searchBox(String hint){
        EditText input=new EditText(activity);input.setSingleLine(true);input.setTextSize(15);input.setTextColor(INK);input.setHintTextColor(MUTED);input.setHint(hint);input.setContentDescription(hint);input.setText(query);input.setPadding(dp(13),dp(8),dp(13),dp(8));input.setMinHeight(dp(50));PremiumUi.field(input,12);add(body,input);gap(body,10);
        input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){query=s.toString();limit=40;refresh();}public void afterTextChanged(Editable e){}});
    }
    private void filterButtons(String[] options){
        filters=row();for(String item:options){TextView b=button(item.equals("all")?"All":item,item.equals(filter),()->{filter=item;limit=40;for(int i=0;i<filters.getChildCount();i++){View v=filters.getChildAt(i);if(v instanceof TextView){TextView t=(TextView)v;String label=t.getText().toString();boolean sel=label.equals(filter)||label.equals("All")&&filter.equals("all");t.setSelected(sel);}}refresh();});PremiumUi.selection(b,item.equals(filter),false);b.setTextSize(12);if(filters.getChildCount()>0)gap(filters,5);b.setMinWidth(dp(68));b.setSelected(item.equals(filter));filters.addView(b,new LayoutParams(-2,-2));}HorizontalScrollView strip=new HorizontalScrollView(activity);strip.addView(filters);add(body,strip);gap(body,12);
    }
    private void history(){heading(body,"Bill history","Due includes unpaid and partial bills in "+data.optString("currency")+" only.");searchBox("Bill number, customer, phone or date");filterButtons(new String[]{"all","Due","Paid","Partial","Unpaid"});LinearLayout sortRow=row();weight(sortRow,text("Sort bills",13,MUTED,true));Spinner order=new Spinner(activity);order.setAdapter(new ArrayAdapter<>(activity,android.R.layout.simple_spinner_dropdown_item,new String[]{"Recently saved","Newest bill date","Oldest bill date","Customer A–Z"}));order.setSelection("dateNew".equals(sort)?1:"dateOld".equals(sort)?2:"name".equals(sort)?3:0);order.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){sort=pos==1?"dateNew":pos==2?"dateOld":pos==3?"name":"recent";limit=40;refresh();}});weight(sortRow,order);add(body,sortRow);gap(body,10);results=col();add(body,results);refresh();}
    private void ledger(){
        heading(body,"Customer ledger","Balances in "+data.optString("currency","INR")+" only");metrics("Customers");add(body,button("Manage customers",false,()->route("customers")));gap(body,12);searchBox("Search name, phone or GSTIN");filterButtons(new String[]{"all","Outstanding"});
        LinearLayout sortRow=row();weight(sortRow,text("Sort by",13,MUTED,true));Spinner spinner=new Spinner(activity);String[] labels={"Recent","Highest due","Name A–Z"};ArrayAdapter<String> adapter=new ArrayAdapter<>(activity,android.R.layout.simple_spinner_dropdown_item,labels);spinner.setAdapter(adapter);spinner.setSelection("due".equals(sort)?1:"name".equals(sort)?2:0);spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> p){}public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){sort=pos==1?"due":pos==2?"name":"recent";limit=40;refresh();}});weight(sortRow,spinner);add(body,sortRow);gap(body,10);results=col();add(body,results);refresh();
    }
    private boolean matches(JSONObject o,String... fields){String q=query.trim().toLowerCase(Locale.ROOT);for(String k:fields)if(o.optString(k).toLowerCase(Locale.ROOT).contains(q))return true;return false;}
    private void refresh(){
        if(results==null)return;results.removeAllViews();ArrayList<JSONObject> list=records();boolean ledger="ledger".equals(screen);ArrayList<JSONObject> visible=new ArrayList<>();
        for(JSONObject o:list){if(ledger){if((!"Outstanding".equals(filter)||o.optBoolean("outstanding"))&&matches(o,"name","phone","gstin","address"))visible.add(o);}else if(("all".equals(filter)||filter.equals(o.optString("status"))||("Due".equals(filter)&&o.optDouble("dueAmount",0)>0&&data.optString("currency").equals(o.optString("currency"))))&&matches(o,"number","customer","phone","date"))visible.add(o);}
        if(!ledger&&!"recent".equals(sort))Collections.sort(visible,(a,b)->"name".equals(sort)?a.optString("customer").compareToIgnoreCase(b.optString("customer")):"dateOld".equals(sort)?a.optString("date").compareTo(b.optString("date")):b.optString("date").compareTo(a.optString("date")));
        if(ledger)Collections.sort(visible,(a,b)->"due".equals(sort)?Double.compare(b.optDouble("dueNumber"),a.optDouble("dueNumber")):"name".equals(sort)?a.optString("name").compareToIgnoreCase(b.optString("name")):b.optString("last").compareTo(a.optString("last")));
        if(!ledger&&"Due".equals(filter)){
            double balance=0;for(JSONObject bill:visible)balance+=bill.optDouble("dueAmount",0);
            add(results,text("Outstanding  "+NativeStore.money(balance,data.optString("currency")),18,INK,true));gap(results,5);
        }
        add(results,text(visible.size()+(ledger?" customers":" bills"),13,MUTED,true));gap(results,9);
        if(visible.isEmpty())add(card(results),text(ledger?"No matching customers.":"No matching bills.",14,MUTED,false));
        for(int i=0;i<Math.min(limit,visible.size());i++){JSONObject o=visible.get(i);if(ledger){LinearLayout c=card(results);add(c,text(o.optString("name"),17,INK,true));add(c,text(o.optString("phone")+" · "+o.optInt("count")+" bills",12,MUTED,false));if(!o.optString("address").isEmpty())add(c,text(o.optString("address"),12,MUTED,false));gap(c,8);add(c,text("Sales  "+o.optString("sales")+"    Received  "+o.optString("paid"),13,INK,false));gap(c,5);add(c,text("Outstanding  "+o.optString("due"),16,o.optBoolean("outstanding")?0xffa12b13:0xff08784f,true));}else billRow(results,o);}
        if(visible.size()>limit)add(results,button("Load more",false,()->{limit+=40;refresh();}));
    }
    private void settingsGroup(String title,String[][] items){
        LinearLayout c=card(body);section(c,title);
        for(String[] item:items){final String target=item[2];LinearLayout r=row();r.setPadding(dp(4),dp(11),dp(4),dp(11));r.setMinimumHeight(dp(64));LinearLayout l=col();add(l,text(item[0],15,INK,true));gap(l,3);add(l,text(item[1],12,MUTED,false));weight(r,l);gap(r,8);addArrow(r);clickable(r,WHITE,9,()->route(target));add(c,r);View line=new View(activity);line.setBackgroundColor(BORDER);c.addView(line,new LayoutParams(LayoutParams.MATCH_PARENT,dp(1)));}
    }
    private void addArrow(LinearLayout r){TextView t=text("›",25,0xff956315,true);r.addView(t,new LayoutParams(dp(22),LayoutParams.WRAP_CONTENT));}
    private void settings(){
        heading(body,"Settings","Manage your business, privacy and app preferences.");
        LinearLayout c=card(body);surface(c,0xff17365c,16,0);add(c,text(data.optString("business").isEmpty()?"Your business":data.optString("business"),21,WHITE,true));gap(c,5);add(c,text("BillNexa · Version 4.0.21 preview",13,GOLD,false));
        settingsGroup("Business",new String[][]{{"Template Studio","All 30 free designs","templates"},{"Business profile","Shop name, logo and GSTIN","profile"},{"Saved signature","Draw or upload JPG / PNG signature","signature"},{"Inventory & stock","Product quantities","inventory"},{"Sales reports","Business performance","reports"},{"Quotations","Create estimates","quotes"},{"Customer ledger","Outstanding balances","ledger"}});
        LinearLayout ads=card(body);section(ads,"Advertising privacy");add(ads,text("Manage privacy choices for automatic banners and occasional display or video advertisements.",13,MUTED,false));gap(ads,5);add(ads,text(AdBanner.status(activity),12,MUTED,false));gap(ads,8);add(ads,button("Google ad privacy",false,()->actions.run("adPrivacy()")));add(ads,text("Ads load automatically where consent permits. Ads depend on internet access and AdMob inventory.",12,MUTED,false));gap(ads,6);add(ads,button(AdBanner.allowed(activity)?"Pause automatic ads":"Resume automatic ads",false,()->actions.run("toggleAds()")));
        add(ads,text(AdBanner.adBreakStatus(activity),13,MUTED,false));if(AdBanner.allowed(activity)&&!AdBanner.adBreak(activity)){gap(ads,6);add(ads,button("Watch 1 ad · 30 min ad break",false,()->actions.run("rewardedAd()")));}
        settingsGroup("Data & security",new String[][]{{"Cloud account","Login, signup and account backups","cloudaccount"},{"Currency Studio","International currency and report settings","currencysettings"},{"Google Drive Studio","Connect Drive and save bill PDFs","drivesettings"},{"Backup & restore","Google Drive or local records","backupsettings"},{"Privacy & data controls","Manage or delete local data","datacontrols"}});
        settingsGroup("Legal & support",new String[][]{{"Privacy Policy","How information is handled","privacy"},{"Terms of Use","Usage rules","terms"},{"Help & FAQ","Common questions","help"},{"Contact Support","Email the developer","support"},{"About BillNexa","App information","about"}});
    }
}
