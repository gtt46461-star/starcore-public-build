package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/** Rank proposed changes on the same scheduled opportunities. The denominator
 * for hit rate is always the candidate's own actions. Missing forecasts
 * earn no utility, and never count as a miss or a hit. No label outside
 * the specified cutoff is requested. */
final class ArrivalFitnessR24 {
    static final class Fold {
        int due,overlap,added,removed,changes,available,oldAvailable,acts,hits,oldActs,oldHits;
        int streak,worst,oldStreak,oldWorst,late,lateActions,lateChange;
        int net,oldNet,peak,drawdown,oldPeak,oldDrawdown;
        double score,brier,absolute,noise;
        void add(Trace p,Trace q,ReplayDatasetR27 d,int t){
            due++;
            boolean pv=!p.skipped[t],qv=!q.skipped[t],base=pv&&p.act[t],newAct=qv&&q.act[t];
            boolean gap=d.causal.depth(t)<8;
            if(pv)oldAvailable++;if(qv)available++;
            if(gap){late++;if(newAct)lateActions++;}
            if(newAct&&!base)added++;
            if(base&&!newAct)removed++;
            if(p.signature(t)!=q.signature(t)){changes++;if(gap)lateChange++;}
            int old=0,now=0;
            if(newAct){
                acts++;hits+=q.hit[t];worst=Math.max(worst,streak=q.hit[t]>0?0:streak+1);
                now=99*q.hit[t]-30;
            }
            if(base){
                oldActs++;oldHits+=p.hit[t];oldWorst=Math.max(oldWorst,oldStreak=p.hit[t]>0?0:oldStreak+1);
                old=99*p.hit[t]-30;
            }
            net+=now;oldNet+=old;
            peak=Math.max(peak,net);drawdown=Math.max(drawdown,peak-net);
            oldPeak=Math.max(oldPeak,oldNet);oldDrawdown=Math.max(oldDrawdown,oldPeak-oldNet);
            noise+=(now-old)*(now-old);
            if(qv)absolute+=StrictMath.log(10*q.pActual[t]);
            if(pv&&qv){
                overlap++;
                score+=StrictMath.log(q.pActual[t])-StrictMath.log(p.pActual[t]);
                double a=p.hit[t]-p.pHit[t],b=q.hit[t]-q.pHit[t];
                brier+=a*a-b*b;
            }
        }
        boolean adequate(){
            return due>=64&&overlap>=32&&acts>=8&&oldActs>=8&&changes>0;
        }
        double margin(){
            // Subtract variation of the differences, not variance from
            // two unrelated samples. Descriptive, not a significance test.
            return (net-oldNet-StrictMath.sqrt(noise))/(99.*Math.max(1,due));
        }
        double value(){
            // The candidate gains nothing from increasing its own coverage
            // unless the added actions help. Credit agreement in likelihood,
            // penalize deterioration of peak-to-trough loss and run length.
            return margin()+Math.min(0,score/Math.max(1,overlap))+
                    Math.min(0,brier/Math.max(1,overlap))-
                    (Math.max(0,drawdown-oldDrawdown)+30.*Math.max(0,worst-oldWorst))/(99.*Math.max(1,due));
        }
        boolean stronger(){
            return adequate()&&margin()>0&&net>0&&score>0&&brier>=0&&absolute>0
                    &&hits*(long)oldActs>oldHits*(long)acts&&worst<=oldWorst&&drawdown<=oldDrawdown;
        }
        Map<String,Object> summary(){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("due",due);m.put("overlap",overlap);m.put("changes",changes);
            m.put("added",added);m.put("removed",removed);
            m.put("shortPrefix",Arrays.asList(late,lateActions,lateChange));
            m.put("base",Arrays.asList(oldAvailable,oldActs,oldHits,oldNet,oldWorst,oldDrawdown));
            m.put("trial",Arrays.asList(available,acts,hits,net,worst,drawdown));
            m.put("logGain",score);m.put("overUniform",absolute);
            m.put("brierGain",brier);m.put("pairedMargin",margin());m.put("quality",value());
            m.put("passed",stronger());
            return m;
        }
    }
    static Fold range(EvalContextR27 c,Trace p,Trace q,int from,int to,int by){
        if(from<c.split.trainFrom||from>=to||to>by||by>c.split.selectTo||
                p.to<to||q.to<to||p.from>from||q.from>from||p.position!=q.position||c.labels!=c.data.draws)
            throw new IllegalArgumentException("R24_ARRIVAL_INTERVAL");
        var m=new Fold();
        for(int t=from;t<to;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            if(RankRepairR24.known(c.data,t,by))m.add(p,q,c.data,t);
        }
        return m;
    }
    private ArrivalFitnessR24(){}
}
