package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome;
import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Exercise independent handles after hot deletion with the real immutable
 * original, guards, transaction and research queue. No independent outcomes. */
@RunWith(AndroidJUnit4.class)
public final class ColdPinR24AndroidTest {
    private static final String OP="EVOLUTION_CALCULATION_4";
    static DatabaseCoordinator.WriteRejectedR31 reject(CommitOutcome state,Throwable reason){
        return new DatabaseCoordinator.WriteRejectedR31("DEPENDENCY","R27_"+OP,"BUSINESS",state,reason);
    }
    static File file()throws Exception{
        android.content.Context context=ApplicationProvider.getApplicationContext();
        return File.createTempFile("pin-writer-",".db",context.getCacheDir());
    }
    @Test public void receiptCanResumeWithANewWriterAndZeroRemainingHotRows()throws Exception{
        File path=file();
        try(SQLiteDatabase reader=SQLiteDatabase.openOrCreateDatabase(path,null)){
            var d=PinColdR24AndroidTest.create(reader,1375,false);
            reader.execSQL("CREATE TABLE resumed_page(page TEXT PRIMARY KEY)");
            var pin=ResearchInputPinR30R1.loadCurrent(reader,d.datasetHash);
            assertNotNull(pin);
            var batch=new ResearchWriteQueueR27.Batch().add("INSERT INTO resumed_page VALUES(?)","p4");
            var attempts=new AtomicInteger();
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                var queue=new ResearchWriteQueueR27((op,page)->{
                    assertSame(batch,page);attempts.incrementAndGet();
                    db.beginTransaction();
                    try{
                        for(var stmt:page.ops)db.execSQL(stmt.sql,stmt.args);
                        ResearchInputPinR30R1.require(db,d.datasetHash,pin.revision);
                        db.setTransactionSuccessful();
                    }catch(DatabaseCoordinator.SchemaPendingR31 pending){
                        assertEquals("SCHEMA_PENDING:RESEARCH_INPUT_PIN:PIN_ORIGINAL_RECOVERY_VERIFY",pending.getMessage());
                        assertFalse(ColdPinR24.prepare(reject(CommitOutcome.ROLLED_BACK,pending),()->false));
                        throw reject(CommitOutcome.ROLLED_BACK,pending);
                    }finally{db.endTransaction();}
                },()->false);
                assertFalse(queue.submit(OP,batch,()->false));
                assertEquals("0",AtomLedgerR24AndroidTest.count(db,"resumed_page"));
                // Reader churn between slices cannot transfer any trust or
                // evict the proof just prepared for the writer.
                String run=ResearchInputPinR30R1.id(d.datasetHash,pin.revision);
                for(int i=0;i<10;i++)try(var other=SQLiteDatabase.openOrCreateDatabase(path,null)){
                    assertFalse(PinSnapshotProofR31.known(other,run,pin.contract));
                    assertTrue(ResearchInputPinR30R1.runValid(other,run));
                }
                assertTrue(queue.submit(OP,batch,()->false));
                assertEquals("1",AtomLedgerR24AndroidTest.count(reader,"resumed_page"));
                assertEquals(2,attempts.get());
                PinColdR24AndroidTest.insert(reader,d.rowR31(9));
                db.beginTransaction();
                try{
                    ResearchInputPinR30R1.require(db,d.datasetHash,pin.revision);
                    fail("Correction must invalidate even a decoded original");
                }catch(ResearchStoreR30R1.StaleResearch expected){}finally{db.endTransaction();}
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
    @Test public void ambiguousCommitCancellationAndSchemaDriftCannotWarmTheWriter()throws Exception{
        File path=file();
        try(SQLiteDatabase reader=SQLiteDatabase.openOrCreateDatabase(path,null)){
            var d=PinColdR24AndroidTest.create(reader,1130,true);
            var pin=ResearchInputPinR30R1.loadCurrent(reader,d.datasetHash);
            String run=ResearchInputPinR30R1.id(d.datasetHash,pin.revision);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                DatabaseCoordinator.SchemaPendingR31 pending;
                db.beginTransaction();
                try{
                    ResearchInputPinR30R1.require(db,d.datasetHash,pin.revision);
                    throw new AssertionError("Reader proof cannot be shared");
                }catch(DatabaseCoordinator.SchemaPendingR31 expected){pending=expected;}
                finally{db.endTransaction();}
                for(CommitOutcome state:CommitOutcome.values())if(state!=CommitOutcome.ROLLED_BACK)
                    assertFalse(ColdPinR24.prepare(reject(state,pending),()->false));
                var rollback=reject(CommitOutcome.ROLLED_BACK,pending);
                assertFalse(ColdPinR24.prepare(rollback,()->true));
                var other=new DatabaseCoordinator.SchemaPendingR31("RESEARCH_INPUT_PIN","PIN_ORIGINAL_RECOVERY_VERIFY");
                assertFalse(ColdPinR24.prepare(reject(CommitOutcome.ROLLED_BACK,other),()->false));
                assertFalse(PinSnapshotProofR31.known(db,run,pin.contract));
                db.execSQL("CREATE TABLE schema_change(id INTEGER PRIMARY KEY)");
                assertFalse(ColdPinR24.prepare(rollback,()->false));
                assertFalse(PinSnapshotProofR31.known(db,run,pin.contract));
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
}
