package com.ethk3.novaonepro;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FetchHandoff35Test {
    @Test public void stalledSnapshotDoesNotTakeTheNextHealthyPollSlot()throws Exception{
        var publisher=new LiveProjectionR24.Cadence();
        var handoff=new FetchHandoffR35(()->System.nanoTime()/1000000);
        handoff.reset(1);
        var slow=Executors.newSingleThreadExecutor();
        var network=Executors.newSingleThreadExecutor();
        var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        var called=new AtomicInteger();
        try{
            Future<?> first=network.submit(()->{
                assertTrue(handoff.offer(1,FetchHandoffR35.Kind.CADENCE,t->{slow.execute(t);return true;},()->publisher.request(()->{
                    entered.countDown();
                    try{release.await(4,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                })));
            });
            assertTrue(entered.await(2,TimeUnit.SECONDS));
            var second=network.submit(called::incrementAndGet);
            int finished;
            try{finished=second.get(1,TimeUnit.SECONDS);}
            catch(TimeoutException late){finished=0;}
            System.out.println("SYNTHETIC poll while cadence publish blocked="+finished);
            assertEquals(1,finished);
            release.countDown();
            first.get(3,TimeUnit.SECONDS);
        }finally{release.countDown();slow.shutdownNow();network.shutdownNow();}
    }

    @Test public void staleCallbacksCannotDrainSuccessorOrOverwriteNewerProjection(){
        var queue=new ArrayDeque<Runnable>();var actual=new ArrayList<Integer>();
        var handoff=new FetchHandoffR35(()->1L);
        handoff.reset(8);
        assertTrue(handoff.offer(8,FetchHandoffR35.Kind.NEW_HEAD,queue::offer,()->fail("cancelled")));
        handoff.reset(9);
        assertFalse(handoff.offer(8,FetchHandoffR35.Kind.CADENCE,queue::offer,()->fail("stale")));
        assertFalse(handoff.offer(9,FetchHandoffR35.Kind.NEW_HEAD,r->false,()->fail("rejected")));
        for(int n=0;n<1000;n++){
            final int i=n;
            assertTrue(handoff.offer(9,FetchHandoffR35.Kind.NEW_HEAD,queue::offer,()->actual.add(i)));
        }
        assertTrue(handoff.offer(9,FetchHandoffR35.Kind.SAME_HEAD,queue::offer,()->actual.add(2000)));
        assertEquals(3,queue.size());while(!queue.isEmpty())queue.remove().run();
        assertEquals(Arrays.asList(999,2000),actual);
        assertEquals(999L,handoff.snapshot().get("merged"));
        assertEquals(2L,handoff.snapshot().get("rejected"));
        assertEquals(1L,handoff.snapshot().get("invalidated"));
    }
}
