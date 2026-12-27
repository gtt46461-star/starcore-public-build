package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardRaceR24.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

/** The original H06 calendar. Every test leaves TRAIN, SELECT and the sealed window in place. */
public final class FrozenGap35Test {
    static ReplayDatasetR27 data(){return ReplayDatasetR27.synthetic(5000,11,new int[]{700,1900}).planted(.4,5);}
    static BoardGrowthR24.Proposal measureGap(EvalContextR27 c, String op){
        var split=c.split;
        var clock=new BoardCalendarR24(c,split.trainFrom,split.trainTo,MAX_LAG+1,24);
        var g=new BoardGrowthR24(c,new CreationBudgetR31(15,1L<<40,1L<<32),0,new LinkedHashMap<>());
        var q=new BoardGrowthR24.Proposal(PolicyAstR27.leaf(op,0,0));
        measure(g,q,clock.cut(1,4),clock.cut(2,3),clock.cut(5,6),split.trainTo,1);
        System.out.println("R35_FROZEN_RACE "+op+" fit="+q.train+" support="+Arrays.toString(q.count));
        assertEquals(1728,q.fixed.begin);
        assertEquals(2188,q.fixed.cut);
        assertEquals(2593,q.fixed.end);
        return q;
    }
    @Test public void resetAfterFreezeNeedsNewHistoryButNoNewLearning(){
        var d=data();
        try(var f=new FeatureCacheR27(d);var ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var q=measureGap(ctx,TRANSPORT);
            assertEquals(405,q.count[1]);
            assertTrue(q.train>500);
            assertEquals(1900-1728+2188-1924,q.count[0]);
            for(int t=1900;t<1924;t++)assertEquals(-1,q.fixed.submitted[t-q.fixed.begin]);
            assertNotNull(q.lane);
        }
    }
    @Test public void postFreezeLabelsNeverChangeFixedForecastOnEitherSideOfGap(){
        var d=data();var split=SplitR27.of(d,null);
        int[][] other=d.draws.clone();
        for(int t=1728;t<other.length;t++)other[t]=t<split.trainTo?d.draws[t-91]:null;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null);var control=new EvalContextR27(f,split,other)){
            var a=measureGap(c,BoardAdaptiveR24.LOCAL);
            var b=measureGap(control,BoardAdaptiveR24.LOCAL);
            assertEquals(405,a.count[1]);assertEquals(a.train,b.train);
            int active=0,changed=0,learned=0;
            for(int i=0;i<a.fixed.submitted.length;i++){
                int x=a.fixed.submitted[i],y=b.fixed.submitted[i];
                assertEquals(x&~HIT,y&~HIT);
                if(i>=a.fixed.cut-a.fixed.begin){
                    if(x>0)active++;
                    if(x!=y)changed++;
                    if((a.lane.submitted[i]&~HIT)!=(b.lane.submitted[i]&~HIT))learned++;
                }
            }
            assertTrue(active>0&&changed>0&&learned>0);
            assertNotEquals(a.gain[1],b.gain[1],0);
        }
    }
    @Test public void ordinaryUntrainedStreamStillStartsFromZeroAtGap(){
        var d=data();
        var s=new BoardFieldR24.Stream(PolicyAstR27.leaf(TRANSPORT,0,0),d);
        for(int i=0;i<1900;i++)s.advance(d.draws,i,true);
        assertTrue(s.receipts>1000);
        for(int i=1900;i<2000;i++)assertNull(s.advance(d.draws,i,false));
        assertEquals(0,s.receipts);
    }
}
