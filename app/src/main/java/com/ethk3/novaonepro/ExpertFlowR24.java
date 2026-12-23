package com.ethk3.novaonepro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static com.ethk3.novaonepro.ResearchRunCardR24.dp;

/** R09 is a read-only ranking comparison on the same historical issues.
 * No cursors, replay, deployment or model selection occur on this screen. */
@android.annotation.SuppressLint("SetTextI18n")
final class ExpertFlowR24 {
    private static final int DARK=0xff0c192a,INK=0xffeaf1fb,MUTED=0xffb8c9df,TEAL=0xff68e1ca;
    private static boolean paired(Point p){
        if(p.sitePairs.size()!=100)return false;
        for(int n:p.sitePairs)if(n>0)return true;
        return false;
    }
    static boolean available(Panel panel){
        if(panel==null||!panel.title.startsWith("R09 ")||
                (!panel.reasonCode.isEmpty()&&!"INSUFFICIENT".equals(panel.status)))return false;
        for(Point p:panel.points)if(paired(p))return true;
        return false;
    }
    static AlertDialog open(Activity activity,Panel panel){
        var content=new ExpertFlowR24(activity,panel);
        var dialog=new AlertDialog.Builder(activity).setView(content.root).create();
        content.close.setOnClickListener(v->dialog.dismiss());
        dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(DARK));
            dialog.getWindow().setLayout(-1,-2);
        }
        return dialog;
    }
    final LinearLayout root,box;
    final TextView heading,stats,selection,summary;
    final TextView[] cells=new TextView[100];
    final Button prev,next,close;
    private final List<Point> points=new ArrayList<>();
    private final ScrollView scroll;
    private int slot,chosen=-1;
    private static LinearLayout line(LinearLayout target){
        LinearLayout row=new LinearLayout(target.getContext());
        target.addView(row,-1,-2);
        row.setGravity(Gravity.CENTER);
        return row;
    }
    private static TextView text(LinearLayout row,String s,int size,int color){
        TextView v=new TextView(row.getContext());
        int gap=dp(v,4);v.setPadding(gap,gap,gap,gap);
        v.setText(s);v.setTextSize(size);v.setTextColor(color);
        row.addView(v,-1,-2);return v;
    }
    private static Button button(LinearLayout row,String title){
        Button b=new Button(row.getContext());b.setText(title);
        ResearchRunCardR24.action(row,b,true);return b;
    }
    ExpertFlowR24(Context context,Panel panel){
        if(!available(panel))throw new IllegalArgumentException("R09_NO_PAIRED_CHOICES");
        for(Point p:panel.points)if(paired(p))points.add(p);
        root=new LinearLayout(context);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(DARK);
        int gap=dp(root,9);root.setPadding(gap,gap,gap,gap);
        scroll=new ScrollView(context);root.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        box=new LinearLayout(context);box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box,-1,-2);
        text(box,"十位首选对照",20,INK).setTypeface(null,Typeface.BOLD);
        heading=text(box,"",16,TEAL);
        stats=text(box,"",14,INK);
        text(box,"行看父公式，列看子公式。青色同位，橙色换位。点格子看期数。",13,MUTED);
        selection=text(box,"",15,INK);selection.setGravity(Gravity.CENTER);
        selection.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        var scrollX=new HorizontalScrollView(context);
        box.addView(scrollX,-1,-2);scrollX.setFillViewport(true);
        var grid=new LinearLayout(context);grid.setOrientation(LinearLayout.VERTICAL);
        scrollX.addView(grid,-2,-2);
        int max=0;
        for(Point p:points)for(int n:p.sitePairs)max=Math.max(max,n);
        var probe=new TextView(context);probe.setTextSize(12);probe.setTypeface(Typeface.MONOSPACE);
        int w=Math.max(dp(root,24),(int)Math.ceil(probe.getPaint().measureText(String.valueOf(max)))+dp(root,6));
        for(int r=0;r<=10;r++){
            LinearLayout row=line(grid);
            for(int c=0;c<=10;c++){
                var t=new TextView(context);t.setGravity(Gravity.CENTER);
                t.setTextSize(12);t.setTypeface(Typeface.MONOSPACE);
                t.setTextColor(MUTED);t.setMinHeight(dp(t,27));t.setFocusable(false);
                var lp=new LinearLayout.LayoutParams(w,-2,1);lp.setMargins(1,1,1,1);row.addView(t,lp);
                if(c==0||r==0){t.setText(c+r==0?"":String.valueOf(c+r));continue;}
                final int i=(r-1)*10+c-1;
                cells[i]=t;t.setFocusable(true);
                t.setOnClickListener(v->choose(i));
            }
        }
        summary=text(box,"",13,MUTED);
        text(box,(panel.status.startsWith("HISTORICAL")?"历史存档":"历史筛选期")+
                " · 同期双侧有唯一首选才入格，包含未出号预测。此图不计正式胜率。\n"+panel.window,13,MUTED);
        var nav=line(root);
        prev=button(nav,"上一组");next=button(nav,"下一组");close=button(nav,"关闭");
        prev.setOnClickListener(v->show(slot-1));next.setOnClickListener(v->show(slot+1));
        if(points.size()==1){prev.setVisibility(View.GONE);next.setVisibility(View.GONE);}
        show(0);
    }
    private void show(int at){
        if(at<0||at>=points.size())return;
        slot=at;chosen=-1;Point p=points.get(at);
        prev.setEnabled(at>0);next.setEnabled(at+1<points.size());
        heading.setText(p.label+"    "+(at+1)+" / "+points.size());
        int total=0,diff=0,top=0;List<Integer> values=p.sitePairs;
        for(int i=0;i<100;i++){
            int n=values.get(i);total+=n;
            if(i/10!=i%10)diff+=n;
            if(n>values.get(top))top=i;
            TextView t=cells[i];t.setText(n>0?String.valueOf(n):"·");
            t.setContentDescription(describe(i,n));style(i,false);
        }
        stats.setText("共同首选记录 "+total+" 期    同位 "+(total-diff)+" 期    换位 "+diff+" 期");
        String detail=Double.isFinite(p.value)?String.format(Locale.ROOT,
                "父代损失减子代损失 %+.6f，正值表示子代误差较小。",p.value):"完整块不足，暂无增益估计。";
        summary.setText("十位平均误差对照采用完整日期块，共 "+p.n+" 期。"+detail);
        choose(top);scroll.scrollTo(0,0);
    }
    static String describe(int i,int n){
        return "父第 "+(i/10+1)+" 位 → 子第 "+(i%10+1)+" 位    "+n+" 期";
    }
    private void choose(int i){
        if(chosen>=0)style(chosen,false);
        chosen=i;style(i,true);
        selection.setText(cells[i].getContentDescription());
    }
    private void style(int i,boolean active){
        int n=points.get(slot).sitePairs.get(i);
        var v=cells[i];v.setSelected(active);
        v.setTextColor(active?DARK:n==0?0xff7287a3:INK);
        v.setBackgroundColor(active?0xffe8f2ff:n==0?0xff15263b:i/10==i%10?0xff116659:0xff834324);
    }
}
