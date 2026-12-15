package com.ethk3.novaonepro;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.io.IOException;
import java.io.FileOutputStream;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ReportObservationR24AndroidTest {
    private final AtomicLong owner = new AtomicLong(7);
    private File root, file;
    private JSONObject request;
    private final String id = "ecfd84b224fe86a54a32060d1d1b8849b8b09c96d3321553758a5906d931ed3a";

    @Before public void create() throws Exception {
        Context app = ApplicationProvider.getApplicationContext();
        root = new File(app.getCacheDir(), "observations-r24-" + UUID.randomUUID()).getCanonicalFile();
        file = new File(root, "requests/" + id + ".json");
        request = new JSONObject().put("requestId", id).put("mode", "FULL_REPORT")
                .put("createdWallMs", 9000L).put("releaseHash", "fixture-release")
                .put("includeRawEvidence", false).put("observationState", ReportObservationR24.UNKNOWN)
                .put("observation", new JSONObject().put("observationState", ReportObservationR24.UNKNOWN));
        ReportJobJournalCP12.writeAtomic(file, request.toString());
    }

    @After public void remove() {
        if (file == null) return;
        for (String suffix : new String[]{"", ".new", ".bak"}) {
            File f = new File(file.getPath() + suffix);
            if (f.exists()) assertTrue(f.delete());
        }
        if (file.getParentFile().exists()) assertTrue(file.getParentFile().delete());
        if (root.exists()) assertTrue(root.delete());
    }

    private JSONObject read() throws Exception {
        return new JSONObject(ReportJobJournalCP12.readAtomic(file, 65536));
    }

    private void save(JSONObject observation, String from, String to) throws Exception {
        ReportObservationR24.publish(root, id, request, observation, from, to, owner, 7, 9100);
    }

    @Test public void graceWindowSurvivesSlowExtensionsWithoutReinitializing() throws Exception {
        assertTrue(ReportExportServiceCP4.observationPreparationPendingR31(read(), 9000));
        JSONObject sample = new JSONObject().put("dbWaitMs", 66L).put("liveDatabaseFilePresent", false);
        save(sample, ReportObservationR24.UNKNOWN, ReportObservationR24.FILES);
        JSONObject files = ReportAttachmentClosureCP12.requestObservationR31(read());
        assertEquals(66L, files.getLong("dbWaitMs"));
        assertFalse(files.has("liveDatabaseFileBytes"));
        assertFalse(files.has("heartbeatSummary"));
        assertTrue(ReportExportServiceCP4.observationPreparationPendingR31(read(), 13999));
        sample.put("heartbeatSummary", "OBSERVATION_TIMEOUT");
        save(sample, ReportObservationR24.FILES, ReportObservationR24.CORE);
        assertTrue(ReportExportServiceCP4.observationPreparationPendingR31(read(), 13999));
        assertFalse(ReportExportServiceCP4.observationPreparationPendingR31(read(), 14000));
        assertFalse(ReportExportServiceCP4.observationPreparationPendingR31(read(), 8999));
        JSONObject pinned = ReportAttachmentClosureCP12.requestObservationR31(read());
        assertEquals("OBSERVATION_TIMEOUT", pinned.getString("heartbeatSummary"));
        assertFalse(pinned.has("threadStacks"));
        sample.put("threadStacks", "later");
        request.put("includeRawEvidence", true);
        save(sample, ReportObservationR24.CORE, ReportObservationR24.COMPLETE);
        assertFalse(read().getBoolean("includeRawEvidence"));
        assertFalse(ReportExportServiceCP4.observationPreparationPendingR31(read(), 9100));
        assertFalse(pinned.has("threadStacks"));
        assertEquals("later", ReportAttachmentClosureCP12.requestObservationR31(read()).getString("threadStacks"));
        assertFalse(ReportExportServiceCP4.observationPreparationPendingR31(
                read().put("mode", "SAF_TRANSFER").put("observationState", ReportObservationR24.CORE), 9100));
    }

    private void reject(String expected) throws Exception {
        try {
            save(new JSONObject(), ReportObservationR24.UNKNOWN, ReportObservationR24.FILES);
            fail("accepted " + expected);
        } catch (IOException e) { assertEquals(expected, e.getMessage()); }
    }

    @Test public void cancellationForeignGenerationReplayAndDeletedRequestNeverRestore() throws Exception {
        request.put("releaseHash", "foreign");
        reject("REPORT_REQUEST_OBSERVATION_IDENTITY");
        request.put("releaseHash", "fixture-release");
        save(new JSONObject().put("liveDatabaseFilePresent", true), ReportObservationR24.UNKNOWN, ReportObservationR24.FILES);
        reject("REPORT_REQUEST_OBSERVATION_IDENTITY");
        String stable = read().toString();
        owner.incrementAndGet();
        reject("REPORT_SUPERSEDED_BY_USER");
        assertEquals(stable, read().toString());
        assertTrue(file.delete());
        owner.set(7);
        reject("REPORT_REQUEST_MISSING");
        assertFalse(file.exists());
    }

    @Test public void interruptedReplacementPreservesCommittedReaderAndSizeLimits() throws Exception {
        File stage = new File(file.getPath() + ".new");
        try (FileOutputStream out = new FileOutputStream(stage)) { out.write(123); }
        assertEquals(ReportObservationR24.UNKNOWN, read().getString("observationState"));
        assertEquals(1L, stage.length());
        char[] huge = new char[65536];
        java.util.Arrays.fill(huge, 'x');
        try {
            save(new JSONObject().put("overflow", new String(huge)), ReportObservationR24.UNKNOWN, ReportObservationR24.FILES);
            fail("overbound observation");
        } catch (IOException e) { assertEquals("REPORT_JSON_BOUND", e.getMessage()); }
        assertEquals(ReportObservationR24.UNKNOWN, read().getString("observationState"));
        save(new JSONObject().put("dbWaitMs", 9), ReportObservationR24.UNKNOWN, ReportObservationR24.FILES);
        assertEquals(9, read().getJSONObject("observation").getInt("dbWaitMs"));
        assertFalse(stage.exists());
    }
}
