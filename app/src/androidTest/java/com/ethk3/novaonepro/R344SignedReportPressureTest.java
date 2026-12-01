package com.ethk3.novaonepro;

import android.content.Context;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.io.File;
import java.util.Collections;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class R344SignedReportPressureTest {
    @Test public void initializeLegacy211AlphaPreservationFixture() throws Exception {
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        String family=InstrumentationRegistry.getArguments().getString("r30Sandbox","");
        assertTrue(family.matches("R344-legacy211-[a-f0-9]{20}"));
        assertEquals("true",InstrumentationRegistry.getArguments().getString("r31qRealService"));
        assertEquals(577311211,app.getPackageManager().getPackageInfo(app.getPackageName(),0).getLongVersionCode());
        File file=app.getDatabasePath(ReleaseManifestR926.DATABASE_NAME);
        assertTrue(file.isFile());
        String table=Batch34SchemaR930.TABLE_ALPHA_LEDGER;
        try (android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                file.toString(),null,android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)) {
            db.beginTransaction();
            try {
                // Use the historical APK's schema owner for its lazy domain.
                Batch34SchemaR930.ensure(db);
                Batch34SchemaR930.verify(db);
                db.execSQL("INSERT INTO "+table+"(family,initial_alpha,available_alpha,global_index,updated_at) VALUES(?,0.05,0.04,1,1)",
                        new Object[]{family});
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        }
        try (android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                file.toString(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY);
             android.database.Cursor cursor=db.rawQuery("SELECT global_index FROM "+table+" WHERE family=?",new String[]{family})) {
            assertTrue(cursor.moveToFirst());
            assertEquals(1,cursor.getInt(0));
            assertFalse(cursor.moveToNext());
        }
    }

    @Test public void seedPredecessorPreservationRows() throws Exception {
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        String scope=InstrumentationRegistry.getArguments().getString("r30Sandbox","");
        assertTrue(scope.matches("R344-b01-upgrade-[0-9a-f]{20}"));
        assertEquals("true",InstrumentationRegistry.getArguments().getString("r31qRealService"));
        assertEquals(577311220,app.getPackageManager().getPackageInfo(app.getPackageName(),0).getLongVersionCode());
        File file=app.getDatabasePath(ReleaseManifestR926.DATABASE_NAME);
        assertTrue(file.isFile());
        String digest=V51ChecksumEngine.sha256(scope);
        try (android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                file.toString(),null,android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)) {
            db.beginTransaction();
            try {
                db.execSQL("INSERT INTO draws(issue,open_time,draw_hash_v2,dirty) VALUES(?,?,?,1)",
                        new Object[]{"200001010001",946684800000L,digest});
                db.execSQL("INSERT INTO v48_model_artifact(model_id,checksum,payload,promoted) VALUES(?,?,?,0)",
                        new Object[]{scope,digest,scope});
                db.execSQL("INSERT INTO r26_certificate_protocol(certificate_id,protocol,evidence_digest) VALUES(?,?,?)",
                        new Object[]{scope,"INACTIVE_UPGRADE_FIXTURE",digest});
                db.execSQL("INSERT INTO r26_certificate_revocation(certificate_id,reason,revoked_at) VALUES(?,?,1)",
                        new Object[]{scope,"DISPOSABLE_UPGRADE_FIXTURE"});
                db.execSQL("INSERT INTO r27_holdout_exposure(block_id,policy_hash,looked_at) VALUES(1,?,1)",
                        new Object[]{digest});
                db.execSQL("INSERT INTO v57_batch34_alpha_ledger_r930(family,initial_alpha,available_alpha,global_index,updated_at) VALUES(?,0.05,0.04,1,1)",
                        new Object[]{scope});
                db.setTransactionSuccessful();
            } finally {db.endTransaction();}
        }
    }

    @Test public void originalUiCanExportWithAFullWriterFaultQueue() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        String scope = InstrumentationRegistry.getArguments().getString("r30Sandbox", "");
        assertTrue(scope.matches("R344-pressure-[a-f0-9]{20}"));
        assertTrue("true".equals(InstrumentationRegistry.getArguments().getString("r31qRealService")));
        File samples = new File(app.getCacheDir(), scope);
        assertTrue(samples.mkdir());
        DbStore store = new DbStore(app);
        Map<String, Object> initial = WriterHoldFaultsR31.snapshot();
        int max = ((Number) initial.get("maxPending")).intValue();
        for (int i = 0; i <= max; i++) {
            WriterHoldFaultsR31.observe("R344_SIGNED_PRESSURE_FIXTURE", false, 0, 212,
                    false, DatabaseCoordinator.CommitOutcome.COMMITTED);
        }
        assertTrue(WriterHoldFaultsR31.deferResearch());
        DatabaseCoordinator coordinator = store.coordinatorForResearchR952();
        DatabaseCoordinator.WriteContext research = DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.RESEARCH_DATA, "R344_SIGNED_PRESSURE_FIXTURE");
        DatabaseCoordinator.WriteRejectedR31 deferred = null;
        // The fair research turn may admit the first attempt even at capacity.
        for (int attempt = 0; attempt < 2 && deferred == null; attempt++) {
            try {
                coordinator.runAtomicWriteOrThrowF01(research, db -> null);
            } catch (DatabaseCoordinator.WriteRejectedR31 rejection) {
                deferred = rejection;
            }
        }
        assertNotNull("Research waits when the reserved turn has been used", deferred);
        assertEquals("RESOURCE_QUEUE", deferred.category);
        assertEquals("ADMISSION", deferred.phase);
        assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK, deferred.commitOutcome);

        String original = MainWriterFaultProjectionR342.capture(app, store.readable(), null);
        assertNotNull(original);
        assertTrue(store.trySetTelemetryStatesR77(Collections.singletonMap(MainWriterFaultProjectionR342.KEY, original)));
        Map<String, Object> full = WriterHoldFaultsR31.snapshot();
        assertEquals(max, ((Number) full.get("pending")).intValue());
        assertEquals("INCOMPLETE_CAPACITY_LOSS", full.get("state"));
        // After expiry, preserve the original and require the exporter to report UNKNOWN.
        SystemClock.sleep(12_100L);
        ReportJobJournalCP12.writeAtomic(new File(samples, "ready.json"), new JSONObject()
                .put("sourceCommit", BuildConfig.SOURCE_COMMIT_R26)
                .put("versionCode", BuildConfig.VERSION_CODE)
                .put("pid", android.os.Process.myPid())
                .put("projection", new JSONObject(original))
                .put("deferredCategory", deferred.category)
                .put("full", new JSONObject(full)).toString());
        File complete = new File(samples, "observed-job");
        long deadline = SystemClock.elapsedRealtime() + 1_350_000L;
        while (!complete.isFile() && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(200L);
        String job = ReportJobJournalCP12.readAtomic(complete, 128).trim();
        assertTrue(job.matches("[a-f0-9]{64}"));
        File journal = new File(new File(app.getFilesDir(), "r981_reports/jobs"), job + "/job.json");
        JSONObject result = new JSONObject(ReportJobJournalCP12.readAtomic(journal, 1 << 20));
        assertEquals(job, result.getString("jobId"));
        assertEquals("READY_TO_SHARE", result.getString("stage"));
        Map<String, Object> after = WriterHoldFaultsR31.snapshot();
        for (String field : new String[]{"pending", "observedOver200ms", "capacityLoss", "drainFailures"}) {
            assertEquals("Report must not feed back into its producer's fault queue: " + field, full.get(field), after.get(field));
        }
        ReportJobJournalCP12.writeAtomic(new File(samples, "readback.json"), new JSONObject()
                .put("jobId", job).put("stage", result.getString("stage")).put("after", new JSONObject(after)).toString());
    }
}
