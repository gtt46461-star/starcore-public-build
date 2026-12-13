package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.LegacyTeacherOwnerR26;
import com.ethk3.novaonepro.LifecycleSchemaR31;
import com.ethk3.novaonepro.RuntimeObservationScopeR341;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

/** R344-033 and R344-035. Synthetic input is confined to the signed instrumentation sandbox. */
@RunWith(AndroidJUnit4.class)
public final class R344B07EvolutionNativeTest {
    private static final String OP = "B07_TYPED_DEVELOPMENT";

    private static void commit(DbStore store, ResearchWriteQueueR27.Batch batch) {
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(OP, db -> {
            ResearchWriteQueueR27.execute(db, batch, OP);
            return 0;
        });
    }

    private static EvalContextR27 input(DbStore store, String first, long seed) {
        ReplayDatasetR27 source = ReplayDatasetR27.synthetic(300, seed, new int[0]);
        long start = TargetIssueResolver.sequenceOrdinalSU1(first);
        List<ReplayDatasetR27.Row> rows = new ArrayList<>();
        for (int i = 0; i < source.size(); i++) {
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(start + i),
                    start + i, source.draws[i]));
        }
        ReplayDatasetR27 data = ReplayDatasetR27.of(rows);
        ResearchWriteQueueR27.Batch batch = new ResearchWriteQueueR27.Batch();
        ResearchInputPinR30R1.append(batch, data, SchemaR27.liveSourceRevision(store.readable()), System.currentTimeMillis());
        commit(store, batch);
        return new EvalContextR27(new FeatureCacheR27(data), SplitR27.of(data, null), null);
    }

    private static PolicySpecR27 donor(String ast) {
        return new PolicySpecR27(PolicyAstR27.parse(ast), 1, PolicySpecR27.Rule.QUANTILE, 0d, .15d, 1d,
                true, .01d, .01d, IdeaFamilyR27.meta("I09", OP, 1, 344033L, "Engineering donor"));
    }

    // Original eligible donor outcomes are controlled here. The transferred child's score is computed by replay.
    private static ReplayScoreR27 donorFixture(String role) {
        ReplayEvaluatorR27.Trace trace = new ReplayEvaluatorR27.Trace(40, 0, 40, 1, 1d);
        for (int i = 0; i < 40; i++) {
            trace.skipped[i] = false;
            trace.act[i] = true;
            trace.hit[i] = (byte) (i % 2);
            trace.pHit[i] = .3;
            trace.pActual[i] = .1;
            trace.u[i] = .2;
        }
        return ReplayScoreR27.of(role, trace, 0, 40);
    }

    private static void initialize(DbStore store) {
        Field173NativeEvidence.prepareResearchSchema(store);
        DatabaseCoordinator.WriteContext migration = DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION, OP + "_SCHEMA");
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration, db -> {
            RuntimeSchemaR26.ensure(db);
            SchemaR27.ensure(db);
            return 0;
        });
        for (int i = 0; i < AtomPublicationStoreR31.ruleDdlR342().length + 3; i++) {
            boolean ready = store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration,
                    db -> LifecycleSchemaR31.advanceTypedRuleWithinMigrationR342(db).ready);
            if (ready) return;
        }
        throw new AssertionError("Typed rule schema did not finish its original migration");
    }

    private static Map<?,?> stages(SQLiteDatabase db) {
        return (Map<?,?>)ResearchConsumptionStoreR31.typedRuleReportR343(db).get("stages");
    }

    private static Object count(Map<?,?> stages, String name) {
        return ((Map<?,?>)stages.get(name)).get("count");
    }

    @Test public void transfersObservedRuleAndReopensTheBornChildAndScore() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                initialize(store);
                SQLiteDatabase db = store.readable();
                try (EvalContextR27 discovery = input(store, "202611240001", 344033L);
                     EvalContextR27 later = input(store, "202611250001", 344034L)) {
                    PolicySpecR27 first = donor("(add (zscore (freq 1 8)) (zscore (trans1)))");
                    PolicySpecR27 second = donor("(add (zscore (freqnb 1 32)) (zscore (trans2)))");
                    PolicySpecR27 incompatible = donor("(zscore (freq 1 8))");
                    StoreR27.EvolutionSink scores = new StoreR27.EvolutionSink(OP, discovery.data.issues[0]);
                    for (PolicySpecR27 p : new PolicySpecR27[]{first, second, incompatible}) {
                        scores.policy(p, "ACTIVE", OP, 1, discovery.data.datasetHash);
                        scores.score(p.policyHash(), discovery.data.datasetHash, donorFixture(SplitR27.HOLDOUT));
                    }
                    commit(store, scores.batch);
                    checks.equal(null, count(stages(db), "eligibleDonorPairs"), "Unobserved donor pairs stay unknown");
                    checks.equal(null, AtomPublicationStoreR31.prepareRuleR342(db, discovery), "Holdout scores cannot be donors");
                    scores = new StoreR27.EvolutionSink(OP, discovery.data.issues[0]);
                    for (PolicySpecR27 p : new PolicySpecR27[]{first, second, incompatible}) {
                        scores.score(p.policyHash(), discovery.data.datasetHash, donorFixture(SplitR27.SELECT));
                    }
                    commit(store, scores.batch);
                    for (int pulse = 0; pulse < 3; pulse++) {
                        AtomPublicationStoreR31.RuleScan scan = AtomPublicationStoreR31.scanRules(db, discovery, true);
                        checks.require(scan != null, "Exact pinned discovery input reopened");
                        if (scan.attempts.isEmpty()) break;
                        commit(store, AtomPublicationStoreR31.prepareRuleWrite(scan));
                    }
                    checks.equal(3L, count(stages(db), "eligibleDonorPairs"), "All three original pairs were examined once");
                    checks.equal(2L, count(stages(db), "incompatibleTypedSlotPairs"), "Two incompatible root operators retained");
                    checks.require(AtomPublicationStoreR31.scanRules(db, discovery, true).attempts.isEmpty(), "Repeat skips identical proofs");
                    checks.require(ResearchContextR30R1.read(db, discovery).proposeRuleR342(discovery, 2, 2).isEmpty(),
                            "Discovery dataset cannot consume its own rule");
                    ResearchContextR30R1 research = ResearchContextR30R1.read(db, later);
                    List<PolicySpecR27> variants = research.proposeRuleR342(later, 2, 2);
                    checks.equal(2, variants.size(), "Two distinct crossed structures");
                    ResearchWriteQueueR27.Batch stage = new ResearchWriteQueueR27.Batch();
                    research.appendBudgetReceipt(stage, 2, later.data.ordinals[later.split.selectFrom],
                            later.data.ordinals[later.split.selectTo - 1]);
                    BirthGateR27 gate = new BirthGateR27(later.cache, later.split.selectTo);
                    List<String> proposals = new ArrayList<>();
                    for (PolicySpecR27 child : variants) {
                        BirthGateR27.Verdict verdict = gate.checkCandidate(child);
                        checks.require(verdict.ok, "Child must pass the original gate: " + verdict.code() + " " + verdict.detail);
                        gate.register(child, verdict.signature);
                        proposals.add(research.stageBoundR31(stage, child, later, 1, System.currentTimeMillis()));
                    }
                    commit(store, stage);
                    checks.equal(2L, count(stages(db), "rawChildProposals"), "Read back pre-selection generator output");
                    checks.equal(0L, count(stages(db), "exactConsumedChildren"), "Staged proposals alone grant no use");
                    List<Object> originals = new ArrayList<>();
                    for (int i = 0; i < variants.size(); i++) {
                        PolicySpecR27 child = variants.get(i);
                        String proposal = proposals.get(i);
                        StoreR27.EvolutionSink born = new StoreR27.EvolutionSink(OP, later.data.issues[0]);
                        born.policy(child, "BORN", OP, 2, later.data.datasetHash);
                        ResearchStoreR30R1.consume(born.batch, proposal, child.policyHash(), 2,
                                "ORIGINAL_BIRTH_GATE_R30_REPAIR1", System.currentTimeMillis());
                        commit(store, born.batch);
                        ReplayScoreR27 replay = ReplayEvaluatorR27.evaluate(child, later, SplitR27.SELECT, 1d, null);
                        StoreR27.EvolutionSink scored = new StoreR27.EvolutionSink(OP, later.data.issues[0]);
                        scored.score(child.policyHash(), later.data.datasetHash, replay);
                        commit(store, scored.batch);
                        try (Cursor row = db.rawQuery("SELECT rule_id,source_run,receipt_hash FROM r342_typed_generation_rule_use WHERE proposal_id=? AND child_hash=? AND dataset_hash=?",
                                new String[]{proposal, child.policyHash(), later.data.datasetHash})) {
                            checks.require(row.moveToFirst(), "Persisted original consumption identity");
                            Map<String,Object> original = new HashMap<>();
                            original.put("rule", row.getString(0));
                            original.put("sourceRun", row.getString(1));
                            original.put("useReceipt", row.getString(2));
                            original.put("proposal", proposal);
                            original.put("child", child.policyHash());
                            original.put("structure", FormulaIdentityR341.structure(child));
                            original.put("developmentScore", replay.json());
                            originals.add(original);
                        }
                    }
                    Map<?,?> observed = stages(db);
                    checks.equal(2L, count(observed, "exactConsumedChildren"), "Original BORN receipts joined to both actual uses");
                    checks.equal(2L, count(observed, "childrenWithRetainedDevScores"), "Both children join actual later development scores");
                    checks.equal(null, count(observed, "independentFutureResults"), "No independent Future evidence");
                    checks.record("donorDataset", discovery.data.datasetHash);
                    checks.record("targetDataset", later.data.datasetHash);
                    checks.record("children", originals);
                    checks.record("stages", observed);
                    checks.database("ENGINEERING_SYNTHETIC", later.data.issues[later.split.selectTo-1],
                            later.data.ordinals[later.split.selectTo-1], RuntimeObservationScopeR341.databaseIdentity(db));
                }
            } finally { store.close(); }
        });
    }

    @Test public void originalTeacherTrainsAndRejectsWrongDependenciesAndLateInputs() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            checks.equal("F23_ORIGINAL_TEACHER_NOT_BOUND", FamilyRegistryR26.originalTeacherDependencyR344(
                    Collections.emptyMap()), "Missing teacher has a precise dependency");
            long[] issues = new long[45], open = new long[45], available = new long[45];
            int[][] draws = new int[45][10];
            for (int i = 0; i < issues.length; i++) {
                issues[i] = 202610270001L + i;
                open[i] = 1793059200000L + i * 60000L;
                available[i] = open[i] + 1L;
                for (int pos = 0; pos < 10; pos++) draws[i][pos] = (i + pos) % 10 + 1;
            }
            FamilyRegistryR26.AcceptanceR31 independent = FamilyRegistryR26.acceptR31("F01", draws);
            checks.require(independent.executed(), independent.reason);
            LegacyTeacherOwnerR26.register(app);
            Map<String,String> binding = FamilyRegistryR26.legacyBinding();
            checks.equal("", FamilyRegistryR26.originalTeacherDependencyR344(binding), "Official archived bytes, teacher, ABI and state");
            ModelGenomeSU2 born = FamilyRegistryR26.genome("F23").bindBirth(StatsR27.sha256("frozen numerical research input"), 123L);
            checks.require(born.members.get(0).params.containsKey("_birth_snapshot"),"Teacher-bound candidate retains its own birth metadata");
            checks.equal("",FamilyRegistryR26.originalTeacherDependencyR344(born.members.get(0).params),"Birth metadata preserves the original teacher identity");
            String[][] faults = {{"abi","F23_BINDING_ABI"},{"scope","F23_BINDING_ROLE"},
                    {"asset","F23_ORIGINAL_ARCHIVE_SHA256"},{"teacher","F23_ORIGINAL_TEACHER_HASH"},
                    {"state","F23_ORIGINAL_STATE_DIGEST"}};
            Map<String,String> rejections = new HashMap<>();
            for (String[] fault : faults) {
                Map<String,String> invalid = new HashMap<>(binding);
                invalid.put(fault[0], StatsR27.sha256("unrelated model"));
                String rejection = FamilyRegistryR26.originalTeacherDependencyR344(invalid);
                checks.equal(fault[1], rejection, "Reject mismatched " + fault[0]);
                rejections.put(fault[0], rejection);
            }
            OnlineModelsSU2.Model model = FamilyRegistryR26.build("F23");
            Map<String,Object> audit;
            try {
                LegacyTeacherOwnerR26.enter(issues, open, available, draws, 40);
                audit = LegacyTeacherOwnerR26.auditCurrentFrame();
                checks.equal("ORIGINAL_VM_EXECUTED", audit.get("availability"), "Original archived teacher executed");
                checks.equal(binding.get("state"), audit.get("originalStateDigest"), "Original state bytes");
                checks.equal(FamilyRegistryR26.originalTeacherEvidenceR344(binding).get("trainedThrough"),
                        audit.get("trainedUntil"), "Original training cutoff is retained");
                model.update(draws[40]);
            } finally { LegacyTeacherOwnerR26.leave(); }
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            model.write(new java.io.DataOutputStream(bytes));
            OnlineModelsSU2.Model reopened = FamilyRegistryR26.build("F23");
            reopened.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray())));
            checks.equal(1L, ((TrainingDiagnosticsR26)reopened).completedTrainingUpdates(), "Original student checkpoint reopened");
            available[39] = open[40] + 1L;
            try {
                LegacyTeacherOwnerR26.enter(issues, open, available, draws, 40);
                checks.equal("INSUFFICIENT_CAUSAL_INPUT", LegacyTeacherOwnerR26.auditCurrentFrame().get("availability"),
                        "Later available draw cannot participate in teacher input");
            } finally { LegacyTeacherOwnerR26.leave(); }
            List<Object> definitions = new ArrayList<>();
            for (CapabilityRegistryR30.Definition d : CapabilityRegistryR30.all()) definitions.add(d.json());
            Map<String,Object> data = Collections.singletonMap("capabilities", definitions);
            Map<String,Object> index = ReportObjectIndexR30.buildProductionR31(Collections.emptyMap(), Collections.emptyMap(), data);
            List<?> objects = (List<?>)((Map<?,?>)index.get("capabilities")).get("objects");
            checks.equal(82, objects.size(), "Production index contains all registered capabilities");
            int observedTraining = 0;
            java.util.Set<Object> identities = new java.util.HashSet<>();
            for (Object o : objects) {
                Map<?,?> row = (Map<?,?>)o;
                checks.require(identities.add(row.get("objectId")), "Unique capability identity");
                Map<?,?> stages = (Map<?,?>)row.get("capabilityStagesR344");
                for (String stage : new String[]{"defined","callable","inputReady","trained","artifact","consumed","effectiveness"})
                    checks.require(stages.containsKey(stage), "Explicit capability stage " + stage);
                if (Boolean.TRUE.equals(stages.get("trained"))) observedTraining++;
                checks.equal(null, stages.get("effectiveness"), "A definition cannot establish a natural effect");
            }
            checks.equal(0, observedTraining, "All static definitions still lack their runtime originals in this report input");
            checks.record("binding", binding);
            checks.record("teacherAudit", audit);
            checks.record("inputRejections", rejections);
            checks.record("independentKernelState", independent.stateSha256);
            checks.record("studentCheckpoint", LiveStateR26.hash(bytes.toByteArray()));
            checks.record("capabilities", identities.size());
            checks.record("staticTraining", observedTraining);
            checks.noDatabase("ENGINEERING_SYNTHETIC", "Instrumented original asset VM, temporal frame and model serialization");
        });
    }
    @Test public void foundryReopensModelBoundToTheOriginalTeacherCheckpoint() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                initialize(store);
                LegacyTeacherOwnerR26.registerRuntimeR24(store);
                RuntimeCoordinatorR26.Claim claim = new RuntimeCoordinatorR26.Claim("b07-engineering-foundry","B07_ENG",1,0);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"B07_FOUNDRY_SCHEMA"),db->{
                    com.ethk3.novaonepro.R31FixtureSchemaOwners.installSu1WithinWriterR31(db);
                    StrategySchemaSU2.ensure(db);
                    HypothesisStoreR31.installWithinMigrationR31(db);
                    for(String ddl:ColdRebirthSchemaR34.DDL)db.execSQL(ddl);
                    long now=System.currentTimeMillis();
                    String boot=IssueTimelineWriterR30.bootId();
                    db.execSQL("INSERT INTO r26_session VALUES('B07_ENG',1,?,'RUNNING',?,0)",new Object[]{boot,now});
                    db.execSQL("INSERT INTO r26_task(task_id,lane,mechanism,fence,lease_until,owner,status) VALUES(?,'P2','test',1,?,'B07_ENG','RUNNING')",
                            new Object[]{claim.task,now+600000});
                    db.execSQL("INSERT INTO r31_task_lease VALUES(?,'B07_ENG',1,?,?,0)",
                            new Object[]{claim.task,boot,android.os.SystemClock.elapsedRealtime()+600000L});
                    RuntimeCoordinatorR26.requireFence(db,claim);
                    return 0;
                });
                List<com.ethk3.novaonepro.Models.Draw> rows=new ArrayList<>();
                long latest=System.currentTimeMillis()-5000;
                long first=TargetIssueResolver.sequenceOrdinalSU1("202610270001");
                for(int i=0;i<80;i++){
                    com.ethk3.novaonepro.Models.Draw draw=new com.ethk3.novaonepro.Models.Draw();
                    draw.issue=TargetIssueResolver.fromSequenceOrdinalSU1(first+i);
                    draw.openTime=latest-(79-i)*60_000L;draw.fetchTime=draw.openTime+100L;draw.numbers=new int[10];
                    for(int pos=0;pos<10;pos++)draw.numbers[pos]=(i+pos)%10+1;
                    rows.add(draw);
                }
                checks.equal(rows.size(),com.ethk3.novaonepro.R344B05CheckpointNativeTest.saveHistory(store,rows),"Original research input");
                FoundryCampaignR26.Snapshot original=FoundryCampaignR26.capture(store);
                checks.require(original!=null,"Original history capture");
                byte[] bytes=original.encode();
                String source=LiveStateR26.hash(bytes), campaign="B07_ENG:"+source;
                ModelGenomeSU2 model=FamilyRegistryR26.genome("F23").bindBirth(source,original.through);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B07_ENGINEERING_FOUNDRY_INPUT",db->{
                    db.execSQL("INSERT INTO r26_foundry VALUES(?,?,?,?,'RUNNING',?,?,?)",new Object[]{campaign,source,original.through,
                            bytes,System.currentTimeMillis(),com.ethk3.novaonepro.ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256,original.ordinal[0]});
                    db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,cursor,state_hash,checkpoint_hash,status,operation,service_cpu_ms) VALUES(?,?,?,0,'',?,'READY','REGISTERED_SEED',0)",
                            new Object[]{campaign,model.key(),model.text(),"B07_ENG:"+model.key()});
                    return 0;
                });
                SQLiteDatabase db=store.readable();
                long until=android.os.SystemClock.elapsedRealtime()+360_000L;
                while(android.database.DatabaseUtils.longForQuery(db,"SELECT cursor FROM r26_candidate WHERE policy_hash=?",
                        new String[]{model.key()})<40){
                    checks.require(android.os.SystemClock.elapsedRealtime()<until,"F23 must commit samples after causal VM warmup");
                    com.ethk3.novaonepro.R344B05CheckpointNativeTest.drainWriter(store);
                    FoundryCampaignR26.step(store,()->claim,new BudgetTokenSU1(30_000,100_000_000,()->false));
                }
                try(Cursor c=db.rawQuery("SELECT c.cursor,c.state,c.state_hash,c.checkpoint_hash,s.source_hash,s.batch_checkpoint,s.kernel_update"
                        +" FROM r26_candidate c JOIN r26_training_step s ON s.policy_hash=c.policy_hash AND s.batch_checkpoint=c.checkpoint_hash"
                        +" JOIN r26_checkpoint_artifact a ON a.checkpoint_hash=s.batch_checkpoint AND a.policy_hash=c.policy_hash"
                        +" WHERE c.policy_hash=? ORDER BY s.kernel_update DESC LIMIT 1",new String[]{model.key()})){
                    checks.require(c.moveToFirst(),"The original candidate, training step and retained checkpoint join");
                    LiveStateR26 restored=LiveStateR26.decode(model.text(),CheckpointArtifactsR26.resolve(store,c.getBlob(1)),c.getString(2));
                    OnlineModelsSU2.Model student=restored.hub.models.values().iterator().next();
                    checks.require(student instanceof DistillationFamilyR26,"Reopened exact legacy-teacher student");
                    checks.equal(c.getLong(6),((TrainingDiagnosticsR26)student).completedTrainingUpdates(),"Reopened numerical counter");
                    checks.equal(source,c.getString(4),"Actual frozen source digest");
                    checks.require(TrainingStepStoreR26.verify(db),"Durable numerical receipts validate");
                    checks.record("checkpoint",c.getString(5)); checks.record("state",c.getString(2));
                    checks.record("trainingSteps",c.getLong(6));checks.record("cursor",c.getInt(0));
                    checks.record("source",source);checks.record("student",model.key());checks.record("binding",FamilyRegistryR26.legacyBinding());
                }
                checks.database("ENGINEERING_SYNTHETIC",rows.get(rows.size()-1).issue,latest,RuntimeObservationScopeR341.databaseIdentity(db));
            } finally {store.close();}
        });
    }

}
