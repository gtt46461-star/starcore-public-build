package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** Paired counterfactuals on identical target positions. Action timing,
 * different K3s, changed probabilities and changed availability are
 * measured independently. Report the untargeted parent separately. */
final class CircuitControlsR24 {
    static final class Paid {
        final RankRepairR24.Counts outcomes=new RankRepairR24.Counts();
        int known,retimed,triples,gaps;
        double proper,likelihood;
        Paid(ReplayDatasetR27 d,Trace a,Trace b,int start,int end){
            need(a.position==b.position&&start>=a.from&&start>=b.from&&end<=a.to&&end<=b.to);
            for(int i=start;i<end;i++){
                if(!RankRepairR24.known(d,i,end)){outcomes.scheduled++;continue;}
                known++;outcomes.see(a,b,i);
                if(a.skipped[i]!=b.skipped[i])gaps++;
                if(a.skipped[i]||b.skipped[i])continue;
                if(RemapStudyR24.reordered(a,b,i))triples++;
                if(a.act[i]!=b.act[i])retimed++;
                double x=a.pHit[i]-a.hit[i],y=b.pHit[i]-b.hit[i];
                proper+=y*y-x*x;
                likelihood+=StrictMath.log(a.pActual[i])-StrictMath.log(b.pActual[i]);
            }
            need(Double.isFinite(proper+likelihood));
        }
        boolean contributes(){
            // Only direct marginal effects can influence a syntax edit.
            // Neither common misses nor differences in availability count
            // as ranking victories. This predicate grants no eligibility.
            var v=outcomes;
            return v.available>=60&&v.both>=6&&v.raised>v.dropped&&v.net()>0
                    &&proper>0.&&likelihood>0.&&v.longest<=v.oldLongest;
        }
        Map<String,Object> receipt(){
            var m=outcomes.record();m.put("known",known);m.put("retimed",retimed);
            m.put("triples",triples);m.put("gaps",gaps);m.put("logGain",likelihood);m.put("brierGain",proper);
            m.put("contributes",contributes());return m;
        }
    }
    final Trace actual;
    final PolicyContrastR24 full;
    final EvalContextR27 c;
    final List<Object> controls=new ArrayList<>();
    int distinct,improved;
    boolean passed;
    CircuitControlsR24(EvalContextR27 c,Trace actual,boolean allowed){
        this.c=c;this.actual=actual;full=new PolicyContrastR24(actual,c);
        passed=allowed&&full.actions>0&&full.hits*100L>=35L*full.actions
                &&100L*full.actions>=15L*full.opportunities
                &&full.longestLoss<=CertificateGateR27.MAX_LOSS_STREAK;
    }
    Paid add(String name,Trace rival,boolean primary){
        var arm=new PolicyContrastR24(rival,c);
        var pair=new PolicyContrastR24.Pair(actual,rival,c);
        var m=new Paid(c.data,actual,rival,c.split.selectFrom,c.split.selectTo);
        var x=m.outcomes;
        boolean different=pair.distinct>0;
        boolean complete=m.gaps==0&&pair.valid==full.available&&full.available==arm.available;
        boolean stronger=different&&complete&&m.contributes()&&full.brier<arm.brier
                &&x.eligible()&&full.longestLoss<=arm.longestLoss
                &&(long)full.hits*arm.actions>(long)arm.hits*full.actions
                &&PermutationSearchR24.advantage(full,arm,pair);
        // A different action clock on exactly the same distribution
        // cannot improve its class log loss. It must pay for its change
        // through both held calendar halves and the unsplit contrast.
        boolean timing=false;
        if(m.triples==0&&m.retimed>0&&complete&&pair.valid>=200&&pair.common>=30
                &&pair.gain>0.&&x.net()>0&&full.net>0.&&full.brier<=arm.brier&&full.logLoss<=arm.logLoss
                &&full.longestLoss<=arm.longestLoss&&x.longest<=x.oldLongest&&x.own>0
                &&(long)full.hits*arm.actions>(long)arm.hits*full.actions
                &&(full.opportunities<PolicyContrastR24.WINDOW||full.blocks>0&&full.blocks==arm.blocks
                    &&full.worst>=arm.worst&&full.worst>=StatsR27.BASE)){
            int a=c.split.selectFrom,b=c.split.selectTo,h=(a+b)/2;
            timing=new Paid(c.data,actual,rival,a,h).outcomes.net()>0
                    &&new Paid(c.data,actual,rival,h,b).outcomes.net()>0;
        }
        if(different)distinct++;
        if(stronger||timing)improved++;
        if(primary)passed&=stronger;
        else if(different)passed&=stronger||timing;
        var item=new LinkedHashMap<String,Object>();
        item.put("cut",name);item.put("result",arm.summary());item.put("pair",pair.summary());
        item.put("paid",m.receipt());item.put("required",primary);
        item.put("rankGain",stronger);item.put("timeGain",timing);
        controls.add(item);return m;
    }
    static Map<String,Object> effects(EvalContextR27 c,Trace left,Trace right,Paid contribution){
        int from=c.split.selectFrom,to=c.split.selectTo;
        var l=new Paid(c.data,left,right,from,to);
        var r=new Paid(c.data,right,left,from,to);
        boolean a=l.contributes(),b=r.contributes();
        need(!(a&&b));
        var effects=new LinkedHashMap<String,Object>();
        effects.put("joint",contribution.contributes());
        effects.put("left",a);effects.put("right",b);
        effects.put("leftOnly",l.receipt());effects.put("rightOnly",r.receipt());
        return effects;
    }
    static PolicySpecR27 matched(PolicySpecR27 before,PolicySpecR27 next){
        need(before.ast.op.equals(next.ast.op)&&valid(before.ast)&&valid(next.ast));
        // Hold position, inner scale AND action rule fixed. Only the
        // executable matrix expression changes in this matched pair.
        var same=new PolicySpecR27(before.ast,next.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,
                next.rate,1.,false,0,0,before.meta);
        if(next.program!=null)same=same.withProgram(next.program,next.rate,before.meta);
        need(same.rule==next.rule&&same.position==next.position&&same.rate==next.rate);
        return same;
    }
}
