package ru.workinghours.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.net.Uri;
import android.widget.RemoteViews;

public class FlourWidget extends AppWidgetProvider {
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("flour", Context.MODE_PRIVATE);
    }
    private static int clamp(int n) { return Math.min(999999, Math.max(0,n)); }
    static synchronized String read(Context c,int p,int b) {
        SharedPreferences s=prefs(c);
        if (!s.contains("p")) save(c,p,b);
        return "["+s.getInt("p",0)+","+s.getInt("b",0)+"]";
    }
    static synchronized void save(Context c,int p,int b) {
        prefs(c).edit().putInt("p",clamp(p)).putInt("b",clamp(b)).apply();
        refresh(c);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids) { refresh(c); }
    @Override public void onReceive(Context c,Intent intent) {
        String action=intent.getAction();
        if ("flour.p+".equals(action)||"flour.p-".equals(action)||"flour.b+".equals(action)||"flour.b-".equals(action)) {
            synchronized(FlourWidget.class){
                SharedPreferences s=prefs(c);
                int delta=action.endsWith("+")?1:-1;
                boolean pallet=action.startsWith("flour.p");
                save(c,s.getInt("p",0)+(pallet?delta:0),s.getInt("b",0)+(pallet?0:delta));
            }
        } else super.onReceive(c,intent);
    }
    private static void bind(Context c,RemoteViews v,int id,String key) {
        Intent i=new Intent(c,FlourWidget.class).setAction("flour."+key);
        v.setOnClickPendingIntent(id,PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_IMMUTABLE));
    }
    private static synchronized void refresh(Context c) {
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        int[] ids=m.getAppWidgetIds(new ComponentName(c,FlourWidget.class));
        if(ids.length==0)return;
        SharedPreferences s=prefs(c);
        int p=s.getInt("p",0), b=s.getInt("b",0), total=p*15+b;
        int left=total==0?25:(25-total%25)%25;
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_flour);
        v.setTextViewText(R.id.flour_p,"Поддоны  "+p);
        v.setTextViewText(R.id.flour_b,"Мешки  "+b);
        v.setTextViewText(R.id.flour_total,total*40+" кг  •  "+(left==0?"Ровно "+total/25+" т":"До "+(total/25+1)+" т: "+left+" шт."));
        bind(c,v,R.id.flour_pm,"p-");bind(c,v,R.id.flour_pp,"p+");
        bind(c,v,R.id.flour_bm,"b-");bind(c,v,R.id.flour_bp,"b+");
        Intent open=new Intent(c,MainActivity.class).setData(Uri.parse("wh://widget/flour"))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.flour_total,PendingIntent.getActivity(c,77,open,PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids,v);
    }
}
