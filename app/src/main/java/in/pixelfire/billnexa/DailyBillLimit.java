package in.pixelfire.billnexa;
import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
/** Device-local offline quota; kept apart from editable/exported invoice data. */
final class DailyBillLimit {
    static final int MAX=3;
    private final SharedPreferences prefs;
    DailyBillLimit(Context c){prefs=c.getSharedPreferences("billnexa_daily_usage_v1",Context.MODE_PRIVATE);}
    private String today(){return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());}
    private String effectiveDay(){String now=today(),last=prefs.getString("day","");return now.compareTo(last)<0?last:now;}
    int used(){return effectiveDay().equals(prefs.getString("day",""))?Math.max(0,prefs.getInt("used",0)):0;}
    int remaining(){return Math.max(0,MAX-used());}
    boolean reserve(){
        int n=used();if(n>=MAX)return false;
        return prefs.edit().putString("day",effectiveDay()).putInt("used",n+1).commit();
    }
    void undoReservation(){if(effectiveDay().equals(prefs.getString("day",""))){prefs.edit().putInt("used",Math.max(0,used()-1)).commit();}}
}
