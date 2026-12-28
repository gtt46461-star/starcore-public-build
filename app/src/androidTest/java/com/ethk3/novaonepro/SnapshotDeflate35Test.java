package com.ethk3.novaonepro;

import java.io.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.Test;
import static com.ethk3.novaonepro.DeferredEvidenceSnapshotR36.*;
import static org.junit.Assert.*;

public final class SnapshotDeflate35Test {
    static byte[] frame(byte[] payload)throws Exception{
        var dest=new ByteArrayOutputStream();
        try(var in=new GZIPInputStream(new ByteArrayInputStream(payload))){
            byte[] buffer=new byte[16384];
            int n;
            while((n=in.read(buffer))!=-1)dest.write(buffer,0,n);
        }
        return dest.toByteArray();
    }
    static byte[] previous(byte[] frame)throws Exception{
        var dest=new ByteArrayOutputStream();
        try(var gzip=new GZIPOutputStream(dest,32768)){gzip.write(frame);}
        return dest.toByteArray();
    }
    @Test public void sameFieldsAndOriginalLegacyDigestStillRecover()throws Exception{
        var results=SurfaceReplay35Test.runNumerical(false);
        String actionHash=K3ActionSpaceEngine.actionSpaceHash(results.actions);
        var fast=encodeRuntimeResult(results,null,actionHash);
        assertArrayEquals(encode(fromRuntimeResult(results,null)),fast.bytes);
        byte[] bytes=frame(fast.bytes),legacy=previous(bytes);
        String original=sha256(legacy);
        var before=decodeCached(legacy,original);
        var next=decodeCached(fast.bytes,fast.sha256);
        assertEquals(actionHash,K3ActionSpaceEngine.actionSpaceHash(before.positionActions()));
        assertEquals(next.recordHash,before.recordHash);
        assertEquals(1200,before.actions.size());assertEquals(100,next.numbers.size());
        assertArrayEquals(bytes,frame(encode(before)));
        assertArrayEquals(bytes,frame(encode(next)));
        assertEquals(original,sha256(legacy));
        for(byte[] z:new byte[][]{legacy,fast.bytes}){
            byte[] corrupt=z.clone();
            corrupt[z.length-8]^=1;
            assertThrows(IllegalArgumentException.class,()->decodeCached(corrupt,sha256(z)));
            assertThrows(IllegalStateException.class,()->decode(corrupt));
            assertThrows(IllegalStateException.class,()->decode(Arrays.copyOf(z,z.length-3)));
        }
        System.out.println("R35_STREAM_COMPAT fields="+bytes.length+" legacy="+legacy.length+" fast="+fast.bytes.length);
    }
    @Test public void liveOwnerCanAbortEncodingAndThePreparedFileBeforeItsLock()throws Exception{
        var result=SurfaceReplay35Test.runNumerical(false);
        String actions=K3ActionSpaceEngine.actionSpaceHash(result.actions);
        var control=encodeRuntimeResult(result,null,actions);
        var calls=new AtomicInteger();
        var live=encodeRuntimeResult(result,null,actions,calls::incrementAndGet);
        assertTrue(calls.get()>=4);
        assertArrayEquals(control.bytes,live.bytes);
        assertEquals(control.sha256,live.sha256);
        var refused=new IllegalStateException("R366_DURABLE_LEASE_FENCE_LOST:SNAPSHOT_ACTIONS");
        var index=new AtomicInteger();
        assertSame(refused,assertThrows(IllegalStateException.class,()->
                encodeRuntimeResult(result,null,actions,()->{if(index.incrementAndGet()==2)throw refused;})));
        assertEquals(2,index.get());
        var r=HistoryContract35Test.request(result.context.targetIssue,HistoryContract35Test.P+200,
                HistoryContract35Test.P+60000).withHistoryHash(result.context.historyHash);
        // A null store is intentional. Touching its private files after revocation must fail this test.
        assertSame(refused,assertThrows(IllegalStateException.class,()->
                PreparedCanonicalStoreR335.save(null,r,result,live,()->{throw refused;})));
        assertArrayEquals(control.bytes,encodeRuntimeResult(result,null,actions).bytes);
    }

    @Test public void sameSizeCeilingRetriesOnlyOversizedDeflation()throws Exception{
        byte[] bytes=new byte[1024*1024];
        for(int i=0;i<bytes.length;i++)bytes[i]=(byte)(i%61);
        byte[] old=previous(bytes);
        var n=new AtomicInteger();
        SnapshotDeflateR35.Fields fields=out->{n.incrementAndGet();out.write(bytes);};
        var quick=SnapshotDeflateR35.compressed(fields,AppConfig.R36_SNAPSHOT_MAX_BYTES);
        assertEquals(1,n.get());assertTrue(quick.length>old.length);
        n.set(0);
        assertArrayEquals(old,SnapshotDeflateR35.compressed(fields,old.length));
        assertEquals(2,n.get());
        n.set(0);
        var tooBig=assertThrows(IllegalStateException.class,()->SnapshotDeflateR35.compressed(fields,old.length-1));
        assertTrue(tooBig.getMessage(),tooBig.getMessage().startsWith("SNAPSHOT_TOO_LARGE:"));
        assertEquals(2,n.get());
        var io=new IOException("source failed");
        n.set(0);
        assertSame(io,assertThrows(IOException.class,()->SnapshotDeflateR35.compressed(out->{
            n.incrementAndGet();throw io;
        },1024)));
        assertEquals(1,n.get());
        assertThrows(IllegalArgumentException.class,()->SnapshotDeflateR35.compressed(fields,AppConfig.R36_SNAPSHOT_MAX_BYTES+1));
    }
}
