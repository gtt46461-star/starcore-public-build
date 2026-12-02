package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.R344B05CheckpointNativeTest;
import com.ethk3.novaonepro.ResearchEvaluationRunR967;
import com.ethk3.novaonepro.ResearchPlatformStoreR929;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ServiceHeartbeatStore;
import com.ethk3.novaonepro.SettlementTaskStoreR36;
import com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;
import com.ethk3.novaonepro.r952.CandidateAstR952.Family;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.ExpertRef;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.Model;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.ModelKind;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.Modern;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.Dataset;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.Phase;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.Row;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.State;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Signed device checks for checkpoint parity and the existing development owners. */
public final class R344B06TrainingNativeTest {
    private static final int TRAIN = 300;

    @Test public void originalKernelsRecoverIdenticalNumericalStatesAndValidation() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                Map<ModelKind, Model> results = new EnumMap<>(ModelKind.class);
                Map<String, Object> kernels = new LinkedHashMap<>();
                for (ModelKind kind : ModelKind.values()) {
                    if (kind == ModelKind.EXPERT_HEDGE) continue;
                    results.put(kind, finishWithRecovery(dataset(kind, List.of()), kernels));
                }
                List<Model> teachers = List.of(results.get(ModelKind.SOFTMAX_LINEAR),
                        results.get(ModelKind.OVR_LOGISTIC));
                Model hedge = finishWithRecovery(dataset(ModelKind.EXPERT_HEDGE, teachers), kernels);
                assertEquals(2, hedge.modern().experts.size());
                assertNotEquals(hedge.modern().weights()[0], hedge.modern().weights()[1], 0.0);
                checks.equal(6, kernels.size(), "Each original numerical kernel actually executed");
                checks.record("numericalCheckpointParity", kernels);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                        RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                        "Numerical replay on isolated chronological engineering input");
            } finally {
                store.close();
            }
        });
    }

    @Test public void runtimeOwnerTrainsAndFreezesIndependentFixedAndLinear() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            ServiceHeartbeatStore enabled = new ServiceHeartbeatStore(app);
            RuntimeCoordinatorR26 runtime = null;
            try {
                SQLiteDatabase db = store.readable();
                List<Models.Draw> history = history(1500);
                checks.equal(history.size(), R344B05CheckpointNativeTest.saveHistory(store, history),
                        "The real history owner commits the chronological engineering observations");
                for (int page = 0; page < 4; page++) {
                    R344B05CheckpointNativeTest.drainWriter(store);
                    SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store, 500);
                }
                checks.require(count(db, "SELECT count(*) FROM " + DbHelper.TABLE_R36_SETTLEMENT_TASK) > 0,
                        "The no-predraw settlement fixtures have actual task rows");
                checks.equal(0L, count(db, "SELECT count(*) FROM " + DbHelper.TABLE_R36_SETTLEMENT_TASK
                        + " WHERE status<>'NO_PREDRAW_CANONICAL_TERMINAL'"), "No predicted settlement is manufactured");
                requireNoAuthority(db, checks);
                long catalogEnd = System.nanoTime() + 240_000_000_000L;
                while (!AtomCatalogImportCP12.completeCP12(db) || count(db,
                        "SELECT count(*) FROM research_molecule_seed_v2 WHERE state='VALIDATED' AND position=1") == 0) {
                    checks.require(System.nanoTime() < catalogEnd, "Original catalog and one learned seed must be ready");
                    R344B05CheckpointNativeTest.drainWriter(store);
                    ModernSeedFactoryCP12.maintain(store, System.nanoTime() + 850_000_000L);
                }
                String fixed = register(store, Family.FREQUENCY);
                String linear = register(store, Family.LINEAR);
                for (String id : List.of(fixed, linear)) {
                    checks.equal("PENDING|0", text(db, "SELECT status||'|'||attempt_count FROM "
                            + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", id),
                            "Original TRAIN is durably pending before starting the runtime");
                }
                // The original selected TRAIN subslot must keep its waiting position on a short slice.
                store.setState("cp11_training_subslot", "1");
                checks.require(!ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,
                        System.nanoTime() + 175_000_000L), "A short slice must yield");
                checks.equal("1", store.getState("cp11_training_subslot", ""), "The selected owner remains next");
                checks.equal("PENDING|0", text(db, "SELECT status||'|'||attempt_count FROM "
                        + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", fixed), "A refused slice claims no task");

                enabled.setUserEnabled(true);
                store.requestLegacySchemaMigrationR31();
                runtime = new RuntimeCoordinatorR26(store);
                final long end = SystemClock.elapsedRealtime() + 490_000L;
                long nextHealth = 0L;
                Map<String, Object> observedClaims = new LinkedHashMap<>();
                Map<String, Object> cursorObservations = new LinkedHashMap<>();
                while (SystemClock.elapsedRealtime() < end && runtime.isRunning()) {
                    long now = SystemClock.elapsedRealtime();
                    if (now >= nextHealth) {
                        nextHealth = now + 2000L;
                        WriterHoldFaultsR31.drainControlSliceR32(store);
                    }
                    String observed = store.getState(ResearchTrainingHookRegistryR952.DEVELOPMENT_CLAIM_OBSERVATION_R344, "");
                    if (!observed.isEmpty()) {
                        org.json.JSONObject claim = new org.json.JSONObject(observed);
                        String id = claim.optString("task");
                        if ((id.equals(fixed) || id.equals(linear)) && !observedClaims.containsKey(id))
                            observedClaims.put(id, claim);
                    }
                    for (String id : List.of(fixed, linear)) {
                        String cursor = text(db, "SELECT cursor FROM " + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", id);
                        if (cursor.startsWith("FEATURES|") || cursor.startsWith("CHECKPOINT|")) {
                            String stage = cursor.substring(0, cursor.indexOf('|'));
                            cursorObservations.putIfAbsent(id + "|" + stage, cursor);
                        }
                    }
                    if (frozen(db, fixed) && frozen(db, linear)) break;
                    SystemClock.sleep(80L);
                }
                String outerStatus = store.getState("r912_research_continuity_status", "");
                checks.require(frozen(db, fixed) && frozen(db, linear), "Owner chain must yield complete models and freezes: "
                        + taskStatus(db, fixed) + " / " + taskStatus(db, linear) + " / " + outerStatus
                        + " / " + store.getState("r344_development_admission", ""));
                checks.require(count(db, "SELECT steps FROM r26_task WHERE task_id='modern-research-continuity'") > 0,
                        "The normal RuntimeCoordinator advanced the owned continuity lane");
                checks.require(count(db, "SELECT count(*) FROM " + ResearchTaskQueueR967.TABLE
                        + " WHERE kind='MAINTENANCE' AND candidate_id='lane:13' AND attempt_count>0") > 0,
                        "The original lane 13 has a durable claim");
                checks.equal(2, observedClaims.size(), "Read the real source and exact claims for both original task IDs");
                requireNoAuthority(db, checks);
                checks.record("trainOwner", Map.of("fixed", modelReceipt(db, fixed, checks),
                        "linear", modelReceipt(db, linear, checks), "claims", observedClaims,
                        "cursorObservations", cursorObservations, "lane13", outerStatus,
                        "runtimeTask", "modern-research-continuity", "shortSliceRetainedSubslot", true,
                        "real", 0, "certificate", 0, "rollingEvents", 0));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                        RuntimeObservationScopeR341.databaseIdentity(db), "Original runtime and freeze owners on isolated history");
            } finally {
                enabled.setUserEnabled(false);
                if (runtime != null) runtime.closeAndReleaseStore();
                else store.close();
            }
        });
    }

    private static List<Models.Draw> history(int count) {
        long first = TargetIssueResolver.sequenceOrdinalSU1("202611270001");
        long latestOpen = System.currentTimeMillis() - 2000L;
        List<Models.Draw> result = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            Models.Draw draw = R343TrainingNativeTest.draw(TargetIssueResolver.fromSequenceOrdinalSU1(first + index), index);
            draw.openTime = latestOpen - 60_000L * (count - index - 1);
            draw.fetchTime = draw.openTime + 100L;
            result.add(draw);
        }
        return result;
    }

    private static String register(DbStore store, Family family) {
        R344B05CheckpointNativeTest.drainWriter(store);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("CP12_FAMILY_WHEEL", db -> {
            db.execSQL("UPDATE " + ModernFamilyFactoryCP12.WHEEL + " SET next_family=? WHERE singleton=1",
                    new Object[]{family.ordinal()});
            return 0;
        });
        String task = ModernFamilyFactoryCP12.maintain(store, System.nanoTime() + 15_000_000_000L);
        assertTrue("Factory must enqueue " + family + ": " + task, task.matches("[a-f0-9]{64}"));
        return task;
    }

    private static boolean frozen(SQLiteDatabase db, String task) {
        return count(db, "SELECT count(*) FROM " + ResearchTaskQueueR967.TABLE + " t"
                + " JOIN " + ResearchEvaluationRunR967.EVAL + " e ON e.learner_id=t.candidate_id"
                + " AND e.source_artifact=t.result_hash WHERE t.task_id=? AND t.status='COMPLETED'", task) == 1L;
    }

    private static Map<String, Object> modelReceipt(SQLiteDatabase db, String task, Field173NativeEvidence.Checks checks)
            throws Exception {
        try (Cursor row = db.rawQuery("SELECT t.candidate_id,t.input_hash,t.stream_seq,t.result_hash,t.attempt_count,"
                + "a.payload_hash,a.model_payload,d.receipt_hash,d.receipt_json,d.validation_hash,d.validation_json,"
                + "e.candidate_id,e.created_issue,e.trained_until_issue,e.model_hash,c.future_n,c.may_create_real"
                + " FROM " + ResearchTaskQueueR967.TABLE + " t JOIN r952_artifact a ON a.artifact_hash=t.result_hash"
                + " JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash AND d.protocol_hash=t.stream_seq"
                + " JOIN " + ResearchEvaluationRunR967.EVAL + " e ON e.learner_id=t.candidate_id AND e.source_artifact=a.artifact_hash"
                + " JOIN r952_candidate c ON c.candidate_id=t.candidate_id WHERE t.task_id=? AND t.status='COMPLETED'",
                new String[]{task})) {
            checks.require(row.moveToFirst(), "The original task, model, validation, development receipt and freeze join");
            org.json.JSONObject receipt = new org.json.JSONObject(row.getString(8));
            org.json.JSONObject validation = new org.json.JSONObject(row.getString(10));
            checks.equal(row.getString(1), receipt.getString("inputHash"), "Receipt retains the original input");
            checks.equal(row.getString(2), receipt.getString("protocolHash"), "Receipt retains the original protocol");
            checks.equal(row.getString(7), hash(row.getString(8)), "Development receipt bytes match their durable identity");
            checks.equal(row.getString(9), hash(row.getString(10)), "Validation bytes match their durable identity");
            checks.equal(row.getString(5), CandidateCompilerR952.Model.parse(row.getString(6)).hash(), "The persisted model reopens");
            checks.equal(row.getString(5), row.getString(14), "The first freeze uses the trained model");
            checks.require(row.getString(12).compareTo(row.getString(13)) > 0, "Freeze starts after the validation boundary");
            checks.equal(120, receipt.getInt("validationN"), "Use the original 120-row validation tape");
            checks.equal(0, row.getInt(15), "Development is separate from FUTURE");
            checks.equal(0, row.getInt(16), "Development is separate from REAL");
            Map<String, Object> values = Map.ofEntries(Map.entry("task", task), Map.entry("learner", row.getString(0)),
                    Map.entry("input", row.getString(1)), Map.entry("protocol", row.getString(2)),
                    Map.entry("artifact", row.getString(3)), Map.entry("attempts", row.getInt(4)),
                    Map.entry("model", row.getString(5)), Map.entry("receipt", row.getString(7)),
                    Map.entry("validation", row.getString(9)), Map.entry("freeze", row.getString(11)),
                    Map.entry("freezeTarget", row.getString(12)), Map.entry("trainedUntil", row.getString(13)),
                    Map.entry("tape", validation.getString("orderedPredictionHash")),
                    Map.entry("kind", receipt.getString("kind")), Map.entry("optimizerSteps", receipt.getLong("optimizerSteps")),
                    Map.entry("trainRows", receipt.getInt("trainN")));
            checks.require(!row.moveToNext(), "One actual model, receipt and freeze per training task");
            return values;
        }
    }

    private static void requireNoAuthority(SQLiteDatabase db, Field173NativeEvidence.Checks checks) {
        checks.equal(0L, count(db, "SELECT count(*) FROM " + DbHelper.TABLE_REAL_TRADE_LEDGER), "The real ledger is empty");
        checks.equal(0L, count(db, "SELECT count(*) FROM " + ResearchPlatformStoreR929.TABLE_CERTIFICATE), "No certificates");
        checks.equal(0L, count(db, "SELECT count(*) FROM " + RollingLearnerR343.EVENT), "No rolling event substituted for training");
    }

    private static String taskStatus(SQLiteDatabase db, String task) {
        return text(db, "SELECT status||'|'||attempt_count||'|'||cursor||'|'||last_error FROM "
                + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", task);
    }

    private static long count(SQLiteDatabase db, String sql, String... args) {
        return android.database.DatabaseUtils.longForQuery(db, sql, args);
    }

    private static String text(SQLiteDatabase db, String sql, String... args) {
        try (Cursor row = db.rawQuery(sql, args)) {
            if (!row.moveToFirst()) throw new AssertionError("Missing source row: " + sql);
            String result = row.getString(0);
            if (row.moveToNext()) throw new AssertionError("Ambiguous source row: " + sql);
            return result;
        }
    }

    private static Dataset dataset(ModelKind kind,List<Model> teachers) {
        boolean fixed=kind==ModelKind.FIXED_GRAPH, tree=kind==ModelKind.HISTOGRAM_TREE;
        int features=fixed||!teachers.isEmpty()?0:1;
        int dimension=fixed?10:teachers.isEmpty()?2:10*teachers.size();
        String issue="202611270001";
        String binding=hash("R344 numerical fixtures "+kind);
        List<Row> rows=new ArrayList<>();
        List<ExpertRef> refs=new ArrayList<>();
        for(Model teacher:teachers)
            refs.add(new ExpertRef(hash("fixture binding "+teacher.hash()),teacher.hash(),
                                   teacher.modern().featureManifestHash,1));
        for(int i=0;i<TRAIN+120;i++){
            if(i==TRAIN)issue=TargetIssueResolver.next(issue).targetIssue;
            // The feature uses the previous generated label in the isolated chronological fixture.
            int previous=(i+9)%10, next=(previous+1)%10;
            double[] values=features>0?new double[]{previous}:new double[dimension];
            if(fixed){
                for(int d=0;d<10;d++)values[d]=1+((d+10-previous)%10==1?5:0);
            } else {
                for(int e=0;e<teachers.size();e++){
                    Modern teacher=teachers.get(e).modern();
                    double[] probabilities=teacher.probabilities(new double[]{
                            (previous-teacher.mean(0))/teacher.std(0),1});
                    System.arraycopy(probabilities,0,values,e*10,10);
                }
            }
            boolean[] present=new boolean[values.length];
            Arrays.fill(present,true);
            rows.add(new Row(issue,hash(issue+'|'+previous+'|'+binding),values,present,next+1));
            if(i<TRAIN+119)issue=TargetIssueResolver.next(issue).targetIssue;
        }
        Family family=Arrays.stream(Family.values()).filter(f->f!=Family.HYBRID && CandidateAstR952.familyAccepts(f,kind))
                .findFirst().orElseThrow(AssertionError::new);
        double[] leaf=tree?new double[10]:new double[0];
        if(tree)Arrays.fill(leaf,0.1);
        int[] leafShape=tree?new int[]{-1}:new int[0];
        double[] std=new double[features];
        Arrays.fill(std,1);
        Modern model=new Modern(kind,family,dimension,features,teachers.size(),TRAIN,913L,issue,
                binding,binding,binding,binding,new double[features],std,
                new double[Modern.expectedWeights(kind,dimension,features,teachers.size())],
                leafShape,new double[leafShape.length],leafShape,leafShape,leaf,refs);
        return new Dataset(model,hash(binding+" protocol"),hash(binding+" input"),
                Collections.nCopies(features,"n0"),Collections.nCopies(features,"MASK"),rows,TRAIN);
    }

    private static Model finishWithRecovery(Dataset data, Map<String, Object> results) {
        ModelKind kind=data.shape.kind;
        State direct=DevelopmentTrainerCP9.start(data);
        State resumed=DevelopmentTrainerCP9.start(data);
        boolean mainState=false, tapeState=false, normalizerState=false, quantileState=false;
        Map<String, Object> phases = new LinkedHashMap<>();
        for(int steps=0;!direct.complete();steps++){
            assertTrue("bounded fixture "+kind,steps<500_000);
            DevelopmentTrainerCP9.step(data,direct);
            DevelopmentTrainerCP9.step(data,resumed);
            if(!normalizerState && data.shape.featureN>0 && resumed.phase()==Phase.NORMALIZER && resumed.rowCursor()==39){
                resumed=reload(data,resumed,phases);
                normalizerState=true;
            }
            if (!quantileState && resumed.phase() == Phase.TREE_QUANTILES) {
                resumed=reload(data,resumed,phases);
                quantileState=true;
            }
            if(!mainState && (kind==ModelKind.HISTOGRAM_TREE && resumed.phase()==Phase.TREE_SCAN && steps>330
                    || kind!=ModelKind.HISTOGRAM_TREE && resumed.phase()==Phase.TRAIN && resumed.rowCursor()==47)){
                if(kind==ModelKind.SOFTMAX_LINEAR || kind==ModelKind.OVR_LOGISTIC || kind==ModelKind.MLP_D32_16_10)
                    assertTrue(resumed.pendingBatchRows()>0 && resumed.optimizerSteps()>0);
                resumed=reload(data,resumed,phases);
                mainState=true;
            }
            if(!tapeState && resumed.phase()==Phase.VALIDATE){
                for(int n=0;n<23;n++){
                    DevelopmentTrainerCP9.step(data,direct);
                    DevelopmentTrainerCP9.step(data,resumed);
                }
                resumed=reload(data,resumed,phases);
                tapeState=true;
            }
        }
        assertTrue(mainState && tapeState && resumed.complete());
        if (kind == ModelKind.HISTOGRAM_TREE) assertTrue(quantileState);
        assertArrayEquals(DevelopmentTrainerCP9.checkpoint(data,direct),DevelopmentTrainerCP9.checkpoint(data,resumed));
        assertEquals(direct.orderedPredictionHash(),resumed.orderedPredictionHash());
        assertTrue(Double.isFinite(resumed.validationCE()) && Double.isFinite(resumed.validationBrier()));
        if(data.shape.featureN>0){
            assertTrue(normalizerState);
            assertEquals(TRAIN,resumed.normalizerCount(0));
            assertEquals(4.5,resumed.normalizerMean(0),1e-12);
        }
        String receipt=hash("fixture receipt "+data.rowsHash);
        Model fitted=DevelopmentTrainerCP9.finish(data,resumed,receipt);
        assertEquals(DevelopmentTrainerCP9.finish(data,direct,receipt).hash(),fitted.hash());
        assertEquals(receipt,fitted.modern().developmentReceiptHash);
        if(kind==ModelKind.FIXED_GRAPH)assertEquals(0,resumed.optimizerSteps());
        else if(kind==ModelKind.HISTOGRAM_TREE)assertTrue(fitted.modern().treeFeatures().length>1);
        else assertTrue(resumed.optimizerSteps()>0);
        results.put(kind.name(), Map.of("model", fitted.hash(), "tape", resumed.orderedPredictionHash(),
                "stateSha256", TrainingCasCP12.hex(TrainingCasCP12.sha().digest(DevelopmentTrainerCP9.checkpoint(data, resumed))),
                "optimizerSteps", resumed.optimizerSteps(), "selectedEpoch", resumed.selectedEpoch(),
                "treeNodes", fitted.modern().treeFeatures().length, "resumedPhases", phases,
                "truncatedCheckpointRejected", true));
        return fitted;
    }

    private static State reload(Dataset data, State live, Map<String, Object> phases) {
        byte[] binary=DevelopmentTrainerCP9.checkpoint(data,live);
        phases.put(live.phase().name(), Map.of("row", live.rowCursor(), "epoch", live.epoch(),
                "pendingRows", live.pendingBatchRows(), "optimizerSteps", live.optimizerSteps(),
                "checkpoint", TrainingCasCP12.hex(TrainingCasCP12.sha().digest(binary))));
        State resumed=DevelopmentTrainerCP9.restore(data,binary);
        assertArrayEquals(binary,DevelopmentTrainerCP9.checkpoint(data,resumed));
        byte[] damaged=Arrays.copyOf(binary,binary.length-1);
        assertThrows(IllegalArgumentException.class,()->DevelopmentTrainerCP9.restore(data,damaged));
        return resumed;
    }

    private static String hash(String value) { return V51ChecksumEngine.sha256(value); }
}
