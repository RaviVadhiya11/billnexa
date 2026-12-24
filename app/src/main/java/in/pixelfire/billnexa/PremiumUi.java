package in.pixelfire.billnexa;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.TextView;
/** Consistent stateful controls. Action emphasis is distinct from mutually exclusive selection. */
final class PremiumUi {
    static final int GOLD=0xfff5c65e, INK=0xff10223e, NAVY=0xff07162e, SOFT=0xffe6edf6;
    private static int dp(View v,int n){return Math.round(n*v.getResources().getDisplayMetrics().density);}
    static GradientDrawable shape(View v,int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(v,radius));if(stroke!=0)d.setStroke(dp(v,1),stroke);return d;
    }
    static void action(View v,int color,int radius){
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},shape(v,0xffdce2eb,radius,0));
        states.addState(new int[]{android.R.attr.state_focused},shape(v,color,radius,0xffb18436));
        states.addState(new int[]{},color==GOLD?StudioDesign.gradient(v.getContext(),radius,0xffffdf8b,GOLD):shape(v,color,radius,0));
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(color==NAVY?0x44ffffff:0x3007162e),states,null));
    }
    static void selection(TextView v,boolean selected,boolean dark){
        int inactive=dark?NAVY:SOFT, normalText=dark?0xffffffff:INK;
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},shape(v,0xffdce2eb,13,0));
        states.addState(new int[]{android.R.attr.state_selected},shape(v,GOLD,13,0xffd0a344));
        states.addState(new int[]{android.R.attr.state_focused},shape(v,inactive,13,0xffb18436));
        states.addState(new int[]{},shape(v,inactive,13,0));
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x44ffffff:0x3007162e),states,null));
        v.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{android.R.attr.state_selected},{}},new int[]{0xff6c7889,INK,normalText}));
        v.setSelected(selected);
    }
    static void field(View v,int radius){
        StateListDrawable states=new StateListDrawable();
        GradientDrawable focus=shape(v,0xffffffff,radius,0xffb18436);focus.setStroke(dp(v,2),0xffb18436);
        states.addState(new int[]{android.R.attr.state_focused},focus);
        states.addState(new int[]{},shape(v,0xfff7f9fc,radius,0xffdfe5ee));
        // Preserve caller padding when replacing the background.
        int l=v.getPaddingLeft(),t=v.getPaddingTop(),r=v.getPaddingRight(),b=v.getPaddingBottom();v.setBackground(states);v.setPadding(l,t,r,b);
    }
}
