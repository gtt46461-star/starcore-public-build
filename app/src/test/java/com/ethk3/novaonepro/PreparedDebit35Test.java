package com.ethk3.novaonepro;

import java.io.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class PreparedDebit35Test {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    static final String SCOPE="files/r335-prepared-canonical",OWNER="r335-prepared:fixed";
    static StorageBudgetR31 budget(File root,StorageBudgetR31.Space space)throws Exception {
        return new StorageBudgetR31(root,new StorageBudgetR31.Config(16L<<20,16L<<20,1024,8192,"HOST_CAPACITY_FIXTURE"),space);
    }
    static StorageBudgetR31.Reservation reserve(StorageBudgetR31 b,long length)throws Exception {
        return b.reservePreparedR35(OWNER,9,SCOPE,length);
    }
    static long inspect(File root,long charged,StorageBudgetR31.Reservation r)throws Exception{
        byte[] raw=Files.readAllBytes(new File(root,"files/r31-storage/ledger.bin").toPath());
        int end=raw.length-32;
        assertArrayEquals(Arrays.copyOfRange(raw,end,raw.length),
                MessageDigest.getInstance("SHA-256").digest(Arrays.copyOf(raw,end)));
        try(DataInputStream data=new DataInputStream(new ByteArrayInputStream(raw,0,end))){
            data.readInt();
            long serial=data.readLong();data.readUTF();
            assertEquals(1,data.readInt());
            assertEquals(r.id,data.readUTF());assertEquals(OWNER,data.readUTF());
            assertEquals("CACHE",data.readUTF());assertEquals(SCOPE,data.readUTF());data.readUTF();
            assertEquals(9,data.readLong());assertEquals(r.generation,data.readLong());
            long growth=PreparedCanonicalAdmissionR343.physicalGrowthBound(charged);
            assertEquals(growth,data.readLong());assertEquals(growth,data.readLong());
            assertEquals(charged,data.readLong());
            System.out.println("PREPARED_DEBIT owner="+r.id+" growth="+growth+" logical="+charged+
                    " durableLedgerWrites="+(serial-r.generation));
            return serial-r.generation;
        }
    }
    @Test public void firstWriteIsChargedInOnePublicationBeforeAnyPayload()throws Exception {
        for(int bytes:new int[]{1,65535,65536,65537,1582840}){
            File root=temp.newFolder();File directory=new File(root,SCOPE);
            assertTrue(directory.mkdirs());File payload=new File(directory,"recovery.bin");
            var budget=budget(root,f->100L<<20);
            try(var grant=reserve(budget,bytes)){
                assertFalse(payload.exists());
                assertEquals(1,inspect(root,bytes,grant));
                var reopened=budget(root,f->100L<<20);
                assertEquals(0,reopened.recoverReservations());
                var e=assertThrows(StorageBudgetR31.Rejected.class,()->reserve(reopened,bytes));
                assertEquals("SCOPE_ALREADY_OWNED",e.reason);
                try(var sink=new FileOutputStream(payload)){sink.write(new byte[bytes]);sink.getFD().sync();}
                assertEquals(PreparedCanonicalAdmissionR343.physicalGrowthBound(bytes)-bytes,
                        ((Number)reopened.snapshot().get("unallocatedReservationBytes")).longValue());
            }
            assertEquals(bytes,payload.length());
            assertTrue(((List<?>)budget(root,f->100L<<20).snapshot().get("owners")).isEmpty());
        }
    }
    @Test public void recheckFreeSpaceAndReleaseAfterFailedAdmission()throws Exception{
        File root=temp.newFolder();var reads=new AtomicInteger();
        var low=budget(root,f->reads.incrementAndGet()==1?100L<<20:1);
        var e=assertThrows(StorageBudgetR31.Rejected.class,()->reserve(low,130000));
        assertEquals("FREE_SPACE_RESERVE",e.reason);
        assertTrue(reads.get()>=2);
        var good=budget(root,f->100L<<20);
        assertTrue(((List<?>)good.snapshot().get("owners")).isEmpty());
        try(var grant=reserve(good,130000)){assertEquals(9,grant.fence);}
    }
    @Test public void cancelledAdmissionAndBoundsNeverAcquireOrWrite()throws Exception{
        File root=temp.newFolder();var b=budget(root,f->100L<<20);
        Thread.currentThread().interrupt();
        try{assertEquals("CANCELLED",assertThrows(StorageBudgetR31.Rejected.class,()->reserve(b,32000)).reason);}
        finally{Thread.interrupted();}
        for(long n:new long[]{0,-1,1+(16L<<20),Long.MAX_VALUE})assertThrows(IllegalArgumentException.class,()->reserve(b,n));
        assertFalse(new File(root,"files/r31-storage/ledger.bin").exists());
    }
}
