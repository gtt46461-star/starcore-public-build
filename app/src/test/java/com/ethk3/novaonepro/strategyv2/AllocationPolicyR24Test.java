package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationPolicyR24.*;

public final class AllocationPolicyR24Test {
    static Node model(String k){return op(k,leaf("crosscond",3),leaf("fdecay",2,128));}
    static double[] replay(Node n,ReplayDatasetR27 d,int end,Variant mode,Audit a){
        double[] raw=new double[10*end];
        run(n,d,1,d.draws,end,raw,mode,a);return raw;
    }
    @Test public void lateReportsMayOnlyModifySubsequentPredictionsAndEvolution(){
        int n=620,slow=366,delay=11,at=slow+delay+1;
        var a=RankSurfaceR24Test.data(n,-1,slow,delay,-1,false);
        var b=RankSurfaceR24Test.data(n,-1,slow,delay,slow,false);
        for(var kind:LAWS){
            var s=model(kind);
            var x=new Audit();var y=new Audit();
            var before=replay(s,a,at,Variant.FULL,x);
            assertArrayEquals(before,replay(s,b,at,Variant.FULL,y),0.);
            assertEquals(x.record(),y.record());
            var detail=new Audit();double[] full=replay(s,a,n,Variant.FULL,detail);
            assertArrayEquals(before,Arrays.copyOf(full,at*10),0.);
            assertFalse(Arrays.equals(full,replay(s,b,n,Variant.FULL,null)));
            assertEquals(n,detail.ready+detail.unavailable);
            assertEquals(1,detail.delayed);assertEquals(10,detail.leftLate);
            assertEquals(10,detail.rightLate);assertEquals(0,detail.expired);
            assertEquals(detail.receipts*(CYCLE.equals(kind)?120:45),detail.timed);
            assertTrue(detail.updated>=n-3&&detail.emitted>500);
            var direct=new Audit();
            assertFalse(Arrays.equals(full,replay(s,a,n,Variant.ON_TIME,direct)));
            assertEquals(1,direct.overdue);
            assertEquals(0,direct.leftLate+direct.rightLate+direct.delayed);
        }
    }
    @Test public void controlsInterveneAtTheirOwnStageAndOnlyFrozenPolicyAlwaysHolds(){
        var d=RankSurfaceR24Test.data(677,481,110,148,-1,false);
        for(var role:LAWS){
            var node=model(role);var full=new Audit();
            var v=replay(node,d,d.size(),Variant.FULL,full);
            assertEquals(1,full.expired);assertTrue(full.segments>=2&&full.cleared>=1);
            assertEquals(672,full.updated);
            assertEquals(full.updated,full.eligible+full.saturated+full.unavailableTerms+full.revoked);
            assertTrue(full.saturated>0&&full.questions>400&&full.attempts>0);
            assertEquals(3,full.deep);
            assertEquals(full.formed,full.retained+full.pruned);
            for(var cut:Variant.values()){
                var a=new Audit();
                var r=replay(node,d,d.size(),cut,a);
                if(cut==Variant.FULL){assertArrayEquals(v,r,0.);assertEquals(full.record(),a.record());continue;}
                if(cut==Variant.FROZEN){
                    for(double q:r)assertTrue(Double.isNaN(q));
                    continue;
                }
                if(cut==Variant.NO_WORD)assertEquals(0,a.questions+a.formed+a.pruned);
                if(cut==Variant.UNSPLIT)assertEquals(0,a.changes+a.decisions);
                assertTrue(cut.name(),a.emitted>300);
                if(cut==Variant.BASE_EDIT){
                    assertEquals(0,((Number)a.exchanges.get(3)).intValue());
                    assertEquals(0,((Number)a.exchanges.get(6)).intValue());
                    assertEquals(((Number)full.exchanges.get(3)).intValue()==0,Arrays.equals(v,r));
                }else if(cut==Variant.LINEAR_EDIT){
                    assertEquals(full.pairedChoices,a.pairedChoices);
                    assertTrue(((Number)a.exchanges.get(6)).intValue()>0);
                }else if(cut!=Variant.NO_PRUNE&&cut!=Variant.UNSPLIT&&cut!=Variant.NO_WORD)
                    assertFalse(role+" "+cut,Arrays.equals(v,r));
            }
        }
    }
    @Test public void serializedAstMatchesTheActualNextPredictionAndFreezesAtTheLastVisibleRow(){
        int n=681;
        var a=RankSurfaceR24Test.data(n,-1,557,9,-1,false);
        var b=RankSurfaceR24Test.data(n,-1,557,9,n-1,true);
        var shapes=new HashSet<String>();
        for(String k:LAWS){
            var node=model(k);var s=RankSurfaceR24Test.spec(node);
            var other=PolicySpecR27.parse(s.fullJson());
            assertEquals(s.canonical(),other.canonical());
            assertTrue(shapes.add(FormulaMechanismR24.describe(node,false)));
            assertTrue(AllocationPolicyR24.BYTES<4*1024*1024);
            assertTrue(BirthGateR27.candidateContract(s).ok);
            try(var cache=new FeatureCacheR27(a);var live=new FeatureCacheR27(b)){
                var t=ReplayEvaluatorR27.run(s,cache,a.draws,1,0,n);
                var actual=ReplayEvaluatorR27.predictNext(other,live,1);
                assertFalse(t.skipped[n-1]);
                var raw=replay(node,a,n,Variant.FULL,null);
                for(int i=0;i<N;i++){
                    assertEquals(raw[N*(n-1)+i],t.lastProbs[i],1.e-12);
                    assertEquals(t.lastProbs[i],actual[i],0.);
                }
                for(int i=0;i<3;i++)assertEquals(t.k3[3*(n-1)+i],actual[i+10],0.);
                assertEquals(t.act[n-1]?1:0,actual[13],0.);
            }
            assertNotNull(RankSurfaceR24.invalid(op(k,node.kids[1],node.kids[0])));
            assertNotNull(RankSurfaceR24.invalid(op(k,node.kids[0],leaf("regime",128))));
            assertNotNull(RankSurfaceR24.invalid(op(k,node.kids[0],leaf("gaprank",4))));
        }
    }
}
