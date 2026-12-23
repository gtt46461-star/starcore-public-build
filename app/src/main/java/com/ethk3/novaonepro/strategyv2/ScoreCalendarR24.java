package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.QUANTILE_WINDOW;

/**
 * A separate registered selector. Its only inputs are the as-of score and
 * the issue ordinal. A missing result resets label-dependent state exactly
 * as before. A missing scheduled draw also resets the score history. Only
 * prior masses in the last 200 scheduled periods can vote, and at least
 * fifty are required. A late settlement cannot insert a score retrospectively.
 */
final class ScoreCalendarR24 {
    static final String KEY="R24_SCORE_CALENDAR_1";
    static final int MIN=50;
    private final long[] at=new long[QUANTILE_WINDOW];

    static boolean uses(PolicySpecR27 p){
        return p.rule==PolicySpecR27.Rule.SCORE_QUANTILE;
    }
    static boolean quantile(PolicySpecR27 p){
        return uses(p)||p.rule==PolicySpecR27.Rule.QUANTILE;
    }
    static PolicySpecR27 register(PolicySpecR27 p){
        if(p.rule!=PolicySpecR27.Rule.QUANTILE)throw new IllegalArgumentException("R24_SCORE_PARENT");
        return p.withSelector(p.position,PolicySpecR27.Rule.SCORE_QUANTILE,p.threshold,p.rate,p.meta);
    }
    /** Selection of an experiment may use delay information in TRAIN only.
     * Do not consult a label or the reset at the first SELECT row. */
    static boolean delayedTrain(EvalContextR27 ctx){
        ReplayDatasetR27 d=ctx.data;
        if(d.legacyIdentityR31||ctx.labels!=d.draws)return false;
        int start=Math.max(1,ctx.split.trainFrom+1);
        for(int i=start;i<ctx.split.trainTo;i++){
            if((i&63)==0)CooperativeContinuationR26.poll();
            if(d.causal.reset(i)&&d.consecutive(i,1))return true;
        }
        return false;
    }
    void clear(){Arrays.fill(at,0);}
    boolean decide(long issue,double mass,double[] ring,int head,int count,double rate){
        boolean accept=preview(issue,mass,ring,head,count,rate);
        at[head]=issue;
        return accept;
    }
    private void validScore(long issue,double mass,int head,int count){
        if(issue<0||!Double.isFinite(mass)||mass<0||mass>1.0+1e-12||
                (count>0&&issue<=at[(head+at.length-1)%at.length]))
            throw new IllegalArgumentException("R24_SCORE_CLOCK");
    }
    // When the caller needs only a later decision, the vote on this
    // particular date is unobserved. Stamp it under the exact same clock.
    void stampOnly(long issue,double mass,int head,int count){
        validScore(issue,mass,head,count);
        at[head]=issue;
    }
    boolean preview(long issue,double mass,double[] ring,int head,int count,double rate){
        validScore(issue,mass,head,count);
        int eligible=0,below=0;
        for(int n=1;n<=count;n++){
            int i=(head+at.length-n)%at.length;
            if(issue-at[i]>QUANTILE_WINDOW)break;
            if(ring[i]<mass)below++;
            eligible++;
        }
        return eligible>=MIN&&below>=(1-rate)*eligible;
    }
    boolean evaluate(RuleProgramR24.Frame frame,long issue,double mass,double[] p,double[] ring,int head,int count){
        boolean ready=frame.read(p,issue,mass,ring,at,head,count);
        at[head]=issue;
        return ready;
    }
    void write(Map<String,Object> m){
        List<Long> values=new ArrayList<>(at.length);
        for(long t:at)values.add(t);
        m.put(KEY,values);
    }
    void read(Map<?,?> m,int head,int count){
        Object raw=m.get(KEY);
        if(!(raw instanceof List)||((List<?>)raw).size()!=at.length)
            throw new IllegalArgumentException("R24_SCORE_CLOCK_SIZE");
        List<?> ticks=(List<?>)raw;
        long prev=-1;
        for(int j=0;j<at.length;j++){
            int i=(head+at.length-count+j)%at.length;
            Object x=ticks.get(i);
            if(!(x instanceof Long||x instanceof Integer))throw new IllegalArgumentException("R24_SCORE_EPOCH");
            long t=((Number)x).longValue();
            if(j<count?t<=prev:t!=0)throw new IllegalArgumentException("R24_SCORE_ORDER");
            prev=at[i]=t;
        }
    }
    void beforeResume(int head,int count,ReplayDatasetR27 data,int cursor){
        if(count>cursor||count!=0&&(cursor==0||at[(head+at.length-1)%at.length]>data.ordinals[cursor-1]))
            throw new IllegalArgumentException("R24_SCORE_FUTURE");
        for(int j=0;j<count;j++){
            long t=at[(head+at.length-count+j)%at.length];
            int i=Arrays.binarySearch(data.ordinals,0,cursor,t);
            if(i<0||!data.consecutive(cursor-1,cursor-1-i))
                throw new IllegalArgumentException("R24_SCORE_GAP");
        }
    }
}
