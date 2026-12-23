package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardGrowthR24.Proposal;
import static com.ethk3.novaonepro.strategyv2.BoardActionPairR24.Window;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/** Same family, same axes, same dates. Contrast the contiguous fit with
 * the ordinal-window adaptation before the ordinary path tournament.
 * The two versions have separate forecasts, receipts and identities. */
final class BoardScaleTrialR24 {
    static final String KEY="ordinalPathContest",PRICE="ordinalControlUnits";
    static final String ABI="R24_SAME_AXIS_DUEL_1";
    private BoardScaleTrialR24(){}
    static Proposal challenge(BoardGrowthR24 g,Map<String,Object> log,String family,Proposal old,
            int start,int fit,int freeze,int cut,int end,int depth,long unit){
        if(old==null||!BoardJourneyR24.direct(old.n)||BoardScalePathR24.active(old.n))return old;
        var n=old.n;
        var ref=PolicyAstR27.leaf(n.op,n.ints[0],BoardJourneyR24.TAG|n.ints[1]);
        if(g.used.contains(ref.toString())){
            log.put("ordinalControlState","ALREADY_TRIED");return old;
        }
        long amount=2L*(unit-BoardJourneyR24.COST+BoardScalePathR24.COST)*(end-start);
        if(!g.budget.quoteR24(amount,amount,false)||!g.budget.reserveComparisonR24(family,amount)){
            log.put("ordinalControlState","WAIT_BUDGET");return old;
        }
        log.put(PRICE,amount);
        Proposal calendar=new Proposal(ref);
        BoardRaceR24.measure(g,calendar,fit,freeze,cut,end,depth);
        if(old.lane==null||old.lane.begin!=freeze||calendar.lane==null||
                !Double.isFinite(calendar.score())){
            log.put("ordinalControlState","NO_MATCHED_FIT");return old;
        }
        Window early=old.lane.compare(calendar.lane,0),late=old.lane.compare(calendar.lane,1);
        boolean informative=calendar.lane.band[0].informative()&&calendar.lane.band[1].informative();
        boolean adverse=BoardTurnR24.harm(BoardTurnR24.read(calendar));
        boolean take=adopt(early,late,informative,adverse);
        log.put(KEY,Arrays.asList(ABI,old.training.get(BoardJourneyR24.KEY),calendar.training.get(BoardJourneyR24.KEY),
                early.values(),late.values(),informative,adverse,take));
        log.put("ordinalControlState",take?"NEW_PATH":"CONTIGUOUS");
        return take?calendar:old;
    }
    static boolean adopt(Window a,Window b,boolean informative,boolean adverse){
        return informative&&!adverse&&FieldDuelR24.accept(a,b);
    }
    static final class Totals {
        final JourneyReportR24.Summary studies=new JourneyReportR24.Summary();
        int offered,passed;
        final int[] paired=new int[2],changed=new int[2],saved=new int[2],lost=new int[2];
        final int[] prior=new int[2],next=new int[2];
        String add(Object raw){
            var v=list(raw,8);check(v.size()==8&&ABI.equals(v.get(0)));
            var a=list(v.get(1),6);var b=list(v.get(2),6);
            var local=new JourneyReportR24.Summary();local.add(a);studies.add(b);
            var before=PolicyAstR27.parse((String)a.get(1));var after=PolicyAstR27.parse((String)b.get(1));
            check(!BoardScalePathR24.active(before)&&BoardScalePathR24.active(after)&&
                    before.op.equals(after.op)&&before.ints[0]==after.ints[0]&&
                    before.ints[1]==BoardJourneyR24.raw(after.ints[1])&&a.subList(2,5).equals(b.subList(2,5)));
            var u=Window.read(v.get(3));var w=Window.read(v.get(4));
            check(v.get(5) instanceof Boolean&&v.get(6) instanceof Boolean&&v.get(7) instanceof Boolean);
            boolean won=adopt(u,w,(Boolean)v.get(5),(Boolean)v.get(6));
            check(won==(Boolean)v.get(7));offered++;
            if(won)passed++;
            for(int k=0;k<2;k++){
                Window r=k==0?u:w;
                paired[k]+=r.both;changed[k]+=r.switched;saved[k]+=r.rescued;lost[k]+=r.lost;
                prior[k]+=r.nativeHits-r.removedHits;next[k]+=r.childHits-r.addedHits;
            }
            return (String)(won?b:a).get(1);
        }
    }
    static void publish(Map<String,Object> note,Object studies){
        if(!(studies instanceof List))return;
        var items=new ArrayList<Object>();var totals=new Totals();
        for(Object raw:(List<?>)studies){
            var m=row(raw);
            if(!m.containsKey(KEY)||!"PROPOSED".equals(m.get("state"))||m.get("policy")==null)continue;
            check(Boolean.FALSE.equals(m.get("formal"))&&Boolean.FALSE.equals(m.get("independent"))&&
                    "H_TRAIN".equals(m.get("scope"))&&count(m,"positions",1023)==1023);
            String reference=totals.add(m.get(KEY));
            check(reference.equals(row(m.get(BoardRaceR24.KEY)).get("baseline")));
            var cuts=list(m.get("cuts"),5);
            var rec=list(m.get(KEY),8);
            for(int k=0;k<2;k++){
                var w=Window.read(rec.get(k+3));
                check(w.rows+w.missing==BoardTurnR24.val(cuts,k+3,Integer.MAX_VALUE)-BoardTurnR24.val(cuts,k+2,Integer.MAX_VALUE));
            }
            items.add(rec);
        }
        if(!items.isEmpty())note.put(KEY,items);
    }
    static void append(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(KEY))return;
        check(note.get(KEY) instanceof List);
        var totals=new Totals();
        for(Object v:(List<?>)note.get(KEY))totals.add(v);
        check(totals.offered>0);
        out.append("\n同路径比较 · 历史训练 ").append(totals.offered).append(" 组 · 跨窗胜出 ").append(totals.passed).append(" 组");
        for(int k=0;k<2;k++){
            out.append(k==0?"\n前段":"\n后段").append(" · 共同信号 ").append(totals.paired[k])
                    .append(" · 原方法命中 ").append(totals.prior[k]).append(" · 跨窗命中 ").append(totals.next[k])
                    .append("\n改选 ").append(totals.changed[k]).append(" · 挽回 ").append(totals.saved[k])
                    .append(" · 丢失 ").append(totals.lost[k]);
        }
        out.append("\n仅比较同一日期的信号，组间可能重叠。结果只决定本轮训练参考，不授予出手资格。");
        JourneyReportR24.compared(out,totals.studies);
    }
}
