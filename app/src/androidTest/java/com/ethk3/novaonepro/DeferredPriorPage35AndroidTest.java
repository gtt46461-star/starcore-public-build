package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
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
