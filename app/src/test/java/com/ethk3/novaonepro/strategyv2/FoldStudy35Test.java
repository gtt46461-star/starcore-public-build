package com.ethk3.novaonepro.strategyv2;
import static com.ethk3.novaonepro.strategyv2.FoldClock35Test.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class FoldStudy35Test {
    static ReplayEvaluatorR27.Trace controls(int extra){
        var t=new ReplayEvaluatorR27.Trace(1000,0,1000,1,1.);
        for(int i=0;i<1000;i++){
            t.skipped[i]=false;t.act[i]=i<250;t.pHit[i]=.5;t.pActual[i]=.1;
            t.hit[i]=(byte)(i<100||i>=250&&i<250+extra?1:0);
        }
        return t;
    }
    @Test public void holdingLabelsNeverCalibratesTheActionSubset(){
        var a=new FoldStudyR35.Score(controls(400),0,1000,null);
        var b=new FoldStudyR35.Score(controls(300),0,1000,null);
        assertEquals(0.,a.valid.ece(),1e-10);assertEquals(.10,b.valid.ece(),1e-10);
        assertEquals(.10,a.act.ece(),1e-10);assertEquals(.10,b.act.ece(),1e-10);
        assertEquals(a.act.report(),b.act.report());
        assertEquals(-.04,a.valid.gap(),1e-10);assertEquals(0,a.act.gap(),1e-10);
        assertEquals(100,a.act.correct);assertEquals(750,b.hold.size);
        assertEquals(0,b.calibrated.size);assertNull(b.calibrated.report().get("brier"));
    }
    @Test public void noActionAndIllegalScoresAreNeverPasses(){
        var t=controls(400);Arrays.fill(t.act,false);
        var a=new FoldStudyR35.Score(t,0,1000,null);
        assertNull(a.act.report().get("ece"));assertEquals("WAIT_INDEPENDENT_ACTION",FoldStudyR35.decision(a));
        for(double p:new double[]{-1,1.1,Double.NaN,Double.POSITIVE_INFINITY}){
            t.pHit[2]=p;
            assertThrows(IllegalStateException.class,()->new FoldStudyR35.Score(t,0,1000,null));
        }
        t.skipped[2]=true;
        var b=new FoldStudyR35.Score(t,0,1000,null);assertEquals(1000,b.scheduled);
        assertEquals(999,b.valid.size);assertEquals(1,b.unavailable);
    }
    static PolicySpecR27 policy(){
        return new PolicySpecR27(PolicyAstR27.leaf("freq",1,32),1,
                PolicySpecR27.Rule.ALWAYS,0,0,1,false,.01,.01,IdeaFamilyR27.meta("I01","TEST",0,30,"fold"));
    }
    static FrozenConfirmationR30.Task task(ReplayDatasetR27 d,PolicySpecR27 spec){
        var s=SplitR27.of(d,null);
        var fields=new LinkedHashMap<String,Object>();
        fields.put("dataset",d.datasetHash);fields.put("sourceCommit","0000000000000000000000000000000000000035");
        fields.put("researchSemanticHash",FrozenConfirmationR30.currentSemantics());
        fields.put("generation",7);fields.put("block",s.holdoutBlock);fields.put("from",s.holdoutFrom);
        fields.put("to",s.holdoutTo);fields.put("frozenAt",1L);fields.put("nullRequired",true);
        var champion=new LinkedHashMap<String,Object>();champion.put("kind","MAIN");champion.put("seed",0L);
        champion.put("spec",spec.fullJson());champion.put("tau",1.);
        fields.put("champion",champion);
        return FrozenConfirmationR30.Task.parse(JsonR27.write(fields));
    }
    private static final class Stored implements FrozenConfirmationR30.Evidence {
        String encoded;
        int writes;
        public ReplayEvaluatorR27.Trace load(FrozenConfirmationR30.Task t,FrozenConfirmationR30.Policy p){
            return encoded==null?null:FrozenConfirmationStoreR30.decode(encoded,5000);
        }
        public void save(FrozenConfirmationR30.Task t,FrozenConfirmationR30.Policy p,ReplayEvaluatorR27.Trace v){
            writes++;encoded=FrozenConfirmationStoreR30.encode(t,v);
        }
    }
    @Test public void reopenedSealedResultKeepsRawEventsButCannotEarnAnotherExposure(){
        var d=dataset(5000,READER);var s=SplitR27.of(d,null);
        var spec=policy();var ticket=task(d,spec);var held=new Stored();var ledger=new HoldoutLedgerR27();
        String original;
        try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,s,null)){
            var result=FrozenConfirmationR30.evaluate(ticket,ctx,ledger,held);
            assertFalse(result.verified); // No I00 or shuffled control
            assertNotNull(result.report.get("selectionR35"));original=result.json();
            var frozen=held.load(ticket,ticket.champion);
            var review=new FoldStudyR35.Review(d,s,frozen);
            assertTrue(review.fitted.available>=120);
            assertEquals(s.holdoutFrom-s.calibrationTo,review.independent.scheduled);
            assertEquals(720,review.sealed.scheduled);
            assertEquals(held.encoded,FrozenConfirmationStoreR30.encode(ticket,frozen));
            frozen.pHit[s.calibrationTo+1]=.01;
            assertThrows(IllegalStateException.class,()->new FoldStudyR35.Review(d,s,frozen));
        }
        var reopened=ReplayDatasetR27.originalBytesR31(d.originalBytesR31());
        try(var cache=new FeatureCacheR27(reopened);var ctx=new EvalContextR27(cache,SplitR27.of(reopened,null),null)){
            assertEquals(original,FrozenConfirmationR30.evaluate(ticket,ctx,ledger,held).json());
            assertEquals(1,held.writes);assertEquals(1,ledger.exposures(s.holdoutBlock));
            assertThrows(IllegalStateException.class,()->ctx.holdoutTrace(spec,1.,ledger));
        }
    }
    @Test public void changingSealedOrIndependentResultsCannotRefitCalibration(){
        var d=dataset(5000,READER);var s=SplitR27.of(d,null);
        String lock=null,proof=null;
        for(int begin:new int[]{d.size(),s.holdoutFrom,s.calibrationTo}){
            var changed=d.withDraws(d.draws);
            for(int i=begin;i<d.size();i++)changed.draws[i]=ReplayDatasetR27.randomPermutation(new StatsR27.SplitMix(i));
            var source=changed.withDraws(changed.draws);
            try(var cache=new FeatureCacheR27(source);var ctx=new EvalContextR27(cache,s,null)){
                var t=ctx.holdoutTrace(policy(),1.,new HoldoutLedgerR27());
                var review=new FoldStudyR35.Review(source,s,t);
                assertFalse(review.independent.act.size==0);
                if(lock==null){lock=t.foldLockR35;proof=review.fitted.proof;}
                assertEquals(proof,review.fitted.proof);
                if(begin>=s.holdoutFrom)assertEquals(lock,t.foldLockR35);else assertNotEquals(lock,t.foldLockR35);
            }
        }
    }
    @Test public void allPositionActionsSurviveCodecAndDevelopmentCannotReadLaterRoles(){
        var d=dataset(5000,READER);var s=SplitR27.of(d,null);
        var spec=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        var ticket=task(d,spec);var ledger=new HoldoutLedgerR27();
        try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,s,null)){
            Integer prior=ReplayEvaluatorR27.enterEvolutionR30(s.selectTo);
            try{
                assertThrows(IllegalStateException.class,()->ctx.holdoutTrace(spec,1,ledger));
                assertThrows(IllegalStateException.class,()->ReplayEvaluatorR27.run(spec,cache,ctx.labels,1,s.selectTo,s.calibrationTo));
                assertEquals(0,ledger.exposures(s.holdoutBlock));
            }finally{ReplayEvaluatorR27.leaveEvolutionR30(prior);}
            var t=ctx.holdoutTrace(spec,1,ledger);
            var encoded=FrozenConfirmationStoreR30.encode(ticket,t);
            var loaded=FrozenConfirmationStoreR30.decode(encoded,d.size());
            assertEquals(encoded,FrozenConfirmationStoreR30.encode(ticket,loaded));
            var sites=new HashSet<Integer>();
            for(int i=s.selectTo;i<s.holdoutTo;i++)if(!t.skipped[i]){
                assertEquals(t.at(i),loaded.at(i));
                sites.add(t.at(i));
            }
            assertTrue(sites.size()>1);
            assertEquals(new FoldStudyR35.Review(d,s,t).report,new FoldStudyR35.Review(d,s,loaded).report);
            var raw=(Map<?,?>)JsonR27.parse(encoded);
            String data=(String)raw.get("foldRowsR35");
            assertThrows(IllegalStateException.class,()->FrozenConfirmationStoreR30.decode(encoded.replace(data,data.substring(0,16)),d.size()));
        }
    }
    @Test public void calibrationChangesOnlyScoresAndDoesNotReuseDevelopmentAsFit(){
        var d=dataset(5000,READER);var s=SplitR27.of(d,null);
        var spec=policy();
        try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,s,null)){
            var t=ctx.holdoutTrace(spec,1,new HoldoutLedgerR27());
            var before=new FoldStudyR35.Fit(d,s,t);
            double[] frozen=before.ab.clone();
            int[] triples=t.k3.clone();boolean[] decisions=t.act.clone();
            for(int i=0;i<s.selectTo;i++)t.hit[i]=(byte)(1-t.hit[i]);
            assertArrayEquals(frozen,new FoldStudyR35.Fit(d,s,t).ab,0.);
            assertEquals(before.proof,new FoldStudyR35.Fit(d,s,t).proof);
            var scored=new FoldStudyR35.Score(t,s.calibrationTo,s.holdoutFrom,before);
            assertEquals(scored.act.correct,scored.calibrated.correct);
            assertEquals(scored.act.size,scored.calibrated.size);
            assertArrayEquals(triples,t.k3);assertArrayEquals(decisions,t.act);
            Arrays.fill(t.act,s.selectTo,s.calibrationTo,false);
            assertNull(new FoldStudyR35.Fit(d,s,t).ab);
        }
    }
}
