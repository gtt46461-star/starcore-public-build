package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SubsetTransportR24.*;

public class SubsetTransportR24Test {
    @Test public void everyLowerOrderProjectionCancelsForBothSpaces(){
        for(int k:new int[]{2,3}){
            Space s=space(k);
            for(int x=0;x<s.size;x++)for(int pattern=0;pattern<=MASK;pattern++){
                if(Integer.bitCount(pattern)>=k)continue;
                double z=0.;
                for(int i=0;i<s.size;i++)if((s.sets[i]&pattern)==pattern)z+=s.projection[x*s.size+i];
                assertEquals(0.,z,1.e-11);
            }
            for(int mask:s.sets)for(int p=0;p<K;p++)assertEquals(mask,turn(turn(mask,p),K-p));
        }
        for(var invalid:List.of(leaf(PAIR,3,7),leaf(PAIR,6,7),leaf(TRIPLE,7,1025),leaf(TRIPLE,3,-1))){
            assertFalse(valid(invalid));assertNotNull(rangeAndCausality(invalid));
        }
    }
    @Test public void groupAndWithinGroupAssignmentsMakeSeparateNormalizedContributions(){
        for(int k:new int[]{2,3}){
            var s=space(k);var b=new Scale(s,100);b.reset(0);
            int y=s.slots[0];
            var f=new SubsetRoleR24.Frame();
            int[] id={1,2,3,4,5,6,7,8,9,10};
            f.read(id,id,y,s.sets[0],s.sets[0]);
            double[] scores=new double[30],beta=new double[SubsetRoleR24.D];
            for(int i=0;i<48;i++){
                b.forecast(0,scores,0,Cut.FULL,f,beta,0);
                if(i<2)assertEquals(0.,b.role.weight,0.);
                b.advance(i+1);b.learn(i+1,i,0,0,y,f,beta,0);
            }
            b.forecast(0,scores,0,Cut.FULL,f,beta,0);
            assertTrue(b.role.weight>.9);
            for(int i=0;i<3;i++)assertEquals(1.,Arrays.stream(scores,i*K,(i+1)*K).sum(),1.e-11);
            assertTrue(scores[y]>scores[y+2*K]);assertTrue(scores[y]>scores[s.slots[1]]);
            b.forecast(0,scores,0,Cut.NO_ROLE,f,beta,0);
            assertEquals(scores[y],scores[s.slots[1]],1.e-11);
            b.forecast(0,scores,0,Cut.NO_GROUP,f,beta,0);
            assertArrayEquals(Arrays.copyOf(scores,K),Arrays.copyOfRange(scores,10,20),1.e-11);
            assertArrayEquals(Arrays.copyOf(scores,K),Arrays.copyOfRange(scores,20,30),1.e-11);
            double[] prior=beta.clone();
            int paused=-1;
            for(int i=48;i<84;i++){
                b.forecast(0,scores,0,Cut.FULL,f,beta,0);
                if(paused<0&&b.role.weight==0.){
                    paused=i;
                    assertTrue(b.role.quarantines>0);
                    assertArrayEquals(new double[SubsetRoleR24.D],beta,0.);
                    b.role.learn(f,s,0,y,prior,0,1.,b.factor,41,i);
                    assertEquals(0.,b.role.credit,0.);
                    assertArrayEquals(new double[SubsetRoleR24.D],b.role.gradient,0.);
                }
                b.advance(i+1);b.learn(i+1,i,0,0,s.slots[1],f,beta,0);
            }
            b.forecast(0,scores,0,Cut.FULL,f,beta,0);
            // Original regression: after 36 reversed outcomes it still
            // preferred the old slot. Require prompt removal AND recovery.
            assertTrue("pause "+paused,paused>=49&&paused<=54);
            assertEquals(1,b.role.quarantines);
            assertTrue(b.role.weight>.9);
            f.fields(s,0,b.role.field);b.role.predict(k,beta,0);
            assertTrue(b.role.pdf[1]>b.role.pdf[0]);
            assertTrue(scores[s.slots[1]]>scores[y]);
            b.advance(4000);b.forecast(0,scores,0,Cut.FULL,f,beta,0);
            for(double v:scores)assertEquals(.1,v,1.e-10);
        }
    }
    static double[] predict(Node n,ReplayDatasetR27 d,int[][] labels,Audit proof,Cut mode){
        double[] out=new double[K*d.size()];
        new SubsetTransportR24(n,d,1,labels,mode,proof).run(d.size(),out);
        return out;
    }
    @Test public void aLateReceiptCannotChangeAnyEarlierVectorOrCrossAGap(){
        var d=ReceiptStreamR24Test.stream(85,149);var changed=d.draws.clone();
        changed[85]=d.draws[85].clone();int j=changed[85][0];changed[85][0]=changed[85][8];changed[85][8]=j;
        for(String law:List.of(PAIR,TRIPLE)){
            var node=OperatorGoldenR27.sample(law);
            var proof=new Audit();
            double[] a=predict(node,d,d.draws,proof,Cut.FULL);
            double[] b=predict(node,d,changed,null,Cut.FULL);
            assertArrayEquals(Arrays.copyOf(a,149*K),Arrays.copyOf(b,149*K),0.);
            assertFalse(Arrays.equals(Arrays.copyOfRange(a,149*K,150*K),Arrays.copyOfRange(b,149*K,150*K)));
            assertArrayEquals(Arrays.copyOfRange(a,195*K,a.length),Arrays.copyOfRange(b,195*K,b.length),0.);
            assertEquals(1,proof.delayed);assertTrue(proof.issued>200);
            assertTrue(proof.uniformRoles>0);
            assertTrue(Double.isNaN(a[86*K]));assertTrue(Double.isNaN(a[87*K]));
            assertTrue(Double.isNaN(a[195*K]));assertTrue(proof.resets>=1);
            assertEquals(1.,Arrays.stream(proof.finalWeights).sum(),1.e-12);
            var renamed=d.draws.clone();
            for(int t=0;t<renamed.length;t++){
                int[] y=renamed[t]=d.draws[t].clone();
                for(int i=0;i<K;i++)y[i]=11-y[i];
            }
            var other=d.withDraws(renamed);
            var r=predict(node,other,other.draws,null,Cut.FULL);
            for(int t=0;t<d.size();t++)for(int i=0;i<K;i++)
                assertEquals(a[t*K+i],r[t*K+K-1-i],1.e-12);
        }
    }
    @Test public void originalReplayOwnerChargesLearnsRestoresAndUsesTheSameK3(){
        var d=TriplePolicyR24Test.changes(1720,0,805,-1,460);
        var s=SplitR27.of(d,null);
        Set<String> ideas=new HashSet<>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,null)){
            for(String law:List.of(PAIR,TRIPLE)){
                Node n=OperatorGoldenR27.sample(law);
                var m=IdeaFamilyR27.meta("I05","GENERATE",0,971,"group");
                var p=new PolicySpecR27(n,1,PolicySpecR27.Rule.SCORE_QUANTILE,0.,.30,1.,false,0.,0.,m);
                assertTrue(BirthGateR27.candidateContract(p).ok);
                assertTrue(FormulaMechanismR24.applicationInput(p));assertTrue(ideas.add(new FormulaMechanismR24(p).idea));
                assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
                assertTrue(RepairCompatibilityR30R1.requiresNewParser(p));
                assertTrue(CreationBudgetR31.costUnits(p,100)>=100L*WORK);
                try(var q=evalLabeledR24(n,f,1,d.draws,190)){
                    double[] v=q.copyForPublicCaller();for(int i=190*K;i<v.length;i++)assertTrue(Double.isNaN(v[i]));
                }
                var trace=FormulaExecutionR24.evaluate(c,p).trace;
                var record=FormulaExecutionR24.measure(c,p,0,trace);
                assertTrue(record.trained());assertTrue(record.used());assertTrue(record.changed>0);
                int last=d.size()-1;
                var tr=ReplayEvaluatorR27.run(p,f,d.draws,1.,s.selectFrom,d.size());
                assertFalse(tr.skipped[last]);
                try(var fresh=new FeatureCacheR27(d)){
                    var next=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(p.fullJson()),fresh,1.);
                    for(int j=0;j<10;j++)assertEquals(tr.lastProbs[j],next[j],0.);
                    for(int j=0;j<3;j++)assertEquals(tr.k3[last*3+j],next[j+10],0.);
                    assertEquals(tr.act[last]?1.:0.,next[13],0.);
                }
            }
        }
    }
    @Test public void proposalAndRewiringUseTrainOnlyAndKeepAnExactParent(){
        var d=TriplePolicyR24Test.changes(1460,0,519,-1,5524);
        var s=SplitR27.of(d,null);
        var shuffled=ReplayEvaluatorR27.shuffledLabels(d,s.trainTo,s.selectTo,27);
        var family=new IdeaI05PermutationConsistencyR27();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,null);
            var mask=new EvalContextR27(f,s,shuffled)){
            var stats=new LinkedHashMap<String,Object>();var identical=new LinkedHashMap<String,Object>();
            var ic=CouplingGrowthR24Test.scope(c,0,stats);
            var p=family.propose(new StatsR27.SplitMix(527),ic);
            var q=family.propose(new StatsR27.SplitMix(527),CouplingGrowthR24Test.scope(mask,0,identical));
            assertEquals(p.fullJson(),q.fullJson());assertEquals(JsonR27.write(stats),JsonR27.write(identical));
            assertTrue(SubsetGrowthR24.belongs(p));
            assertTrue(new BirthGateR27(f,s.trainTo).checkCandidate(p).ok);
            ic.couplings.bind(List.of(p));assertTrue(JsonR27.write(stats).contains(p.policyHash()));
            assertNull(family.mutate(p,new StatsR27.SplitMix(1),ic));
            var child=family.mutate(p,new StatsR27.SplitMix(1),CouplingGrowthR24Test.scope(c,1,new HashMap<>()));
            assertNotNull(child);assertEquals(List.of(p.policyHash()),child.meta.parents);
            assertEquals(p.position,child.position);assertNotEquals(p.ast,child.ast);
            assertThrows(IllegalArgumentException.class,()->SubsetGrowthR24.part(c,0,s.trainTo+1));
        }
    }
    @Test public void generationBindsTheActualPolicyAndAccountsForItsExitAcrossRestart(){
        var d=TriplePolicyR24Test.changes(1330,0,802,-1,918);
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;cfg.births=0;cfg.minPerFamily=1;
        var sink=new R27BirthGateTest.Recorder();
        String snapshot;
        try(var f=new FeatureCacheR27(d);var e=new EvolutionLoopR27(cfg,f,sink,()->0L)){
            e.step();e.step();snapshot=e.snapshot();
        }
        var births=(Map<?,?>)((Map<?,?>)JsonR27.parse(snapshot)).get("genStats");
        var trials=(List<?>)births.get(SubsetGrowthR24.KEY);
        assertNotNull(trials);assertEquals(1,trials.size());
        var trial=(Map<?,?>)trials.get(0);assertEquals("PROPOSED",trial.get("state"));
        String id=(String)trial.get("policy");assertNotNull(id);assertEquals(64,id.length());
        assertEquals("H_TRAIN",trial.get("scope"));assertEquals(false,trial.get("independent"));
        assertEquals(false,trial.get("formal"));
        try(var f=new FeatureCacheR27(d);var e=EvolutionLoopR27.restore(snapshot,cfg,f,sink,()->0L)){
            e.step();e.step();e.step();assertEquals(6,e.step);
            var result=(Map<?,?>)((Map<?,?>)JsonR27.parse(e.snapshot())).get("genStats");
            var outcomes=(Map<?,?>)result.get("subsetSelectionR24");
            assertEquals(Set.of(id),outcomes.keySet());
            String state=(String)outcomes.get(id);
            assertTrue(state,state.startsWith("RETIRED/")||state.equals("SURVIVED_SELECT"));
            assertEquals(1,Collections.frequency(sink.events,"P|"+id+"|BORN"));
        }
    }
}
