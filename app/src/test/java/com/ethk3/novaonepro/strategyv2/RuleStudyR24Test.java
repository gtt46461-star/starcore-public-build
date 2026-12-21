package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24Test.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;

public class RuleStudyR24Test {
    @Test public void nestedPredicatesAreInducedFromConditionalErrorsAndNotIDs(){
        var seen=new HashSet<String>();
        for(int start:new int[]{0,10}){
            List<RuleInductionR24.Example> samples=new ArrayList<>();
            var r=new Random(74);
            for(int i=0;i<2048;i++){
                double[] x=new double[N];Arrays.fill(x,.10);
                for(int j=start;j<start+4;j++)x[j]=r.nextDouble()*.20;
                int y=x[start]>x[start+1]&&x[start+2]>x[start+3]?1:0;
                samples.add(new RuleInductionR24.Example(x,y));
            }
            var plan=new LinkedHashMap<String,Object>();
            var tree=RuleInductionR24.learn(samples,0,plan);
            assertNotNull(plan.toString(),tree);assertTrue(tree.depth()>=2);
            int hits=0;
            for(int i=0;i<500;i++){
                double[] x=new double[N];Arrays.fill(x,.10);
                for(int j=start;j<start+4;j++)x[j]=r.nextDouble()*.20;
                boolean y=x[start]>x[start+1]&&x[start+2]>x[start+3];
                if(y==tree.choose(x))hits++;
            }
            assertTrue(plan.toString(),hits>440);
            seen.add(tree.toString());
            var altered=RuleInductionR24.learn(samples,tree.code().get(0),new LinkedHashMap<>());
            if(altered!=null)assertNotEquals(tree.code().get(0),altered.code().get(0));
        }
        assertEquals(2,seen.size());
    }
    @Test public void absentAndConstantRelationsGenerateNoRule(){
        for(int n:new int[]{0,47,1700}){
            List<RuleInductionR24.Example> rows=new ArrayList<>();
            for(int i=0;i<n;i++){
                var x=new double[N];Arrays.fill(x,.1);
                rows.add(new RuleInductionR24.Example(x,i%3==0?1:0));
            }
            assertNull(RuleInductionR24.learn(rows,0,new LinkedHashMap<>()));
        }
    }
    static ReplayDatasetR27 intermittent(int flip){
        var d=ReplayDatasetR27.synthetic(5000,7893,null);int[][] rows=new int[d.size()][];
        for(int i=0;i<rows.length;i++){
            rows[i]=d.draws[i].clone();
            if(i<2||i%200>=120||i>=flip)continue;
            int slot=0;while(rows[i-2][slot]!=rows[i-1][3])slot++;
            int y=rows[i-2][(slot+3)%10];
            int j=0;while(rows[i][j]!=y)j++;
            rows[i][j]=rows[i][0];rows[i][0]=y;
        }
        return d.withDraws(rows);
    }
    static Map<String,Object> initial(EvalContextR27 c,PolicySpecR27 p){
        var r=new SuccessiveHalvingR27.Result();r.survivors.add(execute(c,p));
        var m=question(c,r);nominate(m,r,c,0);return m;
    }
    @Test public void aHeavyComparisonMustFitEachPhysicalPassAndTheEntireGeneration(){
        var d=intermittent(5100);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var p=RuleProgramR24Test.root();
            for(boolean repair:new boolean[]{false,true}){
                var planned=operations(c,p,repair);
                assertTrue(planned.peak<planned.total);
                assertEquals(planned.total,planned.operations.stream().mapToLong(Long::longValue).sum());
                assertEquals(planned.peak,Collections.max(planned.operations).longValue());
                if(repair)assertTrue(planned.total>cost(c,p));else assertEquals(cost(c,p),planned.total);
                var narrow=new CreationBudgetR31(203,planned.total,planned.peak-1);
                assertFalse(planned.book(narrow,false,0));assertEquals(0,narrow.spentThisGeneration());
                var shortOne=new CreationBudgetR31(203,planned.total-1,planned.peak);
                assertFalse(planned.book(shortOne,false,0));assertEquals(0,shortOne.spentThisGeneration());
                var exact=new CreationBudgetR31(203,planned.total,planned.peak);
                assertFalse(planned.book(exact,true,0));
                assertTrue(planned.book(exact,false,0));
                assertFalse(planned.book(exact,false,0));
                assertTrue(planned.book(exact,true,0));assertFalse(planned.book(exact,true,1));
                assertEquals(planned.total,exact.spentThisGeneration());
            }
        }
    }
    @Test public void conditionalChildRetainsItsSourceAndPaysTheFullCostBeforeUse(){
        var d=intermittent(5100);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var p=RuleProgramR24Test.root();var prior=initial(c,p);
            assertNull(carry(prior,c,1,"changed-build"));
            var source=carry(reopened(prior),c,1,BUILD);assertNotNull(source);
            Map<String,Object> stats=new LinkedHashMap<>();stats.put(PREVIOUS,source);
            long cost=cost(c,p);
            var low=new CreationBudgetR31(2,cost-1,cost-1);
            assertNull(propose(c,1,low,stats));assertEquals(0,low.spentThisGeneration());
            assertEquals("BUDGET_WAIT",read(stats,RuleStudyR24.KEY).get("state"));
            var paid=budget();var child=propose(c,1,paid,stats);
            var plan=read(stats,RuleStudyR24.KEY);
            assertNotNull(plan.toString(),child);
            assertEquals(cost,paid.spentThisGeneration());assertEquals(p.ast,child.ast);
            assertEquals(PolicySpecR27.Rule.CONDITIONAL,child.rule);
            assertEquals(Collections.singletonList(p.policyHash()),child.meta.parents);
            assertFalse(MutationOpsR27.structural(child.meta.operator));
            assertFalse(FormulaIdentityR341.graphChangeR24(p,child));
            assertEquals(p.fullJson(),admitted(reopened(stats),child,c,1,paid).fullJson());
            assertNull(admitted(stats,child,c,1,low));
            var saved=reopened(stats);read(saved,RuleStudyR24.KEY).put("comparisons",3.25);
            assertNull(admitted(saved,child,c,1,paid));
            var pending=record(c,child);
            measure(stats,Collections.singletonList(pending),c);
            var proof=read(stats,PAIR);assertEquals(false,proof.get("formal"));
            var arms=(List<?>)proof.get("arms");assertFalse(arms.isEmpty());
            for(Object arm:arms)assertEquals(true,((Map<?,?>)arm).get("samePredictions"));
            boolean passed=Boolean.TRUE.equals(proof.get("passed"));
            assertEquals(passed,inspect(reopened(stats),pending,c,1,paid)==null);
            var forged=reopened(stats);read(forged,PAIR).put("passed",true);
            read(forged,PAIR).put("scope","REUSED_RESULT");
            assertThrows(IllegalStateException.class,()->inspect(forged,pending,c,1,paid));
            System.out.println("R24_SYNTHETIC_RULE "+child.program+" "+plan.get("held")+" "+proof.get("state"));
        }
    }
    @Test public void changingAllLaterOutcomesCannotRewriteTheRule(){
        int n=SplitR27.of(intermittent(5100),null).trainTo;
        var expressions=new ArrayList<String>();
        for(int change:new int[]{n,5100}){
            var d=intermittent(change);
            try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var p=RuleProgramR24Test.root();var prior=initial(c,p);
                Map<String,Object> stats=new LinkedHashMap<>();
                stats.put(PREVIOUS,carry(prior,c,1,BUILD));
                var proposal=propose(c,1,budget(),stats);
                assertNotNull(proposal);expressions.add(proposal.fullJson());
            }
        }
        assertEquals(expressions.get(0),expressions.get(1));
    }
}
