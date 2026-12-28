package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardComplementR35.FLOOR;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.QUANTILE_WINDOW;

/**
 * A frozen directed edge from a prior permutation to the current board.
 * Estimate three different events in reveal order. The digit may move along
 * that edge, the chosen K3 may win on aligned waits, and its winning number
 * may be the source itself. All three are required before adding exposure. The original K3 and calibration are fixed.
 */
final class SourceMigrationR35 {
    static final int KIND=59;
    private static final double START=StrictMath.log(20.), DRAWDOWN=StrictMath.log(4.);
    private final int from,to;
    private final long[] acted=new long[QUANTILE_WINDOW];
    private int head,active,issued,total,sinceGap;
    private long ordinal;
    private BoardTimingR24.Record current;
    private boolean ready,aligned;
    final Process transfer=new Process(.10),waits=new Process(FLOOR),within=new Process(1./3.);

    // Capital against a bounded conditional mean. Forecasts are stamped on
    // the issue ticket before either result can be seen. Never reset a loss
    // when a drawdown disables additions. These are research screens only.
    static final class Process {
        final double bound;
        int n,hits;
        double logCapital,peak;
        Process(double threshold){bound=threshold;}
        double estimate(){return Math.max(bound,(hits+.5)/(n+1.));}
        double lower(){return n==0?0.:StatsR27.wilson(hits,n,StatsR27.Z95_ONE_SIDED)[0];}
        boolean stable(double low){
            return n>=ScoreCalendarR24.MIN && low>bound && logCapital>=START && peak-logCapital<DRAWDOWN;
        }
        void reveal(double prior,int y){
            if(!(prior>=bound&&prior<1.)||(y!=0&&y!=1))throw new IllegalArgumentException("R35_FLOW_RESULT");
            logCapital+=y==1?StrictMath.log(prior/bound):StrictMath.log((1.-prior)/(1.-bound));
            peak=Math.max(peak,logCapital);n++;hits+=y;
        }
    }
    SourceMigrationR35(int src,int dst){
        if(src<0||src>=10||dst<0||dst>=10)throw new IllegalArgumentException("R35_DIRECTION");
        from=src;to=dst;
    }

    // A gap invalidates short-range continuity. Preserve prior capital,
    // losses and exposure, while requiring fresh settlements before use.
    void discontinuity(){
        if(current!=null)throw new IllegalStateException("R35_FLOW_UNDECIDED");
        sinceGap=0;
    }
    static boolean visible(ReplayDatasetR27 d,int t){
        return t>0&&d.consecutive(t,1)&&BoardProgramR24.visible(d,t,1)==1
                &&!d.causal.placeholder(t-1)
                &&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t-1,d.causal.before(t)));
    }
    double issue(BoardTimingR24 clock,BoardTimingR24.Record ticket,int site){
        if(current!=null)throw new IllegalStateException("R35_FLOW_UNDECIDED");
        current=ticket;
        int t=ticket.t;
        ordinal=clock.d.ordinals[t];
        issued++;
        while(active>0&&ordinal-acted[head]>=QUANTILE_WINDOW){
            head=(head+1)%acted.length;active--;
        }
        aligned=false;ready=false;
        clock.localSupport=waits.n;
        clock.predicted=waits.estimate();
        clock.advantage=0.;
        if(!visible(clock.d,t))return 0.;
        int number=clock.d.draws[t-1][from];
        if(number<1||number>10)throw new IllegalStateException("R35_FLOW_DIGIT");
        // Keep the legal digit itself. A late insert cannot change an issued edge.
        ticket.waitGroup=number;
        ticket.forecasts[0]=transfer.estimate();
        ticket.forecasts[1]=clock.predicted;
        ticket.forecasts[2]=within.estimate();
        aligned=site==to && (clock.field.rows.members(t,site)&(1<<(number-1)))!=0;
        if(!aligned)return 0.;
        double move=transfer.lower(),win=waits.lower();
        ready=sinceGap>=ScoreCalendarR24.MIN&&transfer.stable(move)&&waits.stable(win)&&within.stable(within.lower());
        clock.advantage=win-FLOOR;
        return Math.max(0.,move-.10)*Math.max(0.,win-FLOOR);
    }
    boolean decide(boolean ranked,boolean reference){
        if(current==null)throw new IllegalStateException("R35_FLOW_MISSING");
        // The second process sees every aligned, voluntary wait, whether
        // or not it was selected. Reference hits are never reassigned.
        if(!reference&&aligned)current.waitGroup+=10;
        current=null;
        boolean act=reference;
        if(!act&&ready&&ranked){
            int span=Math.min(issued,QUANTILE_WINDOW);
            act=StatsR27.wilson(active+1L,span,StatsR27.Z95_ONE_SIDED)[1]<=SuccessiveHalvingR27.MAX_ACT
                    &&StatsR27.wilson(total+1L,issued,StatsR27.Z95_ONE_SIDED)[1]<=SuccessiveHalvingR27.MAX_ACT;
        }
        if(act){
            if(active>=acted.length)throw new IllegalStateException("R35_FLOW_CLOCK");
            acted[(head+active)%acted.length]=ordinal;active++;total++;
        }
        return act;
    }
    void settle(BoardTimingR24.Record ticket,int digit,int hit){
        int key=ticket.waitGroup;
        if(key==-1)return;
        if(key<1||key>20||digit<1||digit>10||hit<0||hit>1)throw new IllegalStateException("R35_FLOW_TICKET");
        int prior=key>10?key-10:key;
        transfer.reveal(ticket.forecasts[0],digit==prior?1:0);
        sinceGap++;
        if(key>10){
            waits.reveal(ticket.forecasts[1],hit);
            if(hit==1)within.reveal(ticket.forecasts[2],digit==prior?1:0);
        }
        ticket.waitGroup=-2;
    }
}
