package com.ethk3.novaonepro;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import android.widget.*;
import com.ethk3.novaonepro.strategyv2.TrainingReadR24;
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
        try{
            return ChartPageReadR34.read(stop,ui,4200,s->ResearchProgressR24.current(ctx,db,s));
        }catch(RuntimeException failed){
            stop.throwIfCanceled();
            var v=new ResearchProgressR24.Snapshot();
            v.problem="进度暂不可读 · "+failed.getClass().getSimpleName();return v;
        }
    }
    static void open(Context c){
        c.startActivity(new Intent(c,FormulaStatisticsActivityR24.class).putExtra("openTrainingR24",true));
    }
    private static TextView line(LinearLayout parent,String value,int size,int color){
        TextView t=new TextView(parent.getContext());
        t.setText(value);t.setTextSize(size);t.setTextColor(color);
        int x=Math.round(5*t.getResources().getDisplayMetrics().density);
        t.setPadding(x,x,x,x);t.setLineSpacing(x*.4f,1f);
        parent.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
    }
    private static String name(TrainingReadR24.Row r){
        String idea=r.idea==null||r.idea.isEmpty()?"候选":r.idea;
        return idea.substring(0,Math.min(24,idea.length()))+" · "+r.policy.substring(0,8)+" · 位 "+r.position;
    }
    static String performance(TrainingReadR24.Row r){
        if(r.actions==0)return "未出手 · 无命中率";
        long net=r.hits*FormulaWindowR24.WIN+(r.actions-r.hits)*FormulaWindowR24.MISS;
        return r.hits+" / "+r.actions+" 命中    "+format(false,(double)r.hits/r.actions)+"    净额 "+format(true,net);
    }
    static void preview(LinearLayout card,ResearchProgressR24.Snapshot s,int count){
        if(s.samples.isEmpty())return;
        int shown=Math.min(count,s.samples.size());
        boolean interim=s.samples.get(0).first.isEmpty();
        String heading=interim?"本批阶段评分 · 历史筛选":"近期训练结果 · 历史筛选";
        line(card,heading,15,AQUA).setTag("training_banner_r24");
        line(card,(interim?"固定计算图，尚未完成整批。":"已保存的执行记录。")+
                "按写入顺序展示 "+shown+" 条，横条为命中率，净额按单注回算。均不计入逐期和正式账。",12,MUTED);
        for(int i=0;i<shown;i++){
            TrainingReadR24.Row r=s.samples.get(i);
            TextView headingRow=line(card,name(r),14,INK);
            headingRow.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            if(r.actions>0){
                ProgressBar bar=new ProgressBar(card.getContext(),null,android.R.attr.progressBarStyleHorizontal);
                bar.setMax(r.actions);bar.setProgress(r.hits);
                bar.setProgressTintList(android.content.res.ColorStateList.valueOf(BLUE));
                bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(GRID));
                bar.setContentDescription(name(r)+" · 历史命中率 "+format(false,(double)r.hits/r.actions));
                bar.setTag("training_rate_"+i);
                int unit=Math.round(5*card.getResources().getDisplayMetrics().density);
                LinearLayout.LayoutParams box=new LinearLayout.LayoutParams(-1,unit*3);
                box.setMargins(unit,0,unit,0);card.addView(bar,box);
            }
            line(card,performance(r),14,INK);
            line(card,(interim?"":r.first+" – "+r.last+"\n")+"训练窗口 "+r.train+" 期 · 拟合样本 "+r.fit+
                    " · 更新 "+r.changed+" · 评估 "+r.scored+(r.skips>0?" · 跳过 "+r.skips:""),12,MUTED);
        }
    }
    static String summary(ResearchProgressR24.Snapshot s){
        return s.service+" · "+s.stage()+(s.phase==4&&s.replays>=0?" · 已存 "+s.replays+" 份评分":"");
    }
}
