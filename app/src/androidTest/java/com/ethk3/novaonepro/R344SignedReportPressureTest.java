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
