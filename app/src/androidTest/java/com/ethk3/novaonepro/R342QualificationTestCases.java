package com.ethk3.novaonepro;

import static org.junit.Assert.*;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU2;
import com.ethk3.novaonepro.r952.AtomAdmissionCP12;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class R342QualificationTestCases {
    private R342QualificationTestCases() {}

    public static long scheduledCalibrationFence(Context ignored) {
        try (SQLiteDatabase db=SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER NOT NULL,open_time INTEGER,"
                    +"first_seen_at INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,"
                    +"n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
            String target="202611250031";
            assertEquals("R342_CAL_PIT_BASE_UNKNOWN",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,1201L)).getMessage());
            db.execSQL("INSERT INTO draws VALUES('202611250030',0,1000,1200,1,2,3,4,5,6,7,8,9,10)");
            long deadline=CandidateCalibrationR932.requirePredrawClockR342(db,target,60999L);
            assertEquals(61000L,deadline);
            assertEquals("R342_CAL_SCHEDULED_CUTOFF_PASSED",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,61000L)).getMessage());
            assertEquals("R342_CAL_PIT_BASE_UNKNOWN",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,1199L)).getMessage());
            db.execSQL("UPDATE draws SET dirty=1");
            assertEquals("R342_CAL_PIT_BASE_UNKNOWN",assertThrows(IllegalStateException.class,
                    ()->CandidateCalibrationR932.requirePredrawClockR342(db,target,60000L)).getMessage());
            return deadline;
        }
    }

    public static boolean settledIdentityFence(Context ignored) {
        assertTrue(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1000,1050,1100));
        assertFalse(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1050,1050,1100));
        assertFalse(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1000,1050,999));
        assertFalse(ResearchMainlineContributionAuditR922.exactPredrawClockR342(1000,0,1100));
        String draw=V51ChecksumEngine.sha256("exact draw original");
        String label=V51ChecksumEngine.sha256("exact frozen label");
        String actual=V51ChecksumEngine.sha256("R36_REAL|101|"+draw+"|3|1");
        String terminal=V51ChecksumEngine.sha256("R36_SETTLEMENT|"+draw+'|'+label+'|'+actual+"|COMPLETED");
        boolean matched=ResearchMainlineContributionAuditR922.matchesTerminal(101L,3,1,"WIN",label,draw,terminal);
        assertTrue(matched);
        assertFalse(ResearchMainlineContributionAuditR922.matchesTerminal(102L,3,1,"WIN",label,draw,terminal));
        assertFalse(ResearchMainlineContributionAuditR922.matchesTerminal(101L,4,1,"WIN",label,draw,terminal));
        assertFalse(DecisionGateEngine.b12K3(1,1,3));
        return matched;
    }

    /** Run after the fixture produced its own numeric DEV artifact and committed the real R958 freeze. */
    public static void captureRawCalibrationFromFrozenFamily(DbStore store, Field173NativeEvidence.Checks checks)
            throws Exception {
        captureCalibration(store,checks,false,false,false);
    }

    public static void captureQualifiedEngineeringCalibration(DbStore store,Field173NativeEvidence.Checks checks)
            throws Exception {
        captureCalibration(store,checks,true,false,false);
    }

    public static void exerciseModernPublisherAndMainline(DbStore store,Field173NativeEvidence.Checks checks)
            throws Exception {
        captureCalibration(store,checks,true,true,true);
    }

    public static void pairedCalibrationR24(DbStore store,Field173NativeEvidence.Checks checks) throws Exception {
        captureCalibration(store,checks,true,true,false);
    }

    private static void captureCalibration(DbStore store,Field173NativeEvidence.Checks checks,
                                           boolean controlledOutcomes,boolean pairedOwners,boolean formal) throws Exception {
        SQLiteDatabase db = store.readable();
        String frozenId,peerId=null;
        try (Cursor row = db.rawQuery("SELECT candidate_id FROM " + ResearchEvaluationRunR967.EVAL
                +" ORDER BY created_at,candidate_id", null)) {
            checks.require(row.moveToFirst(), "Real first freeze has committed in the engineering fixture");
            frozenId = row.getString(0);
            if(pairedOwners){
                checks.require(row.moveToNext(),"modern scope includes a trained same-position peer");
                peerId=row.getString(0);
            }
            checks.require(!row.moveToNext(), "isolated fixture has only its declared frozen owners");
        }
        FrozenCandidateAdapterR958.Frozen frozen = FrozenCandidateAdapterR958.load(db, frozenId);
        FrozenCandidateAdapterR958.Frozen peer=peerId==null?null:FrozenCandidateAdapterR958.load(db,peerId);
        if(peer!=null) checks.require(peer.ast.position==frozen.ast.position&&!peer.structure.equals(frozen.structure),
                "independent peer has the same position and a distinct mathematical graph");
        Models.Draw base = new Models.Draw();
        base.issue = TargetIssueResolver.next(store.getLatestDrawIssue()).targetIssue;
        base.openTime = System.currentTimeMillis() - 3000L;
        base.fetchTime = base.openTime + 100L;
        for (int i = 0; i < base.numbers.length; i++) base.numbers[i] = i + 1;
        checks.equal(1, store.saveDraws(List.of(base)), "Fixture advances canonical history by one real store commit");
        String target = TargetIssueResolver.next(base.issue).targetIssue;
        String bundle;
        if(controlledOutcomes) {
            ModelBundleRuntimeR932.configure(store.contextForR26());
            try(ModelBundleRuntimeR932.Scope ignored=ModelBundleRuntimeR932.open(store,target,System.currentTimeMillis())){
                bundle=ModelBundleRuntimeR932.current().hash;
            }
        } else bundle=V51ChecksumEngine.sha256("ENGINEERING_B09_CHAMPION_BUNDLE");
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
            String wrongBundle=V51ChecksumEngine.sha256("ENGINEERING_B09_WRONG_BUNDLE");
            checks.equal("CAPTURE_CHAMPION_MISSING_OR_AMBIGUOUS",assertThrows(IllegalStateException.class,
                    ()->GlobalResearchScheduleR932.reserveUnscheduledFrozenCP11(tx,target,wrongBundle,selector)).getMessage(),
                    "the original reservation rejects a substituted signed bundle");
            checks.equal(pairedOwners?2:1, GlobalResearchScheduleR932.reserveUnscheduledFrozenCP11(tx, target, bundle, selector),
                    "Original scheduler grants its declared independent reservations without a formal window");
            return true;
        });
        DeferredEvidenceSnapshotR36.Snapshot snapshot = captureSnapshot(target,base.issue,bundle);
        checks.equal(pairedOwners?2:1, FrozenCandidateAdapterR958.captureReservedCP12(store, snapshot), "Original captures commit");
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
        String peerStudy=null;
        if(peer!=null)try(Cursor row=db.rawQuery("SELECT study_hash FROM "+CandidateCalibrationR932.OBS
                +" WHERE candidate_key=? AND target_issue=?",new String[]{"algorithm:"+peer.id,target})){
            checks.require(row.moveToFirst(),"peer has its own prospective study");
            peerStudy=row.getString(0);
            checks.require(!study.equals(peerStudy)&&!row.moveToNext(),"peer calibration study is independent");
        }
        exerciseCompleteCalibration(store,checks,study,frozen,base.issue,target,bundle,selector,controlledOutcomes,peer,peerStudy,formal);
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

    // Check each prediction against its own immutable CAL entry before the
    // engineering fixture can construct or disclose the draw. A missing arm
    // remains a failure, with its reservation and exact failure reason.
    private static void verifyCalibrationCapture(SQLiteDatabase db,String issue,String study,
            FrozenCandidateAdapterR958.Frozen frozen,int sequence){
        String sql="SELECT o.prediction_hash,p.record_hash,l.record_hash,p.context_hash FROM "
                +CandidateCalibrationR932.OBS+" o JOIN "+FrozenCandidateAdapterR958.PREDRAW+" p"
                +" ON p.target_issue=o.target_issue AND o.candidate_key='algorithm:'||p.candidate_id"
                +" JOIN "+ResearchCaptureLedgerR932.TABLE+" l ON l.target_issue=o.target_issue AND l.candidate_key=o.candidate_key"
                +" WHERE o.study_hash=? AND o.target_issue=? AND p.candidate_id=? AND o.structure_hash=?"
                +" AND p.position=o.position AND p.n1=o.n1 AND p.n2=o.n2 AND p.n3=o.n3"
                +" AND p.n1<>p.n2 AND p.n2<>p.n3 AND p.n1<>p.n3 AND p.score=o.raw_score"
                +" AND p.settled=0 AND p.proof_error='' AND o.hit=-1 AND l.frozen=1 AND l.full1200=1";
        try(Cursor row=db.rawQuery(sql,new String[]{study,issue,frozen.id,frozen.structure})){
            if(row.moveToFirst()){
                String hash=row.getString(0);
                assertTrue(hash.matches("[0-9a-f]{64}"));
                assertEquals(hash,row.getString(1));assertEquals(hash,row.getString(2));
                if(frozen.ast.formatVersion==3)assertTrue(row.getString(3).matches("[0-9a-f]{64}"));
                assertFalse(row.moveToNext());
                if(sequence%60==0)System.out.println("R35_CAL_INPUT sequence="+sequence+" issue="+issue+" study="+study+" prediction="+hash);
                return;
            }
        }
        String key="algorithm:"+frozen.id;
        StringBuilder why=new StringBuilder("sequence="+sequence+" issue="+issue+" study="+study+" key="+key);
        try(Cursor row=db.rawQuery("SELECT state,next_issue,generation,last_reason FROM "
                +GlobalResearchScheduleR932.RESERVATION_CP11+" WHERE study_hash=?",new String[]{study})){
            while(row.moveToNext())why.append(" reservation=").append(row.getString(0)).append('/')
                    .append(row.getString(1)).append('/').append(row.getInt(2)).append('/').append(row.getString(3));
        }
        try(Cursor row=db.rawQuery("SELECT status,reason FROM "+ResearchCaptureLedgerR932.EVENT
                +" WHERE target_issue=? AND candidate_key=? ORDER BY at_ms,event_hash",new String[]{issue,key})){
            while(row.moveToNext())why.append(" event=").append(row.getString(0)).append('/').append(row.getString(1));
        }
        throw new AssertionError("R35_CAL_CAPTURE_MISMATCH "+why);
    }

    private static void exerciseCompleteCalibration(DbStore store,Field173NativeEvidence.Checks checks,String study,
                                                    FrozenCandidateAdapterR958.Frozen frozen,String base,String target,
                                                    String bundle,String selector,boolean controlledOutcomes,
                                                    FrozenCandidateAdapterR958.Frozen peer,String peerStudy,boolean formal) throws Exception {
        SQLiteDatabase db=store.readable();
        Random fixture=new Random(344043L);
        EngineeringPairedOutcomes paired=peer==null?null:new EngineeringPairedOutcomes();
        for(int observation=0;observation<CandidateCalibrationR932.OBSERVATIONS;observation++){
            if(observation>0){
                String issue=target;
                store.coordinatorR36().runAtomicWriteOrThrowF01("ENGINEERING_B09_NEXT_CHAMPION",tx -> {
                    putFixtureChampion(tx,issue,bundle,selector);
                    return 0;
                });
                int captured=FrozenCandidateAdapterR958.captureReservedCP12(store,captureSnapshot(issue,base,bundle));
                verifyCalibrationCapture(db,target,study,frozen,observation);
                if(peer!=null)verifyCalibrationCapture(db,target,peerStudy,peer,observation);
                checks.equal(peer==null?1:2,captured,"due original CAL capture "+observation);
            }else{
                verifyCalibrationCapture(db,target,study,frozen,observation);
                if(peer!=null)verifyCalibrationCapture(db,target,peerStudy,peer,observation);
            }
            // These isolated engineering inputs are chosen only after the producer freezes.
            Models.Draw draw=engineeringDraw(target,fixture);
            if(paired!=null){
                // Fit, embargo and validation retain separate balancing accumulators.
                if(observation==120||observation==121)paired=new EngineeringPairedOutcomes();
                paired.apply(db,CandidateCalibrationR932.OBS,"study_hash",study,peerStudy,draw);
            }else if(controlledOutcomes){
                applyPredeclaredOutcome(db,CandidateCalibrationR932.OBS,"study_hash",study,draw,observation);
            }
            checks.equal(1,store.saveDraws(List.of(draw)),"actual original settlement input " + observation);
            if(observation%12==11||observation==CandidateCalibrationR932.OBSERVATIONS-1)
                FixedResearchWindowR932.maintain(store);
            base=target;
            target=TargetIssueResolver.next(target).targetIssue;
        }
        // READY order is first_issue then study_hash. Either immutable model may be first.
        if(peer!=null) {
            CandidateCalibrationR932.FitSnapshot main=CandidateCalibrationR932.reopenR24(db,study);
            CandidateCalibrationR932.FitSnapshot control=CandidateCalibrationR932.reopenR24(db,peerStudy);
            assertNotNull(main);
            assertNotNull(control);
            assertArrayEquals(main.issues,control.issues);
            assertNotEquals(main.evidenceHash,control.evidenceHash);
            checks.record("pairedPredictionIssues",main.issues.length);
            checks.record("mainOriginals",main.evidenceHash);
            checks.record("controlOriginals",control.evidenceHash);
        }
        CandidateCalibrationR932.fitOne(store);
        if(peer!=null)CandidateCalibrationR932.fitOne(store);
        String calibration, modelJson;
        try(Cursor fit=db.rawQuery("SELECT model_hash,model_json FROM " + CandidateCalibrationR932.MODEL
                + " WHERE study_hash=?",new String[]{study})){
            checks.require(fit.moveToFirst(),"owner published the immutable calibration model");
            calibration=fit.getString(0);
            modelJson=fit.getString(1);
        }
        checks.equal(V51ChecksumEngine.sha256(modelJson),calibration,"original model hash");
        org.json.JSONObject model=new org.json.JSONObject(modelJson);
        checks.equal(CandidateCalibrationR932.COMPARED_MODEL_REVISION_CP12,model.getString("revision"),
                "the current owner writes the compared model codec");
        checks.equal(CandidateCalibrationR932.reopenR24(db,study).evidenceHash,model.getString("evidence_hash"),
                "same execution and draw evidence after publication");
        checks.require(CandidateCalibrationR932.loadFit(db,study)==null,"published CAL cannot be claimed twice");
        checks.record("calibrationRevision",model.getString("revision"));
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
            String wrongSelector=V51ChecksumEngine.sha256("ENGINEERING_B09_SUBSTITUTED_SELECTOR");
            String selectorDenied=assertThrows(IllegalStateException.class,
                    ()->CertifiedPredictionR974.prepareExactCalibrationScopeGateF05(
                            db,frozen.id,frozen.structure,bundle,wrongSelector,frozen.modelHash,calibration)).getMessage();
            checks.equal("F05_CAL_OBSERVATION_SELECTOR_IDENTITY",selectorDenied,
                    "the original gate cannot attach a different selector to a fitted model");
            String wrongModel=V51ChecksumEngine.sha256("ENGINEERING_B09_SUBSTITUTED_MODEL");
            String modelDenied=assertThrows(IllegalStateException.class,
                    ()->CertifiedPredictionR974.prepareExactCalibrationScopeGateF05(
                            db,frozen.id,frozen.structure,bundle,selector,frozen.modelHash,wrongModel)).getMessage();
            checks.equal("F05_CAL_SCOPE_MODEL_IDENTITY",modelDenied,"no authority for a substituted model");
            checks.record("selectorDenied",selectorDenied);
            checks.record("modelDenied",modelDenied);
            checks.record("exactCalibrationScope",scope.sourceHash);
            checks.record("controlledOutcomeProtocol",peer==null?"ENGINEERING_ONLY_AFTER_FREEZE_FOUR_OF_FIVE"
                    :"ENGINEERING_ONLY_JOINT_FROZEN_K3_BIN_BALANCE_V1");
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
        if(peer!=null){
            CandidateCalibrationR932.fitOne(store);
            CandidateCalibrationR932.Qualification peerQuality=CandidateCalibrationR932.qualificationForStudyCP12(db,peerStudy);
            checks.require(peerQuality.qualified(),"peer requires its own calibration: "+peerQuality.reason
                    +" ece="+peerQuality.ece+" brier="+peerQuality.brier);
            checks.record("peerCalibrationStudy",peerStudy);
            checks.equal(0L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER,
                    null),"paired CAL has no REAL authorization");
            checks.equal(2L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+CandidateCalibrationR932.QUALITY_CP12
                    +" WHERE state='CALIBRATION_QUALIFIED'",null),"two independent fixture quality records");
            checks.record("independentFuture",false);
            if(formal)exerciseFormalWindows(store,checks,frozen,peer,base,target,bundle,selector);
        }
    }

    private static Models.Draw engineeringDraw(String target,Random fixture) {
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
        return draw;
    }

    private static int[] frozenAction(SQLiteDatabase db,String table,String keyColumn,String key,String issue) {
        String hitColumn=FixedResearchWindowR932.PAIR.equals(table)?"candidate_hit":"hit";
        try(Cursor row=db.rawQuery("SELECT position,n1,n2,n3,"+hitColumn+" FROM "+table
                +" WHERE "+keyColumn+"=? AND target_issue=?",new String[]{key,issue})){
            assertTrue("fixture outcome follows a committed prediction",row.moveToFirst());
            assertEquals(-1,row.getInt(4));
            int[] action={row.getInt(0)-1,AppConfig.buildK3Mask(row.getInt(1),row.getInt(2),row.getInt(3))};
            assertFalse("fixture has one frozen action per original",row.moveToNext());
            return action;
        }
    }

    private static void applyPredeclaredOutcome(SQLiteDatabase db,String table,String keyColumn,String key,
                                               Models.Draw draw,int index) {
        int[] action=frozenAction(db,table,keyColumn,key,draw.issue);
        int indexToSwap=-1;
        for(int i=0;i<10;i++){
            int mask=1<<(draw.numbers[i]-1);
            if(((action[1]&mask)!=0)!=(index%5!=4))continue;
            indexToSwap=i;
            break;
        }
        assertTrue("controlled test outcome can be expressed on the canonical permutation",indexToSwap>=0);
        int value=draw.numbers[indexToSwap];
        draw.numbers[indexToSwap]=draw.numbers[action[0]];
        draw.numbers[action[0]]=value;
    }

    private static final class EngineeringPairedOutcomes {
        private final double[][] residual=new double[2][10];
        private final int[] jointHits=new int[4];
        private int distinctMasks;

        void apply(SQLiteDatabase db,String table,String idColumn,String first,String second,Models.Draw draw){
            int[] a=frozenAction(db,table,idColumn,first,draw.issue);
            int[] b=frozenAction(db,table,idColumn,second,draw.issue);
            assertEquals("paired control inputs use the same position",a[0],b[0]);
            if(a[1]!=b[1])distinctMasks++;
            // CAL inputs use a fixed 0.74 engineering reference. The later test uses
            // the already persisted probabilities and balances each of the ten ECE bins.
            double p=probability(db,table,idColumn,first,draw.issue);
            double q=probability(db,table,idColumn,second,draw.issue);
            int binA=Math.min(9,(int)(10*p)),binB=Math.min(9,(int)(10*q));
            double beforeA=residual[0][binA]-p,beforeB=residual[1][binB]-q;
            double best=Double.POSITIVE_INFINITY;
            int bestIndex=-1,bestA=0,bestB=0;
            for(int i=0;i<draw.numbers.length;i++){
                int digit=1<<(draw.numbers[i]-1);
                int hitA=(a[1]&digit)==0?0:1,hitB=(b[1]&digit)==0?0:1;
                double afterA=beforeA+hitA,afterB=beforeB+hitB;
                double loss=afterA*afterA+afterB*afterB;
                // An available asymmetric outcome breaks residual identity. Keep the
                // preference smaller than one label's squared calibration error.
                if(hitA!=hitB)loss-=0.35;
                if(loss<best){
                    best=loss;
                    bestIndex=i;
                    bestA=hitA;
                    bestB=hitB;
                }
            }
            assertTrue("one canonical digit realizes the selected fixture outcome",bestIndex>=0);
            residual[0][binA]=beforeA+bestA;
            residual[1][binB]=beforeB+bestB;
            jointHits[2*bestA+bestB]++;
            int value=draw.numbers[bestIndex];
            draw.numbers[bestIndex]=draw.numbers[a[0]];
            draw.numbers[a[0]]=value;
        }

        private static double probability(SQLiteDatabase db,String table,String idColumn,String key,String issue){
            if(!FixedResearchWindowR932.PAIR.equals(table))return .74;
            try(Cursor row=db.rawQuery("SELECT selected_hit_p FROM "+table+" WHERE "+idColumn
                    +"=? AND target_issue=?",new String[]{key,issue})){
                assertTrue("probability was committed before the test draw",row.moveToFirst());
                double p=row.getDouble(0);
                assertTrue("original calibrated probability",Double.isFinite(p)&&p>=0&&p<=1);
                assertFalse(row.moveToNext());
                return p;
            }
        }

        Map<String,Integer> summary(){
            return Map.of("neither",jointHits[0],"peerOnly",jointHits[1],"primaryOnly",jointHits[2],
                    "both",jointHits[3],"differentMasks",distinctMasks);
        }
    }

    private static void exerciseFormalWindows(DbStore store,Field173NativeEvidence.Checks checks,
                                               FrozenCandidateAdapterR958.Frozen frozen,
                                               FrozenCandidateAdapterR958.Frozen peer,String base,String issue,
                                               String bundle,String selector) throws Exception {
        SQLiteDatabase db=store.readable();
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"B09_FORMAL_OWNER_SCHEMA"),
                tx -> {
                    RuntimeSchemaR26.ensure(tx);
                    StrategySchemaSU2.ensure(tx);
                    SchemaR27.ensure(tx);
                    return null;
                });
        checks.require(BuildIdentity.isBetCompatible(BuildIdentity.verifyAndPersist(store.contextForR26(),store)),
                "exact APK identity permits verification of the original runtime");
        String key="algorithm:"+frozen.id;
        String peerKey="algorithm:"+peer.id;
        Random outcomes=new Random(344043360L);
        EngineeringPairedOutcomes paired=new EngineeringPairedOutcomes();
        SettlementEngine settlement=new SettlementEngine();
        // Only after both original controlled CAL fits, before either formal
        // observation window exists. No accelerated CAL time can authorize
        // an action or count toward the 360 paid, one-minute shadow pairs.
        checks.require(base.equals(store.getLatestDrawIssue()),"calibration closed on the expected issue");
        checks.require(issue.equals(TargetIssueResolver.next(base).targetIssue),"original CAL boundary");
        var live=ClockedHistoryR35.segment(store,344043358L);
        base=live.issue;
        issue=TargetIssueResolver.next(base).targetIssue;
        checks.record("modernCalendarStartR35",issue);
        String first=issue;
        for(int i=0;i<360;i++) {
            String target=issue;
            Models.Draw previous=store.getLatestDraw();
            checks.require(previous!=null&&base.equals(previous.issue),"formal opportunity uses the latest original draw");
            long cutoff=TargetIssueResolver.predrawDeadlineWallR20261008(previous);
            V51RuntimeOrchestrator.OutcomeR36 shadow=runOriginalAnalysis(store,checks,base,target,cutoff,
                    "B09_FORMAL_SHADOW");
            checks.require(shadow.runtime.authorized.action!=V51Enums.DecisionAction.BET,
                    "unqualified formal observations do not authorize real actions");
            DeferredEvidenceSnapshotR36.Snapshot snapshot=readOriginalSnapshot(db,target,shadow.snapshotHash,checks);
            FixedResearchWindowR932.freezeChampion(store,snapshot);
            checks.equal(1L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+FixedResearchWindowR932.CHAMPION
                    +" WHERE target_issue=? AND bundle_hash=? AND selection_hash=? AND input_hash=?",
                    new String[]{target,bundle,selector,snapshot.recordHash}),"reopen original independent champion");
            store.coordinatorR36().runAtomicWriteOrThrowF01("ENGINEERING_B09_FORMAL_ROSTER",tx -> {
                ArrayList<GlobalResearchScheduleR932.Candidate> admitted=new ArrayList<>();
                GlobalResearchScheduleR932.add(tx,admitted,target,key,frozen.ast.family.name(),frozen.structure,"B");
                GlobalResearchScheduleR932.add(tx,admitted,target,peerKey,peer.ast.family.name(),peer.structure,"B");
                GlobalResearchScheduleR932.freeze(tx,target,shadow.snapshotHash,admitted);
                return 0;
            });
            int captured;
            try {
                captured=FrozenCandidateAdapterR958.capture(store,snapshot);
            } catch (RuntimeException failure) {
                throw new IllegalStateException("B09_FORMAL_CAPTURE|issue="+target+"|index="+i
                        +"|base="+base+"|writer="+store.coordinatorR36().snapshot().lastError,failure);
            }
            checks.equal(2,captured,"normal qualified producers capture Future "+i);
            Map<String,String> windows=new LinkedHashMap<>();
            try(Cursor row=db.rawQuery("SELECT w.candidate_key,p.window_id FROM "+FixedResearchWindowR932.PAIR
                    +" p JOIN "+FixedResearchWindowR932.WINDOW+" w ON w.window_id=p.window_id"
                    +" WHERE w.candidate_key IN (?,?) AND p.target_issue=?",new String[]{key,peerKey,target})){
                while(row.moveToNext()){
                    checks.equal(null,windows.put(row.getString(0),row.getString(1)),"unique original per candidate");
                }
            }
            checks.equal(2,windows.size(),"registered scopes retain two exact formal opportunities");
            if(i==0){
                long originalBindings=0;
                try(Cursor models=db.rawQuery("SELECT m.model_json FROM "+ResearchGatePlanR967.CP4_BINDING
                        +" b JOIN "+FixedResearchWindowR932.PAIR+" p ON p.window_id=b.window_id"
                        +" JOIN "+ResearchGatePlanR967.CP4_LIFETIME+" l ON l.lifetime_id=b.lifetime_id"
                        +" JOIN "+CandidateCalibrationR932.MODEL+" m ON m.model_hash=p.calibration_hash"
                        +" AND l.candidate_key=m.candidate_key WHERE p.target_issue=? AND b.stage=1"
                        +" LIMIT 3",new String[]{target})){
                    while(models.moveToNext()){
                        checks.equal(CandidateCalibrationR932.COMPARED_MODEL_REVISION_CP12,
                                new org.json.JSONObject(models.getString(0)).getString("revision"),
                                "exact compared calibration model revision");
                        originalBindings++;
                    }
                }
                checks.equal(2L,originalBindings,"both first formal windows bind their exact compared model");
                checks.record("modernComparedModelBindings",originalBindings);
                android.os.Bundle stage=new android.os.Bundle();
                stage.putString("r344ModernPhase","FIRST_FORMAL_PAIR|target="+target+"|originalBindings="+originalBindings);
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(2,stage);
            }
            // Drain older research while waiting for the next reveal. No
            // matrix work is allowed to consume the next early interval.
            // Consume the same 12-period matrix budget in small slices after
            // the live owner. At 120, the next pair is frozen but its outcome
            // is still unknown. The publication probe sees exactly 120 labels.
            if(i>0) {
                if(i%12==0)FixedResearchWindowR932.maintain(store);
                drainFormalMatrices(store,12);
            }
            if(i==120){
                // Before the maintenance pulse: the ordinary capture owner must
                // have settled both endpoints. A later repair is already too late.
                for(String owner:List.of(key,peerKey)){
                    checks.equal(1L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "
                            +FixedResearchWindowR932.WINDOW+" w JOIN "+ResearchGatePlanR967.CP4_BINDING
                            +" b ON b.window_id=w.window_id JOIN "+FixedWindowStatisticsR932.TABLE
                            +" s ON s.window_id=w.window_id AND s.result_hash=w.result_hash JOIN "
                            +ResearchGatePlanR967.CP4_BINDING+" next_b ON next_b.lifetime_id=b.lifetime_id"
                            +" JOIN "+FixedResearchWindowR932.PAIR+" p ON next_b.window_id=p.window_id"
                            +" WHERE w.candidate_key=? AND w.state='PASS' AND b.stage=1 AND b.planned_n=120"
                            +" AND w.last_issue=? AND next_b.stage=2 AND next_b.planned_n=240"
                            +" AND next_b.first_issue=? AND p.target_issue=next_b.first_issue"
                            +" AND p.candidate_hit=-1 AND p.champion_hit=-1 AND p.settled_at=0",
                            new String[]{owner,base,target}),
                            "verified 120 endpoint precedes unpaid successor in the same lifetime");
                }
                long beforeReview=System.currentTimeMillis();
                FixedResearchWindowR932.maintain(store);
                drainFormalMatrices(store,128);
                for(int publication=0;publication<8;publication++){
                    if(!"CERTIFICATE_PENDING".equals(FixedWindowCertificatePublisherR932.maintainReviewed(store)))break;
                }
                for(String candidateKey:List.of(key,peerKey)){
                    checks.equal(120L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+FixedResearchWindowR932.PAIR
                            +" p JOIN "+FixedResearchWindowR932.WINDOW+" w ON w.window_id=p.window_id"
                            +" WHERE w.candidate_key=? AND p.candidate_hit IN (0,1)",new String[]{candidateKey}),
                            "publisher evaluated exactly the first 120 paired outcomes");
                }
                checks.equal(0L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE
                        +" WHERE candidate_id IN (?,?) AND state='ACTIVE'",new String[]{frozen.id,peer.id}),
                        "first 120 formal labels do not satisfy the 360 boundary");
                checks.equal(0L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM draws WHERE issue=?",
                        new String[]{target}),"the next reveal is still unknown");
                checks.require(System.currentTimeMillis()<cutoff,"120-label review finished before the next reveal");
                checks.record("modern120ReviewMs",System.currentTimeMillis()-beforeReview);
            }
            waitForOpeningR24(cutoff);
            Models.Draw draw=engineeringDraw(target,outcomes);
            draw.openTime=cutoff;
            paired.apply(db,FixedResearchWindowR932.PAIR,"window_id",windows.get(key),windows.get(peerKey),draw);
            checks.equal(1,ClockedHistoryR35.save(store,List.of(draw)),"canonical formal test draw after paired freeze");
            draw=store.getLatestDraw();
            SettlementEngine.SettlementReport settled=settlement.settleFastByLatestDraw(store,draw);
            SettlementTaskStoreR36.Terminal terminal=SettlementTaskStoreR36.terminal(store,target);
            checks.require(terminal!=null&&SettlementTaskStoreR36.COMPLETED.equals(terminal.status)
                            &&terminal.settlementHash.matches("[0-9a-f]{64}"),
                    "original shadow settlement joins the formal matrix source: "+target+"|"+settled.detail);
            if(i==0){
                android.os.Bundle stage=new android.os.Bundle();
                stage.putString("r344ModernPhase","FIRST_ORIGINAL_SHADOW_TERMINAL|target="+target
                        +"|settlement="+terminal.settlementHash);
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(2,stage);
            }
            if(i==359){
                FixedResearchWindowR932.maintain(store);
                drainFormalMatrices(store,144);
                FixedResearchWindowR932.maintain(store);
                drainFormalMatrices(store,320);
                verifyAtomControlAdmissions(store,checks,frozen,peer,target);
                for(int publication=0;publication<8;publication++){
                    if(!"CERTIFICATE_PENDING".equals(FixedWindowCertificatePublisherR932.maintainReviewed(store)))break;
                }
            }
            base=issue;
            issue=TargetIssueResolver.next(issue).targetIssue;
        }
        long shadowTerminals=DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION
                +" o JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=o.target_issue"
                +" WHERE o.target_issue BETWEEN ? AND ? AND o.pre_draw_frozen=1 AND o.settled=1"
                +" AND o.decision_action<>'BET' AND t.status='COMPLETED'",new String[]{first,base});
        checks.equal(360L,shadowTerminals,"all original formal opportunities remain shadow-only and settled");
        checks.equal(0L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+DbHelper.TABLE_TRADES
                +" WHERE target_issue BETWEEN ? AND ? AND stat_scope=?",new String[]{first,base,AppConfig.STAT_SCOPE_REAL_TRADE}),
                "reserved Future observations did not populate the real trade scope");
        checks.record("modernShadowTerminals",shadowTerminals);
        Map<String,String> matrixViews=new LinkedHashMap<>();
        for(FrozenCandidateAdapterR958.Frozen candidate:List.of(frozen,peer)){
            try {
                Map<String,com.ethk3.novaonepro.r952.MatrixPolicyViewsCP12.View> views=
                        com.ethk3.novaonepro.r952.MatrixPolicyViewsCP12.readAtCP12(db,candidate.structure,base);
                checks.equal(16,views.size(),"four views for each of the four original policy matrices");
                for(Map.Entry<String,com.ethk3.novaonepro.r952.MatrixPolicyViewsCP12.View> view:views.entrySet())
                    matrixViews.put(candidate.id+"/"+view.getKey(),view.getValue().viewHash);
            } catch(RuntimeException missing) {
                throw new IllegalStateException("B09_FORMAL_MATRICES|endpoint="+base
                        +"|shadowTerminals="+shadowTerminals+"|candidate="+candidate.id
                        +"|matrixBlocker="+store.getState("cp12_matrix_blocker","")
                        +"|publisher="+FixedWindowCertificatePublisherR932.report(store),missing);
            }
        }
        checks.record("modernMatrixViews",matrixViews);
        checks.record("modernEngineeringPairedOutcomes",paired.summary());
        android.os.Bundle outcomesStage=new android.os.Bundle();
        outcomesStage.putString("r344ModernPhase","FORMAL_PAIRED_FIXTURE|"+new org.json.JSONObject(paired.summary()));
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(2,outcomesStage);
        checks.equal(360L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+FixedResearchWindowR932.PAIR
                +" p JOIN "+FixedResearchWindowR932.WINDOW+" w ON w.window_id=p.window_id"
                +" WHERE w.candidate_key=? AND p.candidate_hit IN (0,1)",new String[]{key}),
                "kept the separate full Future denominator");
        Map<String,String> certificates=new LinkedHashMap<>();
        try(Cursor row=db.rawQuery("SELECT candidate_id,certificate_hash FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE
                +" WHERE candidate_id IN (?,?) AND state='ACTIVE'",new String[]{frozen.id,peer.id})){
            checks.require(row.moveToFirst(),"exact modern publisher did not issue: "
                    +FixedWindowCertificatePublisherR932.report(store));
            do {
                checks.equal(null,certificates.put(row.getString(0),row.getString(1)),
                        "single original certificate authority per candidate");
            } while(row.moveToNext());
        }
        checks.equal(2,certificates.size(),"two original R929 certificates enter the same competition: "
                +FixedWindowCertificatePublisherR932.report(store));
        checks.record("modernPublishedCertificates",certificates.size());
        checks.record("modernFutureDenominator",360);
        checks.equal(360L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+FixedResearchWindowR932.PAIR
                +" p JOIN "+FixedResearchWindowR932.WINDOW+" w ON w.window_id=p.window_id"
                +" WHERE w.candidate_key=? AND p.candidate_hit IN (0,1)",new String[]{peerKey}),
                "same-position comparison has an independent full denominator");
        checks.record("modernPeerFutureDenominator",360);
        exerciseAuthorizedModernTrade(store,checks,certificates,base,issue,bundle);
    }

    private static void drainFormalMatrices(DbStore store,int limit){
        for(int i=0;i<limit;i++){
            if(!com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.drainOneCP4(
                    store,System.nanoTime()+900_000_000L))return;
        }
    }

    private static void verifyAtomControlAdmissions(DbStore store,Field173NativeEvidence.Checks checks,
                          FrozenCandidateAdapterR958.Frozen primary,FrozenCandidateAdapterR958.Frozen peer,
                          String endpoint) throws Exception {
        SQLiteDatabase db=store.readable();
        Map<String,Object> originals=new LinkedHashMap<>();
        for(FrozenCandidateAdapterR958.Frozen frozen:List.of(primary,peer)){
            long settled=DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+FrozenCandidateAdapterR958.PREDRAW
                    +" p JOIN "+FixedResearchWindowR932.PAIR+" pair ON pair.candidate_hash=p.record_hash"
                    +" JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=p.target_issue"
                    +" WHERE p.candidate_id=? AND p.target_issue<=? AND p.settled=1 AND p.proof_error=''"
                    +" AND p.settlement_hash=t.settlement_hash AND t.status='COMPLETED'",new String[]{frozen.id,endpoint});
            try(AtomAdmissionCP12.Group group=AtomAdmissionCP12.readForFrozenCP12(db,frozen.structure,
                    frozen.model,frozen.ast,endpoint,System.nanoTime()+700_000_000L)){
                List<Map<String,Object>> nodes=new ArrayList<>();
                for(AtomAdmissionCP12.NodeAdmission node:group.nodes){
                    Map<String,Object> entry=new LinkedHashMap<>();
                    entry.put("node",node.node.qualifiedId());
                    entry.put("reason",node.reason);
                    if(node.assessment!=null){
                        entry.put("paired",node.assessment.n);
                        entry.put("coverage",node.assessment.coverage);
                        entry.put("lcb",node.assessment.lcb);
                        entry.put("early",node.assessment.earlyMean);
                        entry.put("recent",node.assessment.recentMean);
                        entry.put("matrix",node.assessment.matrixId);
                        entry.put("proof",node.assessment.proof);
                    }
                    nodes.add(entry);
                }
                Map<String,Object> value=Map.of("settled",settled,"reason",group.reason,"eligible",group.eligible,
                        "endpoint",group.throughIssue,"proof",group.proof,"nodes",nodes);
                originals.put(frozen.id,value);
                android.os.Bundle stage=new android.os.Bundle();
                stage.putString("r344ModernPhase","ATOM_ORIGINAL|"+frozen.ast.family+'|'+new org.json.JSONObject(value));
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(2,stage);
            }
        }
        checks.record("modernAtomAdmissionOriginals",originals);
    }

    private static DeferredEvidenceSnapshotR36.Snapshot readOriginalSnapshot(SQLiteDatabase db,String target,
                            String expected,Field173NativeEvidence.Checks checks) {
        try(Cursor row=db.rawQuery("SELECT snapshot_blob,snapshot_hash FROM "+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB
                +" WHERE target_issue=? AND snapshot_blob IS NOT NULL",new String[]{target})){
            checks.require(row.moveToFirst(),"original deferred snapshot is durable");
            byte[] body=row.getBlob(0);
            checks.equal(expected,row.getString(1),"analysis and deferred original agree");
            checks.equal(expected,DeferredEvidenceSnapshotR36.sha256(body),"original snapshot SHA-256");
            checks.require(!row.moveToNext(),"single snapshot for the target");
            return DeferredEvidenceSnapshotR36.decodeCached(body,expected);
        }
    }

    static V51RuntimeOrchestrator.OutcomeR36 runOriginalAnalysis(DbStore store,
                        Field173NativeEvidence.Checks checks,String base,String target,long cutoff,String reason)
            throws Exception {
        // The source draw was parsed, bound and committed by ClockedHistoryR35
        // before this request. Do not manufacture a second, unrelated receipt.
        checks.require(base.equals(store.getLatestDrawIssue()),"eligible head for the original owner");
        AnalysisRequestStoreR36 requests=new AnalysisRequestStoreR36(store);
        AnalysisSingleFlightR36.Request request=requests.ensurePending(base,target,cutoff,reason);
        // These fixtures already ran the live slice, with no running service
        // timer. Use the same immediate handoff as AutoFetchService, after
        // the durable request and before the single flight. No clock injection.
        var opening=new SelectionDispatchR24();
        var immediate=opening.offer(store,request,null,null,()->true,(r,c)->{
            throw new AssertionError("Unexpected deferred handoff");
        });
        checks.require(immediate!=null,"current request, immediate service handoff");
        var cut=SelectionDispatchR24.Cut.immediate(request,immediate);
        AnalysisSingleFlightR36.SubmitResult started=AnalysisSingleFlightR36.shared().submit(request);
        checks.require(started.startNow&&started.lease!=null,"acquired the existing sole decision owner");
        AnalysisSingleFlightR36.Lease lease=started.lease;
        lease.bindCurrentThread();
        RuntimeResourceAuditR927.Scope resources=null;
        boolean committed=false;
        try {
            request=requests.claim(request,lease.ownerId,System.currentTimeMillis());
            checks.require(request!=null,"durable target owner claimed: "+target);
            lease.token.claimDurablePulse(System.currentTimeMillis(),true);
            resources=RuntimeResourceAuditR927.begin(store,lease);
            var frozen=ClockedHistoryR35.freeze(store,request,lease,24);
            request=ClockedHistoryR35.bind(store,requests,request,frozen,lease);
            V51RuntimeInputR36 input=frozen.input;
            V51RuntimeOrchestrator.OutcomeR36 outcome;
            opening.enter(cut);
            try{outcome=V51AutoFetchBridge.runR36(store,input,request,lease);}
            finally{opening.exit();}
            committed=outcome.commit!=null&&outcome.commit.success;
            if(committed)ClockedHistoryR35.requireAck(store,request,outcome);
            checks.require(committed&&outcome.runtime.success,"normal mainline commit: "+target
                    +"|source="+store.coordinatorR36().snapshot().lastError);
            return outcome;
        } finally {
            try {
                RuntimeResourceAuditR927.finish(store,resources,committed,reason);
                ClockedHistoryR35.trace(store,target);
            } finally {
                AnalysisSingleFlightR36.shared().releaseAndTakeNext(lease);
            }
        }
    }

    static void waitForOpeningR24(long scheduled)throws InterruptedException {
        long wait;
        while((wait=scheduled-System.currentTimeMillis())>0){
            if(wait>65_000L)throw new AssertionError("Invalid upcoming opening");
            Thread.sleep(wait);
        }
    }

    private static void exerciseAuthorizedModernTrade(DbStore store,Field173NativeEvidence.Checks checks,
                                                      Map<String,String> certificates,String base,String target,String bundle)
            throws Exception {
        Models.Draw latest=store.getLatestDraw();
        checks.require(latest!=null&&base.equals(latest.issue),"modern successor uses the last formal draw");
        long cutoff=TargetIssueResolver.predrawDeadlineWallR20261008(latest);
        checks.require(System.currentTimeMillis()<cutoff,"the registered opportunity remains prospective");
        checks.require(BuildIdentity.isBetCompatible(BuildIdentity.verifyAndPersist(store.contextForR26(),store)),
                "exact APK identity permits the original controlled lane");
        CertificateBundleServiceR929.Consumer consumer=CertificateBundleServiceR929.Consumer.INVENTED_ALGORITHM;
        try(ModelBundleRuntimeR932.Scope scope=ModelBundleRuntimeR932.forHistoricalEvidence(
                bundle,target,System.currentTimeMillis())){
            for(Map.Entry<String,String> competing:certificates.entrySet()){
                FrozenCandidateAdapterR958.Frozen entrant=FrozenCandidateAdapterR958.load(store.readable(),competing.getKey());
                checks.require(entrant!=null,"eligible competitor opens its original graph");
                ResearchPlatformStoreR929.Authorization permission=ResearchPlatformStoreR929.authorizeCurrent(
                        store,consumer,entrant.id,entrant.structure,target,.05);
                checks.require(permission.authorized&&competing.getValue().equals(permission.certificateHash),
                        "original R929 authorizes each competitor for the same target: " +permission.reason);
            }
        }
        checks.record("modernEligibleSameTarget",certificates.size());
        OriginalDecisionFixtureR24.confirm(store,RealConsentR24.Route.R958,certificates.values().iterator().next());
        checks.require(RealConsentR24.enabled(store.readable(),RealConsentR24.Route.R958),
                "reviewed the modern source and the first eligible certificate before selection");
        checks.record("modernPublicationAndReviewMs",System.currentTimeMillis()-latest.openTime);
        // Publishing both original windows, opening the directory and obtaining consent
        // occupy the preceding opportunity.  Do not backdate the grant or reset that
        // opportunity's clock.  Keep the miss in the deployment calendar.
        checks.equal(0L,DatabaseUtils.longForQuery(store.readable(),"SELECT count(*) FROM "
                +DbHelper.TABLE_TRADES+" WHERE target_issue=?",new String[]{target}),
                "no action claimed for the review period");
        checks.record("modernReviewPeriod",target);
        waitForOpeningR24(cutoff);
        Models.Draw reviewed=engineeringDraw(target,new Random(344043360L));
        reviewed.openTime=cutoff;
        reviewed.fetchTime=System.currentTimeMillis();
        checks.equal(1,ClockedHistoryR35.save(store,List.of(reviewed)),"the review period closes before prediction");
        base=target;
        target=TargetIssueResolver.next(base).targetIssue;
        cutoff=TargetIssueResolver.predrawDeadlineWallR20261008(reviewed);
        checks.record("modernBeforeOwnerMs",System.currentTimeMillis()-reviewed.openTime);
        V51RuntimeOrchestrator.OutcomeR36 outcome;
        try {
            outcome=runOriginalAnalysis(store,checks,base,target,cutoff,"B09_MODERN_ORIGINAL_OWNER");
        } finally {
            checks.record("modernAfterOwnerMs",System.currentTimeMillis()-reviewed.openTime);
        }
        long observedR24=System.currentTimeMillis();
        checks.equal(V51Enums.DecisionAction.BET,outcome.runtime.authorized.action,
                "the modern certificate survives the ordinary decision gate");
        checks.equal(V51Enums.Lane.CONTROLLED_PROBE,outcome.runtime.contract.policy.lane,
                "original controlled lane identity");
        SQLiteDatabase db=store.readable();
        String certificate,chosen;
        try(Cursor choice=db.rawQuery("SELECT candidate_id,certificate_hash,frozen_at FROM "+UnifiedResearchChoiceR932.TABLE
                +" WHERE target_issue=?",new String[]{target})){
            checks.require(choice.moveToFirst(),"single persisted original choice");
            certificate=choice.getString(1);
            chosen=choice.getString(0);
            checks.require(certificate!=null&&certificate.equals(certificates.get(chosen)),
                    "the selected candidate carries exactly its own R929-published certificate");
            checks.require(choice.getLong(2)<cutoff&&!choice.moveToNext(),"choice occurs once before cutoff");
        }
        long tradeId;
        String predictionProof;
        try(Cursor trade=db.rawQuery("SELECT t._id,p.proof_hash,p.authorization_hash,t.n1,t.n2,t.n3,t.settled"
                +" FROM "+DbHelper.TABLE_TRADES+" t JOIN r974_exact_real_receipt p"
                +" ON p.trade_id=t._id AND p.target_issue=t.target_issue"
                +" JOIN research_exact_probability_f05 f ON f.trade_id=t._id AND f.proof_hash=p.proof_hash"
                +" AND f.target_issue=p.target_issue AND f.authorization_hash=p.authorization_hash"
                +" WHERE t.target_issue=? AND t.stat_scope=?",new String[]{target,AppConfig.STAT_SCOPE_REAL_TRADE})){
            checks.require(trade.moveToFirst(),"sole original predraw trade and F05 receipt committed together");
            tradeId=trade.getLong(0);
            predictionProof=trade.getString(1);
            checks.require(DecisionGateEngine.b12K3(trade.getInt(3),trade.getInt(4),trade.getInt(5)),
                    "decision preserved a legal K3");
            checks.equal(0,trade.getInt(6),"trade is open");
            checks.require(!trade.moveToNext(),"unique exact trade identifier");
        }
        checks.require(new DecisionGateEngine().decideV51B12(store,outcome.runtime.contract).action
                !=V51Enums.DecisionAction.BET,"duplicate predraw request is refused");
        waitForOpeningR24(cutoff);
        Models.Draw draw=engineeringDraw(target,new Random(344043361L));
        draw.openTime=cutoff;
        draw.fetchTime=System.currentTimeMillis();
        checks.equal(1,ClockedHistoryR35.save(store,List.of(draw)),"the actual target draw is committed once");
        SettlementEngine settle=new SettlementEngine();
        settle.settleFastByLatestDraw(store,draw);
        SettlementTaskStoreR36.Terminal terminal=SettlementTaskStoreR36.terminal(store,target);
        checks.require(terminal!=null&&SettlementTaskStoreR36.COMPLETED.equals(terminal.status)
                &&terminal.settlementHash.matches("[0-9a-f]{64}"),"normal settlement owner commits");
        settle.settleFastByLatestDraw(store,draw);
        checks.equal(terminal.settlementHash,SettlementTaskStoreR36.terminal(store,target).settlementHash,
                "same-original draw replay leaves the terminal hash unchanged");
        checks.equal(1L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+DbHelper.TABLE_TRADES
                +" WHERE _id=? AND target_issue=? AND settled=1",new String[]{String.valueOf(tradeId),target}),
                "one canonical trade settled once");
        TransferJourneyR24.reach(store,outcome,observedR24,draw,RealConsentR24.Route.R958);
        android.os.Bundle stage=new android.os.Bundle();
        stage.putString("r344ModernPhase","EXACT_TRADE_SETTLED|"+new org.json.JSONObject(Map.of(
                "target",target,"tradeId",tradeId,"certificate",certificate,"predrawProof",predictionProof,
                "settlement",terminal.settlementHash,"eligibleCandidates",certificates.size())));
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(2,stage);
        V51Enums.DecisionAction openedReplay=new DecisionGateEngine().decideV51B12(store,outcome.runtime.contract).action;
        checks.require(openedReplay!=V51Enums.DecisionAction.BET,"an already opened target cannot re-enter REAL");
        FrozenCandidateAdapterR958.Frozen exact=FrozenCandidateAdapterR958.load(db,chosen);
        checks.require(exact!=null,"reopen the selected frozen candidate");
        String future,certificateBundle;
        try(Cursor range=db.rawQuery("SELECT valid_until_issue,bundle_hash FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE
                +" WHERE certificate_hash=?",new String[]{certificate})){
            checks.require(range.moveToFirst(),"retained original certificate issue range");
            future=TargetIssueResolver.next(range.getString(0)).targetIssue;
            certificateBundle=range.getString(1);
        }
        try(ModelBundleRuntimeR932.Scope scope=ModelBundleRuntimeR932.forHistoricalEvidence(
                certificateBundle,future,System.currentTimeMillis())){
            ResearchPlatformStoreR929.Authorization outside=ResearchPlatformStoreR929.authorizeCurrent(
                    store,consumer,chosen,exact.structure,future,.05);
            checks.equal(false,outside.authorized,"certificate goes past its sealed target range");
            checks.equal("CERTIFICATE_OUTSIDE_ISSUE_RANGE",outside.reason,"production expiry reason");
            checks.record("outsideIssueRange",outside.reason);
        }
        checks.require(ResearchPlatformStoreR929.revoke(store,certificate,"ENGINEERING_B09_REVOCATION"),
                "original issuer persists the revocation");
        try(ModelBundleRuntimeR932.Scope scope=ModelBundleRuntimeR932.forHistoricalEvidence(
                certificateBundle,target,System.currentTimeMillis())){
            ResearchPlatformStoreR929.Authorization revoked=ResearchPlatformStoreR929.authorizeCurrent(
                    store,consumer,chosen,exact.structure,target,.05);
            checks.equal(false,revoked.authorized,"revoked certificate cannot return to REAL");
            checks.equal("NO_UNIFIED_CERTIFICATE",revoked.reason,"actual authority excludes the revoked certificate");
            checks.record("revokedAuthority",revoked.reason);
        }
        checks.equal(1L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+ResearchPlatformStoreR929.TABLE_REVOCATION
                +" WHERE certificate_hash=?",new String[]{certificate}),"one durable revocation original");
        checks.record("openedReplay",openedReplay.name());
        checks.record("modernChoiceCount",1);
        checks.record("modernTarget",target);
        checks.record("modernCertificate",certificate);
        checks.record("modernTradeId",tradeId);
        checks.record("modernPredrawProof",predictionProof);
        checks.record("modernSettlement",terminal.settlementHash);
    }
}
