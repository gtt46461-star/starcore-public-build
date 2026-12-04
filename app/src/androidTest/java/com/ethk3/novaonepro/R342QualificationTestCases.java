package com.ethk3.novaonepro;

import static org.junit.Assert.*;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class R342QualificationTestCases {
    private R342QualificationTestCases() {}

    public static void scheduledCalibrationFence(Context ignored) {
        try (SQLiteDatabase db=SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER NOT NULL,open_time INTEGER,"
                    +"first_seen_at INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,"
                    +"n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
            String target="202611250031";
            assertEquals("R342_CAL_PIT_BASE_UNKNOWN",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,1201L)).getMessage());
            db.execSQL("INSERT INTO draws VALUES('202611250030',0,1000,1200,1,2,3,4,5,6,7,8,9,10)");
            assertEquals(61000L,CandidateCalibrationR932.requirePredrawClockR342(db,target,60999L));
            assertEquals("R342_CAL_SCHEDULED_CUTOFF_PASSED",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,61000L)).getMessage());
            assertEquals("R342_CAL_PIT_BASE_UNKNOWN",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,1199L)).getMessage());
            db.execSQL("UPDATE draws SET dirty=1");
            assertEquals("R342_CAL_PIT_BASE_UNKNOWN",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,60000L)).getMessage());
        }
    }

    public static void settledIdentityFence(Context ignored) {
        assertTrue(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1000,1050,1100));
        assertFalse(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1050,1050,1100));
        assertFalse(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1000,1050,999));
        assertFalse(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1000,0,1100));
        String draw=V51ChecksumEngine.sha256("exact draw original");
        String label=V51ChecksumEngine.sha256("exact frozen label");
        String actual=V51ChecksumEngine.sha256("R36_REAL|101|"+draw+"|3|1");
        String terminal=V51ChecksumEngine.sha256("R36_SETTLEMENT|"+draw+'|'+label+'|'+actual+"|COMPLETED");
        assertTrue(ResearchMainlineContributionAuditR922.matchesTerminal(101L,3,1,"WIN",label,draw,terminal));
        assertFalse(ResearchMainlineContributionAuditR922.matchesTerminal(102L,3,1,"WIN",label,draw,terminal));
        assertFalse(ResearchMainlineContributionAuditR922.matchesTerminal(101L,4,1,"WIN",label,draw,terminal));
        assertFalse(DecisionGateEngine.b12K3(1,1,3));
    }

    /** Run after the fixture produced its own numeric DEV artifact and committed the real R958 freeze. */
    public static void captureRawCalibrationFromFrozenFamily(DbStore store, Field173NativeEvidence.Checks checks)
            throws Exception {
        SQLiteDatabase db = store.readable();
        String frozenId;
        try (Cursor row = db.rawQuery("SELECT candidate_id FROM " + ResearchEvaluationRunR967.EVAL, null)) {
            checks.require(row.moveToFirst(), "Real first freeze has committed in the engineering fixture");
            frozenId = row.getString(0);
            checks.require(!row.moveToNext(), "One candidate owns this independent capture fixture");
        }
        FrozenCandidateAdapterR958.Frozen frozen = FrozenCandidateAdapterR958.load(db, frozenId);
        Models.Draw base = new Models.Draw();
        base.issue = TargetIssueResolver.next(store.getLatestDrawIssue()).targetIssue;
        base.openTime = System.currentTimeMillis() - 3000L;
        base.fetchTime = base.openTime + 100L;
        for (int i = 0; i < base.numbers.length; i++) base.numbers[i] = i + 1;
        checks.equal(1, store.saveDraws(List.of(base)), "Fixture advances canonical history by one real store commit");
        String target = TargetIssueResolver.next(base.issue).targetIssue;
        String bundle = V51ChecksumEngine.sha256("ENGINEERING_B09_CHAMPION_BUNDLE");
        String selector = SelectionEvidenceContractR929.installedPolicy().hash;
        String input = V51ChecksumEngine.sha256("ENGINEERING_B09_CHAMPION_INPUT|" + target);
        String champion = V51ChecksumEngine.sha256("ENGINEERING_B09_CHAMPION|" + target + '|' + input);
        // Start at the durable champion boundary. This receipt is isolated fixture input; the
        // production allocator, score, predraw, data clock, raw CAL and advancement all run normally.
        store.coordinatorR36().runAtomicWriteOrThrowF01("ENGINEERING_B09_CHAMPION", tx -> {
            FixedResearchWindowR932.schema(tx);
            GlobalResearchScheduleR932.schema(tx);
            tx.execSQL("INSERT INTO " + FixedResearchWindowR932.CHAMPION + " VALUES(?,?,?,?,1,1,2,3,?,?)",
                    new Object[]{target, bundle, input, selector, champion, System.currentTimeMillis()});
            assertEquals("CAPTURE_CHAMPION_MISSING_OR_AMBIGUOUS", assertThrows(IllegalStateException.class,
                    () -> GlobalResearchScheduleR932.reserveUnscheduledFrozenCP11(tx, target, bundle, champion)).getMessage());
            checks.equal(1, GlobalResearchScheduleR932.reserveUnscheduledFrozenCP11(tx, target, bundle, selector),
                    "Original scheduler grants one reservation without a certificate or formal window");
            return true;
        });
        DeferredEvidenceSnapshotR36.Snapshot snapshot = new DeferredEvidenceSnapshotR36.Snapshot(
                target, base.issue, input, bundle, input, input, input, "", "", 0, 0,
                0, false, false, "", List.of(), List.of(), List.of(), List.of());
        checks.equal(1, FrozenCandidateAdapterR958.captureReservedCP12(store, snapshot), "Original capture commits");
        checks.equal(0, FrozenCandidateAdapterR958.captureReservedCP12(store, snapshot), "Reservation replay is idle");
        try (Cursor row = db.rawQuery(
                "SELECT o.study_hash,o.prediction_hash,o.frozen_at,r.next_issue,o.hit,f.record_hash,s.captured_n,r.state"
                        + " FROM " + CandidateCalibrationR932.OBS + " o JOIN " + CandidateCalibrationR932.STUDY
                        + " s ON s.study_hash=o.study_hash JOIN " + GlobalResearchScheduleR932.RESERVATION_CP11
                        + " r ON r.study_hash=o.study_hash JOIN " + FrozenCandidateAdapterR958.PREDRAW
                        + " f ON f.target_issue=o.target_issue AND f.candidate_id=?"
                        + " WHERE o.target_issue=? AND o.candidate_key=?",
                new String[]{frozenId, target, "algorithm:" + frozenId})) {
            checks.require(row.moveToFirst(), "Calibration and original R958 predraw are durable");
            checks.equal(row.getString(5), row.getString(1), "Raw calibration binds the exact prediction hash");
            checks.require(row.getLong(2) < TargetIssueResolver.predrawDeadlineWallR20261008(base), "Observation is prospective");
            checks.equal(TargetIssueResolver.next(target).targetIssue, row.getString(3), "Exact next reservation advances");
            checks.equal(-1, row.getInt(4), "No label is available before the draw");
            checks.equal(1, row.getInt(6), "One raw observation is counted");
            checks.equal("ACTIVE", row.getString(7), "Existing reservation remains active");
            checks.equal(CandidateCalibrationR932.QualificationState.UNFITTED,
                    CandidateCalibrationR932.qualificationForStudyCP12(db, row.getString(0)).state,
                    "First observation has no fitted or qualified model");
            checks.record("rawStudy", row.getString(0));
            checks.record("rawPredraw", row.getString(1));
            checks.record("frozenArtifact", frozen.modelHash);
            checks.record("rawTarget", target);
            checks.require(!row.moveToNext(), "No duplicate from the same opportunity");
        }
        Map<String,Integer> formalCounts=new LinkedHashMap<>();
        for (String table : List.of(FixedResearchWindowR932.WINDOW, FixedResearchWindowR932.PAIR,
                ResearchPlatformStoreR929.TABLE_CERTIFICATE, DbHelper.TABLE_REAL_TRADE_LEDGER)) {
            try (Cursor row = db.rawQuery("SELECT COUNT(*) FROM " + table, null)) {
                checks.require(row.moveToFirst(), "Evidence boundary observed in " + table);
                checks.equal(0, row.getInt(0), "Raw capture still has no formal or REAL output in " + table);
                formalCounts.put(table,row.getInt(0));
            }
        }
        checks.record("formalCounts",formalCounts);
    }
}
