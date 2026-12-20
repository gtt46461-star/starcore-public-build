package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24Test.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24.OFFSET;

public class RuleProgramR24Test {
    static PolicySpecR27 root(){
        return spec(path(OFFSET));
    }
    static PolicySpecR27 policy(RuleProgramR24 program){
        var p=root();return p.withProgram(program,.3,p.meta);
    }
    @Test public void identityCoversTheRuleWithoutClaimingANewPredictionFamily(){
        var p=policy(golden());
        var q=policy(new RuleProgramR24(compare(MIDPOINT,5,15,16),TAKE,WAIT));
        assertTrue(PolicyContractR30.violations(p).toString(),PolicyContractR30.violations(p).isEmpty());
        assertNotEquals(p.policyHash(),q.policyHash());
        assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
        assertEquals(p.policyHash(),p.withUpdater(0,0,p.meta).policyHash());
        assertEquals(p.program.toString(),p.withMeta(null).program.toString());
        assertEquals(p.program.toString(),p.withAst(path(TrajectoryTreeR24.ENCOUNTER),null).program.toString());
        assertEquals(p.program.toString(),p.withSelector(3,p.rule,0,.30,null).program.toString());
        assertNull(p.withSelector(3,PolicySpecR27.Rule.ALWAYS,0,1,null).program);
        assertNotEquals(FormulaIdentityR341.programR24(p),FormulaIdentityR341.programR24(q));
        assertEquals(new FormulaMechanismR24(p).idea,new FormulaMechanismR24(root()).idea);
        assertEquals(new FormulaMechanismR24(p).strategy,new FormulaMechanismR24(q).strategy);
        assertTrue(p.describeZh().contains("否则"));
        assertThrows(IllegalArgumentException.class,()->PolicySpecR27.parse(
                p.fullJson().replace("CONDITIONAL","ALWAYS")));
        assertThrows(IllegalArgumentException.class,()->PolicySpecR27.parse(
                root().fullJson().replace("SCORE_QUANTILE","CONDITIONAL")));
    }
    @Test public void redundantAndCorruptProgramsDoNotReachTheEvaluator(){
        int a=compare(TEST,3,5,0),b=compare(GEOMETRIC,5,6,3);
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(a,WAIT,WAIT));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(a,b,TAKE,WAIT,b,TAKE,WAIT));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(a,a,WAIT,TAKE,WAIT));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(a,WAIT));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(a,TAKE,WAIT,WAIT));
        assertThrows(IllegalArgumentException.class,()->new RuleProgramR24(0,TAKE,WAIT));
        assertThrows(IllegalArgumentException.class,()->parse(Arrays.asList((double)a,-1,-2)));
        assertThrows(IllegalArgumentException.class,()->compare(MIDPOINT,3,4,3));
        assertThrows(IllegalArgumentException.class,()->compare(TEST,3,4,2));
    }
    static double[] forecast(double mass){
        double[] p=new double[10];Arrays.fill(p,0,3,mass/3);Arrays.fill(p,3,10,(1-mass)/7);
        return p;
    }
    @Test public void snapshotHasExactlyTheSameIssueClockIncludingLateAndMissingObservations(){
        var p=policy(new RuleProgramR24(compare(TEST,5,15,0),TAKE,WAIT));
        var a=new ReplayEvaluatorR27.SelectorStateR31(p);
        var b=new ReplayEvaluatorR27.SelectorStateR31(p);
        for(int i=0;i<50;i++)assertFalse(a.step(i,.36,forecast(.36)));
        assertTrue(a.step(50,.56,forecast(.56)));
        assertFalse(a.step(51,.33,forecast(.33)));
        b.restore((Map<?,?>)JsonR27.parse(JsonR27.write(a.snapshot())));
        for(int t=52;t<315;t++){
            double v=.35+(t%24)/100.;
            assertEquals(a.step(t,v,forecast(v)),b.step(t,v,forecast(v)));
        }
        assertEquals(JsonR27.write(a.snapshot()),JsonR27.write(b.snapshot()));
        assertFalse(b.step(620,.95,forecast(.95)));
        assertThrows(IllegalArgumentException.class,()->b.step(620,.95,forecast(.95)));
        assertThrows(IllegalArgumentException.class,()->b.step(621,.95));
        assertThrows(IllegalArgumentException.class,()->b.step(621,.95,forecast(.4)));
        var different=new ReplayEvaluatorR27.SelectorStateR31(policy(golden()));
        assertThrows(IllegalArgumentException.class,()->different.restore((Map<?,?>)JsonR27.parse(JsonR27.write(b.snapshot()))));
    }
    @Test public void identicalPredictionsButIndependentRulesOnReplayAndAtTheLiveBoundary(){
        var d=ReceiptMatrixR24Test.mixed(1800,890,-1,78241);
        var x=policy(new RuleProgramR24(compare(TEST,5,15,0),TAKE,WAIT));
        var y=policy(new RuleProgramR24(compare(TEST,5,15,0),WAIT,TAKE));
        try(var f=new FeatureCacheR27(d)){
            var a=ReplayEvaluatorR27.run(x,f,d.draws,1,0,d.size());
            var b=ReplayEvaluatorR27.run(y,f,d.draws,1,0,d.size());
            assertArrayEquals(a.skipped,b.skipped);assertArrayEquals(a.k3,b.k3);
            assertArrayEquals(a.pActual,b.pActual,0);assertArrayEquals(a.pHit,b.pHit,0);
            int onlyA=0,onlyB=0;
            for(int t=0;t<d.size();t++){
                assertFalse(a.act[t]&&b.act[t]);if(a.act[t])onlyA++;if(b.act[t])onlyB++;
            }
            assertTrue(onlyA+" "+onlyB,onlyA>10&&onlyB>10);
            var partial=ReplayEvaluatorR27.run(x,f,d.draws,1,1400,d.size());
            for(int t=1400;t<d.size();t++)assertEquals(a.act[t],partial.act[t]);
            var next=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(x.fullJson()),f,1);
            for(int j=0;j<10;j++)assertEquals(a.lastProbs[j],next[j],0);
            assertEquals(a.act[d.size()-1]?1:0,next[13],0);
        }
    }
}
