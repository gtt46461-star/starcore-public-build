package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

public final class BoardQueueR24Test {
    private static ReplayDatasetR27 rows(int n,boolean gap,java.util.function.IntUnaryOperator late){
        var base=ReplayDatasetR27.synthetic(n,92437,null);
        var calendar=CausalRowsR24Test.dataset(n,gap?179:-1,-1,n);
        var inputs=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<n;i++){
            long t=i+((gap&&i>=179)?1:0);
            long open=1_700_000_000_000L+60_000*t;
            if(gap&&i==261)open-=120_000;
            long known=open+late.applyAsInt(i);
            inputs.add(new ReplayDatasetR27.Row(calendar.issues[i],calendar.ordinals[i],base.draws[i],open,known,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var d=ReplayDatasetR27.of(inputs);
        assertEquals(n,d.size());return d;
    }
    private static int actual(ReplayDatasetR27 d,int end,PolicyAstR27.Node node){
        var model=new BoardFieldR24.Stream(node,d);
        int high=0;
        for(int t=0;t<end;t++){
            model.advance(d.draws,t,true);
            high=Math.max(high,model.wait.size());
        }
        return high;
    }
    @Test public void importedDrawsAreNotPredictionsAndCannotExhaustTheBirthGate(){
        int n=2100;
        var d=rows(n,false,i->i<470?(470-i)*60_000:700);
        var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
        var q=new BoardQueueR24(d,n);
        assertEquals(1,q.peak(1));
        assertEquals(actual(d,n,p.ast),q.peak(1));
        // The old bound charged all 470 unseen rows even though no
        // draw in that burst had a visible predecessor.
        assertTrue(470L*24576L>BirthGateR27.MAX_STATE_BYTES);
        try(var cache=new FeatureCacheR27(d)){
            var gate=new BirthGateR27(cache,n);
            var v=gate.checkCandidate(p);
            assertTrue(v.detail,v.ok);
            assertTrue(v.signature.length>0);
            gate.setCostLimitMs(-1.);
            assertEquals(BirthGateR27.Reason.COST,gate.checkCandidate(p).reason);
        }
    }
    @Test public void genuineConcurrentPredictionsRetainTheirFullCost(){
        var d=rows(880,false,i->i>=40&&i<640&&(i&1)==0?(735-i)*60_000:900);
        var shortPath=BoardFieldR24Test.contract(TRANSPORT,0,0);
        var longPath=BoardFieldR24Test.contract(TRANSPORT,8,0);
        var q=new BoardQueueR24(d,d.size());
        assertEquals(actual(d,d.size(),shortPath.ast),q.peak(1));
        assertEquals(actual(d,d.size(),longPath.ast),q.peak(9));
        assertTrue(q.peak(1)>=300);assertTrue(q.peak(9)<=3);
        try(var cache=new FeatureCacheR27(d)){
            var gate=new BirthGateR27(cache,d.size());
            var v=gate.structuralProblemR24(shortPath);
            assertEquals(BirthGateR27.Reason.COST,v.reason);
            assertEquals("stateBytes="+(160L+BoardFieldR24.bytes(shortPath.ast,d,d.size())),v.detail);
            assertNull(gate.structuralProblemR24(longPath));
            var both=BoardBlendR24.join(shortPath.ast,longPath.ast,true);
            var mix=policy(both,IdeaFamilyR27.meta("I11","PAIR",2,1,"both",shortPath.policyHash(),longPath.policyHash()));
            long bytes=BoardFieldR24.bytes(both,d,d.size());
            assertTrue(bytes>BoardFieldR24.bytes(shortPath.ast,d,d.size())+BoardFieldR24.bytes(longPath.ast,d,d.size()));
            assertEquals("stateBytes="+(160L+bytes),gate.structuralProblemR24(mix).detail);
        }
    }
    @Test public void allDepthsMatchActualReceiptsAcrossGapsTiesReversalsAndLateBatches(){
        var d=rows(430,true,i->i%47==0?55_000:i%13==2?17_550_000:
                i%7==5?95_000:i%61==1?9_000_000:1600);
        var q=new BoardQueueR24(d,d.size());
        int prior=Integer.MAX_VALUE;
        for(int h=1;h<=MAX_LAG+1;h++){
            var p=BoardFieldR24Test.contract(TRANSPORT,h-1,0);
            assertEquals(h,need(p.ast));
            assertEquals("lag "+h,actual(d,d.size(),p.ast),q.peak(h));
            assertTrue(q.peak(h)<=prior);prior=q.peak(h);
        }
        assertThrows(IllegalArgumentException.class,()->q.peak(0));
        assertThrows(IllegalArgumentException.class,()->q.peak(33));
        assertThrows(IllegalArgumentException.class,()->new BoardQueueR24(d,d.size()+1));
    }
    @Test public void issueNumbersAndLaterTimeStampsCannotChangeMemoryAdmission(){
        int n=481;
        var first=rows(680,false,i->i%5==2?4_000_000:900);
        var second=rows(680,false,i->i>=n?15_000_000:i%5==2?4_000_000:900);
        var alternate=second.withDraws(ReplayDatasetR27.synthetic(680,103,null).draws);
        var a=new BoardQueueR24(first,n);var b=new BoardQueueR24(alternate,n);
        for(int h=1;h<=MAX_LAG+1;h++)assertEquals(a.peak(h),b.peak(h));
        assertEquals(0,new BoardQueueR24(first,0).peak(1));
        assertTrue(a.peak(1)>1);
    }
}
