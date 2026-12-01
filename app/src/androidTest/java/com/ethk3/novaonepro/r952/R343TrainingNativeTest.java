package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.ResearchEvaluationRunR967;
import com.ethk3.novaonepro.ResearchPlatformStoreR929;
import com.ethk3.novaonepro.ResearchSchemaCoordinatorR926;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ResearchWorkBudgetR927;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import com.ethk3.novaonepro.SettlementTaskStoreR36;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public final class R343TrainingNativeTest {
    static final String TARGET = "202611260301";

    @Test
    public void dependencyWaitKeepsOriginalTaskAndCursor() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = open(app);
            try {
                String candidate = "R343-fixture-dependency-wait";
                String inputHash = hash("dependency fixture");
                DatabaseCoordinator owner = store.coordinatorForResearchR952();
                String task = owner.runAtomicWriteOrThrowF01("R343_TEST_SETUP_WAIT", db -> {
                    addCandidate(db, candidate, "NURSERY");
                    String id = ResearchTaskQueueR967.enqueue(
                            db, "TRAIN_CANDIDATE", candidate, TARGET, "fixture-protocol", inputHash, "fixture-action");
                    db.execSQL("UPDATE " + ResearchTaskQueueR967.TABLE + " SET cursor=? WHERE task_id=?",
                            new Object[]{"feature:32", id});
                    return id;
                });
                ResearchTaskQueueR967.Lease lease = owner.runAtomicWriteOrThrowF01("R343_TEST_CLAIM_WAIT", db ->
                        ResearchTaskQueueR967.claimFor(db, "TRAIN_CANDIDATE", candidate, System.currentTimeMillis()));
                checks.require(lease != null, "Original task can be claimed");
                checks.equal(task, lease.id, "Original queue identity");
                checks.equal("feature:32", lease.cursor, "Original cursor");
                RuntimeException injected = rejection("DEPENDENCY", DatabaseCoordinator.CommitOutcome.ROLLED_BACK,
                        new IllegalStateException("R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN"));
                checks.require(ResearchTrainingHookRegistryR952.retryInfrastructureCP12(store, lease, injected),
                        "Original training owner handles typed writer backpressure");
                SQLiteDatabase db = store.readable();
                try (Cursor row = db.rawQuery("SELECT t.status,t.cursor,t.input_hash,t.last_error,t.generation,c.state"
                        + " FROM " + ResearchTaskQueueR967.TABLE + " t JOIN r952_candidate c ON c.candidate_id=t.candidate_id"
                        + " WHERE t.task_id=?", new String[]{task})) {
                    checks.require(row.moveToFirst(), "Original task retained");
                    checks.equal("WAIT_INPUT", row.getString(0), "Dependency consumes no training work");
                    checks.equal("feature:32", row.getString(1), "Durable cursor unchanged");
                    checks.equal(inputHash, row.getString(2), "Input identity unchanged");
                    checks.equal("INFRA_DEPENDENCY", row.getString(3), "Retry classification persisted");
                    checks.equal(lease.generation, row.getLong(4), "Wait stays in the original generation");
                    checks.equal("NURSERY", row.getString(5), "Candidate is not quarantined");
                    checks.record("waitState", row.getString(0));
                    checks.record("waitReason", row.getString(3));
                }
                ResearchTaskQueueR967.Lease reclaimed = owner.runAtomicWriteOrThrowF01("R343_TEST_RECLAIM_WAIT", write ->
                        ResearchTaskQueueR967.claimFor(write, "TRAIN_CANDIDATE", candidate, System.currentTimeMillis() + 2_000));
                checks.require(reclaimed != null, "Original task is claimable when backoff ends");
                checks.equal(task, reclaimed.id, "Retry claims the same task");
                checks.equal(lease.cursor, reclaimed.cursor, "Retry claims the same cursor");
                checks.equal(lease.generation + 1, reclaimed.generation, "Retry obtains a fresh fence");
                checks.record("taskId", task);
                checks.record("resumeCursor", reclaimed.cursor);
                checks.record("resumeGeneration", reclaimed.generation);
                database(checks, db, TARGET);
            } finally {
                store.close();
            }
        });
    }

    @Test
    public void typedIntegrityBugAndUnboundedCauseAreNotDependencyWaits() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DatabaseCoordinator.CommitOutcome rolledBack = DatabaseCoordinator.CommitOutcome.ROLLED_BACK;
            Throwable integrity = rejection("INTEGRITY", rolledBack, new IllegalArgumentException("TRAIN_INPUT_HASH"));
            Throwable bug = rejection("BUG", rolledBack, new android.database.sqlite.SQLiteDatabaseLockedException());
            Throwable corrupt = new android.database.sqlite.SQLiteDatabaseCorruptException();
            Throwable constrained = new SQLiteConstraintException();
            RuntimeException cycleOuter = new IllegalStateException("cyclic first");
            RuntimeException cycleInner = new IllegalStateException("cyclic second", cycleOuter);
            cycleOuter.initCause(cycleInner);
            Throwable tooDeep = new IllegalStateException("terminal cause");
            for (int depth = 0; depth < 33; depth++) {
                tooDeep = new IllegalStateException("wrapped " + depth, tooDeep);
            }
            String[] names = {"integrity", "bug", "corrupt", "constraint", "cycle", "depth"};
            Throwable[] faults = {integrity, bug, corrupt, constrained, cycleOuter, tooDeep};
            for (int index = 0; index < faults.length; index++) {
                String reason = ResearchTrainingHookRegistryR952.infrastructureWaitReasonCP12(
                        rejection("DEPENDENCY", rolledBack, faults[index]));
                checks.equal("", reason, names[index] + " must not enter infrastructure retry");
                checks.record(names[index], reason);
            }
            String unknown = ResearchTrainingHookRegistryR952.infrastructureWaitReasonCP12(
                    rejection("DEPENDENCY", DatabaseCoordinator.CommitOutcome.UNKNOWN, null));
            checks.equal("INFRA_COMMIT_RESOLUTION_REQUIRED", unknown, "Ambiguous commit requires reconciliation");
            checks.record("unknownCommit", unknown);
            checks.noDatabase("ENGINEERING_SYNTHETIC", "Typed dispatch policy has no database writes");
        });
    }

    @Test
    public void historyTailUsesActualConsecutiveEpochs() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            List<Models.Draw> rows = new ArrayList<>();
            String target = "202611240001";
            for (int index = 0; index < 2070; index++) {
                rows.add(draw(target, index));
                target = TargetIssueResolver.next(target).targetIssue;
            }
            Models.Draw oldGap = rows.remove(3);
            List<Models.Draw> selected = DevelopmentProductionCP12.selectHistoryCP12(rows, 445, false);
            checks.equal(2066, selected.size(), "Verified suffix is sufficient without crossing the older gap");
            checks.equal(rows.get(3).issue, selected.get(0).issue, "Suffix starts after the missing oldest draw");
            checks.equal(rows.get(rows.size() - 1).issue, selected.get(selected.size() - 1).issue,
                    "Latest usable draw remains the fixed cutoff");
            int gapIndex = rows.size() - 100;
            Models.Draw recentGap = rows.remove(gapIndex);
            String edge = rows.get(gapIndex - 1).issue + "/" + rows.get(gapIndex).issue;
            DevelopmentProductionCP12.Wait held = org.junit.Assert.assertThrows(DevelopmentProductionCP12.Wait.class,
                    () -> DevelopmentProductionCP12.selectHistoryCP12(rows, 445, false));
            checks.equal("WAIT_HISTORY", held.reason, "Gap inside the required suffix blocks training registration");
            checks.require(held.getCause().getMessage().contains("BREAK=" + edge), "Exact missing history boundary is reported");
            checks.require(held.getCause().getMessage().contains("HISTORY_ACTUAL=99"), "Eligible row count is bounded by the gap");
            rows.add(gapIndex, recentGap);
            checks.equal(2066, DevelopmentProductionCP12.selectHistoryCP12(rows, 445, false).size(),
                    "Exact restoration unlocks the original legal history");
            checks.record("originalGap", oldGap.issue);
            checks.record("repairedGap", recentGap.issue);
            checks.record("eligibleSize", selected.size());
            checks.record("cutoff", selected.get(selected.size() - 1).issue);
            checks.noDatabase("ENGINEERING_SYNTHETIC", "Calendar and draw fixtures exercise the production history selector");
        });
    }


    @Test
    public void createdFamilyMakesProgressThroughTheExistingTrainingOwner() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            R342DevelopmentTestCases.independentFamilyRegistration(app);
            DbStore store = new DbStore(app);
            try {
                String candidate;
                String task;
                try (Cursor row = store.readable().rawQuery(
                        "SELECT candidate_id,task_id FROM " + ResearchTaskQueueR967.TABLE
                                + " WHERE kind='TRAIN_CANDIDATE' AND candidate_id LIKE 'CP12-FAMILY-%'", null)) {
                    checks.require(row.moveToFirst(), "The original factory must have enqueued a candidate");
                    candidate = row.getString(0);
                    task = row.getString(1);
                }
                long end = SystemClock.elapsedRealtime() + 100_000L;
                String status = "", cursor = "", reason = "", freezeStatus = "", freezeReason = "";
                while (SystemClock.elapsedRealtime() < end) {
                    com.ethk3.novaonepro.ResearchWorkBudgetR927.Scope scope =
                            com.ethk3.novaonepro.ResearchWorkBudgetR927.enter(850);
                    try {
                        ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,
                                System.nanoTime() + 850_000_000L);
                    } finally {
                        com.ethk3.novaonepro.ResearchWorkBudgetR927.leave(scope);
                    }
                    try (Cursor row = store.readable().rawQuery(
                            "SELECT status,cursor,last_error FROM " + ResearchTaskQueueR967.TABLE + " WHERE task_id=?",
                            new String[]{task})) {
                        checks.require(row.moveToFirst(), "The original training task remains addressable");
                        status = row.getString(0);
                        cursor = row.getString(1);
                        reason = row.getString(2);
                    }
                    try (Cursor row = store.readable().rawQuery(
                            "SELECT status,last_error FROM " + ResearchTaskQueueR967.TABLE
                                    + " WHERE candidate_id=? AND kind='FREEZE_CANDIDATE'", new String[]{candidate})) {
                        if (row.moveToFirst()) {
                            freezeStatus = row.getString(0);
                            freezeReason = row.getString(1);
                        }
                    }
                    if ("FAILED_TERMINAL".equals(status) || "FAILED_TERMINAL".equals(freezeStatus)
                            || ("COMPLETED".equals(status) && "COMPLETED".equals(freezeStatus))) break;
                    SystemClock.sleep(260);
                }
                checks.equal("COMPLETED", status, "Family training must commit: " + cursor + "|" + reason);
                try (Cursor receipt = store.readable().rawQuery(
                        "SELECT a.numeric_updates,a.validation_sample_n,d.receipt_hash,c.future_n,c.may_create_real,"
                                + " EXISTS(SELECT 1 FROM " + ResearchTaskQueueR967.TABLE
                                + " t WHERE t.candidate_id=c.candidate_id AND t.kind='FREEZE_CANDIDATE')"
                                + " FROM r952_artifact a JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash"
                                + " JOIN r952_candidate c ON c.candidate_id=a.candidate_id"
                                + " WHERE a.candidate_id=? AND a.training_kind='DEVELOPMENT_AST3'",
                        new String[]{candidate})) {
                    checks.require(receipt.moveToFirst(), "The same task must produce its own development receipt");
                    checks.require(receipt.getInt(0) > 0, "Numerical training updates must be durable");
                    checks.equal(120, receipt.getInt(1), "Keep the original validation split");
                    checks.require(receipt.getString(2).matches("[0-9a-f]{64}"), "Bind the actual training receipt");
                    checks.equal(0, receipt.getInt(3), "Development rows do not confer future evidence");
                    checks.equal(0, receipt.getInt(4), "Development rows do not confer REAL authority");
                    checks.equal(1, receipt.getInt(5), "Training completion hands off to the existing freeze queue");
                    checks.record("numericUpdates", receipt.getInt(0));
                    checks.record("developmentReceipt", receipt.getString(2));
                }
                checks.equal("COMPLETED", freezeStatus, "The trained candidate must be frozen: " + freezeReason);
                try (Cursor evaluation = store.readable().rawQuery(
                        "SELECT f.structural_hash,f.trained_until_issue,f.created_issue,f.update_endpoint"
                                + " FROM " + ResearchEvaluationRunR967.EVAL + " f"
                                + " JOIN research_development_receipt_v2 d ON d.artifact_hash=f.source_artifact"
                                + " WHERE f.learner_id=?", new String[]{candidate})) {
                    checks.require(evaluation.moveToFirst(), "The freeze is bound to the actual development artifact");
                    checks.require(evaluation.getString(1).compareTo(evaluation.getString(2)) < 0,
                            "The frozen evaluation must start after the last development row");
                    checks.equal(0, evaluation.getInt(3), "Independent evaluation begins at its original baseline");
                    checks.record("evaluationFreeze", evaluation.getString(0));
                    checks.require(!evaluation.moveToNext(), "The same task cannot publish a second freeze");
                }
                database(checks, store.readable(), store.getLatestDrawIssue());
            } finally {
                store.close();
            }
        });
    }

    @Test
    public void learnedFamilyCommitsNumericalStepsWithoutTeacherOrSettledPredictions() throws Exception {
        proveLearnedFamily(false);
    }

    @Test
    public void learnedFamilyRollsAfterAnOwnedPredictAndSettleCycle() throws Exception {
        proveLearnedFamily(true);
    }

    @Test
    public void prepareNumericalRestart() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = open(app);
            try {
                String learner = provisionIndependentLinear(store, checks);
                SQLiteDatabase db = store.readable();
                JSONObject checkpoint = null;
                String status = "";
                long end = SystemClock.elapsedRealtime() + 300_000L;
                while (SystemClock.elapsedRealtime() < end) {
                    ResearchWorkBudgetR927.Scope scope = ResearchWorkBudgetR927.enter(850);
                    try { ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store, System.nanoTime() + 850_000_000L); }
                    finally { ResearchWorkBudgetR927.leave(scope); }
                    checkpoint = runningCheckpoint(db, learner);
                    if (checkpoint != null && "TRAIN".equals(checkpoint.getString("phase"))) break;
                    try (Cursor row = db.rawQuery("SELECT status,cursor,last_error FROM " + ResearchTaskQueueR967.TABLE
                            + " WHERE kind='TRAIN_CANDIDATE' AND candidate_id=?", new String[]{learner})) {
                        if (row.moveToFirst()) {
                            status = row.getString(0) + "|" + row.getString(1) + "|" + row.getString(2);
                            if (ResearchTaskQueueR967.terminal(row.getString(0))) break;
                        }
                    }
                    SystemClock.sleep(220L);
                }
                checks.require(checkpoint != null && "TRAIN".equals(checkpoint.getString("phase")),
                        "Real TRAIN checkpoint must be durable before restart: " + status);
                ResearchTaskQueueR967.Lease before = claimLinear(store, learner);
                checks.require(before != null, "Original TRAIN owner must acquire the durable task");
                JSONObject committed = runningCheckpoint(db, learner);
                checks.equal(checkpoint.getString("checkpoint"), committed.getString("checkpoint"), "Claim preserves checkpoint");
                ResearchTrainingHookRegistryR952.DevelopmentBatchCP11 prepared =
                        ResearchTrainingHookRegistryR952.prepareCandidateBatchCP11(store, before, System.nanoTime() + 2_000_000_000L);
                checks.require(prepared != null && !prepared.newCheckpointHash.equals(prepared.oldCheckpointHash),
                        "Numeric preparation advances before the writer is called");
                checks.equal(committed.getString("checkpoint"), prepared.oldCheckpointHash, "Prepared batch uses the persisted checkpoint");
                checks.equal(committed.toString(), runningCheckpoint(db, learner).toString(), "Prepared result never crossed the writer");
                committed.put("uncommitted", prepared.newCheckpointHash).put("pid", android.os.Process.myPid())
                        .put("databaseIdentity", RuntimeObservationScopeR341.databaseIdentity(db));
                checks.record("beforeRestart", committed);
                database(checks, db, store.getLatestDrawIssue());
            } finally { store.close(); }
        });
    }

    @Test
    public void reclaimNumericalRestart() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            String encoded = InstrumentationRegistry.getArguments().getString("r344RestartOriginal");
            checks.require(encoded != null, "Restart requires a captured first-process original");
            JSONObject original = new JSONObject(new String(android.util.Base64.decode(encoded, android.util.Base64.URL_SAFE),
                    StandardCharsets.UTF_8));
            DbStore store = open(app);
            try {
                SQLiteDatabase db = store.readable();
                String learner = original.getString("learner");
                checks.require(original.getInt("pid") != android.os.Process.myPid(), "A new Android process reopens training");
                checks.equal(original.getString("databaseIdentity"), RuntimeObservationScopeR341.databaseIdentity(db),
                        "The exact prior database remains open after restart");
                JSONObject reopened = runningCheckpoint(db, learner);
                for (String identity : new String[]{"taskId", "protocol", "input", "cursor", "checkpoint", "owner"}) {
                    checks.equal(original.getString(identity), reopened.getString(identity), "Saved identity " + identity);
                }
                checks.equal(original.getLong("taskGeneration"), reopened.getLong("taskGeneration"), "Unchanged durable task fence before claim");
                checks.equal(original.getLong("checkpointGeneration"), reopened.getLong("checkpointGeneration"), "Checkpoint generation remains separately unchanged");
                checks.equal("RUNNING", reopened.getString("status"), "A crash has left the original task active");
                ResearchTaskQueueR967.Lease lease = claimLinear(store, learner);
                checks.require(lease != null, "New process must reclaim the original task through the queue owner");
                checks.equal(reopened.getString("taskId"), lease.id, "Exact task identity survives restart");
                checks.equal(reopened.getString("cursor"), lease.cursor, "Resume starts at the saved numerical cursor");
                checks.require(!lease.owner.equals(reopened.getString("owner")), "A restarted process receives a new owner");
                checks.equal(reopened.getLong("taskGeneration") + 1, lease.generation, "The new lease has a strictly newer fence");
                ResearchTrainingHookRegistryR952.DevelopmentBatchCP11 resumed =
                        ResearchTrainingHookRegistryR952.prepareCandidateBatchCP11(store, lease, System.nanoTime() + 2_000_000_000L);
                checks.require(resumed != null, "The original numerical adapter must decode and resume");
                checks.equal(reopened.getString("checkpoint"), resumed.oldCheckpointHash, "Uncommitted old process work was not loaded");
                checks.equal(reopened.getLong("checkpointGeneration"), resumed.oldCheckpointGeneration, "Apply against the original checkpoint fence");
                String status = store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("CP12_TRAIN_COMMIT",
                        tx -> ResearchDirectorR952.commitCandidateBatchCP11(tx, lease, resumed));
                checks.require(status.equals("YIELDED") || status.matches("[0-9a-f]{64}"), "The successor writes through the original owner");
                boolean replayRejected = store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_VERIFY_STALE_TRAIN_LEASE", tx -> {
                    try { ResearchDirectorR952.commitCandidateBatchCP11(tx, lease, resumed); }
                    catch (IllegalStateException stale) { return "TRAIN_COMMIT_IDENTITY_OR_LEASE".equals(stale.getMessage()); }
                    throw new AssertionError("Reusing a committed lease changed training twice");
                });
                checks.equal(true, replayRejected, "Replay of a consumed lease is rejected by the real commit");
                checks.record("afterRestart", new JSONObject().put("pid", android.os.Process.myPid())
                        .put("owner", lease.owner).put("taskId", lease.id).put("taskGeneration", lease.generation)
                        .put("checkpointGeneration", resumed.oldCheckpointGeneration).put("checkpoint", resumed.oldCheckpointHash));
                finishIndependentLinear(store, checks, learner);
                database(checks, db, store.getLatestDrawIssue());
            } finally { store.close(); }
        });
    }

    private static ResearchTaskQueueR967.Lease claimLinear(DbStore store, String learner) {
        long end = SystemClock.elapsedRealtime() + 5_000L;
        do {
            ResearchTaskQueueR967.Lease lease = store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("CP12_CLAIM_TRAIN_CANDIDATE",
                    tx -> ResearchTaskQueueR967.claimFor(tx, "TRAIN_CANDIDATE", learner, System.currentTimeMillis()));
            if (lease != null) return lease;
            SystemClock.sleep(100L);
        } while (SystemClock.elapsedRealtime() < end);
        return null;
    }

    private static JSONObject runningCheckpoint(SQLiteDatabase db, String learner) throws Exception {
        try (Cursor row = db.rawQuery("SELECT t.task_id,t.stream_seq,t.input_hash,t.cursor,t.status,t.lease_owner,t.generation,"
                + "c.phase,c.payload_hash,c.lease_generation FROM " + ResearchTaskQueueR967.TABLE
                + " t JOIN research_task_checkpoint_v2 c ON c.task_id=t.task_id"
                + " WHERE t.kind='TRAIN_CANDIDATE' AND t.candidate_id=?", new String[]{learner})) {
            if (!row.moveToFirst()) return null;
            return new JSONObject().put("learner", learner).put("taskId", row.getString(0)).put("protocol", row.getString(1))
                    .put("input", row.getString(2)).put("cursor", row.getString(3)).put("status", row.getString(4))
                    .put("owner", row.getString(5)).put("taskGeneration", row.getLong(6)).put("phase", row.getString(7))
                    .put("checkpoint", row.getString(8)).put("checkpointGeneration", row.getLong(9));
        }
    }

    private void proveLearnedFamily(boolean verifyRolling) throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = open(app);
            try {
                SQLiteDatabase db = store.readable();
                String learner = provisionIndependentLinear(store, checks);

                finishIndependentLinear(store, checks, learner);
                if (verifyRolling) verifyRollingAfterOwnedSettlement(store, learner, checks);
                database(checks,db,store.getLatestDrawIssue());
            } finally {
                store.close();
            }
        });
    }

    private static String provisionIndependentLinear(DbStore store, Field173NativeEvidence.Checks checks) throws Exception {
        SQLiteDatabase db = store.readable();
        long catalogEnd = SystemClock.elapsedRealtime()+240_000L;
        while (ModernSeedFactoryCP12.verifiedMaterializedCountR343(db) == 0
                || R343RollingNativeTest.scalar(db,"SELECT count(*) FROM research_molecule_seed_v2"
                    + " WHERE state='VALIDATED' AND position=1",null)==0L) {
            checks.require(SystemClock.elapsedRealtime()<catalogEnd,"Verified catalog must materialize a real seed");
            ModernSeedFactoryCP12.maintain(store,System.nanoTime()+850_000_000L);
        }
        checks.equal(1050,store.saveDraws(R342DevelopmentTestCases.history(1050)),"Continuous legal history");
        for (int page=0;page<3;page++) SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,500);
        checks.equal(0L,R343RollingNativeTest.scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK
                + " WHERE status<>'NO_PREDRAW_CANONICAL_TERMINAL'",null),"No fixture predicted draw counted as settled");
        checks.equal(0L,R343RollingNativeTest.scalar(db,"SELECT count(*) FROM "+ResearchEvaluationRunR967.EVAL,null),
                "No frozen teacher is available before this candidate trains");
        checks.equal(0L,R343RollingNativeTest.scalar(db,"SELECT count(*) FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE,null),
                "Calibration and certificates are unnecessary for independent DEV");

        // Select the LINEAR slot in this isolated test. The original owner still selects,
        // verifies and compiles the stored seed and commits the only native training task.
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_TEST_LINEAR_SLOT", w -> {
            w.execSQL("UPDATE "+ModernFamilyFactoryCP12.WHEEL+" SET next_family=? WHERE singleton=1",
                    new Object[]{CandidateAstR952.Family.LINEAR.ordinal()});
            return null;
        });
        SystemClock.sleep(5_100L); // The original family wait receipt uses its normal retry delay.
        String registration=ModernFamilyFactoryCP12.maintain(store,System.nanoTime()+12_000_000_000L);
        checks.require(registration.matches("[a-f0-9]{64}"),"The linear family must register: "+registration);
        String learner;
        try (Cursor created=db.rawQuery("SELECT candidate_id FROM "+ModernFamilyFactoryCP12.CREATION
                + " WHERE family='LINEAR' AND state='REGISTERED'",null)) {
            checks.require(created.moveToFirst(),"Actual registered linear learner");
            learner=created.getString(0);
        }
        return learner;
    }

    private static void finishIndependentLinear(DbStore store, Field173NativeEvidence.Checks checks, String learner) throws Exception {
        SQLiteDatabase db = store.readable();
        long runEnd=SystemClock.elapsedRealtime()+300_000L;
        String taskState="";
        while (SystemClock.elapsedRealtime()<runEnd) {
            ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(850);
            try { ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+850_000_000L); }
            finally { ResearchWorkBudgetR927.leave(scope); }
            try (Cursor task=db.rawQuery("SELECT status,cursor,last_error FROM "+ResearchTaskQueueR967.TABLE
                    + " WHERE candidate_id=? AND kind='TRAIN_CANDIDATE'",new String[]{learner})) {
                checks.require(task.moveToFirst(),"The same TRAIN task remains readable");
                taskState=task.getString(0)+"|"+task.getString(1)+"|"+task.getString(2);
                if ("COMPLETED".equals(task.getString(0))||"FAILED_TERMINAL".equals(task.getString(0)))break;
            }
            SystemClock.sleep(220L);
        }
        checks.require(taskState.startsWith("COMPLETED|"),"Original LINEAR task must commit: "+taskState);
        try (Cursor row=db.rawQuery("SELECT a.artifact_hash,a.payload_hash,a.validation_sample_n,d.receipt_hash,"
                + "d.validation_hash,d.receipt_json,c.future_n,c.may_create_real FROM r952_artifact a"
                + " JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash"
                + " JOIN r952_candidate c ON c.candidate_id=a.candidate_id"
                + " WHERE a.candidate_id=? AND a.training_kind='DEVELOPMENT_AST3'",new String[]{learner})) {
            checks.require(row.moveToFirst(),"The original trainer emits a model and a receipt");
            org.json.JSONObject receipt=new org.json.JSONObject(row.getString(5));
            checks.require(receipt.getLong("optimizerSteps")>0L,"A real learned result commits optimizer steps");
            checks.equal(120,row.getInt(2),"Keep the original validation split");
            checks.equal(0,row.getInt(6),"DEV does not create independent Future samples");
            checks.equal(0,row.getInt(7),"DEV cannot confer REAL eligibility");
            checks.record("artifactHash",row.getString(0));
            checks.record("modelHash",row.getString(1));
            checks.record("developmentReceipt",row.getString(3));
            checks.record("validationHash",row.getString(4));
            checks.record("optimizerSteps",receipt.getLong("optimizerSteps"));
            checks.record("learner",learner);
        }
        checks.equal(0L,R343RollingNativeTest.scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER,null),
                "No real trades are granted by the fixture");
    }

    private static void verifyRollingAfterOwnedSettlement(DbStore store, String learner,
                                                           Field173NativeEvidence.Checks checks) throws Exception {
        String target = com.ethk3.novaonepro.ShadowCycleAndroidTest.settleNextEngineeringShadowAfterLearning(store);
        SQLiteDatabase db = store.readable();
        long deadline = SystemClock.elapsedRealtime() + 300_000L;
        String progress = "";
        while (SystemClock.elapsedRealtime() < deadline) {
            ResearchWorkBudgetR927.Scope scope = ResearchWorkBudgetR927.enter(850);
            try { ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store, System.nanoTime() + 850_000_000L); }
            finally { ResearchWorkBudgetR927.leave(scope); }
            try (Cursor row = db.rawQuery("SELECT v.state,v.next_index,v.version_id,COALESCE(t.last_error,'')"
                    + " FROM " + RollingLearnerR343.VERSION + " v LEFT JOIN " + ResearchTaskQueueR967.TABLE
                    + " t ON t.authority_ref=v.version_id AND t.kind=? WHERE v.candidate_id=? AND v.cutoff_issue=?",
                    new String[]{RollingLearnerR343.KIND, learner, target})) {
                if (row.moveToFirst()) {
                    progress = row.getString(0) + "|" + row.getInt(1) + "|" + row.getString(2) + "|" + row.getString(3);
                    if ("COMPLETE".equals(row.getString(0)) || "FAILED".equals(row.getString(0))
                            || "DEPENDENCY_GAP".equals(row.getString(0))) break;
                }
            }
            SystemClock.sleep(230);
        }
        checks.require(progress.startsWith("COMPLETE|"), "Original rolling numerical work must commit: " + progress);
        try (Cursor row = db.rawQuery("SELECT v.version_id,v.protocol_hash,v.input_hash,v.model_hash,v.receipt_hash,"
                + "v.optimizer_steps,h.generation,e.receipt_hash,o.receipt_hash,v.receipt_json,t.status"
                + " FROM " + RollingLearnerR343.VERSION + " v JOIN " + RollingLearnerR343.HEAD + " h ON h.version_id=v.version_id"
                + " JOIN " + RollingLearnerR343.EVENT + " e ON e.target_issue=v.cutoff_issue"
                + " JOIN " + RollingLearnerR343.OFFER + " o ON o.version_id=v.version_id"
                + " JOIN " + ResearchTaskQueueR967.TABLE + " t ON t.kind=? AND t.authority_ref=v.version_id"
                + " WHERE v.candidate_id=? AND v.cutoff_issue=?",
                new String[]{RollingLearnerR343.KIND, learner, target})) {
            checks.require(row.moveToFirst(), "Read the same version, committed task, head, settlement and publication offer");
            checks.equal("COMPLETED", row.getString(10), "No rolling task left unfinished");
            checks.equal(row.getString(4), row.getString(8), "The original offer references the numerical receipt");
            checks.equal(row.getString(4), V51ChecksumEngine.sha256(row.getString(9)), "Exact rolling receipt bytes");
            checks.require(row.getLong(5) > 0, "The learned rolling strategy has real optimizer updates");
            checks.equal(1L, row.getLong(6), "This learner publishes a first rolling head once");
            org.json.JSONObject receipt = new org.json.JSONObject(row.getString(9));
            checks.equal(0, receipt.getInt("formalFutureCount"), "Rolling input cannot qualify as Future");
            checks.equal(false, receipt.getBoolean("realAuthority"), "Rolling input cannot grant REAL authority");
            checks.record("rollingVersion", row.getString(0));
            checks.record("rollingProtocol", row.getString(1));
            checks.record("rollingInput", row.getString(2));
            checks.record("rollingModel", row.getString(3));
            checks.record("rollingReceipt", row.getString(4));
            checks.record("rollingOptimizerSteps", row.getLong(5));
            checks.record("settledEvent", row.getString(7));
            checks.require(!row.moveToNext(), "Target identity is unique");
        }
    }

    @Test
    public void originalTerminalMissingCandidateStaysOnHold() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            String original = "e3b213d36a7ed00285d3eb1d5b3c9cdb2ed7c27da335ecc0669430e6276230af";
            String candidate = "CP12-FAMILY-872002fb10d1f206e96eae54";
            String protocol = "68d2ab3bb4937fa695f7e25fbedd42b3153e7f8be7691167c405e234184128d5";
            String input = "2bac10f86871fbee7b0c7eae5111b48499f7b1fe6714fe0f122e8efb720cf004";
            String action = "1f60e3a7e4f9491351ae8b74ffc7cb55891c5c449e39646dcd20f474189ee5cd";
            String target = "202611260092";
            DbStore store = open(app);
            try {
                checks.require(TrainingRecoveryR343.installed(store.readable()), "Recovery migration is installed");
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R343_TEST_MISSING_CANDIDATE", db -> {
                    db.execSQL("INSERT INTO " + ResearchTaskQueueR967.TABLE + "(task_id,kind,candidate_id,target_issue,"
                                    + "stream_seq,input_hash,authority_ref,status,cursor,generation,last_error,created_at,updated_at)"
                                    + " VALUES(?,'TRAIN_CANDIDATE',?,?,?,?,?,'FAILED_TERMINAL','fixture:32',7,?,1,2)",
                            new Object[]{original, candidate, target, protocol, input, action, TrainingRecoveryR343.REASON});
                    return null;
                });
                long deadline = System.nanoTime() + 30_000_000_000L;
                checks.equal(false, TrainingRecoveryR343.drainOne(store, deadline), "Missing original cannot be resumed");
                String hold = store.getState("r343_recovery_hold_" + original, "");
                checks.require(hold.endsWith("|WAIT_ORIGINAL_CANDIDATE"), "Hold identifies the missing original candidate: " + hold);
                checks.equal(false, TrainingRecoveryR343.drainOne(store, deadline), "Immediate retry keeps the same hold");
                checks.equal(hold, store.getState("r343_recovery_hold_" + original, ""), "Retry does not rewrite the hold");
                try (Cursor row = store.readable().rawQuery("SELECT status,cursor,generation,input_hash,last_error FROM "
                        + ResearchTaskQueueR967.TABLE + " WHERE candidate_id=?", new String[]{candidate})) {
                    checks.require(row.moveToFirst(), "Original terminal record retained");
                    checks.equal("FAILED_TERMINAL", row.getString(0), "Terminal state unchanged");
                    checks.equal("fixture:32", row.getString(1), "Prior cursor unchanged");
                    checks.equal(7, row.getInt(2), "Prior generation unchanged");
                    checks.equal(input, row.getString(3), "Prior input identity unchanged");
                    checks.equal(TrainingRecoveryR343.REASON, row.getString(4), "Prior error unchanged");
                    checks.require(!row.moveToNext(), "No second task was fabricated");
                }
                try (Cursor receipts = store.readable().rawQuery("SELECT count(*) FROM " + TrainingRecoveryR343.TABLE, null)) {
                    checks.require(receipts.moveToFirst(), "Recovery receipt count read");
                    checks.equal(0, receipts.getInt(0), "No recovery receipt exists without the original");
                }
                checks.record("taskId", original);
                checks.record("hold", hold);
                database(checks, store.readable(), target);
            } finally {
                store.close();
            }
        });
    }

    private static RuntimeException rejection(String type, DatabaseCoordinator.CommitOutcome outcome, Throwable cause) {
        return new DatabaseCoordinator.WriteRejectedR31(type, "CP12_TRAIN_FEATURE_PAGE", "ADMISSION", outcome, cause);
    }

    static DbStore open(Context app) {
        DbStore store = new DbStore(app);
        long deadline = System.nanoTime() + 150_000_000_000L;
        boolean ready = false;
        try {
            while (!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(), 8)) {
                if (System.nanoTime() >= deadline) throw new AssertionError(ResearchSchemaCoordinatorR926.summary());
                SystemClock.sleep(15);
            }
            ready = true;
            return store;
        } finally {
            if (!ready) store.close();
        }
    }

    static void addCandidate(SQLiteDatabase db, String candidate, String state) {
        db.execSQL("INSERT INTO r952_candidate(candidate_id,intent_id,ast,structural_hash,state,created_issue,may_create_real,created_at)"
                        + " VALUES(?,?,?,?,?,?,0,?)",
                new Object[]{candidate, "fixture-intent", "fixture-ast", hash(candidate), state, TARGET, System.currentTimeMillis()});
    }

    static Models.Draw draw(String target, int seed) {
        Models.Draw draw = new Models.Draw();
        draw.issue = target;
        draw.openTime = 1_795_651_200_000L + seed * 60_000L;
        draw.fetchTime = draw.openTime + 250;
        for (int position = 0; position < draw.numbers.length; position++) {
            draw.numbers[position] = (seed + position) % draw.numbers.length + 1;
        }
        return draw;
    }

    static String hash(String value) {
        return V51ChecksumEngine.sha256(value);
    }

    static void database(Field173NativeEvidence.Checks checks, SQLiteDatabase db, String target)
            throws Exception {
        String identity = RuntimeObservationScopeR341.databaseIdentity(db);
        checks.require(identity.matches("[a-f0-9-]{36}"), "Production DB identity installed");
        checks.database("ENGINEERING_SYNTHETIC", target, 1_795_651_200_000L, identity);
    }
}
