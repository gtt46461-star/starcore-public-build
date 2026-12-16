package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.LegacySchemaCoordinatorR926;
import com.ethk3.novaonepro.FrozenCandidateAdapterR958;
import com.ethk3.novaonepro.R344B05CheckpointNativeTest;
import com.ethk3.novaonepro.ResearchEvaluationRunR967;
import com.ethk3.novaonepro.ResearchPlatformStoreR929;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ServiceHeartbeatStore;
import com.ethk3.novaonepro.SchemaDomainCoordinatorR926;
import com.ethk3.novaonepro.SettlementTaskStoreR36;
import com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930;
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

    @Test public void runtimeOwnerTrainsAndFreezesIndependentFamilies() throws Exception {
        Field173NativeEvidence.run(runtimeOwnerR24());
    }

    static Field173NativeEvidence.CheckedCase runtimeOwnerR24() {
        return (app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            ServiceHeartbeatStore enabled = new ServiceHeartbeatStore(app);
            RuntimeCoordinatorR26 runtime = null;
            try {
                SQLiteDatabase db = store.readable();
                awaitOwnerSchema(store, checks);
                // The shared IMPORT slot can also dispatch rule and factor jobs.
                // Choose no history yet: a family-wheel selection alone cannot
                // keep those independent owners from opening training inputs.
                checks.equal(0L, count(db, "SELECT count(*) FROM draws"), "Use a fresh isolated history");
                long catalogEnd = System.nanoTime() + 240_000_000_000L;
                importCatalog(store, checks);
                while (ModernSeedFactoryCP12.verifiedMaterializedCountR343(db) == 0 || count(db,
                        "SELECT count(*) FROM research_molecule_seed_v2 WHERE state='VALIDATED' AND position=1") == 0) {
                    checks.require(System.nanoTime() < catalogEnd, "Original catalog and one learned seed must be ready");
                    chooseFamily(store, Family.EXPERT);
                    ModernSeedFactoryCP12.maintain(store, System.nanoTime() + 850_000_000L);
                }
                checks.equal(0L, count(db, "SELECT count(*) FROM " + ResearchTaskQueueR967.TABLE
                        + " WHERE kind='TRAIN_CANDIDATE'"), "The verified seed prefix predates all TRAIN inputs");
                List<Models.Draw> history = history(1500, System.currentTimeMillis() - 2_000L);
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
                checks.equal(0L, count(db, "SELECT count(*) FROM " + ResearchTaskQueueR967.TABLE
                        + " WHERE kind='TRAIN_CANDIDATE'"), "Catalog setup leaves the original queue empty");
                Map<Family, String> tasks = new EnumMap<>(Family.class);
                for (Family family : List.of(Family.FREQUENCY, Family.LINEAR, Family.LOGISTIC, Family.TREE, Family.NEURAL)) {
                    tasks.put(family, registerOwnedFamily(store, family));
                }
                checks.equal(5, new java.util.HashSet<>(tasks.values()).size(), "Five distinct input tasks");
                Map<String, String> requested = new LinkedHashMap<>();
                for (Map.Entry<Family, String> entry : tasks.entrySet()) requested.put(entry.getKey().name(), entry.getValue());
                checks.record("ownerTaskByFamily", requested);
                emitOwnerSignal("r344B06OwnerTasks", new org.json.JSONObject().put("count", tasks.size()));
                String fixed = tasks.get(Family.FREQUENCY);
                for (String id : tasks.values()) {
                    checks.equal("PENDING|0", text(db, "SELECT status||'|'||attempt_count FROM "
                            + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", id),
                            "Original TRAIN is durably pending before starting the runtime");
                }
                // The original selected TRAIN subslot must keep its waiting position on a short slice.
                store.setState("cp11_training_subslot", "1");
                checks.require(!ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,
                        System.nanoTime() + 175_000_000L), "A short slice must yield");
                checks.equal("1", store.getState("cp11_training_subslot", ""), "The selected owner remains next");
                org.json.JSONObject budgetRefusal = new org.json.JSONObject(store.getState("r344_development_admission", ""));
                checks.equal("YIELD_BEFORE_CLAIM", budgetRefusal.getString("result"), "Read the actual subslot reason");
                checks.equal("PENDING|0", text(db, "SELECT status||'|'||attempt_count FROM "
                        + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", fixed), "A refused slice claims no task");

                observeProductionClaims(store, checks);
                enabled.setUserEnabled(true);
                runtime = new RuntimeCoordinatorR26(store);
                final long sessionStart = SystemClock.elapsedRealtime();
                final long end = sessionStart + 1_800_000L;
                long competitionReleasedAt = -1L;
                Map<String, Object> pressureAtRelease = new LinkedHashMap<>();
                long nextHealth = 0L;
                long nextObservation = 0L;
                long nextWriterControl = 0L;
                Map<String, Object> observedClaims = new LinkedHashMap<>();
                Map<String, Object> cursorObservations = new LinkedHashMap<>();
                while (SystemClock.elapsedRealtime() < end && runtime.isRunning()) {
                    long now = SystemClock.elapsedRealtime();
                    if (now >= nextHealth) {
                        nextHealth = now + 5000L;
                        if (!store.coordinatorForResearchR952().isLegacyRuntimeSchemaReady()) {
                            store.requestLegacySchemaMigrationR31();
                        }
                    }
                    if (now >= nextWriterControl) {
                        // In the field AutoFetchService dispatches the Health writer.
                        // This isolated process has no service. Give its real durable
                        // drain a bounded turn while those fault originals accumulate.
                        nextWriterControl = now + (WriterHoldFaultsR31.deferResearch() ? 500L : 5_000L);
                        WriterHoldFaultsR31.drainControlSliceR32(store);
                    }
                    if (now >= nextObservation) {
                        nextObservation = now + 30_000L;
                        reportOwnerState(store, runtime, tasks);
                        // After observing competition, exercise the resource-available
                        // phase without replacing the R26 worker or any TRAIN lease.
                        // Only this isolated test's unrelated R27 pool is drained.
                        Map<String,Object> writer = WriterHoldFaultsR31.snapshot();
                        if (competitionReleasedAt < 0 && now - sessionStart >= 120_000L && runtime.r27() != null) {
                            pressureAtRelease.put("poolBefore", runtime.r27().pool().shutdownStateR31());
                            pressureAtRelease.put("writer", writer);
                            pressureAtRelease.put("elapsedMs", now - sessionStart);
                            runtime.r27().pool().close();
                            checks.require(runtime.r27().pool().awaitResourcesTerminatedR31(45_000L),
                                    "The competing pool released its actual worker resources");
                            competitionReleasedAt = SystemClock.elapsedRealtime() - sessionStart;
                            pressureAtRelease.put("poolAfter", runtime.r27().pool().shutdownStateR31());
                            emitOwnerSignal("r344B06Competition", new org.json.JSONObject(pressureAtRelease));
                        }
                    }
                    for (String id : tasks.values()) {
                        try (Cursor row = db.rawQuery("SELECT cursor FROM " + ResearchTaskQueueR967.TABLE
                                + " WHERE task_id=? AND cursor LIKE '%|%'", new String[]{id})) {
                            if (row.moveToFirst()) {
                                String cursor = row.getString(0);
                                String stage = cursor.startsWith("FEATURES|") ? "feature" : "numerical";
                                cursorObservations.putIfAbsent(id + "|" + stage, cursor);
                            }
                        }
                    }
                    if (tasks.values().stream().allMatch(id -> frozen(db, id))) break;
                    SystemClock.sleep(500L);
                }
                reportOwnerState(store, runtime, tasks);
                String outerStatus = store.getState("r912_research_continuity_status", "");
                String runtimeAdmission = store.getState("r344_runtime_training_admission", "");
                String laneAdmission = store.getState("r344_lane13_training_admission", "");
                String directorAdmission = store.getState("r344_director_train_admission", "");
                checks.require(!runtimeAdmission.isEmpty() && !laneAdmission.isEmpty() && !directorAdmission.isEmpty(),
                        "Read back the source, fence and slice through the original owner chain");
                Map<String, Object> models = new LinkedHashMap<>();
                for (Map.Entry<Family, String> entry : tasks.entrySet()) {
                    String id = entry.getValue();
                    checks.require(frozen(db, id), "Owner chain must yield a model and freeze for " + entry.getKey() + ": "
                            + taskStatus(db, id) + " / " + outerStatus + " / " + store.getState("r344_development_admission", ""));
                    models.put(entry.getKey().name(), modelReceipt(db, id, checks));
                    String first = store.getState(FIRST_CLAIM_KEY + id, "");
                    checks.require(!first.isEmpty(), "Read the first committed production claim for " + id);
                    org.json.JSONObject claim = new org.json.JSONObject(first);
                    checks.equal(id, claim.getString("task"), "Reopen the exact task in the original claim");
                    checks.equal("CLAIMED", claim.getString("result"), "A budget refusal is never a claim");
                    checks.equal(1L, claim.getLong("fence"), "Keep the first committed generation");
                    checks.equal(com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26, claim.getString("sourceCommit"), "Claim by this build");
                    observedClaims.put(id, claim);
                }
                checks.require(count(db, "SELECT steps FROM r26_task WHERE task_id='modern-research-continuity'") > 0,
                        "The normal RuntimeCoordinator advanced the owned continuity lane");
                checks.require(count(db, "SELECT count(*) FROM " + ResearchTaskQueueR967.TABLE
                        + " WHERE kind='MAINTENANCE' AND candidate_id='lane:13' AND attempt_count>0") > 0,
                        "The original lane 13 has a durable claim");
                checks.equal(tasks.size(), observedClaims.size(), "Read the real source and exact original task claims");
                requireNoRealAuthority(db, checks);
                checks.record("ownerResourceWindow", Map.of("entry", "RuntimeCoordinatorR26",
                        "durationMs", SystemClock.elapsedRealtime() - sessionStart,
                        "competingPoolReleasedAtMs", competitionReleasedAt, "pressureAtRelease", pressureAtRelease,
                        "runtimeRemainedActive", runtime.isRunning()));
                checks.record("trainOwner", Map.of("models", models, "claims", observedClaims,
                        "cursorObservations", cursorObservations, "lane13", outerStatus,
                        "runtimeTask", "modern-research-continuity", "shortSliceRetainedSubslot", true,
                        "admissionChain", List.of(runtimeAdmission, laneAdmission, directorAdmission),
                        "real", 0, "certificate", 0, "rollingEvents", count(db, "SELECT count(*) FROM " + RollingLearnerR343.EVENT)));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                        RuntimeObservationScopeR341.databaseIdentity(db), "Original runtime and freeze owners on isolated history");
            } finally {
                enabled.setUserEnabled(false);
                if (runtime != null) runtime.closeAndReleaseStore();
                else store.close();
            }
        };
    }

    @Test public void changingInputProtocolOrFenceCannotPublishTraining() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            try {
                prepareHistory(store, checks);
                String task = register(store, Family.FREQUENCY);
                SQLiteDatabase db = store.readable();
                String queue = ResearchTaskQueueR967.TABLE;
                String candidate = text(db, "SELECT candidate_id FROM " + queue + " WHERE task_id=?", task);
                String protocol = text(db, "SELECT stream_seq FROM " + queue + " WHERE task_id=?", task);
                String input = text(db, "SELECT input_hash FROM " + queue + " WHERE task_id=?", task);
                String target = text(db, "SELECT target_issue FROM " + queue + " WHERE task_id=?", task);
                String action = text(db, "SELECT authority_ref FROM " + queue + " WHERE task_id=?", task);
                ResearchTaskQueueR967.Lease stale = claimOriginal(store, candidate);
                checks.equal(task, stale.id, "Hold the exact original lease");
                R344B05CheckpointNativeTest.drainWriter(store);
                checks.require(store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_STALE_LEASE_TEST_RELEASE",
                        tx -> ResearchTaskQueueR967.yield(tx, stale, stale.cursor, "B06_TEST_RECLAIM", 0)),
                        "The real queue durably releases the original lease");
                ResearchTaskQueueR967.Lease current = claimOriginal(store, candidate);
                checks.require(current.generation > stale.generation, "The original task was reclaimed at a new fence");
                RuntimeException rejected = assertThrows(RuntimeException.class,
                        () -> store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_STALE_TRAIN_COMPLETION", tx -> {
                            ResearchTaskQueueR967.complete(tx, stale, hash("untrusted stale task output"));
                            return true;
                        }));
                checks.require(causeContains(rejected, "R967_STALE_TASK_LEASE"), "The real completion method refuses the stale lease");
                com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31 queueWait =
                        new com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31("RESOURCE_QUEUE",
                                "CP12_TRAIN_FEATURE_PAGE", "ADMISSION",
                                com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome.ROLLED_BACK,
                                new IllegalStateException("R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN"));
                DevelopmentProductionCP12.Wait staleRetry = assertThrows(DevelopmentProductionCP12.Wait.class,
                        () -> ResearchTrainingHookRegistryR952.retryInfrastructureCP12(store, stale, queueWait));
                checks.equal("TRAIN_INFRASTRUCTURE_RECEIPT_LEASE_CHANGED", staleRetry.reason,
                        "A retry on the old fence cannot claim a recorded infrastructure wait");
                checks.equal("RUNNING", text(db, "SELECT status FROM " + queue + " WHERE task_id=?", task),
                        "The current original task is still owned");
                R344B05CheckpointNativeTest.drainWriter(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_REFUSAL_FIXTURE", tx -> {
                    if (!ResearchTaskQueueR967.yield(tx, current, current.cursor, "B06_TEST_ISOLATE", 60_000L))
                        throw new IllegalStateException("Current task must be preserved");
                    ResearchTaskQueueR967.enqueue(tx, "TRAIN_CANDIDATE", candidate, target, hash(protocol + "changed"),
                            input, action);
                    ResearchTaskQueueR967.enqueue(tx, ResearchTaskQueueR967.POST_TRAIN, "B06-legacy-post",
                            target, protocol, input, action);
                    return true;
                });
                ResearchTaskQueueR967.Lease wrongProtocol = claimOriginal(store, candidate);
                checks.require(!wrongProtocol.sequence.equals(protocol), "Exercise the altered protocol in the real prepare entry");
                RuntimeException protocolRefusal = assertThrows(RuntimeException.class, () ->
                        DevelopmentProductionCP12.prepareBatch(store, wrongProtocol, System.nanoTime() + 1_500_000_000L));
                checks.require(causeContains(protocolRefusal, "TRAIN_PROTOCOL_CAS"), "Changed original protocol stops before numerical state");
                R344B05CheckpointNativeTest.drainWriter(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_INPUT_REFUSAL_FIXTURE", tx -> {
                    ResearchTaskQueueR967.yield(tx, wrongProtocol, wrongProtocol.cursor, "B06_TEST_ISOLATE", 60_000L);
                    ResearchTaskQueueR967.enqueue(tx, "TRAIN_CANDIDATE", "B06-mismatched-input", target,
                            protocol, hash(input + "changed"), action);
                    return true;
                });
                ResearchTaskQueueR967.Lease wrongInput = claimOriginal(store, "B06-mismatched-input");
                checks.require(!wrongInput.inputHash.equals(input), "Exercise the changed input through the real prepare entry");
                RuntimeException inputRefusal = assertThrows(RuntimeException.class, () ->
                        DevelopmentProductionCP12.prepareBatch(store, wrongInput, System.nanoTime() + 1_500_000_000L));
                checks.require(causeContains(inputRefusal, "TRAIN_PROTOCOL_CAS"), "Changed original input stops before numerical state");
                checks.equal(0L, count(db, "SELECT count(*) FROM r952_artifact"), "No artifacts from stale fence or altered inputs");
                checks.equal(0L, count(db, "SELECT count(*) FROM research_development_receipt_v2"), "No development receipts");
                checks.equal(0L, count(db, "SELECT count(*) FROM research_task_checkpoint_v2"), "No numerical progress was counted");
                checks.equal("PENDING", text(db, "SELECT status FROM " + queue + " WHERE candidate_id='B06-legacy-post'"),
                        "Old POST work cannot count as an original modern TRAIN");
                requireNoAuthority(db, checks);
                checks.record("lineageRefusal", Map.of("task", task, "staleFence", stale.generation, "currentFence", current.generation,
                        "staleReason", "R967_STALE_TASK_LEASE", "retryRefusal", staleRetry.reason, "protocolReason", protocolRefusal.getMessage(),
                        "inputReason", inputRefusal.getMessage(), "postStatus", "PENDING", "artifacts", 0, "receipts", 0));
                scope(checks, store, "Original queue and training refusal with independent engineering inputs");
            } finally { store.close(); }
        });
    }

    private static ResearchTaskQueueR967.Lease claimOriginal(DbStore store, String candidate) {
        R344B05CheckpointNativeTest.drainWriter(store);
        ResearchTaskQueueR967.Lease lease = store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_EXACT_CLAIM_TEST",
                tx -> ResearchTaskQueueR967.claimFor(tx, "TRAIN_CANDIDATE", candidate, System.currentTimeMillis()));
        assertNotNull("Claim the intended original task", lease);
        return lease;
    }

    private static boolean causeContains(Throwable error, String code) {
        for (int depth = 0; error != null && depth < 16; depth++, error = error.getCause()) {
            if (error.getMessage() != null && error.getMessage().contains(code)) return true;
        }
        return false;
    }

    @Test public void expertTrainsFromExactFrozenTeacherContexts() throws Exception {
        Field173NativeEvidence.run(expertR24());
    }

    static Field173NativeEvidence.CheckedCase expertR24() {
        return (app, checks) -> {
            Map<String, Object> captured;
            DbStore store = R343TrainingNativeTest.open(app);
            try {
                SQLiteDatabase db = store.readable();
                List<Models.Draw> chronological = history(1500);
                int initial = 1050;
                checks.equal(initial, R344B05CheckpointNativeTest.saveHistory(store, chronological.subList(0, initial)),
                        "Original chronological fixture before teacher freeze");
                for (int page = 0; page < 3; page++) {
                    R344B05CheckpointNativeTest.drainWriter(store);
                    SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store, 500);
                }
                importCatalog(store, checks);
                String frequency = register(store, Family.FREQUENCY);
                finishOwnedTraining(store, frequency);
                String omission = register(store, Family.OMISSION);
                finishOwnedTraining(store, omission);
                Map<String, Object> first = modelReceipt(db, frequency, checks);
                Map<String, Object> second = modelReceipt(db, omission, checks);
                FrozenCandidateAdapterR958.Frozen[] teachers = {
                        FrozenCandidateAdapterR958.load(db, (String) first.get("freeze")),
                        FrozenCandidateAdapterR958.load(db, (String) second.get("freeze"))
                };
                checks.require(teachers[0] != null && teachers[1] != null && !teachers[0].structure.equals(teachers[1].structure),
                        "Two distinct native teacher checkpoints, models, receipts and freezes reopen");
                // Prospective context preparation is executed before a target is inserted.
                // Virtual timestamps and resulting authority rows belong only to this isolated test.
                long virtual = System.currentTimeMillis() + 900_000L;
                for (int index = initial; index < chronological.size(); index++) {
                    Models.Draw draw = chronological.get(index);
                    draw.openTime = virtual + (index - initial) * 60_000L;
                    draw.fetchTime = draw.openTime + 100L;
                    PITSnapshotContractR952 pit = PITSnapshotContractR952.capture(store, draw.issue, 100);
                    List<ContextRow> contexts = new ArrayList<>(2);
                    for (FrozenCandidateAdapterR958.Frozen teacher : teachers) {
                        try (FrozenGraphContextCP4 context = FrozenCandidateAdapterR958.prepareContextCP8(
                                db, teacher, pit, System.currentTimeMillis())) {
                            String json = context.canonicalJson();
                            ExpertRef ref = new ExpertRef(teacher.structure, teacher.modelHash,
                                    teacher.ast.graphSpec.manifest.hash, teacher.ast.position);
                            double[] probability = HistoricalTrainingReceiptCP12.replayOwnTeacherCP12(teacher.ast, teacher.model,
                                    StrictCanonicalJson.readContextObject(json), context.contextHash, ref, draw.issue, draw.openTime).probabilities();
                            List<Integer> digits = new ArrayList<>();
                            for (int digit = 1; digit <= probability.length; digit++) digits.add(digit);
                            digits.sort((a, b) -> {
                                int byScore = Double.compare(probability[b - 1], probability[a - 1]);
                                return byScore == 0 ? Integer.compare(a, b) : byScore;
                            });
                            int[] top = digits.subList(0, 3).stream().mapToInt(Integer::intValue).sorted().toArray();
                            double score = probability[top[0] - 1] + probability[top[1] - 1] + probability[top[2] - 1];
                            contexts.add(new ContextRow(teacher.id, teacher.ast.position, context.contextHash, json, context.frozenAt, top, score));
                        }
                    }
                    checks.require(store.getDrawByIssue(draw.issue) == null, "No target label was read during teacher context preparation");
                    R344B05CheckpointNativeTest.drainWriter(store);
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_EXPERT_TEST_PREDRAW", tx -> {
                        for (ContextRow row : contexts) {
                            String record = hash("B06_ENGINEERING_CONTEXT|" + draw.issue + '|' + row.candidate + '|' + row.hash);
                            tx.execSQL("INSERT INTO " + FrozenCandidateAdapterR958.PREDRAW
                                    + "(target_issue,candidate_id,record_hash,input_hash,position,n1,n2,n3,score,captured_at,frozen_context,context_hash)"
                                    + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?)", new Object[]{draw.issue,row.candidate,record,pit.snapshotHash,
                                    row.position,row.top[0],row.top[1],row.top[2],row.score,row.at,row.json,row.hash});
                        }
                        return true;
                    });
                    checks.equal(1, store.saveDraws(List.of(draw)), "Store the synthetic actual only after both teacher contexts");
                    String drawHash = com.ethk3.novaonepro.DrawHashR36.sha256V2(draw);
                    R344B05CheckpointNativeTest.drainWriter(store);
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_EXPERT_TEST_AUTHORITATIVE_HISTORY", tx -> {
                        // Isolated settled-history fixture, with the actual row from the history owner.
                        // Its role is bound development only. No certificate or natural label is seeded.
                        tx.execSQL("UPDATE " + DbHelper.TABLE_R36_SETTLEMENT_TASK
                                + " SET status='COMPLETED',completed_at=?,updated_at=?,eligibility='ELIGIBLE_PREDRAW',"
                                + " settlement_hash=?,terminal_code='B06_ENGINEERING_BOUND_HISTORY' WHERE target_issue=? AND draw_hash=?",
                                new Object[]{draw.fetchTime, draw.fetchTime,
                                        hash("B06_ENGINEERING_BOUND_HISTORY|" + drawHash), draw.issue, drawHash});
                        assertEquals(1L, count(tx, "SELECT changes()"));
                        return true;
                    });
                }
                String task = "";
                long end = SystemClock.elapsedRealtime() + 180_000L;
                for (int attempt = 0; !task.matches("[a-f0-9]{64}") && attempt < 455 && SystemClock.elapsedRealtime() < end; attempt++) {
                    try {
                        chooseFamily(store, Family.EXPERT);
                        task = ModernFamilyFactoryCP12.maintain(store, System.nanoTime() + 6_000_000_000L);
                    } catch (DevelopmentProductionCP12.Wait page) {
                        if (!"PREPARING_TRAINING_INPUT".equals(page.reason)) throw page;
                    }
                }
                checks.require(task.matches("[a-f0-9]{64}"), "The original bound registration must emit one Expert TRAIN");
                long started = SystemClock.elapsedRealtime();
                finishOwnedTraining(store, task);
                long elapsed = SystemClock.elapsedRealtime() - started;
                Map<String, Object> model = modelReceipt(db, task, checks);
                captured = model;
                String trained = text(db, "SELECT model_payload FROM r952_artifact WHERE artifact_hash=?", (String) model.get("artifact"));
                List<ExpertRef> refs = Model.parse(trained).modern().experts;
                checks.equal(2, refs.size(), "Both original frozen teachers enter the trained model");
                Map<String, String> installed = new LinkedHashMap<>();
                for (ExpertRef ref : refs) installed.put(ref.freezeHash, ref.modelHash);
                checks.equal(Map.of(teachers[0].structure, teachers[0].modelHash, teachers[1].structure, teachers[1].modelHash),
                        installed, "The expert model binds the exact two source model hashes");
                checks.equal(900L, count(db, "SELECT count(*) FROM " + FrozenCandidateAdapterR958.PREDRAW),
                        "Read the two independently evaluated contexts for each virtual target");
                checks.require(count(db, "SELECT count(*) FROM research_training_protocol_attachment_cp12 WHERE protocol_hash=?",
                        (String) model.get("protocol")) > 0, "The real protocol persisted its original bound receipt attachments");
                requireNoRealAuthority(db, checks);
                checks.record("expertTraining", Map.of("model", model, "elapsedMs", elapsed, "teacherModels", installed, "contexts", 900,
                        "rollingEvents", count(db, "SELECT count(*) FROM " + RollingLearnerR343.EVENT),
                        "qualityScope", "ISOLATED_BOUND_DEVELOPMENT"));
                scope(checks, store, "Original expert training and freeze on isolated virtual chronological receipts");
            } finally { store.close(); }
            DbStore reopened = R343TrainingNativeTest.open(app);
            try {
                SQLiteDatabase db = reopened.readable();
                String id = (String) captured.get("task");
                checks.equal(captured, modelReceipt(db, id, checks),
                        "The closed task, payload, protocol, validation and evaluation freeze all reopen unchanged");
                checks.equal(900L, count(db, "SELECT count(*) FROM " + FrozenCandidateAdapterR958.PREDRAW),
                        "Reopen both contexts for every target");
                requireNoRealAuthority(db, checks);
                checks.record("expertReopened", id);
            } finally { reopened.close(); }
        };
    }

    private static final class ContextRow {
        final String candidate, hash, json;
        final int position;
        final long at;
        final int[] top;
        final double score;

        ContextRow(String candidate, int position, String hash, String json, long at, int[] top, double score) {
            this.candidate = candidate;
            this.position = position;
            this.hash = hash;
            this.json = json;
            this.at = at;
            this.top = top;
            this.score = score;
        }
    }

    private static final String ORIGINAL_RULE_TASK = "678d059b7207c6f2ec712c0cdd906dbc201357a61632236b8019af0c67ce740f";
    private static final String ORIGINAL_RULE_INPUT = "129c749b58ccfe9884070607d83b7ec51e2f742481495c0d24d2050c7b012f01";

    @Test public void stageExactRuleArchiveChunk() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            android.os.Bundle args = androidx.test.platform.app.InstrumentationRegistry.getArguments();
            int index = Integer.parseInt(args.getString("b06ChunkIndex"));
            int total = Integer.parseInt(args.getString("b06ChunkCount"));
            byte[] data = android.util.Base64.decode(args.getString("b06Chunk"), android.util.Base64.URL_SAFE);
            checks.require(total > 0 && total <= 12 && index >= 0 && index < total && data.length <= 18000,
                    "Bound archived transfer within the test scope");
            java.io.File path = new java.io.File(app.getFilesDir(), "r344-b06-archive-" + index);
            checks.require(path.createNewFile(), "Each archived chunk is immutable for this test");
            try (java.io.FileOutputStream writer = new java.io.FileOutputStream(path)) {
                writer.write(data);
                writer.getFD().sync();
            }
            if (index == total - 1) {
                java.io.File count = new java.io.File(app.getFilesDir(), "r344-b06-archive-count");
                java.nio.file.Files.write(count.toPath(), Integer.toString(total).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            }
            byte[] reopened = java.nio.file.Files.readAllBytes(path.toPath());
            checks.require(Arrays.equals(data, reopened), "Read back the exact staged chunk");
            checks.record("archiveChunk", Map.of("count", total, "index", index,
                    "bytes", reopened.length, "sha256", hashBytes(reopened)));
            checks.noDatabase("ENGINEERING_SYNTHETIC", "Transfer only within the isolated signed test scope");
        });
    }

    private static final String FIRST_CLAIM_KEY = "b06_test_first_claim_";

    private static void observeProductionClaims(DbStore store, Field173NativeEvidence.Checks checks) throws Exception {
        R344B05CheckpointNativeTest.drainWriter(store);
        SQLiteDatabase db = store.readable();
        SchemaDomainCoordinatorR926.Contract critical = SchemaDomainCoordinatorR926.criticalContract();
        String before = SchemaDomainCoordinatorR926.fingerprint(db, critical);
        // Capture the original claim in its own transaction. The disposable writer's
        // TEMP trigger is invisible to the main schema fingerprint and to other handles.
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_OBSERVE_TRAIN_CLAIM", tx -> {
            long revision = count(tx, "PRAGMA main.schema_version");
            // Cold Android builds may have no SQLite JSON1 extension. An
            // unresolved function in this TEMP trigger would abort even
            // unrelated app_state inserts during SQL preparation. Use the
            // canonical task field only as an indexed lookup. The running
            // queue row supplies the key, the original bytes are retained.
            String marker = "'\"task\":\"'";
            String start = "(instr(NEW.state_value," + marker + ")+length(" + marker + "))";
            String key = "'" + FIRST_CLAIM_KEY + "' || q.task_id";
            tx.execSQL("CREATE TEMP TRIGGER b06_test_claim_observer AFTER INSERT ON main.app_state"
                    + " WHEN NEW.state_key='r344_development_claim' BEGIN"
                    + " INSERT INTO app_state(state_key,state_value,updated_at)"
                    + " SELECT " + key + ",NEW.state_value,NEW.updated_at FROM " + ResearchTaskQueueR967.TABLE + " q"
                    + " WHERE q.task_id=substr(NEW.state_value," + start + ",64)"
                    + " AND instr(NEW.state_value," + marker + ")>0 AND substr(NEW.state_value," + start + "+64,1)='\"'"
                    + " AND q.kind='TRAIN_CANDIDATE' AND q.status='RUNNING'"
                    + " AND NOT EXISTS(SELECT 1 FROM app_state WHERE state_key=(" + key + ")); END");
            assertEquals(revision, count(tx, "PRAGMA main.schema_version"));
            return true;
        });
        String after = SchemaDomainCoordinatorR926.fingerprint(db, critical);
        checks.equal(before, after, "The claim observer preserves the production critical schema fingerprint");
        checks.record("claimObserverSchema", Map.of("before", before, "after", after));
    }

    /** Use the dedicated migration writer and reopen its committed evidence before timing TRAIN. */
    private static void awaitOwnerSchema(DbStore store, Field173NativeEvidence.Checks checks) throws Exception {
        long started = SystemClock.elapsedRealtime();
        // Cold legacy DDL can itself produce writer-hold faults. Its Health consumer needs
        // the same fault/receipt schema that the normal R26 runtime-base owner installs.
        DatabaseCoordinator writer = store.coordinatorForResearchR952();
        writer.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION, "R344_B06_RUNTIME_BASE_PREPARATION"), tx -> {
            RuntimeSchemaR26.ensure(tx);
            SchemaR27.ensure(tx);
            return 0;
        });
        DatabaseCoordinator.requireSchemaObjectsR31(store.readable(), "R344_B06_HEALTH_DEPENDENCIES",
                new String[][] {{"r31_runtime_fault", "event_id,operation,phase,category,stack_hash"},
                        {"r31_commit_receipt", "commit_key,payload_hash,operation,committed_at"}},
                new String[0][]);
        long nextSample = started;
        while (!writer.isLegacyRuntimeSchemaReady()) {
            long now = SystemClock.elapsedRealtime();
            if (now >= nextSample) {
                emitOwnerSignal("r344B06SchemaPreparation", new org.json.JSONObject()
                        .put("elapsedMs", now - started)
                        .put("state", store.coordinatorForResearchR952().startupSchemaSummary()));
                nextSample = now + 30_000L;
            }
            if (now - started >= 1_500_000L) {
                throw new AssertionError("Legacy migration did not complete: "
                        + store.coordinatorForResearchR952().startupSchemaSummary());
            }
            store.requestLegacySchemaMigrationR31();
            if (WriterHoldFaultsR31.deferResearch()) WriterHoldFaultsR31.drainControlSliceR32(store);
            SystemClock.sleep(1000L);
        }
        SQLiteDatabase db = store.readable();
        SchemaDomainCoordinatorR926.Contract legacy = SchemaDomainCoordinatorR926.legacyContract();
        LegacySchemaCoordinatorR926.requireMainChainClosedLoopReadyR31(db);
        checks.require(SchemaDomainCoordinatorR926.matches(db, legacy), "Reopen the complete legacy domain");
        String status = text(db, "SELECT status FROM " + SchemaDomainCoordinatorR926.TABLE_JOURNAL
                + " WHERE domain=? AND revision=? AND step_id=?", legacy.domain, String.valueOf(legacy.revision),
                LegacySchemaCoordinatorR926.MAIN_CHAIN_STEP_R31);
        checks.equal("COMPLETED", status, "Dedicated migration owner committed the main-chain journal");
        Map<String, Object> record = Map.of("domain", legacy.domain, "revision", legacy.revision,
                "step", LegacySchemaCoordinatorR926.MAIN_CHAIN_STEP_R31, "status", status,
                "schemaHash", SchemaDomainCoordinatorR926.fingerprint(db, legacy),
                "elapsedMs", SystemClock.elapsedRealtime() - started,
                "faultRows", count(db, "SELECT count(*) FROM r31_runtime_fault"),
                "writerReceiptRows", count(db, "SELECT count(*) FROM r31_commit_receipt"));
        checks.record("legacySchemaPreparation", record);
        emitOwnerSignal("r344B06SchemaCommitted", new org.json.JSONObject(record));
    }

    private static void reportOwnerState(DbStore store, RuntimeCoordinatorR26 runtime,
                                         Map<Family, String> tasks) throws Exception {
        SQLiteDatabase db = store.readable();
        org.json.JSONObject snapshot = new org.json.JSONObject();
        RuntimeCoordinatorR26.RuntimeHealthSnapshot health = runtime.healthSnapshotR31();
        snapshot.put("schemaStatus", store.coordinatorForResearchR952().startupSchemaSummary());
        snapshot.put("writer", new org.json.JSONObject(WriterHoldFaultsR31.snapshot()));
        snapshot.put("runtimeProcess", health.processLiveness);
        snapshot.put("runtimeHealth", health.researchHealth);
        snapshot.put("runtimeReason", health.reason);
        for (String key : List.of("r344_runtime_training_admission", "r344_lane13_training_admission",
                "r344_director_train_admission", "r344_development_admission", "r912_research_continuity_status")) {
            snapshot.put(key, store.getState(key, ""));
        }
        if (count(db, "SELECT count(*) FROM sqlite_master WHERE type='table' AND name='r26_task'") > 0) {
            try (Cursor row = db.rawQuery("SELECT task_id,status,steps,coalesce(blocked_reason,'') FROM r26_task"
                    + " WHERE task_id IN ('schema','schema-base','modern-research-continuity')", null)) {
                while (row.moveToNext()) {
                    snapshot.put(row.getString(0), row.getString(1) + "|" + row.getLong(2) + "|" + row.getString(3));
                }
            }
        }
        for (Map.Entry<Family, String> task : tasks.entrySet()) {
            snapshot.put(task.getKey().name(), taskStatus(db, task.getValue()));
        }
        emitOwnerSignal("r344B06OwnerState", snapshot);
    }

    private static void emitOwnerSignal(String name, org.json.JSONObject snapshot) {
        android.os.Bundle signal = new android.os.Bundle();
        signal.putString(name, snapshot.toString());
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(63, signal);
    }

    @Test public void originalPendingSuccessorsClaimAndProduceTheirOwnDevelopmentReceipts() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            try {
                org.json.JSONObject archive = reopenRuleArchive(app);
                stageOriginalAnchor(store, archive.getJSONObject("anchor"), checks);
                org.json.JSONArray originals = archive.getJSONArray("originals");
                checks.equal(2, originals.length(), "Both already recovered historical successors are present");
                observeProductionClaims(store, checks);
                SQLiteDatabase db = store.readable();
                Map<String, Object> outcomes = new LinkedHashMap<>();
                for (int index = 0; index < originals.length(); index++) {
                    org.json.JSONObject fixture = originals.getJSONObject(index);
                    stageOriginalRows(app, store, fixture, checks);
                    org.json.JSONObject previous = fixture.getJSONObject("task");
                    org.json.JSONObject expected = fixture.getJSONObject("successor");
                    org.json.JSONObject archivedReceipt = fixture.getJSONObject("recovery");
                    String successor = expected.getString("task_id");
                    String source = previous.getString("task_id");
                    String inputHash = expected.getString("input_hash");
                    String before = taskStatus(db, source);
                    String oldCursor = taskCursor(db, source);
                    byte[] bytes = android.util.Base64.decode(fixture.getString("file"), android.util.Base64.DEFAULT);
                    checks.equal(inputHash, hashBytes(bytes), "Read the exact archived input bytes");
                    try (TrainingCasCP12.LockedFile publication = TrainingCasCP12.publish(store.researchInputRootCP11(),
                            TrainingCasCP12.INPUT_SUFFIX, inputHash, bytes.length, stream -> {
                                stream.write(bytes);
                                return hashBytes(bytes);
                            })) {
                        checks.equal(inputHash, publication.hash, "Commit the original input to the same content-addressed path");
                    }
                    checks.equal("PENDING|0", text(db, "SELECT status||'|'||attempt_count FROM "
                            + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", successor), "Original pending state still unclaimed");
                    String recovery = text(db, "SELECT receipt_json FROM " + TrainingRecoveryR343.TABLE + " WHERE successor_task_id=?", successor);
                    checks.equal(archivedReceipt.getString("receipt_hash"), hash(recovery), "Read the same immutable recovery receipt");
                    store.setState("cp11_training_subslot", "1");
                    checks.require(!ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store, System.nanoTime() + 160_000_000L),
                            "An undersized slice cannot take the existing pending successor");
                    checks.equal("PENDING|0", text(db, "SELECT status||'|'||attempt_count FROM "
                            + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", successor), "The next legal opportunity remains available");
                    finishOwnedTraining(store, successor);
                    String captured = store.getState(FIRST_CLAIM_KEY + successor, "");
                    checks.require(!captured.isEmpty(), "Read the first committed claim from the original writer");
                    org.json.JSONObject first = new org.json.JSONObject(captured);
                    checks.equal(1L, first.getLong("fence"), "First actual claim advances from generation zero");
                    checks.equal(successor, first.getString("task"), "The original successor is claimed");
                    checks.require(first.getLong("budgetBeforeMs") > first.getLong("budgetAfterMs")
                                    || first.getLong("budgetBeforeMs") >= 250L, "The successful first claim had real runnable budget");
                    checks.equal(before, taskStatus(db, source), "Original failed task and cursor survive its own successor training");
                    outcomes.put(successor, Map.of("model", modelReceipt(db, successor, checks), "firstClaim", first,
                            "recoveryReceipt", hash(recovery), "oldCursor", oldCursor));
                }
                requireNoAuthority(db, checks);
                checks.equal(2L, count(db, "SELECT count(*) FROM " + TrainingRecoveryR343.TABLE), "Replaying training creates no extra recovery receipt");
                checks.record("originalPendingSuccessors", outcomes);
                checks.databaseWithoutTarget("ARCHIVED_INPUT_REPLAY", RuntimeObservationScopeR341.databaseIdentity(db),
                        "Two original pending successor queues and original recovery receipts replay in an isolated SQLite database");
            } finally { store.close(); }
        });
    }

    @Test public void originalRuleRejectsMissingAndCorruptBytesThenTrainsOneExactSuccessor() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            try {
                org.json.JSONObject original = reopenRuleArchive(app);
                byte[] input = android.util.Base64.decode(original.getString("file"), android.util.Base64.DEFAULT);
                checks.equal(105547, input.length, "Original RULE file has the observed byte count");
                checks.equal(ORIGINAL_RULE_INPUT, hashBytes(input), "Original RULE file reopens byte-for-byte");
                org.json.JSONObject task = original.getJSONObject("task");
                checks.equal(ORIGINAL_RULE_TASK, task.getString("task_id"), "Fifth historical task identity");
                stageOriginalAnchor(store, original.getJSONObject("anchor"), checks);
                stageOriginalRows(app, store, original, checks);
                SQLiteDatabase db = store.readable();
                String before = taskStatus(db, ORIGINAL_RULE_TASK);
                String sourceCursor = taskCursor(db, ORIGINAL_RULE_TASK);
                long oldGeneration = taskGeneration(db, ORIGINAL_RULE_TASK);
                String hold = "r343_recovery_hold_" + ORIGINAL_RULE_TASK;
                Map<String, Object> rejected = new LinkedHashMap<>();
                checks.require(!recoverOnce(store), "Missing original SCDEV holds the audited task");
                rejected.put("missing", store.getState(hold, ""));
                checks.require(rejected.get("missing").toString().endsWith("TRAIN_CAS_MISSING"), "The original CAS reports missing input");
                requireHeldOriginal(db, before, checks);

                java.io.File path = new java.io.File(store.researchInputRootCP11(), ORIGINAL_RULE_INPUT + TrainingCasCP12.INPUT_SUFFIX);
                byte[] altered = input.clone();
                altered[4096] ^= 1;
                java.nio.file.Files.write(path.toPath(), altered);
                awaitRecoveryRetry(store, hold);
                checks.require(!recoverOnce(store), "Hash mismatch holds the exact audited task");
                rejected.put("corrupt", store.getState(hold, ""));
                checks.require(rejected.get("corrupt").toString().endsWith("TRAIN_CAS_HASH"), "The original CAS reports the wrong file hash");
                requireHeldOriginal(db, before, checks);

                checks.require(path.delete(), "Remove only the deliberately corrupted test file");
                try (TrainingCasCP12.LockedFile published = TrainingCasCP12.publish(store.researchInputRootCP11(),
                        TrainingCasCP12.INPUT_SUFFIX, ORIGINAL_RULE_INPUT, input.length, stream -> {
                            stream.write(input);
                            return hashBytes(input);
                        })) {
                    checks.equal(ORIGINAL_RULE_INPUT, published.hash, "Original CAS verified the recovered bytes");
                }
                awaitRecoveryRetry(store, hold);
                checks.require(recoverOnce(store), "The real owner admits the exact historical task with its original bytes");
                String successor = text(db, "SELECT successor_task_id FROM " + TrainingRecoveryR343.TABLE + " WHERE failed_task_id=?",
                        ORIGINAL_RULE_TASK);
                checks.equal("PENDING|0", text(db, "SELECT status||'|'||attempt_count FROM " + ResearchTaskQueueR967.TABLE
                        + " WHERE task_id=?", successor), "The recovery transaction creates one pending successor");
                checks.require(!recoverOnce(store), "Repeating recovery does not create a second successor");
                checks.equal(1L, count(db, "SELECT count(*) FROM " + TrainingRecoveryR343.TABLE), "One immutable recovery receipt");
                String recoveryJson = text(db, "SELECT receipt_json FROM " + TrainingRecoveryR343.TABLE + " WHERE failed_task_id=?", ORIGINAL_RULE_TASK);
                String recoveryHash = text(db, "SELECT receipt_hash FROM " + TrainingRecoveryR343.TABLE + " WHERE failed_task_id=?", ORIGINAL_RULE_TASK);
                org.json.JSONObject receipt = new org.json.JSONObject(recoveryJson);
                checks.equal(recoveryHash, hash(recoveryJson), "Recompute the original recovery receipt identity");
                checks.equal(sourceCursor, receipt.getString("oldCursor"), "Recovery binds the original failed cursor");
                checks.equal(0, receipt.getInt("futureCount"), "Recovery creates no future samples");
                checks.equal(0, receipt.getInt("newStrategyCount"), "Recovery adds no strategy");
                checks.require(!receipt.getBoolean("realAuthority"), "Recovery issues no real authority");
                finishOwnedTraining(store, successor);
                checks.record("frozenBoundary", verifyFrozenFeatureBoundary(store, original, input, checks));
                checks.equal(before, taskStatus(db, ORIGINAL_RULE_TASK), "Original terminal task retains the exact old state");
                checks.equal(oldGeneration, taskGeneration(db, ORIGINAL_RULE_TASK), "Original terminal task retains its fence");
                requireNoAuthority(db, checks);
                checks.record("originalRule", Map.ofEntries(Map.entry("task", ORIGINAL_RULE_TASK), Map.entry("input", ORIGINAL_RULE_INPUT),
                        Map.entry("bytes", input.length), Map.entry("oldCursor", sourceCursor), Map.entry("oldGeneration", oldGeneration),
                        Map.entry("successor", successor), Map.entry("recoveryReceipt", recoveryHash),
                        Map.entry("recoveries", 1), Map.entry("historicalDatabaseReplayed", false),
                        Map.entry("outcome", modelReceipt(db, successor, checks)), Map.entry("refused", rejected)));
                checks.databaseWithoutTarget("ARCHIVED_INPUT_REPLAY",
                        RuntimeObservationScopeR341.databaseIdentity(db),
                        "Exact archived task, protocol and CAS input on isolated SQLite; unexported finding is a fixture row");
            } finally { store.close(); }
        });
    }

    private static Map<String, Object> verifyFrozenFeatureBoundary(DbStore store, org.json.JSONObject original,
            byte[] bytes, Field173NativeEvidence.Checks checks) throws Exception {
        org.json.JSONObject protocol = original.getJSONObject("protocol");
        Map<String, Object> settings = StrictCanonicalJson.readContextObject(protocol.getString("protocol_json"));
        CandidateAstR952 ast = CandidateAstR952.parse(original.getJSONObject("candidate").getString("ast"));
        CandidateCompilerR952.Program program = CandidateCompilerR952.compile(ast, ast.graphSpec.manifest,
                DevelopmentProductionCP12.readSpecs(store.readable(), ast));
        String protocolHash = protocol.getString("protocol_hash");
        MemoryBudgetCP4 modelBudget = com.ethk3.novaonepro.RuntimeMemoryGuardR811.algorithmModelBudget();
        MemoryBudgetCP4 computeBudget = com.ethk3.novaonepro.RuntimeMemoryGuardR811.algorithmAtomMatrixBudget();
        DevelopmentInputCP9.Header header = new DevelopmentInputCP9.Header((String) settings.get("header"));
        try (DevelopmentInputCP9.Input input = DevelopmentInputCP9.read(new java.io.ByteArrayInputStream(bytes),
                    bytes.length, ORIGINAL_RULE_INPUT, header, modelBudget)) {
            int index = input.split(program.manifest.requiredHistory).trainFirst;
            String target = input.issue(index);
            String originalFeature;
            double[] scores;
            try (DevelopmentProductionCP12.FeatureAtomHistoryR79 history =
                         new DevelopmentProductionCP12.FeatureAtomHistoryR79(input, ast.position, computeBudget)) {
                Row fixed = DevelopmentProductionCP12.rollingRowR343(store, program, settings,
                        input, index, protocolHash, history).row;
                originalFeature = fixed.inputHash;
                scores = fixed.valuesCopy();
            }
            // Insert only an actual later canonical row from report 220. It is
            // outside the pinned training and validation cutoffs.
            org.json.JSONObject afterwards = original.getJSONObject("laterAnchor");
            Models.Draw later = exactDraw(afterwards, checks);
            checks.require(later.issue.compareTo(input.issue(input.rowCount() - 1)) > 0, "Newer source stays outside the pinned input");
            checks.equal(1, R344B05CheckpointNativeTest.saveHistory(store, List.of(later)), "Commit actual distinct later history");
            String repeatedFeature;
            double[] repeatedScores;
            try (DevelopmentProductionCP12.FeatureAtomHistoryR79 history =
                         new DevelopmentProductionCP12.FeatureAtomHistoryR79(input, ast.position, computeBudget)) {
                Row repeated = DevelopmentProductionCP12.rollingRowR343(store, program, settings,
                        input, index, protocolHash, history).row;
                checks.equal(originalFeature, repeated.inputHash, "An original earlier feature has the same exact hash after later activity");
                repeatedFeature = repeated.inputHash;
                repeatedScores = repeated.valuesCopy();
            }
            checks.require(Arrays.equals(scores, repeatedScores), "The earlier scores are bit-for-bit unchanged");
            checks.equal(ORIGINAL_RULE_INPUT, hashBytes(bytes), "Pinned input bytes remain the same");
            Map<String, TypedAtomMoleculeGraphR930.Value> leaked = new LinkedHashMap<>();
            for (TypedAtomMoleculeGraphR930.NodeSpec node : ast.graphSpec.nodes) {
                if (node.kind == TypedAtomMoleculeGraphR930.NodeKind.ATOM)
                    leaked.put(node.qualifiedId(), new TypedAtomMoleculeGraphR930.Value(new double[]{0.5},
                            new boolean[]{true}, target, input.openTime(index), 0, hash("isolated PIT rejection")));
            }
            IllegalArgumentException rejected = assertThrows(IllegalArgumentException.class, () ->
                    WorldFeatureComputationR974.rawTrainingRowCP11(program, input, index, protocolHash, leaked,
                            List.of(), hash("isolated PIT rejection"), computeBudget));
            checks.equal("TRAIN_RAW_ATOM_NOT_PIT", rejected.getMessage(), "Original predictor rejects feature data from the target itself");
            return Map.of("before", originalFeature, "after", repeatedFeature, "input", ORIGINAL_RULE_INPUT,
                    "target", target, "later", later.issue, "refusal", rejected.getMessage());
        }
    }

    private static Models.Draw exactDraw(org.json.JSONObject anchor, Field173NativeEvidence.Checks checks)
            throws org.json.JSONException {
        Models.Draw draw = new Models.Draw();
        draw.issue = anchor.getString("issue");
        draw.openTime = anchor.getLong("open_time");
        draw.fetchTime = anchor.getLong("fetch_time");
        draw.rawJson = anchor.optString("raw_json");
        draw.sourceLine = anchor.getString("source_line");
        for (int n = 0; n < 10; n++) draw.numbers[n] = anchor.getInt("n" + (n + 1));
        checks.equal(anchor.getString("draw_hash_v2"), com.ethk3.novaonepro.DrawHashR36.sha256V2(draw),
                "The archived record matches its original canonical draw hash");
        return draw;
    }

    private static org.json.JSONObject reopenRuleArchive(android.content.Context app) throws Exception {
        java.io.File directory = app.getFilesDir();
        int total = Integer.parseInt(new String(java.nio.file.Files.readAllBytes(
                new java.io.File(directory, "r344-b06-archive-count").toPath()), java.nio.charset.StandardCharsets.US_ASCII));
        java.io.ByteArrayOutputStream joined = new java.io.ByteArrayOutputStream();
        for (int part = 0; part < total; part++) {
            joined.write(java.nio.file.Files.readAllBytes(new java.io.File(directory, "r344-b06-archive-" + part).toPath()));
        }
        try (java.io.InputStream decoded = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(joined.toByteArray()))) {
            byte[] raw = decoded.readAllBytes();
            assertTrue("Bound decompressed body", raw.length <= 350_000);
            return new org.json.JSONObject(new String(raw, java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private static void stageOriginalAnchor(DbStore store, org.json.JSONObject anchor, Field173NativeEvidence.Checks checks)
            throws Exception {
        Models.Draw draw = exactDraw(anchor, checks);
        checks.equal(1, R344B05CheckpointNativeTest.saveHistory(store, List.of(draw)), "Commit the exact original anchor via the history owner");
        checks.equal(draw.issue, store.getLatestDrawIssue(), "Current original anchor is visible");
        R344B05CheckpointNativeTest.drainWriter(store);
        SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store, 10);
    }

    private static void stageOriginalRows(android.content.Context app, DbStore store, org.json.JSONObject original,
            Field173NativeEvidence.Checks checks) throws Exception {
        org.json.JSONObject candidate = original.getJSONObject("candidate");
        CandidateAstR952 ast = CandidateAstR952.parse(candidate.getString("ast"));
        java.util.Set<String> missing = new java.util.TreeSet<>();
        for (TypedAtomMoleculeGraphR930.NodeSpec node : ast.graphSpec.nodes)
            if (node.kind == TypedAtomMoleculeGraphR930.NodeKind.ATOM) missing.add(node.source);
        int required = missing.size();
        List<AtomSpecCP4> atoms = new ArrayList<>();
        try (java.io.BufferedReader catalog = new java.io.BufferedReader(new java.io.InputStreamReader(
                app.getAssets().open("cp4_atom_registry.jsonl"), java.nio.charset.StandardCharsets.UTF_8))) {
            for (String line; !missing.isEmpty() && (line = catalog.readLine()) != null;) {
                String id = new org.json.JSONObject(line).getString("atomId");
                if (missing.remove(id)) atoms.add(AtomSpecCP4.fromAssetLine(line));
            }
        }
        checks.equal(required, atoms.size(), "Resolve all exact archived atom identities from the pinned app catalog");
        checks.require(missing.isEmpty(), "No inferred atom specification");
        CandidateCompilerR952.compile(ast, ast.graphSpec.manifest, atoms);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_ARCHIVED_RULE_FIXTURE", db -> {
            try {
                org.json.JSONObject task = original.getJSONObject("task");
                org.json.JSONObject action = original.getJSONObject("action");
                insert(db, "r952_candidate", candidate);
                insert(db, "research_training_input_v2", original.getJSONObject("registry"));
                insert(db, "research_training_protocol_v2", original.getJSONObject("protocol"));
                // Report 220 omitted the linked finding row. Only its existing
                // production ERROR-state dependency is staged; this row grants no evidence.
                db.execSQL("INSERT INTO research_finding_v2 VALUES(?,?,?,?,?,'TRAIN_INPUT_INTEGRITY','P1',?,"
                        + "'{}','ARCHIVED_B06_FIXTURE','ORIGINAL_INPUT_HASH',?,?,?)",
                        new Object[]{action.getString("finding_id"), "Binance1-PK10", task.getString("candidate_id"),
                                task.getString("target_issue"), task.getString("target_issue"), action.getString("evidence_hash"),
                                original.has("successor") ? "EVALUATING" : "ERROR", task.getLong("created_at"), task.getLong("updated_at")});
                insert(db, "research_action_v2", action);
                insert(db, ResearchTaskQueueR967.TABLE, task);
                if (!original.isNull("cursor")) insert(db, "research_training_feature_cursor_cp12", original.getJSONObject("cursor"));
                if (original.has("successor")) {
                    insert(db, ResearchTaskQueueR967.TABLE, original.getJSONObject("successor"));
                    insert(db, TrainingRecoveryR343.TABLE, original.getJSONObject("recovery"));
                }
                for (AtomSpecCP4 atom : atoms) {
                    db.execSQL("INSERT OR IGNORE INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?,?,?,?)",
                            new Object[]{atom.atomId, atom.family, atom.version, atom.canonicalSpec, atom.position,
                                    atom.outputType, atom.minimumHistory, atom.specHash, atom.missingPolicy, atom.state});
                }
                return true;
            } catch (org.json.JSONException malformed) {
                throw new IllegalArgumentException("B06_ARCHIVED_ROW_FORMAT", malformed);
            }
        });
    }

    private static void insert(SQLiteDatabase db, String table, org.json.JSONObject original) throws org.json.JSONException {
        android.content.ContentValues values = new android.content.ContentValues();
        for (java.util.Iterator<String> keys = original.keys(); keys.hasNext();) {
            String key = keys.next();
            if (original.isNull(key)) values.putNull(key);
            else values.put(key, original.getString(key));
        }
        db.insertOrThrow(table, null, values);
    }

    private static boolean recoverOnce(DbStore store) {
        R344B05CheckpointNativeTest.drainWriter(store);
        return TrainingRecoveryR343.drainOne(store, System.nanoTime() + 10_000_000_000L);
    }

    private static void awaitRecoveryRetry(DbStore store, String key) {
        String last = store.getState(key, "");
        int separator = last.indexOf('|');
        assertTrue("Read back the historical hold before waiting", separator > 0);
        long ready = Long.parseLong(last.substring(0, separator)) + 60_020L;
        while (System.currentTimeMillis() < ready) SystemClock.sleep(100L);
    }

    private static void requireHeldOriginal(SQLiteDatabase db, String before, Field173NativeEvidence.Checks checks) {
        checks.equal(before, taskStatus(db, ORIGINAL_RULE_TASK), "Refusal preserves original task status and cursor");
        checks.equal(0L, count(db, "SELECT count(*) FROM " + TrainingRecoveryR343.TABLE), "Refusal creates no recovery receipt");
        checks.equal(0L, count(db, "SELECT count(*) FROM r952_artifact"), "Refusal creates no development model");
        requireNoAuthority(db, checks);
    }

    private static String hashBytes(byte[] body) {
        return TrainingCasCP12.hex(TrainingCasCP12.sha().digest(body));
    }

    @Test public void stageAndKillInsideOriginalFeatureTransaction() throws Exception {
        DbStore[] owned = new DbStore[1];
        String[] task = new String[1];
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            owned[0] = store;
            prepareHistory(store, checks);
            String id = register(store, Family.FREQUENCY);
            task[0] = id;
            store.setState("r344_b06_test_task", id);
            checks.equal(0L, featureRows(store.readable(), id), "No feature page before starting the original writer");
            checks.record("beforeDeath", Map.of("task", id, "pid", android.os.Process.myPid(),
                    "durableRows", 0, "cursor", taskCursor(store.readable(), id)));
            scope(checks, store, "Initial feature state before transaction fault injection");
        });
        DbStore store = owned[0];
        SQLiteDatabase writer = store.coordinatorForResearchR952().writable();
        writer.setCustomScalarFunction("r344_b06_kill_before_commit", rowIndex -> {
            long count = Long.parseLong(rowIndex) + 1L;
            if (!writer.inTransaction() || count <= 0L)
                throw new AssertionError("The fault must run inside the actual feature-page insert");
            android.os.Bundle signal = new android.os.Bundle();
            signal.putString("r344B06FeatureTransaction",
                    new org.json.JSONObject(Map.of("task", task[0], "pid", android.os.Process.myPid(),
                            "operation", "CP12_TRAIN_FEATURE_PAGE", "uncommittedRows", count)).toString());
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(63, signal);
            android.os.Process.killProcess(android.os.Process.myPid());
            throw new AssertionError("SIGKILL returned");
        });
        try {
            // This test-only trigger runs within the same production SQLite
            // transaction as the real feature row. Its argument is the actual
            // appended ordinal, and the process dies before the cursor commit.
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_ARM_SQLITE_TEST_FAULT", db -> {
                assertTrue(task[0].matches("[a-f0-9]{64}"));
                db.execSQL("CREATE TRIGGER b06_test_kill_on_feature AFTER INSERT ON research_training_feature_row_cp11"
                        + " WHEN NEW.task_id='" + task[0] + "'"
                        + " BEGIN SELECT r344_b06_kill_before_commit(CAST(NEW.row_index AS TEXT)); END");
                return true;
            });
            stepOwnedTraining(store, task[0]);
            throw new AssertionError("Actual SQLite feature insert fault was not reached");
        } finally {
            store.close();
        }
    }

    @Test public void reopenRollbackCommitAndKillAfterFeaturePage() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            try {
                String id = store.getState("r344_b06_test_task", "");
                SQLiteDatabase db = store.readable();
                checks.equal(0L, featureRows(db, id), "SQLite rolled back the interrupted feature page");
                checks.equal("", taskCursor(db, id), "The durable queue cursor did not advance with a partial page");
                long beforeClaim = taskGeneration(db, id);
                checks.equal(1L, count(db, "SELECT count(*) FROM sqlite_master WHERE type='trigger' AND name='b06_test_kill_on_feature'"),
                        "The previously committed test fault was armed");
                R344B05CheckpointNativeTest.drainWriter(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B06_DISARM_SQLITE_TEST_FAULT", tx -> {
                    tx.execSQL("DROP TRIGGER b06_test_kill_on_feature");
                    return true;
                });
                stepOwnedTraining(store, id);
                long rows = featureRows(db, id);
                String cursor = taskCursor(db, id);
                checks.require(rows > 0 && cursor.startsWith("FEATURES|" + rows + "|"),
                        "The original owner commits the first page and matching queue cursor");
                checks.require(taskGeneration(db, id) > beforeClaim, "A new process uses a newer generation of the original task");
                checks.record("afterCommit", Map.of("task", id, "pid", android.os.Process.myPid(), "rows", rows,
                        "cursor", cursor, "generation", taskGeneration(db, id), "previousGeneration", beforeClaim));
                scope(checks, store, "Feature state reopened after rollback and committed before the second process death");
            } finally { store.close(); }
        });
        android.os.Process.killProcess(android.os.Process.myPid());
        throw new AssertionError("SIGKILL returned");
    }

    @Test public void resumeTheCommittedFeaturePageAndFinishOriginalModel() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            try {
                String id = store.getState("r344_b06_test_task", "");
                SQLiteDatabase db = store.readable();
                long rows = featureRows(db, id);
                String cursor = taskCursor(db, id);
                checks.require(rows > 0 && cursor.startsWith("FEATURES|" + rows + "|"),
                        "The exact committed page and cursor survive process death");
                long generation = taskGeneration(db, id);
                finishOwnedTraining(store, id);
                checks.require(taskGeneration(db, id) > generation, "Training reclaims the original task after the restart");
                checks.require(featureRows(db, id) > rows, "The original prefix was extended");
                requireNoAuthority(db, checks);
                checks.record("finishedAfterDeath", Map.of("pid", android.os.Process.myPid(), "rows", rows,
                        "cursor", cursor, "generation", generation, "result", modelReceipt(db, id, checks)));
                scope(checks, store, "Reopen the original model and development receipt after real process death");
            } finally { store.close(); }
        });
    }

    @Test public void finishTheSameFrozenInputWithoutInterruption() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = R343TrainingNativeTest.open(app);
            try {
                prepareHistory(store, checks);
                String id = register(store, Family.FREQUENCY);
                finishOwnedTraining(store, id);
                requireNoAuthority(store.readable(), checks);
                checks.record("finishedContinuously", modelReceipt(store.readable(), id, checks));
                scope(checks, store, "Independent continuous control on the same deterministic frozen input");
            } finally { store.close(); }
        });
    }

    private static void prepareHistory(DbStore store, Field173NativeEvidence.Checks checks) {
        importCatalog(store, checks);
        List<Models.Draw> rows = history(700);
        checks.equal(rows.size(), R344B05CheckpointNativeTest.saveHistory(store, rows),
                "Original history writer admits the entire chronological fixture");
        for (int page = 0; page < 4; page++) {
            R344B05CheckpointNativeTest.drainWriter(store);
            SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store, 500);
        }
    }

    private static void importCatalog(DbStore store, Field173NativeEvidence.Checks checks) {
        long deadline = System.nanoTime() + 150_000_000_000L;
        while (!AtomCatalogImportCP12.completeCP12(store.readable())) {
            checks.require(System.nanoTime() < deadline, "Pinned atom catalog must finish");
            R344B05CheckpointNativeTest.drainWriter(store);
            AtomCatalogImportCP12.drainOneCP12(store, deadline);
        }
        checks.equal(AtomCatalogPinnedCP12.SHA256, AtomCatalogImportCP12.readCursorCP12(store.readable()).prefixHash,
                "Reopen the completed verified catalog");
    }

    private static void finishOwnedTraining(DbStore store, String id) {
        long until = SystemClock.elapsedRealtime() + 150_000L;
        SQLiteDatabase db = store.readable();
        while (!frozen(db, id) && SystemClock.elapsedRealtime() < until) {
            if (taskStatus(db, id).startsWith("FAILED_TERMINAL")) break;
            stepOwnedTraining(store, id);
            SystemClock.sleep(75L);
        }
        assertTrue("Original training and freeze must complete: " + taskStatus(db, id), frozen(db, id));
    }

    private static void stepOwnedTraining(DbStore store, String id) {
        R344B05CheckpointNativeTest.drainWriter(store);
        String status = taskStatus(store.readable(), id);
        store.setState("cp11_training_subslot", status.startsWith("COMPLETED|") ? "2" : "1");
        ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store, System.nanoTime() + 1_700_000_000L);
    }

    private static long taskGeneration(SQLiteDatabase db, String task) {
        return count(db, "SELECT generation FROM " + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", task);
    }

    private static long featureRows(SQLiteDatabase db, String task) {
        return count(db, "SELECT count(*) FROM research_training_feature_row_cp11 WHERE task_id=?", task);
    }

    private static String taskCursor(SQLiteDatabase db, String task) {
        return text(db, "SELECT cursor FROM " + ResearchTaskQueueR967.TABLE + " WHERE task_id=?", task);
    }

    private static void scope(Field173NativeEvidence.Checks checks, DbStore store, String description) throws Exception {
        checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC", RuntimeObservationScopeR341.databaseIdentity(store.readable()), description);
    }

    private static List<Models.Draw> history(int count) {
        return history(count, 1_795_900_000_000L);
    }

    private static List<Models.Draw> history(int count, long latestOpen) {
        long first = TargetIssueResolver.sequenceOrdinalSU1("202611270001");
        List<Models.Draw> result = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            Models.Draw draw = R343TrainingNativeTest.draw(TargetIssueResolver.fromSequenceOrdinalSU1(first + index), index);
            draw.openTime = latestOpen - 60_000L * (count - index - 1);
            draw.fetchTime = draw.openTime + 100L;
            result.add(draw);
        }
        return result;
    }

    private static void chooseFamily(DbStore store, Family family) {
        R344B05CheckpointNativeTest.drainWriter(store);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("CP12_FAMILY_WHEEL", db -> {
            db.execSQL("UPDATE " + ModernFamilyFactoryCP12.WHEEL + " SET next_family=? WHERE singleton=1",
                    new Object[]{family.ordinal()});
            return 0;
        });
    }

    // A rule turn can return a real 64-digit task as well. Accept only
    // the selected family's registered child. Never delete competing work,
    // change its eligibility or count an unrelated claim in this cohort.
    private static String registerOwnedFamily(DbStore store, Family family) {
        SQLiteDatabase db = store.readable();
        long end = System.nanoTime() + 90_000_000_000L;
        String result = "";
        for (int turn = 0; turn < 12 && System.nanoTime() < end; turn++) {
            chooseFamily(store, family);
            result = ModernFamilyFactoryCP12.maintain(store, Math.min(end, System.nanoTime() + 15_000_000_000L));
            if (result.matches("[a-f0-9]{64}")) {
                if (count(db, "SELECT count(*) FROM " + RuleStreamR24.WORK
                        + " WHERE state='REGISTERED' AND task_id=?", result) == 1L) continue;
                assertEquals(family.name(), text(db, "SELECT b.family FROM " + ModernFamilyFactoryCP12.CREATION
                        + " b JOIN " + ResearchTaskQueueR967.TABLE + " q ON q.candidate_id=b.candidate_id"
                        + " WHERE b.state='REGISTERED' AND q.kind='TRAIN_CANDIDATE' AND q.task_id=?", result));
                return result;
            }
            if (result.startsWith("RULE_") || result.startsWith("FACTOR_")
                    || result.equals("FAMILY_PROPOSAL_READY")) continue;
            if (!result.contains("PREPARING_TRAINING_INPUT") && !result.startsWith("HELD:" + family + ":WAIT_")) break;
            SystemClock.sleep(5100L);
        }
        throw new AssertionError("Factory did not register " + family + ": " + result);
    }

    private static String register(DbStore store, Family family) {
        chooseFamily(store, family);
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
                + "e.candidate_id,e.created_issue,e.trained_until_issue,e.model_hash,c.future_n,c.may_create_real,a.training_kind"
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
            Model model = Model.parse(row.getString(6));
            checks.equal(row.getString(5), model.hash(), "The persisted model reopens");
            checks.equal(receipt.getString("weightsHash"), FrozenCandidateAdapterR958.developmentWeightsHashCP8(model),
                    "Recompute the weight hash from the persisted payload");
            checks.equal(row.getString(9), receipt.getString("validationHash"), "Receipt and validation use the same tape");
            checks.equal(row.getString(5), row.getString(14), "The first freeze uses the trained model");
            checks.require(row.getString(12).compareTo(row.getString(13)) > 0, "Freeze starts after the validation boundary");
            checks.equal(120, receipt.getInt("validationN"), "Use the original 120-row validation tape");
            checks.equal(0, row.getInt(15), "Development is separate from FUTURE");
            checks.equal(0, row.getInt(16), "Development is separate from REAL");
            checks.equal("DEVELOPMENT_AST3", row.getString(17), "This artifact belongs to first development, never the rolling owner");
            Map<String, Object> values = Map.ofEntries(Map.entry("task", task), Map.entry("learner", row.getString(0)),
                    Map.entry("input", row.getString(1)), Map.entry("protocol", row.getString(2)),
                    Map.entry("artifact", row.getString(3)), Map.entry("attempts", row.getInt(4)),
                    Map.entry("model", row.getString(5)), Map.entry("receipt", row.getString(7)),
                    Map.entry("validation", row.getString(9)), Map.entry("freeze", row.getString(11)),
                    Map.entry("freezeTarget", row.getString(12)), Map.entry("trainedUntil", row.getString(13)),
                    Map.entry("weights", receipt.getString("weightsHash")), Map.entry("tape", validation.getString("orderedPredictionHash")),
                    Map.entry("kind", receipt.getString("kind")), Map.entry("optimizerSteps", receipt.getLong("optimizerSteps")),
                    Map.entry("trainRows", receipt.getInt("trainN")), Map.entry("trainingKind", row.getString(17)));
            checks.require(!row.moveToNext(), "One actual model, receipt and freeze per training task");
            return values;
        }
    }

    private static void requireNoRealAuthority(SQLiteDatabase db, Field173NativeEvidence.Checks checks) {
        checks.equal(0L, count(db, "SELECT count(*) FROM " + DbHelper.TABLE_REAL_TRADE_LEDGER), "The real ledger is empty");
        checks.equal(0L, count(db, "SELECT count(*) FROM " + ResearchPlatformStoreR929.TABLE_CERTIFICATE), "No certificates");
    }

    private static void requireNoAuthority(SQLiteDatabase db, Field173NativeEvidence.Checks checks) {
        requireNoRealAuthority(db, checks);
        checks.equal(0L, count(db, "SELECT count(*) FROM " + RollingLearnerR343.EVENT), "No simultaneous rolling events in this fixture");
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
        Family family;
        switch(kind) {
            case FIXED_GRAPH: family=Family.FREQUENCY; break;
            case SOFTMAX_LINEAR: family=Family.LINEAR; break;
            case OVR_LOGISTIC: family=Family.LOGISTIC; break;
            case HISTOGRAM_TREE: family=Family.TREE; break;
            case EXPERT_HEDGE: family=Family.EXPERT; break;
            case MLP_D32_16_10: family=Family.NEURAL; break;
            default: throw new AssertionError(kind);
        }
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
