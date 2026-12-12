package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.*;
import static com.ethk3.novaonepro.r952.OptimizerR24Test.*;
import static com.ethk3.novaonepro.r952.ResearchTrainingHookRegistryR952.*;
import static org.junit.Assert.*;

public final class TrainingEvidenceR24Test {
    @Test public void threeExpiredLeasesCannotAdvanceTheNumericalCursor(){
        Dataset d=sample(ModelKind.SOFTMAX_LINEAR,300,1);
        State s=start(d);
        while(s.optimizerSteps()<1)step(d,s);
        byte[] previous=checkpoint(d,s);
        MemoryBudgetCP4 memory=new MemoryBudgetCP4(4000000);
        for(int i=0;i<3;i++){
            assertThrows(DevelopmentProductionCP12.Wait.class,()->prepareNumericsCP9(d,previous,System.nanoTime()-1,memory));
            assertEquals(0,memory.used());
            assertArrayEquals(previous,checkpoint(d,restore(d,previous)));
        }
        assertThrows(IllegalStateException.class,()->new TrainingEvidenceR24.Slice("a","b",1,1,0,0,false));
        try(PreparedNumericsCP9 run=prepareNumericsCP9(d,previous,Long.MAX_VALUE,memory)){
            assertTrue(run.complete());assertTrue(run.progress.work>0);
            assertNotEquals(run.progress.before,run.progress.after);
            assertEquals(1,run.progress.start);assertEquals(40,run.progress.end);
            assertArrayEquals(checkpoint(d,finished(d,false)),run.checkpoint());
            TrainingEvidenceR24.Fit fit=run.evidence(run.model(H));
            assertNotEquals(fit.initial,fit.weights);
            assertEquals(40,fit.gradients);assertEquals(Long.valueOf(10L),fit.selected);
            assertEquals(0,fit.teacher);assertEquals(0,fit.nodes);
        }
        assertEquals(0,memory.used());
    }
    @Test public void reportReopensUsingTheOriginalJsonCodec(){
        MemoryBudgetCP4 memory=new MemoryBudgetCP4(8192);
        assertTrue(memory.rememberR24("row",new Object(),640));
        assertNotNull(memory.lookupR24("row",Object.class));
        assertNull(memory.lookupR24("miss",Object.class));
        String result=com.ethk3.novaonepro.strategyv2.JsonR27.write(TrainingEvidenceR24.reuse(memory));
        assertEquals("[640,1,1,1,0]",result);
        assertEquals(TrainingEvidenceR24.reuse(memory),com.ethk3.novaonepro.strategyv2.JsonR27.parse(result));
        memory.trimReusableR24();
        assertEquals("[0,0,1,1,1]",com.ethk3.novaonepro.strategyv2.JsonR27.write(TrainingEvidenceR24.reuse(memory)));
    }
    private static Dataset fixed(){
        List<Row> rows=new ArrayList<>();String issue="202410010001";
        boolean[] present=new boolean[10];Arrays.fill(present,true);
        for(int i=0;i<420;i++){
            if(i==300)issue=TargetIssueResolver.next(issue).targetIssue;
            double[] x=new double[10];x[i%10]=1;
            rows.add(new Row(issue,H,x,present,1+i%10));
            if(i<419)issue=TargetIssueResolver.next(issue).targetIssue;
        }
        Modern shape=new Modern(ModelKind.FIXED_GRAPH,CandidateAstR952.Family.RULE,10,0,0,300,61,issue,H,H,H,H,
                new double[0],new double[0],new double[0],new int[0],new double[0],new int[0],new int[0],
                new double[0],Collections.emptyList());
        return new Dataset(shape,H,H,Collections.emptyList(),Collections.emptyList(),rows,300);
    }
    @Test public void fixedScoresAreObservationsNotParameterUpdates(){
        Dataset d=fixed();State s=finished(d,true);
        TrainingEvidenceR24.Fit fit=new TrainingEvidenceR24.Fit(d,s,finish(d,s,H));
        assertEquals(120,fit.hits);assertEquals(300,fit.train);
        assertEquals(fit.initial,fit.weights);
        assertEquals(0,fit.steps);assertEquals(0,fit.teacher);assertEquals(0,fit.splits);
        assertEquals(0,fit.gradients);assertEquals(1,fit.best);
    }
}
