package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

/** An interrupted proposer must keep the exact candidate tape and debits.
 * No offline win-rate evidence is produced by this scheduler fixture. */
public class BoardPauseR24Test {
    @SuppressWarnings("unchecked")
    static String propose(ReplayDatasetR27 d,boolean pause) throws Exception {
        var cfg=new EvolutionLoopR27.Config();cfg.births=90;
        var sink=new R27BirthGateTest.Recorder();
        try(var f=new FeatureCacheR27(d);var e=new EvolutionLoopR27(cfg,f,sink,()->0L)){
            e.generation=3;
            BranchScheduleR24Test.addArchive(e,BranchTrialR24Test.signalParent(1,.6),BranchTrialR24Test.signalParent(2,.6));
            e.step();
            assertEquals(2,e.step);
            if(!pause)e.step();
            else {
                AtomicInteger seen=new AtomicInteger(),starts=new AtomicInteger(),requested=new AtomicInteger();
                try(var worker=new CooperativeContinuationR26<>("ten-site-generation",()->{
                    starts.incrementAndGet();e.step();return e.step;
                },()->{
                    int n=seen.incrementAndGet();
                    if((n<=1024?n%32==0:n%8192==0)&&requested.get()<128){
                        requested.incrementAndGet();return true;
                    }
                    return false;
                },()->{},System::nanoTime)){
                    int slices=0;
                    for(;;){
                        assertTrue(++slices<2000);
                        var s=worker.slice(200);
                        if(s.error!=null)throw new AssertionError(s.error);
                        if(s.done){assertEquals(3,s.result.intValue());break;}
                    }
                    assertEquals(1,starts.get());assertTrue(requested.get()>=32);
                    assertTrue(slices>requested.get());
                }
            }
            assertEquals(3,e.step);
            var cursor=(Map<String,Object>)JsonR27.parseCursorR24(e.snapshot());
            var pending=(List<Object>)cursor.get("pending");
            assertFalse(pending.isEmpty());
            assertTrue(JsonR27.write(pending).contains("field_"));
            assertTrue(e.creation.spentThisGeneration()>0);
            return JsonR27.write(Arrays.asList(pending,cursor.get("rng"),cursor.get("creationBudgetR31")));
        }
    }
    @Test public void oneGenerationResumesWithoutRecreatingProposalsOrDoubleCharging() throws Exception {
        var d=ReplayDatasetR27.synthetic(1050,1135,null);
        String expected=propose(d,false),resumed=propose(d,true);
        assertEquals(StatsR27.sha256(expected),StatsR27.sha256(resumed));
        assertEquals(expected,resumed);
    }
}
