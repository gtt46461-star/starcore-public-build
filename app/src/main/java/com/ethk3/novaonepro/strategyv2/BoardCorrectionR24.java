package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardOrderR24.*;

/**
 * Squared error on ten rows and the outcome of actually switching the
 * winner are different objectives. Score the latter against leaving the
 * position alone, including during periods when the proposal is rejected.
 * No reads of the new draw at nomination, no retrospective act credit.
 */
final class BoardCorrectionR24 {
    static final class Vote {
        final double[] fraction=new double[H];
        int offered=-1;
        boolean active;
    }
    final double[] wins=new double[H],losses=new double[H];
    final double[] plus=new double[H],minus=new double[H],decay=new double[H];
    int through=-1;
    BoardCorrectionR24(){
        Arrays.fill(plus,.25);Arrays.fill(minus,.25);
        for(int h=0;h<H;h++)decay[h]=StrictMath.log(.5)/SPANS[h];
    }
    void tick(int time){
        if(through==time)return;
        if(through>time)throw new IllegalStateException("ORDER_CORRECTION_ORDER");
        for(int h=0;h<H;h++){
            double keep=through<0?1.:StrictMath.exp(decay[h]*(time-through));
            wins[h]*=keep;losses[h]*=keep;
            plus[h]=.25+keep*(plus[h]-.25);
            minus[h]=.25+keep*(minus[h]-.25);
        }
        through=time;
    }
    void compare(Receipt r,double[] rank){
        tick(r.issued);
        Vote v=r.vote;
        r.before=best(r.unadjusted);
        v.offered=best(rank);
        double support=0.;
        for(int h=0;h<H;h++){
            // Signed edge of the prior symmetric beta predictive.
            // Frozen per ticket so a late receipt never uses newer odds.
            v.fraction[h]=(wins[h]-losses[h])/(2.+wins[h]+losses[h]);
            support+=plus[h];
        }
        // Previous directional wins must outweigh the two alternatives:
        // no reproducible benefit, or evidence going the other way.
        v.active=r.before>=0&&v.offered>=0&&r.before!=v.offered&&
                support>H*.5&&plus[0]>=minus[0];
        if(!v.active)System.arraycopy(r.unadjusted,0,rank,0,rank.length);
        r.after=best(rank);
    }
    void settle(Ticket q,int[] y,int time){
        Receipt r=q.order;
        Vote v=r.vote;
        tick(time);
        if(v.offered<0||r.before<0||r.before==v.offered)return;
        int b=r.before,j=v.offered;
        int sign=((q.masks[j]>>>(y[j]-1))&1)-((q.masks[b]>>>(y[b]-1))&1);
        if(sign==0)return;
        for(int h=0;h<H;h++){
            double a=StrictMath.exp(decay[h]*(time-r.issued-1));
            double f=v.fraction[h];
            // Likelihood of the observed side of the discordance against
            // the symmetric reference. Ties receive no directional vote.
            double gain=plus[h]*StrictMath.pow(1.+Math.max(0.,f)*sign,a);
            double cost=minus[h]*StrictMath.pow(1.+Math.min(0.,f)*sign,a);
            double normal=1.-plus[h]-minus[h]+gain+cost;
            plus[h]=gain/normal;minus[h]=cost/normal;
            if(sign>0)wins[h]+=a;else losses[h]+=a;
        }
    }
}
