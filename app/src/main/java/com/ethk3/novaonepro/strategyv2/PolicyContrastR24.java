package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Point-in-time development evidence only. A skip, an abstention and a
 * miss have separate counts. Each score uses its own action denominator.
 * Utility is the existing K3 baseline adjustment and is never currency. */
final class PolicyContrastR24 {
    static final int WINDOW=720;
    final int opportunities,available,actions,hits,longestLoss,blocks;
    final double net,logLoss,brier;
    final Double worst;
    final String actionsHash;
    static Double ratio(int top,int bottom){return bottom==0?null:top/(double)bottom;}
    PolicyContrastR24(ReplayEvaluatorR27.Trace trace,EvalContextR27 ctx){
        requireSelect(trace,ctx);
        int first=ctx.split.selectFrom;opportunities=trace.to-first;
        int valid=0,n=0,k=0,loss=0,max=0,closed=0;
        double ce=0,squared=0;
        StringBuilder behavior=new StringBuilder();
        Double floor=null;
        int series=0,blockN=0,blockK=0;
        for(int i=first;i<trace.to;i++){
            if((i&63)==0)CooperativeContinuationR26.poll();
            if(ctx.data.causal.reset(i))series=0;
            if(trace.skipped[i]){series=0;behavior.append("X,");}
            else{
                int mask=0;
                for(int j=0;j<3;j++){
                    int digit=trace.k3[i*3+j];
                    if(digit<0||digit>9)throw new IllegalStateException("R24_SELECT_K3");
                    mask|=1<<digit;
                }
                if(!ctx.data.causal.label(i)||Integer.bitCount(mask)!=3||mask<=0||mask>=1024
                        ||!Double.isFinite(trace.pActual[i])||!Double.isFinite(trace.pHit[i]))
                    throw new IllegalStateException("R24_SELECT_TRACE");
                boolean match=(mask&(1<<(ctx.labels[i][trace.at(i)-1]-1)))!=0;
                if(match!=(trace.hit[i]==1))throw new IllegalStateException("R24_SELECT_HIT");
                valid++;
                ce-=StrictMath.log(Math.max(1e-12,trace.pActual[i]));
                double error=trace.pHit[i]-trace.hit[i];squared+=error*error;
                if(trace.position==0)behavior.append(trace.at(i)).append('/');
                behavior.append(trace.act[i]?mask:-mask).append(',');
                series++;
                if(trace.act[i]){
                    n++;blockN++;
                    if(match){k++;blockK++;loss=0;}
                    else max=Math.max(max,++loss);
                }
            }
            if((i-first+1)%WINDOW==0){
                if(series>=WINDOW&&blockN>0){
                    closed++;
                    double v=blockK/(double)blockN;
                    if(floor==null||v<floor)floor=v;
                }
                blockK=blockN=series=0;
            }
        }
        available=valid;actions=n;hits=k;longestLoss=max;worst=floor;blocks=closed;
        net=k-StatsR27.BASE*n;logLoss=ce;brier=squared;
        actionsHash=StatsR27.sha256(behavior.toString());
    }
    static void requireSelect(ReplayEvaluatorR27.Trace t,EvalContextR27 ctx){
        if(ctx.data.draws!=ctx.labels||(t.from!=ctx.split.trainFrom&&t.from!=ctx.split.selectFrom)||t.to!=ctx.split.selectTo
                ||t.position<0||t.position>10||t.to<=ctx.split.selectFrom)throw new IllegalArgumentException("R24_EXPOSED_SELECT_ONLY");
    }
    Map<String,Object> summary(){
        Map<String,Object> s=new LinkedHashMap<>();
        s.put("opportunities",opportunities);s.put("unscored",opportunities-available);
        s.put("valid",available);s.put("holds",available-actions);
        s.put("actions",actions);s.put("hits",hits);s.put("rate",ratio(hits,actions));
        s.put("coverage",ratio(actions,opportunities));
        s.put("longestObservedActionLosses",actions==0?null:longestLoss);
        s.put("completeScoredBlocks720",blocks);s.put("minimumRate720",worst);
        s.put("meanClassLogLoss",available==0?null:logLoss/available);
        s.put("meanTop3Brier",available==0?null:brier/available);
        s.put("actionHash",actionsHash);
        return s;
    }
    /** Jointly eligible comparisons exclude absent rows. Separately report
     * matched actions. There is no fallback converting missing inputs to wins. */
    static final class Pair {
        final int valid,common,delta,distinct;
        final double gain;
        final String digest;
        Pair(ReplayEvaluatorR27.Trace a,ReplayEvaluatorR27.Trace b,EvalContextR27 ctx){
            requireSelect(a,ctx);requireSelect(b,ctx);
            if(a.position!=b.position)throw new IllegalArgumentException("R24_UNPAIRED_TARGET");
            int n=0,k=0,g=0,diff=0;
            double sum=0;
            StringBuilder rows=new StringBuilder();
            for(int i=ctx.split.selectFrom;i<a.to;i++){
                if(a.skipped[i]||b.skipped[i])continue;
                n++;sum+=a.u[i]-b.u[i];
                if(a.act[i]&&b.act[i]){k++;g+=a.hit[i]-b.hit[i];}
                if(a.act[i]!=b.act[i]||a.act[i]&&a.signature(i)!=b.signature(i))diff++;
                rows.append(ctx.data.ordinals[i]).append('/').append(a.act[i]?a.signature(i):0)
                        .append('/').append(b.act[i]?b.signature(i):0).append('/').append(a.hit[i])
                        .append('/').append(b.hit[i]).append(',');
            }
            valid=n;common=k;delta=g;gain=sum;distinct=diff;digest=StatsR27.sha256(rows.toString());
        }
        Map<String,Object> summary(){
            Map<String,Object> s=new LinkedHashMap<>();
            s.put("valid",valid);s.put("commonActions",common);s.put("changed",distinct);
            s.put("hitDifference",ratio(delta,common));s.put("meanUtilityDifference",valid==0?null:gain/valid);
            s.put("digest",digest);return s;
        }
    }
}
