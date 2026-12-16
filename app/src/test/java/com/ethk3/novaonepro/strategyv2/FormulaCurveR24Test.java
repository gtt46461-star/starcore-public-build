package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.FormulaCurveR24.*;
import static org.junit.Assert.*;

public class FormulaCurveR24Test {
    @Test public void everyLengthAndBoundaryKeepsSkippedAndPassDistinct(){
        Random random=new Random(555);
        for(int n=1;n<=513;n++){
            int offset=n%7;
            var trace=new ReplayEvaluatorR27.Trace(n+offset+5,0,n+offset,2,1);
            int[] expect=new int[n];
            for(int j=0;j<n;j++){
                int k=j+offset,v=expect[j]=random.nextInt(4);
                trace.skipped[k]=v==GAP;
                trace.act[k]=v>=MISS;
                trace.hit[k]=(byte)(v==HIT?1:0);
            }
            byte[] raw=pack(trace,offset,offset+n);
            assertEquals((n+3)/4,raw.length);
            Outcomes decoded=new Outcomes(n,raw);
            for(int j=0;j<n;j++)assertEquals(expect[j],decoded.code(j));
            var score=ReplayScoreR27.of(SplitR27.SELECT,trace,offset,offset+n);
            assertEquals(score.nSched-score.skippedGap,decoded.scored);
            assertEquals(score.nAct,decoded.acts);
            assertEquals(score.hits,decoded.hits);
            assertEquals(score.maxLosingStreak,decoded.worst);
            if(n%4!=0){
                byte[] altered=raw.clone();
                altered[altered.length-1]|=(byte)0x80;
                final int count=n;
                assertThrows(IllegalArgumentException.class,()->new Outcomes(count,altered));
            }
        }
        assertThrows(IllegalArgumentException.class,()->new Outcomes(5,new byte[1]));
        assertThrows(IllegalArgumentException.class,()->new Outcomes(0,new byte[0]));
        assertThrows(IllegalArgumentException.class,()->new Outcomes(MAX_COUNT+1,new byte[MAX_COUNT/4+1]));
    }

    @Test public void trainingAndConfirmationCanNeverAlterSelectionBits(){
        var tr=new ReplayEvaluatorR27.Trace(60,2,48,4,1);
        for(int i=2;i<48;i++){
            tr.skipped[i]=false;tr.act[i]=true;
            tr.hit[i]=(byte)(i%3==0?1:0);
        }
        byte[] expected=pack(tr,15,48);
        for(int i=0;i<60;i++)if(i<15||i>=48){tr.skipped[i]=!tr.skipped[i];tr.act[i]=false;tr.hit[i]=-1;}
        assertArrayEquals(expected,pack(tr,15,48));
        assertThrows(IllegalArgumentException.class,()->pack(tr,15,49));
        assertThrows(IllegalArgumentException.class,()->pack(tr,1,48));
        tr.hit[22]=-1;
        assertThrows(IllegalArgumentException.class,()->pack(tr,15,48));
    }

    @Test public void ownerWritesOneSharedIntervalAndAnIndependentTraceForEachExecutedChild(){
        var data=ReplayDatasetR27.synthetic(3200,9399,new int[]{2033,2051});
        try(var cache=new FeatureCacheR27(data);var ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            var sink=new StoreR27.EvolutionSink("TEST","");
            Set<String> owners=new HashSet<>();
            Set<String> intervals=new HashSet<>();
            for(double rate:new double[]{.1,.3,.5}){
                var policy=FormulaExecutionR24Test.spec(true,.02).withSelector(3,PolicySpecR27.Rule.QUANTILE,0,rate,null);
                var trace=FormulaExecutionR24.evaluate(ctx,policy).trace;
                var owner=FormulaExecutionR24.measure(ctx,policy,4,trace);
                sink.development(ctx,policy,4,trace);
                assertTrue(owners.add(owner.proof));
                var op=sink.batch.ops.get(sink.batch.ops.size()-1);
                assertTrue(op.sql.contains(SERIES));
                assertEquals(owner.proof,op.args[0]);
                intervals.add((String)op.args[1]);
                assertEquals(ctx.split.selectSize(),op.args[2]);
                assertArrayEquals(pack(trace,ctx.split.selectFrom,ctx.split.selectTo),(byte[])op.args[3]);
                var tape=new Outcomes(ctx.split.selectSize(),(byte[])op.args[3]);
                tape.checkAgainst(owner);
                assertEquals(owner.hits,tape.hits);
                assertEquals(owner.acts,tape.acts);
                assertEquals(owner.scored,tape.scored);
                assertTrue(tape.acts>0);
                trace.changedTrainingStepsR24=-1;
                int count=sink.batch.ops.size();
                sink.development(ctx,policy,4,trace);
                assertEquals(count,sink.batch.ops.size());
            }
            assertEquals(7,sink.batch.ops.size());
            assertEquals(1,intervals.size());
            var scope=sink.batch.ops.get(1);
            assertTrue(scope.sql.contains(INTERVAL));
            assertEquals(intervals.iterator().next(),scope.args[0]);
            assertArrayEquals(Arrays.copyOfRange(data.issues,ctx.split.selectFrom,ctx.split.selectTo),
                    ((String)scope.args[1]).split("\n"));
        }
    }
}
