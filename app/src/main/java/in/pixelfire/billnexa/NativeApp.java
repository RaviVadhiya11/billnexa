package in.pixelfire.billnexa;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import static in.pixelfire.billnexa.NativeStore.*;

final class NativeApp extends LinearLayout {
    final MainActivity a; final NativeStore store;
    final NativeWorkspace workspace; final CloudAccount cloud; final DriveBackup drive; final BillCompletionAds completionAds; final DailyBillLimit dailyLimit;
    LinearLayout panel,body,nav; String screen="home",activeId="",period="month";
    JSONObject draft; boolean editing=false; Runnable pendingLogo;
    private static final int NAVY=0xff07162e,GOLD=0xfff5c65e,INK=0xff10223e,MUTED=0xff53627a,BG=0xffeef1f6,WHITE=0xffffffff,ORANGE=0xffb45309;
    NativeApp(MainActivity activity,NativeStore data){super(activity);a=activity;store=data;setOrientation(VERTICAL);setBackgroundColor(BG);workspace=new NativeWorkspace(a,this::command);cloud=new CloudAccount(this);drive=new DriveBackup(this);completionAds=new BillCompletionAds(a);dailyLimit=new DailyBillLimit(a);store.afterCommit=cloud::onCommit;}
    JSONObject db(){return store.db;}
    String workspaceCurrency(){return NativeStore.currency(db());}
    String money(double value){return NativeStore.money(value,workspaceCurrency());}
    String billMoney(JSONObject bill,double value){return NativeStore.money(value,NativeStore.currency(bill));}
    String productMoney(JSONObject product,double value){return NativeStore.money(value,NativeStore.currency(product));}
    int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    void error(Exception e){a.tell(e.getMessage()==null?"Unable to complete action":e.getMessage());}
    interface Task {void run()throws Exception;}
    void safe(Task t){try{t.run();}catch(Exception e){error(e);}}
    void confirm(String title,String msg,Runnable yes){new AlertDialog.Builder(a).setTitle(title).setMessage(msg).setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,w)->yes.run()).show();}
    LinearLayout col(){LinearLayout l=new LinearLayout(a);l.setOrientation(VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    void add(LinearLayout l,View v){l.addView(v,new LayoutParams(-1,-2));}
    void weight(LinearLayout l,View v){l.addView(v,new LayoutParams(0,-2,1));}
    void gap(LinearLayout l,int size){View v=new View(a);l.addView(v,new LayoutParams(l.getOrientation()==HORIZONTAL?dp(size):1,l.getOrientation()==HORIZONTAL?1:dp(size)));}
    void bg(View v,int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));v.setBackground(g);}
    TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(a);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(3),0,dp(3));t.setTextIsSelectable(false);return t;}
    TextView button(String s,boolean main,Runnable run){TextView t=txt(s,14,INK,true);PremiumUi.action(t,main?GOLD:0xffe6edf6,14);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));t.setPadding(dp(10),dp(9),dp(10),dp(9));t.setOnClickListener(v->run.run());t.setFocusable(true);return t;}
    void btn(LinearLayout l,String s,boolean main,Runnable run){add(l,button(s,main,run));gap(l,8);}
    void pair(LinearLayout l,String x,Runnable r,String y,Runnable s){LinearLayout line=row();weight(line,button(x,true,r));gap(line,8);weight(line,button(y,false,s));add(l,line);gap(l,8);}
    LinearLayout card(LinearLayout l){LinearLayout c=col();GradientDrawable shape=new GradientDrawable();shape.setColor(WHITE);shape.setCornerRadius(dp(18));shape.setStroke(dp(1),0xffdfe5ee);c.setBackground(shape);c.setPadding(dp(15),dp(14),dp(15),dp(14));add(l,c);gap(l,12);return c;}
    void title(String t,String sub){add(body,txt(t,25,INK,true));add(body,txt(sub,13,MUTED,false));gap(body,12);}
    void label(LinearLayout l,String t){add(l,txt(t,13,MUTED,true));}
    EditText field(LinearLayout l,String label,String initial,int type){label(l,label);EditText e=new EditText(a);e.setTextSize(16);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setInputType(type);e.setText(initial);e.setMinHeight(dp(46));e.setPadding(dp(10),dp(8),dp(10),dp(8));PremiumUi.field(e,12);e.setContentDescription(label);add(l,e);gap(l,8);return e;}
    static final int TEXT=android.text.InputType.TYPE_CLASS_TEXT, NUM=android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL, MULTI=TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    String val(EditText e){return e.getText().toString().trim();}
    double valNum(EditText e)throws Exception{String v=val(e);double x=v.isEmpty()?0:Double.parseDouble(v);require(finite(x),"Enter a valid nonnegative number");return x;}
    interface Sink {void accept(String value);}
    void watch(EditText e,Sink cb){e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int n){}public void onTextChanged(CharSequence s,int st,int before,int count){cb.accept(s.toString());}public void afterTextChanged(Editable e){}});}
    void bind(LinearLayout l,String label,JSONObject o,String k,int type){EditText e=field(l,label,str(o,k),type);watch(e,v->put(o,k,v.trim()));}
    void bindNumber(LinearLayout l,String label,JSONObject o,String k){EditText e=field(l,label,quantity(n(o,k)),NUM);watch(e,v->{try{double d=Double.parseDouble(v);if(finite(d))put(o,k,d);else put(o,k,-1);}catch(Exception ex){put(o,k,v.isEmpty()?0:-1);}});}
    void select(LinearLayout l,String title,String[] labels,String[] values,String current,Sink fn){label(l,title);Spinner s=new Spinner(a);s.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,labels));int index=Arrays.asList(values).indexOf(current);s.setSelection(Math.max(0,index));s.setMinimumHeight(dp(48));add(l,s);gap(l,8);s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){fn.accept(values[pos]);}});}
    void keyboard(boolean shown){workspace.keyboardVisible(shown);if(nav!=null)nav.setVisibility(shown?GONE:VISIBLE);}
    void navigate(String target){if(premiumAuthPending&&!"cloudaccount".equals(target)&&!"premium".equals(target)){premiumAuthPending=false;}if("premium".equals(target)){premiumPopup("");return;}if(editing&&!"edit".equals(target)){confirm("Discard draft?","Unsaved changes will be lost.",()->{editing=false;draft=null;show(target);});}else show(target);}
    void command(String c){if(c.equals("cloudPopup()")){if(cloud.signedIn())navigate("cloudaccount");else accountPopup();}else if(c.equals("currencySettings()"))navigate("currencysettings");else if(c.equals("adPrivacy()"))AdBanner.preferences(a,()->show("settings"));else if(c.equals("newInvoice()"))newBill("standard");else if(c.equals("openDeveloperProfile()"))a.openExternal("https://www.instagram.com/ravivadhiya_07?cnvx=MXc4djRqZmxlb2R3OQ==");else if(c.startsWith("go(")||c.startsWith("openInvoice(")){try{String arg=(String)new JSONTokener(c.substring(c.indexOf('(')+1,c.length()-1)).nextValue();if(c.startsWith("go("))navigate(arg);else open(arg);}catch(Exception e){error(e);}}}
    JSONObject snapshot(String target){JSONObject out=obj("screen",target,"business",str(sub(db(),"business"),"name"),"currency",workspaceCurrency(),"signedIn",cloud.signedIn(),"premium",cloud.isPremium(),"remainingBills",dailyLimit.remaining());JSONArray list=new JSONArray();double sales=0,paid=0,due=0;Map<String,JSONObject> groups=new LinkedHashMap<>();JSONArray all=arr(db(),"invoices");for(int j=all.length()-1;j>=0;j--){JSONObject i=all.optJSONObject(j);if(quote(i))continue;Totals t=new Totals(i);boolean same=workspaceCurrency().equals(NativeStore.currency(i));if(same){sales+=t.total;paid+=t.paid;due+=t.due;}JSONObject c=sub(i,"customer");if(!"home".equals(target)||list.length()<5)list.put(obj("id",str(i,"id"),"number",str(i,"number"),"customer",str(c,"name"),"date",str(i,"date"),"status",t.status(),"total",billMoney(i,t.total)));if(!same)continue;String key=NativeStore.row(str(c,"name").toLowerCase(Locale.ROOT),str(c,"phone"),str(c,"gstin")).toString();JSONObject g=groups.get(key);if(g==null){g=obj("name",str(c,"name"),"phone",str(c,"phone"),"gstin",str(c,"gstin"),"address",str(c,"address"),"last",str(i,"date"),"count",0,"salesNumber",0,"paidNumber",0,"dueNumber",0);groups.put(key,g);}put(g,"count",g.optInt("count")+1);put(g,"salesNumber",n(g,"salesNumber")+t.total);put(g,"paidNumber",n(g,"paidNumber")+t.paid);put(g,"dueNumber",n(g,"dueNumber")+t.due);}
        int count=0,todayCount=0,unpaidCount=0;double todaySales=0;String dateToday=today();for(int j=0;j<all.length();j++){JSONObject i=all.optJSONObject(j);if(quote(i)||!workspaceCurrency().equals(NativeStore.currency(i)))continue;count++;Totals t=new Totals(i);if(t.due>0)unpaidCount++;if(dateToday.equals(str(i,"date"))){todayCount++;todaySales+=t.total;}}put(out,"todaySales",money(todaySales));put(out,"todayCount",todayCount);put(out,"unpaidCount",unpaidCount);
        if("ledger".equals(target)){JSONArray customers=arr(db(),"customers");for(int j=0;j<customers.length();j++){JSONObject c=customers.optJSONObject(j);String k=NativeStore.row(str(c,"name").toLowerCase(Locale.ROOT),str(c,"phone"),str(c,"gstin")).toString();if(!groups.containsKey(k))groups.put(k,obj("name",str(c,"name"),"phone",str(c,"phone"),"gstin",str(c,"gstin"),"address",str(c,"address"),"last","","count",0,"salesNumber",0,"paidNumber",0,"dueNumber",0));}list=new JSONArray();for(JSONObject g:groups.values()){put(g,"sales",money(n(g,"salesNumber")));put(g,"paid",money(n(g,"paidNumber")));put(g,"due",money(n(g,"dueNumber")));put(g,"outstanding",n(g,"dueNumber")>0);list.put(g);}}
        put(out,"sales",money(sales));put(out,"paid",money(paid));put(out,"due",money(due));put(out,"count",count);put(out,"rows",list);return out;}
    void show(String target){screen=target;removeAllViews();nav=null;if(workspace.supports(target)){workspace.show(snapshot(target));addView(workspace,new LayoutParams(-1,-1));return;}
        panel=col();addView(panel,new LayoutParams(-1,-1));LinearLayout h=row();h.setBackgroundColor(NAVY);h.setPadding(dp(12),dp(8),dp(12),dp(8));TextView back=txt("‹",30,GOLD,true);back.setMinWidth(dp(48));back.setContentDescription("Back to home");back.setFocusable(true);back.setOnClickListener(v->navigate("home"));h.addView(back,new LayoutParams(-2,dp(48)));weight(h,txt("BILLNEXA",21,GOLD,true));if(!"cloudaccount".equals(target)&&!"edit".equals(target)){TextView account=button(cloud.signedIn()?"Account":"Login",true,()->command("cloudPopup()"));h.addView(account,new LayoutParams(-2,-2));}add(panel,h);
        ScrollView scroll=new ScrollView(a);body=col();body.setPadding(dp(14),dp(14),dp(14),dp(12));scroll.addView(body);panel.addView(scroll,new LayoutParams(-1,0,1));
        switch(target){case "edit":editor();break;case "preview":preview();break;case "customers":directory(true);break;case "products":directory(false);break;case "productstudio":productStudio();break;case "inventory":inventory();break;case "reports":reports();break;case "quotes":quotes();break;case "templates":templateStudio();break;case "profile":profile();break;case "signature":signatureScreen();break;case "backupsettings":backup();break;case "cloudaccount":cloudAccount();break;case "premium":premiumScreen();break;case "drivesettings":driveSettings();break;case "currencysettings":currencySettings();break;case "datacontrols":dataControls();break;case "privacy":policy("Privacy Policy","privacy.txt");break;case "terms":policy("Terms of Use","terms.txt");break;case "help":policy("Help & FAQ","support.txt");break;case "support":support();break;case "about":about();break;default:title("BillNexa","Unknown screen");}
        TextView credit=txt("Development by Ravi Vadhiya",11,MUTED,false);credit.setGravity(Gravity.CENTER);credit.setMinHeight(dp(48));credit.setOnClickListener(v->a.openExternal("https://www.instagram.com/ravivadhiya_07?cnvx=MXc4djRqZmxlb2R3OQ=="));add(body,credit);
        if(AdBanner.eligible(target)){LinearLayout bannerArea=col();add(panel,bannerArea);AdBanner.attach(a,bannerArea,target);}
        nav=row();nav.setBackgroundColor(NAVY);nav.setPadding(dp(4),dp(4),dp(4),dp(4));String[] names={"Home","Bills","Customers","Items","More"},routes={"home","invoices","customers","products","settings"};for(int j=0;j<names.length;j++){final String route=routes[j];boolean selected=target.equals(route)||("preview".equals(target)&&"invoices".equals(route))||("productstudio".equals(target)&&"products".equals(route));TextView t=button(names[j],selected,()->navigate(route));PremiumUi.selection(t,selected,true);t.setTextSize(11);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setPadding(dp(1),dp(6),dp(1),dp(6));if(android.os.Build.VERSION.SDK_INT>=26)t.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);t.setContentDescription(names[j]);t.setMinHeight(dp(52));t.setOnClickListener(v->navigate(route));weight(nav,t);}add(panel,nav);
    }
    boolean premiumRequired(String feature){
        if(cloud.isPremium())return true;
        premiumPopup(feature+" is a Premium feature. Your saved bills remain available.");
        return false;
    }
    boolean canStartBill(){if(cloud.isPremium()||dailyLimit.remaining()>0)return true;premiumPopup("Daily limit reached · 3 of 3 free bills used. Upgrade for unlimited billing or return tomorrow.");return false;}
    static boolean freeTemplate(String id){return "saffron".equals(id)||"classic_blue".equals(id)||"minimal_white".equals(id);}
    void newBill(String kind){if(!canStartBill())return;if(editing){confirm("Discard draft?","Start a new document?",()->{editing=false;newBill(kind);});return;}JSONObject b=copy(sub(db(),"business"));draft=obj("id",id(),"number",("quote".equals(kind)?"QT":str(b,"prefix").isEmpty()?"INV":str(b,"prefix"))+"-"+String.format(Locale.US,"%04d",db().optLong("next",1)),"date",today(),"dueDate","","taxMode","none","kind",kind,"business",b,"customer",customer(),"items",new JSONArray(),"paid",0,"payment","Cash","notes","Thank you for your business!");String preferred=BillTemplates.get(str(db(),"defaultTemplate")).id;put(draft,"template",cloud.isPremium()||freeTemplate(preferred)?preferred:"saffron");put(draft,"currency",workspaceCurrency());if("product".equals(kind))put(sub(draft,"customer"),"name","Walk-in customer");editing=true;show("edit");}
    void open(String id){activeId=id;editing=false;draft=null;show("preview");}
    JSONObject bill(){return find(arr(db(),"invoices"),activeId);}
    void shopFields(LinearLayout c,JSONObject b){bind(c,"Shop / Business name *",b,"name",TEXT);bind(c,"Address",b,"address",MULTI);bind(c,"Phone",b,"phone",TEXT);bind(c,"Email",b,"email",TEXT);bind(c,"GSTIN",b,"gstin",TEXT);bind(c,"State",b,"state",TEXT);bind(c,"Bank details",b,"bank",MULTI);bind(c,"UPI ID",b,"upi",TEXT);ImageView image=new ImageView(a);image.setAdjustViewBounds(true);image.setMaxHeight(dp(80));displayLogo(image,str(b,"logo"));add(c,image);pair(c,"Choose logo",()->a.chooseLogo(v->{put(b,"logo",v);displayLogo(image,v);}),"Remove logo",()->{b.remove("logo");displayLogo(image,"");});}
    void displayLogo(ImageView v,String logo){try{if(logo.isEmpty()){v.setImageDrawable(null);v.setVisibility(GONE);return;}byte[] x=android.util.Base64.decode(logo.substring(logo.indexOf(',')+1),android.util.Base64.DEFAULT);v.setImageBitmap(BitmapFactory.decodeByteArray(x,0,x.length));v.setVisibility(VISIBLE);}catch(Exception e){v.setVisibility(GONE);}}
    void customerFields(LinearLayout c,JSONObject o){bind(c,"Customer name *",o,"name",TEXT);bind(c,"Phone",o,"phone",TEXT);bind(c,"Address",o,"address",MULTI);bind(c,"GSTIN",o,"gstin",TEXT);}
    void editor(){if(draft==null){show("home");return;}title(quote(draft)?"Create quotation":"Create bill","Shop details, items and payment");LinearLayout c=card(body);add(c,txt("Shop / Business",18,INK,true));shopFields(c,sub(draft,"business"));CheckBox remember=new CheckBox(a);remember.setText("Save shop details for future bills");remember.setChecked(draft.optBoolean("rememberShop"));remember.setOnCheckedChangeListener((v,on)->put(draft,"rememberShop",on));add(c,remember);
        c=card(body);btn(c,"Bill template · "+BillTemplates.get(str(draft,"template")).name,false,()->chooseTemplate(str(draft,"template"),id->{put(draft,"template",id);show("edit");}));btn(c,"Bill currency · "+NativeStore.currency(draft),false,()->chooseBillCurrency());bind(c,"Bill number",draft,"number",TEXT);bind(c,"Date (YYYY-MM-DD)",draft,"date",TEXT);bind(c,quote(draft)?"Valid until":"Due date (optional)",draft,"dueDate",TEXT);select(c,"Tax type",new String[]{"Non-GST","CGST + SGST","IGST"},new String[]{"none","local","inter"},str(draft,"taxMode"),v->put(draft,"taxMode",v));
        c=card(body);pair(c,"Select customer",()->pick("customers",x->{put(draft,"customer",copy(x));show("edit");}),"New customer",()->{put(draft,"customer",customer());show("edit");});customerFields(c,sub(draft,"customer"));
        c=card(body);add(c,txt("Products / services",18,INK,true));pair(c,"Search catalogue",()->pick("products",x->{JSONObject p=copy(x);put(p,"productId",str(x,"id"));put(p,"qty",1);if(!p.has("discount"))put(p,"discount",0);arr(draft,"items").put(p);show("edit");}),"Add custom item",()->itemDialog(null,-1));
        btn(c,"Add new catalogue product",false,()->directoryDialog(false,null,true));
        JSONArray items=arr(draft,"items");for(int j=0;j<items.length();j++){final int idx=j;JSONObject x=items.optJSONObject(j);LinearLayout r=card(c);add(r,txt(str(x,"name"),16,INK,true));add(r,txt(quantity(n(x,"qty"))+" "+str(x,"unit")+" × "+billMoney(draft,n(x,"rate"))+" · Discount "+quantity(n(x,"discount"))+"%",13,MUTED,false));pair(r,"Edit item",()->itemDialog(x,idx),"Remove",()->{arr(draft,"items").remove(idx);show("edit");});}
        c=card(body);if(!quote(draft)){bindNumber(c,"Amount received ("+NativeStore.currency(draft)+")",draft,"paid");select(c,"Payment method",new String[]{"Cash","UPI","Card","Bank transfer","Other"},new String[]{"Cash","UPI","Card","Bank transfer","Other"},str(draft,"payment"),v->put(draft,"payment",v));btn(c,"Mark fully paid",false,()->{put(draft,"paid",new Totals(draft).total);show("edit");});}bind(c,"Notes / terms",draft,"notes",MULTI);add(c,txt("Current total: "+billMoney(draft,new Totals(draft).total),20,ORANGE,true));btn(c,"Save & preview",true,()->safe(this::saveBill));}
    interface Choice {void selected(JSONObject o);}
    void pick(String type,Choice callback){LinearLayout l=col();l.setPadding(dp(16),dp(8),dp(16),dp(8));EditText q=field(l,"Search name, phone, SKU, HSN","",TEXT);ScrollView scroll=new ScrollView(a);LinearLayout rows=col();scroll.addView(rows);l.addView(scroll,new LayoutParams(-1,dp(280)));AlertDialog dialog=new AlertDialog.Builder(a).setTitle("customers".equals(type)?"Choose customer":"Choose product").setView(l).setNegativeButton("Cancel",null).create();Runnable update=()->{rows.removeAllViews();JSONArray list=arr(db(),type);String term=val(q).toLowerCase(Locale.ROOT);int shown=0;for(int j=0;j<list.length()&&shown<100;j++){JSONObject o=list.optJSONObject(j);String hay=(str(o,"name")+" "+str(o,"phone")+" "+str(o,"sku")+" "+str(o,"hsn")+" "+str(o,"category")).toLowerCase(Locale.ROOT);if(!hay.contains(term)||("products".equals(type)&&"edit".equals(screen)&&draft!=null&&!NativeStore.currency(draft).equals(NativeStore.currency(o))))continue;shown++;btn(rows,str(o,"name")+("products".equals(type)?" · "+productMoney(o,n(o,"rate")):" · "+str(o,"phone")),false,()->{dialog.dismiss();callback.selected(o);});}if(shown==0)add(rows,txt("No matching records.",14,MUTED,false));};watch(q,v->update.run());update.run();dialog.show();}
    JSONObject blankProduct(){return obj("id",id(),"name","","hsn","","unit","pcs","rate",0,"gst",0,"discount",0,"sku","","category","");}
    void itemDialog(JSONObject existing,int index){JSONObject p=existing==null?blankProduct():copy(existing);if(!p.has("qty"))put(p,"qty",1);LinearLayout c=col();c.setPadding(dp(16),dp(8),dp(16),dp(8));EditText name=field(c,"Description *",str(p,"name"),TEXT),qty=field(c,"Quantity",quantity(n(p,"qty")),NUM),rate=field(c,"Rate "+NativeStore.currency(draft),quantity(n(p,"rate")),NUM),discount=field(c,"Discount %",quantity(n(p,"discount")),NUM),gst=field(c,"GST %",quantity(n(p,"gst")),NUM),unit=field(c,"Unit",str(p,"unit"),TEXT),hsn=field(c,"HSN / SAC",str(p,"hsn"),TEXT),sku=field(c,"SKU",str(p,"sku"),TEXT);ScrollView scroll=new ScrollView(a);scroll.addView(c);AlertDialog d=new AlertDialog.Builder(a).setTitle("Bill item").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->safe(()->{require(!val(name).isEmpty()&&valNum(qty)>0,"Enter item name and positive quantity");require(valNum(discount)<=100&&valNum(gst)<=100,"Invalid percentage");put(p,"name",val(name));put(p,"qty",valNum(qty));put(p,"rate",valNum(rate));put(p,"discount",valNum(discount));put(p,"gst",valNum(gst));put(p,"unit",val(unit));put(p,"hsn",val(hsn));put(p,"sku",val(sku));if(index<0)arr(draft,"items").put(p);else arr(draft,"items").put(index,p);d.dismiss();show("edit");})));d.show();}
    void saveBill()throws Exception{JSONObject i=copy(draft);require(!str(sub(i,"business"),"name").isEmpty(),"Enter shop name");require(!str(sub(i,"customer"),"name").isEmpty(),"Enter customer name");require(!str(i,"number").isEmpty()&&dateValid(str(i,"date")),"Enter valid bill number and date");require(str(i,"dueDate").isEmpty()||(dateValid(str(i,"dueDate"))&&str(i,"dueDate").compareTo(str(i,"date"))>=0),"Invalid due date");require(arr(i,"items").length()>0,"Add at least one item");require("none".equals(str(i,"taxMode"))||!str(sub(i,"business"),"gstin").isEmpty(),"GSTIN is required for GST bills");for(int j=0;j<arr(i,"items").length();j++){JSONObject x=arr(i,"items").getJSONObject(j);require(!str(x,"name").isEmpty(),"Enter item name");}require(finite(i.opt("paid"))&&n(i,"paid")<=new Totals(i).total,"Invalid received amount");JSONObject next=copy(db());JSONArray invoices=arr(next,"invoices");JSONObject old=find(invoices,str(i,"id"));if(old==null&&!canStartBill())return;if(!cloud.isPremium()&&!freeTemplate(str(i,"template"))&&(old==null||!str(old,"template").equals(str(i,"template")))){if(old==null)put(i,"template","saffron");else if(!premiumRequired("Premium templates"))return;}for(int j=0;j<invoices.length();j++){JSONObject x=invoices.getJSONObject(j);require(str(x,"id").equals(str(i,"id"))||!str(x,"number").equalsIgnoreCase(str(i,"number")),"Bill number already exists");}
        i.remove("signature");i.remove("rememberShop");if(quote(i))put(i,"paid",0);stock(next,old,i);upsert(invoices,i);if(old==null)put(next,"next",next.optLong("next",1)+1);if(draft.optBoolean("rememberShop"))put(next,"business",copy(sub(i,"business")));boolean reserved=old==null&&!cloud.isPremium();if(reserved&&!dailyLimit.reserve()){a.tell("Daily free limit reached or usage storage unavailable");return;}try{store.commit(next);}catch(Exception e){if(reserved)dailyLimit.undoReservation();throw e;}open(str(i,"id"));boolean newInvoice=old==null&&!quote(i);if(newInvoice)completionAds.billSaved();ready(bill(),newInvoice);drive.billSaved(i,db().toString());}
    boolean dateValid(String date){try{java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setLenient(false);return date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")&&f.parse(date)!=null;}catch(Exception e){return false;}}
    void preview(){JSONObject i=bill();if(i==null){show("invoices");return;}title(quote(i)?"Quotation preview":"Bill preview",str(i,"number"));LinearLayout actions=card(body);btn(actions,"Bill Ready · Quick actions",true,()->ready(i));btn(actions,"Template · "+BillTemplates.get(str(i,"template")).name,false,()->changeTemplate(i,false));btn(actions,"Actual PDF preview · Page 1",false,()->a.previewDocument(payload(i),"Bill preview"));pair(actions,"Download PDF",()->export(i,"save"),"Share PDF",()->export(i,"share"));btn(actions,"Save PDF to Google Drive",true,()->drive.saveBill(i));pair(actions,"Save HD JPG",()->export(i,"saveJpg"),"Share JPG",()->export(i,"shareJpg"));btn(actions,"Print A4",false,()->export(i,"print"));pair(actions,"Edit bill / Shop",()->{Runnable edit=()->{draft=copy(i);draft.remove("signature");editing=true;show("edit");};if(i.has("signature"))confirm("Edit signed bill?","Saving changes removes the existing signature.",edit);else edit.run();},"Add / edit signature",()->sign(i,false));pair(actions,quote(i)?"Convert to invoice":"Record payment",()->{if(quote(i))duplicate(i,true);else payment(i);},"Duplicate",()->duplicate(i,false));if(!quote(i))btn(actions,"Share summary",false,()->a.shareSummary(str(i,"number")+" · "+str(sub(i,"business"),"name")+" · "+billMoney(i,new Totals(i).total)+" · Due "+billMoney(i,new Totals(i).due)));btn(actions,"Delete",false,()->confirm("Delete document?","This restores linked stock and removes the local record.",()->safe(()->{JSONObject next=copy(db());JSONObject old=find(arr(next,"invoices"),str(i,"id"));stock(next,old,null);remove(arr(next,"invoices"),str(i,"id"));store.commit(next);show(quote(i)?"quotes":"invoices");})));
        JSONObject p=payload(i);BillTemplates.Design design=BillTemplates.get(str(i,"template"));LinearLayout c=card(body);View accent=new View(a);accent.setBackgroundColor(design.accent);c.addView(accent,new LayoutParams(-1,dp(5)));ImageView logo=new ImageView(a);logo.setAdjustViewBounds(true);logo.setMaxHeight(dp(70));displayLogo(logo,str(p,"logo"));add(c,logo);add(c,txt(str(p,"business").isEmpty()?"Shop name not set":str(p,"business"),25,design.deep,true));lines(c,arr(p,"businessInfo"));if(!str(p,"title").isEmpty())add(c,txt(str(p,"title"),15,design.deep,true));add(c,txt("No. "+str(p,"number")+"  ·  "+str(p,"date"),13,MUTED,false));if(!str(p,"dueDate").isEmpty())add(c,txt("Due / valid until: "+str(p,"dueDate"),13,MUTED,false));gap(c,12);add(c,txt("BILL TO",12,design.deep,true));add(c,txt(str(p,"customer"),18,INK,true));lines(c,arr(p,"customerInfo"));add(c,txt(str(p,"payment"),14,design.deep,true));gap(c,10);JSONArray rows=arr(p,"rows");for(int j=0;j<rows.length();j++){JSONArray r=rows.optJSONArray(j);LinearLayout item=col();bg(item,design.light,9);item.setPadding(dp(10),dp(7),dp(10),dp(7));add(item,txt(r.optString(0),15,INK,true));add(item,txt(r.optString(1)+" × "+r.optString(2)+" · Disc "+r.optString(3)+" · GST "+r.optString(4),12,MUTED,false));add(item,txt(r.optString(5),17,design.deep,true));add(c,item);gap(c,5);}JSONArray sums=arr(p,"summary");for(int j=0;j<sums.length();j++){JSONArray r=sums.optJSONArray(j);LinearLayout line=row();boolean total="Grand total".equals(r.optString(0));if(total){bg(line,design.light,10);line.setPadding(dp(8),dp(10),dp(8),dp(10));}weight(line,txt(r.optString(0),total?18:14,INK,total));line.addView(txt(r.optString(1),total?19:14,design.deep,true));add(c,line);}lines(c,arr(p,"paymentInfo"));add(c,txt(str(p,"notes"),13,MUTED,false));if(i.has("signature"))signaturePreview(c,i.opt("signature"),95);add(c,txt("Authorised signatory",13,INK,true));}
    void ready(JSONObject i){ready(i,false);}
    void ready(JSONObject i,boolean newlySavedInvoice){
        if(i==null||a.isFinishing())return;
        android.app.Dialog d=new android.app.Dialog(a);
        LinearLayout outer=col();bg(outer,WHITE,24);outer.setClipToOutline(true);
        LinearLayout top=col();bg(top,NAVY,20);top.setPadding(dp(18),dp(16),dp(18),dp(16));
        add(top,txt("✓  "+(quote(i)?"QUOTATION READY":"BILL READY"),13,GOLD,true));
        add(top,txt(billMoney(i,new Totals(i).total),30,WHITE,true));add(top,txt(str(i,"number")+"  ·  "+str(i,"date"),13,0xffdbe7f6,false));add(top,txt(str(sub(i,"customer"),"name"),15,WHITE,false));add(outer,top);
        ScrollView scroll=new ScrollView(a);LinearLayout content=col();content.setPadding(dp(14),dp(12),dp(14),dp(12));scroll.addView(content);
        add(content,txt("Your document has been saved.",14,MUTED,false));gap(content,8);
        btn(content,"Template · "+BillTemplates.get(str(i,"template")).name,false,()->{d.dismiss();changeTemplate(i,true);});
        pair(content,"Download PDF",()->{d.dismiss();export(i,"save");},"Download JPG",()->{d.dismiss();export(i,"saveJpg");});btn(content,"Save to Google Drive",true,()->{d.dismiss();drive.saveBill(i);});
        pair(content,"Share PDF",()->{d.dismiss();export(i,"share");},"Share JPG",()->{d.dismiss();export(i,"shareJpg");});
        pair(content,"Print A4",()->{d.dismiss();export(i,"print");},"Preview bill",d::dismiss);
        btn(content,"Actual PDF preview",false,()->{d.dismiss();a.previewDocument(payload(i),"Bill preview");});
        pair(content,"Create new bill",()->{d.dismiss();newBill(str(i,"kind"));},"View all bills",()->{d.dismiss();show(quote(i)?"quotes":"invoices");if(newlySavedInvoice){
            // Wait for the ready dialog's window to detach, but never show on a different screen.
            postDelayed(()->{if("invoices".equals(screen)&&!editing&&!cloud.busy()&&!drive.busy())completionAds.afterBillListTransition();},250);
        }});
        btn(content,"Close",false,d::dismiss);
        int available=getResources().getDisplayMetrics().heightPixels;outer.addView(scroll,new LayoutParams(-1,Math.min(dp(390),(int)(available*0.46f))));
        LinearLayout ads=col();ads.setPadding(0,dp(8),0,dp(8));add(outer,ads);
        d.setContentView(outer);d.show();android.view.Window window=d.getWindow();if(window!=null){window.setBackgroundDrawableResource(android.R.color.transparent);int width=getResources().getDisplayMetrics().widthPixels;int height=getResources().getDisplayMetrics().heightPixels;window.setLayout(Math.min(width-dp(12),dp(520)),-2);if(outer.getHeight()>height*0.9f)window.setLayout(Math.min(width-dp(12),dp(520)),(int)(height*0.9f));}
        // Ad lives below separated actions, never inside the document or editor.
        AdBanner.attach(a,ads,"ready");
    }
    void changeTemplate(JSONObject invoice,boolean reopen){
        chooseTemplate(str(invoice,"template"),id->safe(()->{
            JSONObject next=copy(db());JSONObject target=find(arr(next,"invoices"),str(invoice,"id"));require(target!=null,"Bill no longer exists");put(target,"template",id);store.commit(next);show("preview");if(reopen)ready(bill());
        }));
    }
    void templateStudio(){title("Template Studio","3 free designs · 27 Premium designs");btn(body,"Default template · "+BillTemplates.get(str(db(),"defaultTemplate")).name,true,()->chooseTemplate(str(db(),"defaultTemplate"),id->safe(()->{JSONObject next=copy(db());put(next,"defaultTemplate",id);store.commit(next);show("templates");})));add(body,txt("New bills use the selected default. Existing bills keep their own template.",13,MUTED,false));gap(body,12);templateRows(body,"",str(db(),"defaultTemplate"),id->safe(()->{JSONObject next=copy(db());put(next,"defaultTemplate",id);store.commit(next);show("templates");}),false);}
    void chooseTemplate(String current,Sink apply){
        LinearLayout layout=col();layout.setPadding(dp(14),dp(8),dp(14),dp(8));EditText search=field(layout,"Search 30 templates","",TEXT);
        ScrollView scroll=new ScrollView(a);LinearLayout rows=col();scroll.addView(rows);layout.addView(scroll,new LayoutParams(-1,dp(360)));
        AlertDialog d=new AlertDialog.Builder(a).setTitle("Choose bill template").setView(layout).setNegativeButton("Close",null).create();
        Runnable render=()->{rows.removeAllViews();templateRows(rows,val(search),current,id->{d.dismiss();apply.accept(id);},true);};watch(search,v->render.run());render.run();d.show();
    }
    void templateRows(LinearLayout parent,String search,String current,Sink apply,boolean compact){
        String q=search.toLowerCase(Locale.ROOT);String category="";int count=0;
        for(BillTemplates.Design design:BillTemplates.ALL){if(!(design.name+" "+design.category).toLowerCase(Locale.ROOT).contains(q))continue;count++;
            if(!category.equals(design.category)){category=design.category;add(parent,txt(category.toUpperCase(Locale.ROOT),12,MUTED,true));gap(parent,6);}
            LinearLayout card=card(parent);LinearLayout band=row();band.setPadding(dp(10),dp(8),dp(10),dp(8));bg(band,design.layout==1||design.layout==4?design.deep:design.light,8);
            TextView name=txt(design.name+(freeTemplate(design.id)||cloud.isPremium()?"":"  · PRO")+(design.id.equals(BillTemplates.get(current).id)?"  ✓":""),15,design.layout==1||design.layout==4?WHITE:design.deep,true);weight(band,name);View swatch=new View(a);bg(swatch,design.accent,4);band.addView(swatch,new LayoutParams(dp(18),dp(18)));add(card,band);gap(card,6);
            add(card,txt("A4 · GST / Non-GST · PDF / JPG",12,MUTED,false));gap(card,6);
            pair(card,freeTemplate(design.id)||cloud.isPremium()?"Apply":"Unlock",()->{if(freeTemplate(design.id)||premiumRequired("Premium templates"))apply.accept(design.id);},"Preview",()->a.previewDocument(BillTemplates.sample(design.id),design.name+" · Sample")); 
        }
        if(count==0)add(parent,txt("No matching templates",14,MUTED,false));
    }
    void lines(LinearLayout c,JSONArray values){for(int j=0;j<values.length();j++)add(c,txt(values.optString(j),13,MUTED,false));}
    void export(JSONObject i,String action){if("print".equals(action)&&!premiumRequired("Print A4"))return;if(str(sub(i,"business"),"name").isEmpty()){a.tell("Add shop name first");return;}a.handlePdf(payload(i).toString(),action);}
    void duplicate(JSONObject i,boolean convert){if(!canStartBill())return;draft=copy(i);if(!cloud.isPremium()&&!freeTemplate(str(draft,"template")))put(draft,"template","saffron");draft.remove("signature");draft.remove("stockMoves");put(draft,"id",id());if(convert)put(draft,"kind","standard");String prefix=quote(draft)?"QT":str(sub(db(),"business"),"prefix");put(draft,"number",(prefix.isEmpty()?"INV":prefix)+"-"+String.format(Locale.US,"%04d",db().optLong("next",1)));put(draft,"date",today());put(draft,"dueDate","");put(draft,"paid",0);editing=true;show("edit");}
    void payment(JSONObject i){LinearLayout l=col();l.setPadding(dp(16),0,dp(16),0);EditText e=field(l,"Additional received amount "+NativeStore.currency(i),quantity(new Totals(i).due),NUM);AlertDialog d=new AlertDialog.Builder(a).setTitle("Record payment").setMessage(i.has("signature")?"Changing payment removes the existing signature.":"Enter payment received.").setView(l).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->safe(()->{double amount=valNum(e);require(amount>0&&amount<=new Totals(i).due,"Invalid payment amount");JSONObject next=copy(db()),x=find(arr(next,"invoices"),str(i,"id"));put(x,"paid",round(new Totals(i).paid+amount));x.remove("signature");store.commit(next);d.dismiss();show("preview");})));d.show();}
    void directory(boolean customer){title(customer?"Customers":"Products & services",customer?"Manage contacts":"Manage reusable catalogue");pair(body,customer?"Add customer":"Add product",()->directoryDialog(customer,null,false),customer?"Customer ledger":"Inventory",()->show(customer?"ledger":"inventory"));EditText q=field(body,"Search records","",TEXT);LinearLayout list=col();add(body,list);Runnable update=()->{list.removeAllViews();JSONArray a=arr(db(),customer?"customers":"products");String term=val(q).toLowerCase(Locale.ROOT);for(int j=0;j<a.length();j++){JSONObject x=a.optJSONObject(j);if(!(str(x,"name")+" "+str(x,"phone")+" "+str(x,"sku")+" "+str(x,"hsn")+" "+str(x,"category")).toLowerCase(Locale.ROOT).contains(term))continue;LinearLayout c=card(list);add(c,txt(str(x,"name"),17,INK,true));add(c,txt(customer?str(x,"phone")+" · "+str(x,"address"):productMoney(x,n(x,"rate"))+" · "+str(x,"unit")+" · SKU "+str(x,"sku"),13,MUTED,false));pair(c,"Edit",()->directoryDialog(customer,x,false),"Delete",()->confirm("Delete record?","Saved bills remain unchanged.",()->safe(()->{JSONObject next=copy(db());if(!customer){JSONArray bills=arr(next,"invoices");for(int k=0;k<bills.length();k++)require(find(arr(bills.optJSONObject(k),"stockMoves"),str(x,"id"))==null,"Product linked to stock history");}remove(arr(next,customer?"customers":"products"),str(x,"id"));store.commit(next);show(screen);})));}
        };watch(q,v->update.run());update.run();}
    void directoryDialog(boolean customer,JSONObject existing,boolean addToBill){JSONObject x=existing==null?(customer?customer():blankProduct()):copy(existing);if(!x.has("id"))put(x,"id",id());if(!customer&&existing==null)put(x,"currency",addToBill&&draft!=null?NativeStore.currency(draft):workspaceCurrency());LinearLayout l=col();l.setPadding(dp(16),dp(8),dp(16),dp(8));if(customer)customerFields(l,x);else{bind(l,"Product name *",x,"name",TEXT);bindNumber(l,"Selling price "+NativeStore.currency(x),x,"rate");bindNumber(l,"GST %",x,"gst");bindNumber(l,"Discount %",x,"discount");bind(l,"HSN / SAC",x,"hsn",TEXT);bind(l,"SKU / barcode",x,"sku",TEXT);bind(l,"Category",x,"category",TEXT);bind(l,"Unit",x,"unit",TEXT);}ScrollView s=new ScrollView(a);s.addView(l);AlertDialog d=new AlertDialog.Builder(a).setTitle(customer?"Customer details":"Product details").setView(s).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->safe(()->{require(!str(x,"name").isEmpty(),"Name required");if(!customer){require(n(x,"gst")<=100&&n(x,"discount")<=100,"Invalid percentage");}JSONObject next=copy(db());upsert(arr(next,customer?"customers":"products"),x);store.commit(next);d.dismiss();if(addToBill){JSONObject p=copy(x);put(p,"productId",str(x,"id"));put(p,"qty",1);arr(draft,"items").put(p);show("edit");}else show(screen);})));d.show();}
    void productStudio(){title("Product Bill Studio","Retail and wholesale billing");btn(body,"+ New product bill",true,()->newBill("product"));btn(body,"Manage catalogue",false,()->show("products"));btn(body,"Search product & start bill",false,()->pick("products",x->{if(!canStartBill())return;newBill("product");if(!editing||draft==null)return;put(draft,"currency",NativeStore.currency(x));JSONObject p=copy(x);put(p,"productId",str(x,"id"));put(p,"qty",1);if(!p.has("discount"))put(p,"discount",0);arr(draft,"items").put(p);show("edit");}));documentList("product");}
    void documentList(String kind){JSONArray a=arr(db(),"invoices");for(int j=a.length()-1;j>=0;j--){JSONObject i=a.optJSONObject(j);if(!kind.equals(str(i,"kind")))continue;btn(body,str(i,"number")+" · "+str(sub(i,"customer"),"name")+" · "+billMoney(i,new Totals(i).total),false,()->open(str(i,"id")));}}
    void quotes(){title("Quotations","Create estimates and convert to invoices");btn(body,"+ New quotation",true,()->newBill("quote"));documentList("quote");}
    void inventory(){title("Inventory & stock","Stock values in "+workspaceCurrency()+" only");btn(body,"Add product",true,()->directoryDialog(false,null,false));JSONArray products=arr(db(),"products");double cost=0,value=0;int tracked=0,low=0;for(int j=0;j<products.length();j++){JSONObject p=products.optJSONObject(j);if(p.has("stock")){tracked++;if(n(p,"stock")<=n(p,"lowStock"))low++;if(workspaceCurrency().equals(NativeStore.currency(p))){cost+=n(p,"stock")*n(p,"cost");value+=n(p,"stock")*n(p,"rate");}}}LinearLayout stats=card(body);add(stats,txt("Tracked "+tracked+" · Low stock "+low,17,INK,true));add(stats,txt("Stock cost "+money(cost)+" · Sales value "+money(value),14,MUTED,false));for(int j=0;j<products.length();j++){JSONObject p=products.optJSONObject(j);LinearLayout c=card(body);add(c,txt(str(p,"name"),17,INK,true));add(c,txt(p.has("stock")?quantity(n(p,"stock"))+" "+str(p,"unit")+(n(p,"stock")<=n(p,"lowStock")?" · LOW STOCK":""):"Not tracked",13,MUTED,false));btn(c,"Manage stock",false,()->stockDialog(p));}}
    void stockDialog(JSONObject p){LinearLayout l=col();l.setPadding(dp(16),0,dp(16),0);EditText q=field(l,"Current physical quantity",quantity(n(p,"stock")),NUM),low=field(l,"Low stock warning",quantity(n(p,"lowStock")),NUM),cost=field(l,"Cost per unit "+NativeStore.currency(p),quantity(n(p,"cost")),NUM);AlertDialog d=new AlertDialog.Builder(a).setTitle(str(p,"name")).setView(l).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->safe(()->{JSONObject next=copy(db()),x=find(arr(next,"products"),str(p,"id"));put(x,"stock",stockRound(valNum(q)));put(x,"lowStock",stockRound(valNum(low)));put(x,"cost",round(valNum(cost)));store.commit(next);d.dismiss();show("inventory");})));d.show();}
    void reports(){title("Sales reports","Invoice-date totals · "+workspaceCurrency()+" only");LinearLayout buttons=row();for(String p:new String[]{"today","week","month","all"}){TextView b=button(p,period.equals(p),()->{period=p;show("reports");});PremiumUi.selection(b,period.equals(p),false);if(buttons.getChildCount()>0)gap(buttons,4);weight(buttons,b);}add(body,buttons);gap(body,12);Calendar cal=Calendar.getInstance();cal.add(Calendar.DATE,-6);String week=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(cal.getTime()),now=today();double sales=0,paid=0,due=0,tax=0,discount=0;int count=0;Map<String,Double> days=new TreeMap<>(),products=new HashMap<>();JSONArray all=arr(db(),"invoices");for(int j=0;j<all.length();j++){JSONObject i=all.optJSONObject(j);String date=str(i,"date");if(quote(i)||!workspaceCurrency().equals(NativeStore.currency(i))||(!period.equals("all")&&(date.compareTo(now)>0||!(period.equals("today")?date.equals(now):period.equals("week")?date.compareTo(week)>=0:date.startsWith(now.substring(0,7))))))continue;Totals t=new Totals(i);count++;sales+=t.total;paid+=t.paid;due+=t.due;tax+=t.tax;discount+=t.discount;days.put(date,(days.containsKey(date)?days.get(date):0)+t.total);JSONArray items=arr(i,"items");for(int k=0;k<items.length();k++){String name=str(items.optJSONObject(k),"name");products.put(name,(products.containsKey(name)?products.get(name):0)+n(t.lines.optJSONObject(k),"base"));}}LinearLayout c=card(body);for(String line:new String[]{"Sales "+money(sales),"Received "+money(paid),"Outstanding "+money(due),"GST "+money(tax),"Discounts "+money(discount),"Bills "+count})add(c,txt(line,17,INK,true));c=card(body);add(c,txt("Daily sales",18,INK,true));double max=1;for(double v:days.values())max=Math.max(max,v);for(Map.Entry<String,Double> e:days.entrySet()){add(c,txt(e.getKey()+" · "+money(e.getValue()),13,INK,false));ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);bar.setProgress((int)(1000*e.getValue()/max));add(c,bar);}c=card(body);add(c,txt("Top products · net of GST",18,INK,true));ArrayList<Map.Entry<String,Double>> sorted=new ArrayList<>(products.entrySet());Collections.sort(sorted,(x,y)->Double.compare(y.getValue(),x.getValue()));for(int k=0;k<Math.min(20,sorted.size());k++)add(c,txt(sorted.get(k).getKey()+" · "+money(sorted.get(k).getValue()),14,INK,false));add(body,txt("Received amounts reflect cumulative payments on bills in this period, not a cash-flow report.",12,MUTED,false));}
    void profile(){title("Business profile","Saved shop branding and invoice details");JSONObject b=copy(sub(db(),"business"));LinearLayout c=card(body);shopFields(c,b);bind(c,"Bill prefix",b,"prefix",TEXT);btn(c,"Save profile",true,()->safe(()->{require(!str(b,"name").isEmpty(),"Shop name required");JSONObject next=copy(db());put(next,"business",b);store.commit(next);a.tell("Profile saved");show("settings");}));}
    interface SignatureChoice {void apply(Object value);}
    void signaturePreview(LinearLayout parent,Object value,int height){
        if(value instanceof String){
            Bitmap bitmap=SignatureImage.decode((String)value);
            if(bitmap!=null){ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_START);image.setContentDescription("Uploaded signature");image.setImageBitmap(bitmap);parent.addView(image,new LayoutParams(-1,dp(height)));}
        }else if(value instanceof JSONArray){parent.addView(new SignaturePad(a,(JSONArray)value,false),new LayoutParams(-1,dp(height)));}
    }
    void signatureScreen(){
        title("Saved signature","Draw or upload a JPG / PNG signature. Not a DSC.");
        LinearLayout c=card(body);
        if(db().has("defaultSignature"))signaturePreview(c,db().opt("defaultSignature"),100);
        else add(c,txt("No saved signature yet",14,MUTED,false));
        btn(c,"Create / edit saved signature",true,()->sign(null,true));
        add(c,txt("Reuse your saved signature on a bill after reviewing it.",12,MUTED,false));
    }
    void sign(JSONObject i,boolean global){
        LinearLayout l=col();l.setPadding(dp(16),dp(8),dp(16),dp(8));
        Object initial=global?db().opt("defaultSignature"):i.opt("signature");
        String[] selected={null};
        boolean[] loading={false};
        add(l,txt("SIGNATURE METHOD",12,ORANGE,true));
        add(l,txt("Draw by hand or choose an existing image",14,INK,false));
        gap(l,8);
        FrameLayout frame=new FrameLayout(a);bg(frame,0xfffffdf7,12);
        SignaturePad pad=new SignaturePad(a,new JSONArray(),true);
        ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setContentDescription("Signature image preview");image.setPadding(dp(8),dp(8),dp(8),dp(8));
        frame.addView(pad,new FrameLayout.LayoutParams(-1,-1));frame.addView(image,new FrameLayout.LayoutParams(-1,-1));
        l.addView(frame,new LayoutParams(-1,dp(155)));gap(l,8);
        TextView status=txt("",12,MUTED,false);add(l,status);
        // Keep only one active signature format; switching never changes the stored bill until Save.
        SignatureChoice set=value->{
            selected[0]=value instanceof String?(String)value:null;
            Bitmap bitmap=selected[0]==null?null:SignatureImage.decode(selected[0]);
            if(bitmap==null)selected[0]=null;
            image.setImageBitmap(bitmap);
            image.setVisibility(selected[0]==null?GONE:VISIBLE);
            pad.setVisibility(selected[0]==null?VISIBLE:GONE);
            pad.replace(value instanceof JSONArray?(JSONArray)value:new JSONArray());
            status.setText(selected[0]==null?"Draw your signature in the area above":"Image selected • preview ready");
        };
        set.apply(initial);
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);scroll.addView(l);
        AlertDialog d=new AlertDialog.Builder(a).setTitle("Authorised signature").setView(scroll).setNegativeButton("Cancel",null).setNeutralButton("Remove",null).setPositiveButton("Save",null).create();
        btn(l,"Choose file (JPG / PNG)",true,()->{
            if(loading[0])return;loading[0]=true;
            status.setText("Selecting signature image…");d.getButton(-1).setEnabled(false);
            a.chooseSignature(value->{if(!d.isShowing())return;loading[0]=false;d.getButton(-1).setEnabled(true);
                if(value!=null)set.apply(value);else status.setText(selected[0]==null?"Draw your signature in the area above":"Image selected • preview ready");
            });
        });
        btn(l,"Draw signature",false,()->{if(!loading[0]&&selected[0]!=null)set.apply(null);});
        pair(l,"Clear",()->{if(!loading[0])set.apply(null);},"Undo",()->{if(!loading[0]&&selected[0]==null)pad.undo();});
        if(!global&&db().has("defaultSignature"))btn(l,"Use saved signature",false,()->{if(!loading[0])set.apply(db().opt("defaultSignature"));});
        add(l,txt("JPG / PNG up to 8 MB. Transparent PNG recommended. Only use signatures you are authorised to use. Not a cryptographic PDF signature.",12,MUTED,false));
        d.setOnShowListener(v->{
            d.getButton(-1).setOnClickListener(w->safe(()->{
                if(loading[0])return;
                require(selected[0]!=null||pad.valid(),"Draw or choose a signature first");
                saveSignature(i,global,selected[0]!=null?selected[0]:pad.strokes);d.dismiss();show(screen);
            }));
            d.getButton(-3).setOnClickListener(w->confirm("Remove signature?","Exported copies will not change.",()->safe(()->{saveSignature(i,global,null);d.dismiss();show(screen);})));
        });d.show();
    }
    void saveSignature(JSONObject i,boolean global,Object value)throws Exception{
        JSONObject next=copy(db());JSONObject target=global?next:find(arr(next,"invoices"),str(i,"id"));
        require(target!=null,"Bill no longer exists");
        String k=global?"defaultSignature":"signature";
        if(value==null)target.remove(k);else put(target,k,value instanceof JSONArray?new JSONArray(value.toString()):value);
        store.commit(next);
    }
    void backup(){title("Backup & restore","Protect your billing workspace");LinearLayout c=card(body);add(c,txt("Account cloud backup",19,INK,true));add(c,txt(cloud.description(),13,MUTED,false));btn(c,"Cloud account · Login / Signup",true,()->show("cloudaccount"));LinearLayout d=card(body);add(d,txt("Google Drive / local backup",19,INK,true));add(d,txt("Connect Drive for direct PDF export and optional automatic bill backup. Manual file picker remains available.",13,MUTED,false));btn(d,"Google Drive Studio",true,()->show("drivesettings"));btn(d,"Save backup to Drive / Files",true,()->a.saveNativeBackup(db().toString()));btn(d,"Restore from Drive / Files",false,()->a.pickBackup());add(d,txt("Restore replaces current records after confirmation. Keep backups private.",13,MUTED,false));}
    void currencySettings(){
        title("Currency Studio","Choose the default for new bills, products and reports");
        LinearLayout c=card(body);add(c,txt("Current currency · "+workspaceCurrency(),20,INK,true));
        add(c,txt("Existing invoices and catalogue prices retain their original currency. Reports and dashboard totals include only the selected currency. No exchange-rate conversion is performed.",13,MUTED,false));
        btn(c,"Choose currency",true,()->new AlertDialog.Builder(a).setTitle("Default billing currency").setSingleChoiceItems(currencyLabels(),Arrays.asList(CURRENCIES).indexOf(workspaceCurrency()),(d,w)->safe(()->{JSONObject next=copy(db());put(next,"currency",CURRENCIES[w]);store.commit(next);d.dismiss();show("currencysettings");})).setNegativeButton("Cancel",null).show());
    }
    String[] currencyLabels(){String[] labels=new String[CURRENCIES.length];for(int j=0;j<labels.length;j++){String code=CURRENCIES[j];labels[j]=code+" · "+java.util.Currency.getInstance(code).getDisplayName(Locale.ENGLISH);}return labels;}
    void chooseBillCurrency(){if(arr(draft,"items").length()>0||n(draft,"paid")>0){a.tell("Choose the currency before adding items or payments. Existing values cannot be converted automatically.");return;}new AlertDialog.Builder(a).setTitle("Invoice currency").setSingleChoiceItems(currencyLabels(),Arrays.asList(CURRENCIES).indexOf(NativeStore.currency(draft)),(d,w)->{put(draft,"currency",CURRENCIES[w]);d.dismiss();show("edit");}).setNegativeButton("Cancel",null).show();}
    void accountPopup(){accountPopup(false,cloud.lastEmail());}
    void accountPopup(boolean signup,String initialEmail){
        if(!CloudAccount.configured()||cloud.busy()||cloud.awaitingCode()){authAccountPage();return;}
        LinearLayout form=col();form.setPadding(dp(20),dp(16),dp(20),dp(16));
        LinearLayout hero=col();hero.setPadding(dp(18),dp(20),dp(18),dp(20));bg(hero,NAVY,20);
        TextView brand=txt("BILLNEXA  ·  CLOUD",14,GOLD,true);brand.setGravity(Gravity.CENTER);add(hero,brand);gap(hero,8);
        TextView heading=txt(signup?"Create your workspace":"Welcome back",26,WHITE,true);heading.setGravity(Gravity.CENTER);add(hero,heading);
        TextView tagline=txt("Your business. Your bills. Your account.",13,0xffd9e4f6,false);tagline.setGravity(Gravity.CENTER);add(hero,tagline);add(form,hero);gap(form,14);
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(a).setView(scroll).create();
        final EditText[] emailRef=new EditText[1];
        LinearLayout authTabs=row();bg(authTabs,0xffeef1f6,16);authTabs.setPadding(dp(4),dp(4),dp(4),dp(4));
        TextView signInTab=button("Sign in",!signup,()->{if(signup){String e=val(emailRef[0]);dialog.dismiss();accountPopup(false,e);}});
        TextView createTab=button("Create account",signup,()->{if(!signup){String e=val(emailRef[0]);dialog.dismiss();accountPopup(true,e);}});
        PremiumUi.selection(signInTab,!signup,false);PremiumUi.selection(createTab,signup,false);
        weight(authTabs,signInTab);gap(authTabs,5);weight(authTabs,createTab);add(form,authTabs);gap(form,8);
        gap(form,14);add(form,txt(signup?"Create your free account":"Sign in to BillNexa",21,INK,true));
        add(form,txt(signup?"Verify your email to protect cloud backups.":"Access your saved cloud backups.",13,MUTED,false));
        EditText email=field(form,"Email address",initialEmail,TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);emailRef[0]=email;email.setSingleLine(true);
        EditText password=field(form,"Password (8+ characters)","",TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);password.setSingleLine(true);
        EditText repeat=signup?field(form,"Confirm password","",TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD):null;if(repeat!=null)repeat.setSingleLine(true);
        CheckBox reveal=new CheckBox(a);reveal.setText("Show password");reveal.setOnCheckedChangeListener((v,on)->{
            android.text.method.TransformationMethod method=on?android.text.method.HideReturnsTransformationMethod.getInstance():android.text.method.PasswordTransformationMethod.getInstance();password.setTransformationMethod(method);password.setSelection(password.length());if(repeat!=null){repeat.setTransformationMethod(method);repeat.setSelection(repeat.length());}
        });add(form,reveal);
        if(android.os.Build.VERSION.SDK_INT>=26){email.setAutofillHints("emailAddress");password.setAutofillHints(signup?"newPassword":"password");if(repeat!=null)repeat.setAutofillHints("newPassword");}
        gap(form,8);btn(form,signup?"Create account & verify email":"Secure sign in",true,()->{
            String e=val(email),p=password.getText().toString();
            if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()){email.setError("Enter a valid email address");return;}
            if(p.length()<8){password.setError("Use at least 8 characters");return;}
            if(repeat!=null&&!p.equals(repeat.getText().toString())){repeat.setError("Passwords do not match");return;}
            dialog.dismiss();authAccountPage();cloud.login(e,p,signup);
        });
        if(!signup)btn(form,"Forgot password?",false,()->{
            String e=val(email);if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()){email.setError("Enter your account email first");return;}
            dialog.dismiss();authAccountPage();cloud.openCode(e,true);cloud.requestRecovery(e);
        });
        btn(form,"Already received a verification code?",false,()->{
            String e=val(email);if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()){email.setError("Enter your account email first");return;}
            dialog.dismiss();authAccountPage();cloudCodeDialog(false,e);
        });
        btn(form,premiumAuthPending?"Back to plans":"Continue offline",false,()->{dialog.dismiss();cancelPremiumAuth();});
        dialog.setOnCancelListener(x->cancelPremiumAuth());
        add(form,txt("Cloud backup is optional. Your local bills stay on this device unless you restore or delete them.",12,MUTED,false));
        btn(form,"Privacy Policy",false,()->{premiumAuthPending=false;dialog.dismiss();navigate("privacy");});dialog.show();
    }
    void driveSettings(){
        title("Google Drive Studio","Your bills, safely backed up");
        if(!cloud.isPremium()){LinearLayout locked=card(body);add(locked,txt("★ Premium tool",22,INK,true));add(locked,txt("Direct Drive connection, PDF uploads and automatic backups are included with Premium. Existing Drive files remain yours.",14,MUTED,false));btn(locked,"View Premium plans",true,()->premiumPopup(""));if(drive.connected()&&!drive.busy())btn(locked,"Disconnect existing Drive",false,drive::disconnect);else if(drive.remembersAccount()&&!drive.busy())btn(locked,"Forget saved Drive connection",false,drive::forget);btn(locked,"Open Google Drive",false,()->a.openExternal("https://drive.google.com/"));btn(locked,"Restore existing backup from Files",false,()->a.pickBackup());return;}
        LinearLayout hero=card(body);bg(hero,NAVY,18);add(hero,txt("BILLNEXA · DRIVE",13,GOLD,true));add(hero,txt(drive.connected()?"Drive connected":"Connect Google Drive",24,WHITE,true));add(hero,txt(drive.connected()?drive.account():"Save PDF bills and full workspace backups to your own Drive.",14,0xffd9e4f6,false));
        LinearLayout c=card(body);add(c,txt(drive.description(),14,INK,true));add(c,txt("Last saved: "+drive.lastSaved(),13,MUTED,false));
        if(drive.busy()){add(c,txt("Google Drive operation in progress…",13,MUTED,false));btn(c,"Back to billing",false,()->show("home"));return;}
        if(!drive.connected()){btn(c,"Connect Google Drive",true,drive::connect);if(drive.remembersAccount())btn(c,"Forget saved Drive connection",false,drive::forget);}
        else{
            btn(c,"Backup all records now",true,drive::backupNow);btn(c,"Restore latest Drive backup",false,drive::restoreLatest);
            btn(c,drive.automatic()?"Pause automatic bill backup":"Enable automatic bill backup",false,()->{if(drive.automatic())drive.disableAuto();else drive.enableAuto();});
            btn(c,"Open BillNexa folder",false,drive::openFolder);
            btn(c,"Disconnect Drive",false,()->confirm("Disconnect Google Drive?","Automatic backup stops. Existing files stay in Drive. To revoke Google permissions completely, use Google Account connections.",drive::disconnect));
        }
        add(c,txt("Drive attempts to reconnect to the same authorized account when you reopen the app. Automatic uploads remain paused until enabled again. Google may request permission again. The app accesses only files authorized through Google Drive's file scope. Direct uploads support files up to 5 MB.",12,MUTED,false));
        btn(body,"Manage Google permissions",false,()->a.openExternal("https://myaccount.google.com/connections"));
        btn(body,"Manual backup / restore",false,()->show("backupsettings"));
    }
    void cloudAccount(){title("BillNexa Cloud","Secure account · Billing workspace");LinearLayout hero=card(body);bg(hero,NAVY,18);add(hero,txt("BILLNEXA  ·  CLOUD",13,GOLD,true));add(hero,txt("Your bills. Your account.",24,WHITE,true));add(hero,txt("Recover saved records after reinstalling BillNexa.",14,0xffd9e4f6,false));LinearLayout c=card(body);add(c,txt(cloud.description(),14,INK,true));if(!CloudAccount.configured()){add(c,txt("Cloud service is not configured in this build. Use Drive backup until it is available.",14,MUTED,false));btn(c,"Drive backup",true,()->show("backupsettings"));return;}if(cloud.busy()){add(c,txt("Cloud request in progress…",14,MUTED,false));return;}if(cloud.awaitingCode()){verificationPanel(c);btn(body,"Privacy Policy",false,()->show("privacy"));return;}if(!cloud.signedIn()){EditText email=field(c,"Email address",cloud.lastEmail(),TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),pass=field(c,"Password","",TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);pass.setSingleLine(true);add(c,txt("Use your verified email. Passwords are not stored. Your encrypted session can restore sign-in after reopening.",12,MUTED,false));btn(c,"Login",true,()->cloud.login(val(email),pass.getText().toString(),false));btn(c,"Create account",false,()->accountPopup(true,val(email)));btn(c,"Verify email code",false,()->cloudCodeDialog(false,val(email)));btn(c,"Forgot password?",false,()->{String address=val(email);cloud.openCode(address,true);if(cloud.awaitingCode()&&cloud.recovering())cloud.requestRecovery(address);});btn(c,premiumAuthPending?"Back to plans":"Continue offline",false,()->{if(premiumAuthPending)cancelPremiumAuth();else show("home");});}else{btn(c,"Backup now",true,()->cloud.manualBackup());btn(c,"Restore latest backup",false,()->cloud.restore());btn(c,cloud.automatic()?"Pause automatic backup":"Enable automatic backup",false,()->{if(cloud.automatic())cloud.disableAuto();else cloud.enableAuto();});add(c,txt("Backup copies are not real-time multi-device sync. The latest saved snapshot can replace this device after confirmation. Automatic backup stops when the session ends.",12,MUTED,false));btn(c,"Sign out",false,()->confirm("Sign out?","Local bills stay on this device; the saved login is removed and automatic backups stop.",()->cloud.logout()));btn(c,"Delete my cloud backups",false,()->cloud.deleteBackups());btn(c,"Delete my cloud account",false,this::deleteAccountDialog);}btn(body,"Privacy Policy",false,()->show("privacy"));}
    void cloudCodeDialog(boolean recovery,String initialEmail){
        cloud.openCode(initialEmail,recovery);
    }
    void verificationPanel(LinearLayout c){
        final boolean recovery=cloud.recovering();
        final String email=cloud.codeEmail();
        LinearLayout badge=col();badge.setPadding(dp(14),dp(14),dp(14),dp(14));bg(badge,0xffe6edf6,14);
        TextView step=txt(recovery?"ACCOUNT RECOVERY":"STEP 2 OF 2  ·  EMAIL VERIFICATION",12,INK,true);step.setGravity(Gravity.CENTER);add(badge,step);
        TextView icon=txt("✉",36,NAVY,true);icon.setGravity(Gravity.CENTER);add(badge,icon);add(c,badge);gap(c,14);
        add(c,txt(recovery?"Reset your password":"Check your email",24,INK,true));
        add(c,txt(email,15,INK,true));
        add(c,txt(recovery?"Request a recovery code and enter it with your new password.":"Enter the one-time code sent to this email. Use the newest code.",14,MUTED,false));
        gap(c,8);
        EditText code=field(c,"Verification code (OTP)","",android.text.InputType.TYPE_CLASS_NUMBER);
        code.setSingleLine(true);code.setHint("00000000");code.setTextSize(24);code.setGravity(Gravity.CENTER);
        code.setLetterSpacing(0.06f);code.setMinHeight(dp(64));code.setTypeface(android.graphics.Typeface.MONOSPACE);
        if(android.os.Build.VERSION.SDK_INT>=26)code.setAutofillHints("emailOTP");
        code.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
        code.setContentDescription("Email verification code, enter all eight digits");
        add(c,txt("Enter all 8 digits, including any digit on the next line in your email.",13,MUTED,false));
        btn(c,"Paste verification code",false,()->{
            android.content.ClipboardManager clipboard=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
            if(clipboard==null||!clipboard.hasPrimaryClip()){a.tell("Copy the code from your email first");return;}
            ClipData clip=clipboard.getPrimaryClip();if(clip==null||clip.getItemCount()==0)return;
            CharSequence text=clip.getItemAt(0).getText();if(text==null){code.setError("Copy only the email code");return;}
            String digits=text.toString().replaceAll("[\\s\\u00A0\\u2007\\u202F\\u200B]+","");
            if(!digits.matches("[0-9]{8}")){code.setError("Copy all 8 digits only, without other text");return;}
            code.setText(digits);code.setSelection(digits.length());code.setError(null);
        });
        EditText password=recovery?field(c,"New password (8+ characters)","",TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD):null;
        if(password!=null)password.setSingleLine(true);
        EditText repeat=recovery?field(c,"Confirm new password","",TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD):null;
        if(repeat!=null)repeat.setSingleLine(true);
        TextView submit=button(recovery?"Reset password":"Verify & continue",true,()->{
            if(!val(code).matches("[0-9]{8}")){code.setError("Enter all 8 digits of the newest code");return;}
            if(recovery){
                String p=password.getText().toString();
                if(p.length()<8){password.setError("At least 8 characters");return;}
                if(!p.equals(repeat.getText().toString())){repeat.setError("Passwords do not match");return;}
                cloud.resetPassword(email,val(code),p);
            }else cloud.verifyEmail(email,val(code));
        });add(c,submit);gap(c,10);
        TextView resend=button(recovery?"Send recovery code":"Resend verification code",false,()->{if(recovery)cloud.requestRecovery(email);else cloud.resendVerification(email);});
        add(c,resend);gap(c,8);
        final String resendTitle=recovery?"Send recovery code":"Resend verification code";
        final Runnable countdown=new Runnable(){public void run(){if(!resend.isAttachedToWindow()||!"cloudaccount".equals(screen)||!cloud.awaitingCode())return;long seconds=cloud.resendSeconds();resend.setEnabled(seconds==0);resend.setAlpha(seconds==0?1f:0.55f);resend.setText(seconds==0?resendTitle:"Request new code in "+seconds+"s");if(seconds>0)resend.postDelayed(this,1000);}};
        resend.post(countdown);
        add(c,txt("Didn't receive it? Check Inbox and Spam. Never share your security code.",13,MUTED,false));gap(c,8);
        btn(c,"Change email / Back to login",false,()->{cloud.cancelCode();accountPopup(false,cloud.lastEmail());});
        btn(c,premiumAuthPending?"Back to plans":"Continue offline",false,()->{if(premiumAuthPending)cancelPremiumAuth();else show("home");});
    }
    void deleteAccountDialog(){
        if(!cloud.canUseSession())return;
        LinearLayout form=col();form.setPadding(dp(20),dp(12),dp(20),dp(12));
        add(form,txt("Permanently delete account",22,INK,true));
        add(form,txt("This removes your BillNexa Cloud account and its Supabase backups. Local bills, downloaded files and Google Drive copies are not deleted. Export anything you need first. This cannot be undone.",14,MUTED,false));
        EditText pass=field(form,"Current password","",TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);pass.setSingleLine(true);
        EditText confirmText=field(form,"Type DELETE to confirm","",TEXT);
        ScrollView scroll=new ScrollView(a);scroll.addView(form);
        AlertDialog d=new AlertDialog.Builder(a).setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Delete account",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            if(!"DELETE".equals(val(confirmText))){confirmText.setError("Type DELETE exactly");return;}
            if(pass.length()==0){pass.setError("Enter your current password");return;}
            if(!cloud.canUseSession()||drive.busy()){a.tell("Finish current operations first");return;}
            String password=pass.getText().toString();d.dismiss();cloud.deleteAccount(password,"DELETE");
        }));d.show();
    }
    java.io.File rescueFile(){return new java.io.File(a.getNoBackupFilesDir(),"pre-restore.json");}
    void saveRescue()throws Exception{
        android.util.AtomicFile file=new android.util.AtomicFile(rescueFile());
        java.io.FileOutputStream out=file.startWrite();
        try{out.write(db().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));file.finishWrite(out);}
        catch(Exception e){file.failWrite(out);throw e;}
    }
    String snapshotSummary(JSONObject x){
        return arr(x,"invoices").length()+" bills / quotations · "+arr(x,"customers").length()+" customers · "+arr(x,"products").length()+" products";
    }
    void membershipChanged(){
        if(cloud.isPremium())drive.resume();else if(drive.automatic())drive.disableAuto();
        if(!editing&&("premium".equals(screen)||"cloudaccount".equals(screen)||"drivesettings".equals(screen)||AdBanner.eligible(screen)||"settings".equals(screen)))show(screen);
    }
    private android.app.Dialog premiumDialog;
    private boolean premiumYearly=true,premiumAuthPending=false;
    private String premiumAuthOrigin="home",premiumAuthReason="";
    private void openPremiumAuth(String reason){
        premiumAuthPending=true;premiumAuthOrigin=screen;premiumAuthReason=reason==null?"":reason;
        accountPopup();
    }
    private void cancelPremiumAuth(){
        if(!premiumAuthPending)return;
        premiumAuthPending=false;String origin=premiumAuthOrigin;
        if("cloudaccount".equals(screen))show(origin);
        premiumPopup(premiumAuthReason);
    }
    void authAccountPage(){if(premiumAuthPending)show("cloudaccount");else navigate("cloudaccount");}
    boolean resumePremiumAfterAuth(){
        if(!premiumAuthPending||!cloud.signedIn())return false;
        premiumAuthPending=false;
        if("cloudaccount".equals(screen))show(premiumAuthOrigin);
        post(()->premiumPopup(premiumAuthReason.isEmpty()?"You're signed in. Continue with your selected plan.":premiumAuthReason));
        return true;
    }
    void paypalResult(String plan,String message,boolean refreshOnly,boolean opened){
        if(refreshOnly||opened)return;
        if("monthly".equals(plan)||"yearly".equals(plan))premiumYearly="yearly".equals(plan);
        if(premiumDialog==null||!premiumDialog.isShowing())premiumPopup("");
        new AlertDialog.Builder(a).setTitle("PayPal checkout").setMessage(message).setPositiveButton("OK",null).show();
    }
    private void premiumText(LinearLayout parent,String value,int size,int color,boolean bold){add(parent,txt(value,size,color,bold));}
    private void premiumOutline(View v,boolean selected){
        GradientDrawable shape=new GradientDrawable();shape.setColor(selected?0xff223e62:0xff142741);shape.setCornerRadius(dp(16));shape.setStroke(dp(selected?2:1),selected?GOLD:0xff41536e);if(v.isClickable())v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),shape,null));else v.setBackground(shape);
    }
    void premiumPopup(String reason){
        if(premiumDialog!=null&&premiumDialog.isShowing())return;
        final android.app.Dialog d=new android.app.Dialog(a);
        premiumDialog=d;d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout root=col();root.setPadding(dp(16),dp(14),dp(16),dp(14));
        GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff07162e,0xff142f50,0xff091a32});gradient.setCornerRadius(dp(26));root.setBackground(gradient);
        LinearLayout top=row();weight(top,txt("BILLNEXA  /  PRO",13,GOLD,true));TextView close=txt("×",28,WHITE,true);close.setGravity(Gravity.CENTER);close.setContentDescription("Close Premium");close.setFocusable(true);close.setOnClickListener(v->d.dismiss());top.addView(close,new LayoutParams(dp(44),dp(44)));add(root,top);
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);LinearLayout content=col();content.setPadding(0,0,0,dp(10));scroll.addView(content,new android.widget.ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LayoutParams(-1,0,1));
        premiumText(content,cloud.isPremium()?"Your Premium workspace":"Unlock your business potential",28,WHITE,true);
        premiumText(content,cloud.isPremium()?cloud.premiumStatus():"One membership. Every professional tool.",14,0xffbdcee5,false);
        if(reason!=null&&!reason.isEmpty()){gap(content,8);premiumText(content,reason,13,GOLD,true);}
        if(!cloud.isPremium()){
            gap(content,10);LinearLayout usage=col();premiumOutline(usage,false);usage.setPadding(dp(12),dp(8),dp(12),dp(8));premiumText(usage,"FREE TODAY   ·   "+dailyLimit.remaining()+" / 3 bills remaining",13,WHITE,true);android.widget.ProgressBar bar=new android.widget.ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(3);bar.setProgress(3-dailyLimit.remaining());bar.setProgressTintList(ColorStateList.valueOf(GOLD));add(usage,bar);add(content,usage);
        }
        gap(content,12);
        for(String benefit:new String[]{"Unlimited bills & quotations","Google Drive and automatic backup","Print A4 · 30 professional templates","No banner or full-screen ads"}){LinearLayout line=row();TextView tick=txt("✓",18,GOLD,true);line.addView(tick,new LayoutParams(dp(30),-2));weight(line,txt(benefit,14,WHITE,true));add(content,line);}
        gap(content,12);
        final boolean[] yearly={premiumYearly};
        TextView cta=button(cloud.isPremium()?"Refresh membership":"Continue with PayPal  ·  $14.99/year",true,()->{});
        if(!cloud.isPremium()){
            premiumText(content,"CHOOSE YOUR MEMBERSHIP",12,GOLD,true);gap(content,6);
            LinearLayout plans=row(),monthly=col(),annual=col();
            monthly.setPadding(dp(10),dp(10),dp(10),dp(10));annual.setPadding(dp(10),dp(10),dp(10),dp(10));
            premiumText(monthly,"MONTHLY",11,0xffbdcee5,true);premiumText(monthly,"$1.99",25,WHITE,true);premiumText(monthly,"Every month",12,0xffbdcee5,false);
            premiumText(annual,"YEARLY · SAVE 37%",11,GOLD,true);premiumText(annual,"$14.99",25,WHITE,true);premiumText(annual,"Every year",12,0xffbdcee5,false);
            weight(plans,monthly);gap(plans,8);weight(plans,annual);add(content,plans);
            Runnable select=()->{monthly.setSelected(!yearly[0]);annual.setSelected(yearly[0]);premiumOutline(monthly,!yearly[0]);premiumOutline(annual,yearly[0]);cta.setText(cloud.signedIn()?(yearly[0]?"Continue with PayPal · $14.99/year":"Continue with PayPal · $1.99/month"):"Sign in to continue");};
            monthly.setFocusable(true);annual.setFocusable(true);monthly.setContentDescription("Monthly 1.99 US dollars");annual.setContentDescription("Yearly 14.99 US dollars");monthly.setOnClickListener(v->{yearly[0]=false;premiumYearly=false;select.run();});annual.setOnClickListener(v->{yearly[0]=true;premiumYearly=true;select.run();});select.run();
            gap(content,8);premiumText(content,"Automatically renews until cancelled. International PayPal payments only; Indian domestic payments unavailable.",12,0xffbdcee5,false);
        }
        gap(content,10);
        btn(content,"Restore / refresh membership",false,()->{if(!cloud.signedIn()){d.dismiss();openPremiumAuth(reason);}else cloud.paypalCheckout("",true);});
        btn(content,"Manage or cancel subscription",false,()->a.openExternal("https://www.paypal.com/myaccount/autopay/"));
        btn(content,"Check PayPal connection",false,()->{if(!cloud.signedIn()){d.dismiss();openPremiumAuth(reason);}else cloud.checkPayPalSetup();});
        pair(content,"Terms",()->{d.dismiss();navigate("terms");},"Privacy",()->{d.dismiss();navigate("privacy");});
        gap(root,8);add(root,cta);
        cta.setOnClickListener(v->{
            if(!cloud.signedIn()){premiumYearly=yearly[0];d.dismiss();openPremiumAuth(reason);return;}
            if(cloud.isPremium()){cloud.paypalCheckout("",true);return;}
            String plan=yearly[0]?"yearly":"monthly",amount=yearly[0]?"US$14.99 every year":"US$1.99 every month";
            confirm("Confirm membership",amount+" until cancelled. International payments only. Review the final terms in PayPal.",()->{d.dismiss();cloud.paypalCheckout(plan,false);});
        });
        TextView later=txt("Not now",13,0xffbdcee5,true);later.setGravity(Gravity.CENTER);later.setMinHeight(dp(40));later.setFocusable(true);later.setOnClickListener(v->d.dismiss());add(root,later);
        d.setContentView(root);d.setOnDismissListener(x->{if(premiumDialog==d)premiumDialog=null;});d.show();
        if(d.getWindow()!=null){d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));android.util.DisplayMetrics m=a.getResources().getDisplayMetrics();d.getWindow().setLayout(Math.min(m.widthPixels-dp(22),dp(460)),Math.min(m.heightPixels-dp(76),dp(750)));}
    }
    void premiumScreen(){
        title("BillNexa Premium","Your professional billing membership");
        btn(body,"View membership plans",true,()->premiumPopup(""));
        post(()->{if("premium".equals(screen))premiumPopup("");});
    }
    void startConnections(){cloud.start();drive.resume();}
    void resumeConnections(){cloud.resume();drive.resume();}
    void closeCloud(){if(premiumDialog!=null)premiumDialog.dismiss();store.afterCommit=null;cloud.close();drive.close();completionAds.close();}
    void restore(String raw){safe(()->{
        JSONObject x=new JSONObject(raw);validate(x);
        confirm("Review backup before restore","Current device: "+snapshotSummary(db())+"\nSelected backup: "+snapshotSummary(x)+"\n\nRestoring replaces local records. A private recovery copy of your current records will be saved first. Export any important files separately.",()->safe(()->{
            if(cloud.busy()||drive.busy()){a.tell("Finish pending backup operations first");return;}
            drive.disableAuto();cloud.disableAuto();saveRescue();store.commit(x);editing=false;draft=null;show("home");a.tell("Backup restored. Previous records can be recovered in Privacy & data controls.");
        }));
    });}
    void dataControls(){title("Privacy & data controls","Local records are stored on this device.");btn(body,"Export backup",false,()->a.saveNativeBackup(db().toString()));if(rescueFile().exists()){btn(body,"Recover records before last restore",false,()->safe(()->{try(java.io.FileInputStream in=new java.io.FileInputStream(rescueFile())){restore(NativeStore.read(in,40_000_000));}}));btn(body,"Delete local recovery copy",false,()->confirm("Delete recovery copy?","The current local records are not changed.",()->{new android.util.AtomicFile(rescueFile()).delete();show("datacontrols");}));}btn(body,"Cloud account / account deletion",false,()->show("cloudaccount"));btn(body,"Delete all local data",true,()->confirm("Permanently delete all data?","Business, customer, product, invoice and signature data will be removed. Exported copies remain.",()->safe(()->{if(cloud.busy()||drive.busy()){a.tell("Finish pending backup operations first");return;}cloud.disableAuto();drive.disableAuto();store.commit(empty());new android.util.AtomicFile(rescueFile()).delete();a.clearLegacyAndExports();editing=false;draft=null;show("home");})));btn(body,"Privacy Policy",false,()->show("privacy"));}
    void policy(String title,String file){title(title,"BillNexa · Offline information");safe(()->{try(java.io.InputStream in=a.getAssets().open(file)){add(card(body),txt(read(in,200000),15,INK,false));}});}
    void support(){title("Contact Support","PixelFire Studio");btn(body,"Email support",true,()->a.openExternal("mailto:business@pixelfirestudio.in?subject=BillNexa%20Support"));btn(body,"Copy email",false,()->{android.content.ClipboardManager m=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(m!=null)m.setPrimaryClip(ClipData.newPlainText("Support","business@pixelfirestudio.in"));a.tell("Email copied");});add(body,txt("business@pixelfirestudio.in\nDo not include sensitive customer records.",14,MUTED,false));}
    void about(){title("About BillNexa","Version 4.0.19 · Development preview");add(card(body),txt("PixelFire Studio\nOffline billing, stock, reports, quotations and PDF/JPG exports.\nOptional Cloud account and Google Drive backup. No payment processing. Optional Start.io banners and occasional full-screen display or video ads require internet. Tax compliance must be verified independently.",15,INK,false));btn(body,"Privacy Policy",false,()->show("privacy"));btn(body,"Terms of Use",false,()->show("terms"));}
    void back(){if(premiumAuthPending&&"cloudaccount".equals(screen)&&!cloud.busy()){cancelPremiumAuth();return;}if(editing)navigate("home");else if(!"home".equals(screen))show("home");else a.finish();}
    static final class SignaturePad extends View {
        JSONArray strokes=new JSONArray();JSONArray current;final boolean draw;final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        SignaturePad(Context c,JSONArray initial,boolean canDraw){super(c);draw=canDraw;replace(initial);setContentDescription("Handwritten signature");pen.setColor(0xff152d55);pen.setStrokeWidth(4.5f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);pen.setStyle(Paint.Style.STROKE);setBackgroundColor(0xfffffdf7);}
        void replace(JSONArray a){try{strokes=new JSONArray(a.toString());}catch(Exception e){strokes=new JSONArray();}current=null;invalidate();}
        void clear(){strokes=new JSONArray();current=null;invalidate();}
        void undo(){if(strokes.length()>0)strokes.remove(strokes.length()-1);current=null;invalidate();}
        boolean valid(){for(int j=0;j<strokes.length();j++){JSONArray s=strokes.optJSONArray(j);if(s!=null&&s.length()>1){JSONArray first=s.optJSONArray(0);for(int k=1;k<s.length();k++){JSONArray p=s.optJSONArray(k);if(p.optDouble(0)!=first.optDouble(0)||p.optDouble(1)!=first.optDouble(1))return true;}}}return false;}
        @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/600f,getHeight()/200f);for(int j=0;j<strokes.length();j++){JSONArray s=strokes.optJSONArray(j);if(s==null||s.length()==0)continue;Path path=new Path();for(int k=0;k<s.length();k++){JSONArray p=s.optJSONArray(k);float x=(float)p.optDouble(0),y=(float)p.optDouble(1);if(k==0)path.moveTo(x,y);else path.lineTo(x,y);if(s.length()==1)path.lineTo(x+0.1f,y);}c.drawPath(path,pen);}c.restore();}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){if(!draw)return false;int action=e.getActionMasked();if(action==MotionEvent.ACTION_DOWN){getParent().requestDisallowInterceptTouchEvent(true);if(strokes.length()>=80)return true;current=new JSONArray();strokes.put(current);}if((action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_MOVE)&&current!=null){int n=0;for(int j=0;j<strokes.length();j++)n+=strokes.optJSONArray(j).length();if(n<1600)current.put(NativeStore.row(Math.max(0,Math.min(600,e.getX()*600/getWidth())),Math.max(0,Math.min(200,e.getY()*200/getHeight()))));invalidate();}if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){current=null;getParent().requestDisallowInterceptTouchEvent(false);}return true;}
    }
}
