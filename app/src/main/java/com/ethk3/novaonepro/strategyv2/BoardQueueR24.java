package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * Size the feedback queue from the very same time boundaries as the
 * predictor. A late draw is not necessarily a pending prediction: there
 * may have been no usable history at its issue. Only read timestamps,
 * segment boundaries and provenance here. No number or hit is needed.
 */
final class BoardQueueR24 {
    private static final int DEPTH=BoardProgramR24.MAX_LAG+1;
    private final int[] peak=new int[DEPTH+1];

    static boolean reset(ReplayDatasetR27 d,int t,long previous,long cutoff){
        return t>0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(previous<=0||cutoff<=previous));
    }
    static boolean receivable(ReplayDatasetR27 d,int t){
        return !d.causal.placeholder(t)&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(t,Long.MAX_VALUE));
    }
    int peak(int depth){
        if(depth<=0||depth>DEPTH)throw new IllegalArgumentException("BOARD_QUEUE_DEPTH");
        return peak[depth];
    }
    BoardQueueR24(ReplayDatasetR27 d,int end){this(d,end,false);}
    BoardQueueR24(ReplayDatasetR27 d,int end,boolean motion){
        if(end<0||end>d.size())throw new IllegalArgumentException("BOARD_QUEUE_END");
        // Legacy controls release before each next step. The independent
        // issue-slot reserve in BoardFieldR24 already covers their one row.
        if(d.legacyIdentityR31)return;
        int[] active=new int[peak.length];
        long prior=-1;
        // One allocation-free fast path for normally arriving draws.
        // Only overlapping receipts need the secondary queue. A priority
        // queue, not FIFO: late publications need not arrive in issue order.
        int recent=-1,depth=0;
        PriorityQueue<Integer> delayed=null;
        for(int t=0;t<end;t++){
            if((t&255)==0)ExecutionBudgetR26.poll();
            long cutoff=d.causal.before(t);
            if(reset(d,t,prior,cutoff)&&!(motion&&BoardMotionTreeR24.bridge(d,t,prior,cutoff))){
                if(delayed!=null)delayed.clear();
                Arrays.fill(active,0);recent=-1;
            }
            prior=cutoff;
            if(cutoff<=0)continue;
            if(delayed!=null)while(!delayed.isEmpty()&&d.knownAtR31[delayed.peek()]<=cutoff){
                int row=delayed.remove();
                for(int h=BoardProgramR24.visible(d,row,DEPTH);h>0;--h)--active[h];
            }
            if(recent>=0&&d.knownAtR31[recent]<=cutoff){
                for(int h=depth;h>0;--h)--active[h];
                recent=-1;
            }
            if(!receivable(d,t))continue;
            int available=BoardProgramR24.visible(d,t,DEPTH);
            if(available==0)continue;
            if(recent>=0){
                if(delayed==null)delayed=new PriorityQueue<>((a,b)->Long.compare(d.knownAtR31[a],d.knownAtR31[b]));
                delayed.add(recent);
            }
            recent=t;depth=available;
            // Every possible coordinate word needs a prefix of this
            // contiguous visible suffix. Deeper programs cannot own a
            // receipt on rows on which only a shorter path could run.
            for(int h=depth;h>0;--h)peak[h]=Math.max(peak[h],++active[h]);
        }
    }
}
