package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.AllocationHistoryR24.State;
import static com.ethk3.novaonepro.strategyv2.AllocationShapeR24.edge;

/**
 * A candidate cutoff cannot retire an earlier regime on the outcomes
 * that selected it. Freeze two moment predictions and ask for paired
 * improvement on subsequently issued, subsequently visible draws. The
 * running suffix is separate from these frozen validation forecasts.
 */
final class AllocationBreakR24 {
    final State suffix=new State();
    int term=-1,after,limit;
    double base,trial;
    int paired;
    double gain,squares;
    int proposed,accepted,rejected,abandoned,dependence,compared;
    void cancel(){
        if(term>=0){term=-1;abandoned++;}
    }
    void discardFrom(int first){
        if(term<0)return;
        if(term<AllocationLossR24.D?term>=first:term>=edge(first,0)){
            cancel();return;
        }
        suffix.discardFrom(first);
    }
    void propose(int now,int coordinate,State all,State later){
        if(term>=0||coordinate<0)return;
        double a=all.whole.sum[coordinate]/(1.+all.whole.seen[coordinate]);
        double b=later.whole.sum[coordinate]/(1.+later.whole.seen[coordinate]);
        if(a==b)return;
        base=a;trial=b;term=coordinate;after=now;proposed++;
        limit=later.size;paired=0;gain=squares=0.;
        suffix.clear();suffix.plus(later,1);
    }
    boolean take(int issued,State point){
        if(term<0)return false;
        // Assimilation is ordered by visibility. The comparison has
        // the additional requirement of issue after registration.
        suffix.plus(point,1);
        if(issued<after)return false;
        if(point.whole.seen[term]!=0){
            double y=point.whole.sum[term];
            double delta=(trial-base)*(2.*y-base-trial);
            gain+=delta;squares+=delta*delta;paired++;compared++;
            if(!Double.isFinite(gain+squares))throw new IllegalStateException("R24_BREAK_SCORE");
            if(paired>=2&&gain*gain>squares){
                if(gain>0){
                    accepted++;
                    if(term>=AllocationLossR24.D)dependence++;
                    term=-1;return true;
                }
                rejected++;term=-1;return false;
            }
        }
        // Do not hold an unresolved challenge for longer than the
        // segment that nominated it. No comparison is a positive.
        if(--limit<=0)cancel();
        return false;
    }
}
