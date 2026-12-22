package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.Locale;

/** Bars compare formulas in a single domain. The detail curve follows only
 * the verified actions of one formula, in increasing target order. */
final class FormulaPlotR24 extends View {
    static final int INK=0xffedf4fc,MUTED=0xffa6bfd2,AQUA=0xff50ddc7,
            ROSE=0xffff907e,BLUE=0xff72b9ff,GRID=0xff2c445c,CARD=0xff132235;
    final FormulaAccountsR24.Page page;
    static final int FLOOR=com.ethk3.novaonepro.strategyv2.WinEnvelopeR24.MIN;
    final boolean money,curve;
    final java.util.function.IntConsumer select;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float left,right,top,bottom,downX,downY;
    private int index;
    private final int slop;
    private double low,high;
    FormulaPlotR24(Context context,FormulaAccountsR24.Page page,boolean money,boolean curve,
                   int index,java.util.function.IntConsumer notify){
        super(context);this.page=page;this.money=money;this.curve=curve;this.select=notify;
        this.index=index;slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);setClickable(true);setBackgroundColor(CARD);
        describe();
    }
    int size(){return curve?page.items.get(0).window.series.size():page.items.size();}
    static String format(boolean money,double n){
        if(!Double.isFinite(n))return "—";
        if(money)return String.format(Locale.ROOT,"%+.2f",n/100.0);
        return String.format(Locale.ROOT,"%.1f%%",n*100);
    }
    String label(int i){
        if(curve)return page.items.get(0).window.series.get(i).key;
        return page.items.get(i).label();
    }
    double value(int i){
        if(curve){
            FormulaWindowR24.Step step=page.items.get(0).window.series.get(i);
            return money?step.cents:step.hits/(double)step.n;
        }
        FormulaWindowR24 w=page.items.get(i).window;
        return w.acts==0?Double.NaN:money?w.cents:w.rate();
    }
    private float dp(float n){return n*getResources().getDisplayMetrics().density;}
    private void text(Canvas c,String text,float x,float y,int color,Paint.Align align,float size){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextSize(dp(size));p.setTextAlign(align);
        c.drawText(text,x,y,p);
    }
    private void line(Canvas c,float x,float y,float toX,float toY,int color,float width){
        p.setColor(color);p.setStrokeWidth(dp(width));c.drawLine(x,y,toX,toY,p);
    }
    float x(int i){
        if(curve&&size()>1)return left+(right-left)*i/(size()-1);
        return left+(right-left)*(i+.5f)/Math.max(1,size());
    }
    private float y(double v){return bottom-(float)((v-low)/(high-low))*(bottom-top);}
    private String tick(double value){
        if(!money)return Math.round(value*100)+"%";
        double amount=value/100;
        if(Math.abs(amount)>=10000)return String.format(Locale.ROOT,"%.1f万",amount/10000);
        return String.format(Locale.ROOT,Math.abs(amount)<10?"%.2f":"%.0f",amount);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        int n=size();
        if(n==0||getWidth()<dp(130))return;
        left=dp(money?66:47);right=getWidth()-dp(18);top=dp(29);bottom=getHeight()-dp(30);
        if(bottom<=top)return;
        high=money?0:1;low=0;
        boolean any=false;
        for(int i=0;i<n;i++){
            double v=value(i);if(!Double.isFinite(v))continue;
            any=true;low=Math.min(low,v);high=Math.max(high,v);
        }
        if(!any){
            text(c,"本页还没有可核算的出手",getWidth()/2f,getHeight()/2f,MUTED,Paint.Align.CENTER,14);
            return;
        }
        if(high==low){high=100;low=-100;}
        if(money){high+=Math.max(0,high*.12);low+=Math.min(0,low*.12);}
        for(int j=0;j<=4;j++){
            double v=low+(high-low)*j/4;
            line(c,left,y(v),right,y(v),GRID,1);
            text(c,tick(v),left-dp(5),y(v)+dp(4),MUTED,Paint.Align.RIGHT,11);
        }
        if(low<0)line(c,left,y(0),right,y(0),MUTED,1.1f);
        for(int i=0;i<n;i++){
            double v=value(i);
            float x=x(i);
            if(!Double.isFinite(v)){text(c,"—",x,y(0)-dp(7),MUTED,Paint.Align.CENTER,11);continue;}
            float y=y(v);
            var asset=page.items.get(curve?0:i);
            int color=asset.control()?0xffbfa5ef:asset.reference()?0xff93adc7:v<0?ROSE:money?AQUA:BLUE;
            if(curve){
                if(i>0)line(c,x(i-1),y(value(i-1)),x,y,color,2);
                if(n<=20||i==n-1){p.setColor(color);c.drawCircle(x,y,dp(2.8f),p);}
            }else{
                float half=Math.min(dp(19),(right-left)/n*.30f);
                p.setColor(color);p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(x-half,Math.min(y,y(0)),x+half,Math.max(y,y(0))+dp(1),dp(2),dp(2),p);
                if(!money){
                    FormulaWindowR24 w=page.items.get(i).window;
                    line(c,x,y(w.bound(false)),x,y(w.bound(true)),INK,1.3f);
                }
            }
        }
        if(!money){
            // Draw above the bars so neither reference disappears under a wide column.
            float ref=y(AppConfig.BREAK_EVEN_PROBABILITY),goal=y(FLOOR/100.);
            for(float at=left;at<right;at+=dp(7))line(c,at,ref,Math.min(right,at+dp(4)),ref,0xffe8bf75,1);
            line(c,left,goal,right,goal,AQUA,1.25f);
        }
        if(curve){
            text(c,"首笔",left,bottom+dp(18),MUTED,Paint.Align.LEFT,11);
            text(c,"第 "+n+" 笔",right,bottom+dp(18),MUTED,Paint.Align.RIGHT,11);
        }else for(int i=0;i<n;i++)text(c,page.items.get(i).mark(i),x(i),bottom+dp(18),MUTED,Paint.Align.CENTER,12);
        if(index>=0&&index<n){
            double v=value(index);float x=x(index);
            line(c,x,top,x,bottom,0x90ffffff,1.1f);
            if(Double.isFinite(v)){p.setColor(INK);p.setStyle(Paint.Style.FILL);c.drawCircle(x,y(v),dp(4),p);}
            text(c,(curve?label(index):"#"+page.items.get(index).mark(index))+"    "+format(money,v),left,dp(17),INK,Paint.Align.LEFT,12);
        }
    }
    void choose(int i){
        if(i<0||i>=size())return;
        index=i;describe();invalidate();select.accept(i);
    }
    private void describe(){
        setContentDescription((curve?"页内累计":"公式比较")+(money?"净额":"命中率，参考目标 "+FLOOR+"%")+
                (index<0||index>=size()?"":"，"+label(index)+"，"+format(money,value(index))));
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(size()==0)return false;
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
            downX=event.getX();downY=event.getY();return true;
        }
        if(event.getActionMasked()==MotionEvent.ACTION_UP&&Math.abs(event.getX()-downX)<=slop
                &&Math.abs(event.getY()-downY)<=slop&&event.getX()>=left-dp(4)&&event.getX()<=right+dp(4)
                &&event.getY()>=top-dp(4)&&event.getY()<=bottom+dp(16)){
            int nearest=0;
            for(int i=1;i<size();i++)if(Math.abs(event.getX()-x(i))<Math.abs(event.getX()-x(nearest)))nearest=i;
            index=nearest;performClick();
        }
        return true;
    }
    @Override public boolean performClick(){super.performClick();choose(index);return true;}
    @Override public boolean onKeyDown(int code,KeyEvent event){
        if(code==KeyEvent.KEYCODE_DPAD_LEFT||code==KeyEvent.KEYCODE_DPAD_RIGHT){
            choose(index+(code==KeyEvent.KEYCODE_DPAD_LEFT?-1:1));return true;
        }
        return super.onKeyDown(code,event);
    }
}
