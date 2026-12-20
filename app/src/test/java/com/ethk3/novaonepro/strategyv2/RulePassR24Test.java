package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

public class RulePassR24Test {
    static PolicySpecR27 alternate(PolicySpecR27 p,int j){
        var split=RuleProgramR24.compare(RuleProgramR24.TEST,8,j,0);
        return p.withProgram(new RuleProgramR24(split,-2,-1),.3,p.meta);
    }
    private static void same(Trace a,Trace b){
        assertEquals(a.from,b.from);assertEquals(a.to,b.to);
        assertEquals(a.position,b.position);assertEquals(a.temperature,b.temperature,0);
        assertArrayEquals(a.bias,b.bias,0);assertArrayEquals(a.k3,b.k3);
        assertArrayEquals(a.act,b.act);assertArrayEquals(a.skipped,b.skipped);
        assertArrayEquals(a.hit,b.hit);assertArrayEquals(a.pHit,b.pHit,0);
        assertArrayEquals(a.pActual,b.pActual,0);assertArrayEquals(a.u,b.u,0);
        if(a.probabilityRows!=null){
            assertNotNull(b.probabilityRows);
            for(int i=0;i<a.to;i++)assertArrayEquals(a.probabilityRows[i],b.probabilityRows[i],0);
        }
        for(int i=a.to;i<a.act.length;i++){
            assertTrue(b.skipped[i]);assertFalse(b.act[i]);
            if(b.probabilityRows!=null)assertNull(b.probabilityRows[i]);
        }
    }
    @Test public void scopedScoresGiveIndependentSelectorsExactlyTheColdAnswers(){
        var d=ReplayDatasetR27.synthetic(3400,617018,null);
        var split=SplitR27.of(d,null);assertTrue(split.holdoutAvailable);
        var p=new PolicySpecR27(leaf("crosscond",3),2,PolicySpecR27.Rule.SCORE_QUANTILE,
                0,.3,.75,false,.01,.001,null);
        var q=alternate(p,ChoiceGeometryR24.END-1);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null)){
            for(boolean train:new boolean[]{true,false}){
                var in=new RulePassR24(c,p,.75,train);
                try(in){
                    Trace a=in.apply(p),b=in.apply(q),again=in.apply(p);
                    int end=train?split.trainTo:split.selectTo;
                    assertEquals(end,a.to);assertEquals(end,b.to);assertEquals(3,in.uses());
                    assertFalse(Arrays.equals(a.act,b.act));
                    same(train?ruleTrainR24(p,c,.75,end):c.selectTrace(p,.75),a);
                    same(train?ruleTrainR24(q,c,.75,end):c.selectTrace(q,.75),b);
                    same(a,again);assertNotSame(a.hit,again.hit);assertNotSame(a.bias,again.bias);
                    assertNotSame(a.act,b.act);assertNotSame(a.k3,b.k3);
                }
                in.close();
                assertThrows(IllegalStateException.class,()->in.apply(q));
            }
        }
    }
    @Test public void mismatchesHaveNoAccessAndCannotSpendASelectorOrOpenAHoldout(){
        var d=ReplayDatasetR27.synthetic(2600,61618,null);var s=SplitR27.of(d,null);
        var p=new PolicySpecR27(leaf("crosscond",3),2,PolicySpecR27.Rule.SCORE_QUANTILE,
                0,.3,1,false,0,0,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,null);var loan=new RulePassR24(c,p,1,false)){
            for(var q:new PolicySpecR27[]{p.withUpdater(.001,0,null),p.withUpdater(0,.001,null),
                    p.withAst(leaf("crosscond",4),null),p.withSelector(1,p.rule,0,.3,null),
                    new PolicySpecR27(p.ast,2,p.rule,0,.3,1,true,0,0,null),
                    new PolicySpecR27(p.ast,2,p.rule,0,.3,.5,false,0,0,null)})
                assertThrows(IllegalArgumentException.class,()->loan.apply(q));
            for(double tau:new double[]{Double.NaN,Double.POSITIVE_INFINITY,0,-1})
                assertThrows(IllegalArgumentException.class,()->new RulePassR24(c,p,tau,false));
            assertEquals(0,loan.uses());
            assertEquals(s.selectTo,loan.apply(p).to);assertEquals(1,loan.uses());
        }
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,s,d.draws.clone())){
            assertThrows(IllegalArgumentException.class,()->new RulePassR24(c,p,1,true));
        }
    }
}
