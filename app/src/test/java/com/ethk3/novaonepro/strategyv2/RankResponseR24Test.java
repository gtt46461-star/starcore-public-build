package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RankResponseR24.*;

public final class RankResponseR24Test {
    static PolicySpecR27 source(double learning){
        return new PolicySpecR27(leaf("crosscond",2),1,PolicySpecR27.Rule.SCORE_QUANTILE,
                0,.30,.3,false,learning,learning==0?0:.02,
                IdeaFamilyR27.meta("I03","GENERATE",0,42,"test transition"));
    }
    static PolicySpecR27 child(PolicySpecR27 parent,String op){
        return new PolicySpecR27(wrap(parent,parent.temperature,op),1,parent.rule,0,parent.rate,1,false,0,0,
                IdeaFamilyR27.meta("I03","R24_RESPONSE_TEST",1,42,"test",parent.policyHash()));
    }
    static double[] run(ReplayDatasetR27 d,double[] raw,int[][] labels,int end,Cut cut,Audit audit){
        double[] result=new double[d.size()*10];
        try(var x=ScopedScoresR31.legacy(raw)){
            fill(wrap(source(0),.3,OP),d,1,x,labels,end,result,cut,audit);
        }
        return result;
    }
    @Test public void feedbackArrivesOnceAndTicketReuseCannotRewriteHistory(){
        int n=966;var data=ReceiptMatrixR24Test.mixed(n,458,-1,112);
        var fixture=new SwitchTreeR24Test.Fixture(n,323);
        var a=new Audit();double[] raw=fixture.a;
        Arrays.fill(raw,1530,1560,Double.NaN);
        double[] full=run(data,raw,data.draws,n,Cut.FULL,a);
        assertEquals(n-3,a.issued);assertEquals(3,a.unavailable);
        assertTrue(a.late>0&&a.expired>0&&a.restarts>0);
        assertTrue(a.issued>=a.expired+a.learned);
        int q=3+13*8;var y=data.draws.clone();y[q]=y[q].clone();
        int v=y[q][0];y[q][0]=y[q][4];y[q][4]=v;
        assertArrayEquals(full,run(data,raw,y,n,Cut.FULL,null),0);
        int end=341;
        Arrays.fill(y,end-1,n,null);
        double[] prefix=run(data,raw,y,end,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(full,end*10),Arrays.copyOf(prefix,end*10),0);
        for(int i=end*10;i<n*10;i++)assertTrue(Double.isNaN(prefix[i]));
        var record=new Audit();run(data,raw,data.draws,n,Cut.FROZEN,record);
        assertEquals(0,record.issued);assertEquals(0,record.learned);
    }
    @Test public void rankAndTimingGainCannotSubstituteForEachOtherAndCanExpire(){
        var c=new ResponseCreditR24();c.advance(0);
        assertThrows(IllegalArgumentException.class,()->c.post(0,14,3,.4,.08,.44,.33,-.3));
        int now=0;
        for(int i=0;i<160;i++){
            c.advance(++now);
            // Rank four wins. A lower score would have been better for the
            // unchanged parent, but this timing candidate increased it.
            c.post(now-1,14,3,.4,.08,.44,.52,.5);
        }
        assertTrue(c.supported());assertFalse(c.timing.supported());
        for(int i=0;i<200;i++){
            c.advance(++now);
            c.post(now-1,14,0,.025,.4,.4,.8,.5);
        }
        assertFalse(c.supported());
        c.clear();c.advance(0);
        assertFalse(c.supported());assertFalse(c.timing.supported());
        for(int i=0;i<160;i++){
            c.advance(i+1);c.post(i,7,1,.13,.1,.35,.46,.3);
        }
        assertFalse(c.supported());assertTrue(c.timing.supported());
    }
    @Test public void orderKeepsEveryDecisionAndTimingKeepsEveryNumberIncludingTies(){
        var d=ReceiptMatrixR24Test.mixed(1684,898,-1,134);
        try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            for(double lr:new double[]{0,.025}){
                var p=source(lr);var base=ctx.selectTrace(p,p.temperature);
                var a=ctx.selectTrace(child(p,ORDER),1);
                var b=ctx.selectTrace(child(p,TIME),1);
                assertArrayEquals(base.skipped,a.skipped);assertArrayEquals(base.skipped,b.skipped);
                assertArrayEquals(base.act,a.act);assertArrayEquals(base.pHit,a.pHit,0);
                assertArrayEquals(base.k3,b.k3);assertArrayEquals(base.hit,b.hit);
            }
        }
        var tied=new double[10*d.size()];
        for(int t=0;t<d.size();t++)for(int j=0;j<10;j++){
            int x=d.draws[t][j]-1;
            tied[t*10+x]=(j<5?4:2);
        }
        var raw=run(d,tied,d.draws,d.size(),Cut.BASE,null);
        var time=run(d,tied,d.draws,d.size(),Cut.TIME,null);
        int[] a=new int[10],b=new int[10];
        for(int i=0;i<d.size();i++){
            ReplayEvaluatorR27.top3(Arrays.copyOfRange(raw,i*10,i*10+10),a);
            ReplayEvaluatorR27.top3(Arrays.copyOfRange(time,i*10,i*10+10),b);
            assertArrayEquals(Arrays.copyOf(a,3),Arrays.copyOf(b,3));
        }
    }

    @Test public void learnsWhichRanksAreReliableFromScoreShapeAndSuppressesStaleChanges(){
        int n=5000,turn=3400;
        var d=ReplayDatasetR27.synthetic(n,7091,null);
        var g=new StatsR27.SplitMix(718864335L);
        int[][] y=new int[n][];
        double[] x=new double[n*10];
        for(int i=0;i<n;i++){
            boolean separated=g.chance(.5);
            // Independent random permutation for each row. The score
            // geometry, not a fixed winner, determines a group of ranks.
            for(int k=0;k<10;k++)x[10*i+d.draws[i][k]-1]=10-k+(k<3&&separated?12:0);
            int winner=(i>=turn?0:separated?3:7)+g.nextInt(3);
            y[i]=d.draws[i].clone();y[i][0]=d.draws[i][winner];y[i][winner]=d.draws[i][0];
        }
        var a=new Audit();
        var learned=run(d,x,y,n,Cut.FULL,a);
        var drop=run(d,x,y,n,Cut.NO_SHAPE,null);
        var frozen=run(d,x,y,n,Cut.FROZEN,null);
        int hits=BoundaryRankR24Test.matched(learned,1600,turn,y);
        int lost=BoundaryRankR24Test.matched(drop,1600,turn,y);
        assertTrue(hits+" versus "+lost,hits>lost+400);
        assertEquals(0,BoundaryRankR24Test.matched(frozen,1600,turn,y));
        assertTrue(BoundaryRankR24Test.matched(learned,3800,n,y)>1150);
        assertTrue(a.logGain>0&&a.revised>500&&a.retained>0);
        assertEquals(n,a.issued);assertEquals(n-1,a.learned);
    }
    @Test public void causalPlaceholderAndReopenedGraphEqualReplayOnTheLastDecision(){
        var data=CausalRowsR24Test.dataset(1001,-1,968,1002);
        var seq=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<1000;i++)
            seq.add(new ReplayDatasetR27.Row(data.issues[i],data.ordinals[i],data.draws[i],
                    data.openTimeR31[i],data.knownAtR31[i],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        seq.add(new ReplayDatasetR27.Row("PLACEHOLDER",data.ordinals[1000],data.draws[3].clone()));
        var placeholder=ReplayDatasetR27.of(seq);
        var parent=source(.025);var policy=child(parent,OP);
        var restored=PolicySpecR27.parse(policy.fullJson());
        assertEquals(policy.policyHash(),restored.policyHash());
        assertTrue(BirthGateR27.candidateContract(restored).ok);
        assertEquals(Type.PROB,type(policy.ast));
        assertTrue(CreationBudgetR31.costUnits(policy,1)>WORK);
        assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(restored.ast));
        assertTrue(FormulaIdentityR341.graphChangeR24(parent,policy));
        assertEquals(new FormulaMechanismR24(policy).strategy,new FormulaMechanismR24(child(parent,TIME)).strategy);
        assertThrows(IllegalArgumentException.class,()->child(policy,OP));
        assertThrows(IllegalArgumentException.class,()->type(op(OP,constant(.2))));
        assertThrows(IllegalArgumentException.class,()->wrap(parent,.01,OP));
        try(var f=new FeatureCacheR27(data);var live=new FeatureCacheR27(placeholder)){
            var ref=ReplayEvaluatorR27.run(policy,f,data.draws,1,0,1001);
            double[] forecast=ReplayEvaluatorR27.predictNext(restored,live,1);
            assertFalse(ref.skipped[1000]);
            for(int j=0;j<10;j++)assertEquals(ref.lastProbs[j],forecast[j],0);
            for(int j=0;j<3;j++)assertEquals(ref.k3[3000+j],forecast[10+j],0);
            assertEquals(ref.act[1000]?1:0,forecast[13],0);
            assertTrue(new BirthGateR27(f,data.size()).checkCandidate(restored).ok);
        }
    }
    @Test public void counterfactualCreditUsesActualParentBinsAndExactBoundaryTies(){
        double[] base={.2,.17,.12,.12,.1,.09,.07,.06,.04,.03};
        int[] identity={0,1,2,3,4,5,6,7,8,9};
        int[] desired={0,1,5,3,4,2,6,7,8,9};
        int[] top=new int[10];double[] out=new double[10];
        int mask=pureOrder(base,identity,desired,out,top);
        // The fitted third rank is digit 6 but its bin ties digit 4.
        assertEquals((1<<0)|(1<<1)|(1<<3),mask);assertEquals(3,top[2]);
        assertEquals(.12,out[5],0);assertEquals(.09,out[2],0);
        double[] other={.03,.04,.06,.07,.09,.1,.12,.12,.17,.2};
        int[] reverse={9,8,6,7,5,4,3,2,1,0};
        int ranks=pureOrder(other,reverse,desired,out,top);
        assertEquals(4,top[2]);assertEquals((1<<0)|(1<<1)|(1<<5),ranks);
        var credit=new ResponseCreditR24();
        for(int i=0;i<160;i++){
            credit.advance(i+1);
            credit.post(i,7,1,.3,.01,.35,.39,.2);
        }
        assertFalse(credit.supported());
    }
    @Test public void pureInterventionsCanBeMeasuredButNeverAdmittedOrRestoredEvenNested(){
        var p=source(0.);
        var d=ReplayDatasetR27.synthetic(1100,806,null);
        try(var f=new FeatureCacheR27(d)){
            var gate=new BirthGateR27(f,d.size());
            for(String arm:new String[]{TIME,ORDER}){
                var probe=child(p,arm);
                for(var q:Arrays.asList(probe,probe.withAst(op("zscore",probe.ast),probe.meta))){
                    assertTrue(PolicyContractR30.controlOnly(q));
                    assertFalse(BirthGateR27.candidateContract(q).ok);
                    assertNotNull(gate.structuralProblemR24(q));
                    assertFalse(gate.checkCandidate(q).ok);
                    assertNotNull(ReplayEvaluatorR27.run(q,f,d.draws,1,0,d.size()));
                }
            }
            var live=child(p,OP);
            assertFalse(PolicyContractR30.controlOnly(live));assertTrue(BirthGateR27.candidateContract(live).ok);
        }
    }
}
