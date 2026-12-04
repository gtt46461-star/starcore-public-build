package com.ethk3.novaonepro;

import static org.junit.Assert.*;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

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
        captureCalibration(store,checks,false);
    }

    public static void captureQualifiedEngineeringCalibration(DbStore store,Field173NativeEvidence.Checks checks)
            throws Exception {
        captureCalibration(store,checks,true);
    }

    private static void captureCalibration(DbStore store,Field173NativeEvidence.Checks checks,
                                           boolean controlledOutcomes) throws Exception {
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
        String bundle = controlledOutcomes
                ? ModelBundleRuntimeR932.current().hash
                : V51ChecksumEngine.sha256("ENGINEERING_B09_CHAMPION_BUNDLE");
        String selector = SelectionEvidenceContractR929.installedPolicy().hash;
        // Start at the durable champion boundary. This receipt is isolated fixture input; the
        // production allocator, score, predraw, data clock, raw CAL and advancement all run normally.
        store.coordinatorR36().runAtomicWriteOrThrowF01("ENGINEERING_B09_CHAMPION", tx -> {
            FixedResearchWindowR932.schema(tx);
            GlobalResearchScheduleR932.schema(tx);
            putFixtureChampion(tx,target,bundle,selector);
            String wrongSelector=V51ChecksumEngine.sha256("ENGINEERING_B09_WRONG_SELECTOR");
            assertEquals("CAPTURE_CHAMPION_MISSING_OR_AMBIGUOUS", assertThrows(IllegalStateException.class,
                    () -> GlobalResearchScheduleR932.reserveUnscheduledFrozenCP11(tx, target, bundle, wrongSelector)).getMessage());
            checks.equal(1, GlobalResearchScheduleR932.reserveUnscheduledFrozenCP11(tx, target, bundle, selector),
                    "Original scheduler grants one reservation without a certificate or formal window");
            return true;
        });
        DeferredEvidenceSnapshotR36.Snapshot snapshot = captureSnapshot(target,base.issue,bundle);
        checks.equal(1, FrozenCandidateAdapterR958.captureReservedCP12(store, snapshot), "Original capture commits");
        checks.equal(0, FrozenCandidateAdapterR958.captureReservedCP12(store, snapshot), "Reservation replay is idle");
        String study;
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
            study=row.getString(0);
            checks.record("rawStudy", study);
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
        exerciseCompleteCalibration(store,checks,study,frozen,base.issue,target,bundle,selector,controlledOutcomes);
    }

    private static String championInput(String target) {
        return V51ChecksumEngine.sha256("ENGINEERING_B09_CHAMPION_INPUT|" + target);
    }

    private static void putFixtureChampion(SQLiteDatabase tx,String target,String bundle,String selector) {
        String input=championInput(target);
        String champion=V51ChecksumEngine.sha256("ENGINEERING_B09_CHAMPION|" + target + '|' + input);
        tx.execSQL("INSERT INTO " + FixedResearchWindowR932.CHAMPION + " VALUES(?,?,?,?,1,1,2,3,?,?)",
                new Object[]{target,bundle,input,selector,champion,System.currentTimeMillis()});
    }

    private static DeferredEvidenceSnapshotR36.Snapshot captureSnapshot(String target,String base,String bundle) {
        String input=championInput(target);
        return new DeferredEvidenceSnapshotR36.Snapshot(target,base,input,bundle,input,input,input,"","",0,0,
                0,false,false,"",List.of(),List.of(),List.of(),List.of());
    }

    private static void exerciseCompleteCalibration(DbStore store,Field173NativeEvidence.Checks checks,String study,
                                                    FrozenCandidateAdapterR958.Frozen frozen,String base,String target,
                                                    String bundle,String selector,boolean controlledOutcomes) throws Exception {
        SQLiteDatabase db=store.readable();
        Random fixture=new Random(344043L);
        for(int observation=0;observation<CandidateCalibrationR932.OBSERVATIONS;observation++){
            if(observation>0){
                String issue=target;
                store.coordinatorR36().runAtomicWriteOrThrowF01("ENGINEERING_B09_NEXT_CHAMPION",tx -> {
                    putFixtureChampion(tx,issue,bundle,selector);
                    return 0;
                });
                checks.equal(1,FrozenCandidateAdapterR958.captureReservedCP12(store,captureSnapshot(issue,base,bundle)),
                        "due original CAL capture " + observation);
            }
            // Both streams are confined to the isolated engineering DB. The control
            // outcome schedule is fixed before the experiment and assigned after each freeze.
            SystemClock.sleep(5);
            Models.Draw draw=new Models.Draw();
            draw.issue=target;
            draw.openTime=System.currentTimeMillis();
            draw.fetchTime=draw.openTime+1;
            for(int i=0;i<10;i++)draw.numbers[i]=i+1;
            for(int i=9;i>0;i--){
                int j=fixture.nextInt(i+1), value=draw.numbers[j];
                draw.numbers[j]=draw.numbers[i];
                draw.numbers[i]=value;
            }
            if(controlledOutcomes)applyPredeclaredOutcome(db,study,draw,observation%5!=4);
            checks.equal(1,store.saveDraws(List.of(draw)),"actual original settlement input " + observation);
            if(observation%12==11||observation==CandidateCalibrationR932.OBSERVATIONS-1)
                FixedResearchWindowR932.maintain(store);
            base=target;
            target=TargetIssueResolver.next(target).targetIssue;
        }
        CandidateCalibrationR932.fitOne(store);
        String calibration, modelJson;
        try(Cursor fit=db.rawQuery("SELECT model_hash,model_json FROM " + CandidateCalibrationR932.MODEL
                + " WHERE study_hash=?",new String[]{study})){
            checks.require(fit.moveToFirst(),"owner published the immutable calibration model");
            calibration=fit.getString(0);
            modelJson=fit.getString(1);
        }
        checks.equal(V51ChecksumEngine.sha256(modelJson),calibration,"original model hash");
        org.json.JSONObject model=new org.json.JSONObject(modelJson);
        checks.require(model.getString("fit_last").compareTo(model.getString("embargo_issue"))<0,
                "120 fitting issues finish before the embargo");
        checks.require(model.getString("embargo_issue").compareTo(model.getString("validation_first"))<0,
                "120 validation issues follow the embargo");
        long exactLabels=DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+CandidateCalibrationR932.OBS
                +" WHERE study_hash=? AND hit IN (0,1)",new String[]{study});
        checks.equal(241L,exactLabels,"every fixed CAL label reopened from the original settlement");
        CandidateCalibrationR932.Qualification quality=CandidateCalibrationR932.qualificationForStudyCP12(db,study);
        checks.equal(model.getString("quality_state"),quality.state.name(),"stored fit and immutable quality agree");
        checks.equal(0L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE,
                null),"a 241-row raw calibration has no automatic certificate");
        if(controlledOutcomes) {
            checks.require(quality.qualified(),"controlled calibration fit must qualify: "
                    +quality.reason+" ece="+quality.ece+" brier="+quality.brier);
            CertificateBundleServiceR929.GateObservation scope=
                    CertifiedPredictionR974.prepareExactCalibrationScopeGateF05(
                            db,frozen.id,frozen.structure,bundle,selector,frozen.modelHash,calibration);
            checks.require(scope.pass,"real F05 projection accepts this original signed CAL source");
            checks.record("exactCalibrationScope",scope.sourceHash);
            checks.record("controlledOutcomeProtocol","ENGINEERING_ONLY_AFTER_FREEZE_FOUR_OF_FIVE");
        } else if(!quality.qualified()){
            assertEquals("F05_CAL_SCOPE_QUALITY",assertThrows(IllegalStateException.class,
                    ()->CertifiedPredictionR974.prepareExactCalibrationScopeGateF05(
                            db,frozen.id,frozen.structure,bundle,selector,frozen.modelHash,calibration)).getMessage());
        }
        checks.record("calibrationModel",calibration);
        checks.record("settledCalibrationLabels",exactLabels);
        checks.record("calibrationQualityState",quality.state.name());
        checks.record("calibrationQualityReason",quality.reason);
        checks.record("fitLast",model.getString("fit_last"));
        checks.record("embargo",model.getString("embargo_issue"));
        checks.record("validationFirst",model.getString("validation_first"));
        checks.record("validationLast",model.getString("validation_last"));
    }

    private static void applyPredeclaredOutcome(SQLiteDatabase db,String study,Models.Draw draw,boolean hit) {
        try(Cursor row=db.rawQuery("SELECT position,n1,n2,n3,hit FROM "+CandidateCalibrationR932.OBS
                +" WHERE study_hash=? AND target_issue=?",new String[]{study,draw.issue})){
            assertTrue("fixture outcome follows a committed prediction",row.moveToFirst());
            assertEquals(-1,row.getInt(4));
            int target=row.getInt(0)-1;
            int n1=row.getInt(1),n2=row.getInt(2),n3=row.getInt(3);
            for(int i=0;i<10;i++){
                int value=draw.numbers[i];
                if((value==n1||value==n2||value==n3)==hit){
                    draw.numbers[i]=draw.numbers[target];
                    draw.numbers[target]=value;
                    return;
                }
            }
        }
        throw new AssertionError("could not produce the predeclared controlled outcome");
    }
}
