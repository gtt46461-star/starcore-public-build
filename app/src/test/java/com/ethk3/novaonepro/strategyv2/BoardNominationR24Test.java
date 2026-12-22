package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24Test.*;

@SuppressWarnings("unchecked")
public final class BoardNominationR24Test {
    static EvolutionLoopR27.Member scored(EvolutionLoopR27 loop,PolicySpecR27 s){
        var m=new EvolutionLoopR27.Member();
        m.spec=s;m.tau=1.;m.island=s.meta.idea;
        loop.refreshKept(m);
        loop.population.add(m);return m;
    }
    private static Map<String,Object> original(EvolutionLoopR27 loop){
        return (Map<String,Object>)BranchScheduleR24Test.read(loop).get("genStats");
    }

    @Test public void fullBoardWinnerIsIndependentOfTheScalarResearchLeaderAndListOrder(){
        var d=ReplayDatasetR27.synthetic(3000,122L,null);
        try(var f=new FeatureCacheR27(d);
            var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,new R27BirthGateTest.Recorder(),()->0L)){
            var split=loop.context().split;
            var a=scored(loop,contract(TRANSPORT,0,0));
            var b=scored(loop,contract(RELATION,1,2));
            var expected=StableSelectionR24.order(a,b)<0?a:b;
            assertNotNull(expected.kept);
            assertNull(expected.trace);
            // A purposely stronger, stable scalar benchmark tests both orders.
            var fixed=StableSelectionR24Test.member(
                    StableSelectionR24Test.tape(d.size(),split.selectTo,54,54,3),split.selectFrom,split.selectTo);
            assertFalse(BoardProgramR24.root(fixed.spec));
            loop.population.add(fixed);
            var pick=new BoardNominationR24.Decision(loop);
            assertSame(fixed,pick.all);assertSame(expected,pick.field);
            Collections.reverse(loop.population);
            var stats=new LinkedHashMap<String,Object>();
            loop.champion=pick.record(stats).spec;
            assertTrue(BoardNominationR24.ready(loop,stats));
            var other=new BoardNominationR24.Decision(loop);
            assertEquals(JsonR27.write(pick.doc),JsonR27.write(other.doc));
            assertEquals(2,pick.doc.get("boards"));
            assertTrue((int)pick.doc.get("switches")>0);
            assertEquals(expected.stabilityR24.acts,pick.doc.get("actions"));
            assertEquals(expected.stabilityR24.hits,pick.doc.get("hits"));
            ResearchSheetR24.seal(stats);
            String text=ResearchSheetR24.read(stats,loop.generation,d.datasetHash);
            assertTrue(text.contains("第 1 至 10 位"));assertTrue(text.contains(fixed.hash().substring(0,8)));
            loop.champion=fixed.spec;
            assertThrows(IllegalStateException.class,()->BoardNominationR24.ready(loop,stats));
            loop.champion=expected.spec;
            pick.doc.put("switches",Integer.MAX_VALUE);
            assertThrows(RuntimeException.class,()->BoardNominationR24.ready(loop,stats));
            assertThrows(RuntimeException.class,()->ResearchSheetR24.read(stats,loop.generation,d.datasetHash));
        }
    }

    @Test public void newScalarOnlyCohortCannotSpendAConfirmationLook(){
        var loop=R30EvolutionConfirmIntegrationTest.evolution();
        try(var f=loop.context().cache;var owned=loop){
            var incumbent=loop.champion;
            scored(loop,incumbent);
            loop.cfg.births=0;loop.cfg.minPerFamily=0;loop.cfg.expertShare=0;
            for(int i=0;i<6;i++)loop.step();
            assertSame(incumbent,loop.champion);
            assertNull(loop.pendingConfirmation);
            assertEquals(0,loop.ledger().exposures(loop.context().split.holdoutBlock));
            var holdout=(Map<?,?>)original(loop).get("holdout");
            assertEquals("NO_ALL_POSITION_NOMINATION",holdout.get("reason"));
            loop.step();loop.step();
            assertFalse(loop.confirmationDispatched);
        }
    }

    @Test public void realGenerationFreezesOnePreselectedProgramAfterRestore(){
        var d=moving(3000,2010,4,8,2);
        var cfg=new EvolutionLoopR27.Config();
        cfg.nullControl=false;cfg.births=0;cfg.minPerFamily=0;cfg.expertShare=0;
        var sink=new R27BirthGateTest.Recorder();String before;
        PolicySpecR27 program=contract(TRANSPORT,0,0);
        try(var f=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,f,sink,()->100L)){
            scored(loop,program);
            for(int i=0;i<5;i++)loop.step();
            assertEquals(6,loop.step);assertTrue(loop.context().split.holdoutAvailable);
            assertEquals(program.policyHash(),loop.champion.policyHash());before=loop.snapshot();
        }
        try(var f=new FeatureCacheR27(d);var loop=EvolutionLoopR27.restore(before,cfg,f,sink,()->100L)){
            loop.step();var task=loop.pendingConfirmation;assertNotNull(task);
            assertEquals(program.policyHash(),task.champion.policyHash);
            assertEquals(0,task.champion.spec().position);
            assertEquals(task.json(),FrozenConfirmationR30.Task.parse(task.json()).json());
            assertEquals(0,loop.ledger().exposures(task.block));
            var db=new R30EvolutionConfirmIntegrationTest.MemoryEvidence();
            var check=FrozenConfirmationR30.evaluate(task,loop.context(),loop.ledger(),db);
            assertEquals("COMPLETED",check.report.get("status"));
            var observed=db.load(task,task.champion);
            assertNotNull(observed);
            assertEquals(0,observed.position);
            int settled=0;
            for(int t=task.from;t<task.to;t++){
                int choice=MemberChoicesR24.choice(observed,t);
                if(choice<=0)continue;
                int selected=observed.at(t),actual=d.draws[t][selected-1];
                assertEquals((choice>>>(actual-1))&1,observed.hit[t]);settled++;
            }
            assertTrue(settled>0);
            assertEquals(1,loop.ledger().exposures(task.block));
            assertEquals(check.json(),FrozenConfirmationR30.evaluate(task,loop.context(),loop.ledger(),db).json());
            assertEquals(1,loop.ledger().exposures(task.block));
            assertNotNull(((Map<?,?>)original(loop).get(BoardNominationR24.KEY)).get("trajectory"));
        }
        var copy=(Map<String,Object>)JsonR27.parse(before);
        var stats=(Map<String,Object>)copy.get("genStats");
        ((Map<String,Object>)stats.get(BoardNominationR24.KEY)).put("actions",999999L);
        try(var f=new FeatureCacheR27(d);var loop=EvolutionLoopR27.restore(JsonR27.write(copy),cfg,f,sink,()->100L)){
            assertThrows(RuntimeException.class,loop::step);
            assertNull(loop.pendingConfirmation);assertEquals(6,loop.step);
        }
    }
}
