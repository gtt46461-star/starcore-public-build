package com.ethk3.novaonepro;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import android.widget.*;
import com.ethk3.novaonepro.strategyv2.TrainingReadR24;
import com.ethk3.novaonepro.strategyv2.DraftReadR24;
import static com.ethk3.novaonepro.FormulaPlotR24.*;

final class ResearchRunCardR24 {
    private ResearchRunCardR24(){}
    static int dp(android.view.View v,int n){return Math.round(n*v.getResources().getDisplayMetrics().density);}
    static void button(Button item,boolean selected){
        int foreground=selected?0xff062d35:0xffdeecfc;
        var shape=new android.graphics.drawable.GradientDrawable();
        shape.setCornerRadius(dp(item,10));shape.setColor(selected?AQUA:0xff20374d);
        if(!selected)shape.setStroke(dp(item,1),0xff2d475e);
        item.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x417cd9cb),shape,null));
        item.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{-android.R.attr.state_enabled},{}},new int[]{0xff8298ae,foreground}));
        item.setPadding(dp(item,7),dp(item,5),dp(item,7),dp(item,5));
        item.setTextSize(14);item.setAllCaps(false);
        item.setTypeface(null,selected?android.graphics.Typeface.BOLD:android.graphics.Typeface.NORMAL);
        item.setMinWidth(0);item.setMinimumWidth(0);item.setMinHeight(dp(item,48));item.setMinimumHeight(dp(item,48));
        item.setGravity(android.view.Gravity.CENTER);
        item.setSelected(selected);
    }
    static void action(LinearLayout area,Button item,boolean half){
        button(item,false);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(half?0:-1,-2,half?1:0);
        int gap=dp(item,3);lp.setMargins(gap,gap,gap,gap);area.addView(item,lp);
    }
    static void inset(LinearLayout box){
        int small=dp(box,5);
        var bg=new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(box,12));bg.setColor(CARD);
        box.setBackground(bg);
        box.setPadding(small,small,small,small);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.bottomMargin=dp(box,10);box.setLayoutParams(lp);
    }

    static ResearchProgressR24.Snapshot read(Context ctx,SQLiteDatabase db,CancellationSignal stop,Handler ui){
        return read(ctx,db,stop,ui,false);
    }
    static ResearchProgressR24.Snapshot read(Context ctx,SQLiteDatabase db,CancellationSignal stop,Handler ui,boolean joint){
        return read(ctx,db,stop,ui,joint,null);
    }
    static ResearchProgressR24.Snapshot read(Context ctx,SQLiteDatabase db,CancellationSignal stop,Handler ui,
            boolean joint,DraftReadR24 previous){
        ResearchProgressR24.Snapshot v;
        try{
            v=ChartPageReadR34.read(stop,ui,4200,s->FormulaReadR24.snapshot(db,s,()->ResearchProgressR24.current(ctx,db,s,joint)));
        }catch(RuntimeException failed){
            stop.throwIfCanceled();
            v=new ResearchProgressR24.Snapshot();
            v.problem="进度暂不可读 · "+failed.getClass().getSimpleName();return v;
        }
        if(v.phase!=3&&v.phase!=4||!v.problem.isEmpty())return v;
        if(v.cursor.isEmpty()){
            if(v.batch==null)v.savedProblem="此断点暂无可核验的候选清单。";
            return v;
        }
        // An unreadable draft must never suppress or delay a posted score
        // beyond its own read budget. Decode only after releasing the read transaction.
        final ResearchProgressR24.Snapshot observed=v;
        try{
            v.saved=ChartPageReadR34.read(stop,ui,3600,s->{
                DraftReadR24.Source verified=FormulaReadR24.snapshot(db,s,()->DraftReadR24.read(db,
                        observed.cursor,observed.dataset,observed.generation,observed.phase,
                        observed.cursorAt,previous,s::throwIfCanceled));
                return verified.decode(s::throwIfCanceled);
            });
            v.batch=v.saved.batch;
            v.drafts=(v.home?"上次保存 · ":"")+v.batch.summary();
        }catch(OperationCanceledException timeout){
            stop.throwIfCanceled();v.savedProblem="候选明细读取超时，刷新后重试。";
        }catch(RuntimeException unavailable){
            stop.throwIfCanceled();
            v.savedProblem="候选断点已变化或无法核对，请刷新。";
        }
        return v;
    }
    static void open(Context c){
        c.startActivity(new Intent(c,FormulaStatisticsActivityR24.class).putExtra("openTrainingR24",true));
    }
    static TextView line(LinearLayout parent,String value,int size,int color){
        TextView t=new TextView(parent.getContext());
        t.setText(value);t.setTextSize(size);t.setTextColor(color);
        int x=Math.round(5*t.getResources().getDisplayMetrics().density);
        t.setPadding(x,x,x,x);t.setLineSpacing(x*.4f,1f);
        parent.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
    }
    private static String name(TrainingReadR24.Row r){
        String idea=r.idea==null||r.idea.isEmpty()?"候选":r.idea;
        return idea.substring(0,Math.min(24,idea.length()))+" · "+r.policy.substring(0,8)+(r.position==0?" · 十位联选":" · 位 "+r.position);
    }
    static String performance(TrainingReadR24.Row r){
        if(r.actions==0)return "未出手 · 无命中率";
        long net=r.hits*FormulaWindowR24.WIN+(r.actions-r.hits)*FormulaWindowR24.MISS;
        return r.hits+" / "+r.actions+" 命中    "+format(false,(double)r.hits/r.actions)+"    净额 "+format(true,net);
    }
    /** Only draws outcomes retained in chronological order by the evaluator.
     * The left endpoint is zero for this tail, independent of the full total. */
    static final class Trail extends android.view.View {
        final long[] cents;
        final long bottom,top;
        final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        Trail(Context ctx,String trace){
            super(ctx);
            if(trace.isEmpty()||trace.length()>60)throw new IllegalArgumentException("trace length");
            cents=new long[trace.length()+1];
            long min=0,max=0;
            for(int i=0;i<trace.length();i++){
                char flag=trace.charAt(i);
                if(flag!='1'&&flag!='0')throw new IllegalArgumentException("trace value");
                long money=cents[i]+(flag=='1'?FormulaWindowR24.WIN:FormulaWindowR24.MISS);
                cents[i+1]=money;min=Math.min(min,money);max=Math.max(max,money);
            }
            top=max;bottom=min;paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            setContentDescription(title()+"。最低 "+format(true,min)+"，最高 "+format(true,max));
        }
        String title(){return "历史末 "+(cents.length-1)+" 次 · 从零回算 "+format(true,cents[cents.length-1]);}
        private float y(long money,float h,float pad){
            return pad+(h-2*pad)*(top-money)/Math.max(1,top-bottom);
        }
        @Override protected void onDraw(android.graphics.Canvas canvas){
            super.onDraw(canvas);
            float w=getWidth(),h=getHeight(),pad=dp(this,6);
            if(w<=pad*2||h<=pad*2)return;
            float step=(w-2*pad)/(cents.length-1);
            float zero=y(0,h,pad);
            paint.setStrokeWidth(dp(this,1));paint.setColor(MUTED);
            canvas.drawLine(pad,zero,w-pad,zero,paint);
            paint.setStrokeWidth(dp(this,2));
            for(int j=1;j<cents.length;j++){
                paint.setColor(cents[j]>cents[j-1]?AQUA:ROSE);
                canvas.drawLine(pad+(j-1)*step,y(cents[j-1],h,pad),pad+j*step,y(cents[j],h,pad),paint);
            }
            canvas.drawCircle(w-pad,y(cents[cents.length-1],h,pad),dp(this,3),paint);
        }
    }
    // Show actual pre-reveal choices while development is still in flight.
    // The SELECT trace contains an ordinal, not an officially frozen issue.
    // Keep every gap visible and use only one page of UI objects at a time.
    private static void trainingSites(LinearLayout card,TrainingReadR24.Row r,int index){
        var data=r.sites;
        if(data==null)return;
        var ctx=card.getContext();
        Button toggle=new Button(ctx);
        String title=r.first.isEmpty()?"查看阶段选位图":"查看训练选位图";
        toggle.setText(title);toggle.setTag("training_sites_toggle_"+index);
        action(card,toggle,false);
        var panel=new LinearLayout(ctx);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setTag("training_sites_panel_"+index);panel.setVisibility(android.view.View.GONE);
        card.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        toggle.setOnClickListener(v->{
            boolean open=panel.getVisibility()!=android.view.View.VISIBLE;
            toggle.setText(open?"收起选位图":title);
            panel.setVisibility(open?android.view.View.VISIBLE:android.view.View.GONE);
            if(!open||panel.getChildCount()!=0)return;
            line(panel,"历史筛选 · 纵轴为位置，横轴按时间排列。点选一列看当时的三枚号码。",13,INK);
            line(panel,"青色命中，红色未中，短横为规则跳过，底部圆点为缺少评分。序号仅在本筛选段内有效。",12,MUTED);
            TextView legend=line(panel,"",13,AQUA);
            var dock=new FrameLayout(ctx);panel.addView(dock,new LinearLayout.LayoutParams(-1,dp(card,178)));
            TextView detail=line(panel,"",14,INK);detail.setTag("training_sites_choice_"+index);
            var controls=new LinearLayout(ctx);panel.addView(controls,new LinearLayout.LayoutParams(-1,-2));
            var older=new Button(ctx);var newer=new Button(ctx);
            older.setText("较早一页");newer.setText("较新一页");
            older.setTag("training_sites_older_"+index);newer.setTag("training_sites_newer_"+index);
            action(controls,older,true);action(controls,newer,true);
            class Browse {
                static final int STEP=30;
                int end;
                void show(int point){
                    detail.setText("筛选第 "+(point+1)+" 条 · "+data.detail(point));
                }
                void page(int stop){
                    if(stop<1||stop>data.n)return;
                    end=stop;
                    int start=Math.max(0,stop-STEP);
                    older.setEnabled(start>0);newer.setEnabled(stop<data.n);
                    legend.setText("第 "+(start+1)+" – "+stop+" 条  /  共 "+data.n+" 条");
                    var samples=new BoardTrailR24.Sample[stop-start];
                    for(int j=0;j<samples.length;j++)samples[j]=new BoardTrailR24.Sample(data,stop-1-j);
                    BoardTrailR24 chart=new BoardTrailR24(ctx,samples,i->show(stop-1-i));
                    chart.setTag("training_sites_curve_"+index);
                    dock.removeAllViews();dock.addView(chart,new FrameLayout.LayoutParams(-1,-1));
                    show(stop-1);
                }
            }
            var browse=new Browse();browse.page(data.n);
            older.setOnClickListener(b->browse.page(browse.end-Browse.STEP));
            newer.setOnClickListener(b->browse.page(browse.end+Browse.STEP));
            if(data.n<=Browse.STEP)controls.setVisibility(android.view.View.GONE);
            line(panel,"全段 · 各位置命中 / 信号与命中率",14,INK);
            line(panel,"规则跳过 "+(data.scored-data.acts)+" 条，缺少评分 "+(data.n-data.scored)+
                    " 条。仅按当时选中的位置统计，每期最多一次。",12,MUTED);
            var rates=new BoardDistributionR24(ctx,data);
            rates.setTag("training_sites_rates_"+index);
            panel.addView(rates,new LinearLayout.LayoutParams(-1,dp(card,254)));
            long cents=FormulaWindowR24.WIN*data.hits+FormulaWindowR24.MISS*(data.acts-data.hits);
            line(panel,data.acts==0?"没有历史信号可回算":"全段单注回算 "+format(true,cents)+" · 不计入正式盈亏",13,MUTED);
        });
    }
    private static void formula(LinearLayout card,TrainingReadR24.Row r,int index,
            java.util.function.Consumer<TrainingReadR24.Row> onOpen){
        String path=r.actionsInOrder();
        if(!path.isEmpty()){
            Trail trail=new Trail(card.getContext(),path);
            line(card,trail.title(),13,INK);
            trail.setTag("training_tail_"+index);
            card.addView(trail,new LinearLayout.LayoutParams(-1,dp(card,76)));
        }
        line(card,r.stability,13,path.isEmpty()?MUTED:INK).setTag("training_stability_"+index);
        Button open=new Button(card.getContext());
        String shortName=r.algorithm.length()>14?r.algorithm.substring(0,14)+"…":r.algorithm;
        String title="展开公式 · "+shortName;
        open.setText(title);open.setTag("training_formula_"+index);action(card,open,false);
        Button jump=onOpen!=null&&!path.isEmpty()?new Button(card.getContext()):null;
        if(jump!=null){
            jump.setText("查看逐期曲线与分窗胜率");jump.setTag("training_open_"+index);action(card,jump,false);
            jump.setOnClickListener(v->onOpen.accept(r));
            jump.setVisibility(android.view.View.GONE);
        }
        TextView detail=line(card,"",13,INK);detail.setTag("training_expression_"+index);
        detail.setTextIsSelectable(true);detail.setVisibility(android.view.View.GONE);
        open.setOnClickListener(v->{
            boolean expand=detail.getVisibility()!=android.view.View.VISIBLE;
            open.setText(expand?"收起公式":title);
            detail.setText(expand?r.algorithm+"\n\n出手条件 · "+r.selection+"\n"+r.origin+
                    "\n\n计算表达式\n"+r.expression+"\n公式编号 "+r.policy:"");
            if(jump!=null)jump.setVisibility(expand?android.view.View.VISIBLE:android.view.View.GONE);
            detail.setVisibility(expand?android.view.View.VISIBLE:android.view.View.GONE);
        });
    }
    static void preview(LinearLayout card,ResearchProgressR24.Snapshot s,int count){
        preview(card,s,count,null);
    }
    static void preview(LinearLayout card,ResearchProgressR24.Snapshot s,int count,
            java.util.function.Consumer<TrainingReadR24.Row> onOpen){
        if(s.batch!=null&&s.batch.slots>0&&(!s.home||s.saved!=null)){
            var counts=s.batch;
            String legend="草稿构成 · 十位联选 "+counts.joint+"  其他 "+(counts.candidates-counts.joint)+"  空项 "+counts.empty;
            line(card,legend,13,INK).setTag("candidate_legend_r24");
            LinearLayout track=new LinearLayout(card.getContext());
            track.setOrientation(LinearLayout.HORIZONTAL);
            track.setContentDescription(legend);
            int[] widths={counts.joint,counts.candidates-counts.joint,counts.empty};
            int[] colors={AQUA,0xff8aa8df,0xff46586d};
            for(int i=0;i<widths.length;i++)if(widths[i]>0){
                var part=new android.view.View(card.getContext());
                part.setBackgroundColor(colors[i]);
                track.addView(part,new LinearLayout.LayoutParams(0,-1,widths[i]));
            }
            card.addView(track,new LinearLayout.LayoutParams(-1,dp(card,8)));
            line(card,"校验和去重前的提案数不代表新策略数。评分保存后展示收益曲线。",12,MUTED);
        }
        if(s.samples.isEmpty())return;
        boolean interim=s.samples.get(0).first.isEmpty();
        int size=s.samples.size(),limit=Math.min(Math.max(1,count),size);
        String heading=interim?"本批阶段评分 · 历史筛选":"近期训练结果 · 历史筛选";
        line(card,heading,15,AQUA).setTag("training_banner_r24");
        line(card,(interim?"整批筛选仍在进行。":"已保存执行记录。")+"最近 "+size+
                " 条按保存顺序展示。横条为命中率，曲线为单注回算，均不计入逐期和正式账。",12,MUTED);
        if(size<=limit){
            showRows(card,s,0,size,interim?null:onOpen);
            return;
        }
        var bar=new LinearLayout(card.getContext());
        bar.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        var previous=new Button(card.getContext());var next=new Button(card.getContext());
        previous.setTag("training_newer_r24");next.setTag("training_older_r24");
        previous.setText("较新");next.setText("较早");
        action(bar,previous,true);
        var position=new TextView(card.getContext());
        position.setTextSize(14);position.setGravity(android.view.Gravity.CENTER);position.setTextColor(INK);
        position.setTag("training_range_r24");
        bar.addView(position,new LinearLayout.LayoutParams(0,-1,1));
        action(bar,next,true);
        var content=new LinearLayout(card.getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        card.addView(content,new LinearLayout.LayoutParams(-1,-2));
        class Pager {
            int from;
            void at(int i){
                if(i<0||i>=size)return;
                from=i;int to=Math.min(i+limit,size);
                content.removeAllViews();
                previous.setEnabled(from>0);next.setEnabled(to<size);
                position.setText((i+1)+(to==i+1?"":" – "+to)+" / "+size);
                showRows(content,s,i,to,interim?null:onOpen);
            }
        }
        var pager=new Pager();
        previous.setOnClickListener(v->pager.at(pager.from-limit));
        next.setOnClickListener(v->pager.at(pager.from+limit));
        pager.at(0);
    }
    private static void showRows(LinearLayout card,ResearchProgressR24.Snapshot s,int from,int to,
            java.util.function.Consumer<TrainingReadR24.Row> onOpen){
        for(int i=from;i<to;i++){
            TrainingReadR24.Row r=s.samples.get(i);
            TextView headingRow=line(card,name(r),14,INK);
            headingRow.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            if(r.actions>0){
                ProgressBar bar=new ProgressBar(card.getContext(),null,android.R.attr.progressBarStyleHorizontal);
                bar.setMax(r.actions);bar.setProgress(r.hits);
                bar.setProgressTintList(android.content.res.ColorStateList.valueOf(BLUE));
                bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(GRID));
                bar.setContentDescription(name(r)+" · 历史命中率 "+format(false,(double)r.hits/r.actions));
                bar.setTag("training_rate_"+(i-from));
                int unit=Math.round(5*card.getResources().getDisplayMetrics().density);
                LinearLayout.LayoutParams box=new LinearLayout.LayoutParams(-1,unit*3);
                box.setMargins(unit,0,unit,0);card.addView(bar,box);
            }
            line(card,performance(r),14,INK);
            if(r.sites!=null)line(card,r.sites.summary(),12,INK).setTag("training_sites_"+(i-from));
            line(card,(r.first.isEmpty()?"":r.first+" – "+r.last+"\n")+"训练窗口 "+r.train+" 期 · 拟合样本 "+r.fit+
                    " · 更新 "+r.changed+" · 评估 "+r.scored+(r.skips>0?" · 跳过 "+r.skips:""),12,MUTED);
            trainingSites(card,r,i-from);
            formula(card,r,i-from,onOpen);
        }
    }
    static String arrivalCounts(InputReadinessR24 input){
        return "迟到 "+input.totals[InputReadinessR24.LATE]+"  ·  断期 "+input.totals[InputReadinessR24.GAP]
                +"  ·  时间或号码异常 "+input.totals[InputReadinessR24.BAD];
    }
    /** Reverse the newest-first storage order. One mark per observed target,
     * never one per missing draw. This is input availability only. */
    static void arrivals(LinearLayout card,InputReadinessR24 input){
        if(input.size==0)return;
        line(card,"开奖接收 · "+input.title(),14,INK);
        android.view.View strip=new android.view.View(card.getContext()){
            final android.graphics.Paint brush=new android.graphics.Paint();
            final int[] colors={AQUA,0xffffb569,0xff93aeeb,0xfffe907e};
            @Override protected void onDraw(android.graphics.Canvas c){
                float dx=getWidth()/(float)input.size;
                for(int i=0;i<input.size;i++){
                    int code=input.reason[input.size-1-i];
                    brush.setColor(colors[code]);
                    c.drawRect(i*dx,code==InputReadinessR24.OK?0:getHeight()*.46f,
                            (i+1)*dx-Math.min(1f,.12f*dx),getHeight(),brush);
                }
            }
        };
        strip.setTag("arrival_series_r24");
        strip.setContentDescription(input.detail());
        card.addView(strip,new LinearLayout.LayoutParams(-1,dp(card,25)));
        line(card,arrivalCounts(input)+"\n左早右近 · 高柱为上期及时到达，仅反映接收情况。",12,MUTED);
    }
    static String summary(ResearchProgressR24.Snapshot s){
        if(s.impaired())return s.alert()+"\n"+s.stage();
        return s.service+" · "+s.stage()+(s.phase==4&&s.replays>=0?" · 已存 "+s.replays+" 份评分":"");
    }
}
