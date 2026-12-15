package com.ethk3.novaonepro.strategyv2;
import org.junit.Test;
import java.util.*;
import java.io.IOException;
import static org.junit.Assert.*;

public class FormulaExecutionR24Test {
    static PolicySpecR27 spec(boolean train,double lr){
        return new PolicySpecR27(PolicyAstR27.op("add",PolicyAstR27.leaf("trans1"),
                PolicyAstR27.op("zscore",PolicyAstR27.leaf("family",12))),
                3,PolicySpecR27.Rule.QUANTILE,0,.2,1,train,lr,.01,null);
    }
    @Test public void realFitThenEvaluationResumesWithSameIdentity() throws Exception {
        var d=ReplayDatasetR27.synthetic(2600,3316,null);
        try(var f=new FeatureCacheR27(d);var ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var policy=spec(true,.02);
            var result=FormulaExecutionR24.evaluate(ctx,policy);
            assertEquals(ctx.temperature(policy),result.tau,0);
            var r=FormulaExecutionR24.measure(ctx,policy,7,result.trace);
            assertNotNull(r);assertTrue(r.trained());assertTrue(r.used());assertTrue(r.fit>0&&r.changed>0);
            assertTrue(r.acts>0&&r.scored<=ctx.split.selectSize());
            assertEquals(d.issues[ctx.split.trainTo-1],r.cut);assertEquals(d.issues[ctx.split.selectTo-1],r.last);
            assertTrue(r.last.compareTo(d.issues[ctx.split.holdoutFrom])<0);
            byte[] bytes=EvolutionEvaluationR24.encodeReplay(result);
            var copy=EvolutionEvaluationR24.decodeReplay(bytes,d.size(),ctx.split.trainFrom,ctx.split.selectTo,3);
            var restored=FormulaExecutionR24.measure(ctx,policy,7,copy.trace);
            assertEquals(r.proof,restored.proof);
            var old=ctx.selectTrace(policy,result.tau);
            assertNull(FormulaExecutionR24.measure(ctx,policy,7,old));
            assertArrayEquals(old.bias,result.trace.bias,0);
            assertArrayEquals(old.k3,result.trace.k3);
            assertArrayEquals(old.act,result.trace.act);
            assertArrayEquals(old.pHit,result.trace.pHit,0);
            assertThrows(IOException.class,()->EvolutionEvaluationR24.decodeReplay(Arrays.copyOf(bytes,bytes.length-1),
                    d.size(),ctx.split.trainFrom,ctx.split.selectTo,3));
        }
    }
    @Test public void executedFixedControlIsNotTrained(){
        var d=ReplayDatasetR27.synthetic(2600,1804,null);
        try(var f=new FeatureCacheR27(d);var ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var p=spec(false,0);
            var result=FormulaExecutionR24.evaluate(ctx,p);
            var r=FormulaExecutionR24.measure(ctx,p,2,result.trace);
            assertFalse(r.trained());assertTrue(r.used());assertEquals(0,r.changed);
            result.trace.changedTrainingStepsR24=d.size();
            assertThrows(IllegalStateException.class,()->FormulaExecutionR24.measure(ctx,p,2,result.trace));
        }
    }
}
