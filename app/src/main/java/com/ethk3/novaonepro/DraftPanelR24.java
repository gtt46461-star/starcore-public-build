package com.ethk3.novaonepro;

import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import java.util.ArrayList;
import com.ethk3.novaonepro.strategyv2.DraftReadR24;
import static com.ethk3.novaonepro.FormulaPlotR24.*;
import static com.ethk3.novaonepro.ResearchRunCardR24.*;

/** Pages through every readable slot in one saved checkpoint. Never mix
 * these candidate programs with a scored formula or a live forecast. */
final class DraftPanelR24 {
    static final String OPEN="draft_list_r24";
    private static final int PAGE=4;
    private DraftPanelR24(){}

    static void add(LinearLayout card,DraftReadR24 saved,boolean joint){
        var slots=new ArrayList<DraftReadR24.Entry>();
        for(var item:saved.proposals)if(!joint||item.position==0)slots.add(item);
        if(saved.invalid>0)line(card,"有 "+saved.invalid+" 条提案无法还原表达式，已单列。",13,ROSE);
        if(slots.isEmpty()){
            if(joint&&saved.batch.joint==0)line(card,"这份断点没有十位联选草稿。",13,MUTED);
            return;
        }
        line(card,(joint?saved.joint:saved.all).text(),14,AQUA).setTag("draft_structure_r24");
        var c=card.getContext();
        var open=new Button(c);
        String title=(joint?"查看联选草稿":"查看公式草稿")+" · "+slots.size()+" 条";
        open.setText(title);open.setTag("draft_open_r24");
        action(card,open,false);
        LinearLayout panel=new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);panel.setTag(OPEN);
        panel.setVisibility(View.GONE);
        card.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        open.setOnClickListener(v->{
            if(panel.getVisibility()==View.VISIBLE){
                panel.setVisibility(View.GONE);panel.removeAllViews();open.setText(title);return;
            }
            open.setText("收起公式草稿");
            panel.setVisibility(View.VISIBLE);
            line(panel,"按保存顺序显示，校验前可有重复。此处不计胜率或盈亏。",13,MUTED);
            var pages=new LinearLayout(c);
            panel.addView(pages,new LinearLayout.LayoutParams(-1,-2));
            var previous=new Button(c);previous.setText("上一页");
            var next=new Button(c);next.setText("下一页");
            action(pages,previous,true);action(pages,next,true);
            var rows=new LinearLayout(c);
            rows.setOrientation(LinearLayout.VERTICAL);panel.addView(rows,new LinearLayout.LayoutParams(-1,-2));
            var cursor=new Object(){
                int start;
                void show(int offset){
                    start=offset;
                    int end=Math.min(start+PAGE,slots.size());
                    previous.setEnabled(start>0);next.setEnabled(end<slots.size());
                    rows.removeAllViews();
                    line(rows,(start+1)+"–"+end+" / "+slots.size()+"  ·  点选提案查看依据",13,MUTED);
                    for(int i=start;i<end;i++){
                        var item=slots.get(i);
                        var choose=new Button(c);
                        choose.setText(item.title());choose.setTag("draft_slot_r24_"+item.slot);
                        action(rows,choose,false);
                        var more=line(rows,"",13,INK);
                        more.setTextIsSelectable(true);more.setTag("draft_more_r24_"+item.slot);
                        more.setVisibility(View.GONE);
                        choose.setOnClickListener(t->{
                            boolean expand=more.getVisibility()!=View.VISIBLE;
                            more.setText(expand?item.method+"\n\n参与条件 · "+item.rule+"\n"+item.origin+
                                    "\n\n表达式\n"+item.expression+"\n\n公式标识 "+item.policy:"");
                            more.setVisibility(expand?View.VISIBLE:View.GONE);
                            choose.setText((expand?"收起 · ":"")+item.title());
                        });
                    }
                }
            };
            previous.setOnClickListener(t->cursor.show(Math.max(0,cursor.start-PAGE)));
            next.setOnClickListener(t->{if(cursor.start+PAGE<slots.size())cursor.show(cursor.start+PAGE);});
            cursor.show(0);
        });
    }
}
