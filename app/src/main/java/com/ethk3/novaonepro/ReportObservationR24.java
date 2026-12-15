package com.ethk3.novaonepro;

import java.io.File;
import java.io.IOException;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
import org.json.JSONObject;

/** Progress of a single request. An observer may block or die after any published step.
 * Only measured fields are durably exposed. All stages remain outside the SQL watermark. */
final class ReportObservationR24 {
    static final String UNKNOWN = "UNKNOWN_NOT_COLLECTED";
    static final String FILES = "CORE_SAMPLING";
    static final String CORE = "CORE_CAPTURED_EXTENDED_PENDING";
    static final String COMPLETE = "COLLECTED_OUTSIDE_SQL_WATERMARK";
    static final long GRACE_MS = 5000L;

    private ReportObservationR24() {}

    static boolean pending(JSONObject request, long now) {
        if (!"FULL_REPORT".equals(request.optString("mode"))) return false;
        String phase = request.optString("observationState");
        if (!UNKNOWN.equals(phase) && !FILES.equals(phase) && !CORE.equals(phase)) return false;
        long created = request.optLong("createdWallMs", 0);
        return created > 0 && now >= created && now - created < GRACE_MS;
    }

    static void publish(File root, String id, JSONObject expected, JSONObject sample,
            String previous, String next, AtomicLong owner, long generation, long wallMs) throws Exception {
        boolean valid = (UNKNOWN.equals(previous) && FILES.equals(next))
                || (FILES.equals(previous) && CORE.equals(next))
                || (CORE.equals(previous) && COMPLETE.equals(next));
        if (!valid || !id.matches("[0-9a-f]{64}") || !id.equals(expected.getString("requestId")))
            throw new IOException("REPORT_OBSERVATION_STEP");
        synchronized (owner) {
            if (generation != owner.get()) throw new IOException("REPORT_SUPERSEDED_BY_USER");
            File file = ReportArchiveVerifierCP12.inside(root, "requests/" + id + ".json");
            // Never resurrect a reaped request. Re-read the durable envelope rather than
            // rewriting the caller's arbitrary fields, mode, profile or request identity.
            if (!file.isFile()) throw new IOException("REPORT_REQUEST_MISSING");
            JSONObject row = new JSONObject(ReportJobJournalCP12.readAtomic(file, ReportJobJournalCP12.MAX_JSON));
            if (!id.equals(row.getString("requestId")) || !"FULL_REPORT".equals(row.getString("mode"))
                    || !expected.getString("releaseHash").equals(row.getString("releaseHash"))
                    || expected.getLong("createdWallMs") != row.getLong("createdWallMs")
                    || !previous.equals(row.getString("observationState"))
                    || !previous.equals(row.getJSONObject("observation").getString("observationState")))
                throw new IOException("REPORT_REQUEST_OBSERVATION_IDENTITY");
            JSONObject checkpoint = new JSONObject(sample.toString());
            checkpoint.put("observationState", next).put("observationPublishedWallMsR24", wallMs);
            row.put("observationState", next).put("observation", checkpoint);
            String text = row.toString();
            replace(file, text);
            if (!text.equals(ReportJobJournalCP12.readAtomic(file, ReportJobJournalCP12.MAX_JSON)))
                throw new IOException("REPORT_OBSERVATION_COMMIT_NOT_VISIBLE");
        }
    }

    /** AtomicFile on pre-30 may detach the previous envelope while writing.
     * Admit the same .new staging bytes and replace by same-directory rename
     * on all supported APIs. A failed stage cannot truncate the previous file. */
    private static void replace(File file, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > ReportJobJournalCP12.MAX_JSON) throw new IOException("REPORT_JSON_BOUND");
        File stage = new File(file.getPath() + ".new");
        try (ReportIoR31.AtomicPermit permit = ReportIoR31.beforeAtomic(file, bytes.length)) {
            try (FileOutputStream raw = new FileOutputStream(stage)) {
                OutputStream out = permit.stream(raw);
                out.write(bytes);
                out.flush();
                raw.getFD().sync();
            }
            if (!file.isFile() || !stage.renameTo(file)) throw new IOException("REPORT_OBSERVATION_RENAME");
        }
    }
}
