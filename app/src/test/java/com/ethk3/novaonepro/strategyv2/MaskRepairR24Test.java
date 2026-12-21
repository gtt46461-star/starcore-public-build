package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;
import static com.ethk3.novaonepro.strategyv2.MaskRepairR24.*;

/** Mathematical controls only. No model score is inferred from these rows. */
public final class MaskRepairR24Test {
    private static List<Example> panel(int offset,boolean reverse){
        var rows=new ArrayList<Example>();
        int first=ChoiceGeometryR24.FIRST+offset,second=ChoiceGeometryR24.BANDS+offset;
        // Independent products have zero marginal effect on each axis.
        // Original waits and original takes depend on different products.
        for(int part=0;part<2;part++)for(int r=0;r<25;r++)
            for(int a=0;a<2;a++)for(int i=0;i<16;i++){
                double[] x=new double[N];Arrays.fill(x,.1);
                x[first]=(i&1)==0?.08:.12;x[second]=(i&2)==0?.08:.12;
                x[first+1]=(i&4)==0?.08:.12;x[second+1]=(i&8)==0?.08:.12;
                boolean left=(x[first]==x[second])^(reverse&&part==1);
                boolean right=(x[first+1]==x[second+1])^(reverse&&part==1);
                int wins=a==0?left?21:5:right?12:1;
                rows.add(new Example(x,r<wins?1:0,a==1));
            }
        return rows;
    }
    private static Map<String,Object> plan(int n){
        var p=new LinkedHashMap<String,Object>();p.put("comparisons",1151);p.put("available",n);return p;
    }
    @Test public void independentClockCorrectionsNeedAnUntouchedRegion(){
        Set<String> trees=new HashSet<>();
        for(int offset:new int[]{0,4,9}){
            var rows=panel(offset,false);var p=plan(rows.size());
            var program=learn(rows,0,p);
            assertNotNull(JsonR27.write(p),program);assertTrue(program.anchored());
            assertEquals(1151L+QUESTIONS,p.get("comparisons"));
            assertTrue(trees.add(program.toString()));assertEquals(2,program.depth());
            p.put("code",program.code());
            var copy=InductionReadbackR24.row(JsonR27.parse(JsonR27.write(p)));
            var code=RuleProgramR24.parse(copy.get("code"));
            assertTrue(MaskRepairR24.describe(copy).contains("新增 100 次，减少 100 次"));
            assertThrows(IllegalStateException.class,()->code.choose(rows.get(0).inputs));
            for(var r:rows){
                int i=ChoiceGeometryR24.FIRST+offset,j=ChoiceGeometryR24.BANDS+offset;
                boolean left=r.inputs[i]==r.inputs[j],right=r.inputs[i+1]==r.inputs[j+1];
                assertEquals(left==right?left:r.act,code.choose(r.inputs,r.act));
            }
            var ledger=InductionReadbackR24.row(copy.get(MaskRepairR24.KEY));
            ledger.put("opened",101);
            assertThrows(IllegalStateException.class,()->MaskRepairR24.describe(copy));
        }
    }
    @Test public void reversedAndUnavailableEffectsCannotJustifyAnyChange(){
        var rows=panel(3,true);var p=plan(rows.size());
        assertNull(learn(rows,0,p));
        assertTrue(MaskRepairR24.describe(InductionReadbackR24.row(JsonR27.parse(
                JsonR27.write(p)))).contains("未通过"));
        for(var r:rows)Arrays.fill(r.inputs,Double.NaN);
        assertNull(learn(rows,0,plan(rows.size())));
        assertNull(learn(rows.subList(0,90),0,plan(90)));
        assertEquals(0,evidence(20,19,90,88,false),0);
        assertEquals(0,evidence(60,55,21,18,false),0);
        assertEquals(0,evidence(60,2,60,30,true),0);
    }
    @Test public void payingForOneSetCannotHideAHarmfulChangeInTheOther(){
        assertEquals(false,changeRow(100,34,100,0).get(4));
        assertEquals(false,changeRow(100,90,100,30).get(4));
        assertEquals(true,changeRow(100,35,100,29).get(4));
        assertEquals(false,changeRow(0,0,0,0).get(4));
        assertThrows(IllegalStateException.class,()->detail(Arrays.asList(5,6,0,0,true),true));
        assertThrows(IllegalStateException.class,()->detail(Arrays.asList(100,34,100,0,true),false));
    }
    @Test public void normalSliceRunsTheStudyAndSmallSliceDefersBeforeReadingThePriorReplay(){
        var data=OrbitMemoryR24Test.planted(5000);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var stats=ActionRepairR24Test.rejection(c,true);
            var original=RuleStudyR24.carry(stats,c,2,RetiredQuestionR24Test.BUILD);
            var cfg=new EvolutionLoopR27.Config();
            var paid=new CreationBudgetR31(cfg.seed,cfg.creationCostUnits,cfg.creationSliceUnits);
            var next=new LinkedHashMap<String,Object>();next.put(RuleStudyR24.PREVIOUS,original);
            var trial=RuleStudyR24.propose(c,2,paid,next);
            var plan=InductionReadbackR24.row(next.get(RuleStudyR24.KEY));
            assertTrue(plan.containsKey("verifiedExecution"));
            assertNotEquals("BUDGET_WAIT",plan.get("state"));
            assertTrue(plan.containsKey(MaskRepairR24.KEY));
            assertTrue(MaskRepairR24.describe(InductionReadbackR24.row(
                    JsonR27.parse(JsonR27.write(plan)))).contains("局部调整"));
            long units=ResearchSignalR24.number(plan.get("units"));
            long extra=ResearchSignalR24.number(plan.getOrDefault("freeControlUnits",0));
            assertEquals(units+extra,paid.spentThisGeneration());
            if(trial!=null)assertNotNull(RuleStudyR24.admitted(next,trial,c,2,paid));
            assertEquals(units+extra,paid.spentThisGeneration());
            // Check the two separate failure boundaries against the
            // actual list of individual passes. A slice can legitimately
            // be smaller than the price of the entire job.
            var steps=(List<?>)plan.get("operations");
            long high=0L,sum=0L;
            for(Object step:steps){
                long q=ResearchSignalR24.number(step);assertTrue(q>0);
                high=Math.max(high,q);sum=Math.addExact(sum,q);
            }
            assertEquals(units,sum);assertEquals(ResearchSignalR24.number(plan.get("peakUnits")),high);
            assertTrue(high<units);
            for(var constrained:new CreationBudgetR31[]{
                    new CreationBudgetR31(cfg.seed,cfg.creationCostUnits,high-1),
                    new CreationBudgetR31(cfg.seed,units-1,high)}){
                var delayed=new LinkedHashMap<String,Object>();delayed.put(RuleStudyR24.PREVIOUS,original);
                assertNull(RuleStudyR24.propose(c,2,constrained,delayed));
                var prior=InductionReadbackR24.row(delayed.get(RuleStudyR24.KEY));
                assertEquals("BUDGET_WAIT",prior.get("state"));
                assertFalse(prior.containsKey("verifiedExecution"));
                assertEquals(0,constrained.spentThisGeneration());
            }
            var exactly=new CreationBudgetR31(cfg.seed,units+extra,high);
            var again=new LinkedHashMap<String,Object>();again.put(RuleStudyR24.PREVIOUS,original);
            var replay=RuleStudyR24.propose(c,2,exactly,again);
            assertEquals(trial==null?null:trial.fullJson(),replay==null?null:replay.fullJson());
            assertEquals(units+extra,exactly.spentThisGeneration());
            assertEquals(JsonR27.write(plan),JsonR27.write(again.get(RuleStudyR24.KEY)));
        }
    }
    @Test public void registeredDecisionIsReadBeforeTheCurrentIssueAndSurvivesRestart(){
        // The test compares identical masks even though the declared
        // coverage on the conditional derivative is very different.
        var rule=new RuleProgramR24(compare(TEST,0,1,0),WAIT,ORIGINAL);
        var root=RuleProgramR24Test.root();
        var base=root.withSelector(root.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,
                OpportunityClockR24.RATE,root.meta);
        var spec=root.withProgram(rule,.65,root.meta);
        var source=new ReplayEvaluatorR27.SelectorStateR31(base);
        var a=new ReplayEvaluatorR27.SelectorStateR31(spec);
        var b=new ReplayEvaluatorR27.SelectorStateR31(PolicySpecR27.parse(spec.fullJson()));
        int issued=0,held=0;
        for(int t=0;t<701;t++){
            long ordinal=t+(t<390?0:310);
            double v=.34+(t*17%30)*.01;
            double[] p=RuleProgramR24Test.forecast(v);
            boolean truth=source.step(ordinal,v,p);
            assertEquals(truth,a.step(ordinal,v,p));
            if(t%97==0)b.restore((Map<?,?>)JsonR27.parse(JsonR27.write(a.snapshot())));
            else assertEquals(truth,b.step(ordinal,v,p));
            if(truth)issued++;else held++;
        }
        assertTrue(issued>50&&held>50);
        assertEquals(JsonR27.write(a.snapshot()),JsonR27.write(b.snapshot()));
        assertThrows(IllegalArgumentException.class,()->a.step(1010,.5,RuleProgramR24Test.forecast(.5)));
    }

    @Test public void learnedRuleUsesIdenticalPredictionsOnFullPartialAndNextIssuePaths(){
        var rows=panel(2,false);
        var learned=learn(rows,0,plan(rows.size()));
        var s=RuleProgramR24Test.policy(learned);
        var base=s.withSelector(s.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,
                OpportunityClockR24.RATE,s.meta);
        var d=ReceiptMatrixR24Test.mixed(1750,810,-1,923753);
        try(var f=new FeatureCacheR27(d)){
            var a=ReplayEvaluatorR27.run(s,f,d.draws,1,0,d.size());
            var b=ReplayEvaluatorR27.run(base,f,d.draws,1,0,d.size());
            var c=ReplayEvaluatorR27.run(s,f,d.draws,1,1051,d.size());
            assertArrayEquals(a.k3,b.k3);assertArrayEquals(a.skipped,b.skipped);
            assertArrayEquals(a.pActual,b.pActual,0.);
            int matches=0,changes=0;
            for(int i=1051;i<d.size();i++){
                assertEquals(a.act[i],c.act[i]);
                if(a.act[i]!=b.act[i])changes++;
                else if(a.act[i])matches++;
            }
            assertTrue(matches+" "+changes,matches>5&&changes>5);
            var next=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(s.fullJson()),f,1);
            for(int j=0;j<10;j++)assertEquals(a.lastProbs[j],next[j],0.);
            assertEquals(a.act[d.size()-1]?1:0,next[13],0.);
        }
    }
}
