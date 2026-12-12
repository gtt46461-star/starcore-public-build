package com.ethk3.novaonepro.r952;
import static org.junit.Assert.*;
import org.junit.Test;

public final class TrainingSliceR24Test {
    @Test public void sixOriginalTurnsSurviveShortAndExactTails(){
        int next=0;
        int[] visits=new int[6];
        for(int j=0;j<24;j++){
            int n=next==0?125:250;
            assertEquals(n,TrainingSliceR24.minimum(next));
            for(int k=0;k<3;k++)assertEquals(next,TrainingSliceR24.next(next,n-1));
            visits[next]++;
            next=TrainingSliceR24.next(next,n);
        }
        assertArrayEquals(new int[]{4,4,4,4,4,4},visits);
        assertThrows(IllegalArgumentException.class,()->TrainingSliceR24.next(6,350));
    }
    @Test public void onlyDurableProgressCounts(){
        assertNull(TrainingSliceR24.taskOutput("YIELDED","","0","0","old"));
        assertNull(TrainingSliceR24.taskOutput("WAIT_INPUT","","0","1",null));
        assertNull(TrainingSliceR24.taskOutput("RUNNING","x","0","1","x"));
        assertNull(TrainingSliceR24.taskOutput("FAILED_TERMINAL","error","0","1","error"));
        assertEquals("result",TrainingSliceR24.taskOutput("COMPLETED","result","0","1","page"));
        assertEquals("page",TrainingSliceR24.taskOutput("YIELDED","","0","1","page"));
    }
    @Test public void distinguishPressureFromBudgetAndInterruption(){
        assertNull(TrainingSliceR24.pause(1,false,false,false));
        assertEquals("TRAIN_SLICE_EXHAUSTED",TrainingSliceR24.pause(0,false,false,false));
        assertEquals("REALTIME_PRIORITY",TrainingSliceR24.pause(10,true,false,false));
        assertEquals("SETTLEMENT_PRIORITY",TrainingSliceR24.pause(1,true,true,false));
        assertEquals("TRAIN_WORKER_INTERRUPTED",TrainingSliceR24.pause(1,true,true,true));
        assertEquals("TRAIN_OWNER_YIELDED",TrainingSliceR24.preemption(new RuntimeException()));
    }
}
