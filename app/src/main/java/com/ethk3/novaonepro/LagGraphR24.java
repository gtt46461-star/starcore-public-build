package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.MotionEvent;
import android.widget.*;
import com.ethk3.novaonepro.strategyv2.LagResearchR24.*;
import java.util.Locale;

/** Each page has one destination. Peer hit areas remain disjoint on
 * narrow displays. Samples are read only from the already pinned frame. */
final class LagGraphR24 extends LinearLayout {
    static final int[] LAGS={1,2,5,10};
    final Window window;
    final ResearchVisualDataR82.Panel original;
    int target=1, source=2, lag=1, start;
    final TextView heading,details,samples;
    final LinearLayout sampleTools;
    final Plot plot;
    final Button next,previous,targetLabel;
    final Button[] tabs=new Button[LAGS.length];

    private final com.ethk3.novaonepro.r952.ResearchChartViewR82.Observer observer;
    LagGraphR24(Context c,Window window){this(c,window,null);}
    LagGraphR24(Context c,Window window,com.ethk3.novaonepro.r952.ResearchChartViewR82.Observer observer){
        this(c,window,null,observer);
    }
    LagGraphR24(Context c,ResearchVisualDataR82.Panel panel,com.ethk3.novaonepro.r952.ResearchChartViewR82.Observer observer){
        this(c,java.util.Objects.requireNonNull(panel.lag),panel,observer);
    }
    private LagGraphR24(Context c,Window window,ResearchVisualDataR82.Panel panel,
                        com.ethk3.novaonepro.r952.ResearchChartViewR82.Observer observer){
        super(c);this.window=window;this.original=panel;this.observer=observer;
        setOrientation(VERTICAL);
        setBackgroundColor(0xff122335);
        int inset=dp(10);setPadding(inset,inset,inset,inset);
        LinearLayout pages=line();
        for(int i=0;i<LAGS.length;i++){
            final int k=LAGS[i];
            tabs[i]=button(pages,k+" 期",v->{lag=k;start=0;refresh();});
        }
        plot=new Plot(c);
        addView(plot,new LayoutParams(-1,dp(440)));
        LinearLayout destinations=line();
        button(destinations,"上一位",v->move(-1));
        targetLabel=button(destinations,"",v->choose(target));
        button(destinations,"下一位",v->move(1));
        heading=text(13);
        LinearLayout peers=line();
        button(peers,"上一来源",v->choose((source+8)%10+1));
        button(peers,"自身对照",v->choose(target));
        button(peers,"下一来源",v->choose(source%10+1));
        details=text(14);
        sampleTools=line();
        previous=button(sampleTools,"前 8 期",v->{start=Math.max(0,start-8);describe();});
        next=button(sampleTools,"后 8 期",v->{if(start+8<window.size())start+=8;describe();});
        samples=text(12);
        samples.setTextIsSelectable(true);details.setTextIsSelectable(true);
        refresh();
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout line(){LinearLayout v=new LinearLayout(getContext());addView(v,new LayoutParams(-1,-2));return v;}
    private Button button(LinearLayout line,String label,OnClickListener action){
        Button b=new Button(getContext());
        b.setText(label);b.setTextSize(13);b.setPadding(0,0,0,0);b.setOnClickListener(action);
        line.addView(b,new LayoutParams(0,-2,1));return b;
    }
    private TextView text(int sp){
        TextView v=new TextView(getContext());v.setTextColor(0xffe2ebf5);v.setTextSize(sp);
        v.setPadding(dp(4),dp(5),dp(4),dp(5));addView(v);return v;
    }
    private void move(int direction){target=(target-1+direction+10)%10+1;start=0;refresh();}
    void choose(int peer){source=peer;start=0;describe();plot.invalidate();}
    private void refresh(){
        targetLabel.setText("目标 P"+target);
        for(int i=0;i<tabs.length;i++){
            boolean on=LAGS[i]==lag;tabs[i].setEnabled(!on);tabs[i].setText((on?"✓ ":"")+LAGS[i]+" 期");
        }
        int count=0;
        for(int i=1;i<=10;i++){Edge e=window.edge(i,target,lag);if(e.supported&&e.effect!=0)count++;}
        String range=window.first()+" – "+window.last();
        heading.setText("SELECT  "+range+"\n有效配对 "+window.count(lag)+" / "+window.size()+
            "  ·  滞后 "+lag+" 期  ·  "+(count==0?"暂无有支持的跨位边":
            count+" 条边\n绿色为正向，橙色为负向。点选左侧来源可核对。"));
        plot.setVisibility(count>0?VISIBLE:GONE);
        describe();plot.invalidate();
    }
    private void describe(){
        Edge e=window.edge(source,target,lag);
        String result=e.label()+"\n";
        if(e.n>0){
            result+="同号 "+e.match+" / "+e.n+"。数值为相对 10% 的频率差，区间为单格 Wilson 95%，仅作描述。\n";
            if(source!=target)result+=String.format(Locale.ROOT,
                 "同批十类半 Brier 损失，越低越好\n无输入 %.5f    自身 %.5f\n跨位 %.5f    打乱 %.5f\n",e.baseline,e.self,e.cross,e.shuffled);
            result+="研究观察不授予正式资格。\n";
        }
        details.setText(result+"张量 "+window.tensor);
        previous.setEnabled(start>0);next.setEnabled(start+8<window.size());
        StringBuilder b=new StringBuilder("按序号核对来源期和目标期");
        for(int j=start;j<Math.min(start+8,window.size());j++)b.append('\n').append(window.sample(source,target,lag,j));
        samples.setText(b.toString());
        plot.setContentDescription("跨位关系图，已选 "+e.label()+"，目标 P"+target+"，"+heading.getText());
    }
    final class Plot extends View {
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        int rendered;
        private final Rect clip=new Rect();
        private int mask,drawnPage;
        private long serial;
        long drawSerial(){return serial;}
        int currentEdges(){return drawnPage==lag*10+target&&getVisibility()==VISIBLE?rendered:0;}
        private boolean posted;
        private final Runnable report=()->{
            posted=false;
            if(observer==null||mask==0||drawnPage!=lag*10+target||!isAttachedToWindow()||!isShown()||
                    !hasWindowFocus()||getWindowVisibility()!=VISIBLE||!getLocalVisibleRect(clip))return;
            int visible=0;float x=Math.min(getWidth()*.43f,dp(122));
            for(int i=1;i<=10;i++)if((mask&(1<<i))!=0&&clip.contains((int)x,(int)((i-.5f)*getHeight()/10)))visible++;
            if(visible>0)observer.onFrame(new com.ethk3.novaonepro.r952.ResearchChartViewR82.Frame(
                    serial,drawnPage,Integer.bitCount(mask),visible,""));
        };
        private final android.view.ViewTreeObserver.OnScrollChangedListener moved=this::observe;
        private void observe(){if(!posted&&observer!=null&&isAttachedToWindow()){posted=true;postOnAnimation(report);}}
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();getViewTreeObserver().addOnScrollChangedListener(moved);
        }
        @Override protected void onDetachedFromWindow(){
            removeCallbacks(report);posted=false;mask=0;
            if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnScrollChangedListener(moved);
            super.onDetachedFromWindow();
        }
        @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)observe();}
        Plot(Context c){super(c);setClickable(true);}
        private void segment(Canvas c,float x,float y,float tx,float ty){
            float angle=(float)Math.atan2(ty-y,tx-x);
            c.drawLine(x,y,tx,ty,ink);
            for(int s:new int[]{-1,1})
                c.drawLine(tx,ty,tx-dp(8)*(float)Math.cos(angle+s*.47),ty-dp(8)*(float)Math.sin(angle+s*.47),ink);
        }
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();float x=Math.min(w*.43f,dp(122)),tx=w-dp(48);
            ink.setTextSize(dp(13));rendered=0;serial++;mask=0;drawnPage=lag*10+target;
            for(int i=1;i<=10;i++){
                float y=(i-.5f)*h/10;
                Edge e=window.edge(i,target,lag);
                int color=i==target?0xff9eb4d2:!e.supported||e.effect==0?0xffaabaca:e.effect>0?0xff6fe0b3:0xffffb77b;
                if(i==source){
                    ink.setColor(0xff304a65);
                    c.drawRoundRect(0,y-dp(18),x-dp(4),y+dp(18),dp(6),dp(6),ink);
                }
                ink.setColor(color);
                String value=i==target?"对照":!e.supported?"未知":String.format(Locale.ROOT,"%+.3f",e.effect);
                c.drawText("P"+i+"  "+value,dp(6),y+dp(5),ink);
                if(!e.supported)continue;
                c.drawCircle(x,y,dp(2),ink);mask|=1<<i;
                if(e.effect==0)continue;
                ink.setStrokeWidth(i==source?dp(3):dp(1));ink.setAlpha(i==source?255:144);
                segment(c,x,y,tx,h*.5f+(i-5.5f)*dp(7));rendered++;
            }
            ink.setColor(Color.WHITE);c.drawText("P"+target,tx+dp(7),h*.5f+dp(4),ink);observe();
        }
        @Override public boolean performClick(){super.performClick();return true;}
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getActionMasked()==MotionEvent.ACTION_UP&&getHeight()>0){
                float x=event.getX(),y=event.getY();
                if(x>=0&&x<=Math.min(getWidth()*.43f,dp(122))&&y>=0&&y<getHeight()){
                    choose(1+(int)(y*10/getHeight()));performClick();
                }else if(x>=getWidth()-dp(48)&&Math.abs(y-getHeight()*.5f)<=dp(40)){
                    choose(target);performClick();
                }
            }
            return true;
        }
    }
}
