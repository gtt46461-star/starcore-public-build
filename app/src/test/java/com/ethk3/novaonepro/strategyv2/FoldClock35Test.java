package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import org.junit.Test;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import static org.junit.Assert.*;

public final class FoldClock35Test {
    static final String READER="R35_REPLAY_STRICT_FOLDS_1";
    static ReplayDatasetR27 dataset(int n,String reader){
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        var rng=new StatsR27.SplitMix(709);
        for(int k=0;k<n;k++){
            long ordinal=720L*3000+k;
            String target=TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
            long open=StageClock.due(target);
            rows.add(new ReplayDatasetR27.Row(target,ordinal,ReplayDatasetR27.randomPermutation(rng),
                    open,open+900,reader,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void earlierBytesKeepTheirOriginalSplitButFreshReadsReserveTwoLaterFolds(){
        var earlier=dataset(5000,ReplayDatasetR27.READER_ABI_R31);
        var recent=dataset(5000,READER);
        var s=SplitR27.of(recent,null);var old=SplitR27.of(earlier,null);
        assertNotEquals(earlier.datasetHash,recent.datasetHash);
        assertEquals(3600,old.holdoutFrom);assertEquals(3600,old.selectTo);
        assertEquals(old.holdoutFrom,s.holdoutFrom);assertEquals(old.holdoutTo,s.holdoutTo);
        assertEquals(1059,s.selectSize());
        assertTrue(s.selectTo<s.holdoutFrom);
        assertEquals("H_CALIBRATE",s.role(s.selectTo));
        assertEquals("H_INDEPENDENT",s.role(s.holdoutFrom-1));
        assertEquals("H_CONFIRM",s.role(s.holdoutFrom));
    }
    @Test public void exactCutoffIsNotEvidenceForTheNewClock(){
        var d=dataset(2160,READER);
        int t=SplitR27.of(d,null).trainTo;
        d.knownAtR31[t-1]=d.openTimeR31[t]-5000;
        var copy=d.withDraws(d.draws);
        assertFalse(copy.causal.label(t-1));assertFalse(copy.causal.feedsNext(t-1));
        d.knownAtR31[t-1]--;
        copy=d.withDraws(d.draws);
        assertTrue(copy.causal.label(t-1));assertTrue(copy.causal.feedsNext(t-1));
    }
    @Test public void allCutsPurgeSpansAndWithholdDegradedOrIncompleteBlocks(){
        var d=dataset(5000,READER);
        var s=SplitR27.of(d,null);
        assertTrue(s.isolated());
        int[] ends={s.trainTo,s.selectTo,s.calibrationTo,s.holdoutFrom,s.holdoutTo};
        for(int end:ends){
            for(int h:new int[]{1,5,10}){
                assertTrue(s.eligible(d,end-h,h));
                if(h>1)assertFalse(s.eligible(d,end-h+1,h));
            }
            if(end!=s.holdoutTo)d.knownAtR31[end-1]=d.openTimeR31[end]-5000;
        }
        var late=d.withDraws(d.draws);
        for(int end:ends)if(end!=s.holdoutTo){
            assertFalse(s.eligible(late,end-1,1));assertFalse(s.eligible(late,end-10,10));
        }
        assertFalse(s.eligible(d,s.holdoutTo,1));assertFalse(s.eligible(d,-1,5));
        assertFalse(s.eligible(d,5000,1));assertFalse(s.eligible(d,7,Integer.MAX_VALUE));
        var degraded=SplitR27.of(d,Set.of(s.holdoutBlock));
        assertFalse(degraded.eligible(d,s.holdoutFrom,1));
        assertEquals("OPEN",degraded.role(s.holdoutFrom));
        assertFalse(SplitR27.of(dataset(2159,READER),null).holdoutAvailable);
    }
    @Test public void changingSuffixDoesNotReassignEarlierRolesOrRepairAGap(){
        var d=dataset(5000,READER);var s=SplitR27.of(d,null);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<d.size();i++)if(i!=133)rows.add(d.rowR31(i));
        var gap=ReplayDatasetR27.of(rows);
        assertFalse(SplitR27.of(gap,null).eligible(gap,130,5));
        assertTrue(SplitR27.of(gap,null).eligible(gap,133,10));
        var changed=d.withDraws(d.draws);
        for(int i=s.selectTo;i<d.size();i++)changed.draws[i]=ReplayDatasetR27.randomPermutation(new StatsR27.SplitMix(i));
        changed=changed.withDraws(changed.draws);
        assertNotEquals(d.datasetHash,changed.datasetHash);
        assertEquals(s.describe(),SplitR27.of(changed,null).describe());
        assertEquals(d.causal.cohort(s.selectTo,Long.MAX_VALUE),changed.causal.cohort(s.selectTo,Long.MAX_VALUE));
    }
}
