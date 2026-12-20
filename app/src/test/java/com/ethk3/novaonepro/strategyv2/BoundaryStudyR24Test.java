package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.BoundaryStudyR24.*;

public final class BoundaryStudyR24Test {
    @Test public void multipleComparisonsAreChargedOnceCannotChangeAfterCheckpointAndNeverProvideFormalProof(){
        var d=RetiredQuestionR24Test.change(279,.055,.135);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            Map<String,Object> stats=new LinkedHashMap<>();
            long charge=cost(c);
            var small=new CreationBudgetR31(42,charge-1,charge-1);
            assertNull(propose(c,1,6,small,stats));
            assertEquals(0,small.spentThisGeneration());assertEquals("BUDGET_WAIT",read(stats,KEY).get("state"));
            var wallet=RetiredQuestionR24Test.budget();
            var child=propose(c,1,6,wallet,stats);
            assertEquals(charge,wallet.spentThisGeneration());
            assertNotNull(String.valueOf(read(stats,KEY)),child);
            assertEquals(OpportunityClockR24.OP,child.ast.op);
            assertTrue(admitted(reopened(stats),child,c,1,6,wallet));
            var masked=reopened(stats);read(masked,KEY).put("target",7);
            assertFalse(admitted(masked,child,c,1,6,wallet));
            assertEquals(charge,wallet.spentThisGeneration());
            var p=record(c,child);assertEquals(1.,p.tau,0);
            assertTrue(p.trace.changedTrainingStepsR24>0);
            measure(stats,Collections.singletonList(p),c);
            var again=reopened(stats);
            var row=read(again,PAIR);
            assertEquals(Boolean.FALSE,row.get("formal"));
            assertEquals(6,((List<?>)row.get("controls")).size());
            assertEquals(row.get("passed"),inspect(again,p,c,1,6,wallet)==null);
            finish(again,Collections.emptyList(),c,1);
            var prior=carry(reopened(again),c,2);
            assertNotNull(prior);
            assertFalse(((List<?>)read(again,NEXT).get("tried")).get(0).equals(0L));
            read(again,PAIR).put("passed",true);read(again,PAIR).put("controls",Collections.emptyList());
            assertThrows(IllegalStateException.class,()->carry(again,c,2));
            assertThrows(IllegalStateException.class,()->inspect(again,p,c,1,6,wallet));
        }
    }
    @Test public void switchRejectsMissingBudgetAndCorruptedRotationEvenWhenPriorPolicyIsPresent(){
        var d=SwitchStudyR24Test.planted(3,true,6400,2193);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var pool=Collections.singletonList(SwitchStudyR24Test.seed(2));
            var small=new CreationBudgetR31(42,1,1);
            Map<String,Object> stats=new LinkedHashMap<>();
            assertNull(SwitchStudyR24.propose(c,pool,1,6,small,stats));
            assertEquals("BUDGET_WAIT",read(stats,SwitchStudyR24.KEY).get("state"));
            assertEquals(0,small.spentThisGeneration());
            var paid=RetiredQuestionR24Test.budget();
            var candidate=SwitchStudyR24.propose(c,pool,1,6,paid,stats);
            assertNotNull(candidate);
            SwitchStudyR24.measure(stats,Collections.emptyList(),c);
            SwitchStudyR24.finish(stats,Collections.emptyList(),c,1);
            var next=SwitchStudyR24.carry(reopened(stats),c,2);
            var later=new LinkedHashMap<String,Object>();later.put(SwitchStudyR24.PREVIOUS,next);
            var other=SwitchStudyR24.propose(c,pool,2,6,paid,later);
            if(other!=null)assertNotEquals(candidate.policyHash(),other.policyHash());
            read(stats,SwitchStudyR24.NEXT).put("skip",new ArrayList<>());
            assertThrows(IllegalStateException.class,()->SwitchStudyR24.carry(stats,c,2));
        }
    }
}
