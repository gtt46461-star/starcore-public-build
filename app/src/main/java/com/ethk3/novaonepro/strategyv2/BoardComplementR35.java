package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.QUANTILE_WINDOW;

/**
 * Estimate value on the complement of the original action set. The reference
 * always owns its outcomes. Only its voluntary waits can train this learner.
 * One ticket belongs to one scheduled issue, irrespective of board size.
 */
final class BoardComplementR35 {
    static final int KIND=57;
    static final String LABEL="原规则未选期的增益与衰减";
    // The current and previous chosen sites may differ. The earlier
    // coordinate was fixed on the preceding forecast, not when it settled.
    static String axis(int i){return i==5?"上期所选位置的跨期保留":BoardRowsR24.AXES[i];}
    static int context(BoardFieldR24.Tape tape,int t,int site){
        int earlier=tape.at(t-1)-1;
        if(earlier<0)return -1;
        int current=tape.rows.coordinates(t,site)&31;
        int prior=(tape.rows.coordinates(t-1,earlier)>>>4)&1;
        return current|(prior<<5);
    }
    static final double FLOOR=WinEnvelopeR24.MIN/100.;
    private static final double HALF_LIFE=64., RETAIN=StrictMath.pow(.5,1./HALF_LIFE);
    private final int[] trials=new int[4],wins=new int[4];
    private final double[] shortTrials=new double[4],shortWins=new double[4];
    private final long[] calendar=new long[ScoreCalendarR24.MIN];
    private int issued;
    int n,hits;
    double evidence;
    private BoardTimingR24.Record current;
    private boolean mature,add;
    private int group;

    void tick(){
        for(int i=0;i<4;i++){
            shortTrials[i]*=RETAIN;
            shortWins[i]*=RETAIN;
        }
    }

    double issue(BoardTimingR24 clock,BoardTimingR24.Record ticket,int site){
        if(current!=null)throw new IllegalStateException("R35_COMPLEMENT_UNDECIDED");
        current=ticket;
        long ordinal=clock.d.ordinals[ticket.t];
        int next=issued%calendar.length;
        mature=issued>=calendar.length&&ordinal-calendar[next]<=QUANTILE_WINDOW;
        calendar[next]=ordinal;
        issued++;
        int state=context(clock.field,ticket.t,site);
        mature&=state>=0&&clock.d.consecutive(ticket.t,1);
        group=state<0?0:((state>>>clock.form.a)&1)|(((state>>>clock.form.b)&1)<<1);
        // Hierarchical beta means. The four cells are disjoint on the
        // selected site. Use all OTHER cells to centre this site's prior.
        double outside=(hits-wins[group]+10.*FLOOR)/(n-trials[group]+10.);
        double mean=(wins[group]+12.*outside)/(trials[group]+12.);
        double recent=(shortWins[group]+8.*FLOOR)/(shortTrials[group]+8.);
        double lower=Math.min(mean,recent);
        add=mature&&n>=ScoreCalendarR24.MIN&&trials[group]>=8&&shortTrials[group]>=4.
                &&evidence>=StrictMath.log(20.)&&lower>FLOOR;
        clock.predicted=mean;
        clock.advantage=lower-FLOOR;
        clock.localSupport=shortTrials[group];
        // This ranks a second calendar. It never replaces the original
        // K3 probability, which remains the sole input to calibration.
        return lower;
    }

    boolean decide(boolean ranked,boolean reference){
        if(current==null)throw new IllegalStateException("R35_COMPLEMENT_NO_TICKET");
        if(mature&&!reference)current.waitGroup=group;
        current=null;
        return reference||(ranked&&add);
    }

    void settle(BoardTimingR24.Record ticket,int hit,int age){
        int cell=ticket.waitGroup;
        if(cell==-1)return;
        if(cell<0||cell>=4||age<0||(hit!=0&&hit!=1))
            throw new IllegalStateException("R35_COMPLEMENT_INVALID_RESULT");
        // The predictive likelihood ratio is updated in reveal order.
        // Choose p before reading this response. Clamping below at FLOOR
        // makes every factor conservative for a conditional mean <= FLOOR.
        // The running statistic is only an exploration filter.
        double p=Math.max(FLOOR,(hits+10.*FLOOR)/(n+10.));
        evidence+=hit==1?StrictMath.log(p/FLOOR):StrictMath.log((1.-p)/(1.-FLOOR));
        double weight=age==0?1.:StrictMath.pow(RETAIN,age);
        shortTrials[cell]+=weight;
        shortWins[cell]+=weight*hit;
        trials[cell]++;wins[cell]+=hit;n++;hits+=hit;
        ticket.waitGroup=-2;
    }
}
