package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import java.nio.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionEvaluationR24.*;

public final class LossTape35Test {
    @Test public void actualFitBeforeAndAfterRestartMatchesEveryOriginalProbability() throws Exception{
        var data=ReplayDatasetR27.synthetic(3000,881,null);
        var s=SplitR27.of(data,null);
        try(var cache=new FeatureCacheR27(data);var c=new EvalContextR27(cache,s,null)){
            var spec=FormulaExecutionR24Test.spec(true,.02);
            var r=FormulaExecutionR24.evaluate(c,spec);
            var p=ReplayEvaluatorR27.selectTraceWithProbabilities(spec,c,r.tau);
            byte[] bytes=encodeReplay(r);
            var copy=decodeReplay(bytes,data.size(),s.trainFrom,s.selectTo,spec.position);
            assertArrayEquals(bytes,encodeReplay(copy));
            assertEquals(s.selectSize(),copy.trace.selectLossR35.length);
            int scored=0;
            for(int t=0;t<data.size();t++){
                double expected=t<s.selectFrom||t>=s.selectTo?Double.NaN:FusionStudyR30R1.realized(p,c,t);
                if(Double.isFinite(expected))scored++;
                assertEquals(expected,r.trace.lossR35(t),0);
                assertEquals(expected,copy.trace.lossR35(t),0);
            }
            assertTrue(scored>256);
            var train=ReplayEvaluatorR27.evaluateTrace(spec,c,SplitR27.TRAIN,r.tau,null);
            assertNull(train.selectLossR35);
            int off=bytes.length-160-8*s.selectSize();
            ByteBuffer.wrap(bytes).putDouble(off,-.45);
            assertThrows(IllegalStateException.class,()->decodeReplay(bytes,data.size(),s.trainFrom,s.selectTo,spec.position));
            ByteBuffer.wrap(bytes).putInt(off-4,0x7fffffff);
            assertThrows(IllegalStateException.class,()->decodeReplay(bytes,data.size(),s.trainFrom,s.selectTo,spec.position));
        }
    }

    @Test public void oldTapeLoadsButCannotInventAComparison() throws Exception{
        var data=ReplayDatasetR27.synthetic(2500,608,null);
        var s=SplitR27.of(data,null);
        try(var cache=new FeatureCacheR27(data);var c=new EvalContextR27(cache,s,null)){
            var spec=FormulaExecutionR24Test.spec(true,.02);
            var r=FormulaExecutionR24.evaluate(c,spec);
            r.trace.selectLossR35=null;
            byte[] legacy=encodeReplay(r);
            assertEquals(0x52325232,ByteBuffer.wrap(legacy).getInt());
            var copy=decodeReplay(legacy,data.size(),s.trainFrom,s.selectTo,spec.position);
            assertNull(copy.trace.selectLossR35);
            assertTrue(Double.isNaN(copy.trace.lossR35(s.selectTo-1)));
            assertArrayEquals(legacy,encodeReplay(copy));
        }
    }
}
