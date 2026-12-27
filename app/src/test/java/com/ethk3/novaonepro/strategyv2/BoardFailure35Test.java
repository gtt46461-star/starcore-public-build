package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardRecovery35Test.*;
import java.util.*;
import org.junit.Test;

@SuppressWarnings("unchecked")
public final class BoardFailure35Test {
    private static final Map<String,Integer> SEATS=Map.of("I10",2,"I11",2);
    static Map<String,Object> note(Map<String,Object> stats){
        return (Map<String,Object>)((List<?>)stats.get(BoardFailureR35.KEY)).get(0);
    }
    private static BoardFailureR35 study(BoardGrowthR24 g,List<EvolutionLoopR27.Member> candidates){
        return new BoardFailureR35(g,candidates,new BoardParentsR24(g,candidates),SEATS,"build1");
    }
    private static int index(BoardFailureR35 pick,String id){
        int n=pick.selected(id,0)?0:1;
        assertTrue(pick.selected(id,n));return n;
    }
    @Test public void vetoConsumesOriginalBlocksNeverAnotherWinner(){
        var full=fixture(Integer.MAX_VALUE);
        var d=fixture(SplitR27.of(full,null).trainFrom+24+64);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var a=member(c,1,TRANSPORT);var b=member(c,2,POOL);
            var stats=new LinkedHashMap<String,Object>();
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var pick=study(g,List.of(b,a));pick.publish();
            var row=note(stats);
            assertEquals(a.hash(),row.get("parent"));
            assertEquals("LATER_BLOCK_VETO",row.get("status"));assertFalse(pick.selected("I10",0));
            assertThrows(IllegalStateException.class,()->pick.propose(new StatsR27.SplitMix(1),"I10",0));
            BoardFailureR35.verify(stats,List.of(),c,1);
            var cold=(Map<String,Object>)JsonR27.parse(JsonR27.write(stats));
            Object saved=BoardFailureR35.carry(cold);
            var next=new LinkedHashMap<String,Object>();
            next.put(BoardFailureR35.CLOCK,saved);
            var follow=study(new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),2,next),List.of(a,b));follow.publish();
            assertEquals(row.get("through"),note(next).get("previous"));
            assertTrue((long)note(next).get("first")>(long)row.get("through"));
            assertEquals("NO_REPEATED_FAILURE",note(next).get("status"));
            ((List<Object>)saved).set(0,1L);
            assertThrows(IllegalStateException.class,()->BoardFailureR35.carry(cold));
        }
    }
    @Test public void supportWithoutAnotherStructureCannotCountAsAnIndependentPair(){
        var d=fixture(Integer.MAX_VALUE);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var a=member(c,1,TRANSPORT);var b=member(c,2,TRANSPORT);
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var pick=study(g,List.of(a,b));pick.publish();
            assertEquals("NO_INDEPENDENT_STRUCTURE",note(stats).get("complement"));
            assertFalse(pick.selected("I11",0));assertFalse(pick.selected("I11",1));
            assertFalse(stats.containsKey(BoardFailureR35.CLOCK));
        }
    }
    @Test public void insufficientBudgetDoesNotConsumeAnErrorOrMakeParent(){
        var d=fixture(Integer.MAX_VALUE);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var budget=new CreationBudgetR31(3,100,100);
            var g=new BoardGrowthR24(c,budget,1,stats);
            var pick=study(g,List.of(member(c,1,TRANSPORT),member(c,2,POOL)));pick.publish();
            assertEquals("WAIT_DIAGNOSIS_BUDGET",note(stats).get("status"));
            assertFalse(stats.containsKey(BoardFailureR35.CLOCK));assertEquals(0,budget.spentThisGeneration());
        }
    }
    @Test public void aFittedModelWithNoSelectedPhysicalSiteCannotClaimUse(){
        var d=fixture(Integer.MAX_VALUE,false);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();var random=new StatsR27.SplitMix(38);
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var pick=study(g,List.of(member(c,1,TRANSPORT),member(c,2,POOL)));
            var child=pick.propose(random,"I10",index(pick,"I10"));
            assertNotNull(child);
            var evaluated=FormulaExecutionR24.evaluate(c,child);
            var measured=FormulaExecutionR24.measure(c,child,1,evaluated.trace);
            assertTrue(measured.trained());assertFalse(measured.used());
            assertEquals("TRAINED_NO_SELECT_PREDICTION",measured.why());
            assertEquals(0,measured.acts);
        }
    }
    @Test public void bothParentInterventionsAreRealAndCannotBeBookedTwice(){
        var d=fixture(Integer.MAX_VALUE);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();var random=new StatsR27.SplitMix(38);
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var a=member(c,1,TRANSPORT);var b=member(c,2,POOL);
            var pick=study(g,List.of(a,b));
            int first=index(pick,"I10"),second=index(pick,"I11");
            var single=pick.propose(random,"I10",first);
            assertThrows(IllegalStateException.class,()->pick.propose(random,"I10",first));
            var dual=pick.propose(random,"I11",second);
            pick.publish();
            var row=note(stats);
            assertEquals("NOMINATED",row.get("complement"));
            assertEquals("ATTEMPTED",row.get("status"));
            assertNotNull(row.toString(),single);assertNotNull(row.toString(),dual);
            assertEquals(List.of(a.hash()),single.meta.parents);
            assertEquals(Set.of(a.hash(),b.hash()),new HashSet<>(dual.meta.parents));
            assertTrue(BoardBlendR24.blend(dual.ast));
            var attempted=new ArrayList<EvolutionLoopR27.Pending>();
            for(var child:List.of(single,dual)){
                var p=new EvolutionLoopR27.Pending();p.spec=child;attempted.add(p);
                var evaluated=FormulaExecutionR24.evaluate(c,child);
                var measured=FormulaExecutionR24.measure(c,child,1,evaluated.trace);
                String audit=child.ast+" "+measured.why()+" train="+measured.train+" fit="+measured.fit+" changed="+measured.changed+" scored="+measured.scored;
                System.out.println("R35_FAULT_BRANCH "+audit);
                assertTrue(audit,measured.trained());assertTrue(audit,measured.used());
            }
            BoardFailureR35.verify(stats,attempted,c,1);
            var cold=(Map<String,Object>)JsonR27.parse(JsonR27.write(stats));
            BoardFailureR35.verify(cold,attempted,c,1);
            assertThrows(IllegalStateException.class,()->BoardFailureR35.verify(cold,List.of(attempted.get(0)),c,1));
            ((Map<String,Object>)note(cold).get("I11")).put("child",a.hash());
            assertThrows(IllegalStateException.class,()->BoardFailureR35.verify(cold,attempted,c,1));
            System.out.println("R35_TWO_INTERVENTIONS one="+single.meta.operator+" two="+dual.meta.operator+
                    " paired="+JsonR27.write(row.get("rescueLostCommonMissCommonHit")));
        }
    }
}
