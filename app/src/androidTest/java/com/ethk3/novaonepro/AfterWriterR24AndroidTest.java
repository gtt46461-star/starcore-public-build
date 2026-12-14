package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DatabaseCoordinator.*;
import com.ethk3.novaonepro.strategyv2.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Inject only the post-commit delay in the isolated test. Use the real
 * coordinator, transaction, lock lane, durable envelope and readback. */
@RunWith(AndroidJUnit4.class)
public class AfterWriterR24AndroidTest {
    private static final String OP="R24_CONTROLLED_OBSERVATION_AFTER_COMMIT";
    private static long count(String key){return ((Number)WriterHoldFaultsR31.snapshot().get(key)).longValue();}
    private static long rows(DbStore store){
        try(Cursor c=store.readable().rawQuery("SELECT count(*) FROM r24_controlled_unlock",null)){
            assertTrue(c.moveToFirst());return c.getLong(0);
        }
    }
    static WriteContext lane(String op){
        return WriteContext.of(WriteClass.RESEARCH_DATA,op).withWorkload(1,64,1,0,false);
    }
    @Test public void commitIsVisibleAndSecondResearchWriterCanEnterBeforeSpooling()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            String hash=exercise(app);
            checks.require(hash.length()==64,"Exactly one original postcommit diagnostic was read back");
            checks.record("controlledOverrunOriginal",hash);
            DbStore store=new DbStore(app);
            try{checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                    "Isolated database with diagnostic pressure after a durable commit.");}
            finally{store.close();}
        });
    }
    public static String exercise(Context app)throws Exception{
        DbStore store=new DbStore(app);
        try{
            var coordinator=store.coordinatorForResearchR952();
            coordinator.runAtomicWriteOrThrowF01(WriteContext.of(WriteClass.MIGRATION,"R24_WRITER_CONTROL_SETUP"),db->{
                db.execSQL("CREATE TABLE r24_controlled_unlock(k INTEGER PRIMARY KEY)");return 1;
            });
            var delayed=new AtomicBoolean();
            try(var task=new CooperativeContinuationR26<Integer>("R24_WRITER_CONTROL",()->{
                DatabaseCoordinator.diagnosticFaultR31.set(phase->{
                    if("RECORD_SUCCESS".equals(phase)&&delayed.compareAndSet(false,true))
                        android.os.SystemClock.sleep(215);
                });
                try{
                    return coordinator.runAtomicWriteOrThrowF01(lane(OP),db->{
                        db.execSQL("INSERT INTO r24_controlled_unlock VALUES(1)");return 11;
                    });
                }finally{DatabaseCoordinator.diagnosticFaultR31.remove();}
            },delayed::get,()->{},System::nanoTime)){
                boolean observed=false;
                for(int i=0;i<12;i++){
                    var result=task.slice(200);
                    if(result.error!=null)throw new AssertionError(result.error);
                    if(result.done){
                        assertEquals(Integer.valueOf(11),result.result);assertTrue(observed);break;
                    }
                    if(delayed.get()&&!observed){
                        assertEquals(1,rows(store));assertEquals(1,count("spoolWriteInProgress"));
                        coordinator.runAtomicWriteOrThrowF01(lane("R24_CONTROLLED_SECOND"),db->{
                            db.execSQL("INSERT INTO r24_controlled_unlock VALUES(2)");return 2;
                        });
                        assertEquals(2,rows(store));observed=true;
                    }
                    if(i==11)fail("bounded continuation never completed");
                }
                assertTrue(observed);assertEquals(0,count("spoolWriteInProgress"));
            }
            File dir=new File(app.getNoBackupFilesDir(),"r344-writer-fault-spool");
            File[] files=dir.listFiles((d,name)->name.endsWith(".evt"));assertNotNull(files);
            String hash=null;
            for(File file:files){
                String wire=ReportJobJournalCP12.readAtomic(file,8192);
                Map<?,?> envelope=(Map<?,?>)JsonR27.parse(wire);
                String body=(String)envelope.get("body");
                if(!body.contains(OP))continue;
                assertNull("duplicate",hash);
                assertEquals(HashingSU1.fields((String)envelope.get("session"),body),envelope.get("sha256"));
                assertTrue(body.contains("COMMITTED"));hash=StatsR27.sha256(wire);
            }
            assertNotNull("no durable event",hash);return hash;
        }finally{store.close();}
    }
}
