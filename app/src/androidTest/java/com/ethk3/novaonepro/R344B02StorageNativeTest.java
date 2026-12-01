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

    private static void emit(String phase, JSONObject facts) throws Exception {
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
