package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.*;

public class BoardContestR24Test {
    static BoardFieldR24.Ticket paired(int issue,boolean same){
        var q=new BoardFieldR24.Ticket();q.issued=issue;
        var z=q.contest=new BoardContestR24.Snapshot();
        int[] alternative=new int[10],equal=new int[10];
        for(int i=0;i<10;i++){
            alternative[i]=7;equal[i]=56;
        }
        z.save(0,0,same?equal:alternative);z.save(1,0,equal);z.save(2,0,equal);z.save(3,0,equal);
        return q;
    }
    @Test public void incumbentSurvivesTiesAndARecentReversalCanVetoAncientProfit(){
        var contest=new BoardContestR24();
        int[] favorable={1,2,3,4,5,6,7,8,9,10},reverse={4,5,6,1,2,3,7,8,9,10};
        var q=paired(0,false);
        assertThrows(IllegalStateException.class,()->contest.settle(q,favorable,0));
        assertEquals(3,contest.bestSupported(q.contest));
        for(int t=1;t<=500;t++){
            contest.tick();contest.settle(paired(t-1,true),favorable,t);
        }
        for(var clocks:contest.evidence)for(var c:clocks)assertEquals(0.,c.m[0],0.);
        contest.tick();contest.settle(paired(500,false),favorable,501);
        assertEquals(3,contest.bestSupported(q.contest));
        for(int t=502;t<1000;t++){
            contest.tick();contest.settle(paired(t-1,false),favorable,t);
        }
        assertEquals(0,contest.bestSupported(q.contest));
        for(int t=1000;t<1020;t++){
            contest.tick();contest.settle(paired(t-1,false),reverse,t);
        }
        assertTrue(contest.evidence[0][3].merit()>0.);
        assertTrue(contest.evidence[0][0].adverse());
        assertEquals(3,contest.bestSupported(q.contest));
    }
    @Test public void allSiteHarmBlocksAProfitConcentratedAtOneSite(){
        var contest=new BoardContestR24();
        int[] y={1,2,3,4,5,6,7,8,9,10};
        for(int t=1;t<=100;t++){
            var q=paired(t-1,false);
            for(int i=1;i<10;i++){
                int miss=1<<((i+1)%10)|1<<((i+2)%10)|1<<((i+3)%10);
                q.contest.sets[i]=miss;
                q.contest.sets[30+i]=miss^(1<<((i+1)%10))^(1<<i);
            }
            contest.tick();contest.settle(q,y,t);
        }
        assertTrue(contest.evidence[0][0].merit()>0);
        assertEquals(3,contest.bestSupported(paired(100,false).contest));
        for(var c:contest.evidence[0])assertTrue(c.adverse());
    }
    @Test public void onlyAvailabilityAndPredeclaredWarmupCanMoveTrainingCuts(){
        var data=CausalRowsR24Test.dataset(2400,450,810,2400);
        var other=data.withDraws(ReplayDatasetR27.synthetic(2400,15,null).draws);
        try(var a=new FeatureCacheR27(data);var b=new FeatureCacheR27(other);
            var c=new EvalContextR27(a,SplitR27.of(data,null),null);
            var d=new EvalContextR27(b,SplitR27.of(other,null),null)){
            int end=c.split.trainTo;
            var x=new BoardCalendarR24(c,0,end,13,48);
            var y=new BoardCalendarR24(d,0,end,13,48);
            assertEquals("VISIBLE_FORECASTS",x.audit().get(0));assertEquals(x.audit(),y.audit());
            int[] count=new int[3];int boundary=x.cut(1,3),otherBoundary=x.cut(2,3);
            assertEquals(boundary,y.cut(1,3));assertEquals(otherBoundary,y.cut(2,3));
            assertNotEquals(end/3,boundary);
            for(int i=0;i<end;i++){
                if(data.causal.depth(i)<61||!data.recordedDrawKnownByR341(i,data.causal.before(i+1)))continue;
                count[i<boundary?0:i<otherBoundary?1:2]++;
            }
            assertEquals(x.audit().get(3),Arrays.stream(count).sum());
            assertTrue(Arrays.toString(count),Arrays.stream(count).max().getAsInt()-Arrays.stream(count).min().getAsInt()<=1);
            assertThrows(IllegalArgumentException.class,()->new BoardCalendarR24(c,0,end+1,1,24));
        }
    }
}
