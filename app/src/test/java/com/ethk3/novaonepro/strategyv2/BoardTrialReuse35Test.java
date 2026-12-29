package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

/** A timing proposal cannot re-use its veto calendar after a generation rollover. */
@SuppressWarnings("unchecked")
public final class BoardTrialReuse35Test {
    private static Map<String,Object> stats(EvolutionLoopR27 loop)throws Exception {
        var field=EvolutionLoopR27.class.getDeclaredField("genStats");
        field.setAccessible(true);
        return (Map<String,Object>)field.get(loop);
    }
    private static BoardGrowthR24 enter(EvolutionLoopR27 loop,int generation)throws Exception{
        loop.generation=generation;
        loop.stepDataset();
        return new BoardGrowthR24(loop.context(),CouplingGrowthR24Test.budget(),generation,stats(loop));
    }
    private static EvolutionLoopR27 loop(FeatureCacheR27 cache){
        return new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,new R27BirthGateTest.Recorder(),()->0L);
    }
    private static EvolutionLoopR27 resume(String state,FeatureCacheR27 cache){
        return EvolutionLoopR27.restore(state,new EvolutionLoopR27.Config(),cache,new R27BirthGateTest.Recorder(),()->0L);
    }
    private static Map<String,Object> trial(Map<String,Object> stats){
        return (Map<String,Object>)stats.get(BoardTimingR24.KEY);
    }
    @Test public void aRejectedPairCannotBeTriedAgainWithTheSameParent()throws Exception{
        var d=ReplayDatasetR27.synthetic(2000,33,new int[]{347});
        try(var f=new FeatureCacheR27(d);var l=loop(f)){
            var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
            var g=enter(l,1);
            var child=BoardActionStudyR24.train(g,p);
            var row=(Map<String,Object>)g.stats.get(BoardTimingR24.KEY);
            assertNotNull(row);assertNull(child);
            System.out.println("R35_ACTION_REUSE first="+row.get("state")+" blocks="+row.get("blocks"));
            assertEquals("VETO",row.get("state"));
            String old=JsonR27.write(row);
            var next=enter(l,2);
            long before=next.budget.spentThisGeneration();
            var duplicate=BoardActionStudyR24.train(next,p);
            var other=(Map<?,?>)next.stats.get(BoardTimingR24.KEY);
            System.out.println("R35_ACTION_REUSE second="+(other==null?"NONE":other.get("state"))
                    +" blocks="+(other==null?"NONE":other.get("blocks"))+" charge="+(next.budget.spentThisGeneration()-before));
            assertNull(duplicate);assertNull("one veto pair must stay spent",other);
            assertEquals(before,next.budget.spentThisGeneration());assertEquals(old,JsonR27.write(row));
            assertFalse(next.freshAction(p.withMeta(IdeaFamilyR27.meta("I04","GENERATE",1,137,"renamed"))));
            assertNull(BoardActionStudyR24.train(enter(l,3),p));
            assertEquals(old,JsonR27.write(row));
        }
    }
    @Test public void checkpointRestartsRejectOverlapEvenIfTheLaterLabelsOrDatasetHashChange()throws Exception{
        var source=ReplayDatasetR27.synthetic(2000,33,new int[]{347});
        var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
        String state;
        try(var f=new FeatureCacheR27(source);var l=loop(f)){
            var g=enter(l,1);
            BoardActionStudyR24.train(g,p);
            assertEquals("VETO",trial(g.stats).get("state"));
            l.generation=2;
            state=l.snapshot();
            var parsed=(Map<String,Object>)JsonR27.parse(state);
            var st=(Map<String,Object>)parsed.get("genStats");
            String seal=JsonR27.write(st.get(BoardTrialHistoryR35.KEY));
            try(var restored=resume(state,f)){
                assertEquals(seal,JsonR27.write(stats(restored).get(BoardTrialHistoryR35.KEY)));
                assertFalse(enter(restored,2).freshAction(p));
            }
            var row=trial(st);
            row.put("state","PROPOSED");
            assertThrows(IllegalStateException.class,()->resume(JsonR27.write(parsed),f));
            row.put("state","VETO");
            var cursor=(List<Object>)st.remove(BoardTrialHistoryR35.KEY);
            assertThrows(IllegalStateException.class,()->resume(JsonR27.write(parsed),f));
            st.put(BoardTrialHistoryR35.KEY,cursor);
            cursor.set(1,0L);
            assertThrows(IllegalStateException.class,()->resume(JsonR27.write(parsed),f));
        }
        for(var d:List.of(ReplayDatasetR27.synthetic(2000,878,null),ReplayDatasetR27.synthetic(2111,33,new int[]{347}))){
            assertNotEquals(source.datasetHash,d.datasetHash);
            try(var f=new FeatureCacheR27(d);var restored=resume(state,f)){
                var g=enter(restored,2);
                assertNull(BoardActionStudyR24.train(g,p));
                assertEquals(0L,g.budget.spentThisGeneration());
                assertNull(trial(g.stats));
            }
        }
        // Once both checks are entirely newer, the same executable is usable.
        var fresh=ReplayDatasetR27.synthetic(5000,33,null).tail(2000);
        try(var f=new FeatureCacheR27(fresh);var restored=resume(state,f)){
            var g=enter(restored,2);
            assertTrue(g.freshAction(p));
            BoardActionStudyR24.train(g,p);
            assertNotNull(trial(g.stats));
            assertTrue(g.budget.spentThisGeneration()>0);
        }
    }
    @Test public void diagnosisContinuesWithAnUnspentParentWithoutChangingRepairOrFusion()throws Exception{
        var d=BoardFieldR24Test.moving(1880,440,7,8,4);
        try(var f=new FeatureCacheR27(d);var l=loop(f)){
            var g=enter(l,1);
            var a=BoardParentsR24Test.path(g.c,TRANSPORT,1,1);
            var b=BoardParentsR24Test.path(g.c,POOL,2,2);
            var z=BoardParentsR24Test.path(g.c,RELATION,3,0);
            var parents=new BoardParentsR24(g,List.of(a,b,z));
            assertSame(b.spec,parents.selector);
            parents.propose("I13",new StatsR27.SplitMix(18));
            var t=trial(g.stats);
            assertTrue(t.containsKey("blocks"));
            String preserved=JsonR27.write(t);
            var next=enter(l,2);
            var resumed=new BoardParentsR24(next,List.of(b,z,a));
            assertNotNull(resumed.selector);
            assertNotEquals(b.hash(),resumed.selector.policyHash());
            assertSame(parents.repair,resumed.repair);
            assertSame(parents.left,resumed.left);
            assertSame(parents.right,resumed.right);
            resumed.propose("I13",new StatsR27.SplitMix(19));
            assertEquals(resumed.selector.policyHash(),trial(next.stats).get("parent"));
            assertEquals(preserved,JsonR27.write(t));
            var third=enter(l,3);
            assertFalse(third.freshAction(b.spec));
            assertNull(BoardActionStudyR24.propose(third,List.of(b)));
            assertEquals(0L,third.budget.spentThisGeneration());
        }
    }
    @Test public void budgetRefusalCannotBurnTheControlAndOriginalCursorsRemainReadable()throws Exception{
        var d=ReplayDatasetR27.synthetic(2000,33,new int[]{347});
        var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
        try(var f=new FeatureCacheR27(d);var l=loop(f)){
            var g=enter(l,1);
            var shortBudget=new BoardGrowthR24(g.c,new CreationBudgetR31(1L,2L,1L),1,g.stats);
            assertNull(BoardActionStudyR24.train(shortBudget,p));
            assertNull(trial(g.stats));
            assertFalse(g.stats.containsKey(BoardTrialHistoryR35.KEY));
            BoardActionStudyR24.train(g,p);
            assertEquals("VETO",trial(g.stats).get("state"));
            g.stats.remove(BoardTrialHistoryR35.KEY);
            trial(g.stats).remove(BoardTrialHistoryR35.RANGE);
            l.generation=2;
            try(var restored=resume(l.snapshot(),f)){
                var next=enter(restored,2);
                assertFalse(next.freshAction(p));
                assertNull(BoardActionStudyR24.train(next,p));
                assertEquals(0L,next.budget.spentThisGeneration());
            }
        }
    }
    @Test public void aRollingUpgradeMustNotForgetTheLastLegacyVeto()throws Exception{
        var source=ReplayDatasetR27.synthetic(2000,33,new int[]{347});
        var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
        String exact,unknown,tampered;
        try(var f=new FeatureCacheR27(source);var l=loop(f)){
            var g=enter(l,1);
            BoardActionStudyR24.train(g,p);
            assertEquals("VETO",trial(g.stats).get("state"));
            g.stats.remove(BoardTrialHistoryR35.KEY);
            trial(g.stats).remove(BoardTrialHistoryR35.RANGE);
            l.generation=2;
            unknown=l.snapshot();
            DevelopmentPairsR35.freeze(g.stats,g.c,1,l.creation,l.population,l.archive,List.of());
            assertTrue(g.stats.containsKey(DevelopmentPairsR35.KEY));
            exact=l.snapshot();
            var pair=(List<?>)g.stats.get(DevelopmentPairsR35.KEY);
            ((Map<String,Object>)pair.get(0)).put("from",1);
            tampered=l.snapshot();
        }
        var changed=ReplayDatasetR27.synthetic(2024,33,new int[]{347});
        try(var f=new FeatureCacheR27(changed)){
            for(String s:List.of(exact,unknown)){
                try(var restored=resume(s,f)){
                    var next=enter(restored,2);
                    assertFalse("overlapping legacy comparison",next.freshAction(p));
                    assertTrue(next.freshAction(BoardFieldR24Test.contract(RELATION,0,1)));
                    assertNull(BoardActionStudyR24.train(next,p));
                    assertEquals(0L,next.budget.spentThisGeneration());
                }
            }
            assertThrows(IllegalStateException.class,()->resume(tampered,f));
        }
        try(var f=new FeatureCacheR27(ReplayDatasetR27.synthetic(5000,33,null).tail(2000));
            var proved=resume(exact,f);var unproved=resume(unknown,f)){
            assertTrue(enter(proved,2).freshAction(p));
            assertFalse(enter(unproved,2).freshAction(p));
        }
    }
    @Test public void aRewrittenLegacyVerdictOrVetoCalendarIsRejectedBeforeReentry()throws Exception{
        var d=ReplayDatasetR27.synthetic(2000,33,new int[]{347});
        try(var f=new FeatureCacheR27(d);var l=loop(f)){
            var g=enter(l,1);
            BoardActionStudyR24.train(g,BoardFieldR24Test.contract(TRANSPORT,0,0));
            var t=trial(g.stats);
            g.stats.remove(BoardTrialHistoryR35.KEY);
            t.remove(BoardTrialHistoryR35.RANGE);
            l.generation=2;
            t.put("state","PROPOSED");
            t.put("policy",t.get("tested"));
            assertThrows(IllegalStateException.class,()->resume(l.snapshot(),f));
            t.put("state","VETO");
            t.remove("policy");
            var cuts=(List<Integer>)t.get("cuts");
            int mid=cuts.get(2);
            cuts.set(2,mid+1);
            assertThrows(IllegalStateException.class,()->resume(l.snapshot(),f));
            cuts.set(2,mid);
            t.put("generation",99);
            assertThrows(IllegalStateException.class,()->resume(l.snapshot(),f));
        }
    }
    @Test public void aFullCursorWillNotEvictAnActiveParentOrReopenPrunedIssues()throws Exception{
        var d=ReplayDatasetR27.synthetic(2000,33,new int[]{347});
        var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
        String prior;
        try(var f=new FeatureCacheR27(d);var l=loop(f)){
            var g=enter(l,1);
            var split=g.c.split;
            int first=new BoardCalendarR24(g.c,split.trainFrom,split.trainTo,MAX_LAG+1,24).cut(1,2);
            for(int i=0;i<BoardTrialHistoryR35.CAPACITY;i++){
                Map<String,Object> row=new LinkedHashMap<>();
                row.put("parent",StatsR27.sha256("already-tested-"+i));
                BoardTrialHistoryR35.spent(g,row,first,split.trainTo);
            }
            prior=JsonR27.write(g.stats.get(BoardTrialHistoryR35.KEY));
            assertFalse(g.freshAction(p));
            assertNull(BoardActionStudyR24.train(g,p));
            assertEquals(0L,g.budget.spentThisGeneration());
            assertEquals(prior,JsonR27.write(g.stats.get(BoardTrialHistoryR35.KEY)));
        }
        String compacted;
        try(var f=new FeatureCacheR27(ReplayDatasetR27.synthetic(5000,33,null).tail(2000));var l=loop(f)){
            var g=enter(l,2);
            var old=JsonR27.parse(prior);
            g.stats.put(BoardTrialHistoryR35.KEY,old);
            assertTrue(g.freshAction(p));
            BoardActionStudyR24.train(g,p);
            assertTrue(trial(g.stats).containsKey("blocks"));
            compacted=JsonR27.write(g.stats.get(BoardTrialHistoryR35.KEY));
            assertTrue(compacted.length()<prior.length());
            assertEquals(prior,JsonR27.write(old)); // a step rollback still has the complete old cursor
        }
        try(var f=new FeatureCacheR27(d);var l=loop(f)){
            var g=enter(l,3);
            g.stats.put(BoardTrialHistoryR35.KEY,JsonR27.parse(compacted));
            assertFalse(g.freshAction(p));
            assertFalse(g.freshAction(BoardFieldR24Test.contract(RELATION,0,1)));
        }
    }
}
