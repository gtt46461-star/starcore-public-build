package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.io.File;
import java.util.HashSet;
import java.util.Objects;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.CanonicalReplay35Test.JOB;
import static com.ethk3.novaonepro.HistoryContract35Test.TARGET;

/** Explicit follow-up to an interrupted inspection run with a retained action page.
 * Original rows, receipts and attempts must survive the upgrade unchanged. */
public final class DeferredPriorPage35AndroidTest {
    @Test public void nextActionAfterInterruptedDetachedWrite() {
        DbStore store=DeferredFlow35AndroidTest.store("deferred");
        try{
            var db=store.readable();
            File outbox=new File(store.contextForR26().getNoBackupFilesDir(),"r344-writer-fault-spool");
            var original=events(outbox);
            assertTrue("requires the interrupted inspection store",original.size()>=WriterHoldFaultsR31.RESEARCH_BACKPRESSURE_AT);
            String hash=text(db,"SELECT snapshot_hash FROM "+JOB);
            assertEquals(hash,DeferredEvidenceSnapshotR36.sha256(DeferredFlow35AndroidTest.readBody(db)));
            int before=cursor(db);
            assertTrue(before>0&&before<1200);
            assertEquals("RETRY_WAIT",text(db,"SELECT status FROM "+JOB));
            assertEquals("0",text(db,"SELECT attempts FROM "+JOB));
            assertTrue(DeferredWaitR34.isWriterBackpressure(text(db,"SELECT last_error FROM "+JOB)));
            assertTrue(WriterHoldFaultsR31.deferResearch());
            String base=text(db,"SELECT status||'/'||attempts||'/'||last_error FROM "+JOB);
            int advanced=before;
            for(int i=0;i<16&&advanced==before;i++){
                var result=DeferredEvidenceWriterR36.writeOne(store,TARGET,"detached-recovery");
                advanced=cursor(db);
                System.out.println("R35_RETAINED_STEP pid="+android.os.Process.myPid()+" from="+before+
                        " to="+advanced+" state="+result.status+" queue="+WriterHoldFaultsR31.deferResearch());
                if(!result.success){
                    assertEquals("YIELD_WRITER_DRAIN",result.status);
                    assertEquals(before,advanced);
                    assertEquals(base,text(db,"SELECT status||'/'||attempts||'/'||last_error FROM "+JOB));
                    SystemClock.sleep(100);
                }else{
                    assertEquals("ACTION_SLICE_"+before+"_"+advanced,result.status);
                    assertEquals(advanced,result.actionRows);
                    assertTrue(advanced>before);
                }
            }
            assertTrue(advanced>before&&advanced<=1200);
            assertFalse(WriterHoldFaultsR31.deferResearch());
            original.removeAll(events(outbox));
            int retired=original.size();
            assertTrue(retired>0);
            try(SQLiteDatabase read=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals(advanced,cursor(read));
                assertEquals(hash,DeferredEvidenceSnapshotR36.sha256(DeferredFlow35AndroidTest.readBody(read)));
                assertEquals("PENDING",text(read,"SELECT status FROM "+JOB));
                assertEquals("0",text(read,"SELECT count(*) FROM trades"));
                assertEquals("0",text(read,"SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+" WHERE event_type='FULL'"));
                try(var c=read.rawQuery("SELECT event_id FROM r31_runtime_fault",null)){
                    while(c.moveToNext())original.remove(c.getString(0));
                }
                assertTrue("lost writer originals",original.isEmpty());
                assertEquals("ok",text(read,"PRAGMA integrity_check"));
                System.out.println("R35_RETAINED_READBACK hash="+hash+" cursor="+advanced+" ack="+retired);
            }
        }finally{store.close();}
    }
    /** Run in another process after the original materializer has completed.
     * Require real pending events. No fixture insertion or queue reset is allowed. */
    @Test public void healthOwnerAcknowledgesRemainingEventsWithoutReplayingTheCompletedPage() throws Exception {
        DbStore store=DeferredFlow35AndroidTest.store("deferred");
        HandlerThread thread=new HandlerThread("health-restart-35");
        try {
            var db=store.readable();
            File outbox=new File(store.contextForR26().getNoBackupFilesDir(),"r344-writer-fault-spool");
            var pending=events(outbox);
            assertFalse("requires an outstanding spool after restart",pending.isEmpty());
            // Fewer than 20 queued incidents can survive a restart before Health
            // creates its schema. The final independent reader must still find every ID.
            boolean hasLedger="1".equals(text(db,"SELECT count(*) FROM sqlite_master "
                    +"WHERE type='table' AND name='r31_runtime_fault'"));
            var ledger=hasLedger?acknowledged(db):new HashSet<String>();
            int issued=pending.size();
            assertTrue(java.util.Collections.disjoint(pending,ledger));
            String hash=text(db,"SELECT snapshot_hash FROM "+JOB);
            var snapshot=DeferredEvidenceSnapshotR36.decodeCached(DeferredFlow35AndroidTest.readBody(db),hash);
            String state="SELECT status||'/'||attempts||'/'||completed_at||'/'||record_hash FROM "+JOB;
            String before=text(db,state);
            assertTrue(before.startsWith("COMPLETED/"));
            assertEquals(1200,cursor(db));
            CountDownLatch done=new CountDownLatch(1);
            var fault=new AtomicReference<Throwable>();
            thread.start();
            var handler=new Handler(thread.getLooper());
            FaultControlLoopR334 loop=new FaultControlLoopR334(1000,SystemClock::elapsedRealtime,
                    new FaultControlLoopR334.Scheduler(){
                        @Override public boolean postDelayed(Runnable r,long delay){return handler.postDelayed(r,delay);}
                        @Override public void remove(Runnable r){handler.removeCallbacks(r);}
                    },()->{
                        try{
                            assertTrue(store.coordinatorR36().outsideWriterR24());
                            assertFalse(db.inTransaction());
                            WriterHoldFaultsR31.drainControlSliceR32(store);
                            if(!WriterHoldFaultsR31.hasWorkR35()&&events(outbox).isEmpty())done.countDown();
                        }catch(Throwable ex){fault.compareAndSet(null,ex);done.countDown();}
                    });
            try{
                DatabaseCoordinator.attachFaultControlR35(loop);
                loop.start();
                assertTrue("pending events after bounded control turns",done.await(120,TimeUnit.SECONDS));
                if(fault.get()!=null)throw new AssertionError(fault.get());
            }finally{
                DatabaseCoordinator.detachFaultControlR35(loop);
                loop.stop();
                thread.quitSafely();
                thread.join(10000);
            }
            assertFalse(thread.isAlive());
            assertEquals(0,loop.snapshot()[4]);
            assertTrue(events(outbox).isEmpty());
            assertEquals(0,DeferredEvidenceWriterR36.drainAvailable(store,2,"after-restart").attempted);
            assertEquals(0,DeferredEvidenceWriterR36.drainSettledCatchup(store,2,"after-restart").attempted);
            try(SQLiteDatabase read=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var receipts=acknowledged(read);
                assertTrue(receipts.containsAll(pending));
                assertTrue(receipts.containsAll(ledger));
                assertEquals(before,text(read,state));
                assertEquals(1200,cursor(read));
                assertEquals(hash,DeferredEvidenceSnapshotR36.sha256(DeferredFlow35AndroidTest.readBody(read)));
                SurfaceReplayR35.verifyRows(read,snapshot);
                assertEquals("1",text(read,"SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+
                        " WHERE event_type='FULL' AND stage='FULL_EVIDENCE_COMPLETED'"));
                assertEquals("0",text(read,"SELECT count(*) FROM trades"));
                assertEquals("0",text(read,"SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION));
                System.out.println("R35_HEALTH_RESTART hash="+hash+" pid="+android.os.Process.myPid()+
                        " retired="+issued+" receipts="+receipts.size()+" turns="+loop.snapshot()[2]);
            }
        }finally{
            if(thread.isAlive()){thread.quitSafely();thread.join(10000);}
            store.close();
        }
    }
    private static HashSet<String> acknowledged(SQLiteDatabase read){
        var ids=new HashSet<String>();
        try(var c=read.rawQuery("SELECT event_id FROM r31_runtime_fault",null)){
            while(c.moveToNext())assertTrue(ids.add(c.getString(0)));
        }
        return ids;
    }
    private static int cursor(SQLiteDatabase db){
        int n=Integer.parseInt(text(db,"SELECT next_action_ordinal FROM "+JOB));
        assertEquals(""+n,text(db,"SELECT count(*) FROM "+V51Repository.ACTION_SPACE));
        return n;
    }
    private static HashSet<String> events(File outbox){
        var ids=new HashSet<String>();
        for(String name:Objects.requireNonNull(outbox.list((d,n)->n.endsWith(".evt")))){
            assertTrue(name.matches("[0-9]{19}-[a-f0-9]{64}[.]evt"));
            assertTrue(ids.add(name.substring(20,84)));
        }
        return ids;
    }
}
