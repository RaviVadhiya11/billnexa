package in.pixelfire.billnexa;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
final class StudioDesign {
    static final int NAVY=0xff07162e, INK=0xff10223e, GOLD=0xfff5c65e, MUTED=0xff53627a, WHITE=0xffffffff;
    static int dp(Context c,float v){return Math.round(c.getResources().getDisplayMetrics().density*v);}
    static GradientDrawable gradient(Context c,int radius,int... colors){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);d.setCornerRadius(dp(c,radius));return d;}
    static TextView label(Context c,String value,int size,int color,boolean bold){TextView t=new TextView(c);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    static void card(View v){Context c=v.getContext();GradientDrawable d=gradient(c,18,WHITE,0xfffcfdff);d.setStroke(dp(c,1),0xffdfe5ee);v.setBackground(d);}
    static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    interface Route { void open(String route); }
    static LinearLayout nav(Context c,String active,Route route){
        LinearLayout bar=new LinearLayout(c);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setBackground(gradient(c,0,NAVY,0xff132945));bar.setPadding(dp(c,5),dp(c,5),dp(c,5),dp(c,5));
        String[] names={"Home","Bills","Customers","Items","More"},routes={"home","invoices","customers","products","settings"},icons={"home","bill","people","box","menu"};
        for(int i=0;i<names.length;i++){
            String dest=routes[i];boolean selected=active.equals(dest)||(("preview".equals(active)||"quotes".equals(active))&&"invoices".equals(dest))||("ledger".equals(active)&&"customers".equals(dest))||(("inventory".equals(active)||"productstudio".equals(active))&&"products".equals(dest));
            if(!selected&&"settings".equals(dest))selected=!java.util.Arrays.asList("home","invoices","customers","products","preview","quotes","ledger","inventory","productstudio","edit").contains(active);
            LinearLayout tab=column(c);tab.setGravity(Gravity.CENTER);tab.setMinimumHeight(dp(c,58));tab.setPadding(dp(c,2),dp(c,5),dp(c,2),dp(c,5));tab.setSelected(selected);
            GradientDrawable bg=selected?gradient(c,13,0xffffdf8b,GOLD):gradient(c,13,0xff132945,0xff0d2039);
            tab.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000),bg,null));tab.setFocusable(true);tab.setContentDescription(names[i]);tab.setOnClickListener(v->route.open(dest));
            Icon icon=new Icon(c,icons[i],selected?NAVY:0xffe2ecfa);tab.addView(icon,new LinearLayout.LayoutParams(dp(c,22),dp(c,22)));
            TextView text=label(c,names[i],11,selected?NAVY:WHITE,true);text.setGravity(Gravity.CENTER);text.setMaxLines(2);text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);add(tab,text);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(c,2),0,dp(c,2),0);bar.addView(tab,lp);
        }return bar;
    }
    static final class Icon extends View {
        final String kind;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(Context c,String kind,int color){super(c);this.kind=kind;p.setColor(color);p.setStrokeWidth(1.65f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void line(Canvas c,float a,float b,float x,float y){c.drawLine(a,b,x,y,p);}
        void rect(Canvas c,float a,float b,float x,float y){c.drawRoundRect(a,b,x,y,2,2,p);}
        void path(Canvas c,float... pts){Path path=new Path();path.moveTo(pts[0],pts[1]);for(int i=2;i<pts.length;i+=2)path.lineTo(pts[i],pts[i+1]);c.drawPath(path,p);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float size=Math.min(getWidth(),getHeight());if(size<=0)return;c.save();c.translate((getWidth()-size)/2f,(getHeight()-size)/2f);c.scale(size/24,size/24);p.setStyle(Paint.Style.STROKE);
            switch(kind){
                case "home":path(c,2,11,12,3,22,11);path(c,5,10,5,21,10,21,10,15,14,15,14,21,19,21,19,10);break;
                case "bill":rect(c,5,2,19,22);line(c,8,7,16,7);line(c,8,11,16,11);line(c,8,15,13,15);break;
                case "people":c.drawCircle(10,7,3.4f,p);path(c,3,21,3,18,5,15,10,14,15,15,17,18,17,21,3,21);c.drawArc(15,4,22,11,-100,190,false,p);path(c,18,14,21,16,22,21);break;
                case "box":path(c,3,7,12,3,21,7,21,17,12,22,3,17,3,7,12,12,21,7);line(c,12,12,12,22);line(c,8,5,17,10);break;
                case "menu":for(int y=5;y<=19;y+=7){c.drawCircle(5,y,1,p);line(c,9,y,21,y);}break;
                case "plus":rect(c,4,3,20,21);line(c,8,12,16,12);line(c,12,8,12,16);break;
                case "chart":path(c,3,3,3,21,22,21);line(c,7,17,7,12);line(c,12,17,12,7);line(c,17,17,17,4);break;
                case "cloud":path(c,6,18,3,16,3,12,6,9,9,9,10,5,14,3,18,5,19,9,22,11,22,15,19,18,6,18);line(c,12,20,12,11);path(c,8,15,12,11,16,15);break;
                case "template":rect(c,3,3,21,21);line(c,3,8,21,8);line(c,10,8,10,21);break;
                case "gear":c.drawCircle(12,12,7,p);c.drawCircle(12,12,2.5f,p);for(int j=0;j<8;j++){double a=j*Math.PI/4;line(c,12+7*(float)Math.cos(a),12+7*(float)Math.sin(a),12+10*(float)Math.cos(a),12+10*(float)Math.sin(a));}break;
                case "crown":path(c,3,6,7,11,12,3,17,11,21,6,19,18,5,18,3,6);line(c,5,21,19,21);break;
                case "arrow":path(c,9,5,16,12,9,19);break;
                case "check":path(c,4,12,9,17,20,6);break;
                default:rect(c,4,4,20,20);line(c,8,12,16,12);
            }c.restore();
        }
    }
}
