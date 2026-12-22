package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ReceiptStreamR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class ReceiptStreamR24Test {
    private static final String[] ALL={ROUTE,NET,MATCH,PATH};
    static ReplayDatasetR27 stream(int delayed,int release){
        int n=296;
        var meta=CausalRowsR24Test.dataset(n,195,-1,n);
        var trueRows=ReplayDatasetR27.synthetic(n,14,null);
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<n;i++){
            long at=i==delayed?meta.openTimeR31[release]-5000:meta.openTimeR31[i]+700L;
            rows.add(new ReplayDatasetR27.Row(meta.issues[i],meta.ordinals[i],trueRows.draws[i],
                    meta.openTimeR31[i],at,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    private static double[] replay(ReplayDatasetR27 d,String op,Cut cut,Audit a,int[][] y){
        var p=new double[d.size()*K];
        fill(d,op,1,2,y,d.size(),p,cut,a);return p;
    }
    private static boolean same(double[] a,double[] b,int start,int end){
        for(int i=start*K;i<end*K;i++)if(Double.doubleToLongBits(a[i])!=Double.doubleToLongBits(b[i]))return false;
        return true;
    }
    @Test public void orderedPrefixEqualsManualReplayThroughTheExactArrival(){
        var truth=stream(-1,-1);
        var delayed=stream(42,47);
        for(String law:ALL){
            var gold=replay(truth,law,Cut.TIMELY_ONLY,null,truth.draws);
            var audit=new Audit();
            var restored=replay(delayed,law,Cut.PREFIX_ONLY,audit,delayed.draws);
            assertTrue(same(gold,restored,0,43));
            for(int i=43*K;i<47*K;i++)assertTrue(Double.isNaN(restored[i]));
            assertTrue(law,same(gold,restored,47,delayed.size()));
            assertEquals(1,audit.gaps);assertEquals(4,audit.lateTraining);
            assertEquals(delayed.size()-2,audit.trainingRows);
            var shortOnly=replay(delayed,law,Cut.TIMELY_ONLY,null,delayed.draws);
            assertTrue(Double.isNaN(shortOnly[47*K]));assertTrue(Double.isFinite(restored[47*K]));
            assertTrue(Double.isNaN(restored[196*K]));
        }
    }
    @Test public void unresolvedPairsAreNotOverwrittenWhenASeparateSuffixIsAvailable(){
        var d=stream(85,149);
        int[][] changed=d.draws.clone();
        changed[85]=d.draws[85].clone();
        int temp=changed[85][0];changed[85][0]=changed[85][1];changed[85][1]=temp;
        for(String law:ALL){
            var audit=new Audit();var base=replay(d,law,Cut.FULL,audit,d.draws);
            var alternate=replay(d,law,Cut.FULL,null,changed);
            assertTrue(same(base,alternate,0,149));assertFalse(law,same(base,alternate,149,195));
            assertTrue(same(base,alternate,195,d.size()));
            assertEquals(law,1,audit.delayedPairs);assertTrue(audit.onlyShort>=40);
            assertTrue(audit.blended>0);assertTrue(audit.totalMotion>0.);
            assertTrue(Double.isNaN(base[K*86]));assertTrue(Double.isFinite(base[K*101]));
            var disabled=replay(d,law,Cut.NO_LEARNING,null,d.draws);
            for(int i=0;i<d.size();i++)if(Double.isFinite(base[K*i])){
                double sum=0.;
                for(int j=0;j<K;j++){assertTrue(base[i*K+j]>=0.);sum+=base[i*K+j];}
                assertEquals(1.,sum,1.e-9);
                if(Double.isFinite(disabled[K*i]))assertEquals(.1,disabled[K*i],0.);
            }
        }
    }
    @Test public void closedFeedbackMovesBothWaysAndDeteriorationCanRestart(){
        var m=new Mix();double old=m.weight();
        for(int i=0;i<50;i++)assertFalse(m.observe(.05,.4));
        double preferred=m.weight();assertTrue(preferred>old);
        boolean reset=false;
        for(int i=0;i<50;i++)reset|=m.observe(.4,.01);
        assertTrue(reset);assertTrue(m.weight()<old);
        m.reset();assertEquals(old,m.weight(),0.);
        assertThrows(IllegalArgumentException.class,()->m.observe(Double.NaN,1.));
    }
    @Test public void newClockReallyReachesTheEvaluatorWithoutClaimingAnotherFamily(){
        var d=stream(42,47);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            for(String law:ALL){
                Node n=leaf(law,2);
                assertEquals(Type.PROB,type(n));assertNull(rangeAndCausality(n));
                assertEquals("RANGE:"+law,rangeAndCausality(leaf(law,0)));
                assertEquals(law,timed(underlying(law)));
                var p=new PolicySpecR27(n,1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.3,1.,true,0.,0.,
                        IdeaFamilyR27.meta("I02","GENERATE",0,123,"clock"));
                var old=p.withAst(leaf(underlying(law),2),p.meta);
                assertNotEquals(p.policyHash(),old.policyHash());
                var a=new FormulaMechanismR24(p);var b=new FormulaMechanismR24(old);
                assertTrue(a.substantive);assertEquals(b.idea,a.idea);assertEquals(b.strategy,a.strategy);
                assertTrue(p.fullJson().equals(PolicySpecR27.parse(p.fullJson()).fullJson()));
                assertTrue(RepairCompatibilityR30R1.requiresNewParser(
                        new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0.,1.,1.,false,0.,0.,p.meta)));
                try(var eval=evalLabeledR24(n,f,1,d.draws,79)){
                    double[] x=eval.copyForPublicCaller();
                    double[] y=replay(d,law,Cut.FULL,null,d.draws);
                    assertTrue(same(x,y,0,79));
                    for(int i=K*79;i<x.length;i++)assertTrue(Double.isNaN(x[i]));
                }
                var result=FormulaExecutionR24.evaluate(c,p);
                assertTrue(result.trace.changedTrainingStepsR24>0);
                var record=FormulaExecutionR24.measure(c,p,0,result.trace);
                assertTrue(record.trained()&&record.used());
            }
        }
    }
}
