package com.ethk3.novaonepro;

import android.view.View;
import android.widget.*;
import android.graphics.*;
import com.ethk3.novaonepro.strategyv2.ObservationTrailR24;
import static com.ethk3.novaonepro.ResearchRunCardR24.*;
import static com.ethk3.novaonepro.FormulaPlotR24.*;

/** The five stacked quantities partition the pre-registered roster on each
 * date. A grey dash denotes no registered observer, never a measured loss. */
final class ObservationBandR24 {
    static final String OPEN="observation_detail_r24";
    private static final int SKIP=0xff708aac,UNPROVEN=0xffeac379;
    private ObservationBandR24(){}
    static void add(LinearLayout parent,ObservationTrailR24 trail){
        if(trail==null)return;
        if(!trail.error.isEmpty()){
            line(parent,trail.error,13,ROSE).setTag("observation_missing_r24");
            return;
        }
        if(trail.steps.isEmpty())return;
        var t=trail.total;
        if(t.scheduled==0){
            line(parent,"截至 "+trail.steps.get(trail.steps.size()-1).issue+"，最近 "+trail.steps.size()+
                    " 个期号无观察登记。",13,MUTED).setTag("observation_empty_r24");
            return;
        }
        var ctx=parent.getContext();
        var card=new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        inset(card);
        card.setTag("observation_chart_r24");
        parent.addView(card);
        String title="按时冻结 "+t.frozen+" / "+t.scheduled+"  ·  出号已结 "+t.settled;
        line(card,title,15,INK);
        var plot=new Chart(ctx,trail);
        plot.setTag("observation_band_r24");
        plot.setContentDescription(trail.title()+"，"+title+"，超时 "+t.late+"，未确认 "+t.unknown());
        card.addView(plot,new LinearLayout.LayoutParams(-1,dp(parent,53)));
        var open=new Button(ctx);
        String name="逐期明细  ·  超时 "+t.late+"  ·  未确认 "+t.unknown();
        open.setText(name);
        open.setTag("observation_expand_r24");
        action(card,open,false);
        var panel=new LinearLayout(ctx);
        panel.setTag(OPEN);panel.setVisibility(View.GONE);
        panel.setOrientation(LinearLayout.VERTICAL);
        card.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        open.setOnClickListener(v->{
            boolean show=panel.getVisibility()!=View.VISIBLE;
            open.setText(show?"收起逐期明细":name);
            panel.setVisibility(show?View.VISIBLE:View.GONE);
            plot.highlight(show?trail.steps.size()-1:-1);
            if(!show){panel.removeAllViews();return;}
            line(panel,trail.title()+" · 左早右近",14,INK);
            line(panel,"青 已结 "+t.settled+"   蓝 待核 "+t.waiting()+"   灰蓝 跳过 "+t.skipped(),13,AQUA);
            line(panel,"橙 超时 "+t.late+"   黄 未确认 "+t.unknown()+"   短线 无登记",13,UNPROVEN);
            var cursor=line(panel,"",14,INK);
            cursor.setTag("observation_issue_r24");
            cursor.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            var row=new LinearLayout(ctx);
            panel.addView(row,new LinearLayout.LayoutParams(-1,-2));
            var older=new Button(ctx);older.setText("上一期");older.setTag("observation_older_r24");
            var newer=new Button(ctx);newer.setText("下一期");newer.setTag("observation_newer_r24");
            action(row,older,true);action(row,newer,true);
            class Browse {
                int at;
                void show(int i){
                    if(i<0||i>=trail.steps.size())return;
                    at=i;cursor.setText(trail.steps.get(at).describe());
                    older.setEnabled(at>0);newer.setEnabled(at+1<trail.steps.size());
                    plot.highlight(at);
                }
            }
            var page=new Browse();
            older.setOnClickListener(b->page.show(page.at-1));
            newer.setOnClickListener(b->page.show(page.at+1));
            page.show(trail.steps.size()-1);
            line(panel,"每列按当期登记数计算比例。一条公式每期只记一次。待核含尚未结算或结算凭证不完整的出号。未确认含未冻结或缺回执。此图覆盖全部普通观察公式，独立于本页筛选，不计正式盈亏。",12,MUTED);
        });
    }
    private static final class Chart extends View {
        final ObservationTrailR24 trail;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        int focused=-1;
        Chart(android.content.Context ctx,ObservationTrailR24 trail){super(ctx);this.trail=trail;}
        void highlight(int i){focused=i;invalidate();}
        float segment(Canvas c,float x,float y,float end,int n,int color,float unit){
            if(n==0)return y;
            paint.setColor(color);
            c.drawRect(x,y-unit*n,end,y,paint);
            return y-unit*n;
        }
        @Override protected void onDraw(Canvas c){
            int n=trail.steps.size();float cell=(float)getWidth()/n;
            float pad=Math.min(dp(this,2),cell*.15f);
            float y=getHeight()-dp(this,6),height=y-dp(this,3);
            if(height<=0||cell<=0)return;
            for(int i=0;i<n;i++){
                var step=trail.steps.get(i);
                float x=i*cell+pad,end=(i+1)*cell-pad;
                if(i==focused){paint.setColor(INK);c.drawRect(x,y+dp(this,2),end,getHeight(),paint);}
                if(step.scheduled==0){paint.setColor(GRID);c.drawRect(x,y-dp(this,2),end,y,paint);continue;}
                float unit=height/step.scheduled;
                float top=segment(c,x,y,end,step.settled,AQUA,unit);
                top=segment(c,x,top,end,step.waiting(),BLUE,unit);
                top=segment(c,x,top,end,step.skipped(),SKIP,unit);
                top=segment(c,x,top,end,step.late,ROSE,unit);
                segment(c,x,top,end,step.unknown(),UNPROVEN,unit);
            }
        }
    }
}
