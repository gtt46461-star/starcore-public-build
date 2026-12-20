package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.ResponseStudyR24.*;

@SuppressWarnings("unchecked")
public class ResponseStudyR24Test {
    @Test public void diagnosisIsPaidAndBoundAndCannotOverrideTheRetirement(){
        var d=change(1636,.055,.135);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var p=base(3);var a=execute(c,p);
            var r=SuccessiveHalvingR27.run(Collections.singletonList(a),c.split);
            var before=question(c,r);
            var stats=new LinkedHashMap<String,Object>();
            stats.put(PREVIOUS,ConfidenceRepairR24.carry(before,c,1,BUILD));
            var empty=new CreationBudgetR31(1,1,1);
            assertNull(propose(c,1,6,empty,stats));
            assertEquals("BUDGET_WAIT",read(stats,KEY).get("state"));
            assertEquals(0,empty.spentThisGeneration());
            var budget=RetiredQuestionR24Test.budget();
            var child=propose(c,1,6,budget,stats);
            assertNotNull(String.valueOf(stats.get(KEY)),child);
            assertTrue(tracks(child));assertTrue(MutationOpsR27.structural(child.meta.operator));
            assertEquals(p.policyHash(),child.meta.parents.get(0));
            assertNotEquals(new FormulaMechanismR24(p).strategy,new FormulaMechanismR24(child).strategy);
            long spent=budget.spentThisGeneration();
            assertTrue(spent>0);
            var restored=reopened(stats);
            assertEquals(p.policyHash(),admitted(restored,child,c,1,6,budget).policyHash());
            assertEquals(spent,budget.spentThisGeneration());
            assertNull(admitted(stats,child,c,1,6,empty));
            var tampered=reopened(stats);
            read(tampered,KEY).put("parentScale",.4952);
            assertNull(admitted(tampered,child,c,1,6,budget));
            var entry=record(c,child);
            measure(restored,Collections.singletonList(entry),c);
            var v=read(restored,PAIR);
            assertEquals(false,v.get("formal"));
            assertEquals(10,((List<?>)v.get("controls")).size());
            assertFalse((Boolean)v.get("passed"));
            assertEquals(OP+":NO_RELIABLE_GAIN",inspect(restored,entry,c,1,6,budget));
            v.put("passed",true);
            invalid(()->inspect(restored,entry,c,1,6,budget),"R24_RESPONSE_BINDING");
            read(stats,PREVIOUS).put("formal",true);
            invalid(()->propose(c,1,6,budget,stats),"R24_READOUT_BINDING");
            assertEquals("R1",a.retiredRound);
        }
    }
}
