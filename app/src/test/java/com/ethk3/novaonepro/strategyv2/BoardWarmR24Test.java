package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import org.junit.Test;
import java.util.*;

public final class BoardWarmR24Test {
    @Test public void shiftedPrefixAgreesOnEveryPositionAndEveryProbability(){
        int n=RuntimeR27.DATASET_ROWS;
        var all=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(PathTransferR24Test.lateral(n+1).draws);
        var d=subset(all,0,n,n-5,-1);
        int index=0;
        var laws=new ArrayList<>(Arrays.asList(OPS));laws.add(BoardBlendR24.OP);laws.add(BoardPreferenceR24.OP);laws.add(BoardCohortR24.OP);
        for(String law:laws){
            int mode=BoardCohortR24.OP.equals(law)||BoardBlendR24.OP.equals(law)||BoardPreferenceR24.OP.equals(law)?0:index++%3;
            var e=subset(all,1,n+1,n-5,mode==2?562:-1);
            var p=BoardPreferenceR24.OP.equals(law)?BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK):
                    BoardBlendR24.OP.equals(law)?BoardBlendR24Test.mix():BoardFieldR24Test.contract(law,1,2);
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(0,owner.stage(800,()->true));
                int saved=mode==1?821:n-1;
                assertEquals(saved,owner.stage(saved,()->false));
                owner.bind(e,after,"abi|1");
                BoardFieldR24.Frame[] hot={null},cold={null};
                long start=System.nanoTime();
                var a=ReplayEvaluatorR27.predictNext(p,after,1.,owner,null,hot);
                long h=System.nanoTime();var b=ReplayEvaluatorR27.predictNext(p,after,1.,null,null,cold);
                long c=System.nanoTime();
                assertArrayEquals(law,b,a,0.);assertEquals(15,a.length);assertNotNull(hot[0]);
                assertArrayEquals(BoardOriginalR24.pack(cold[0]),BoardOriginalR24.pack(hot[0]));
                assertEquals(mode==2?0:saved,stat(owner,"consumedRows"));
                assertEquals(mode==2?1:0,stat(owner,"invalidated"));
                System.out.println("WARM "+law+" reused="+stat(owner,"consumedRows")+" hotNs="+(h-start)+" coldNs="+(c-h));
            }
        }
    }
    @Test public void lockedCalendarAndComparisonSurviveShiftedFiveThousandRows(){
        int n=RuntimeR27.DATASET_ROWS;
        var all=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(PathTransferR24Test.lateral(n+1).draws);
        var d=subset(all,0,n,n-5,-1);
        int mode=0;String law=BoardMatchedR24.ABI;
        var e=subset(all,1,n+1,n-5,-1);
        var p=BoardMatchedR24Test.matched(BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK));
            try(var owner=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
                owner.bind(d,before,"abi|1");ReplayEvaluatorR27.predictNext(p,before,1.,owner);
                assertEquals(0,owner.stage(800,()->true));
                int saved=mode==1?821:n-1;
                assertEquals(saved,owner.stage(saved,()->false));
                owner.bind(e,after,"abi|1");
                BoardFieldR24.Frame[] hot={null},cold={null};
                long start=System.nanoTime();
                var a=ReplayEvaluatorR27.predictNext(p,after,1.,owner,null,hot);
                long h=System.nanoTime();var b=ReplayEvaluatorR27.predictNext(p,after,1.,null,null,cold);
                long c=System.nanoTime();
                assertArrayEquals(law,b,a,0.);assertEquals(15,a.length);assertNotNull(hot[0]);
                assertArrayEquals(BoardOriginalR24.pack(cold[0]),BoardOriginalR24.pack(hot[0]));
                assertNotNull(hot[0].reference);assertNotNull(cold[0].reference);
                assertEquals(hot[0].reference.seal("S"),cold[0].reference.seal("S"));
                assertEquals(mode==2?0:saved,stat(owner,"consumedRows"));
                assertEquals(mode==2?1:0,stat(owner,"invalidated"));
                System.out.println("WARM "+law+" reused="+stat(owner,"consumedRows")+" hotNs="+(h-start)+" coldNs="+(c-h));
            }
    }
    @Test public void delayRestoresOnlyWhenVisibleAndTrueGapBlocks(){
        var d=CausalRowsR24Test.dataset(620,300,440,620);
        assertEquals(0,visible(d,300,30));
        assertEquals(1,visible(d,301,30));
        assertEquals(0,visible(d,441,30));
        assertEquals(30,visible(d,442,30));
        var n=PolicyAstR27.leaf(TRANSPORT,7,8);
        var stream=new BoardFieldR24.Stream(n,d);
        for(int t=0;t<441;t++)stream.advance(d.draws,t,true);
        assertNull(stream.advance(d.draws,441,true));
        assertNotNull(stream.advance(d.draws,442,true));
    }
    @Test public void networkBackpropagatesThroughHiddenLayersAndCoAssignmentsAreExclusive(){
        var d=ReplayDatasetR27.synthetic(300,192,null);
        var x=new BoardFieldR24.Stream(PolicyAstR27.leaf(EXCHANGE,0,3),d);
        var net=(BoardAlignmentR24.Exchange)x.alignment;
        var w=net.w.clone();
        var g=new BoardFieldR24.Stream(PolicyAstR27.leaf(COMPATIBLE,0,3),d);
        for(int t=0;t<260;t++){x.advance(d.draws,t,true);g.advance(d.draws,t,true);}
        for(int i:new int[]{0,BoardAlignmentR24.Exchange.A,BoardAlignmentR24.Exchange.B})assertNotEquals(w[i],net.w[i],0.);
        var table=(BoardAlignmentR24.Compatible)g.alignment;
        for(int i=0;i<100;i++){
            assertTrue(table.counts[i]>0);
            for(int j=0;j<100;j++)if(i!=j&&(i/10==j/10||i%10==j%10))assertEquals(0.,table.joint[100*i+j],0.);
        }
        assertFalse(Arrays.equals(x.p,g.p));
    }
}
