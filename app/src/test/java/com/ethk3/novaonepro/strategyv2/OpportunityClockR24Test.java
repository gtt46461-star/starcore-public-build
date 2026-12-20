package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.OpportunityClockR24.*;

public class OpportunityClockR24Test {
    private static double[] scores(int offset,double mass){
        double[] p=new double[10];Arrays.fill(p,(1-mass)/7.);
        for(int k=0;k<3;k++)p[k+offset]=mass/3;
        return p;
    }
    @Test public void learningIsConditionalOnAvailabilityAndTheClockOnlyAdvancesOnce(){
        int n=1700;
        var d=ReplayDatasetR27.synthetic(n,1551,null);var a=new Audit();
        var state=new OpportunityClockR24(a);var f=new Prediction();
        double[] proposed=new double[n*10];
        int swaps=0,reversal=0,unseen=0,priorDisagreements=0;
        for(int i=0;i<n;i++){
            if(i>0)state.settle(f,i<=680?7:1,i-1,i);
            double mass=.43+.14*(i%10)/10;
            System.arraycopy(scores(7,mass),0,proposed,10*i,10);
            int group=i>=601&&i<=679?1:0;
            state.decide(f,d,i,group,scores(0,mass),proposed);
            assertEquals(PairedClockR24Test.outcome(proposed,i),f.masks[f.selected]);
            if(i<50)assertFalse(f.acts[f.selected]);
            if(i>=100&&i<600&&f.selected==1)swaps++;
            if(group==1){
                // Six settled disagreements are required. Number of
                // elapsed periods is not support for a change of ranking.
                if(priorDisagreements<6&&f.selected!=0)unseen++;
                if(f.acts[1]&&f.valid[1]&&f.masks[1]!=f.masks[0])priorDisagreements++;
            }
            if(i>1000&&f.selected==0&&f.acts[0])reversal++;
        }
        String report=swaps+"/"+reversal+"/"+unseen+" "+Arrays.toString(a.used)+Arrays.toString(a.sampled);
        assertTrue(report,swaps>80);
        assertTrue(report,reversal>100);
        assertEquals(report,0,unseen);
        assertEquals(n,a.scored);assertEquals(n-1,a.settled);
        assertEquals(a.act,a.referenceAct);assertTrue(a.saved>0&&a.lost>0);
        assertEquals(99L*(a.hits-a.referenceHits)-30L*(a.act-a.referenceAct),
                99L*(a.saved-a.lost)+a.timeTenths);
        assertThrows(IllegalArgumentException.class,()->state.settle(f,2,n-1,n-1));
        state.settle(f,2,n-1,n);
        assertThrows(IllegalArgumentException.class,()->state.settle(f,2,n-1,n));
        state.clear();state.decide(f,d,0,0,scores(0,.44),proposed);
        assertEquals(0,f.selected);assertFalse(f.acts[0]);
    }
    @Test public void canLearnTimingWithoutSwappingAnyDigits(){
        int n=1040;
        var d=ReplayDatasetR27.synthetic(n,831,null);
        var a=new Audit();var state=new OpportunityClockR24(a);var f=new Prediction();
        double[] proposed=new double[n*10];
        for(int i=0;i<n;i++){
            if(i>0)state.settle(f,(i-1)%10<3?1:9,i-1,i);
            double mass=.34+.04*(i%10);
            System.arraycopy(scores(0,1.04-mass),0,proposed,10*i,10);
            state.decide(f,d,i,0,scores(0,mass),proposed);
            assertEquals(7,f.masks[f.selected]);
        }
        assertTrue(a.used[2]>150);
        assertEquals(0,a.used[1]+a.used[3]);assertEquals(0,a.saved+a.lost);
        assertTrue(a.hits>a.referenceHits&&a.timeTenths>0);
    }
    @Test public void decisionTimestampAndActionCountMatchTheActualRootReadout(){
        int n=1463;var d=ReceiptMatrixR24Test.mixed(n,458,-1,112);
        var x=new SwitchTreeR24Test.Fixture(n,99);var a=new Audit();
        var b=new BoundaryRankR24.Audit();
        var node=op(OP,leaf(ReceiptMatrixR24.ORBIT,1),leaf(ReceiptMatrixR24.TRANSITION,3));
        var spec=new PolicySpecR27(node,1,PolicySpecR27.Rule.SCORE_QUANTILE,0,RATE,1,false,0,0,
                IdeaFamilyR27.meta("I05",BoundaryStudyR24.OP,1,42,"matrix"));
        double[] out=new double[10*n];
        try(var left=ScopedScoresR31.legacy(x.a);var right=ScopedScoresR31.legacy(x.b)){
            BoundaryRankR24.fill(d,1,left,right,d.draws,n,out,BoundaryRankR24.Cut.FULL,b,true,null,true,a);
        }
        assertEquals(n,a.scored);assertEquals(b.settled,a.settled);
        assertTrue(b.cleared>0&&b.expired>0&&b.late>0);
        assertEquals(99L*(a.hits-a.referenceHits)-30L*(a.act-a.referenceAct),99L*(a.saved-a.lost)+a.timeTenths);
        assertTrue(ReplayEvaluatorR27.nativeProbabilityR24(node));
        // Complete consecutive data: all but the final ticket have settled.
        d=ReplayDatasetR27.synthetic(n,7723,null);a=new Audit();
        try(var left=ScopedScoresR31.legacy(x.a);var right=ScopedScoresR31.legacy(x.b)){
            BoundaryRankR24.fill(d,1,left,right,d.draws,n,out,BoundaryRankR24.Cut.FULL,null,true,null,true,a);
        }
        try(var data=ScopedScoresR31.legacy(out)){
            var actual=ReplayEvaluatorR27.runScopedR31(spec,data,d,d.draws,1,0,n);
            int acts=0,hits=0;
            for(int i=0;i<n-1;i++)if(actual.act[i]){acts++;hits+=actual.hit[i];}
            assertTrue(acts>0);assertEquals(acts,a.act);assertEquals(hits,a.hits);
        }
        var old=spec.withAst(op(PairedClockR24.OP,node.kids[0],node.kids[1]),spec.meta);
        assertEquals(new FormulaMechanismR24(spec).strategy,new FormulaMechanismR24(old).strategy);
        assertNotEquals(old.policyHash(),spec.policyHash());
    }
}
