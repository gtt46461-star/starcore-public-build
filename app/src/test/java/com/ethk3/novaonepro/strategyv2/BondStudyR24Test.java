package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BondForecastR24Test.planted;
import static com.ethk3.novaonepro.strategyv2.BondStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.BondNetworkR24.Cut;

public class BondStudyR24Test {
    static CreationBudgetR31 paid(){return new CreationBudgetR31(275,1L<<40,1L<<32);}
    @Test public void learnsThePairFromPermutationsThenChecksNineRealAlternatives(){
        for(String role:TYPES){
            int gen=EVEN.equals(role)?1:6;
            var d=planted(5000,EVEN.equals(role)?0:1);
            try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                Map<String,Object> stats=new LinkedHashMap<>();
                long cost=cost(c);var shortfall=new CreationBudgetR31(891,cost-1,cost-1);
                assertNull(propose(c,gen,6,role,shortfall,stats));assertEquals(0,shortfall.spentThisGeneration());
                assertEquals("BUDGET_WAIT",read(stats,KEY+role).get("state"));
                var budget=paid();var s=propose(c,gen,6,role,budget,stats);
                var plan=read(stats,KEY+role);
                assertNotNull(String.valueOf(plan.get("state")),s);assertEquals(1,s.position);
                assertEquals(cost,budget.spentThisGeneration());assertTrue(cost<=budget.sliceCostUnits);
                assertEquals(role,s.ast.op);
                var w=s.ast.kids[0];
                System.out.println("R24_SYNTHETIC_RECOVERED "+s.ast+" "+plan.get("choice")+" "+plan.get("trainGain"));
                assertArrayEquals(new int[]{4,25},w.ints);
                assertTrue(((List<?>)plan.get("comparisons")).size()<=BondInductionR24.MAX_QUESTIONS);
                assertEquals(3,((List<?>)plan.get("held")).size());
                assertTrue(admitted(reopened(stats),s,c,gen,6,budget));assertFalse(admitted(stats,s,c,gen,6,shortfall));
                assertEquals(cost,budget.spentThisGeneration());
                var changed=reopened(stats);read(changed,KEY+role).put("fitMatrix",Collections.emptyList());
                assertFalse(admitted(changed,s,c,gen,6,budget));
                var p=record(c,s);
                assertTrue(p.trace.changedTrainingStepsR24>0);
                var reread=trace(c,s,c.split.selectTo,Cut.FULL,null);
                assertArrayEquals(p.trace.act,reread.act);assertArrayEquals(p.trace.k3,reread.k3);
                assertArrayEquals(p.trace.pActual,reread.pActual,0);
                measure(stats,Collections.singletonList(p),c);
                var pair=read(stats,PAIR+role);
                assertEquals(9,((List<?>)pair.get("controls")).size());
                assertEquals(false,pair.get("formal"));
                assertEquals(pair.get("passed"),inspect(reopened(stats),p,c,gen,6,budget)==null);
                var falseClaim=reopened(stats);read(falseClaim,PAIR+role).put("passed",true);
                read(falseClaim,PAIR+role).put("scope","REPLAYED_PROOF");
                assertThrows(IllegalStateException.class,()->inspect(falseClaim,p,c,gen,6,budget));
                finish(stats,Collections.emptyList(),c,gen);
                var next=carry(reopened(stats),c,gen+1);assertNotNull(next);
                var memory=(List<?>)((Map<?,?>)next).get("recent");
                assertEquals(-((4<<16)|25),((Number)memory.get(EVEN.equals(role)?0:K)).intValue());
                read(stats,NEXT).put("generation",0);
                assertThrows(IllegalStateException.class,()->carry(stats,c,gen+1));
                var counter=new LinkedHashMap<String,Object>();
                var v=ArrivalStudyR24.cuts(d,c.split.trainFrom,c.split.trainTo);
                var other=BondInductionR24.select(c,gen+10,role,1,(4<<16)|25,0,v,counter);
                assertTrue(counter.containsKey("mutatedPrefix"));
                assertNotEquals(plan.get("path"),counter.get("path"));
                if(other!=null)assertNotEquals(s.policyHash(),other.policyHash());
            }
        }
    }
    @Test public void aFutureAnswerCannotChangeAProjectionOrTheGeneratedPolicy(){
        var a=ReceiptMatrixR24Test.mixed(4900,291,-1,8842);
        var b=ReceiptMatrixR24Test.mixed(4900,291,SplitR27.of(a,null).trainTo+1,8842);
        for(String role:TYPES){
            List<String> plans=new ArrayList<>();
            for(var d:Arrays.asList(a,b)){
                try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                    Map<String,Object> stats=new LinkedHashMap<>();
                    var p=propose(c,1,6,role,paid(),stats);
                    var plan=read(stats,KEY+role);
                    assertNotNull(plan.get("fitMatrix"));plan.remove("clock");
                    plans.add(JsonR27.write(plan)+(p==null?"":p.fullJson()));
                }
            }
            assertEquals(plans.get(0),plans.get(1));
        }
    }
}
