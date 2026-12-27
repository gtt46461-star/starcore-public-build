package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.FoldClock35Test.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class AtomRecovery35Test {
    static ReplayDatasetR27 missing(ReplayDatasetR27 d){
        int first=SplitR27.of(d,null).selectFrom;
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<d.size();i++)rows.add(i!=first?d.rowR31(i):
            new ReplayDatasetR27.Row(d.issues[i],d.ordinals[i],d.draws[i],-1,-1,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        return ReplayDatasetR27.of(rows);
    }
    static long now(ReplayDatasetR27 d){return d.knownAtR31[d.size()-1]+10;}
    @Test public void emptySelectionWaitsForActualNewInput(){
        var one=dataset(1,READER);
        assertEquals("R23_WAIT_SPLIT_CLOCK_SELECT_EMPTY",assertThrows(IllegalStateException.class,
            ()->AtomInputPlanR23.prepare(one,now(one))).getMessage());
    }
    @Test public void unavailableOpeningCannotUseTheExportClock(){
        var absent=missing(dataset(180,ReplayDatasetR27.READER_ABI_R31));
        for(long asOf:new long[]{now(absent),Long.MAX_VALUE})
            assertEquals("R23_WAIT_SPLIT_CLOCK_FIRST_OPEN",assertThrows(IllegalStateException.class,
                ()->AtomInputPlanR23.prepare(absent,asOf)).getMessage());
    }
    @Test public void aGapOrUntrustedOffsetCannotMoveLabelsBetweenRoles(){
        var original=dataset(180,READER);
        var split=SplitR27.of(original,null);
        for(int train:new int[]{split.trainTo-1,split.trainTo+1})
            assertEquals("R23_WAIT_SPLIT_CLOCK_TRAIN_GAP",assertThrows(IllegalStateException.class,
                ()->AtomInputPlanR23.requireClock(original,train,split.selectFrom,split.selectTo)).getMessage());
        for(int[] offsets:new int[][]{{-1,126,180},{126,-1,180},{126,126,181},{0,181,181}})
            assertEquals("R23_WAIT_SPLIT_CLOCK_OUT_OF_RANGE",assertThrows(IllegalStateException.class,
                ()->AtomInputPlanR23.requireClock(original,offsets[0],offsets[1],offsets[2])).getMessage());
        var canonical=AtomInputPlanR23.prepare(original,now(original));
        assertEquals(24,canonical.sourceRow(0));
        assertEquals(split.trainTo,canonical.sourceRow(canonical.trainRows));
        assertEquals(split.selectTo-1,canonical.sourceRow(canonical.rows()-1));
    }
}
