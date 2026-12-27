package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardComplementR35.FLOOR;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.QUANTILE_WINDOW;

/**
 * A single sequence of revealed, voluntary waits. No context bins or
 * selective updates. A mixture likelihood ratio supplies a prequential
 * forecast. A fall from its running peak can only suspend new additions.
 * Past failures remain in every component, including after recovery.
 */
final class PooledWaitR35 {
    static final int KIND=58;
    static final String LABEL="未选期整体收益与回撤保护";
    // Uniform prior over fixed excess-return fractions. A mixture of
    // likelihood ratios uses the same observation in every component.
    private static final double[] ALT={.37,.40,.45,.50,.60,.70,.80,.90};
    private static final double[] WIN=new double[ALT.length],LOSS=new double[ALT.length];
    private static final double START=StrictMath.log(20.),BRAKE=StrictMath.log(4.);
    static {
        for(int i=0;i<ALT.length;i++){
            WIN[i]=StrictMath.log(ALT[i]/FLOOR);
            LOSS[i]=StrictMath.log((1.-ALT[i])/(1.-FLOOR));
        }
    }
    private final double[] component=new double[ALT.length];
    private final long[] calendar=new long[ScoreCalendarR24.MIN];
    // Bound new exposure on the same scheduled clock as the selector.
    // Old actions are irrevocable. Reference decisions always have priority,
    // even when a rising score has temporarily exhausted the window.
    private final long[] actions=new long[QUANTILE_WINDOW];
    private int issued,head,active,total;
    private long date;
    private BoardTimingR24.Record current;
    private boolean learn,add;
    int n,hits;
    double logRatio,peak,forecast;

    PooledWaitR35(){
        for(double p:ALT)forecast+=p/ALT.length;
    }

    double issue(BoardTimingR24 clock,BoardTimingR24.Record ticket,int site){
        if(current!=null)throw new IllegalStateException("R35_POOL_UNDECIDED");
        current=ticket;
        int t=ticket.t;
        long ordinal=clock.d.ordinals[t];
        date=ordinal;
        while(active>0&&date-actions[head]>=QUANTILE_WINDOW){
            head=(head+1)%actions.length;
            active--;
        }
        int next=issued%calendar.length;
        learn=issued>=calendar.length&&ordinal-calendar[next]<=QUANTILE_WINDOW
                &&clock.d.consecutive(t,1)&&BoardComplementR35.context(clock.field,t,site)>=0;
        calendar[next]=ordinal;issued++;
        double discount=StrictMath.exp(logRatio-peak);
        double lower=n==0?0.:StatsR27.wilson(hits,n,StatsR27.Z95_ONE_SIDED)[0];
        add=learn&&n>=ScoreCalendarR24.MIN&&lower>FLOOR&&logRatio>=START&&peak-logRatio<BRAKE;
        clock.predicted=forecast;
        clock.localSupport=n;
        clock.advantage=lower-FLOOR;
        // The quantile ranks only the potential addition. Contract pHit,
        // the original site and its K3 are never changed by this statistic.
        return discount*(forecast-FLOOR);
    }

    boolean decide(boolean ranked,boolean reference){
        if(current==null)throw new IllegalStateException("R35_POOL_NO_TICKET");
        if(learn&&!reference)current.waitGroup=0;
        current=null;
        boolean act=reference;
        if(!act&&ranked&&add){
            int span=Math.min(issued,QUANTILE_WINDOW);
            // Reserve some room for subsequent reference decisions. Neither
            // interval is an accuracy claim or consent to exceed MAX_ACT.
            act=StatsR27.wilson(active+1L,span,StatsR27.Z95_ONE_SIDED)[1]<=SuccessiveHalvingR27.MAX_ACT
                    &&StatsR27.wilson(total+1L,issued,StatsR27.Z95_ONE_SIDED)[1]<=SuccessiveHalvingR27.MAX_ACT;
        }
        if(act){
            if(active==actions.length)throw new IllegalStateException("R35_POOL_EXPOSURE_CLOCK");
            actions[(head+active)%actions.length]=date;
            active++;total++;
        }
        return act;
    }

    void settle(BoardTimingR24.Record ticket,int hit){
        if(ticket.waitGroup==-1)return;
        if(ticket.waitGroup!=0||(hit!=0&&hit!=1))throw new IllegalStateException("R35_POOL_BAD_OUTCOME");
        // All arrivals, including late ones, count once in disclosure order.
        double maximum=Double.NEGATIVE_INFINITY;
        for(int i=0;i<component.length;i++){
            component[i]+=hit==1?WIN[i]:LOSS[i];
            maximum=Math.max(maximum,component[i]);
        }
        double total=0.,expected=0.;
        for(int i=0;i<component.length;i++){
            double w=StrictMath.exp(component[i]-maximum);
            total+=w;expected+=w*ALT[i];
        }
        logRatio=maximum+StrictMath.log(total/component.length);
        peak=Math.max(peak,logRatio);forecast=expected/total;
        n++;hits+=hit;
        ticket.waitGroup=-2;
    }
}
