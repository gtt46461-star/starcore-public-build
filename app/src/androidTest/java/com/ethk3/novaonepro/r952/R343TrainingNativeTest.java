package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.ethk3.novaonepro.AppConfig;
import com.ethk3.novaonepro.DatabaseBackupManifestR926;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.ResearchEvaluationRunR967;
import com.ethk3.novaonepro.R344B05CheckpointNativeTest;
import com.ethk3.novaonepro.ResearchPlatformStoreR929;
import com.ethk3.novaonepro.SettlementTaskStoreR36;
import com.ethk3.novaonepro.ResearchWorkBudgetR927;
import com.ethk3.novaonepro.ResearchSchemaCoordinatorR926;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;

import org.junit.Test;
import org.junit.runner.RunWith;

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
        proveCreatedFamily(null);
    }

    @Test
    public void freshlyFrozenFamilyStartsRawCalibrationWithoutAFormalWindow() throws Exception {
        proveCreatedFamily(com.ethk3.novaonepro.R342QualificationTestCases::captureRawCalibrationFromFrozenFamily);
    }

    @Test
    public void frozenFamilyQualifiesExactCalibrationOnPredeclaredEngineeringOutcomes() throws Exception {
        proveCreatedFamily(com.ethk3.novaonepro.R342QualificationTestCases::captureQualifiedEngineeringCalibration);
    }

    @Test
    public void originalModernPublisherReachesTheExactRuntimeAndSettlement() throws Exception {
        Field173NativeEvidence.run((app,checks) -> pairedOwnersR24(app,checks,true));
    }

    @Test public void bothOriginalCalibrationModelsReopenBeforeAnyCertificateR24() throws Exception {
        Field173NativeEvidence.run((app,checks) -> pairedOwnersR24(app,checks,false));
    }

    public static void pairedOwnersR24(Context app,Field173NativeEvidence.Checks checks,boolean runtime) throws Exception {
            DbStore store=open(app);
            try {
                long deadline=System.nanoTime()+150_000_000_000L;
                while(!AtomCatalogImportCP12.completeCP12(store.readable())){
                    checks.require(System.nanoTime()<deadline,"original registered atom catalog");
                    if(com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31.deferResearch())
                        R344B05CheckpointNativeTest.drainWriter(store);
                    AtomCatalogImportCP12.drainOneCP12(store,deadline);
                }
                List<Models.Draw> history=new ArrayList<>();
                long now=System.currentTimeMillis();
                for(int i=1;i<=520;i++){
                    Models.Draw next=draw(String.format(java.util.Locale.ROOT,"20261125%04d",i),i);
                    // Leave room for the separate 21-row recovery even on fast runners.
                    next.openTime=now-60_000L-(520-i)*60_000L;
                    next.fetchTime=next.openTime+100L;
                    history.add(next);
                }
                checks.equal(520,R344B05CheckpointNativeTest.saveHistory(store,history),
                        "original owner registers isolated development history");
                verifyShortPeerHistory(store,checks);

                String primary=registerAtomControl(store,checks,CandidateAstR952.Family.FREQUENCY,3,5,.25);
                awaitAtomControl(store,checks,primary);
                String peer=registerAtomControl(store,checks,CandidateAstR952.Family.MARKOV,4,6,.35);
                checks.record("independentPeerFreeze",awaitAtomControl(store,checks,peer));
                checks.record("modernPeerFamily",CandidateAstR952.Family.MARKOV.name());
                if(runtime)com.ethk3.novaonepro.R342QualificationTestCases.exerciseModernPublisherAndMainline(store,checks);
                else com.ethk3.novaonepro.R342QualificationTestCases.pairedCalibrationR24(store,checks);
                database(checks,store.readable(),store.getLatestDrawIssue());
            } finally {store.close();}
    }

    private static void verifyShortPeerHistory(DbStore store,Field173NativeEvidence.Checks checks) throws Exception {
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B09_ENGINEERING_PEER_VARIANT",db -> {
            ModernFamilyFactoryCP12.schema(db);
            db.execSQL("UPDATE "+ModernFamilyFactoryCP12.WHEEL+" SET next_family=? WHERE singleton=1",
                    new Object[]{CandidateAstR952.Family.FREQUENCY.ordinal()});
            db.execSQL("UPDATE "+ModernFamilyFactoryCP12.CURSOR+" SET next_variant=10 WHERE family=?",
                    new Object[]{CandidateAstR952.Family.FREQUENCY.name()});
            return 0;
        });
        String waiting=ModernFamilyFactoryCP12.maintain(store,System.nanoTime()+60_000_000_000L);
        checks.require(waiting.startsWith("HELD:FREQUENCY:WAIT_HISTORY|required=541|actual=520|"),
                "original factory retains its 541-row history requirement: "+waiting);
        checks.record("peerHistoryWait",waiting);
        appendPeerDevelopmentHistory(store,checks,21);
    }

    private static java.util.Map<String,Object> controlNode(String id,String op,String type,String atom,
                                                             List<String> parents,double... values) {
        List<String> parameters=new ArrayList<>();
        for(double value:values)parameters.add(Double.toHexString(value));
        return java.util.Map.of("id",id,"operator",op,"outputType",type,"atomId",atom,"stage","FROZEN_PREDRAW",
                "unit","dimensionless","parents",parents,"parameters",parameters);
    }

    private static CandidateAstR952 atomControlGraph(ModernFamilyFactoryCP12.Proposal foundation,
                                                    int highDigit,int lowDigit,double threshold) {
        com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.NodeSpec original=foundation.ast.graphSpec.nodes.get(0);
        AtomSpecCP4 atom=null;
        for(AtomSpecCP4 spec:foundation.specs){
            if(spec.atomId.equals(original.source)){
                atom=spec;
                break;
            }
        }
        if(atom==null)throw new IllegalStateException("B09_ORIGINAL_ATOM_SPEC_MISSING");
        java.util.Map<String,Object> root=new java.util.LinkedHashMap<>(
                StrictCanonicalJson.readObject(foundation.ast.canonical.substring(5)));
        List<java.util.Map<String,Object>> nodes=new ArrayList<>();
        nodes.add(controlNode("n0","ATOM",original.valueType.name(),atom.atomId,List.of()));
        nodes.add(controlNode("n1","NUMERIC_TO_DOUBLE","DOUBLE","",List.of("n0")));
        nodes.add(controlNode("n2","CONSTANT","DOUBLE","",List.of(),1));
        nodes.add(controlNode("n3","CONSTANT","DOUBLE","",List.of(),20));
        nodes.add(controlNode("n4","MULTIPLY","DOUBLE","",List.of("n1","n3")));
        nodes.add(controlNode("n5","ADD","DOUBLE","",List.of("n2","n4")));
        nodes.add(controlNode("n6","CONSTANT","DOUBLE","",List.of(),threshold));
        nodes.add(controlNode("n7","THRESHOLD_GT","BOOLEAN","",List.of("n1","n6")));
        nodes.add(controlNode("n8","CONDITIONAL","DOUBLE","",List.of("n7","n5","n2")));
        nodes.add(controlNode("n9","CONDITIONAL","DOUBLE","",List.of("n7","n2","n5")));
        List<String> digits=new ArrayList<>();
        for(int i=1;i<=10;i++)digits.add(i<=2?"n5":i==highDigit?"n8":i==lowDigit?"n9":"n2");
        nodes.add(controlNode("n10","PACK10","SCORE_VECTOR10","",digits));
        nodes.add(controlNode("n11","NORMALIZE_POSITIVE","SCORE_VECTOR10","",List.of("n10")));
        root.put("nodes",nodes);
        root.put("outputId","n11");
        java.util.Map<String,Object> manifest=new java.util.LinkedHashMap<>(
                CandidateAstR952.object(root.get("featureManifest")));
        manifest.put("graphHash",CandidateAstR952.hashGraphKernelWithoutManifest(root));
        manifest.put("atomSpecHashes",List.of(atom.specHash));
        manifest.put("requiredHistory",atom.minimumHistory);
        root.put("featureManifest",manifest);
        FeatureMetadataR82.decorate(root,List.of(atom));
        CandidateAstR952 ast=CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(root));
        CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,List.of(atom));
        return ast;
    }

    private static String registerAtomControl(DbStore store,Field173NativeEvidence.Checks checks,
                                              CandidateAstR952.Family family,int highDigit,int lowDigit,double threshold)
            throws Exception {
        // Only the engineering proposal is supplied by the fixture. The existing owner
        // prepares the actual input file, registers training, then freezes its own model.
        ModernFamilyFactoryCP12.Proposal foundation=ModernFamilyFactoryCP12.prepare(store.readable(),family,0);
        CandidateAstR952 ast=atomControlGraph(foundation,highDigit,lowDigit,threshold);
        checks.equal(1,MatrixSourceRouterCP12.consumedAtomsCP12(ast).size(),"one real atom per control graph");
        String source=store.getLatestDrawIssue();
        String target=TargetIssueResolver.next(source).targetIssue;
        String candidate="B09-ATOM-CONTROL-"+ast.structuralHash.substring(0,24);
        // A predeclared parentless control uses the initial creation action, with
        // a context envelope distinct from the serialised numeric program. It
        // does not assert that the family was discovered through feedback.
        java.util.Map<String,Object> control=new java.util.TreeMap<>();
        control.put("action_type","NEW_FAMILY");
        control.put("reason","ISOLATED_PREDECLARED_CONTROL");
        control.put("source_issue",source);
        control.put("family",family.name());
        control.put("structural_hash",ast.structuralHash);
        control.put("program",ast.canonical);
        String proposalJson=StrictCanonicalJson.writeContext(control);
        String evidence=hash("B09_ENGINEERING_ATOM_CONTROL|"+source+'|'+proposalJson);
        String action=hash("B09_ENGINEERING_ATOM_ACTION|"+evidence);
        String finding=hash("B09_ENGINEERING_ATOM_FINDING|"+evidence);
        String intent=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B09_ENGINEERING_ATOM_PROPOSAL",db -> {
            long now=System.currentTimeMillis();
            String id=ResearchIntentLedgerR952.put(db,"B09_ENGINEERING_ATOM_CONTROL",ast.canonical,
                    "UNTRAINED_NO_FUTURE","ISOLATED_ENGINEERING",family.name(),1,source);
            db.execSQL("INSERT INTO research_finding_v2(finding_id,game_code,candidate_version,source_issue,"
                    +"episode_start_issue,problem_type,severity,evidence_hash,evidence_json,hypothesis,"
                    +"falsification_test,state,created_at,updated_at) VALUES(?,'PK10',?,?,?,'B09_ENGINEERING_ATOM_CONTROL',"
                    +"'P2',?,?,'A frozen scalar informs the ten digit scores','ZERO_NODE_PAIRED_REPLAY','PLANNED',?,?)",
                    new Object[]{finding,candidate,source,source,evidence,proposalJson,now,now});
            db.execSQL("INSERT INTO research_action_v2(action_id,finding_id,action_type,operator,proposal_json,"
                    +"evidence_hash,seed,parent_hashes_json,protocol_hash,planned_endpoint,alpha_identity,state)"
                    +" VALUES(?,?,'NEW_FAMILY','CREATE',?,?,0,'[]',?,360,'','PROPOSED')",
                    new Object[]{action,finding,proposalJson,evidence,hash("B09_ENGINEERING_ATOM_PROTOCOL|"+evidence)});
            db.execSQL("INSERT INTO research_action_input_boundary_cp12 VALUES(?,?,?,?,?,?)",
                    new Object[]{action,source,target,evidence,
                            hash("CP12_ACTION_BOUNDARY|"+action+'|'+source+'|'+target+'|'+evidence),now});
            return id;
        });
        try(DevelopmentProductionCP12.PreparedProtocol protocol=
                    ResearchDirectorR952.prepareTrainingProtocolCP5(store,ast,candidate,action,target)){
            ResearchDirectorR952.PreparedEvolution proposal=new ResearchDirectorR952.PreparedEvolution(
                    candidate,action,"",intent,"",evidence);
            String task=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B09_ENGINEERING_REGISTER_ATOM",
                    db -> ResearchDirectorR952.commitPreparedCandidateCP5(db,protocol,proposal));
            checks.require(task.matches("[a-f0-9]{64}"),"original training task registered: "+task);
            checks.record("atomControlTask"+family.name(),task);
        }
        return candidate;
    }

    private static String awaitAtomControl(DbStore store,Field173NativeEvidence.Checks checks,String learner)
            throws Exception {
        long end=SystemClock.elapsedRealtime()+160_000L;
        String latestState="";
        while(SystemClock.elapsedRealtime()<end){
            ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(850);
            try {
                ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+850_000_000L);
            } catch(ResearchWorkBudgetR927.Yield slice){
                // A cooperative yield can occur in a separate maintenance
                // slot after the model page commits. Re-read the actual
                // task below. Keep the original overall deadline and budget.
                if(Thread.currentThread().isInterrupted()||
                        !"E02A_RESEARCH_YIELD:MONOTONIC_SLICE_EXHAUSTED".equals(slice.getMessage()))throw slice;
                System.out.println("R35_CONTROL_SLICE_RETURN "+learner+" "+slice.getMessage());
            } finally {
                ResearchWorkBudgetR927.leave(scope);
            }
            try(Cursor row=store.readable().rawQuery("SELECT f.structural_hash,f.trained_until_issue,f.created_issue,"
                    +"d.receipt_hash FROM "+ResearchEvaluationRunR967.EVAL+" f"
                    +" JOIN r952_artifact a ON a.artifact_hash=f.source_artifact"
                    +" JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash WHERE f.learner_id=?",
                    new String[]{learner})){
                if(row.moveToFirst()){
                    String frozen=row.getString(0),receipt=row.getString(3);
                    checks.require(row.getString(1).compareTo(row.getString(2))<0&&receipt.matches("[a-f0-9]{64}"),
                            "the original development receipt is bound to a prospectively frozen model");
                    checks.require(!row.moveToNext(),"one actual frozen registration per control");
                    return frozen;
                }
            }
            try(Cursor row=store.readable().rawQuery("SELECT kind,status,last_error FROM "+ResearchTaskQueueR967.TABLE
                    +" WHERE candidate_id=? ORDER BY kind",new String[]{learner})){
                StringBuilder state=new StringBuilder();
                while(row.moveToNext())state.append(row.getString(0)).append(':').append(row.getString(1))
                        .append(':').append(row.getString(2)).append('|');
                latestState=state.toString();
            }
            if(latestState.contains("FAILED_TERMINAL"))break;
            SystemClock.sleep(120);
        }
        throw new AssertionError("registered atom control did not freeze: "+latestState);
    }

    private static void appendPeerDevelopmentHistory(DbStore store,Field173NativeEvidence.Checks checks,int missing)
            throws Exception {
        Models.Draw head=store.getLatestDraw();
        checks.require(head!=null&&head.isValid(),"original development head");
        long spacing=(System.currentTimeMillis()-1_000L-head.openTime)/(missing+1);
        checks.require(spacing>100L,"fixture adds ordered observations after the original history");
        List<Models.Draw> extension=new ArrayList<>(missing);
        String issue=head.issue;
        for(int i=1;i<=missing;i++){
            issue=TargetIssueResolver.next(issue).targetIssue;
            Models.Draw next=draw(issue,520+i);
            next.openTime=head.openTime+i*spacing;
            next.fetchTime=next.openTime+100L;
            extension.add(next);
        }
        checks.equal(missing,R344B05CheckpointNativeTest.saveHistory(store,extension),
                "original draw owner commits all missing development history");
        checks.equal(issue,store.getLatestDrawIssue(),"reopen the contiguous development boundary");
        checks.record("peerHistoryAppended",missing);
    }

    @FunctionalInterface
    private interface AfterFreeze {
        void verify(DbStore store,Field173NativeEvidence.Checks checks) throws Exception;
    }

    private void proveCreatedFamily(AfterFreeze afterFreeze) throws Exception {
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
                if (afterFreeze!=null) afterFreeze.verify(store,checks);
                database(checks, store.readable(), store.getLatestDrawIssue());
            } finally {
                store.close();
            }
        });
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

    @Test public void learnedFamilyRollsAfterAnOwnedPredictAndSettleCycle() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = open(app);
            try {
                String learner = provisionIndependentLinear(store, checks);
                finishIndependentLinear(store, checks, learner);
                verifyRollingAfterOwnedSettlement(store, learner, checks);
                database(checks, store.readable(), store.getLatestDrawIssue());
            } finally { store.close(); }
        });
    }

    private static String provisionIndependentLinear(DbStore store, Field173NativeEvidence.Checks checks) throws Exception {
        SQLiteDatabase db = store.readable();
        long catalogDeadline = System.nanoTime() + 180_000_000_000L;
        while (!AtomCatalogImportCP12.completeCP12(db)) {
            checks.require(System.nanoTime() < catalogDeadline, "Verified atom catalog before registration");
            R344B05CheckpointNativeTest.drainWriter(store);
            AtomCatalogImportCP12.drainOneCP12(store, catalogDeadline);
        }
        long catalogEnd = SystemClock.elapsedRealtime()+240_000L;
        while (ModernSeedFactoryCP12.verifiedMaterializedCountR343(db) == 0
                || R343RollingNativeTest.scalar(db,"SELECT count(*) FROM research_molecule_seed_v2"
                    + " WHERE state='VALIDATED' AND position=1",null)==0L) {
            checks.require(SystemClock.elapsedRealtime()<catalogEnd,"Verified catalog must materialize a real seed");
            R344B05CheckpointNativeTest.drainWriter(store);
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("CP12_FAMILY_WHEEL", writer -> {
                writer.execSQL("UPDATE " + ModernFamilyFactoryCP12.WHEEL + " SET next_family=? WHERE singleton=1",
                        new Object[]{CandidateAstR952.Family.EXPERT.ordinal()});
                return 0;
            });
            ModernSeedFactoryCP12.maintain(store,System.nanoTime()+850_000_000L);
        }
        List<Models.Draw> history = new ArrayList<>();
        long first = TargetIssueResolver.sequenceOrdinalSU1("202611270001");
        long latest = System.currentTimeMillis() - 6000L;
        for (int i = 0; i < 1050; i++) {
            Models.Draw draw = draw(TargetIssueResolver.fromSequenceOrdinalSU1(first + i), i);
            draw.openTime = latest - 60_000L * (1049 - i);
            draw.fetchTime = draw.openTime + 100L;
            history.add(draw);
        }
        checks.equal(history.size(), R344B05CheckpointNativeTest.saveHistory(store, history), "Persist chronological canonical inputs");
        for (int page=0;page<4;page++) {
            R344B05CheckpointNativeTest.drainWriter(store);
            SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,500);
        }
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
            R344B05CheckpointNativeTest.drainWriter(store);
            store.setState("cp11_training_subslot", "1");
            ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(1700);
            try { ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+1_700_000_000L); }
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

    static void verifyRollingAfterOwnedSettlement(DbStore store, String learner,
                                                           Field173NativeEvidence.Checks checks) throws Exception {
        String target = com.ethk3.novaonepro.ShadowCycleAndroidTest.settleNextEngineeringShadowAfterLearning(store);
        SQLiteDatabase db = store.readable();
        long deadline = SystemClock.elapsedRealtime() + 300_000L;
        String progress = "";
        while (SystemClock.elapsedRealtime() < deadline) {
            R344B05CheckpointNativeTest.drainWriter(store);
            ResearchWorkBudgetR927.Scope scope = ResearchWorkBudgetR927.enter(1700);
            try { ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store, System.nanoTime() + 1_700_000_000L); }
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
        String published = "SELECT p.frozen_id,p.publication_json,p.publication_hash,p.model_hash,"
                + "v.model_hash,p.input_hash,v.input_hash,p.training_receipt_hash,v.receipt_hash"
                + " FROM " + RollingFrozenPublisherR343.TABLE + " p JOIN " + RollingLearnerR343.VERSION
                + " v ON v.version_id=p.version_id JOIN " + ResearchEvaluationRunR967.EVAL
                + " f ON f.candidate_id=p.frozen_id AND f.model_hash=p.model_hash"
                + " WHERE p.learner_id=? AND v.cutoff_issue=?";
        long freezeEnd = SystemClock.elapsedRealtime() + 180_000L;
        while (true) {
            try (Cursor row = db.rawQuery(published, new String[]{learner, target})) {
                if (row.moveToFirst()) {
                    checks.equal(hash(row.getString(1)), row.getString(2), "Immutable publication original");
                    for (int i = 3; i < 9; i += 2)
                        checks.equal(row.getString(i), row.getString(i + 1), "Reopened frozen source binding");
                    checks.record("frozenEvaluation", row.getString(0));
                    checks.record("publicationHash", row.getString(2));
                    checks.require(!row.moveToNext(), "Single frozen publication for the rolling version");
                    break;
                }
            }
            checks.require(SystemClock.elapsedRealtime() < freezeEnd, "Original frozen publisher must finish");
            R344B05CheckpointNativeTest.drainWriter(store);
            RollingFrozenPublisherR343.drainOne(store, System.nanoTime() + 1_700_000_000L);
            SystemClock.sleep(100);
        }
    }

    private static final String ROLL_SNAPSHOT = "r344_b07_version";

    private static org.json.JSONObject snapshot(DbStore store) throws Exception {
        String sql = "SELECT v.version_id,v.candidate_id,v.protocol_hash,v.input_hash,v.state,v.next_index,v.prefix_hash,"
                + "v.checkpoint_generation,v.checkpoint_hash,v.model_hash,v.receipt_hash,v.optimizer_steps,v.receipt_json,"
                + "t.task_id,t.generation,t.cursor,t.lease_owner,t.status FROM " + RollingLearnerR343.VERSION
                + " v JOIN " + ResearchTaskQueueR967.TABLE + " t ON t.authority_ref=v.version_id AND t.kind=? WHERE v.version_id=?";
        try (Cursor c = store.readable().rawQuery(sql, new String[]{RollingLearnerR343.KIND,store.getState(ROLL_SNAPSHOT,"")})) {
            if (!c.moveToFirst()) throw new AssertionError("Original rolling task and version not found");
            org.json.JSONObject out = new org.json.JSONObject();
            for (int i = 0; i < c.getColumnCount(); i++) {
                out.put(c.getColumnName(i), c.getType(i)==Cursor.FIELD_TYPE_INTEGER ? (Object)c.getLong(i) : c.getString(i));
            }
            out.put("pid",android.os.Process.myPid());
            out.put("featureRows",R343RollingNativeTest.scalar(store.readable(),"SELECT count(*) FROM "
                    + RollingLearnerR343.FEATURE + " WHERE version_id=?",new String[]{c.getString(0)}));
            return out;
        }
    }

    private static void rollingTick(DbStore store) {
        R344B05CheckpointNativeTest.drainWriter(store);
        ResearchWorkBudgetR927.Scope budget = ResearchWorkBudgetR927.enter(1300);
        try { RollingLearnerR343.drainOne(store, System.nanoTime()+1_300_000_000L); }
        finally { ResearchWorkBudgetR927.leave(budget); }
        SystemClock.sleep(260L);
    }

    @Test public void prepareIdenticalRollingRecoveryInputs() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = open(app);
            try {
                String learner = provisionIndependentLinear(store, checks);
                finishIndependentLinear(store, checks, learner);
                String target = com.ethk3.novaonepro.ShadowCycleAndroidTest.settleNextEngineeringShadowAfterLearning(store);
                SQLiteDatabase db = store.readable();
                long end = SystemClock.elapsedRealtime()+180_000L;
                for (;;) {
                    try (Cursor c = db.rawQuery("SELECT version_id,state,next_index FROM " + RollingLearnerR343.VERSION
                            + " WHERE candidate_id=? AND cutoff_issue=?",new String[]{learner,target})) {
                        if (c.moveToFirst()) {
                            checks.equal("FEATURES",c.getString(1),"Prepared rolling version at the durable feature boundary");
                            checks.equal(0,c.getInt(2),"Initial feature prefix is empty");
                            store.setState(ROLL_SNAPSHOT,c.getString(0));
                            break;
                        }
                    }
                    checks.require(SystemClock.elapsedRealtime()<end,"Same learner must bind the completed settlement");
                    rollingTick(store);
                }
                // Replaying the exact observation verifies the existing event. Altering its draw must fail.
                String settlement;
                long completed;
                try (Cursor c=db.rawQuery("SELECT settlement_hash,completed_at FROM "+RollingLearnerR343.EVENT+" WHERE target_issue=?",
                        new String[]{target})) {
                    checks.require(c.moveToFirst(),"Original completed event");
                    settlement=c.getString(0); completed=c.getLong(1);
                }
                Models.Draw observed=store.getDrawByIssue(target);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B07_REPEAT_EVENT",tx->{
                    RollingLearnerR343.settled(tx,observed,settlement,completed);
                    return 0;
                });
                checks.equal(1L,R343RollingNativeTest.scalar(db,"SELECT count(*) FROM "+RollingLearnerR343.EVENT+" WHERE target_issue=?",new String[]{target}),"Repeat produced one event");
                int tmp=observed.numbers[0];observed.numbers[0]=observed.numbers[1];observed.numbers[1]=tmp;
                try {
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B07_CHANGED_EVENT",tx->{
                        RollingLearnerR343.settled(tx,observed,settlement,completed);return 0;
                    });
                    throw new AssertionError("Changed observation should fail");
                } catch (RuntimeException expected) {
                    Throwable cause=expected;
                    while(cause!=null&&!String.valueOf(cause.getMessage()).contains("ROLLING_EVENT_REPLAY_DRIFT"))cause=cause.getCause();
                    checks.require(cause!=null,"Same-issue different hash must trigger the original drift refusal");
                    checks.record("changedDraw",cause.getMessage());
                }
                String version=store.getState(ROLL_SNAPSHOT,"");
                String rejected=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B07_PRIOR_ROLLING_LEASE",tx->{
                    ResearchTaskQueueR967.Lease first=ResearchTaskQueueR967.claimFor(tx,RollingLearnerR343.KIND,version,System.currentTimeMillis());
                    if(first==null || !ResearchTaskQueueR967.yield(tx,first,first.cursor,"B07_ENGINEERING_YIELD",0))throw new AssertionError("First original claim");
                    ResearchTaskQueueR967.Lease second=ResearchTaskQueueR967.claimFor(tx,RollingLearnerR343.KIND,version,System.currentTimeMillis());
                    if(second==null || first.generation>=second.generation)throw new AssertionError("Reclaimed queue generation");
                    String reason;
                    try{ResearchTaskQueueR967.complete(tx,first,hash("late writer"));throw new AssertionError("Stale owner completed");}
                    catch(IllegalStateException stale){reason=stale.getMessage();}
                    if(!ResearchTaskQueueR967.owns(tx,second) || !ResearchTaskQueueR967.yield(tx,second,second.cursor,"B07_RELEASE_VALID_LEASE",0))
                        throw new AssertionError("Late owner changed the new claim");
                    return reason;
                });
                checks.equal("R967_STALE_TASK_LEASE",rejected,"Previous generation cannot commit");
                checks.record("staleLease",rejected);
                checks.record("initial",snapshot(store));
                database(checks,db,target);
            } finally { store.close(); }
        });
    }

    /** Copy only the closed engineering input before either run consumes it. Both tasks retain their original identities. */
    @Test public void cloneClosedRollingControlInput() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            String source=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("b07ControlSource","");
            String target=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("r30Sandbox","");
            checks.require(source.matches("R344-b07-roll-[a-f0-9]{32}") && target.equals(source+"-control"),
                    "Source and target must be separate isolated rolling test scopes");
            java.nio.file.Path dest=new java.io.File(app.getApplicationInfo().dataDir).getCanonicalFile().toPath();
            java.nio.file.Path base=dest.getParent().getParent();
            checks.equal("r30-instrumentation",base.getFileName().toString(),"Test-scoped root");
            java.nio.file.Path old=base.resolve(source).resolve(app.getPackageName());
            int files=copyClosedRollingInput(old,dest);
            DbStore store=open(app);
            try {
                checks.require(files>0,"Read actual closed input files");
                checks.record("initial",snapshot(store));
                checks.record("files",files);
                database(checks,store.readable(),store.getLatestDrawIssue());
            } finally {store.close();}
        });
    }

    static int copyClosedRollingInput(Path source,Path target) throws Exception {
        Path database=source.resolve("databases").resolve(AppConfig.DB_NAME);
        Path copy=target.resolve("databases").resolve(AppConfig.DB_NAME);
        copyRollingFile(database,copy);
        int files=1;
        for(String suffix:new String[]{"-wal","-journal"}) {
            Path sidecar=database.resolveSibling(AppConfig.DB_NAME+suffix);
            if(Files.exists(sidecar,LinkOption.NOFOLLOW_LINKS)) {
                copyRollingFile(sidecar,copy.resolveSibling(AppConfig.DB_NAME+suffix));
                files++;
            }
        }
        // DbStore.researchInputRootCP11 owns the immutable input and bound-feature files.
        Path cas=source.resolve("files/research-input-v2");
        if(!Files.isDirectory(cas,LinkOption.NOFOLLOW_LINKS)) throw new java.io.IOException("Missing training input directory");
        try(DirectoryStream<Path> entries=Files.newDirectoryStream(cas)) {
            for(Path item:entries) {
                String name=item.getFileName().toString();
                if(!name.matches("[0-9a-f]{64}\\.(scdev|scbind)")) continue;
                Path to=target.resolve("files/research-input-v2").resolve(name);
                copyRollingFile(item,to);
                TrainingCasCP12.verify(to.toFile(),name.substring(0,64));
                files++;
            }
        }
        return files;
    }

    private static void copyRollingFile(Path from,Path to) throws Exception {
        if(!Files.isRegularFile(from,LinkOption.NOFOLLOW_LINKS)) throw new java.io.IOException("Invalid closed input "+from.getFileName());
        Files.createDirectories(to.getParent());
        String expected=DatabaseBackupManifestR926.sha256File(from.toFile());
        if(!Files.exists(to,LinkOption.NOFOLLOW_LINKS)) {
            Path staging=Files.createTempFile(to.getParent(),"rolling-input-",".tmp");
            try {
                Files.copy(from,staging,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                if(!expected.equals(DatabaseBackupManifestR926.sha256File(staging.toFile())))
                    throw new java.io.IOException("Closed input changed during copy");
                Files.move(staging,to);
            } finally {Files.deleteIfExists(staging);}
        }
        if(!Files.isRegularFile(to,LinkOption.NOFOLLOW_LINKS)
                || !expected.equals(DatabaseBackupManifestR926.sha256File(to.toFile())))
            throw new java.io.IOException("Conflicting closed input "+to.getFileName());
    }

    private static final String FAULT_TRIGGER="r344_b07_rolling_fault";

    @Test public void interruptOriginalRollingTransaction() throws Exception {
        String phase=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("b07Phase","");
        boolean feature=phase.startsWith("feature-");
        boolean committed=phase.endsWith("-committed");
        java.util.Set<String> allowed=new java.util.HashSet<>();
        for(String lane:new String[]{"feature","training"})for(String point:new String[]{"prepared","precommit","committed"})
            allowed.add(lane+"-"+point);
        if(!allowed.contains(phase))throw new AssertionError("Unknown fault boundary");
        final DbStore[] owner=new DbStore[1];
        final org.json.JSONObject[] before=new org.json.JSONObject[1];
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=open(app);owner[0]=store;
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B07_DISARM_REOPENED_FAULT",db->{db.execSQL("DROP TRIGGER IF EXISTS "+FAULT_TRIGGER);return 0;});
            long end=SystemClock.elapsedRealtime()+210_000L;
            org.json.JSONObject v=snapshot(store);
            while (!feature && "FEATURES".equals(v.getString("state")) && SystemClock.elapsedRealtime()<end) {
                rollingTick(store);v=snapshot(store);
            }
            checks.equal(feature?"FEATURES":"TRAINING",v.getString("state"),"Reopen the requested phase on the same version");
            checks.equal(v.getLong("next_index"),v.getLong("featureRows"),"Prefix and actual persisted feature pages");
            before[0]=v;
            checks.record("before",v);
            checks.record("phase",phase);
            if(committed){
                for(;;){
                    checks.require(SystemClock.elapsedRealtime()<end,"Fresh owner must commit the next rolling page");
                    rollingTick(store);
                    org.json.JSONObject now=snapshot(store);
                    String column=feature?"next_index":"checkpoint_generation";
                    if(now.getLong(column)>v.getLong(column)){
                        checks.require(now.getLong("generation")>v.getLong("generation"),"Renewed task generation");
                        checks.record("after",now);break;
                    }
                }
            }
            database(checks,store.readable(),store.getLatestDrawIssue());
        });
        DbStore store=owner[0];
        if(committed){store.close();android.os.Process.killProcess(android.os.Process.myPid());throw new AssertionError("SIGKILL returned");}
        SQLiteDatabase writer=store.coordinatorForResearchR952().writable();
        writer.setCustomScalarFunction("r344_b07_kill", state->{
            if(!writer.inTransaction())throw new AssertionError("Must be inside the real rolling writer");
            android.os.Bundle signal=new android.os.Bundle();
            signal.putString("b07RollingFault",state);
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(63,signal);
            android.os.Process.killProcess(android.os.Process.myPid());
            throw new AssertionError("SIGKILL returned");
        });
        String version=before[0].getString("version_id");
        if(!version.matches("[a-f0-9]{64}"))throw new AssertionError("Invalid original rolling identity");
        String clause;
        if(feature && phase.endsWith("-prepared"))clause="BEFORE INSERT ON "+RollingLearnerR343.FEATURE;
        else if(feature)clause="AFTER UPDATE OF next_index ON "+RollingLearnerR343.VERSION;
        else clause=(phase.endsWith("-prepared")?"BEFORE":"AFTER")+" UPDATE OF checkpoint_generation ON "+RollingLearnerR343.VERSION;
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B07_ARM_ROLLING_FAULT",tx->{
            tx.execSQL("CREATE TRIGGER "+FAULT_TRIGGER+" "+clause+" WHEN NEW.version_id='"+version+"' BEGIN SELECT r344_b07_kill("
                    +"(SELECT json_object('phase','"+phase+"','task',task_id,'owner',lease_owner,'generation',generation,'pid',"+android.os.Process.myPid()+") FROM "
                    +ResearchTaskQueueR967.TABLE+" WHERE authority_ref=NEW.version_id AND kind='"+RollingLearnerR343.KIND+"')); END");
            return 0;
        });
        long end=SystemClock.elapsedRealtime()+120_000L;
        while(SystemClock.elapsedRealtime()<end)rollingTick(store);
        throw new AssertionError("Rolling writer did not reach the requested commit boundary");
    }

    @Test public void finishRollingAfterRestartOrOnContinuousControl() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=open(app);
            try {
                org.json.JSONObject before=snapshot(store);
                checks.record("before",before);
                long end=SystemClock.elapsedRealtime()+290_000L;
                org.json.JSONObject next=before;
                while(!"COMPLETE".equals(next.getString("state"))&&SystemClock.elapsedRealtime()<end){
                    rollingTick(store);next=snapshot(store);
                }
                checks.equal("COMPLETE",next.getString("state"),"Finished numerical rolling task");
                org.json.JSONObject receipt=new org.json.JSONObject(next.getString("receipt_json"));
                checks.equal(120,receipt.getInt("validationN"),"Exact validation tape");
                checks.equal(0,receipt.getInt("formalFutureCount"),"No independent evaluations claimed");
                checks.require(receipt.getLong("optimizerSteps")>0,"Actual optimizer work");
                checks.equal(hash(next.getString("receipt_json")),next.getString("receipt_hash"),"Actual receipt hash");
                checks.record("end",next);
                database(checks,store.readable(),store.getLatestDrawIssue());
            } finally {store.close();}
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
