package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class LearningStepsR24Test {
    @Test public void neverInfersLearningFromAnOperatorNameOrACacheHit(){
        var d=ReplayDatasetR27.synthetic(1804,98,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var s=new PolicySpecR27(op(EpisodeRankR24.GUARDED,leaf("crosscond",2)),
                    1,PolicySpecR27.Rule.SCORE_QUANTILE,0,.3,1,false,0,0,
                    IdeaFamilyR27.meta("I05",EpisodeStudyR24.OP,1,42,"evidence"));
            var audit=new EpisodeRankR24.Audit();
            int end=c.split.trainTo;
            try(var values=c.borrowScoresR24(s.withAst(s.ast.kids[0],s.meta),end)){
                EpisodeRankR24.fill(d,s.position,values,c.labels,end,new double[10*end],
                        EpisodeRankR24.Cut.FULL,audit,true,null);
            }
            var cold=FormulaExecutionR24.evaluate(c,s);
            assertTrue(audit.settled>0);assertEquals(0,cold.trace.fittedSamplesR24);
            assertEquals(audit.settled,cold.trace.changedTrainingStepsR24);
            assertTrue(FormulaExecutionR24.measure(c,s,1,cold.trace).trained());
            c.scores(s);
            var hot=FormulaExecutionR24.evaluate(c,s);
            assertEquals(cold.trace.changedTrainingStepsR24,hot.trace.changedTrainingStepsR24);
            assertEquals(FormulaExecutionR24.measure(c,s,1,cold.trace).proof,
                         FormulaExecutionR24.measure(c,s,1,hot.trace).proof);
            var constant=s.withAst(op(EpisodeRankR24.OP,op("mul",leaf("crosscond",2),constant(0))),s.meta);
            var actual=FormulaExecutionR24.evaluate(c,constant);
            assertEquals(0,actual.trace.changedTrainingStepsR24);
            assertFalse(FormulaExecutionR24.measure(c,constant,1,actual.trace).trained());
            assertFalse(LearningStepsR24.measuring());
        }
    }
    @Test public void oneStepCanChangeManyModelsWithoutCountingMultiplePeriods(){
        var d=ReplayDatasetR27.synthetic(1804,421,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var s=RetiredQuestionR24Test.base(.25);
            s=s.withAst(op(EpisodeRankR24.OP,s.ast),s.meta);
            try(var log=LearningStepsR24.begin(c,s)){
                LearningStepsR24.observed(-1);LearningStepsR24.observed(c.split.trainTo);
                assertEquals(0,log.count());
                for(int i=0;i<1200;i++)LearningStepsR24.observed(233);
                assertEquals(1,log.count());
                var sample=FormulaExecutionR24.evaluate(c,s);
                assertTrue(sample.trace.changedTrainingStepsR24<=c.split.trainSize());
                assertTrue(sample.trace.changedTrainingStepsR24>500);assertEquals(1,log.count());
            }
            assertFalse(LearningStepsR24.measuring());
        }
    }
}
