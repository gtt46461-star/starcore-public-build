package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.TriplePolicyR24Test.changes;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24Test.series;

public final class MatrixPolicyR24Test {
    static double[] run(String law,ReplayDatasetR27 d,int to,Cut mode,Audit a){
        double[] out=new double[to*K];
        fill(series(law,10,40),d,10,d.draws,to,out,mode,-1,a);
        return out;
    }
    @Test public void importedRowsNeverPayForActionsOrWinReplacementVotes(){
        var d=changes(387,200,320,-1,425);
        for(var name:LAWS){
            var a=new Audit();
            double[] p=run(name,d,201,Cut.FULL,a);
            assertEquals(160,a.backfill);assertEquals(1,a.tickets);
            assertEquals(0,a.trained+a.closed+a.ranked+a.paired+a.starts);
            assertEquals(1,a.batches);assertEquals(160,a.maxBatch);
            for(int t=0;t<200*K;t++)assertTrue(Double.isNaN(p[t]));
            assertFalse(name,Double.isNaN(p[200*K]));
            var b=new Audit();run(name,d,201,Cut.NO_CATCHUP,b);
            assertEquals(1,b.ambiguous);assertEquals(0,b.issued+b.backfill);
            var whole=new Audit();
            double[] q=run(name,d,d.size(),Cut.FULL,whole);
            assertArrayEquals(p,Arrays.copyOf(q,p.length),0.);
            assertEquals(160,whole.backfill);assertEquals(186,whole.trained);
            assertEquals(186,whole.closed);assertEquals(1,whole.open);
            assertEquals(0,whole.expired+whole.voided+whole.late);
        }
    }
    @Test public void delayedMissingRowWaitsForFullIntervalAndNeverRewritesHistory(){
        int n=450;
        var raw=changes(n,0,n,-1,103);
        var d=LagPolicyR24Test.changed(raw,n,204,21);
        int[][] rows=new int[n][];
        for(int i=0;i<n;i++){
            rows[i]=d.draws[i].clone();
            if(i==204||i>=226)LagPolicyR24Test.swap(rows[i],1,9);
        }
        var alt=d.withDraws(rows);
        for(var name:LAWS){
            var a=new Audit();
            double[] p=run(name,d,n,Cut.FULL,a),q=run(name,alt,n,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(p,226*K),Arrays.copyOf(q,226*K),0.);
            assertArrayEquals(Arrays.copyOf(p,226*K),run(name,d,226,Cut.FULL,null),0.);
            assertFalse(Arrays.equals(p,q));assertEquals(1,a.late);
            assertEquals(1,a.bands[1]);assertEquals(20,a.backfill);
            for(int i=206;i<226;i++)assertTrue(Double.isNaN(p[K*i]));
            assertEquals(n-41,a.backfill+a.trained);
            assertTrue(a.issued>250);
        }
    }
    @Test public void discontinuityAndFrozenControlHaveNoHiddenUpdates(){
        var d=changes(430,0,200,200,97);
        var a=new Audit();var p=run(ASSIGN,d,d.size(),Cut.FULL,a);
        assertEquals(1,a.segments);assertEquals(1,a.voided);assertEquals(1,a.open);
        assertEquals(430-82,a.trained);
        for(int i=200;i<=240;i++)assertTrue(Double.isNaN(p[i*K]));
        var f=new Audit();var frozen=run(ASSIGN,d,d.size(),Cut.FROZEN,f);
        assertEquals(0,f.issued+f.trained+f.backfill+f.changes);
        for(double x:frozen)assertTrue(Double.isNaN(x));
    }
    @Test public void sameExecutableOnLiveAndVectorPathsAndNontrivialOperandRemoval(){
        int n=624;
        var d=changes(n,0,n,-1,34);
        try(var f=new FeatureCacheR27(d)){
            for(var name:LAWS){
                var root=series(name,10,40);
                var policy=new PolicySpecR27(root,10,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,
                    1,false,0,0,IdeaFamilyR27.meta("I05","R24_MATRIX_TEST",0,32,"连续窗口双步学习"));
                assertTrue(BirthGateR27.candidateContract(policy).detail,BirthGateR27.candidateContract(policy).ok);
                var gate=new BirthGateR27(f,n);
                assertNull(gate.structuralProblemR24(policy));
                assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(root));
                assertTrue(RankResponseR24.unit(root,1.,null));
                double[] online=ReplayEvaluatorR27.predictNext(policy,f,1.);
                var issued=run(name,d,n,Cut.FULL,null);
                assertArrayEquals(issued,PolicyAstR27.eval(root,f,10),0.);
                assertFalse(Double.isNaN(online[0]));
                assertArrayEquals(Arrays.copyOfRange(issued,(n-1)*K,n*K),Arrays.copyOf(online,K),0.);
                for(int edge=0;edge<2;edge++){
                    double[] reduced=new double[n*K];
                    fill(root,d,10,d.draws,n,reduced,Cut.FULL,edge,null);
                    assertFalse(Arrays.equals(issued,reduced));
                }
            }
        }
    }
}
