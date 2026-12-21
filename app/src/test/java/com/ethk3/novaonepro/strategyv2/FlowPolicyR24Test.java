package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.FlowPolicyR24.*;

public final class FlowPolicyR24Test {
    static final String[] LAWS={TREE,PROJECTION};
    static PolicySpecR27 source(double rate){return RankResponseR24Test.source(rate);}
    static PolicySpecR27 child(PolicySpecR27 parent,String law){
        return new PolicySpecR27(wrap(parent,parent.temperature,law),parent.position,parent.rule,0,parent.rate,1,false,0,0,
                IdeaFamilyR27.meta(parent.meta.idea,"R24_FLOW_TEST",1,42,"test",parent.policyHash()));
    }
    static double[] run(ReplayDatasetR27 d,double[] raw,int[][] labels,int end,Cut cut,Audit audit,String law){
        double[] result=new double[d.size()*10];
        try(var x=ScopedScoresR31.legacy(raw)){
            fill(wrap(source(.025),.3,law),d,1,x,labels,end,result,cut,audit);
        }
        return result;
    }
    @Test public void liveReplayAndSavedExecutablesHaveOnePosterior(){
        var data=CausalRowsR24Test.dataset(1001,-1,968,1002);
        var seq=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<1000;i++)
            seq.add(new ReplayDatasetR27.Row(data.issues[i],data.ordinals[i],data.draws[i],
                    data.openTimeR31[i],data.knownAtR31[i],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        seq.add(new ReplayDatasetR27.Row("PLACEHOLDER",data.ordinals[1000],data.draws[3].clone()));
        var placeholder=ReplayDatasetR27.of(seq);
        var parent=source(.025);
        Set<String> ideas=new HashSet<>(),families=new HashSet<>();
        for(String law:LAWS){
            var policy=child(parent,law);
            var restored=PolicySpecR27.parse(policy.fullJson());
            assertEquals(policy.policyHash(),restored.policyHash());
            assertTrue(BirthGateR27.candidateContract(restored).ok);
            assertEquals(Type.PROB,type(policy.ast));
            assertTrue(CreationBudgetR31.costUnits(policy,1)>WORK);
            assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(restored.ast));
            assertTrue(FormulaIdentityR341.graphChangeR24(parent,policy));
            var mechanism=new FormulaMechanismR24(policy);
            assertTrue(mechanism.substantive);
            assertTrue(ideas.add(mechanism.idea)&&families.add(mechanism.strategy));
            assertEquals(mechanism.idea,new FormulaMechanismR24(child(source(.01),law)).idea);
            assertThrows(IllegalArgumentException.class,()->child(policy,law));
            assertThrows(IllegalArgumentException.class,()->type(op(law,constant(.2))));
            assertThrows(IllegalArgumentException.class,()->wrap(parent,.01,law));
            try(var f=new FeatureCacheR27(data);var live=new FeatureCacheR27(placeholder)){
                var ref=ReplayEvaluatorR27.run(policy,f,data.draws,1,0,1001);
                double[] forecast=ReplayEvaluatorR27.predictNext(restored,live,1);
                assertFalse(ref.skipped[1000]);
                for(int j=0;j<10;j++)assertEquals(ref.lastProbs[j],forecast[j],0.);
                for(int j=0;j<3;j++)assertEquals(ref.k3[3000+j],forecast[10+j],0.);
                assertEquals(ref.act[1000]?1:0,forecast[13],0.);
                var verdict=new BirthGateR27(f,data.size()).checkCandidate(restored);
                assertTrue(String.valueOf(verdict),verdict.ok);
            }
        }
    }
    @Test public void outcomesAreCausalEvenOnExpiryAndRestart(){
        int n=966;var data=ReceiptMatrixR24Test.mixed(n,458,-1,112);
        var fixture=new SwitchTreeR24Test.Fixture(n,323);
        double[] raw=fixture.a;
        Arrays.fill(raw,1530,1560,Double.NaN);
        for(String law:LAWS){
            var a=new Audit();
            double[] full=run(data,raw,data.draws,n,Cut.FULL,a,law);
            assertEquals(n-3,a.issued);assertTrue(a.late>0&&a.expired>0&&a.restarts>0);
            assertEquals(a.issued,a.learned+a.pending+a.expired+a.abandoned);
            assertTrue(a.moves>a.lag1&&a.lag1>a.lag2&&a.lag2>0);
            assertEquals(a.contests,a.proposedWon+a.proposedLost);
            assertTrue(a.contests>0&&a.proposedWon+a.proposedLost>0);
            assertEquals(a.issued,Arrays.stream(a.interventions).sum());
            assertTrue(Arrays.stream(a.samples).sum()>0);
            for(int v:a.active)assertTrue(v>0);
            var direct=new Audit();
            run(data,raw,data.draws,n,Cut.NO_LEDGER,direct,law);
            assertTrue(direct.changes>0&&direct.contests>0&&direct.saved+direct.lost>0);
            int q=3+13*8;var y=data.draws.clone();y[q]=y[q].clone();
            int tmp=y[q][0];y[q][0]=y[q][4];y[q][4]=tmp;
            assertArrayEquals(full,run(data,raw,y,n,Cut.FULL,null,law),0.);
            int end=341;
            Arrays.fill(y,end-1,n,null);
            double[] prefix=run(data,raw,y,end,Cut.FULL,null,law);
            assertArrayEquals(Arrays.copyOf(full,end*10),Arrays.copyOf(prefix,end*10),0.);
            for(int i=end*10;i<n*10;i++)assertTrue(Double.isNaN(prefix[i]));
            var record=new Audit();run(data,raw,data.draws,n,Cut.FROZEN,record,law);
            assertEquals(0,record.issued);assertEquals(0,record.learned);
            for(Cut cut:new Cut[]{Cut.SOURCE_ONLY,Cut.NO_DIRECTED,Cut.NO_PATH,Cut.NO_CONTEXT,Cut.NO_PRODUCT,
                    Cut.NO_TRUST,Cut.NO_SOURCE,Cut.NO_PROOF,Cut.SOURCE}){
                var ablation=new Audit();
                double[] ablated=run(data,raw,data.draws,n,cut,ablation,law);
                assertTrue(law+"/"+cut,!Arrays.equals(full,ablated)||!Arrays.equals(a.net,ablation.net)
                        ||!Arrays.equals(a.active,ablation.active)||a.contests!=ablation.contests);
            }
        }
    }
    @Test public void originalReadoutAndRankAndTimingInterventionsAreExact(){
        var d=ReceiptMatrixR24Test.mixed(1062,729,-1,134);
        try(var cache=new FeatureCacheR27(d)){
            for(double lr:new double[]{0.,.025}){
                var p=source(lr);var baseline=ReplayEvaluatorR27.run(p,cache,d.draws,p.temperature,0,d.size());
                for(String law:LAWS){
                    var child=child(p,law);
                    try(var x=evalLabeledR24(p.ast,cache,1,d.draws,d.size())){
                        for(Cut cut:new Cut[]{Cut.SOURCE,Cut.ORDER,Cut.TIME,Cut.TRIAL_ORDER,Cut.TRIAL_TIME}){
                            double[] out=new double[10*d.size()];
                            fill(child.ast,d,1,x,d.draws,d.size(),out,cut,null);
                            try(var scores=ScopedScoresR31.legacy(out)){
                                var ref=ReplayEvaluatorR27.runScopedR31(child,scores,d,d.draws,1,0,d.size());
                                assertArrayEquals(baseline.skipped,ref.skipped);
                                if(cut!=Cut.TIME&&cut!=Cut.TRIAL_TIME){
                                    assertArrayEquals(baseline.act,ref.act);
                                    assertArrayEquals(baseline.pHit,ref.pHit,0.);
                                }
                                if(cut!=Cut.ORDER&&cut!=Cut.TRIAL_ORDER){
                                    assertArrayEquals(baseline.k3,ref.k3);
                                    assertArrayEquals(baseline.hit,ref.hit);
                                }
                                if(cut==Cut.SOURCE)assertArrayEquals(baseline.pActual,ref.pActual,0.);
                            }
                        }
                    }
                }
            }
        }
    }
    @Test public void commonOutcomesNeverBuyCreditForAnExchange(){
        var proof=new FlowProofR24();var f=new FlowProofR24.Frame();
        Arrays.fill(f.source,.05);f.source[0]=.25;f.source[1]=.20;f.source[2]=.20;
        proof.prepare(f,true,false);System.arraycopy(f.base,0,f.trial,0,10);
        f.trial[3]=.20;f.trial[2]=.05;
        for(int i=0;i<40;i++){
            proof.publish(f,false,false,false);
            proof.learn(f,i%2==0?0:9);
            assertEquals(.5,proof.conditional(),0.);assertEquals(0,proof.contests);
        }
        for(int i=0;i<16;i++){proof.publish(f,false,false,false);proof.learn(f,3);}
        assertTrue(proof.conditional()>.93);
        for(int i=0;i<22;i++){proof.publish(f,false,false,false);proof.learn(f,2);}
        assertTrue(proof.conditional()<.07);
        assertEquals(16,proof.plus);assertEquals(22,proof.minus);assertEquals(78,proof.feedback());
        proof.clear();assertEquals(.5,proof.conditional(),0.);
    }
}
