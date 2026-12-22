package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.List;

/** Split only historical TRAIN. The cut rule may read disclosure clocks
 * inside the training boundary. It never sees outcomes. No row is
 * reclassified as live and the predictor still observes the real gaps.
 * A late result may train the model once visible. It cannot act as an
 * on-time sample for balancing these cuts. */
final class BoardCalendarR24 {
    private final int start,end;
    private final int[] ready;
    private int n;
    private boolean contiguous=true;
    BoardCalendarR24(EvalContextR27 c,int start,int end,int need,int warm){
        var d=c.data;
        if(start<c.split.trainFrom||end<=start||end>c.split.trainTo||end!=ReplayEvaluatorR27.allowedRowsR24(end)
                ||need<1||need>BoardProgramR24.MAX_LAG+1||warm<0)
            throw new IllegalArgumentException("BOARD_CALENDAR_TRAIN_ONLY");
        this.start=start;this.end=end;ready=new int[end-start];
        int connected=0;
        for(int i=start;i<end;i++){
            if((i&127)==0)CooperativeContinuationR26.poll();
            boolean next=i==start||d.consecutive(i,1);
            if(!d.legacyIdentityR31&&i>start&&(d.causal.before(i)<=0||d.causal.before(i)<=d.causal.before(i-1)))next=false;
            if(!next){contiguous=false;connected=0;}
            if(!d.causal.label(i)||d.causal.placeholder(i)||!d.legacyIdentityR31&&
                    !d.recordedDrawKnownByR341(i,d.causal.before(i+1))){
                contiguous=false;connected=0;continue;
            }
            if(connected>=need+warm)ready[n++]=i;
            connected++;
        }
    }
    int cut(int a,int b){
        if(a<=0||a>=b||b<=0)throw new IllegalArgumentException("BOARD_CALENDAR_RATIO");
        // Retain the established chronological cuts on clean segments.
        // Insufficient support is still handled by the original stage
        // minima, never by buying extra data beyond TRAIN.
        if(contiguous||n<Math.max(6,b))return start+(int)((long)(end-start)*a/b);
        return ready[(int)((long)n*a/b)];
    }
    List<Object> audit(){
        return Arrays.asList(contiguous?"CONTIGUOUS":n<6?"SPARSE":"VISIBLE_FORECASTS",start,end,n);
    }
}
