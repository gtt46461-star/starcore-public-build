package com.ethk3.novaonepro.strategyv2;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

import static org.junit.Assert.*;

public final class OwnerFrames35Test {
    private static String firstRead() {
        OwnerFramesR35.readerBoundary();
        return "first";
    }

    private static String secondRead() {
        OwnerFramesR35.readerBoundary();
        return "second";
    }

    private static String describe(OwnerFramesR35.Reader reader) {
        StringBuilder b=new StringBuilder();
        reader.append(b,40);
        return b.toString();
    }

    @Test public void recycledReaderAndNestedScopesCannotOverwriteTheOriginalCall() throws Exception {
        OwnerFramesR35.Reader first=new OwnerFramesR35.Reader(),nested=new OwnerFramesR35.Reader(),
                next=new OwnerFramesR35.Reader();
        assertTrue(describe(first).contains("READER_NOT_SAMPLED"));
        assertEquals("first",first.call(()->{
            try{
                nested.call(()->{secondRead();throw new IllegalArgumentException("PRIVATE_NOTE");});
                fail();
            }catch(IllegalArgumentException expected){assertEquals("PRIVATE_NOTE",expected.getMessage());}
            return firstRead();
        }));
        String previous=Thread.currentThread().getName();
        try {
            Thread.currentThread().setName("recycled-worker-next-request");
            assertEquals("second",next.call(OwnerFrames35Test::secondRead));
            assertFalse(describe(first).contains("recycled-worker-next-request"));
        } finally { Thread.currentThread().setName(previous); }
        assertTrue(describe(next).contains("READER_AT_SAMPLE|recycled-worker-next-request"));
        OwnerFramesR35.readerBoundary();
        assertTrue(describe(first).contains("OwnerFrames35Test.firstRead"));
        assertFalse(describe(first).contains("OwnerFrames35Test.secondRead"));
        assertTrue(describe(nested).contains("OwnerFrames35Test.secondRead"));
        assertFalse(describe(nested).contains("PRIVATE_NOTE"));
        assertTrue(describe(next).contains("OwnerFrames35Test.secondRead"));
        assertFalse(describe(next).contains("OwnerFrames35Test.firstRead"));
    }

    @Test public void blockingThreadDoesNotHaveToRespondToAnyStackRequest() throws Exception {
        CountDownLatch waiting=new CountDownLatch(1),release=new CountDownLatch(1);
        AtomicInteger unsafe=new AtomicInteger();
        OwnerFramesR35.Reader reader=new OwnerFramesR35.Reader();
        FutureTask<Integer> blocked=new FutureTask<>(()->reader.call(()->{
            OwnerFramesR35.readerBoundary();
            waiting.countDown();
            release.await();
            return 17;
        }));
        Thread victim=new Thread(blocked,"starcore-r35-stalled-reader"){
            @Override public StackTraceElement[] getStackTrace(){
                unsafe.incrementAndGet();throw new AssertionError("ART peer request");
            }
        };
        victim.start();
        try{
            assertTrue(waiting.await(10,TimeUnit.SECONDS));
            String reports=OwnerFramesR35.threads(false,30,200000);
            assertTrue(reports.contains("THREAD|starcore-r35-stalled-reader|"));
            assertTrue(reports.contains("OWNER_SAMPLE|nanoTime="));
            assertTrue(describe(reader).contains("|historical=1"));
            assertTrue(describe(reader).contains("OwnerFrames35Test.lambda$blockingThread"));
            assertFalse(blocked.isDone());
            assertTrue(OwnerFramesR35.threads(true,18,200000).contains("starcore-r35-stalled-reader"));
            assertTrue(OwnerFramesR35.threads(false,30,15).contains("TRUNCATED"));
        } finally {
            release.countDown();victim.join(5000);
        }
        assertEquals(Integer.valueOf(17),blocked.get(1,TimeUnit.SECONDS));
        assertFalse(victim.isAlive());assertEquals(0,unsafe.get());
    }

    @Test public void inactiveOwnersRemainUnknownAndFramesAreNotShared()throws Exception {
        Thread unrelated=new Thread();
        assertNull(OwnerFramesR35.last(unrelated));
        OwnerFramesR35.request();
        OwnerFramesR35.offer();
        OwnerFramesR35.Sample sample=OwnerFramesR35.last(Thread.currentThread());
        assertNotNull(sample);
        OwnerFramesR35.offer();
        assertSame(sample,OwnerFramesR35.last(Thread.currentThread()));
        StackTraceElement[] copy=sample.frames(1);
        assertEquals(1,copy.length);
        copy[0]=null;assertNotNull(sample.frames(1)[0]);
        assertTrue(sample.frames(128).length<=40);
        assertNull(OwnerFramesR35.last(unrelated));
    }
}
