package com.ethk3.novaonepro;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import static org.junit.Assert.*;

public final class MainQueueProbe35Test {
    private final AtomicLong clock=new AtomicLong(0);
    private final ArrayDeque<Runnable> queue=new ArrayDeque<>();
    private final ArrayList<Long> firstSeen=new ArrayList<>();
    private final ArrayList<Long> delays=new ArrayList<>();
    private final ArrayList<String> where=new ArrayList<>();
    private final LifecycleHealthR963.MainQueueProbe probe=new LifecycleHealthR963.MainQueueProbe(
            queue::offer,clock::get,(at,ms,trace)->{firstSeen.add(at);delays.add(ms);where.add(trace);});

    @Test public void oneOutstandingCallbackAndNoPeerReadEvenDuringProlongedStall() throws Exception {
        probe.sample();
        for(long time:new long[]{1000,2000,3999}){
            clock.set(time);probe.sample();assertTrue(delays.isEmpty());
        }
        for(long time:new long[]{4000,4200,4500,5000,60000}){
            clock.set(time);probe.sample();
            assertEquals(1,delays.size());assertEquals(1,queue.size());
        }
        assertEquals(Long.valueOf(4000L),delays.get(0));
        assertTrue(where.get(0).contains("delayIsLowerBound=1"));
        assertTrue(where.get(0).contains("stackUnavailableWhileBlocked=1"));
        // The publication belongs to the UI callback. It can finish well before
        // the sampler is itself scheduled again.
        Thread owner=new Thread(queue.remove(),"test-main") {
            @Override public StackTraceElement[] getStackTrace(){throw new AssertionError("unsafe peer suspension");}
            @Override public void run(){super.run();}
        };
        owner.start();owner.join(5000);assertFalse(owner.isAlive());
        clock.addAndGet(20000);probe.sample();
        assertEquals(Long.valueOf(60000L),delays.get(1));
        assertEquals(firstSeen.get(0),firstSeen.get(1));
        assertTrue(where.get(1).contains("ackUptimeMs=60000|stackAtRecoveryOnly=1"));
        assertTrue(where.get(1).contains("MainQueueProbe$Ping.run"));
        assertFalse(where.get(1).contains("MainQueueProbe.sample"));
        assertTrue(where.get(1).split("\n").length<=25);
        probe.sample();assertEquals(1,queue.size());
        queue.remove().run();probe.sample();assertEquals(2,delays.size());
    }

    @Test public void noFalseStallWhenOnlySamplerWasDescheduled(){
        probe.sample();clock.set(3999);queue.remove().run();
        clock.set(9999);probe.sample();
        assertTrue(delays.isEmpty());
    }

    @Test public void delayedAckBetweenSamplesIsStillRecordedAtExactBoundary(){
        probe.sample();clock.set(4000);queue.remove().run();clock.set(10000);probe.sample();
        assertEquals(1,delays.size());assertEquals(Long.valueOf(4000L),delays.get(0));
        assertTrue(where.get(0).contains("stackAtRecoveryOnly=1"));
    }

    @Test public void rejectedPostsDoNotManufactureStallsOrPoisonLaterCallbacks(){
        var accepted=new java.util.concurrent.atomic.AtomicBoolean();
        var watcher=new LifecycleHealthR963.MainQueueProbe(callback->accepted.get()&&queue.offer(callback),
                clock::get,(at,ms,trace)->delays.add(ms));
        watcher.sample();clock.set(9000);watcher.sample();
        assertTrue(delays.isEmpty());assertTrue(queue.isEmpty());
        accepted.set(true);watcher.sample();queue.remove().run();watcher.sample();
        assertTrue(delays.isEmpty());
    }
}
