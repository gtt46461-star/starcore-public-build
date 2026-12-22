package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24Test.policy;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.ForecastWindowR24.*;

public final class ForecastWindowR24Test {
    @Test public void prefixAndColdEvaluationRecoverTheSameDecisionAndTheSameSevenWindowSupport(){
        int n=5000;
        var rows=StateMatchR24Test.data(n+1,0,false,-1,-1).withDraws(PathTransferR24Test.lateral(n+1).draws);
        var d=subset(rows,0,n,n-3,-1);var e=subset(rows,1,n+1,n-3,-1);
        var p=policy(VOTE_ORBIT,1,2);
        try(var cache=new MatrixWarmR24();var before=new FeatureCacheR27(slot(d));var after=new FeatureCacheR27(slot(e))){
            cache.bind(d,before,"operator|1");
            var first=new Capture();ReplayEvaluatorR27.predictNext(p,before,1.,cache,first);
            assertNotNull(first.frame);
            assertEquals(n-1,cache.stage(Long.MAX_VALUE,()->false));
            cache.bind(e,after,"operator|1");
            var cold=new Capture();var warm=new Capture();
            var a=ReplayEvaluatorR27.predictNext(p,after,1.,null,cold);
            var b=ReplayEvaluatorR27.predictNext(p,after,1.,cache,warm);
            assertTrue(Double.isFinite(a[0]));assertArrayEquals(a,b,0.);
            assertEquals(n-1,stat(cache,"consumedRows"));
            var f=warm.frame;
            assertEquals(after.data.ordinals[n],f.target);
            assertEquals(rows.ordinals[n],f.source);
            assertEquals(n,f.length);assertEquals(after.data.datasetHash,f.dataset);
            assertEquals(JsonR27.write(cold.frame.facts()),JsonR27.write(f.facts()));
            assertFalse(f.response.isEmpty());
            String label=describe(JsonR27.parse(JsonR27.write(f.facts())),f.target,"pending");
            assertTrue(label,label.contains("100期")&&label.contains("1000期")&&label.contains("主要分歧"));
            assertFalse(label.contains("8000期"));
            assertThrows(IllegalStateException.class,()->describe(f.facts(),f.target+1,"stale"));
        }
    }
    @Test public void incompleteOrChangedClaimCannotDisplayAnUnfittedAge(){
        String digest=StatsR27.sha256("only a fixture");
        long next=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1("202611240101");
        var both=Arrays.asList(Arrays.asList(10,10,.45),Arrays.asList(100,60,.55));
        var pair=Arrays.asList(10,100,100,29,14,0,4);
        var record=Arrays.asList(next,next-1,120,digest,both,pair,0);
        assertTrue(describe(record,next,"p").contains("保留原矩阵"));
        assertTrue(describe(Arrays.asList(next,next-1,120,digest,both,pair,100),next,"p").contains("分段比较后换号"));
        assertTrue(describe(record,next,"202611240101").contains("14/29"));
        for(Object wrong:Arrays.asList(
                Arrays.asList(next,next,120,digest,both,pair,0),
                Arrays.asList(next,next-1,120,digest,both,pair,360),
                Arrays.asList(next,next-1,120,digest,both,pair,11),
                Arrays.asList(next,next-1,120,digest,both,List.of(),100),
                Arrays.asList(next,next-1,120,digest,both,Arrays.asList(10,1000,100,29,14,0,4),0),
                Arrays.asList(next,next-1,120,digest,Arrays.asList(Arrays.asList(10,10,.45)),pair,0),
                Arrays.asList(next,next-1,120,digest,Arrays.asList(Arrays.asList(10,9,.45),Arrays.asList(100,65,.55)),pair,0)))
            assertThrows(IllegalStateException.class,()->describe(wrong,next,"202611240101"));
        assertEquals(ForecastWindowR24.slot(next),ForecastWindowR24.slot(next+HISTORY));
        assertNotEquals(ForecastWindowR24.slot(next),ForecastWindowR24.slot(next+1));
    }
    @Test public void storedExplanationBindsEveryPostedProbabilityEvenOutsideTheTopThree(){
        var p=policy(VOTE_ORDER,1,2);
        assertTrue(FormulaDescriptionR24.read(p.policyHash(),p.fullJson()).pathWindow);
        double[] v=new double[10];Arrays.fill(v,.1);
        byte[] raw=ProbabilityOriginalR24.encode(v);
        var facts=List.of("frozen");
        String ref=bind(facts,"run",p.policyHash(),1,"i",1,raw,1,2,3,0,9);
        v[5]-=.002;v[7]+=.002;
        assertNotEquals(ref,bind(facts,"run",p.policyHash(),1,"i",1,ProbabilityOriginalR24.encode(v),1,2,3,0,9));
        assertNotEquals(ref,bind(facts,"run",p.policyHash(),2,"i",1,raw,1,2,3,0,9));
        assertNotEquals(ref,bind(facts,"run",p.policyHash(),1,"i",1,raw,1,2,3,1,9));
    }
}
