package com.ethk3.novaonepro;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.*;
import com.ethk3.novaonepro.ResearchVisualDataR82.Panel;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import java.util.Arrays;

/** All controls project one immutable page and have no route back into the research writer. */
final class ChartMountR24 {
    private ChartMountR24() {}
    static View create(Activity activity, Panel p) { return create(activity,p,null); }

    static View create(Activity activity,Panel p,ResearchChartViewR82.Observer observer) {
        ResearchChartViewR82 view=new ResearchChartViewR82(activity,p);
        if(observer!=null)view.observe(observer);
        LinearLayout body=new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(view,new LinearLayout.LayoutParams(-1,-2));
        if("HEATMAP".equals(p.kind)){
            LinearLayout navigation=new LinearLayout(activity);
            body.addView(navigation);
            Button prev=action(activity,"上一组列"),next=action(activity,"下一组列");
            Button labels=action(activity,"行列全名");
            for(Button b:new Button[]{prev,labels,next}){
                var lp=new LinearLayout.LayoutParams(0,-2,1);
                int gap=ResearchRunCardR24.dp(b,3);lp.setMargins(gap,gap,gap,gap);
                navigation.addView(b,lp);
            }
            navigation.setTag("research_heat_controls_r24");
            Runnable update=()->{
                boolean multiple=view.heatPages()>1;
                prev.setVisibility(multiple?View.VISIBLE:View.GONE);
                next.setVisibility(multiple?View.VISIBLE:View.GONE);
                prev.setEnabled(view.heatPage()>0);
                next.setEnabled(view.heatPage()+1<view.heatPages());
                labels.setEnabled(!p.matrixColumns.isEmpty()||!p.matrixRows.isEmpty());
                labels.setVisibility(labels.isEnabled()?View.VISIBLE:View.GONE);
                navigation.setVisibility(multiple||labels.isEnabled()?View.VISIBLE:View.GONE);
                labels.setText("行列全名");
                labels.setContentDescription(labels.getText()+"，第 "+(view.heatPage()+1)+" 页，共 "+view.heatPages()+" 页");
            };
            view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->update.run());
            prev.setOnClickListener(v->{view.turnHeatPage(-1);update.run();});
            next.setOnClickListener(v->{view.turnHeatPage(1);update.run();});
            labels.setOnClickListener(v->{
                String[] axes=new String[p.matrixRows.size()+p.matrixColumns.size()];
                for(int i=0;i<axes.length;i++){
                    int c=i-p.matrixRows.size();
                    axes[i]=c<0?"行 "+(i+1)+"  "+p.matrixRows.get(i):"列 "+(c+1)+"  "+p.matrixColumns.get(c);
                }
                new AlertDialog.Builder(activity).setTitle("矩阵行列与完整原件键").setItems(axes,null)
                        .setPositiveButton("关闭",null).show();
            });
        }
        if(("LINES".equals(p.kind)||"LINE3".equals(p.kind))&&!p.series.isEmpty()){
            boolean[] shown=new boolean[p.series.size()];
            Arrays.fill(shown,true);
            Button list=action(activity,"选择显示序列 · 全部 "+p.series.size()+" 项");
            ResearchRunCardR24.action(body,list,false);
            list.setOnClickListener(v->{
                String[] labels=new String[shown.length];
                for(int i=0;i<labels.length;i++)labels[i]=(i+1)+"  "+p.series.get(i)+"  "+
                        new String[]{"实线","长虚线","短虚线"}[i%3];
                new AlertDialog.Builder(activity).setTitle("勾选曲线，查看完整名称")
                        .setMultiChoiceItems(labels,shown,(d,index,enabled)->{
                            shown[index]=enabled;view.showSeries(index,enabled);
                            int count=0;for(boolean on:shown)if(on)count++;
                            list.setText("选择显示序列 · "+count+" / "+shown.length);
                        }).setPositiveButton("确定",null)
                        .setNeutralButton("全部显示",(d,x)->{
                            Arrays.fill(shown,true);
                            for(int i=0;i<shown.length;i++)view.showSeries(i,true);
                            list.setText("选择显示序列 · 全部 "+shown.length+" 项");
                        }).show();
            });
        }
        if(!p.points.isEmpty()){
            Button list=action(activity,"查看本页数据 · "+p.points.size()+" 项");
            list.setOnClickListener(v->{
                String[] labels=new String[p.points.size()];
                for(int i=0;i<labels.length;i++)labels[i]=(i+1)+"  "+p.points.get(i).label;
                new AlertDialog.Builder(activity).setTitle(p.title)
                        .setItems(labels,(dialog,i)->view.openSample(i)).setNegativeButton("关闭",null).show();
            });
            ResearchRunCardR24.action(body,list,false);
        }
        return body;
    }

    private static Button action(Activity a,String text) {
        Button b=new Button(a);b.setText(text);ResearchRunCardR24.button(b,false);
        b.setTextSize(13);b.setPadding(ResearchRunCardR24.dp(b,3),0,ResearchRunCardR24.dp(b,3),0);
        return b;
    }
}
