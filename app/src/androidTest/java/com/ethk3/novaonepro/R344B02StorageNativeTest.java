package com.ethk3.novaonepro;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.Cursor;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.io.File;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** The host starts two separate instrumentation processes against one disposable database. */
public final class R344B02StorageNativeTest {
    private static final String FIRST = "R344_B02_FIRST_WRITE";
    private static final String LOSS = "R344_B02_LOSS";
    private static final String MARKER = "r344_b02_process_fixture";

    private static Context sandbox() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        assertTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        return app;
    }

    static void emit(String phase, JSONObject facts) throws Exception {
        facts.put("phase", phase).put("source", BuildConfig.SOURCE_COMMIT_R26)
            .put("session", WriterHoldFaultsR31.snapshot().get("observerProcessSession"));
        Bundle result = new Bundle();
        result.putString("r344Storage", facts.toString());
        InstrumentationRegistry.getInstrumentation().sendStatus(2, result);
    }

    private static long marker(DbStore store) {
        try (Cursor c = store.readable().rawQuery("SELECT state_value FROM app_state WHERE state_key=?",new String[]{MARKER})) {
            assertTrue(c.moveToFirst());
            return c.getLong(0);
        }
    }

    private static void commitSlow(DbStore store, String name) {
        DatabaseCoordinator.WriteContext work = DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION, name);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(work, db -> {
            db.execSQL("UPDATE app_state SET state_value=CAST(state_value AS INTEGER)+1 WHERE state_key=?",new Object[]{MARKER});
            SystemClock.sleep(230);
            return null;
        });
    }

    private static long integer(android.database.sqlite.SQLiteDatabase db,String query,String... args){
        try(Cursor c=db.rawQuery(query,args)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }

    @Test public void preservesPinnedInputWhileAdvancingPastFiveThousand() throws Exception {
        File path = new File(sandbox().getCacheDir(),"retention-"+java.util.UUID.randomUUID()+".sqlite");
        String first="202601010001", next=first;
        int added=0;
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path,null)){
            db.execSQL("CREATE TABLE draws(_id INTEGER PRIMARY KEY,issue TEXT UNIQUE,open_time INTEGER,fetch_time INTEGER,"
                    +"source_line TEXT,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,"
                    +"n8 INTEGER,n9 INTEGER,n10 INTEGER,dirty INTEGER,dirty_reason TEXT,first_seen_at INTEGER,"
                    +"draw_hash_version INTEGER,draw_hash_v2 TEXT,raw_json TEXT)");
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL("CREATE TABLE v57_research_input_pin_r967(task_id TEXT,source_table TEXT,source_issue TEXT)");
            db.execSQL("CREATE TABLE v57_research_task_r967(task_id TEXT PRIMARY KEY,status TEXT)");
            db.beginTransaction();
            try {
                DrawDependencyInputCP12.schemaWithinMigration(db);
                db.execSQL("INSERT INTO v57_research_input_pin_r967 VALUES('b02','draws',?)",new Object[]{first});
                db.execSQL("INSERT INTO v57_research_task_r967 VALUES('b02','RUNNING')");
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            for(int group=0;group<21;group++){
                db.beginTransaction();
                try {
                    for(int index=0;index<250 && added<5016;index++){
                        if(added>=5000)assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next));
                        db.execSQL("INSERT INTO draws VALUES(NULL,?,1,2,'b02',1,2,3,4,5,6,7,8,9,10,0,'',3,2,?,'')",
                                new Object[]{next,V51ChecksumEngine.sha256(next)});
                        added++;
                        next=TargetIssueResolver.next(next).targetIssue;
                    }
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
            }
            db.beginTransaction();
            try {
                assertFalse(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,first));
                assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next));
                assertEquals(4999,integer(db,"SELECT count(*) FROM draws"));
                // Leave this transaction unsuccessful to exercise a real post-eviction rollback.
            } finally { db.endTransaction(); }
        }
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                path.getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
            long retained=integer(db,"SELECT count(*) FROM draws");
            long preserved=integer(db,"SELECT count(*) FROM draw_dependency_input_cp12 WHERE issue=? AND length(input_hash)=64",first);
            assertEquals(5000,retained);
            assertEquals(1,preserved);
            assertEquals(0,integer(db,"SELECT count(*) FROM draws WHERE issue=?",first));
            emit("HOT_TAIL_READBACK",new JSONObject().put("added",added).put("retained",retained)
                    .put("retired",added-retained).put("pinnedIssue",first).put("pinnedCopies",preserved)
                    .put("dbBytes",path.length()).put("afterRollback",retained));
        }
    }

    @Test public void persistBeforeProcessDeathAndRecordIndependentLoss() throws Exception {
        Context app = sandbox();
        DbStore store = new DbStore(app);
        try {
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_B02_PREPARE", db -> {
                SchemaR27.ensureR31Observations(db);
                SchemaR27.ensureR31WriteProtocol(db);
                RuntimeFaultOriginalStoreR335.ensureSchema(db);
                db.execSQL("INSERT INTO app_state(state_key,state_value,updated_at) VALUES(?,'0',1)", new Object[]{MARKER});
                return null;
            });
            commitSlow(store, FIRST);
            assertEquals(1, marker(store));
            File root = new File(app.getNoBackupFilesDir(), "r344-writer-fault-spool");
            File original = null;
            for (File file : java.util.Objects.requireNonNull(root.listFiles((dir,n) -> n.endsWith(".evt")))) {
                JSONObject envelope = new JSONObject(ReportJobJournalCP12.readAtomic(file,8192));
                JSONObject event = new JSONObject(envelope.getString("body"));
                if (FIRST.equals(event.getString("operation"))) {
                    assertNull(original);
                    original = file;
                    assertEquals("COMMITTED",event.getString("outcome"));
                }
            }
            assertNotNull(original);
            String hash = ReportArchiveCP4.hash(original);
            long before = ((Number) WriterHoldFaultsR31.snapshot().get("spoolLossCount")).longValue();
            File backup = new File(app.getNoBackupFilesDir(), "r344-test-preserved-spool");
            assertTrue(root.renameTo(backup));
            try {
                assertTrue(root.createNewFile());
                commitSlow(store, LOSS);
            } finally {
                if (root.isFile()) assertTrue(root.delete());
                assertTrue(backup.renameTo(root));
            }
            assertEquals(2, marker(store));
            long after = ((Number) WriterHoldFaultsR31.snapshot().get("spoolLossCount")).longValue();
            assertEquals(before+1, after);
            JSONArray ranges = new JSONArray((String)WriterHoldFaultsR31.snapshot().get("spoolLossRanges"));
            JSONObject receipt = new JSONObject().put("eventFile",original.getName()).put("eventSha256",hash)
                    .put("lossCount",after).put("lossRanges",ranges).put("businessCount",marker(store));
            ReportJobJournalCP12.writeAtomic(new File(app.getNoBackupFilesDir(),"r344-b02-test-receipt.json"),receipt.toString());
            emit("BEFORE_FORCE_STOP",receipt);
        } finally { store.close(); }
    }

    @Test public void recoverAfterProcessDeathAndDrainOriginal() throws Exception {
        Context app = sandbox();
        DbStore store = new DbStore(app);
        try {
            JSONObject prior = new JSONObject(ReportJobJournalCP12.readAtomic(
                    new File(app.getNoBackupFilesDir(),"r344-b02-test-receipt.json"),16384));
            WriterHoldFaultsR31.restoreSpool(app);
            Map<String,Object> recovered = WriterHoldFaultsR31.snapshot();
            assertEquals(prior.getLong("lossCount"),((Number)recovered.get("spoolLossCount")).longValue());
            assertEquals(prior.getJSONArray("lossRanges").toString(),recovered.get("spoolLossRanges"));
            File original = new File(new File(app.getNoBackupFilesDir(),"r344-writer-fault-spool"),prior.getString("eventFile"));
            assertEquals(prior.getString("eventSha256"),ReportArchiveCP4.hash(original));
            JSONObject event = new JSONObject(new JSONObject(ReportJobJournalCP12.readAtomic(original,8192)).getString("body"));
            long deadline = SystemClock.elapsedRealtime()+60000;
            while (original.exists() && SystemClock.elapsedRealtime()<deadline) {
                WriterHoldFaultsR31.drainControlSliceR32(store);
                SystemClock.sleep(100);
            }
            assertFalse(WriterHoldFaultsR31.snapshot().toString(),original.exists());
            Map<String,Object> persisted = RuntimeFaultOriginalStoreR335.readHotCold(store.readable(),app.getFilesDir(),event.getString("id"));
            assertNotNull(persisted);
            assertEquals(FIRST,persisted.get("operation"));
            assertEquals("COMMITTED",persisted.get("commit_outcome"));
            assertEquals(2,marker(store));
            emit("AFTER_FORCE_STOP",new JSONObject().put("eventSha256",prior.getString("eventSha256"))
                    .put("persisted",new JSONObject(persisted)).put("businessCount",marker(store))
                    .put("lossCount",prior.getLong("lossCount")).put("lossRanges",prior.getJSONArray("lossRanges")));
        } finally { store.close(); }
    }
}
