package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.IssueTimelineR30;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.ReportR27;
import com.ethk3.novaonepro.strategyv2.ReportR29;
import com.ethk3.novaonepro.strategyv2.ReportSnapshotR30;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU2;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.ethk3.novaonepro.strategyv2.IssueTimelineR30.Stage.NEXT_DEADLINE;
import static com.ethk3.novaonepro.strategyv2.IssueTimelineR30.Stage.NEXT_FROZEN;
import static com.ethk3.novaonepro.strategyv2.IssueTimelineR30.Stage.NEXT_REQUESTED;

@RunWith(AndroidJUnit4.class)
public final class R344B10CoverageNativeTest {
    private static final String GOOD = "202612040101", LATE = "202612040102", GAP = "202612040103";
    private static final String PENDING = "202612040104", CONFLICT = "202612040105", FUTURE = "202612040106";

    @Test public void reopenOriginalMatrixWait() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            String originalDatabase = app.getDatabasePath(AppConfig.DB_NAME).getPath();
            try (SQLiteDatabase db = SQLiteDatabase.openDatabase(originalDatabase, null, SQLiteDatabase.OPEN_READONLY)) {
                String endpoint;
                try (Cursor latest = db.rawQuery("SELECT max(issue) FROM " + DbHelper.TABLE_DRAWS + " WHERE dirty=0", null)) {
                    checks.require(latest.moveToFirst() && !latest.isNull(0), "the same sandbox retains its original settled draws");
                    endpoint = latest.getString(0);
                }
                Map<String,Object> retained = new LinkedHashMap<>();
                String counts = "SELECT s.matrix_id,s.matrix_type,s.partition_key,c.through_issue,"
                        + " max(CASE WHEN i.state='DONE' AND a.source_hash IS NOT NULL THEN i.source_issue END),"
                        + " max(i.source_issue),sum(CASE WHEN i.state='READY' THEN 1 ELSE 0 END),"
                        + " sum(CASE WHEN i.state IN ('QUARANTINED','REPLAY_REQUIRED','EXPIRED_ARCHIVE_REQUIRED') THEN 1 ELSE 0 END)"
                        + " FROM research_matrix_spec_cp12 s LEFT JOIN research_matrix_checkpoint_v2 c ON c.matrix_id=s.matrix_id"
                        + " LEFT JOIN research_matrix_input_cp12 i ON i.matrix_id=s.matrix_id"
                        + " LEFT JOIN research_projection_ack_v2 a ON a.consumer=('MATRIX_CP4/'||s.matrix_id)"
                        + " AND a.source_hash=i.source_receipt_hash"
                        + " WHERE s.matrix_type IN ('CandidateWindowMatrix','CandidateErrorMatrix','ConfidenceMatrix','ResidualMatrix')"
                        + " AND EXISTS (SELECT 1 FROM research_fixed_window_r932 w WHERE w.structural_hash=s.partition_key"
                        + " AND w.formal_plan_revision='R967_FORMAL_PLAN_V1')"
                        + " GROUP BY s.matrix_id,s.matrix_type,s.partition_key,c.through_issue ORDER BY s.matrix_id";
                try (Cursor rows = db.rawQuery(counts, null)) {
                    while (rows.moveToNext()) {
                        Map<String,Object> detail = new LinkedHashMap<>();
                        detail.put("matrixType", rows.getString(1));
                        detail.put("partition", rows.getString(2));
                        detail.put("checkpoint", rows.getString(3));
                        detail.put("acknowledgedThrough", rows.getString(4));
                        detail.put("latestInput", rows.getString(5));
                        detail.put("readyInputs", rows.getLong(6));
                        detail.put("failedInputs", rows.getLong(7));
                        retained.put(rows.getString(0), detail);
                    }
                }
                checks.require(!retained.isEmpty(), "the original formal matrix partitions can be reopened");
                Map<String,String> scheduler = new LinkedHashMap<>();
                try (Cursor state = db.rawQuery("SELECT state_key,state_value FROM " + DbHelper.TABLE_APP_STATE
                        + " WHERE state_key IN ('cp12_matrix_source_cursor','cp12_matrix_blocker','cp12_matrix_blocked_id')"
                        + " ORDER BY state_key", null)) {
                    while (state.moveToNext()) scheduler.put(state.getString(0), state.getString(1));
                }
                checks.record("endpoint", endpoint);
                checks.record("matrixPartitions", retained);
                checks.record("writerState", scheduler);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC", RuntimeObservationScopeR341.databaseIdentity(db),
                        "read-only matrix diagnostic reopened the predecessor regression's exact sandbox");
            }
        });
    }

    @Test public void persistedPredictionAttemptsReconcileByTargetAndExportBothMetricLayers() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            String dbPath;
            String goodEvent;
            String missingEvent;
            String pendingEvent;
            long anchor;
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                DatabaseCoordinator owner = store.coordinatorForResearchR952();
                owner.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                        "R344_B10_TIMELINE_FIXTURE_SCHEMA"), db -> {
                    RuntimeSchemaR26.ensure(db);
                    R31FixtureSchemaOwners.installSu1WithinWriterR31(db);
                    StrategySchemaSU2.ensure(db);
                    SchemaR27.ensure(db);
                    return 0;
                });
                dbPath = store.readable().getPath();
                anchor = System.currentTimeMillis();
                long mono = SystemClock.elapsedRealtime();
                String[] persisted = owner.runAtomicWriteOrThrowF01("R344_B10_TIMELINE_ATTEMPTS", db -> {
                    String good = attempt(db, GOOD, "good", anchor, mono, anchor + 12_000, true);
                    attempt(db, GOOD, "no-durable-retry", anchor, mono, anchor + 12_000, true);
                    String orphan = attempt(db, GOOD, "no-deadline", anchor, mono, null, true);
                    String late = attempt(db, LATE, "late", anchor, mono, anchor + 1_000, true);
                    String missing = attempt(db, GAP, "missing", anchor, mono, anchor + 2_000, true);
                    attempt(db, GAP, "missing-retry", anchor, mono, anchor + 2_000, false);
                    String pending = attempt(db, PENDING, "pending", anchor, mono, anchor + 180_000, false);
                    attempt(db, CONFLICT, "conflict-a", anchor, mono, anchor + 3_000, false);
                    attempt(db, CONFLICT, "conflict-b", anchor, mono, anchor + 3_001, false);
                    attempt(db, CONFLICT, "conflict-c", anchor, mono, anchor + 3_002, false);
                    String futureEvent = attempt(db, FUTURE, "future-wall", anchor, mono, anchor + 4_000, true);
                    injectImpossibleFutureWallForReadback(db, futureEvent, anchor + 180_000, mono);
                    return new String[]{good, missing, pending, orphan, late};
                });
                goodEvent = persisted[0];
                missingEvent = persisted[1];
                pendingEvent = persisted[2];
                for (String event : List.of(persisted[3], goodEvent, persisted[4])) {
                    IssueTimelineWriterR30.committed(event, NEXT_FROZEN);
                }
                IssueTimelineWriterR30.flushCommitted(store);
                checks.require(System.currentTimeMillis() < anchor + 7_000, "wrote the genuine on-time commit receipt with enough margin");
                SystemClock.sleep(Math.max(0, anchor + 12_100 - System.currentTimeMillis()));
            } finally {
                store.close();
            }

            try (SQLiteDatabase reopened = SQLiteDatabase.openDatabase(dbPath, null, SQLiteDatabase.OPEN_READONLY)) {
                ReportR27.R30Input bounded = ReportSnapshotR30.capture(reopened, Map.of());
                checks.equal(List.of(), bounded.errors, "captured the reopened SQLite snapshot");
                Map<String,Object> boundedMetric = metric(bounded, "M05");
                checks.equal("BOUNDED_CAPTURE_INCOMPLETE_OR_UNKNOWN", boundedMetric.get("timelineSourceCoverage"),
                        "the fixed inline report budget advertises omitted original rows");
                checks.equal(11L, boundedMetric.get("timelineRowsInSourceWindow"), "source window count is the SQLite count");
                long captured = ((Number) boundedMetric.get("timelineRowsCaptured")).longValue();
                long omitted = ((Number) boundedMetric.get("timelineRowsOmitted")).longValue();
                checks.require(omitted > 0 && captured + omitted == 11, "bounded projection and the omitted rows reconcile");
                ReportR27.R30Input input = fullFixtureTimeline(reopened, bounded);
                Map<String,Object> observed = metric(input, "M05");
                assertTiming(checks, observed, 0, goodEvent);
                List<Map<String,Object>> rows = timeline(input);
                checks.equal(11, rows.size(), "real persisted source rows");
                List<Map<String,Object>> duplicated = new ArrayList<>(rows);
                Map<String,Object> missing = event(rows, missingEvent);
                duplicated.add(missing);
                duplicated.add(missing);
                duplicated.add(event(rows, pendingEvent));
                Map<String,Object> withRepeatedReads = reconcile(input, duplicated);
                assertTiming(checks, withRepeatedReads, 3, goodEvent);
                Collections.reverse(duplicated);
                checks.equal(withRepeatedReads, reconcile(input, duplicated), "reverse order is identical");
                Collections.shuffle(duplicated, new Random(344045));
                checks.equal(withRepeatedReads, reconcile(input, duplicated), "shuffled order is identical");

                Map<String,Object> document = ReportR29.document(ReportR29.fromSnapshotR30(bounded));
                Map<String,Object> statusLayers = object(document.get("metricStatusLayersR344"));
                checks.equal(44, statusLayers.get("observedMetricIds"), "exact report metric IDs");
                checks.equal(List.of(), statusLayers.get("errors"), "both status layers are present for every metric");
                StringWriter markdown = new StringWriter();
                ReportJsonWriterR31.markdownR30(reportChapters(document), markdown);
                String readable = markdown.toString();
                checks.require(readable.contains("\"metricStatusLayersR344\"") && readable.contains("\"metricId\":\"M05\"")
                        && readable.contains("\"timelineRowsOmitted\":" + omitted), "readable output renders the same omission and both layers");
                checks.equal(boundedMetric, documentMetric(document, "M05"), "document keeps the bounded metric from the same snapshot");
                checks.record("asOf", input.watermark.get("factsReadAt"));
                checks.record("persistedAttempts", rows);
                checks.record("duplicateReadbacks", List.of(missingEvent, missingEvent, pendingEvent));
                checks.record("metrics", Map.of("persisted", observed, "repeatedRead", withRepeatedReads));
                checks.record("boundedCapture", Map.of("sourceRows", 11, "capturedRows", captured, "omittedRows", omitted,
                        "coverage", boundedMetric.get("timelineSourceCoverage")));
                checks.record("statusLayers", statusLayers);
                checks.record("readableReportSha256", StatsR27.sha256(readable));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC", RuntimeObservationScopeR341.databaseIdentity(reopened),
                        "reopened isolated signed Android timeline and deliberately corrupted future-clock negative");
            }
        });
    }

    /** Reopen all eleven exact fixture originals without changing the production report's display budget. */
    private static ReportR27.R30Input fullFixtureTimeline(SQLiteDatabase reopened, ReportR27.R30Input bounded) throws Exception {
        List<Map<String,Object>> source = new ArrayList<>();
        try (Cursor records = reopened.rawQuery("SELECT panel_id,key,payload_json,updated_at FROM r27_chart_cache"
                + " WHERE panel_id=? ORDER BY key", new String[]{IssueTimelineR30.EVENT_PRED_PANEL})) {
            while (records.moveToNext()) source.add(Map.of("sourceTable", IssueTimelineR30.EVENT_TABLE,
                    "panel_id", records.getString(0), "key", records.getString(1), "payload_json", records.getString(2),
                    "updated_at", records.getLong(3)));
        }
        Map<String,Object> data = new LinkedHashMap<>(bounded.data);
        data.put("timelineEventRows", source);
        // Use the same production projector for wall, monotonic and durable observations.
        java.lang.reflect.Method timeline = ReportSnapshotR30.class.getDeclaredMethod("timelineViewsR30", Map.class);
        timeline.setAccessible(true);
        timeline.invoke(null, data);
        List<Object> rowsets = new ArrayList<>();
        for (Object original : (List<?>) bounded.data.get("rowsetIndexes")) {
            if (!"timelineEventRows".equals(object(original).get("key"))) rowsets.add(original);
        }
        rowsets.add(Map.of("key", "timelineEventRows", "sourceTable", IssueTimelineR30.EVENT_TABLE,
                "total", source.size(), "shown", source.size(), "omitted", 0, "displayIsFullDenominator", true));
        data.put("rowsetIndexes", rowsets);
        return new ReportR27.R30Input(bounded.facts, bounded.watermark, data, bounded.errors);
    }

    private static String attempt(SQLiteDatabase db, String target, String trace, long wall, long mono,
                                  Long deadline, boolean frozen) {
        String base = String.format(java.util.Locale.ROOT, "%012d", Long.parseLong(target) - 1);
        String sourceHash = StatsR27.sha256("B10_ENGINEERING_BASE|" + base);
        String boot = IssueTimelineWriterR30.bootId();
        IssueTimelineR30.EventRole role = IssueTimelineR30.EventRole.LIVE;
        IssueTimelineR30.EventKind kind = IssueTimelineR30.EventKind.PREDICTION;
        IssueTimelineWriterR30.markEventAt(db, target, role, kind, trace, base, sourceHash, null,
                NEXT_REQUESTED, wall, mono, boot);
        if (deadline != null) IssueTimelineWriterR30.markEventAt(db, target, role, kind, trace, base, sourceHash, null,
                NEXT_DEADLINE, deadline, 0, boot);
        if (frozen) IssueTimelineWriterR30.markEventAt(db, target, role, kind, trace, base, sourceHash, null,
                NEXT_FROZEN, wall, mono, boot);
        return IssueTimelineWriterR30.eventId(target, kind, trace, null);
    }

    private static void injectImpossibleFutureWallForReadback(SQLiteDatabase db, String event, long wall, long mono) {
        Map<String,Object> row;
        try (Cursor original = db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=?",
                new String[]{IssueTimelineR30.EVENT_PRED_PANEL, event})) {
            if (!original.moveToFirst()) throw new AssertionError("negative fixture original was not persisted");
            row = new LinkedHashMap<>(object(JsonR27.parse(original.getString(0))));
        }
        row.put("durable_wall", wall);
        row.put("durable_mono", mono);
        row.put("durable_boot", IssueTimelineWriterR30.bootId());
        row.put("durable_stage", "NEXT_FROZEN");
        row.put("timing_boundary", "CALLER_OBSERVED_SUCCESS_AFTER_SQLITE_COMMIT");
        db.execSQL("UPDATE r27_chart_cache SET payload_json=? WHERE panel_id=? AND key=?",
                new Object[]{JsonR27.write(row), IssueTimelineR30.EVENT_PRED_PANEL, event});
    }

    private static void assertTiming(Field173NativeEvidence.Checks checks, Map<String,Object> result,
                                     int duplicateCount, String goodEvent) {
        checks.equal("DATA_CONFLICT", result.get("status"), "no metric pass with deadline conflict");
        checks.equal(11, result.get("predictionAttempts"), "unique attempts");
        checks.equal(6, result.get("independentTargetIssues"), "target opportunity count");
        checks.equal(duplicateCount, result.get("duplicateEventInstancesExcluded"), "duplicate delivery count");
        checks.equal(1, result.get("conflictingDeadlineTargets"), "three deadlines conflict once");
        checks.equal(1, result.get("missingDurableObservationTargets"), "two missing attempts count one target");
        checks.equal(1, result.get("pendingTargetsExcluded"), "future deadline excluded");
        checks.equal(1, result.get("futureDurableObservationTargets"), "future clock cannot be consumed");
        checks.equal(4, result.get("observedClosedDeadlineDenominator"), "observed closed legal deadlines");
        checks.equal(1, result.get("numerator"), "only the exact on-time attempt establishes coverage");
        checks.equal(null, result.get("verifiedFullCalendarDenominator"), "external denominator is unknown");
        checks.equal(0.25, result.get("coverageLowerBound"), "observed lower bound");
        checks.equal(0.75, result.get("coverageUpperBound"), "observed upper bound");
        Map<String,Object> summary = object(object(result.get("observations")).get("M05"));
        for (Object item : (List<?>) summary.get("opportunities")) {
            Map<String,Object> row = object(item);
            if (GOOD.equals(row.get("targetIssue"))) {
                checks.equal(goodEvent, row.get("evidenceEventId"), "neither missing retry may erase the first valid attempt");
            }
        }
    }

    private static Map<String,Object> reconcile(ReportR27.R30Input input, List<Map<String,Object>> rows) {
        Map<String,Object> data = new LinkedHashMap<>(input.data);
        data.put("timeline", rows);
        return metric(new ReportR27.R30Input(input.facts,input.watermark,data,input.errors), "M05");
    }

    private static Map<String,Object> event(List<Map<String,Object>> rows, String eventId) {
        return findRow(rows, "event_id", eventId);
    }

    private static Map<String,Object> metric(ReportR27.R30Input input, String id) {
        return findRow(input.metricResults, "metricId", id);
    }

    private static Map<String,Object> documentMetric(Map<String,Object> document, String id) {
        return findRow((List<?>) document.get("metricResults"), "metricId", id);
    }

    private static Map<String,Object> findRow(List<?> rows, String key, String id) {
        for (Object value : rows) {
            Map<String,Object> row = object(value);
            if (id.equals(row.get(key))) return row;
        }
        throw new AssertionError("Missing original row " + key + "=" + id);
    }

    @SuppressWarnings("unchecked") private static Map<String,Object> object(Object raw) {
        return (Map<String,Object>) raw;
    }

    @SuppressWarnings("unchecked") private static List<Map<String,Object>> timeline(ReportR27.R30Input input) {
        return (List<Map<String,Object>>) input.data.get("timeline");
    }

    @SuppressWarnings("unchecked") private static List<Map<String,Object>> reportChapters(Map<String,Object> document) {
        return (List<Map<String,Object>>) document.get("chapters");
    }
}
