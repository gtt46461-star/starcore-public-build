package com.ethk3.novaonepro.strategyv2;

import java.util.Locale;

/** Immutable display copy of a pre-draw board that survived the owner,
 * timestamp and selected probability checks. No inference here. */
public final class BoardReceiptR24 {
    public final String issue;
    public final int position,feedback,actual;
    public final boolean acted,settled,hit;
    private final double[] values,score,scale;
    private final int[] selected,permutation;
    BoardReceiptR24(BoardFieldR24.Frame board,RankedResultR24.Observation fact){
        issue=fact.issue;position=board.selected;feedback=board.settled;
        scale=board.mixture.clone();values=board.values.clone();score=board.merit.clone();selected=board.masks.clone();
        acted=fact.acted;settled="VERIFIED".equals(fact.status);
        permutation=fact.opened();
        if(settled&&(permutation==null||permutation[position-1]!=fact.actual))throw new IllegalArgumentException("R24_FIELD_OPEN");
        actual=settled?fact.actual:0;hit=settled&&acted&&fact.hit==1;
    }
    public String weights(){
        var text=new StringBuilder("当期学习权重");
        for(int h=0;h<scale.length;h++){
            double pct=100.*scale[h];
            text.append(h%2==0?'\n':"      ").append(BoardFieldR24.SPANS[h]).append(" 期    ")
                    .append(pct<.05?"<0.05%":String.format(Locale.ROOT,"%.1f%%",pct));
        }
        return text.toString();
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
    public int opened(int row){return permutation==null?0:permutation[row];}
    public String comparison(){
        if(!settled)return "开奖后核对原选与其余位置";
        int n=0;
        for(int i=0;i<10;i++)if(included(i,opened(i)-1))n++;
        return "十位中有 "+n+" 位的候选包含对应开奖号";
    }
    /** Every issue has equal weight. Non-actions contribute to the diagnostic
     * denominators only. No alternative action, trade or monetary amount. */
    public static String account(java.util.List<BoardReceiptR24> list){
        int n=0,all=0,chosen=0,acts=0,hits=0;
        for(var b:list){
            if(!b.settled)continue;
            n++;
            for(int i=0;i<10;i++)if(b.included(i,b.opened(i)-1))all++;
            if(b.included(b.position-1,b.actual-1))chosen++;
            if(b.acted){acts++;if(b.hit)hits++;}
        }
        if(n==0)return "本页尚无核实开奖的联选原件";
        double baseline=10.*all/n,raw=100.*chosen/n;
        String summary=String.format(Locale.ROOT,
                "已核实 %d 期    十位平均 %.2f%%\n原选位置 %d/%d    %.2f%%    %+.2f 点",
                n,baseline,chosen,n,raw,raw-baseline);
        if(acts==0)return summary+"\n全部跳过，暂无出手样本";
        return summary+String.format(Locale.ROOT,
                "\n按规则出手 %d/%d    %.2f%%    %+.2f 点",hits,acts,100.*hits/acts,100.*hits/acts-raw);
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
