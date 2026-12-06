package in.pixelfire.billnexa;

import android.graphics.Color;
import org.json.JSONObject;

/** Stable template IDs; palette and layout used by the actual PDF renderer. */
final class BillTemplates {
    static final class Design {
        final String id,name,category; final int accent,deep,ink,light,line,layout;
        Design(String id,String name,String category,int accent,int deep,int layout){
            this.id=id;this.name=name;this.category=category;this.accent=accent;this.deep=deep;this.layout=layout;
            ink=0xff172338;light=mix(deep,Color.WHITE,0.94f);line=mix(deep,Color.WHITE,0.77f);
        }
    }
    private static int mix(int a,int b,float t){return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),Math.round(Color.green(a)*(1-t)+Color.green(b)*t),Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));}
    private static Design d(String id,String name,String category,int accent,int deep,int layout){return new Design(id,name,category,accent,deep,layout);}
    static final Design[] ALL={
        d("saffron","Saffron Signature","Classic",0xffff9933,0xff9a3412,0),
        d("navy_gold","Navy Gold","Classic",0xffd9a441,0xff17345c,1),
        d("classic_blue","Classic Blue","Classic",0xff60a5fa,0xff1d4d87,0),
        d("minimal_white","Minimal White","Classic",0xffa0a8b4,0xff344054,2),
        d("corporate","Corporate Slate","Classic",0xff8899af,0xff334155,3),
        d("black_premium","Black Premium","Classic",0xffc49c4c,0xff20242c,4),
        d("retail","Retail Essentials","Business",0xffe49b35,0xff965116,3),
        d("wholesale","Wholesale Pro","Business",0xff36a3aa,0xff145b63,1),
        d("services","Service Studio","Business",0xff8aa8e8,0xff364a85,2),
        d("freelancer","Freelancer Clean","Business",0xffa78bfa,0xff5b3b91,0),
        d("electronics","Electronics Pro","Business",0xff22a1c4,0xff15526e,4),
        d("fashion","Fashion Boutique","Business",0xffd38f9b,0xff824557,2),
        d("medical","Medical Green","Business",0xff60bfa0,0xff20654f,0),
        d("hardware","Hardware Bold","Business",0xffe4a63b,0xff67430e,4),
        d("mobile","Mobile Shop","Business",0xff6aa5e5,0xff234b93,1),
        d("grocery","Grocery Mart","Business",0xff86b75a,0xff426326,3),
        d("emerald","Emerald Pro","Modern",0xff49b98b,0xff0d674c,1),
        d("purple","Purple Elegant","Modern",0xffbb8ce6,0xff6b3b91,3),
        d("orange","Orange Business","Modern",0xfff3a86c,0xffa34416,1),
        d("sky","Sky Blue Clean","Modern",0xff74c8e4,0xff165c7d,2),
        d("red","Ruby Accent","Modern",0xffd98689,0xff8d3039,4),
        d("teal","Ocean Teal","Modern",0xff55c5b6,0xff12615d,4),
        d("rose","Rose Quartz","Modern",0xffe6a9b2,0xff80485b,0),
        d("indigo","Indigo Studio","Modern",0xff9397ea,0xff41448c,3),
        d("compact","Compact Mono","Minimal",0xffb1b6bf,0xff3e4652,2),
        d("forest","Forest Classic","Minimal",0xff8eae74,0xff355632,2),
        d("sand","Warm Sand","Minimal",0xffc4a98b,0xff735338,3),
        d("graphite","Graphite Office","Minimal",0xff8a98a9,0xff354152,4),
        d("royal","Royal Burgundy","Luxury",0xffd4ae64,0xff6e2947,1),
        d("champagne","Champagne Luxe","Luxury",0xffd8bc79,0xff66502e,3)
    };
    static Design get(String id){for(Design x:ALL)if(x.id.equals(id))return x;return ALL[0];}
    static boolean valid(String id){return get(id).id.equals(id);}
    static JSONObject sample(String id){
        return NativeStore.obj("template",id,"title","TAX INVOICE","number","DEMO-001","date","2026-12-06","dueDate","","business","Sample Business","logo","","businessInfo",NativeStore.row("Business address · Sample only"),"customer","Sample customer","customerInfo",NativeStore.row("Customer address"),"payment","UPI · Paid","rows",NativeStore.row(NativeStore.row("Product A","2 pcs","₹500.00","0%","18%","₹1,180.00"),NativeStore.row("Service B","1","₹250.00","0%","18%","₹295.00")),"summary",NativeStore.row(NativeStore.row("Subtotal","₹1,250.00"),NativeStore.row("GST","₹225.00"),NativeStore.row("Grand total","₹1,475.00")),"paymentInfo",NativeStore.row(),"notes","Illustrative sample, not a real invoice.","signature",NativeStore.row());
    }
}
