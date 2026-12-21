package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SuccessiveHalvingR27.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;

import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.FlowStudyR24.*;

public final class FlowStudyR24Test {
    private static Map<String,Object> recorded(EvalContextR27 c){
        var all=new ArrayList<Candidate>();
        var original=base(.25);
        for(double rate:new double[]{.12,.18,.22,.26,.32,.38,.41,.45,.50,.55}){
            var p=original.withSelector(original.position,original.rule,0,rate,original.meta);
            all.add(execute(c,p));
        }
        var result=run(all,c.split);
        var before=question(c,result);
        assertNotNull(before.get(EpisodeStudyR24.NEXT));
        var seed=new LinkedHashMap<String,Object>();
        seed.put(PREVIOUS,EpisodeStudyR24.carry(before,c,1,BUILD));
        assertNotNull(seed.get(PREVIOUS));
        return seed;
    }
    @Test public void everyLawReopensTheFittedParentAndItsReceipts(){
        var d=change(279,.055,.135);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var stats=recorded(c);
            var b=budget();var cap=new CreationBudgetR31(4,100,100);
            var rows=new ArrayList<EvolutionLoopR27.Pending>();
            var gate=new BirthGateR27(cache,c.split.trainTo);
            var kinds=new HashSet<String>();
            for(String law:LAWS){
                var denied=reopened(stats);
                assertNull(FlowStudyR24.propose(c,1,6,law,cap,denied));
                assertEquals("BUDGET_WAIT",read(denied,KEY+law).get("state"));
                assertEquals(0,cap.spentThisGeneration());
                long before=b.spentThisGeneration();
                var s=FlowStudyR24.propose(c,1,6,law,b,stats);assertNotNull(s);
                var plan=read(stats,KEY+law);
                assertEquals(((Number)plan.get("cost")).longValue(),b.spentThisGeneration()-before);
                long now=b.spentThisGeneration();
                var parent=FlowStudyR24.admitted(reopened(stats),s,c,1,6,b);
                assertNotNull(parent);assertEquals(s.meta.parents,Collections.singletonList(parent.policyHash()));
                assertTrue(kinds.add(new FormulaMechanismR24(s).strategy));
                assertEquals(now,b.spentThisGeneration());
                var expired=reopened(stats);read(expired,KEY+law).put("cost",3L);
                assertNull(FlowStudyR24.admitted(expired,s,c,1,6,b));
                assertNull(FlowStudyR24.admitted(stats,s,c,1,6,cap));
                var p=FormulaExecutionR24.evaluate(c,parent);
                int[] issued=gate.signature(p.trace);
                assertTrue(issued.length>30);
                assertEquals("SIGNATURE_EQUALS_PARENT",duplicate(gate,c,s,parent,issued));
                assertEquals("JACCARD>=0.95:"+parent.policyHash(),
                        duplicate(gate,c,s,parent,Arrays.copyOf(issued,issued.length-1)));
                assertNull(duplicate(gate,c,s,parent,new int[0]));
                rows.add(record(c,s));
            }
            FlowStudyR24.measure(stats,rows,c);
            var display=reopened(stats);
            ResearchSheetR24.seal(display);
            String sheet=ResearchSheetR24.read(display,1,d.datasetHash);
            assertTrue(sheet.contains("退役重建")&&sheet.contains("位置残差投影")&&sheet.contains("位置转移分支"));
            for(var p:rows){
                String law=p.spec.ast.op;
                var cold=reopened(stats);
                var receipt=read(cold,PAIR+law);
                assertEquals(false,receipt.get("formal"));assertEquals(false,receipt.get("independent"));
                assertEquals(true,receipt.get("executed"));
                assertEquals(ARMS.size(),((List<?>)receipt.get("controls")).size());
                p.trace=null;
                assertEquals(receipt.get("passed"),FlowStudyR24.inspect(cold,p,c,1,6,b)==null);
                read(receipt,"process").put("settled",-1);
                invalid(()->FlowStudyR24.inspect(cold,p,c,1,6,b),"R24_FLOW_BINDING");
            }
        }
    }
    @Test public void aRejectedProgramRetainsOnlyItsPaidStudy(){
        var d=change(279,.055,.135);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var stats=recorded(c);var b=budget();
            var law=FlowPolicyR24.TREE;
            var s=FlowStudyR24.propose(c,1,6,law,b,stats);
            var p=new EvolutionLoopR27.Pending();p.spec=s;p.state="NO_OP";p.reason="SIGNATURE_EQUALS_PARENT";
            FlowStudyR24.measure(stats,Collections.singletonList(p),c);
            var receipt=read(reopened(stats),PAIR+law);
            assertEquals("STUDY_ONLY",receipt.get("state"));assertEquals(false,receipt.get("executed"));
            assertEquals(false,receipt.get("passed"));assertNull(p.trace);
            assertEquals(ARMS.size(),((List<?>)receipt.get("controls")).size());
            invalid(()->FlowStudyR24.inspect(stats,p,c,1,6,b),"R24_FLOW_BINDING");
            p.state="REJECTED";p.reason="EXAMPLE";
            FlowStudyR24.measure(stats,Collections.singletonList(p),c);
            var nope=read(stats,PAIR+law);
            assertEquals("NOT_EXECUTED",nope.get("state"));assertFalse(nope.containsKey("result"));
        }
    }
    @Test public void aMatchingExecutableHashCannotSubstituteTheRetiredLineage(){
        var d=change(279,.055,.135);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var stats=recorded(c);
            for(String law:LAWS){
                var s=FlowStudyR24.propose(c,1,6,law,budget(),stats);
                assertEquals(s.meta.parents.get(0),bound(reopened(stats),c,s).policyHash());
                var altered=IdeaFamilyR27.meta(s.meta.idea,OP+law,1,s.meta.seed,"same hash, different history",s.policyHash());
                var fake=s.withAst(s.ast,altered);
                assertEquals(s.policyHash(),fake.policyHash());
                assertNotEquals(s.fullJson(),fake.fullJson());
                var row=new EvolutionLoopR27.Pending();row.spec=fake;
                for(String state:new String[]{"NO_OP","DUPLICATE_BEHAVIOR","REJECTED"}){
                    row.state=state;
                    invalid(()->FlowStudyR24.measure(stats,Collections.singletonList(row),c),"R24_FLOW_BINDING");
                    assertFalse(stats.containsKey(PAIR+law));
                }
                for(String field:new String[]{"version","scope","law","generation","parent","child","scale","question","formal","independent"}){
                    var bad=reopened(stats);read(bad,KEY+law).put(field,"replaced");
                    invalid(()->bound(bad,c,s),"R24_FLOW_BINDING");
                }
                stats.remove(KEY+law);
            }
        }
    }
    @Test public void aMutationCannotSilentlyRewriteItsSource(){
        var p=base(.25);var s=make(p,1,FlowPolicyR24.TREE,1.);
        var known=Collections.singletonMap(s.policyHash(),s);
        var meta=IdeaFamilyR27.meta("I03","M_SUBTREE",2,8,"parent",s.policyHash());
        var child=s.withAst(s.ast,meta);
        assertTrue(inherited(child,known));
        assertFalse(inherited(child,Collections.emptyMap()));
        var moved=child.withSelector(2,child.rule,0,child.rate,meta);
        assertFalse(inherited(moved,known));
        var substituted=child.withAst(FlowPolicyR24.wrap(p,.3,s.ast.op),meta);
        assertFalse(inherited(substituted,known));
        assertFalse(inherited(s,known));
        assertTrue(inherited(p,Collections.emptyMap()));
    }
}
