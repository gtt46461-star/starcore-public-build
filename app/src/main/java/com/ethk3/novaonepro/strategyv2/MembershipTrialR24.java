package com.ethk3.novaonepro.strategyv2;

/**
 * The conditional member distribution is a challenger, not a command.
 * Only a win exclusive to one of the two three-element sets breaks a tie.
 * Neither hold/act status nor the membership chosen by the router can
 * remove an unfavourable observation. This is a research switch, not
 * certification, an independent test or a source of financial outcomes.
 */
final class MembershipTrialR24 {
    private static final double LOG_TWENTY=StrictMath.log(20.);
    // Running conditional likelihood ratios against exchangeability on
    // the symmetric difference of two equally sized sets. Each
    // direction competes on the same pinned observations. A switch
    // restarts the comparison, and late tickets from the closed epoch
    // are never counted in the new one.
    int since,won,lost,changes;
    double logFor,logAgainst;
    boolean active;
    void clear(int first){
        since=first;won=lost=0;
        logFor=logAgainst=0.;active=false;
    }
    void settle(int issued,int now,int incumbent,int proposed,int j){
        if(issued<since||incumbent==0||proposed==0||incumbent==proposed)return;
        if(issued>=now||j<0||j>=10||Integer.bitCount(incumbent)!=3||Integer.bitCount(proposed)!=3
                ||((incumbent|proposed)&~1023)!=0)throw new IllegalArgumentException("MEMBERSHIP_PAIR");
        int k=1<<j;
        if(((incumbent^proposed)&k)==0)return;
        boolean win=(proposed&k)!=0;
        // When the incumbent remains better for a long time, a new
        // observation must still be able to start a new comparison.
        // Compare a uniform split to a 3:1 preference over one-sided
        // observations. Keep the best still-supported change point in
        // each direction. These are descriptive CUSUMs, not p-values.
        double delta=win?StrictMath.log(1.5):StrictMath.log(.5);
        double reverse=win?StrictMath.log(.5):StrictMath.log(1.5);
        logFor=Math.max(0.,logFor+delta);
        logAgainst=Math.max(0.,logAgainst+reverse);
        if(win)won++;else lost++;
        if(!active&&logFor>=LOG_TWENTY){
            active=true;changes++;since=now;won=lost=0;logAgainst=0.;
        }else if(active&&logAgainst>=LOG_TWENTY){
            changes++;clear(now);
        }
    }
}
