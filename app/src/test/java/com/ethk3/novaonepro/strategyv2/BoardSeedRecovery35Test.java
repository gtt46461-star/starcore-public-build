package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import java.util.*;
import org.junit.Test;

public final class BoardSeedRecovery35Test {
    static LineageProgramsR24.Program arm(PolicySpecR27 p){return new LineageProgramsR24.Program(p,1);}
    @Test public void twoColdOriginsNeedRealTrainingAndIndependentRemoval(){
        var d=BoardRecovery35Test.fixture(Integer.MAX_VALUE);
        var r=new StatsR27.SplitMix(134);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var b=CouplingGrowthR24Test.budget();
            var g=new BoardGrowthR24(c,b,0,new LinkedHashMap<>());
            var empty=new BoardFailureR35(g,List.of(),new BoardParentsR24(g,List.of()),Map.of(),"build");
            var a=g.create(r,null,null);assertNotNull(a);
            var other=empty.supplement(r,List.of(a));assertNotNull(other);
            var firstTwo=List.of(a,other);
            g.bind(firstTwo);empty.publish();
            assertTrue(a.meta.parents.isEmpty());assertTrue(other.meta.parents.isEmpty());
            assertNotEquals(BoardPreferenceR24.base(a.ast),BoardPreferenceR24.base(other.ast));
            assertNull(empty.supplement(r,firstTwo));
            for(var parent:firstTwo){
                var v=new BirthGateR27(f,c.split.trainTo).checkCandidate(parent);
                assertTrue(v.code()+":"+v.detail,v.ok);
                var t=FormulaExecutionR24.evaluate(c,parent).trace;
                var record=FormulaExecutionR24.measure(c,parent,0,t);
                assertTrue(record.trained());assertTrue(record.used());
            }
            var next=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
            var single=next.repair(r,a,true);assertNotNull(single);
            var dual=next.join(firstTwo,r);assertNotNull(dual);
            var parents=new ArrayList<LineageProgramsR24.Program>();
            for(String id:dual.meta.parents)parents.add(arm(a.policyHash().equals(id)?a:other));
            var all=new LineageProgramsR24(arm(dual),parents,arm(single),arm(a),arm(other));
            var cold=LineageProgramsR24.reopen((Map<?,?>)JsonR27.parse(JsonR27.write(all.document())));
            var observed=new TreeMap<String,String>();
            for(String role:List.of("CHILD","PARENT_0","PARENT_1","REMOVE_0","REMOVE_1","FIXED_EQUAL","STRONG_SELECT")){
                var run=cold.unique.get(cold.roles.get(role));
                assertNotNull(role,run);
                var evaluated=FormulaExecutionR24.evaluate(c,run.spec);
                var measure=FormulaExecutionR24.measure(c,run.spec,1,evaluated.trace);
                assertTrue(role,measure.used());assertTrue(role,measure.trained());
                observed.put(role,measure.trace);
            }
            assertEquals(observed.get("PARENT_0"),observed.get("REMOVE_1"));
            assertEquals(observed.get("PARENT_1"),observed.get("REMOVE_0"));
            assertNotEquals(observed.get("CHILD"),observed.get("FIXED_EQUAL"));
            assertNotEquals(observed.get("PARENT_0"),observed.get("PARENT_1"));
            assertTrue(next.budget.spentThisGeneration()>0);
            System.out.println("R35_COLD_BRANCHES origins="+a.ast.op+"/"+other.ast.op+" child="+dual.meta.operator+
                    " cost="+next.budget.spentThisGeneration()+" traces="+observed);
        }
    }
}
