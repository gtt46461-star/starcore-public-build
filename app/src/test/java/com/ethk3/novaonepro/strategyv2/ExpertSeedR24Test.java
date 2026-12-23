package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.ExpertBoardR24Test.issue;

public final class ExpertSeedR24Test {
    static IdeaFamilyR27.Context context(EvalContextR27 c){
        var ctx=new IdeaFamilyR27.Context();
        ctx.generation=0;ctx.evaluation=c;ctx.archive=Collections.emptyList();
        ctx.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
        return ctx;
    }
    @Test public void firstGenerationUsesAllPositionsAndNoSyntheticAncestor(){
        var d=BoardFieldR24Test.moving(1330,590,1,8,4);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var ic=context(c);
            Set<String> laws=new HashSet<>();int attempted=0;
            for(var expert:ExpertProposalsR27.EXPERTS){
                String id=expert[0];var q=issue(ic,id);var p=q.spec;
                if(!ExpertBoardR24.executable(id)||id.equals("E10")){assertNull(id,p);continue;}
                attempted++;
                assertNotNull(id+" "+q.hypothesis,p);
                assertTrue(id,contract(p)&&root(p));assertEquals(0,p.position);
                assertTrue(id,p.meta.parents.isEmpty());
                assertEquals("ROOT_PROPOSAL_AWAITING_FIRST_EVALUATION",FormulaIdentityR341.origin(p));
                assertTrue(laws.add(BoardPreferenceR24.base(p.ast)));
                assertNull(q.sourceInputs.get("contextChampionR24"));assertNull(q.sourceInputs.get("failureProfile"));
                ExpertTraceR24.issue(q,d.datasetHash,0,attempted,0,null);
                var document=PruneLinkR24.map(PruneLinkR24.decode(q.json()).get("sourceInputs"));
                assertTrue(id+" "+document,ExpertOriginR24.matches(document,p,id,0));
                var t=PruneLinkR24.map(document.get(ExpertSeedR24.KEY));
                assertEquals(1023L,t.get("positions"));
                assertEquals(c.split.trainTo,((Number)((List<?>)t.get("cutoffs")).get(4)).intValue());
                for(Object[] edit:new Object[][]{{"positions",1L},{"scope","H_SELECT"},{"candidate","x"},
                        {"cutoffs",List.of(0,2,2,4,5)},{"early",List.of(10,3,4,6,16)},
                        {"late",List.of(40,4,2,10,1024)},{"lineage",List.of("fake")}}){
                    String key=(String)edit[0];Object prior=t.put(key,edit[1]);
                    assertFalse(id+" "+key,ExpertOriginR24.matches(document,p,id,0));
                    t.put(key,prior);
                }
                document.remove(ExpertSeedR24.KEY);assertFalse(ExpertOriginR24.matches(document,p,id,0));
            }
            assertEquals(10,laws.size());
        }
    }
    @Test public void archivedFusionUsesTwoActualProgramsWithoutBorrowingTheCurrentFixedChampion(){
        var d=BoardFieldR24Test.moving(1170,503,1,8,7);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var ic=context(c);
            ic.champion=ExpertOriginR24Test.parent(4);
            ic.generation=3;
            ic.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),3,new LinkedHashMap<>());
            var a=BoardFieldR24Test.contract(TRANSPORT,0,3);var b=BoardFieldR24Test.contract(RELATION,1,0);
            ic.archive=List.of(a,a,ic.champion);assertNull(issue(ic,"E10").spec);
            ic.archive=List.of(a,b,ic.champion);
            var q=issue(ic,"E10");assertNotNull(q.spec);var p=q.spec;
            assertEquals(Set.of(a.policyHash(),b.policyHash()),new HashSet<>(p.meta.parents));
            ExpertTraceR24.issue(q,d.datasetHash,3,1,0,null);
            var src=PruneLinkR24.map(PruneLinkR24.decode(q.json()).get("sourceInputs"));
            assertTrue(ExpertOriginR24.matches(src,p,"E10",3));
            PruneLinkR24.map(src.get(ExpertSeedR24.KEY)).put("paired",List.of(24,0));
            assertFalse(ExpertOriginR24.matches(src,p,"E10",3));
            var next=issue(ic,"E04");
            assertTrue(root(next.spec));assertTrue(next.spec.meta.parents.isEmpty());
            assertNull(next.sourceInputs.get("failureProfile"));
        }
    }
    @Test public void budgetOrMissingContextNeverFallThroughToRandomPosition(){
        var d=ReplayDatasetR27.synthetic(1100,4911,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var ic=context(c);
            ic.board=new BoardGrowthR24(c,new CreationBudgetR31(1,1,1),0,new LinkedHashMap<>());
            assertNull(issue(ic,"E11").spec);
            ic.evaluation=null;
            assertNull(issue(ic,"E12").spec);
            assertTrue(ic.board.issued.isEmpty());
        }
    }
}
