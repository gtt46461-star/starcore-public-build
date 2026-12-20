package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.*;
import static com.ethk3.novaonepro.strategyv2.PermutationSearchR24.frequency;

public class ScoreCalendarR24Test {
    private static PolicySpecR27 candidate(){
        return ScoreCalendarR24.register(frequency(1));
    }
    private static void failClosed(Runnable run){
        try{run.run();fail("Invalid calendar accepted");}catch(IllegalArgumentException expected){
            assertTrue(expected.getMessage(),expected.getMessage().startsWith("R24_SCORE"));
        }
    }
    private static SelectorStateR31 initial(int n){
        var x=new SelectorStateR31(candidate());
        for(int i=0;i<n;i++)assertFalse(x.step(i,.5));
        return x;
    }
    @Test public void strictWarmupTiesExpiryAndDistinctFrozenIdentity(){
        var p=candidate();
        assertNotEquals(frequency(1).policyHash(),p.policyHash());
        assertEquals(frequency(1).ast.toString(),p.ast.toString());
        assertEquals(new FormulaMechanismR24(frequency(1)).strategy,new FormulaMechanismR24(p).strategy);
        assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
        assertTrue(PolicyContractR30.violations(p).isEmpty());
        assertFalse(initial(49).step(49,.99));
        assertTrue(initial(50).step(50,.99));
        assertFalse(initial(50).step(50,.50));
        assertTrue(initial(50).step(200,.61));
        assertFalse(initial(50).step(201,.61));
        assertFalse(initial(220).step(388,.61));
        failClosed(()->initial(60).step(59,.67));
        failClosed(()->initial(60).step(54,.67));
        failClosed(()->initial(60).step(60,Double.NaN));
        failClosed(()->initial(60).step(60,Double.POSITIVE_INFINITY));
        failClosed(()->initial(60).step(60,1.001));
        failClosed(()->initial(60).step(60,-.001));
        assertTrue(initial(60).step(60,1.0000000000000002));
        failClosed(()->ScoreCalendarR24.register(p));
    }
    @Test public void delayCanPreserveAScoreButNotAnUpdateOrAGap(){
        var d=CausalRowsR24Test.dataset(280,205,115,281);
        assertTrue(d.causal.reset(116));assertTrue(d.causal.reset(205));
        var old=new SelectorStateR31(frequency(1));
        var fresh=new SelectorStateR31(candidate());
        for(int i=0;i<206;i++){
            old.beginRow(d,i);fresh.beginRow(d,i);
            double mass=i==116||i==205?.99:.44;
            boolean a=old.step(d.ordinals[i],mass),b=fresh.step(d.ordinals[i],mass);
            if(i==116){assertFalse(a);assertTrue(b);}else{assertFalse(a);assertFalse(b);}
        }
        assertEquals(1,fresh.filled);assertEquals(1,old.filled);
        double[] scores=new double[10*d.size()];
        Random random=new Random(868);
        for(int i=0;i<scores.length;i++)scores[i]=random.nextGaussian();
        PolicySpecR27 p=candidate();
        PolicySpecR27 learner=new PolicySpecR27(p.ast,1,p.rule,0,.30,1,false,.08,.01,p.meta);
        int[][] perturbed=d.draws.clone();
        perturbed[115]=d.draws[115].clone();
        int[] row=perturbed[115];int tmp=row[0];row[0]=row[1];row[1]=tmp;
        Trace ref=run(learner,scores,d,d.draws,1,0,206);
        Trace other=run(learner,scores,d,perturbed,1,0,206);
        assertNotEquals(d.draws[115][0],row[0]);
        assertArrayEquals(ref.pHit,other.pHit,0);
        assertArrayEquals(ref.act,other.act);
        assertArrayEquals(ref.k3,other.k3);
        assertArrayEquals(ref.bias,other.bias,0);
        assertFalse(ref.act[205]);
        for(int k=0;k<46;k++)assertFalse(ref.act[k]);
    }
    @SuppressWarnings("unchecked")
    @Test public void everySlidingDecisionMatchesCalendarAndCheckpoint(){
        var d=CausalRowsR24Test.dataset(900,437,651,901);
        var p=candidate();
        var s=new SelectorStateR31(p);
        double[] vals=new double[d.size()];
        Random random=new Random(91);
        for(int i=0;i<d.size();i++){
            vals[i]=.3+random.nextInt(63)*.01;
            s.beginRow(d,i);
            if(i%9==0)continue;
            int have=0,below=0;
            for(int j=i-1;j>=0&&d.consecutive(i,i-j)&&d.ordinals[i]-d.ordinals[j]<=200;j--){
                if(j%9==0)continue;
                have++;
                if(vals[j]<vals[i])below++;
            }
            assertEquals("t "+i,have>=50&&below>=.7*have,s.step(d.ordinals[i],vals[i]));
            if(i%11==0){
                Object blob=JsonR27.parse(JsonR27.write(s.snapshot()));
                s=new SelectorStateR31(p);s.restore((Map<?,?>)blob);s.beforeResume(d,i+1);
            }
        }
        Map<String,Object> m=(Map<String,Object>)JsonR27.parse(JsonR27.write(s.snapshot()));
        List<Object> stamps=(List<Object>)m.get(ScoreCalendarR24.KEY);
        int pos=(s.head+199)%200;
        stamps.set(pos,d.ordinals[899]+1);
        var future=new SelectorStateR31(p);future.restore(m);
        failClosed(()->future.beforeResume(d,d.size()));
        stamps.set(pos,0L);
        failClosed(()->new SelectorStateR31(p).restore(m));
        m.remove(ScoreCalendarR24.KEY);
        failClosed(()->new SelectorStateR31(p).restore(m));
    }
    @Test public void livePlaceholderUsesSamePriorScoresAsReplay(){
        var data=CausalRowsR24Test.dataset(1001,-1,968,1002);
        var seq=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<1000;i++)
            seq.add(new ReplayDatasetR27.Row(data.issues[i],data.ordinals[i],data.draws[i],
                    data.openTimeR31[i],data.knownAtR31[i],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        seq.add(new ReplayDatasetR27.Row("PLACEHOLDER",data.ordinals[1000],data.draws[1].clone()));
        var placeholder=ReplayDatasetR27.of(seq);
        assertTrue(placeholder.causal.placeholder(1000));
        try(var f=new FeatureCacheR27(data);var live=new FeatureCacheR27(placeholder)){
            for(var p:Arrays.asList(candidate(),ScoreCalendarR24.register(PermutationSearchR24.policy(0,1,3,2,0,0)))){
                Trace ref=run(p,f,data.draws,1,0,1001);
                double[] forecast=predictNext(p,live,1);
                assertFalse(ref.skipped[1000]);
                for(int j=0;j<10;j++)assertEquals(ref.lastProbs[j],forecast[j],0);
                for(int j=0;j<3;j++)assertEquals(ref.k3[3000+j],forecast[10+j],0);
                assertEquals(ref.act[1000]?1:0,forecast[13],0);
            }
        }
    }
    @Test public void onlyTrainingDelaySelectsExperimentAndBothControlsAreReproducible(){
        for(int late:new int[]{100,975,-1}){
            var d=CausalRowsR24Test.dataset(1100,-1,late,1100);
            try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                var experiment=new PermutationSearchR24();
                var p=experiment.reserve(c,1,8,Collections.emptySet()).get(0);
                assertEquals(late==100,ScoreCalendarR24.uses(p));
                assertEquals(p.rule,PermutationSearchR24.frequencyFor(p).rule);
                String frozen=JsonR27.write(experiment.snapshot());
                var restored=PermutationSearchR24.restore(JsonR27.parse(frozen));
                assertEquals(frozen,JsonR27.write(restored.snapshot()));
            }
        }
    }
    @Test public void pairReopensAcrossDelayWithSameOutcomeAndPastOnly(){
        var d=CausalRowsR24Test.dataset(1800,1033,1444,1801);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var p=candidate();
            var k=RepairPairedResearchR30Test.contract(c,p);
            var a=new PairedReplayRunnerR30R1(k,p,"selector",c,1,1,64);
            var b=new PairedReplayRunnerR30R1(k,p,"selector",c,1,1,64);
            while(!a.complete())a.advance(c,211);
            while(!b.complete()){
                b.advance(c,123);
                b=PairedReplayRunnerR30R1.restore(b.snapshot(),c);
            }
            assertEquals(a.snapshot(),b.snapshot());
        }
    }

    @Test public void scoreBeforeMissingResultSurvivesOnlyInsideAverageControl(){
        var orig=CausalRowsR24Test.dataset(1500,-1,-1,1500);
        int missing=SplitR27.of(orig,null).trainTo-1;
        var d=CausalRowsR24Test.dataset(1500,-1,missing,1500);
        assertFalse(d.causal.label(missing));
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            for(var p:Arrays.asList(candidate(),frequency(1))){
                var reference=selectTraceWithProbabilities(p,c,c.temperature(p));
                var control=controlScoresR24(p,c);
                assertTrue(control.skipped[missing]);
                assertNull(reference.probabilityRows[missing]);
                assertNotNull(control.probabilityRows[missing]);
                assertEquals(1,Arrays.stream(control.probabilityRows[missing]).sum(),1e-14);
                assertArrayEquals(reference.bias,control.bias,0);
                assertArrayEquals(reference.k3,control.k3);assertArrayEquals(reference.act,control.act);
                assertArrayEquals(reference.hit,control.hit);assertArrayEquals(reference.skipped,control.skipped);
            }
        }
    }
}
