package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class SpoolWireR24Test {
    @Test public void readbackMustMatchExactlyEvenWithShortReads() throws Exception {
        byte[] expected = "已提交|任务保持原哈希".getBytes(StandardCharsets.UTF_8);
        WriterHoldFaultsR31.verifyWrittenR24(new ByteArrayInputStream(expected) {
            @Override public int read(byte[] data, int start, int max) {
                return super.read(data, start, Math.min(3,max));
            }
        },expected);
        for (int size : new int[]{0, expected.length-1,expected.length,expected.length+1,8193}) {
            byte[] bad = java.util.Arrays.copyOf(expected,size);
            if (size == expected.length) bad[3] ^= 1;
            try {
                WriterHoldFaultsR31.verifyWrittenR24(new ByteArrayInputStream(bad),size > 8192 ? bad : expected);
                fail("accepted bad envelope " + size);
            } catch (IOException rejected) {
                assertTrue(rejected.getMessage().startsWith("WRITER_SPOOL_"));
            }
        }
    }

    @Test public void releasedLaneYieldsBeforeFileIOAndFlushesExactlyOnce()throws Exception{
        java.util.concurrent.atomic.AtomicInteger phase=new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger writes=new java.util.concurrent.atomic.AtomicInteger();
        try(var task=new CooperativeContinuationR26<Integer>("writer-diagnostic",()->{
            var queue=new WriterHoldFaultsR31.AfterUnlockR24();
            try(var ignored=CooperativeContinuationR26.critical()){
                phase.set(1);queue.enqueue(writes::incrementAndGet);
                CooperativeContinuationR26.poll();
                assertEquals(0,writes.get());
            }
            phase.set(2);queue.flush();queue.flush();
            assertFalse(queue.pending());
            return writes.get();
        },()->phase.get()>0,()->{},System::nanoTime)){
            var paused=task.slice(200);
            assertNull(paused.error);assertFalse(paused.done);
            assertEquals(2,phase.get());assertEquals(0,writes.get());
            phase.set(0);var done=task.slice(200);
            assertNull(done.error);assertTrue(done.done);assertEquals(Integer.valueOf(1),done.result);
        }
    }
    @Test public void cancellationAfterCommitStillAttemptsTheOriginalWrite()throws Exception{
        var writes=new java.util.concurrent.atomic.AtomicInteger();
        var prepared=new java.util.concurrent.atomic.AtomicBoolean();
        var task=new CooperativeContinuationR26<Integer>("cancel-diagnostic",()->{
            var queue=new WriterHoldFaultsR31.AfterUnlockR24();
            queue.enqueue(writes::incrementAndGet);prepared.set(true);queue.flush();return writes.get();
        },prepared::get,()->{},System::nanoTime);
        try{
            assertFalse(task.slice(200).done);assertTrue(prepared.get());assertEquals(0,writes.get());
        }finally{task.close();}
        assertTrue(task.awaitTermination(3000));assertEquals(1,writes.get());
    }
}
