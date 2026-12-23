package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

/** The checkpoint may start collecting observations. It may never confirm
 * with the previous generation's control or consume a second RNG draw. */
public final class ControlBoundaryR24Test {
    private static EvolutionLoopR27.Config config(){
        var cfg=new EvolutionLoopR27.Config();
        cfg.births=6;cfg.minPerFamily=0;cfg.seed=117;cfg.i00PerGeneration=2;
        return cfg;
    }
    private static EvolutionLoopR27 loop(EvolutionLoopR27.Config cfg,FeatureCacheR27 cache){
        return new EvolutionLoopR27(cfg,cache,new R27BirthGateTest.Recorder(),()->0L);
    }
    private static EvolutionLoopR27 reopen(String text,EvolutionLoopR27.Config cfg,FeatureCacheR27 cache){
        return EvolutionLoopR27.restore(text,cfg,cache,new R27BirthGateTest.Recorder(),()->0L);
    }
    @SuppressWarnings("unchecked")
    private static String logical(NullEvolutionR27 run,boolean hasReplays){
        var receipt=(Map<String,Object>)JsonR27.parseCursorR24(run.snapshot());
        var state=(Map<String,Object>)JsonR27.parseCursorR24((String)receipt.get("loopSnapshot"));
        var stats=(Map<String,Object>)state.get("genStats");
        // These two real timings are measured separately on each replay.
        // Keep every candidate, cost rejection, RNG, counter and result.
        assertTrue(((Number)stats.remove("replayMs")).longValue()>=0);
        assertTrue(stats.containsKey("candidateReplayP95Ms"));
        Object percentile=stats.remove("candidateReplayP95Ms");
        long n=((Number)stats.get("developmentReplayCompleted")).longValue();
        assertTrue(n>=0);
        assertEquals(hasReplays,n>0);
        if(hasReplays)assertTrue(((Number)percentile).longValue()>=0);
        else assertNull(percentile);
        receipt.put("loopSnapshot",state);
        return JsonR27.writeCursorR24(receipt);
    }
    @Test public void shuffledStudyUsesReservedSeedOnlyOnceEvenAfterColdRestore(){
        // An insufficient joint history must not invent a fallback child.
        // Also exercise a long history that actually times the admitted set.
        restoredControl(350,false);
        restoredControl(1200,true);
    }
    private static void restoredControl(int size,boolean hasReplays){
        var data=ReplayDatasetR27.synthetic(size,87,new int[]{132});
        var cfg=config();
        try(var cache=new FeatureCacheR27(data);var a=loop(cfg,cache)){
            for(int i=1;i<5;i++)a.step();
            var sequence=new StatsR27.SplitMix(a.rng.state);
            // Halving may nominate experiments, but must be deterministic.
            a.step();
            assertEquals(6,a.step);assertTrue(a.controlDueR24());
            assertNull(a.nullEvolution.snapshot());assertNull(a.pendingConfirmation);
            assertThrows(IllegalStateException.class,()->FrozenConfirmationR30.freeze(a,0));
            String saved=a.snapshot();
            var state=(Map<?,?>)JsonR27.parseCursorR24(saved);
            sequence.state=Long.parseLong((String)state.get(EvolutionLoopR27.CONTROL_R24));
            long seed=sequence.nextLong(),end=a.rng.state;
            try(var copy=new FeatureCacheR27(data);var b=reopen(saved,cfg,copy)){
                assertTrue(b.controlDueR24());assertEquals(end,b.rng.state);
                var ids=new ArrayList<String>();for(var m:a.population)ids.add(m.hash());
                var after=new ArrayList<String>();for(var m:b.population)after.add(m.hash());
                assertEquals(ids,after);
                a.step();b.step();
                assertEquals(7,a.step);assertEquals(7,b.step);
                assertFalse(a.controlDueR24());assertFalse(b.controlDueR24());
                assertEquals(seed,a.nullEvolution.lastSeed);assertEquals(seed,b.nullEvolution.lastSeed);
                assertEquals(end,a.rng.state);assertEquals(end,b.rng.state);
                assertEquals(logical(a.nullEvolution,hasReplays),logical(b.nullEvolution,hasReplays));
                assertNotNull(a.nullEvolution.snapshot());
                assertEquals(Boolean.FALSE,b.nullEvolution.json().get("canGrantREAL"));
                assertEquals(1L,((Map<?,?>)b.nullEvolution.json().get("receipts")).get("completedGenerations"));
                assertFalse(b.snapshot().contains(EvolutionLoopR27.CONTROL_R24));
            }
        }
    }
    @Test public void changedSeedCountOrLostTicketFailBeforeConfirmAndInvalidInputDropsIt(){
        var cfg=config();
        try(var cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(230,79,new int[0]));var a=loop(cfg,cache)){
            for(int i=1;i<=5;i++)a.step();
            assertTrue(a.controlDueR24());
            String snap=a.snapshot();
            Map<?,?> data=(Map<?,?>)JsonR27.parseCursorR24(snap);
            assertNotNull(data.get("admittedControlR24"));
            assertThrows(IllegalStateException.class,()->reopen(snap.replace("admittedControlR24","lostControl"),cfg,cache));
            data.remove(EvolutionLoopR27.CONTROL_R24);
            assertThrows(IllegalStateException.class,()->reopen(JsonR27.writeCursorR24(data),cfg,cache));
            var mismatch=config();mismatch.births++;
            assertThrows(IllegalStateException.class,()->reopen(snap,mismatch,cache));
            try(var fork=a.preparedForkR30()){
                fork.rng.nextLong();
                assertThrows(IllegalStateException.class,fork::step);
                assertTrue(fork.controlDueR24());assertNull(fork.pendingConfirmation);
            }
            a.restartInvalidDevelopmentInput();
            assertFalse(a.controlDueR24());assertEquals(1,a.step);
            assertFalse(a.snapshot().contains(EvolutionLoopR27.CONTROL_R24));
        }
    }
}
