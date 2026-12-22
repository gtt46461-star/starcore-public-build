package com.ethk3.novaonepro.strategyv2;

import java.util.Locale;

/** Immutable display copy of a pre-draw board that survived the owner,
 * timestamp and selected probability checks. No inference here. */
public final class BoardReceiptR24 {
    public final String issue;
    public final int position,feedback,actual;
    public final boolean acted,settled,hit;
    private final double[] values,score;
    private final int[] selected;
    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){
        issue=fact.issue;position=board.selected;feedback=board.settled;
        values=board.values.clone();score=board.merit.clone();selected=board.masks.clone();
        acted=fact.acted;settled="VERIFIED".equals(fact.status);
        actual=settled?fact.actual:0;hit=settled&&acted&&fact.hit==1;
    }
    public double probability(int row,int value){return values[row*10+value];}
    public boolean included(int row,int value){return (selected[row]&(1<<value))!=0;}
    public String members(int row){
        StringBuilder out=new StringBuilder();
        for(int j=0;j<10;j++)if(included(row,j)){
            if(out.length()!=0)out.append(" / ");
            out.append(j+1);
        }
        return out.toString();
    }
    public String state(){
        if(!settled)return acted?"已冻结 · 待结算":"已跳过 · 待开奖";
        return "开出 "+actual+(acted?(hit?" · 命中":" · 未中"):" · 原定跳过，不记盈亏");
    }
    public String describe(int row){
        return "第 "+(row+1)+" 位  "+members(row)+(row+1==position?"   已选":"   未选")+
                String.format(Locale.ROOT,"\n三号概率和 %.2f%%    选位评分 %+.4f",
                        100.*BoardFieldR24.mass(values,row*10,selected[row]),score[row]);
    }
}
