package com.ethk3.novaonepro;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FaultControl35Test {
    @Test public void earlyWakeDisplacesScheduledTaskAndOldGenerationCannotRestart(){
        long[] now={100};
        List<Runnable> tasks=new ArrayList<>();
        List<Long> delays=new ArrayList<>();
        FaultControlLoopR334.Scheduler scheduler=new FaultControlLoopR334.Scheduler(){
            public boolean postDelayed(Runnable r,long delay){
                delays.add(delay);tasks.add(r);return true;
            }
            public void remove(Runnable r){tasks.remove(r);}
        };
        AtomicInteger calls=new AtomicInteger();
        FaultControlLoopR334[] ref=new FaultControlLoopR334[1];
        FaultControlLoopR334 loop=new FaultControlLoopR334(2000,()->now[0],scheduler,()->{
            if(calls.incrementAndGet()==2)assertTrue(ref[0].requestEarlier(25));
        });
        ref[0]=loop;
        loop.start();loop.start();tasks.remove(0).run();assertEquals(1,tasks.size());
        Runnable old=tasks.get(0);
        assertTrue(loop.requestEarlier(50));assertTrue(loop.requestEarlier(70));
        old.run();assertEquals(1,calls.get());assertEquals(1,tasks.size());
        now[0]+=50;tasks.remove(0).run();
        assertEquals(Arrays.asList(0L,2000L,50L,25L),delays);
        Runnable displaced=tasks.get(0);
        loop.stop();assertFalse(loop.requestEarlier(1));assertTrue(tasks.isEmpty());
        loop.start();displaced.run();assertEquals(2,calls.get());assertEquals(1,tasks.size());
        tasks.remove(0).run();loop.stop();assertEquals(3,calls.get());assertTrue(tasks.isEmpty());
    }
}
