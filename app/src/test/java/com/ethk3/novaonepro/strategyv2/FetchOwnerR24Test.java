package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

/** Both entry points contend on the same slot in a scheduled/recovery race. */
public class FetchOwnerR24Test {
    @Test public void concurrentPollAndRecoveryCannotOverlapOrClearPriorFailures() throws Exception {
        var f=new FetchBackoffR30(()->500_000L);
        assertTrue(f.tryBegin());
        f.end(false);
        var inside=new AtomicInteger();
        var maximum=new AtomicInteger();
        var attempts=new AtomicInteger();
        var polls=new AtomicInteger();
        var recovery=new AtomicInteger();
        var gate=new CountDownLatch(1);
        var workers=java.util.concurrent.Executors.newFixedThreadPool(8);
        var jobs=new java.util.ArrayList<java.util.concurrent.Future<?>>();
        try{
            for(int lane=0;lane<8;lane++){
                boolean isPoll=(lane&1)==0;
                jobs.add(workers.submit(()->{
                    gate.await();
                    for(int i=0;i<1200;i++){
                        attempts.incrementAndGet();
                        FetchBackoffR30.RecoveryR24 slot=null;
                        if(isPoll){if(!f.tryBegin())continue;}
                        else if((slot=f.tryRecoveryR24())==null)continue;
                        try {
                            maximum.accumulateAndGet(inside.incrementAndGet(),Math::max);
                            (isPoll?polls:recovery).incrementAndGet();
                        }finally{
                            inside.decrementAndGet();
                            if(isPoll)f.end(false);else slot.close();
                        }
                    }
                    return null;
                }));
            }
            gate.countDown();
            for(var job:jobs)job.get(30,java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(polls.get()+recovery.get()>0);
            assertEquals(1,maximum.get());
            assertEquals(0,inside.get());
            assertEquals(attempts.get(),polls.get()+recovery.get()+f.rejectedConcurrent());
            assertEquals(1+polls.get(),f.consecutiveFailures());
            assertFalse(f.inFlight());
        }finally{workers.shutdownNow();}
    }

    @Test public void abandonedAndRecoveryRequestsDoNotForgeHealthOrReleaseANewerRequest(){
        var f=new FetchBackoffR30(()->500000L);
        for(int i=0;i<3;i++){
            assertTrue(f.tryBegin());
            assertNull(f.tryRecoveryR24());
            f.end(false);
        }
        assertTrue(f.tryBegin());
        f.abandonUnsentPollR24();
        var prior=f.tryRecoveryR24();
        assertNotNull(prior);
        assertFalse(f.tryBegin());
        f.end(true);
        f.abandonUnsentPollR24();
        assertNull(f.tryRecoveryR24());
        prior.close();
        try(var next=f.tryRecoveryR24()){
            assertNotNull(next);
            prior.close();
            assertFalse(f.tryBegin());
            assertNull(f.tryRecoveryR24());
        }
        assertTrue(f.tryBegin());
        prior.close();
        assertTrue(f.inFlight());
        assertEquals(4000,f.nextDelayMs(false,Long.MIN_VALUE));
        f.end(true);
        assertEquals(0,f.consecutiveFailures());
        assertFalse(f.inFlight());
    }

    @Test public void aThrowingRecoveryLeavesTheSingleSlotUsable() {
        var f=new FetchBackoffR30();
        assertThrows(IllegalStateException.class,()->{
            try(var recovery=f.tryRecoveryR24()){
                assertNotNull(recovery);
                throw new IllegalStateException("offline");
            }
        });
        assertTrue(f.tryBegin());
        assertNull(f.tryRecoveryR24());
        f.end(true);
        assertEquals(1,f.rejectedConcurrent());
    }
}
