package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.*;

/**
 * The input can remain stationary while a conditional relationship
 * reverses. Measure that separately, at the issue probabilities that
 * actually reached the output. An unproven run of misses gives no signal.
 * A profitable historic run is not itself evidence for its continuation.
 *
 * Compare the selected-set Bernoulli log score to the reference mass.
 * A turning point costs the code for a location in the observed sequence.
 * Both the past advantage and the subsequent deterioration must cover
 * the price. Neither total is a certificate or an outcome of BET.
 */
final class ResponseShockR24 {
    final int[] prefix=new int[8*K],suffix=new int[8*K],all=new int[8*K];
    int previous,volume,length,paid,misses;
    double score,peak,gain;
    long start;
    void clear(){
        previous=volume=length=paid=misses=0;score=peak=gain=0.;start=0L;
        Arrays.fill(all,0);Arrays.fill(prefix,0);Arrays.fill(suffix,0);
    }
    boolean pay(long ordinal,int cell,int y,int key,double[] forecast,int at,double factor,int alarms){
        int set=key&SetReliabilityR24.MASK;
        if(volume==0)start=ordinal;
        all[cell*K+y]++;suffix[cell*K+y]++;volume++;length++;
        if(set==0)return false;
        double raw=SetReliabilityR24.mass(set,forecast,at);
        final double base=SetReliabilityR24.BASE;
        double q=base+factor*(raw-base);
        require(q>base&&q<1.);
        boolean hit=(set&(1<<y))!=0;
        score+=hit?StrictMath.log(q/base):StrictMath.log((1.-q)/(1.-base));
        paid++;
        if(!hit)misses++;
        if(score>=peak){
            peak=score;previous=length;volume=0;
            System.arraycopy(all,0,prefix,0,all.length);
            Arrays.fill(suffix,0);misses=0;
            return false;
        }
        double price=StrictMath.log((paid+1.)*(alarms+2.));
        gain=Math.min(peak,peak-score)-price;
        return !hit&&gain>0.&&misses>=2&&previous>0;
    }
}
