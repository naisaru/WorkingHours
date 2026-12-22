package ru.workinghours.app;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;

public class FlourWidget extends AppWidgetProvider {
    static final String[] KEYS={"p","b","width","rows","loose","bags"};
    static final String[] LABEL={"Полные поддоны","Отдельные мешки","Мешков в ряду","Полных рядов","Отдельные мешки","Всего мешков"};
    static final String[] TAB={"Поддоны","Ряды","Мешки"};
    static final int[] FIRST={0,2,5}, COUNT={2,3,1};
    static final int[] MINUS={R.id.fw_minus0,R.id.fw_minus1,R.id.fw_minus2}, PLUS={R.id.fw_plus0,R.id.fw_plus1,R.id.fw_plus2},
        INPUT={R.id.fw_input0,R.id.fw_input1,R.id.fw_input2}, ROW={R.id.fw_row0,R.id.fw_row1,R.id.fw_row2},
        TABS={R.id.fw_tab0,R.id.fw_tab1,R.id.fw_tab2},
        NUM={R.id.fw_key0,R.id.fw_key1,R.id.fw_key2,R.id.fw_key3,R.id.fw_key4,R.id.fw_key5,R.id.fw_key6,R.id.fw_key7,R.id.fw_key8,R.id.fw_key9};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("flour",0);}
    static int limit(int v){return Math.max(0,Math.min(v,999999));}
    static synchronized String read(Context c,int mode,int[] initial){
        SharedPreferences s=prefs(c);
        SharedPreferences.Editor e=s.edit();
        boolean change=false;
        for(int i=0;i<6;i++)if(!s.contains(KEYS[i])){e.putInt(KEYS[i],limit(initial[i]));change=true;}
        if(!s.contains("mode")){e.putInt("mode",mode);change=true;}
        if(change){e.apply();refresh(c);}
        int[] values=new int[7];
        values[0]=s.getInt("mode",0);
        for(int i=0;i<6;i++)values[i+1]=s.getInt(KEYS[i],0);
        return Arrays.toString(values);
    }
    static synchronized void save(Context c,int mode,int[] values){
        if(mode<0||mode>2)return;
        SharedPreferences.Editor e=prefs(c).edit().putInt("mode",mode).remove("field").remove("armed");
        for(int i=FIRST[mode];i<FIRST[mode]+COUNT[mode];i++)e.putInt(KEYS[i],limit(values[i]));
        e.apply();refresh(c);
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){refresh(c);}
    @Override public void onDisabled(Context c){prefs(c).edit().remove("field").remove("armed").apply();}
    @Override public void onReceive(Context c,Intent intent){
        String a=intent.getAction();
        if(a==null||!a.startsWith("flour.")){super.onReceive(c,intent);return;}
        apply(c,a.substring(6));
    }
    static synchronized void apply(Context c,String a){
        SharedPreferences s=prefs(c);
        int mode=s.getInt("mode",0),field=s.getInt("field",-1);
        SharedPreferences.Editor e=s.edit().remove("armed");
        if(field>=0){
            String str=s.getString("draft","");
            if(a.matches("[0-9]")){
                if(str.length()<6)e.putString("draft",str.equals("0")?a:str+a);
            }else if(a.equals("del"))e.putString("draft",str.isEmpty()?"":str.substring(0,str.length()-1));
            else if(a.equals("clear"))e.putString("draft","0");
            else if(a.equals("cancel"))e.remove("field");
            else if(a.equals("done")){
                if(!str.isEmpty())e.putInt(KEYS[field],Integer.parseInt(str));
                e.remove("field");
            }
        }else if(a.startsWith("tab"))e.putInt("mode",a.charAt(3)-'0');
        else if(a.equals("reset")){
            if(!s.getBoolean("armed",false))e.putBoolean("armed",true);
            else for(int i=0;i<COUNT[mode];i++)e.putInt(KEYS[FIRST[mode]+i],0);
        }else if(a.matches("[epm][0-5]")){
            int i=a.charAt(1)-'0';
            if(a.startsWith("e"))e.putInt("field",i).putString("draft","");
            else e.putInt(KEYS[i],limit(s.getInt(KEYS[i],0)+(a.startsWith("p")?1:-1)));
        }
        e.apply();refresh(c);
    }
    static final int BG=0xff141617, PANEL=0xff1f2224, GREY=0xff2a2e30, GREEN=0xff22b33a,
        LIGHT=0xff5fe06f, WHITE=0xfff1f5f0, MUTED=0xffa4aea7, GOLD=0xfff0b404;
    final Paint paint=new Paint();
    Canvas canvas;
    RemoteViews views;
    Context ctx;
    void rect(float x,float y,float w,float h,int color){
        paint.setColor(color);canvas.drawRect(x,y,x+w,y+h,paint);
    }
    void box(int x,int y,int w,int h,int color,boolean raised){
        rect(x+4,y,w-8,h,color);rect(x+2,y+2,w-4,h-4,color);rect(x,y+4,w,h-8,color);
        if(raised){rect(x+4,y,w-8,3,0x33ffffff);rect(x+4,y+h-4,w-8,4,0x60000000);}
    }
    void text(String t,int x,int y,int w,int size,int color){
        paint.setTextSize(size);
        float measured=paint.measureText(t);
        if(measured>w)paint.setTextSize(size*w/measured);
        float baseline=y-(paint.ascent()+paint.descent())/2;
        paint.setColor(color);canvas.drawText(t,x,baseline,paint);
    }
    void bind(int id,String action,String desc){
        Intent i=new Intent(ctx,FlourWidget.class).setAction("flour."+action);
        views.setOnClickPendingIntent(id,PendingIntent.getBroadcast(ctx,0,i,PendingIntent.FLAG_IMMUTABLE));
        views.setContentDescription(id,desc);
    }
    void button(int id,String action,String label,int x,int y,int w,int h,boolean green){
        box(x+4,y+3,w-8,h-6,green?GREEN:GREY,true);
        text(label,x+w/2,y+h/2,w-18,label.length()==1?18:10,WHITE);
        bind(id,action,label);
    }
    static String word(long v,String one,String few,String many){
        return v+" "+(v%100>=11&&v%100<=14?many:v%10==1?one:v%10>=2&&v%10<=4?few:many);
    }
    static String bags(long v){return word(v,"мешок","мешка","мешков");}
    static String kg(long v){return String.format(Locale.US,"%,d",v*40).replace(',',' ')+" кг";}
    static String pack(long v,int capacity){
        return word(v/capacity,"поддон","поддона","поддонов")+(v%capacity==0?" · без остатка":" + "+bags(v%capacity));
    }
    void keypad(int field,SharedPreferences s){
        String draft=s.getString("draft","");
        box(7,7,346,44,GREEN,true);text(LABEL[field],180,29,318,13,WHITE);
        box(8,58,344,54,BG,false);
        String val=draft.isEmpty()?Integer.toString(s.getInt(KEYS[field],0)):draft;
        text(val,180,85,310,23,draft.isEmpty()?MUTED:WHITE);
        views.setContentDescription(R.id.fw_value,LABEL[field]+" "+val);
        for(int n=1;n<10;n++)button(NUM[n],""+n,""+n,(n-1)%3*120,120+(n-1)/3*72,120,72,false);
        button(R.id.fw_clear,"clear","Очистить",0,336,120,72,false);
        button(NUM[0],"0","0",120,336,120,72,false);
        button(R.id.fw_del,"del","Стереть",240,336,120,72,false);
        button(R.id.fw_cancel,"cancel","Отмена",0,408,180,72,false);
        button(R.id.fw_done,"done","Готово",180,408,180,72,true);
    }
    String report(int mode,int[] a){
        long total=mode==0?a[0]*15L+a[1]:mode==1?(long)a[2]*a[3]+a[4]:a[5];
        box(6,94,348,136,BG,false);
        if(mode==2){
            text(kg(total),180,115,320,17,LIGHT);
            for(int i=0;i<2;i++){
                int cap=i==0?15:25;
                text("По "+cap+" мешков",180,143+45*i,320,9,MUTED);
                text(pack(total,cap),180,164+45*i,318,11,WHITE);
            }
            return kg(total)+" "+pack(total,15)+" "+pack(total,25);
        }
        if(mode==1&&a[2]==0&&a[3]>0){
            text("Укажи размер ряда",180,162,315,14,GOLD);
            return "Укажи размер ряда";
        }
        int rest=(int)(total%25),left=total==0?25:(25-rest)%25;
        long target=(total+left)/25;
        String line=bags(total)+" · "+kg(total);
        if(mode==1)text("Стоит "+total/25+" т"+(rest>0?" и "+bags(rest):""),180,107,320,9,WHITE);
        text(line,180,mode==1?124:114,322,11,WHITE);
        String goal=left==0?"Ровно "+target+" т":"До "+target+" т осталось";
        text(goal,180,143,320,10,MUTED);
        text(left==0?"Всё сходится!":bags(left),180,165,322,16,left==0?LIGHT:GOLD);
        for(int i=0;i<25;i++){
            int x=18+13*i;
            boolean fill=i<(left==0?25:rest);
            rect(x,184,11,15,fill?GREEN:0xff3b4144);
            if(fill){rect(x,184,11,3,LIGHT);rect(x,196,11,3,0xff137a24);}
        }
        int cap=mode==0?15:a[2];
        String hint=left==0?"Добавлять ничего не нужно":"Добавить "+kg(left);
        if(cap>0&&left>=cap)hint=(mode==0?"1 поддон":word(left/cap,"ряд","ряда","рядов"))+
                (left%cap==0?"":" + "+bags(left%cap))+" · "+kg(left);
        text(hint,180,214,320,9,MUTED);
        return line+" "+goal+" "+bags(left);
    }
    void main(SharedPreferences s){
        int mode=s.getInt("mode",0);
        int[] values=new int[6];
        for(int i=0;i<6;i++)values[i]=s.getInt(KEYS[i],0);
        box(6,5,348,37,GREEN,true);text("Мешки с мукой",180,24,320,14,WHITE);
        for(int i=0;i<3;i++){
            if(mode==i)box(i*120+2,47,116,44,GOLD,false);
            button(TABS[i],"tab"+i,TAB[i],120*i,46,120,46,i==mode);
        }
        String report=report(mode,values);
        int h=198/COUNT[mode];
        for(int i=0;i<3;i++){
            views.setViewVisibility(ROW[i],i<COUNT[mode]?View.VISIBLE:View.GONE);
            if(i>=COUNT[mode])continue;
            int k=FIRST[mode]+i,y=234+i*h;
            box(6,y+2,348,h-4,BG,false);
            text(LABEL[k],107,y+15,183,10,WHITE);
            text(k==0?"по 15 мешков":k==3?"":"по 40 кг",288,y+15,111,8,MUTED);
            int bh=Math.min(75,h-32),by=y+26+(h-32-bh)/2;
            box(14,by,77,bh,GREY,true);box(269,by,77,bh,GREEN,true);
            box(98,by,164,bh,0xff3b4144,false);box(100,by+2,160,bh-4,0xff0c0d0e,false);
            int cy=by+bh/2;
            rect(43,cy-2,18,4,WHITE);rect(298,cy-2,18,4,WHITE);rect(305,cy-9,4,18,WHITE);
            text(""+values[k],180,cy,147,17,WHITE);
            bind(MINUS[i],"m"+k,LABEL[k]+" минус один");
            bind(INPUT[i],"e"+k,LABEL[k]+" "+values[k]+", ввести число");
            bind(PLUS[i],"p"+k,LABEL[k]+" плюс один");
        }
        button(R.id.fw_reset,"reset",s.getBoolean("armed",false)?"Точно?":"Сбросить",0,432,180,48,false);
        box(184,435,172,42,GREEN,true);text("Открыть",270,456,150,11,WHITE);
        Intent open=new Intent(ctx,MainActivity.class).setData(Uri.parse("wh://widget/flour"))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent launch=PendingIntent.getActivity(ctx,77,open,PendingIntent.FLAG_IMMUTABLE);
        for(int id:new int[]{R.id.fw_open,R.id.fw_result,R.id.fw_full}){
            views.setOnClickPendingIntent(id,launch);
            views.setContentDescription(id,id==R.id.fw_result?report:"Открыть калькулятор");
        }
    }
    static synchronized void refresh(Context c){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        int[] ids=manager.getAppWidgetIds(new ComponentName(c,FlourWidget.class));
        if(ids.length!=0)manager.updateAppWidget(ids,new FlourWidget().build(c));
    }
    RemoteViews build(Context c){
        ctx=c;views=new RemoteViews(c.getPackageName(),R.layout.widget_flour);
        Bitmap bmp=Bitmap.createBitmap(720,960,Bitmap.Config.RGB_565);
        canvas=new Canvas(bmp);canvas.scale(2,2);canvas.drawColor(PANEL);
        paint.setTypeface(CalendarWidget.font(c));paint.setTextAlign(Paint.Align.CENTER);paint.setAntiAlias(true);
        SharedPreferences s=prefs(c);
        int field=s.getInt("field",-1);
        views.setViewVisibility(R.id.fw_main,field<0?View.VISIBLE:View.GONE);
        views.setViewVisibility(R.id.fw_pad,field<0?View.GONE:View.VISIBLE);
        if(field<0)main(s);else keypad(field,s);
        views.setImageViewBitmap(R.id.fw_screen,bmp);
        return views;
    }
}
