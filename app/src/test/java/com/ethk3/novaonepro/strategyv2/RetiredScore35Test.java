package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class RetiredScore35Test {
    @Test @SuppressWarnings("unchecked")
    public void fullRoundFailureStillPersistsItsOneCompleteScore() throws Exception{
        var d=Exposure35Test.dated(2160);
        var recorder=new R27BirthGateTest.Recorder();
        try(var f=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,recorder,()->0L)){
            var c=Exposure35Test.input(d,1,20).get(0);
            var field=EvolutionLoopR27.class.getDeclaredField("pending");field.setAccessible(true);
            loop.addPendingForTest(c.spec);
            var p=((List<EvolutionLoopR27.Pending>)field.get(loop)).get(0);
            p.tau=1;p.state="BORN";p.trace=c.trace;
            loop.stepHalving();
            String id=c.spec.policyHash();
            assertTrue(recorder.events.toString(),recorder.events.contains("P|"+id+"|RETIRED"));
            assertEquals(List.of("S|"+id+"|"+SplitR27.SELECT),
                    recorder.events.stream().filter(e->e.startsWith("S|"+id+"|")).toList());
            assertTrue(loop.population.isEmpty());
            assertNull(loop.pendingConfirmation);
        }
    }
}
