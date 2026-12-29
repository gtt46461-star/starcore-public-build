package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.CanonicalReplay35Test.JOB;
import static com.ethk3.novaonepro.HistoryContract35Test.TARGET;

/** Detached writer recovery uses the original Health receipts and the original snapshot. */
public final class DeferredDrain35AndroidTest {
    private static final String SOURCE="R35_OFFLINE_MATERIALIZER";
    private static int receipts(SQLiteDatabase db){
        return Integer.parseInt(text(db,"SELECT COUNT(DISTINCT event_id) FROM r31_runtime_fault WHERE operation='"+SOURCE+"'"));
    }
    @Test public void detachedMaterializerMakesRoomBeforeTheNextClaim()throws Exception{
        FutureTask<Void> worker=new FutureTask<>(()->{
            DbStore store=DeferredFlow35AndroidTest.store("drain");
            try{
                var db=store.readable();
                var s=SurfaceReplay35Test.original(false);
                byte[] bytes=DeferredEvidenceSnapshotR36.encode(s);
                String hash=DeferredEvidenceSnapshotR36.sha256(bytes);
                store.coordinatorR36().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"R35_DEFERRED_DRAIN_FIXTURE"),w->{
                    Batch34SchemaR930.ensure(w);
                    CanonicalReplay35Test.enqueue(w,s.header(),bytes,hash);
                    return true;
                });
                var first=DeferredEvidenceWriterR36.writeOne(store,TARGET,"first");
                assertTrue(first.status,first.success);
                int before=Integer.parseInt(text(db,"SELECT core_next_ordinal FROM "+JOB));
                assertTrue(before>0&&before<=16);
                for(int i=0;i<25;i++)WriterHoldFaultsR31.observe(SOURCE,false,i,201+i,false,
                        DatabaseCoordinator.CommitOutcome.COMMITTED);
                assertTrue(WriterHoldFaultsR31.deferResearch());
                String base=text(db,"SELECT core_next_ordinal||'/'||status||'/'||attempts FROM "+JOB);
                RealtimePressureGateR811.beginSettlement();
                try{
                    var refused=DeferredEvidenceWriterR36.writeOne(store,TARGET,"busy");
                    assertFalse(refused.success);
                    assertEquals("YIELD_REALTIME",refused.status);
                }finally{RealtimePressureGateR811.endSettlement();}
                assertEquals(base,text(db,"SELECT core_next_ordinal||'/'||status||'/'||attempts FROM "+JOB));
                assertTrue(WriterHoldFaultsR31.deferResearch());
                int after=before;
                for(int turn=0;turn<10&&after==before;turn++){
                    var result=DeferredEvidenceWriterR36.writeOne(store,TARGET,"resume");
                    after=Integer.parseInt(text(db,"SELECT core_next_ordinal FROM "+JOB));
                    System.out.println("R35_DEFERRED_CONTROL hash="+hash+" turn="+turn+" status="+result.status
                            +" before="+before+" after="+after+" queue="+WriterHoldFaultsR31.deferResearch());
                    assertEquals(result.status,after>before,result.success);
                    if(!result.success){
                        assertEquals(base,text(db,"SELECT core_next_ordinal||'/'||status||'/'||attempts FROM "+JOB));
                        SystemClock.sleep(90);
                    }
                }
                assertTrue("isolated writer must not depend on an attached service",after>before);
                assertTrue(after<=before+16);
                assertFalse(WriterHoldFaultsR31.deferResearch());
                int verified=receipts(db);
                assertTrue("confirmed originals required",verified>0);
                assertEquals(hash,text(db,"SELECT snapshot_hash FROM "+JOB));
                assertEquals("0",text(db,"SELECT count(*) FROM trades"));
                assertEquals("ok",text(db,"PRAGMA integrity_check"));
                try(SQLiteDatabase read=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals(verified,receipts(read));
                    assertEquals(""+after,text(read,"SELECT core_next_ordinal FROM "+JOB));
                    assertEquals(hash,DeferredEvidenceSnapshotR36.sha256(DeferredFlow35AndroidTest.readBody(read)));
                    assertEquals("PENDING",text(read,"SELECT status FROM "+JOB));
                    System.out.println("R35_DEFERRED_READBACK hash="+hash+" cursor="+after+" receipts="+verified);
                }
                return null;
            }finally{store.close();}
        });
        new Thread(worker,"r35-detached-materializer").start();
        worker.get(360,TimeUnit.SECONDS);
    }
}
