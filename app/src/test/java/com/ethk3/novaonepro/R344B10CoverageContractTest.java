package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.IssueTimelineR30;
import com.ethk3.novaonepro.strategyv2.MetricEvaluatorR29;
import com.ethk3.novaonepro.strategyv2.ReportR27;
import com.ethk3.novaonepro.strategyv2.ReportR29;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public final class R344B10CoverageContractTest {
    private static final long SNAPSHOT = 60_000;

    private static Map<String,Object> attempt(String id, String target, Long deadline, Long durable) {
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("event_id", id);
        row.put("cacheKey", id);
        row.put("sourceTable", IssueTimelineR30.EVENT_TABLE);
        row.put("event_role", "LIVE");
        row.put("event_kind", "PREDICTION");
        row.put("issue", target);
        row.put("source_trace", id);
        row.put("source_issue", "202612040100");
        row.put("source_draw_hash", "c".repeat(64));
        row.put("wall_next_deadline", deadline);
        row.put("wall_next_frozen", durable);
        row.put("durableObservationState", durable == null ? "UNKNOWN_NO_PERSISTED_POSTCOMMIT_OBSERVATION"
                : "SUCCESS_OBSERVED_AFTER_COMMIT_UPPER_BOUND");
        return row;
    }

    private static ReportR27.R30Input input(List<Map<String,Object>> attempts) {
        return new ReportR27.R30Input(Map.of(), Map.of("factsReadAt", SNAPSHOT),
                Map.of("timeline", attempts), List.of());
    }

    private static Map<String,Object> metric(ReportR27.R30Input input, String id) {
        return input.metricResults.stream().filter(row -> id.equals(row.get("metricId"))).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static Map<String,Object> opportunity(Map<String,Object> m05, String target) {
        Map<?,?> summary = (Map<?,?>) ((Map<?,?>) m05.get("observations")).get("M05");
        List<Map<String,Object>> rows = (List<Map<String,Object>>) summary.get("opportunities");
        return rows.stream().filter(row -> target.equals(row.get("targetIssue"))).findFirst().orElseThrow();
    }

    @Test public void countsDurableOpportunitiesAndAttemptsIndependentlyInEveryOrder() {
        String good = "202612040101", late = "202612040102", missing = "202612040103";
        String pending = "202612040104", conflict = "202612040105", leaked = "202612040106";
        Map<String,Object> retry = attempt("retry", good, 20_000L, null);
        Map<String,Object> gap = attempt("gap", missing, 25_000L, null);
        Map<String,Object> future = attempt("pending", pending, 61_000L, 51_000L);
        Map<String,Object> replay = attempt("historical", "202612040107", 18_000L, 10L);
        replay.put("event_role", "BACKFILL");
        List<Map<String,Object>> rows = new ArrayList<>(List.of(
                attempt("exact", good, 20_000L, 15_000L), retry, retry,
                attempt("orphan-early", good, null, 10L), attempt("late", late, 20_000L, 15_001L),
                gap, gap, attempt("gap-retry", missing, 25_000L, null), future, future,
                attempt("clash-a", conflict, 30_000L, null), attempt("clash-b", conflict, 31_000L, null),
                attempt("clash-c", conflict, 32_000L, null), attempt("future-wall", leaked, 36_000L, 65_000L), replay));
        Map<String,Object> m05 = metric(input(rows), "M05");
        assertEquals("DATA_CONFLICT", m05.get("status"));
        assertEquals(11, m05.get("predictionAttempts"));
        assertEquals(6, m05.get("independentTargetIssues"));
        assertEquals(3, m05.get("duplicateEventInstancesExcluded"));
        assertEquals(1, m05.get("pendingTargetsExcluded"));
        assertEquals(1, m05.get("missingDurableObservationTargets"));
        assertEquals(1, m05.get("conflictingDeadlineTargets"));
        assertEquals(1, m05.get("futureDurableObservationTargets"));
        assertEquals(1, m05.get("legacyOrNonLiveRowsExcluded"));
        assertEquals(1, m05.get("numerator"));
        assertEquals(4, m05.get("observedClosedDeadlineDenominator"));
        assertEquals(0.25, m05.get("coverageLowerBound"));
        assertEquals(0.75, m05.get("coverageUpperBound"));
        assertNull(m05.get("value"));
        assertNull(m05.get("verifiedFullCalendarDenominator"));
        assertEquals("exact", opportunity(m05, good).get("evidenceEventId"));
        assertEquals("ON_TIME", opportunity(m05, good).get("status"));
        assertEquals("LATE_OR_BELOW_MARGIN", opportunity(m05, late).get("status"));
        assertEquals("UNKNOWN_DURABLE_OBSERVATION", opportunity(m05, missing).get("status"));
        assertEquals("NOT_YET_DUE", opportunity(m05, pending).get("status"));
        assertEquals("CONFLICTING_DECLARED_DEADLINES", opportunity(m05, conflict).get("status"));
        assertEquals("DURABLE_OBSERVATION_AFTER_SNAPSHOT", opportunity(m05, leaked).get("status"));
        assertNull(opportunity(m05, leaked).get("durableFrozenAt"));
        Collections.reverse(rows);
        assertEquals(m05, metric(input(rows), "M05"));
        Collections.shuffle(rows, new Random(344045));
        assertEquals(m05, metric(input(rows), "M05"));
    }

    @Test public void conflictingReadOfAnEventNeverBorrowsAnotherAttemptAndDedupIsStable() {
        String target = "202612040101";
        Map<String,Object> first = attempt("same", target, 20_000L, 15_000L);
        Map<String,Object> second = attempt("same", target, 20_000L, null);
        Map<String,Object> result = metric(input(List.of(first, second, second)), "M05");
        assertEquals(result, metric(input(List.of(second, second, first)), "M05"));
        assertEquals(1, result.get("predictionAttempts"));
        assertEquals(1, result.get("eventIdentityConflicts"));
        assertEquals(1, result.get("duplicateEventInstancesExcluded"));
        assertNull(result.get("denominator"));
        assertNull(result.get("value"));
        assertEquals("CONFLICTING_EVENT_IDENTITY", opportunity(result, target).get("status"));
    }

    @Test public void statusLayersHaveTheirOwnCountsAndRejectIncompleteMetricIdSets() {
        ReportR27.R30Input source = input(List.of(attempt("qualified", "202612040101", 20_000L, 15_000L)));
        Map<String,Object> document = ReportR29.document(ReportR29.fromSnapshotR30(source));
        Map<?,?> summary = (Map<?,?>) document.get("metricStatusLayersR344");
        assertEquals(44, summary.get("observedMetricIds"));
        assertEquals(List.of(), summary.get("errors"));
        assertFalse(summary.get("measurementStatusCounts").equals(summary.get("r31EvaluationStatusCounts")));
        assertEquals("RECORDED_UNVALIDATED", metric(source, "M05").get("status"));
        assertEquals("MEASURED_REQUIRES_VALIDATION", ((Map<?,?>)metric(source, "M05").get("r31Evaluation")).get("status"));
        List<Map<String,Object>> broken = new ArrayList<>(source.metricResults);
        broken.set(0, broken.get(1));
        Map<String,Object> missingLayer = new LinkedHashMap<>(broken.get(4));
        missingLayer.remove("r31Evaluation");
        broken.set(4, missingLayer);
        List<?> errors = (List<?>) ReportR29.metricStatusLayersR344(broken).get("errors");
        assertTrue(errors.contains("M01.metricId:MISSING_ID"));
        assertTrue(errors.contains("M02.metricId:DUPLICATE_ID"));
        assertTrue(errors.contains("M05.r31Evaluation.status:MISSING_OR_MISMATCHED_LAYER"));
    }

    @Test public void r31RejectsEngineeringEvidenceForNaturalQuality() {
        Map<String,Object> definition = Map.of("id", "Q01", "version", "R31", "kind", "QUALITY", "minimumSample", 250L);
        Map<String,Object> replay = MetricEvaluatorR29.evaluateR31(definition,
                new MetricEvaluatorR29.MeasurementR31("a".repeat(64), "ENGINEERING", 300, 0.9, true));
        assertEquals("NOT_PROVEN_NOT_NATURAL_ROLE", replay.get("status"));
        assertNull(replay.get("value"));
    }

    @Test public void boundedTimelineReportsKnownAndOmittedRowCounts() {
        Map<String,Object> sourceWindow = Map.of("key", "timelineEventRows", "sourceTable", IssueTimelineR30.EVENT_TABLE,
                "total", 11L, "shown", 9, "omitted", 2L, "displayIsFullDenominator", false);
        ReportR27.R30Input source = new ReportR27.R30Input(Map.of(),Map.of("factsReadAt", SNAPSHOT),
                Map.of("timeline", List.of(attempt("known", "202612040101", 20_000L, 15_000L)),
                        "rowsetIndexes", List.of(sourceWindow)),List.of());
        Map<String,Object> result = metric(source,"M05");
        assertEquals(11L,result.get("timelineRowsInSourceWindow"));
        assertEquals(9,result.get("timelineRowsCaptured"));
        assertEquals(2L,result.get("timelineRowsOmitted"));
        assertEquals("BOUNDED_CAPTURE_INCOMPLETE_OR_UNKNOWN",result.get("timelineSourceCoverage"));
        assertEquals(1,result.get("observedClosedDeadlineDenominator"));
        assertNull(result.get("verifiedFullCalendarDenominator"));
    }
}
