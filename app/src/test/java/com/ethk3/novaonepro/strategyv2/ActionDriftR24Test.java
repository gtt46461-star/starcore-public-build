package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.SuccessiveHalvingR27.*;

/** Controlled outcomes for decomposition, never an execution record. */
@SuppressWarnings("unchecked")
public final class ActionDriftR24Test {
    static ReplayEvaluatorR27.Trace trace(EvalContextR27 c,int first,int last,boolean timing){
        int n=c.data.size(),end=c.split.selectTo;
        var r=new ReplayEvaluatorR27.Trace(n,c.split.trainFrom,end,1,1.);
        Arrays.fill(r.skipped,true);
        for(int j=0;j<500;j++){
            int i=end-500+j;
            boolean act=(j%2)==0;
            int hits=j<250?first:last;
            int desired=act||!timing?hits:90-hits;
            r.skipped[i]=false;r.pHit[i]=.31;r.pActual[i]=.1;r.act[i]=act;
            r.hit[i]=(byte)((j%250)/2<desired?1:0);
            r.u[i]=act?r.hit[i]-.30:0.;
            int actual=c.labels[i][0]-1;
            for(int k=0;k<3;k++)r.k3[3*i+k]=(byte)((actual+k+1-r.hit[i])%10);
        }
        return r;
    }
    @Test public void sameChosenTapeDifferentUnusedTriplesImplyDifferentResearchQuestions(){
        var d=ReplayDatasetR27.synthetic(5000,34542,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var x=trace(c,57,37,true);var y=trace(c,57,37,false);
            assertArrayEquals(x.act,y.act);assertArrayEquals(x.u,y.u,0.);
            var a=ActionDriftR24.observe(c,x);var b=ActionDriftR24.observe(c,y);
            assertTrue(a.selection);assertFalse(a.ordering());
            assertTrue(b.ordering());assertFalse(b.selection);
            assertEquals(0.,a.rank,0.);assertEquals(-.16,a.timing,1.e-12);
            assertEquals(-40./249.,b.rank,1.e-12);
            assertEquals(94,a.hits);assertEquals(250,a.actions);assertEquals(249,b.recent.issued);
            assertEquals(a.change,b.timing+b.rank,1.e-12);
            var reversed=ActionDriftR24.observe(c,trace(c,37,57,true));
            assertTrue(reversed.selection);assertEquals(-a.change,reversed.change,1.e-12);
            var sealed=JsonR27.parse(JsonR27.write(a.values()));
            assertTrue(ActionDriftR24.read(sealed).selection);
            assertThrows(IllegalStateException.class,()->ActionDriftR24.verify(sealed,c,y));
            var words=new StringBuilder();ActionDriftR24.describe(words,sealed);
            assertTrue(words.toString().contains("优先研究时机")&&words.toString().contains("94/250"));
            int to=c.split.selectTo;
            Arrays.fill(x.act,to,x.act.length,true);Arrays.fill(x.skipped,to,x.skipped.length,false);
            Arrays.fill(x.hit,to,x.hit.length,(byte)1);
            ActionDriftR24.verify(sealed,c,x);
            x.skipped[to-2]=true;
            assertNull(ActionDriftR24.observe(c,x));
            assertNull(ActionDriftR24.observe(c,trace(c,46,47,true)));
            assertNull(ActionDriftR24.observe(c,trace(c,33,47,true)));
        }
    }
    static Candidate entry(PolicySpecR27 p,ReplayEvaluatorR27.Trace tr,String stage){
        var a=new Candidate(p,tr,1.);
        a.retiredRound=stage;a.retiredReason="BELOW_HALF_BY_PAIRED_U";return a;
    }
    @Test public void earlyRetireesOnlySupplyQuestionsAndAContradictoryReplayCannotPass(){
        var data=ReplayDatasetR27.synthetic(5000,1432,null);
        try(var cache=new FeatureCacheR27(data);var c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            var p=base(.5);var q=base(.45);
            var a=entry(p,trace(c,57,37,true),"R0");
            var b=entry(q,trace(c,57,37,false),"R0");
            assertNotEquals(p.policyHash(),q.policyHash());
            for(int i=0;i<2;i++){
                var result=new Result();
                result.retired.addAll(i==0?List.of(a,b):List.of(b,a));
                var source=question(c,result);
                RuleStudyR24.nominate(source,result,c,0);
                var rank=EpisodeStudyR24.carry(source,c,1,BUILD);
                assertEquals(q.policyHash(),((Map<?,?>)rank).get("parent"));
                var time=RuleStudyR24.carry(source,c,1,BUILD);
                assertEquals(p.policyHash(),((Map<?,?>)time).get("hash"));
                var next=new LinkedHashMap<String,Object>();
                next.put(RuleStudyR24.PREVIOUS,time);next.put(EpisodeStudyR24.PREVIOUS,rank);
                assertThrows(IllegalStateException.class,()->RuleStudyR24.propose(c,1,budget(),next));
                assertThrows(IllegalStateException.class,()->EpisodeStudyR24.propose(c,1,6,budget(),next));
                assertTrue(result.survivors.isEmpty());
            }
        }
    }
    @Test public void ledgerKeepsTheExecutionProofAndRejectsAnInflatedDenominator(){
        var d=ReplayDatasetR27.synthetic(5000,97516,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var r=new LinkedHashMap<String,Object>();var p=base(.5);
            var a=trace(c,55,37,false);
            ActionDriftLedgerR24.offer(r,c,0,p,a);
            assertFalse(r.containsKey(ActionDriftLedgerR24.KEY));
            // A test fixture, restricted to this method. No Android store
            // is opened and no outcome is promoted to an execution.
            a.fittedSamplesR24=0;a.changedTrainingStepsR24=0;
            ActionDriftLedgerR24.offer(r,c,0,p,a);
            ActionDriftLedgerR24.offer(r,c,0,p,a);
            ResearchSheetR24.seal(r);
            var copy=(Map<String,Object>)JsonR27.parse(JsonR27.write(r));
            assertTrue(ResearchSheetR24.read(copy,0,d.datasetHash).contains("优先研究排序"));
            var table=(Map<?,?>)copy.get(ActionDriftLedgerR24.KEY);
            assertEquals(1,table.size());
            var receipt=(List<?>)table.get(p.policyHash());
            var owner=FormulaExecutionR24.measure(c,p,0,a);
            assertEquals(owner.proof,receipt.get(4));
            var profile=(List<?>)receipt.get(6);
            ((List<Object>)profile.get(4)).set(2,6400);
            ResearchSheetR24.seal(copy);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(copy,0,d.datasetHash));
        }
    }
}
