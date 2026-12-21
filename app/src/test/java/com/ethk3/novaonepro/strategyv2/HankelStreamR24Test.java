package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelScreenR24.LAWS;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.Cut;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.Audit;

public final class HankelStreamR24Test {
    static Node model(String k){return op(k,leaf("crosscond",3),leaf("fdecay",2,128));}
    static double[] replay(Node n,ReplayDatasetR27 d,int end,Cut mode,Audit a){
        double[] raw=new double[10*end];
        RankSurfaceR24.run(n,d,1,d.draws,end,raw,raw.clone(),raw.clone(),mode,a);return raw;
    }
    @Test public void visibleOrderAndAbsoluteTimeProtectPastLearnedOutputs(){
        int n=646,delay=11,t=366,at=t+delay+1;
        var a=RankSurfaceR24Test.data(n,-1,t,delay,-1,false);
        var b=RankSurfaceR24Test.data(n,-1,t,delay,t,false);
        for(var role:LAWS){
            var node=model(role);var x=new Audit();var y=new Audit();
            double[] prefix=replay(node,a,at,Cut.FULL,x);
            assertArrayEquals(prefix,replay(node,b,at,Cut.FULL,y),0.);
            assertEquals(x.temporal.original,y.temporal.original);
            var receipt=new Audit();double[] all=replay(node,a,n,Cut.FULL,receipt);
            assertArrayEquals(prefix,Arrays.copyOf(all,10*at),0.);
            assertFalse(Arrays.equals(all,replay(node,b,n,Cut.FULL,null)));
            var z=receipt.temporal;
            assertEquals(1,z.delayed);assertEquals(10,z.leftLate);assertEquals(10,z.rightLate);
            assertEquals(0,z.expired);assertTrue(z.attempts>=3);
            assertFalse(Arrays.equals(all,replay(node,a,n,Cut.ON_TIME,null)));
            var broken=RankSurfaceR24Test.data(n,481,110,148,-1,false);
            replay(node,broken,n,Cut.FULL,receipt);
            assertEquals(1,receipt.temporal.expired);
            assertTrue(((Number)((List<?>)receipt.temporal.original.get("settled")).get(6)).intValue()>=2);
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
            assertTrue(HankelReviewR24.BYTES<4*1024*1024);
            assertTrue(BirthGateR27.candidateContract(s).ok);
            try(var cache=new FeatureCacheR27(a);var live=new FeatureCacheR27(b)){
                var t=ReplayEvaluatorR27.run(s,cache,a.draws,1,0,n);
                var actual=ReplayEvaluatorR27.predictNext(other,live,1);
                assertFalse(t.skipped[n-1]);
                var raw=replay(node,a,n,Cut.FULL,null);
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
