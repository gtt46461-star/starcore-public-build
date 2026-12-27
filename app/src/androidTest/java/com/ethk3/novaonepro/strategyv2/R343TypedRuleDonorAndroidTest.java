package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.R344B05CheckpointNativeTest;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Runs the R343-028 donor selection on the Android writer with synthetic development scores. */
@RunWith(AndroidJUnit4.class)
public final class R343TypedRuleDonorAndroidTest {
    private static final String LOOP = "R343_TYPED_RULE_DONOR_REGRESSION";

    @Test public void selectsOnlyEligiblePersistedDevelopmentDonors() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        String sandbox = InstrumentationRegistry.getArguments().getString("r30Sandbox");
        assertNotNull(sandbox);
        assertTrue(app.getApplicationInfo().dataDir.contains("/r30-instrumentation/" + sandbox + "/"));
        DbStore store = new DbStore(app);
        try {
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(LOOP, db -> {
                RuntimeSchemaR26.ensure(db);
                SchemaR27.ensure(db);
                for (String ddl : AtomPublicationStoreR31.ruleDdlR342()) db.execSQL(ddl);
                return 0;
            });
            ReplayDatasetR27 data = developmentHistory();
            SplitR27 split = SplitR27.of(data, null);
            long revision = SchemaR27.liveSourceRevision(store.readable());
            ResearchWriteQueueR27.Batch pin = new ResearchWriteQueueR27.Batch();
            ResearchInputPinR30R1.append(pin, data, revision, 1L);
            write(store, pin);
            assertEquals(revision, ResearchInputPinR30R1.admittedRevisionR341(store.readable(), data.datasetHash));
            ResearchInputPinR30R1.LoadResult admitted=ResearchInputPinR30R1.loadCurrentResult(store.readable(),data.datasetHash);
            assertEquals(ResearchInputPinR30R1.LoadState.READY,admitted.state);
            assertNotNull(admitted.pin);
            assertEquals(data.datasetHash,admitted.pin.data.datasetHash);
            assertEquals(revision,admitted.pin.revision);
            assertEquals(ResearchInputPinR30R1.LoadState.PIN_NOT_FOUND,
                    ResearchInputPinR30R1.loadCurrentResult(store.readable(),StatsR27.sha256("unknown original pin")).state);
            assertEquals(ResearchInputPinR30R1.LoadState.BAD_IDENTITY,
                    ResearchInputPinR30R1.loadCurrentResult(store.readable(),"not-a-pin").state);

            PolicySpecR27 first = policy("(add (zscore (freq 1 8)) (zscore (trans1)))");
            PolicySpecR27 second = policy("(add (zscore (freqnb 1 32)) (zscore (trans2)))");
            try (EvalContextR27 eval = new EvalContextR27(new FeatureCacheR27(data), split, null)) {
                StoreR27.EvolutionSink wrongRoles = new StoreR27.EvolutionSink(LOOP, data.issues[0]);
                wrongRoles.policy(first, "ACTIVE", LOOP, 1, data.datasetHash);
                wrongRoles.policy(second, "ACTIVE", LOOP, 1, data.datasetHash);
                wrongRoles.score(first.policyHash(), data.datasetHash, score(SplitR27.TRAIN, 40, 40, 0.2));
                wrongRoles.score(second.policyHash(), data.datasetHash, score(SplitR27.HOLDOUT, 40, 40, 0.2));
                wrongRoles.score(second.policyHash(), StatsR27.sha256("other fixture"), score(SplitR27.SELECT, 40, 40, 0.2));
                write(store, wrongRoles.batch);
                assertNull("Train, holdout and a different dataset must stay out of discovery",
                        AtomPublicationStoreR31.prepareRuleR342(store.readable(), eval));

                putScores(store, eval, first, second, 29, 29, 0.2);
                assertNull("Too few scheduled development periods", AtomPublicationStoreR31.prepareRuleR342(store.readable(), eval));
                putScores(store, eval, first, second, 30, 0, 0.2);
                assertNull("No development actions", AtomPublicationStoreR31.prepareRuleR342(store.readable(), eval));
                putScores(store, eval, first, second, 30, 30, 0.0);
                assertNull("Nonpositive lower bound", AtomPublicationStoreR31.prepareRuleR342(store.readable(), eval));
                putScores(store, eval, first, second, 30, 30, 0.2);
                assertEquals(2, eligibleScoreRows(store.readable(), data.datasetHash));
                TypedGenerationRuleR342 rule = AtomPublicationStoreR31.prepareRuleR342(store.readable(), eval);
                assertNotNull("Two eligible H_SELECT scores must be visible to the production rule owner", rule);
                assertEquals(new HashSet<>(Arrays.asList(first.policyHash(), second.policyHash())), new HashSet<>(rule.parents()));
                assertEquals(FrozenConfirmationR30.currentSemantics(), rule.abi);
                assertEquals(data.datasetHash, rule.dataset);
                assertEquals(data.ordinals[split.trainFrom], rule.from);
                assertEquals(data.ordinals[split.selectTo - 1], rule.through);
                assertEquals(revision, rule.revision);
                assertTrue(!rule.firstProof.equals(rule.secondProof));
                List<PolicySpecR27> children = rule.instantiate(StatsR27.sha256("later fixture"),
                        rule.through + 1, rule.through + 200, 2);
                assertEquals(2, children.size());
                assertTrue(!FormulaIdentityR341.structure(children.get(0)).equals(FormulaIdentityR341.structure(children.get(1))));
                TypedPageR24AndroidTest.verifyRealSelection(store,rule);
            }
        } finally {
            store.close();
        }
    }

    private static final String DATASET_TASK = "r27-replay-dataset";
    private static final String EVOLUTION_TASK = "r27-evolution";
    static final String TEST_OWNER = "B05-original-input-owner";

    @Test public void exactPinReopensAndGenerationContinuesOnTheOriginalInput() throws Exception {
        com.ethk3.novaonepro.Field173NativeEvidence.run(pinReopenR24());
    }

    public static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase pinReopenR24(){
        return pinFlowR24(false);
    }
    @Test public void resumeExactStagedDatasetAfterReopenR24()throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run(pinFlowR24(true));
    }
    public static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase pinFlowR24(boolean staged){
        return pinFlowR24(staged,false);
    }

    // A previous process may have committed step 1 and cleared only the hot
    // fixture. Do not seed another calendar or move the committed cursor.
    private static String clearedCursor(DbStore store)throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.prepareResearchSchema(store);
        SQLiteDatabase db=store.readable();
        assertEquals(0L,count(store,"SELECT count(*) FROM draws"));
        assertEquals(1L,count(store,"SELECT count(*) FROM r27_replay_dataset"));
        assertEquals(1L,count(store,"SELECT count(*) FROM r30r1_analysis_run WHERE status='INPUT_DATASET_PINNED'"));
        assertNull(ReplayDatasetBuildR341.read(db));
        EvolutionPublicationStoreR31.CursorState cursor=EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
        assertTrue(cursor.exists);
        assertEquals(2L,cursor.step);
        String snapshot=EvolutionPublicationStoreR31.resolveSnapshot(db,cursor.snapshot);
        assertEquals(cursor.dataset,new org.json.JSONObject(snapshot).getString("datasetHash"));
        return cursor.dataset;
    }

    private static void requireOriginalRows(ResearchInputPinR30R1.Pin pin){
        int n=3*SplitR27.BLOCK+64;
        assertNotNull(pin);assertEquals(n,pin.data.size());
        List<com.ethk3.novaonepro.Models.Draw> generated=canonicalHistory(n);
        for(int i=0;i<n;i++){
            assertEquals(generated.get(i).issue,pin.data.issues[i]);
            org.junit.Assert.assertArrayEquals(generated.get(i).numbers,pin.data.draws[i]);
        }
    }

    /** Continue an original committed post-birth cursor. This case refuses
     * to rebuild a dataset, move the gate cursor, or invent a prior birth. */
    @Test public void resumePublishedGateR24()throws Exception{resumeGateR24(false);}
    @Test public void resumeWithResearchPoolR24()throws Exception{resumeGateR24(true);}
    private void resumeGateR24(boolean cooperative)throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                com.ethk3.novaonepro.Field173NativeEvidence.prepareResearchSchema(store);
                SQLiteDatabase db=store.readable();
                assertEquals(0L,count(store,"SELECT count(*) FROM draws"));
                assertEquals(1L,count(store,"SELECT count(*) FROM r27_replay_dataset"));
                EvolutionPublicationStoreR31.CursorState prior=
                        EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
                checks.require(prior.exists&&prior.step>=3&&prior.step<=9,"A previously durable, unfinished generation is present");
                assertEquals(0L,count(store,"SELECT count(*) FROM r27_generation WHERE loop=?",RuntimeR27.LOOP));
                requireOriginalRows(ResearchInputPinR30R1.load(db,prior.dataset));
                int pages;
                try(RuntimeR27 owner=new RuntimeR27(store,TEST_OWNER)){
                    if(cooperative)R26PublicationDeviceTest.serviceControlBacklogR24(store,true);
                    ResearchPoolR27.Outcome recovered=step(store,owner,owner.new DatasetTask());
                    System.out.println("R24_DATASET_RECOVERY units="+recovered.units+" reason="+recovered.reason);
                    assertTrue("Committed pin not installed "+recovered.reason,recovered.units>0);
                    pages=driveOriginalR24(store,owner,cooperative);
                }
                EvolutionPublicationStoreR31.CursorState after=
                        EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
                checks.require(after.exists,"Durable cursor is present after publication");
                checks.equal(prior.dataset,after.dataset,"The original dataset was not replaced");
                assertEquals(1L,count(store,"SELECT count(*) FROM r27_generation WHERE loop=? AND dataset_hash=?",
                        RuntimeR27.LOOP,prior.dataset));
                long policies=count(store,"SELECT count(*) FROM r27_policy WHERE dataset_hash=?",prior.dataset);
                long replays=count(store,"SELECT count(*) FROM r27_replay_score WHERE dataset_hash=?",prior.dataset);
                long lineage=count(store,"SELECT count(*) FROM r27_lineage WHERE origin=?",RuntimeR27.LOOP);
                checks.require(policies>0&&replays>0&&lineage>0,"Policy, score and lineage originals are all present");
                assertEquals(0L,count(store,"SELECT count(*) FROM "+com.ethk3.novaonepro.DbHelper.TABLE_REAL_TRADE_LEDGER));
                checks.record("generationResume",java.util.Map.of("dataset",prior.dataset,"priorStep",prior.step,
                        "nextStep",after.step,"policies",policies,"replays",replays,"lineage",lineage,
                        "turns",pages,"cursor",after.hash()));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                        com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(db),
                        "Fenced continuation of previously published generation prefix");
            }finally{store.close();}
        });
    }

    /** Independent process readback. Does not create a dataset, resume a task,
     * drain pending items, insert assertions, or infer how many turns ran. */
    @Test public void publishedGenerationReadOnlyAfterRestartR24()throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                SQLiteDatabase db=store.readable();
                var before=EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
                checks.require(before.exists&&!before.dataset.isEmpty(),"Original dataset and cursor survived");
                var pin=ResearchInputPinR30R1.load(db,before.dataset);
                requireOriginalRows(pin);
                checks.equal(0L,count(store,"SELECT count(*) FROM draws"),"No hot draw reacquisition");
                checks.equal(1L,count(store,"SELECT count(*) FROM r27_replay_dataset"),"One original replay pin");
                checks.equal(1L,count(store,"SELECT count(*) FROM r27_generation WHERE loop=? AND dataset_hash=?",
                        RuntimeR27.LOOP,before.dataset),"Exactly one original generation");
                long policies=count(store,"SELECT count(*) FROM r27_policy WHERE dataset_hash=?",before.dataset);
                long replays=count(store,"SELECT count(*) FROM r27_replay_score WHERE dataset_hash=?",before.dataset);
                long lineage=count(store,"SELECT count(*) FROM r27_lineage WHERE origin=?",RuntimeR27.LOOP);
                long matched=count(store,"SELECT count(DISTINCT p.policy_hash) FROM r27_policy p JOIN r27_replay_score s"+
                        " ON p.policy_hash=s.policy_hash AND p.dataset_hash=s.dataset_hash WHERE p.dataset_hash=?",before.dataset);
                long families=count(store,"SELECT count(DISTINCT idea_family) FROM r27_policy WHERE dataset_hash=?",before.dataset);
                checks.require(policies>0&&replays>0&&lineage>0&&matched>0&&families>0,"Joined research ledger readback");
                checks.equal(0L,count(store,"SELECT count(*) FROM "+com.ethk3.novaonepro.DbHelper.TABLE_REAL_TRADE_LEDGER),
                        "No formal trading evidence in the engineering scope");
                checks.equal(before.hash(),EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP).hash(),
                        "Readback did not advance or replace the generation");
                checks.record("reopenedGeneration",java.util.Map.of("dataset",before.dataset,"step",before.step,
                        "policies",policies,"replays",replays,"lineage",lineage,"joinedPolicies",matched,
                        "families",families,"cursor",before.hash(),"pinRows",pin.data.size()));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(db),
                        "Independent readback only of the retained generation in the original synthetic scope");
            }finally{store.close();}
        });
    }

    static int driveOriginalR24(DbStore store,RuntimeR27 owner)throws Exception{
        return driveOriginalR24(store,owner,true);
    }
    private static int driveOriginalR24(DbStore store,RuntimeR27 owner,boolean cooperative)throws Exception{
        RuntimeR27.EvolutionTask generation=owner.new EvolutionTask();
        int bound=20+2*new EvolutionLoopR27.Config().births;
        int pages=0,idle=0;
        java.util.Map<String,Object> before=WriterHoldFaultsR31.snapshot();
        while(pages<bound&&count(store,"SELECT count(*) FROM r27_generation WHERE loop=?",RuntimeR27.LOOP)==0){
            // This isolated runner does not launch AutoFetchService. Offer
            // the same Health owner its own turns between released claims.
            // The original 15 s drain, admission floor and worker deadlines
            // still apply. Neither lost spool rows nor capacity loss may rise.
            if(cooperative&&WriterHoldFaultsR31.historyDrainDueR24()){
                WriterHoldFaultsR31.drainControlSliceR32(store);
                R26PublicationDeviceTest.serviceControlBacklogR24(store);
            }
            long start=android.os.SystemClock.elapsedRealtime();
            ResearchPoolR27.Outcome result=cooperative?researchSlicesR24(store,owner,generation):step(store,owner,generation);
            pages++;
            EvolutionPublicationStoreR31.CursorState state=
                    EvolutionPublicationStoreR31.CursorState.capture(store.readable(),RuntimeR27.LOOP);
            System.out.println("R24_EVOLUTION_TURN "+pages+" step="+state.step+" units="+result.units
                    +" elapsed="+(android.os.SystemClock.elapsedRealtime()-start)+" reason="+result.reason);
            if(cooperative){
                java.util.Map<String,Object> after=WriterHoldFaultsR31.snapshot();
                assertEquals(before.get("capacityLoss"),after.get("capacityLoss"));
                assertEquals(before.get("spoolLossCount"),after.get("spoolLossCount"));
            }
            idle=result.units==0?idle+1:0;
            assertTrue("R24 repeated idle at step "+state.step+" "+result.reason,idle<3);
        }
        return pages;
    }

    // A missed Health turn before entering SQL has no business effect.
    // Retry only the control transition, and fail on lost ownership or on
    // any uncertain outcome. The computation itself is never re-entered.
    private static RuntimeCoordinatorR26.Claim serveLeaseR24(DbStore store,ResearchPoolR27.Task task,
            RuntimeCoordinatorR26.Claim claim,boolean parked)throws InterruptedException{
        for(int attempt=0;;attempt++){
            try{
                return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        RuntimeCoordinatorR26.controlContextR31("R344_B05_CASE_CLAIM"),db->{
                    RuntimeCoordinatorR26.requireFence(db,claim);
                    RuntimeCoordinatorR26.releaseLeaseR31(db,claim,0,parked);
                    return parked?RuntimeCoordinatorR26.claimWithinR31(db,task.id(),TEST_OWNER,"R27",claim):claim;
                });
            }catch(com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31 failure){
                // WAIT covers WriteBudget.beforeStatement while waiting for
                // the writer. These are the only two pre-statement phases.
                boolean beforeSql="BEFORE_SQL".equals(failure.phase())||"WAIT".equals(failure.phase());
                if(attempt>=2||!beforeSql||!ResearchPoolR27.retryRolledBackLock(failure))throw failure;
                System.out.println("R24_LEASE_BACKOFF "+failure.getMessage());
                Thread.sleep(80L*(attempt+1));
            }
        }
    }

    // AutoFetchService services Health independently of the computation pool.
    // An inline drain can otherwise strand a parked task's 30 s lease during
    // file verification on software emulation. All writer arbitration is real.
    private static final class HealthTurnR24 implements AutoCloseable {
        final DbStore store;
        java.util.concurrent.FutureTask<Void> pending;
        final java.util.concurrent.ExecutorService executor=java.util.concurrent.Executors
                .newSingleThreadExecutor(command->new Thread(command,"R24-Original-Health"));
        HealthTurnR24(DbStore store){this.store=store;}
        void offer(int index)throws Exception{
            if(pending!=null){
                if(!pending.isDone())return;
                join();
            }
            if(!WriterHoldFaultsR31.historyDrainDueR24())return;
            pending=new java.util.concurrent.FutureTask<>(()->{
                long started=android.os.SystemClock.elapsedRealtime();
                WriterHoldFaultsR31.drainControlSliceR32(store);
                Map<String,Object> state=WriterHoldFaultsR31.snapshot();
                assertEquals(0,((Number)state.get("capacityLoss")).longValue());
                assertEquals(0,((Number)state.get("spoolLossCount")).longValue());
                System.out.println("R24_HEALTH_TURN at="+index+" queued="+state.get("totalPendingOriginals")+
                        " elapsedMs="+(android.os.SystemClock.elapsedRealtime()-started)+" result="+state.get("drainStatus"));
                return null;
            });
            executor.execute(pending);
        }
        void join()throws Exception {
            if(pending==null)return;
            pending.get();
            pending=null;
        }
        @Override public void close()throws Exception {
            executor.shutdown();
            join();
        }
    }

    /** Same task stack, 200 ms slicing, fence, boot and deadline checks as
     * ResearchPoolR27. No clock override and no claim after ownership loss. */
    static ResearchPoolR27.Outcome researchSlicesR24(DbStore store,RuntimeR27 owner,
                                                     ResearchPoolR27.Task task)throws Exception{
        R344B05CheckpointNativeTest.drainWriter(store);
        ResearchPoolR27.Worker worker=owner.pool().new Worker(store.readable(),"R24-COOPERATIVE");
        RuntimeCoordinatorR26.Claim claim=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                RuntimeCoordinatorR26.controlContextR31("R344_B05_CASE_CLAIM"),
                db->{
                    // Same durable task row as the inline fixture. Do not
                    // reset any lease if the task already has an owner.
                    db.execSQL("INSERT OR IGNORE INTO r26_task(task_id,lane,mechanism,status) VALUES(?,'P2','REPLAY','READY')",
                            new Object[]{task.id()});
                    return RuntimeCoordinatorR26.claimWithinR31(db,task.id(),TEST_OWNER,"R27",null);
                });
        assertNotNull(claim);
        PreparedTaskR30R1 runner=new PreparedTaskR30R1(task,worker,claim);
        try(HealthTurnR24 health=new HealthTurnR24(store)){
            for(int i=0;i<2400;i++){
                ResearchPoolR27.Outcome result=runner.slice(200);
                boolean parked="COOPERATIVE_PREPARED_STEP".equals(result.reason);
                RuntimeCoordinatorR26.Claim next=serveLeaseR24(store,task,claim,parked);
                assertTrue("Retained ownership of the parked task",next==claim);
                if(!parked){
                    assertTrue(runner.awaitTermination(5000));
                    System.out.println("R24_COOPERATIVE_SLICES "+(i+1));
                    return result;
                }
                // No poll service in instrumentation. Avoid an artificial dependency
                // from the pool heartbeat on independent outbox I/O.
                health.offer(i);
                if(i%100==50)System.out.println("R24_COOPERATIVE_SAMPLE "+i+" "+runner.continuation.snapshot().stack);
                runner.claim=next;
            }
            throw new AssertionError("R24_SLICE_PROGRESS_BOUND "+runner.continuation.snapshot().stack);
        }finally{
            if(!runner.isTerminated()){runner.close();runner.awaitTermination(5000);}
            ResearchPoolR27.clearTaskHelperCancellationR31(claim);
        }
    }
    @Test public void resumeColdOwnerAfterRemovalR24()throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                String dataset=clearedCursor(store);
                long before=projections(store);
                long start=android.os.SystemClock.elapsedRealtime();
                try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){
                    checks.equal(1L,step(store,runtime,runtime.new DatasetTask()).units,"Fresh claim used existing input");
                }
                long elapsed=android.os.SystemClock.elapsedRealtime()-start;
                long written=projections(store)-before;
                checks.require(written==0||written==1,"Projection was reused or exactly once replaced");
                SQLiteDatabase db=store.readable();
                ResearchInputPinR30R1.Pin pin=ResearchInputPinR30R1.load(db,dataset);
                requireOriginalRows(pin);
                java.util.Map<String,Object> projection=ReplayKnowledgeStoreR31.report(db);
                checks.equal(dataset,projection.get("datasetHash"),"Exact recovered hash");
                checks.equal("RECOVERED_COMMITTED_PIN",projection.get("publicationMode"),"Recovery writer");
                checks.equal(pin.recordedAt,((Number)projection.get("publishedAt")).longValue(),"Original pin clock");
                checks.equal(dataset,clearedCursor(store),"Dataset recovery preserved the original generation cursor");
                checks.record("coldOwner",java.util.Map.of("hash",dataset,"rowCount",pin.data.size(),
                    "projectionWrites",written,"elapsedIncludingOwnerStartupMs",elapsed,"recordedAt",pin.recordedAt));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                        com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(db),
                        "Cold owner readback of a retained synthetic cursor");
            }finally{store.close();}
        });
    }

    @Test public void resumeGenerationAfterRemovalR24()throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run(pinFlowR24(true,true));
    }
    private static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase pinFlowR24(boolean staged,boolean cleared){
        return (app,checks)-> {
            DbStore store = new DbStore(app);
            try {
                String dataset = cleared?clearedCursor(store):publishPinnedCursor(store,staged);
                ResearchInputPinR30R1.Pin pin = ResearchInputPinR30R1.load(store.readable(), dataset);
                assertNotNull(pin);
                if(cleared)requireOriginalRows(pin);
                long before = projections(store);
                mutate(store, "DELETE FROM r27_chart_cache WHERE panel_id=? AND key=?",
                        ReplayKnowledgeStoreR31.PANEL, ReplayKnowledgeStoreR31.KEY);
                mutate(store, "DELETE FROM draws");
                checks.equal(0L, count(store, "SELECT count(*) FROM draws"), "The hot draw rows are actually gone");
                checks.equal("UNAVAILABLE_REPLAY_KNOWLEDGE", ReplayKnowledgeStoreR31.report(store.readable()).get("status"),
                        "The committed projection is physically absent before reopening");
                try (RuntimeR27 recovered = new RuntimeR27(store, TEST_OWNER)) {
                    checks.equal(1L, step(store, recovered, recovered.new DatasetTask()).units, "Production owner admitted the original fixed input");
                }
                long first = projections(store)-before;
                checks.equal(1L, first, "Missing projection used one real recovery write");
                try (RuntimeR27 repeated = new RuntimeR27(store, TEST_OWNER)) {
                    checks.equal(1L, step(store, repeated, repeated.new DatasetTask()).units, "Another cold runtime admitted the exact same pin");
                }
                long same = projections(store)-before-first;
                checks.equal(0L, same, "Exact same projection skipped its own writer transaction");
                long priorMismatch=projections(store);
                for (String field : java.util.List.of("publicationMode","sourceCommit","sourceWorktreeHash","publishedAt")) {
                    String payload = scalar(store, "SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=?",
                            ReplayKnowledgeStoreR31.PANEL,ReplayKnowledgeStoreR31.KEY);
                    org.json.JSONObject displaced=new org.json.JSONObject(payload);
                    displaced.put(field, field.equals("publishedAt")?pin.recordedAt+1:"different "+field);
                    mutate(store, "UPDATE r27_chart_cache SET payload_json=? WHERE panel_id=? AND key=?",
                            displaced.toString(),ReplayKnowledgeStoreR31.PANEL,ReplayKnowledgeStoreR31.KEY);
                    try (RuntimeR27 repaired = new RuntimeR27(store, TEST_OWNER)) {
                        checks.equal(1L, step(store,repaired,repaired.new DatasetTask()).units,"Nonmatching "+field+" required the original recovery writer");
                    }
                }
                long mismatches=projections(store)-priorMismatch;
                checks.equal(4L,mismatches,"All four nonmatching identities caused real writes");
                java.util.Map<String,Object> projection=ReplayKnowledgeStoreR31.report(store.readable());
                checks.equal(dataset,projection.get("datasetHash"),"Recovered metadata is bound to the original dataset");
                checks.equal(pin.recordedAt,((Number)projection.get("publishedAt")).longValue(),"Original recorded-at retained");
                checks.equal("RECOVERED_COMMITTED_PIN",projection.get("publicationMode"),"Original recovery mode");
                try (RuntimeR27 owner = new RuntimeR27(store, TEST_OWNER)) {
                    step(store,owner,owner.new DatasetTask());
                    driveOriginalR24(store,owner);
                }
                long generated=count(store,"SELECT count(*) FROM r27_generation WHERE loop=? AND dataset_hash=?",RuntimeR27.LOOP,dataset);
                long policies=count(store,"SELECT count(*) FROM r27_policy WHERE dataset_hash=?",dataset);
                long replays=count(store,"SELECT count(*) FROM r27_replay_score WHERE dataset_hash=?",dataset);
                long lineage=count(store,"SELECT count(*) FROM r27_lineage WHERE origin=?",RuntimeR27.LOOP);
                checks.require(generated>0&&policies>0&&replays>0&&lineage>0,"Original generation wrote policies, replay scores and lineage: "+generated+"|"+policies+"|"+replays+"|"+lineage);
                EvolutionPublicationStoreR31.CursorState cursor=EvolutionPublicationStoreR31.CursorState.capture(store.readable(),RuntimeR27.LOOP);
                checks.equal(dataset,cursor.dataset,"Original generation identity is present in the cursor");
                String snapshot=EvolutionPublicationStoreR31.resolveSnapshot(store.readable(),cursor.snapshot);
                checks.require(new org.json.JSONObject(snapshot).getString("datasetHash").equals(dataset),"Reopened grouped publication binds the same original dataset");
                checks.record("pin",java.util.Map.ofEntries(java.util.Map.entry("dataset",dataset),java.util.Map.entry("recoveredDataset",projection.get("datasetHash")),
                        java.util.Map.entry("generationDataset",cursor.dataset),java.util.Map.entry("pinRecordedAt",pin.recordedAt),
                        java.util.Map.entry("projectionRecordedAt",projection.get("publishedAt")),java.util.Map.entry("firstRecoveryWrites",first),
                        java.util.Map.entry("exactRepeatWrites",same),java.util.Map.entry("nonmatchingWrites",mismatches),
                        java.util.Map.entry("generations",generated),java.util.Map.entry("policies",policies),java.util.Map.entry("replays",replays),
                        java.util.Map.entry("lineage",lineage),java.util.Map.entry("snapshotHash",StatsR27.sha256(snapshot))));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                        "Pinned foundation replay uses the original historical engineering rows");
            } finally { store.close(); }
        };
    }

    @Test public void fixedInputRefusalsRetainCursorAndDoNotPublish() throws Exception {
        com.ethk3.novaonepro.Field173NativeEvidence.run(pinRefusalR24());
    }

    @Test public void qualificationReceiptsDriveActualStudyTaskR24()throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run(qualificationStudyR24());
    }
    /** The same first window without an allocated family must remain uncharged. */
    @Test public void unregisteredFirstWindowCannotCreateAnI14StudyR24()throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run(qualificationStudyR24(false));
    }
    public static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase qualificationStudyR24(){
        return qualificationStudyR24(true);
    }
    public static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase qualificationStudyR24(boolean allocate){
        return (app,checks)->{
            DbStore store=new DbStore(app);boolean closed=false;
            try{
                String dataset=publishPinnedCursor(store);
                String policy=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        migration("R344_B05_CASE_SCHEMA"),db->{
                    com.ethk3.novaonepro.R31FixtureSchemaOwners.installSu1WithinWriterR31(db);
                    StrategySchemaSU2.ensure(db);
                    QualificationCaseR24AndroidTest.Fixture source=
                            new QualificationCaseR24AndroidTest.Fixture(db,QualificationCaseR24.LOW,
                                    FamilyRegistryR26.genome("F01"),allocate);
                    return source.policy;
                });
                long end=QualificationCaseR24AndroidTest.BIRTH+QualificationWindowR26.LENGTH;
                assertEquals(1L,CertificateSU2.maintainOne(store,end));
                String root=HashingSU1.fields("SU2_LIFETIME_FAMILY",policy);
                checks.equal(allocate?1L:0L,count(store,"SELECT count(*) FROM su1_family_budget b"
                        +" JOIN r26_cohort c ON c.family_alpha=b.family_alpha WHERE b.family_root_hash=? AND c.genome_key=?",
                        root,policy),"The cohort uses exactly its own pre-registered family budget");
                if(!allocate){
                    checks.equal(1L,count(store,"SELECT count(*) FROM r26_cohort WHERE genome_key=? AND checked_sequence=?"
                            +" AND state='R24_FIRST_WINDOW_OR_FAMILY_MISMATCH'",policy,Long.toString(end)),
                            "An arbitrary number is not a family allocation");
                    checks.equal(0L,count(store,"SELECT count(*) FROM r24_qualification_work"),"No study from an unpaid window");
                    checks.equal(0L,count(store,"SELECT count(*) FROM r24_cohort_final WHERE policy=?",policy),"No completed look");
                    checks.equal(0L,count(store,"SELECT count(*) FROM su2_certificate"),"No permission");
                    checks.record("unregistered",Map.of("checked",end,"status","R24_FIRST_WINDOW_OR_FAMILY_MISMATCH"));
                    checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                            com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                            "A controlled family without an allocation cannot fund a research task");
                    return;
                }

                assertEquals(1L,count(store,"SELECT count(*) FROM r24_qualification_work WHERE status='WAIT_I14'"));
                mutate(store,"UPDATE r26_live_model SET status='RETIRED_PREREGISTERED_CHALLENGER' WHERE policy_hash=?",policy);
                mutate(store,"UPDATE su2_model_genome SET state='RETIRED' WHERE genome_key=?",policy);
                try(RuntimeR27 owner=new RuntimeR27(store,TEST_OWNER)){
                    step(store,owner,owner.new DatasetTask());
                    if(owner.evo==null)researchSlicesR24(store,owner,owner.new EvolutionTask());
                    assertNotNull(owner.evo);
                    assertEquals(dataset,owner.evo.context().data.datasetHash);
                    RuntimeR27.ResearchStudyTask study=owner.new ResearchStudyTask();
                    // maintainOne seals at wall time, so history that opened before
                    // the failure is ineligible. Keep that negative case intact.
                    step(store,owner,study);
                    assertEquals(0L,count(store,"SELECT count(*) FROM r24_qualification_trial"));
                    assertEquals(1L,count(store,"SELECT count(*) FROM r24_qualification_work WHERE status='WAIT_I14'"));
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                            migration("R344_B05_CASE_SCHEMA"),db->{
                        QualificationCaseR24AndroidTest.Fixture earlier=new QualificationCaseR24AndroidTest.Fixture(
                                db,QualificationCaseR24.LOW,FamilyRegistryR26.genome("F02"));
                        assertTrue(earlier.publishLook(earlier.look(0,QualificationCaseR24AndroidTest.AT)));
                        db.execSQL("UPDATE r26_live_model SET status='RETIRED_PREREGISTERED_CHALLENGER' WHERE policy_hash=?",
                                new Object[]{earlier.policy});
                        db.execSQL("UPDATE su2_model_genome SET state='RETIRED' WHERE genome_key=?",new Object[]{earlier.policy});
                        return 0;
                    });
                    for(int i=0;i<24&&count(store,"SELECT count(*) FROM r24_qualification_result")==0;i++)
                        step(store,owner,study);
                }
                assertEquals(1L,count(store,"SELECT count(*) FROM r24_qualification_trial WHERE engine='R27_STRICT_I14'"));
                assertEquals(1L,count(store,"SELECT count(*) FROM r24_qualification_result WHERE state='INSUFFICIENT_INTERSECTION_SUPPORT'"));
                assertEquals(2L,count(store,"SELECT count(*) FROM r26_live_model WHERE status='RETIRED_PREREGISTERED_CHALLENGER'"));
                assertEquals(1L,count(store,"SELECT count(*) FROM r24_qualification_work WHERE status='WAIT_I14'"));
                assertEquals(0L,count(store,"SELECT count(*) FROM su2_certificate"));
                int pages=(int)count(store,"SELECT count(*) FROM r24_i14_selection");
                assertTrue(pages>=5);
                System.out.println("R24_QUALIFICATION_OWNER liveLateRefused=1 separateEarlyFixture=1 fullWindow=69120 pages="+pages+" retired=true noGrant=true");
                String trial=scalar(store,"SELECT id FROM r24_qualification_trial WHERE engine='R27_STRICT_I14'");
                String scope=com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable());
                Map<String,Object> first=IntersectionReadbackR24.reopen(store.readable(),trial);
                checks.equal(IntersectionReadbackR24.VERIFIED,first.get("verification"),"The complete page chain replays");
                checks.equal("INSUFFICIENT_INTERSECTION_SUPPORT",first.get("status"),"No positive uplift is assumed");
                checks.equal(dataset,first.get("source"),"The result uses the original SELECT source");
                checks.equal((long)pages,first.get("pages"),"All original pages are accounted for");
                checks.require(!policy.equals(first.get("policy")),"The later policy did not consume earlier history");
                store.close();closed=true;
                DbStore reopened=new DbStore(app);
                try{
                    SQLiteDatabase db=reopened.readable();
                    checks.equal(scope,com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(db),"Same store");
                    checks.equal(first,QualificationCaseR24.report(db).get(IntersectionReadbackR24.KEY),
                            "Report reproduces the result after close and reopen");
                    checks.equal(1L,count(reopened,"SELECT count(*) FROM r24_qualification_work w"
                            +" JOIN r24_qualification_case c ON w.id=c.id WHERE c.policy=? AND w.status='WAIT_I14'",
                            policy),"The late parent remains ineligible");
                    checks.equal(0L,count(reopened,"SELECT count(*) FROM su2_certificate"),"No qualification minted");
                    checks.record("intersection",first);
                    checks.record("latePolicy",policy);
                    checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",scope,"Controlled qualification to pinned SELECT only");
                }finally{reopened.close();}
            }finally{if(!closed)store.close();}
        };
    }

    public static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase pinRefusalR24(){
        return (app,checks)->{
            DbStore store=new DbStore(app);
            try {
                String dataset=publishPinnedCursor(store);
                try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){step(store,runtime,runtime.new DatasetTask());}
                long before=projections(store);
                EvolutionPublicationStoreR31.CursorState cursor=EvolutionPublicationStoreR31.CursorState.capture(store.readable(),RuntimeR27.LOOP);
                String staleFence;
                try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){
                    RuntimeCoordinatorR26.Claim active=claim(store,DATASET_TASK);
                    RuntimeCoordinatorR26.bindBackgroundClaim(new RuntimeCoordinatorR26.Claim(DATASET_TASK,TEST_OWNER,active.fence+1,0));
                    try {
                        runtime.new DatasetTask().step(runtime.pool().new Worker(store.readable(),"stale-device-owner"));
                        throw new AssertionError("Old or foreign fence reused projection");
                    } catch(RuntimeException expected){staleFence=causes(expected);}
                    finally {RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                }
                checks.require(staleFence.contains("R26_STALE_FENCE_OR_LEASE_OR_SESSION"),"The original task gate refused the wrong fence");
                String raw=scalar(store,"SELECT summary_json FROM r30r1_analysis_run WHERE dataset_hash=? AND status=?",dataset,ResearchInputPinR30R1.STATUS);
                pinFault(store,"r30r1_pin_immutable","UPDATE r30r1_analysis_run SET summary_json=? WHERE dataset_hash=? AND status=?",
                        "{}",dataset,ResearchInputPinR30R1.STATUS);
                checks.equal(ResearchInputPinR30R1.LoadState.PIN_BYTES_INVALID,
                        ResearchInputPinR30R1.loadCurrentResult(store.readable(),dataset).state,
                        "Read-only diagnostic distinguishes corruption from an absent original");
                String corrupt;
                try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){
                    try{step(store,runtime,runtime.new DatasetTask());throw new AssertionError("Bad original silently accepted");}
                    catch(RuntimeException expected){corrupt=causes(expected);}
                }
                checks.require(corrupt.contains("PIN_PAYLOAD_HASH_OR_BOUNDS"),"Corrupt persisted original surfaced as a real integrity exception");
                pinFault(store,"r30r1_pin_immutable","UPDATE r30r1_analysis_run SET summary_json=? WHERE dataset_hash=? AND status=?",
                        raw,dataset,ResearchInputPinR30R1.STATUS);
                String first=ResearchInputPinR30R1.load(store.readable(),dataset).data.issues[0];
                mutate(store,"UPDATE draws SET first_seen_at=first_seen_at+1 WHERE issue=?",first);
                String changed=ResearchInputPinR30R1.loadCurrentResult(store.readable(),dataset).state.name();
                checks.equal("SOURCE_INVALIDATED",changed,"Real source revision trigger invalidated the old pin");
                try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){
                    // Overlay 411 admits only a *separate* staged replacement after correction.
                    // The evolution owner must still refuse the invalidated pin by its exact id.
                    checks.require(ReplayDatasetBuildR341.read(store.readable())==null,"No pending replacement");
                    ResearchPoolR27.Outcome page=step(store,runtime,runtime.new DatasetTask());
                    ReplayDatasetBuildR341 successor=ReplayDatasetBuildR341.read(store.readable());
                    checks.require(page.units==1L&&successor!=null&&successor.pages==1
                            &&!successor.complete()&&successor.currentSource(store.readable()),
                            "Only one unpublished replacement page belongs to the new revision");
                    checks.equal(1L,count(store,"SELECT count(*) FROM r27_replay_dataset"),
                            "A partial replacement must not publish a new dataset");
                    var blocked=step(store,runtime,runtime.new EvolutionTask());
                    String reason=blocked.reason;
                    checks.require(blocked.units==0L&&reason!=null&&reason.contains(changed)&&reason.contains(dataset),
                            "Active cursor stays pinned when the source changes mid-generation");
                    checks.equal(cursor.hash(),EvolutionPublicationStoreR31.CursorState.capture(
                            store.readable(),RuntimeR27.LOOP).hash(),"No corrected source entered the old generation");
                }
                String run=scalar(store,"SELECT run_id FROM r30r1_analysis_run WHERE dataset_hash=? AND status=?",
                        dataset,ResearchInputPinR30R1.STATUS);
                String sourceFence=scalar(store,"SELECT event_seq FROM r31_pin_source_fence WHERE run_id=?",run);
                String hiddenStatus="ENGINEERING_PIN_WITHHELD";
                pinFault(store,"r30r1_pin_immutable","UPDATE r30r1_analysis_run SET status=? WHERE run_id=? AND status=?",
                        hiddenStatus,run,ResearchInputPinR30R1.STATUS);
                String missing;
                try {
                    checks.equal(0L,count(store,"SELECT count(*) FROM r30r1_analysis_run WHERE dataset_hash=? AND status=?",
                            dataset,ResearchInputPinR30R1.STATUS),"No typed pin row is available to the original owner");
                    missing=ResearchInputPinR30R1.loadCurrentResult(store.readable(),dataset).state.name();
                    try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){
                        String reason=step(store,runtime,runtime.new DatasetTask()).reason;
                        checks.require(reason!=null&&reason.contains("PIN_NOT_FOUND")&&reason.contains(dataset),
                                "Missing exact identity blocks only its owner");
                    }
                    checks.equal(raw,scalar(store,"SELECT summary_json FROM r30r1_analysis_run WHERE run_id=?",run),
                            "Withheld fixture keeps the original pin bytes");
                    checks.equal(sourceFence,scalar(store,"SELECT event_seq FROM r31_pin_source_fence WHERE run_id=?",run),
                            "Foreign key and original source fence remain intact");
                } finally {
                    mutate(store,"UPDATE r30r1_analysis_run SET status=? WHERE run_id=? AND status=?",
                            ResearchInputPinR30R1.STATUS,run,hiddenStatus);
                }
                checks.equal("SOURCE_INVALIDATED",ResearchInputPinR30R1.loadCurrentResult(store.readable(),dataset).state.name(),
                        "Re-exposing the original preserves the actual invalidation evidence");
                String unchanged=EvolutionPublicationStoreR31.CursorState.capture(store.readable(),RuntimeR27.LOOP).hash();
                checks.equal(cursor.hash(),unchanged,"Failed recovery never rewrites cursor, RNG, or its snapshot");
                checks.equal(before,projections(store),"Failed original admissions did not publish new metadata");
                checks.record("refused",java.util.Map.of("missing",missing,"changedRevision",changed,"staleFence",staleFence,
                        "corrupt",corrupt,"initialCursorHash",cursor.hash(),"finalCursorHash",unchanged,
                        "projectedWrites",projections(store)-before,"withheldPinRun",run,"preservedSourceFence",sourceFence));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                        "Actual Android source changes and lease refusals in the isolated replay owner");
            }finally{store.close();}
        };
    }

    @Test public void coldChildrenRequireTheExactOldStateAndTrainFromZero() throws Exception {
        com.ethk3.novaonepro.Field173NativeEvidence.run(coldStartR24());
    }

    public static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase coldStartR24(){
        return (app,checks)->{
            DbStore store=new DbStore(app);
            try {
                com.ethk3.novaonepro.Field173NativeEvidence.prepareResearchSchema(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_B05_COLD_SCHEMA"),db->{
                    RuntimeSchemaR26.ensure(db);
                    SchemaR27.ensure(db);
                    com.ethk3.novaonepro.R31FixtureSchemaOwners.installSu1WithinWriterR31(db);
                    StrategySchemaSU2.ensure(db);
                    return 0;
                });
                for(int page=0;page<16&&!ColdRebirthSchemaR34.readyR342(store.readable());page++){
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_B05_COLD_UNITS"),db->{
                        com.ethk3.novaonepro.LifecycleSchemaR31.advanceColdRebirthWithinMigrationR342(db);
                        return 0;
                    });
                }
                ColdRebirthSchemaR34.require(store.readable());
                assertEquals(520,R344B05CheckpointNativeTest.saveHistory(store,canonicalHistory(520)));
                FoundryCampaignR26.Snapshot all=FoundryCampaignR26.capture(store);
                assertNotNull(all);
                byte[] source=all.encode();
                String sourceHash=LiveStateR26.hash(source);
                ModelGenomeSU2 old=FamilyRegistryR26.genome("F17").bindBirth(sourceHash,all.through);
                String oldAbi=StatsR27.sha256("R344-B05 engineering old checkpoint ABI");
                String key=StatsR27.sha256("R344-B05 real engineering parent checkpoint identity");
                byte[] state,continuous;
                try(LiveStateR26 trained=new LiveStateR26(old)){
                    for(int j=0;j<16;j++)trained.learn(all.draws[j]);
                    state=trained.encode();
                    for(int j=16;j<24;j++)trained.learn(all.draws[j]);
                    continuous=trained.encode();
                }
                String stateHash=LiveStateR26.hash(state),continuationHash=LiveStateR26.hash(continuous);
                CheckpointArtifactsR26 files=CheckpointArtifactsR26.forStore(store);
                byte[] originalReference;
                try(CheckpointArtifactsR26.Prepared oldFile=files.prepareLease(state)){
                    originalReference=oldFile.reference();
                }
                byte[] missingReference=("R26CAS1:"+StatsR27.sha256("R344-B05 unavailable parent bytes")).getBytes(java.nio.charset.StandardCharsets.US_ASCII);
                String[] campaigns={"00-B05-wrong","01-B05-missing","02-B05-exact"};
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_B05_COLD_ARCHIVED_ORIGINALS"),db->{
                    for(int row=0;row<campaigns.length;row++){
                        db.execSQL("INSERT INTO r26_foundry(campaign_id,snapshot_hash,source_through,snapshot,status,created_at,numerical_abi,source_first)"
                                +" VALUES(?,?,?,?,'ABANDONED_NUMERICAL_ABI',?,?,?)",new Object[]{campaigns[row],sourceHash,all.through,source,
                                System.currentTimeMillis(),oldAbi,all.ordinal[0]});
                        db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,cursor,state,state_hash,checkpoint_hash,status,operation)"
                                +" VALUES(?,?,?,?,?,?,?,'BLOCKED_WARM_NUMERICAL_ABI_PRESERVED','ENGINEERING_OLD_PARENT')",
                                new Object[]{campaigns[row],old.key(),old.text(),16,row==1?missingReference:originalReference,
                                        row==0?StatsR27.sha256("wrong state hash"):stateHash,key});
                    }
                    return 0;
                });
                long first=coldStep(store),second=coldStep(store),third=coldStep(store),duplicate=coldStep(store);
                checks.equal(0L,first,"Wrong archived state hash held");
                checks.equal(0L,second,"Missing original CAS reference held");
                checks.equal(1L,third,"Unrelated exact old state created one current ABI child");
                checks.equal(0L,duplicate,"Same parent is idempotent");
                String wrong=scalar(store,"SELECT reason FROM r34_cold_rebirth_retry WHERE source_campaign=?",campaigns[0]);
                String missing=scalar(store,"SELECT reason FROM r34_cold_rebirth_retry WHERE source_campaign=?",campaigns[1]);
                checks.require(wrong.contains("R34_COLD_PARENT_ORIGINAL_STATE_HASH_MISMATCH")&&missing.contains("FileNotFoundException"),"Actual old file failure classes are durable");
                String child=scalar(store,"SELECT child_id FROM r34_cold_rebirth WHERE source_campaign=?",campaigns[2]);
                checks.require(!child.equals(old.key()),"New ABI child has a distinct identity");
                checks.equal(1L,count(store,"SELECT count(*) FROM r34_cold_rebirth"),"Only one native cold child");
                checks.equal(1L,count(store,"SELECT count(*) FROM r26_candidate WHERE policy_hash=? AND cursor=0 AND dev_n=0 AND val_n=0 AND state IS NULL",child),
                        "New learner really begins from zero");
                checks.equal(1L,count(store,"SELECT count(*) FROM r26_candidate WHERE campaign_id=? AND policy_hash=? AND cursor=16 AND state_hash=? AND checkpoint_hash=?",
                        campaigns[2],old.key(),stateHash,key),"Exact old cursor, state and checkpoint remain intact");
                byte[] reopened=CheckpointArtifactsR26.resolve(store,originalReference);
                checks.require(java.util.Arrays.equals(state,reopened),"Old bytes retained exactly");
                try(LiveStateR26 resumed=LiveStateR26.decode(old.text(),reopened,stateHash)){
                    for(int j=16;j<24;j++)resumed.learn(all.draws[j]);
                    checks.equal(continuationHash,LiveStateR26.hash(resumed.encode()),"Original restored training continuation equals uninterrupted state");
                }
                checks.record("cold",java.util.Map.of("child",child,"parent",old.key(),"oldStateSha256",stateHash,
                        "continuedStateSha256",continuationHash,"validReceipts",1,"wrong",wrong,"missing",missing,"newCursor",0,"duplicates",0));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                        "Retained training-state continuation and exact cold lineage are engineering cases");
            }finally{store.close();}
        };
    }

    private static long coldStep(DbStore store)throws Exception {
        R344B05CheckpointNativeTest.drainWriter(store);
        RuntimeCoordinatorR26.Claim lease=claim(store,ColdRebirthR34.TASK);
        RuntimeCoordinatorR26.bindBackgroundClaim(lease);
        try{return ColdRebirthR34.step(store,()->lease,new BudgetTokenSU1(30_000,100_000_000,()->false));}
        finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
    }

    @Test public void pairedObserversReachLiveFreezeAndSettlementR24()throws Exception{
        com.ethk3.novaonepro.Field173NativeEvidence.run(observersR24());
    }

    /** Engineering-only arrivals on an accelerated clock. No outcome belongs
     * to a natural observation segment or to a qualifying family. */
    public static com.ethk3.novaonepro.Field173NativeEvidence.CheckedCase observersR24(){
        return (app,checks)->{
            DbStore store=new DbStore(app);
            try{
                com.ethk3.novaonepro.Field173NativeEvidence.prepareResearchSchema(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_PAIR_CASE_SCHEMA"),db->{
                    RuntimeSchemaR26.ensure(db);SchemaR27.ensure(db);
                    for(String ddl:EvolutionPublicationStoreR31.DDL)db.execSQL(ddl);
                    return 0;
                });
                com.ethk3.novaonepro.SchemaDomainCoordinatorR926.prepareResearchFunnelR344(
                        store.readable(),store.coordinatorForResearchR952(),()->false);
                // Same incremental lifecycle owner as the coordinator. Merely
                // installing SchemaR27 does not publish a usable quota.
                for(int unit=0;unit<300;unit++){
                    if(store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                            migration("R31_LIFECYCLE_SCHEMA_UNIT"),
                            db->com.ethk3.novaonepro.LifecycleSchemaR31.advanceWithinMigration(db).ready))break;
                }
                assertTrue(com.ethk3.novaonepro.LifecycleSchemaR31.ready(store.readable()));
                assertTrue(ImprovementStoreR31.ready(store.readable()));
                // Repeated cold DDL can generate Health originals before the fixture
                // is saved. Use the real backlog owner, preserving every receipt.
                R26PublicationDeviceTest.serviceControlBacklogR24(store);
                int n=576;
                List<com.ethk3.novaonepro.Models.Draw> history=canonicalHistory(n+4);
                long from=(TargetIssueResolver.sequenceOrdinalSU1(history.get(n-1).issue)/720L+1L)*720L;
                for(int i=0;i<history.size();i++){
                    com.ethk3.novaonepro.Models.Draw row=history.get(i);
                    row.issue=TargetIssueResolver.fromSequenceOrdinalSU1(from-3+i-n);
                    row.openTime+=240_000L;row.fetchTime=row.openTime+1L;
                }
                // Bulk import can outlive the minute of its last row. Keep that
                // row unseen until the fixture is ready to present a fresh head.
                // Never rewrite a saved time or change the production guard.
                assertEquals(n-1,R344B05CheckpointNativeTest.saveHistory(store,history.subList(0,n-1)));
                SQLiteDatabase db=store.readable();
                try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){
                    R26PublicationDeviceTest.serviceControlBacklogR24(store);
                    com.ethk3.novaonepro.Models.Draw head=history.get(n-1);
                    head.openTime=System.currentTimeMillis()-2000;
                    head.fetchTime=head.openTime+100;
                    assertEquals(1,R344B05CheckpointNativeTest.saveHistory(store,history.subList(n-1,n)));
                    RuntimeCoordinatorR26.bindBackgroundClaim(claim(store,EVOLUTION_TASK));
                    try{
                        ResearchPoolR27.Worker reader=runtime.pool().new Worker(db,"R24-compare");
                        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                        ImprovementStoreR31.appendRegistration(batch,ChampionPairR24AndroidTest.task(128,32));
                        RuntimeR27.submit(reader,"OBSERVATION_REGISTRATION",batch);
                        assertEquals("REGISTERED",ChampionPairR24AndroidTest.scalar(db,
                                "SELECT result FROM "+ChampionPairR24.TABLE+" ORDER BY seq DESC LIMIT 1"));
                        long registered=Long.parseLong(ChampionPairR24AndroidTest.scalar(db,
                                "SELECT registered_at FROM r31_improvement_registration"));
                        long first=TargetIssueResolver.firstFutureOrdinalSU1(head,registered);
                        assertEquals("Registration lost its future window",from,(first/720L+1)*720L);
                        assertEquals(""+from,ChampionPairR24AndroidTest.scalar(db,
                                "SELECT window_from FROM r31_improvement_registration"));
                        assertTrue(ImprovementStoreR31.advance(reader.ro,(operation,pending)->{
                            try{RuntimeR27.submit(reader,operation,pending);}
                            catch(InterruptedException cancelled){throw new AssertionError(cancelled);}
                        }));
                    }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                    String roster="(SELECT policy_hash FROM r27_live_shadow WHERE status='"+
                            ImprovementStoreR31.PAIR_STATUS+"')";
                    assertEquals(2L,count(store,"SELECT count(*) FROM "+roster));
                    String originals="SELECT count(*) FROM r27_live_frozen WHERE policy_hash IN "+roster+
                            " AND target_ordinal="+from;
                    step(store,runtime,runtime.new LiveTask());
                    assertEquals(0L,count(store,"SELECT count(*) FROM r27_live_frozen WHERE policy_hash IN "+roster));
                    for(int k=0;k<3;k++){
                        history.get(n+k).openTime=System.currentTimeMillis()-600+k*200;
                        history.get(n+k).fetchTime=history.get(n+k).openTime+10;
                    }
                    assertEquals(3,R344B05CheckpointNativeTest.saveHistory(store,history.subList(n,n+3)));
                    assertEquals(0L,count(store,"SELECT count(*) FROM draws WHERE issue='"+
                            TargetIssueResolver.fromSequenceOrdinalSU1(from)+"'"));
                    step(store,runtime,runtime.new LiveTask());
                    checks.equal(2L,count(store,originals+
                            " AND status='FROZEN' AND hit=-1 AND frozen_at<deadline_at"),"Both arms frozen before label");
                    checks.equal(2L,count(store,"SELECT count(*) FROM r31_improvement_cost WHERE target_ordinal="+from+
                            " AND cpu_nanos>0"),"Two measured CPU costs");
                    step(store,runtime,runtime.new LiveTask());
                    assertEquals(2L,count(store,originals));
                    // Real elapsed time, even in the accelerated fixture. A returned freeze needs
                    // the full original margin before the *actual* draw as well as the scheduled draw.
                    String bound=" FROM r29_freeze_return_r24 WHERE policy_hash IN "+roster+" AND target_ordinal="+from;
                    checks.equal(2L,count(store,"SELECT count(*)"+bound+" AND on_time=1"),
                            "Both original writer returns were observed before the scheduled margin");
                    long returned=count(store,"SELECT max(returned_at)"+bound);
                    long earliest=returned+LiveShadowsR27.FREEZE_MARGIN_MS+2;
                    long remaining=earliest-System.currentTimeMillis();
                    if(remaining>0){
                        assertTrue(remaining<=LiveShadowsR27.FREEZE_MARGIN_MS+2);
                        Thread.sleep(remaining);
                    }
                    history.get(n+3).openTime=System.currentTimeMillis()-1;
                    assertTrue(history.get(n+3).openTime>returned+LiveShadowsR27.FREEZE_MARGIN_MS);
                    history.get(n+3).fetchTime=System.currentTimeMillis();
                    assertEquals(1,R344B05CheckpointNativeTest.saveHistory(store,history.subList(n+3,n+4)));
                    step(store,runtime,runtime.new LiveTask());
                    checks.equal(2L,count(store,originals+" AND hit IN (0,1) AND settled_at>frozen_at"),
                            "Same two originals settled");
                    checks.equal(0L,count(store,"SELECT count(*) FROM r27_eprocess WHERE policy_hash IN "+roster),
                            "Observer has no qualification");
                    assertEquals(0L,count(store,"SELECT count(*) FROM r31_improvement_claim"));
                    long paired=count(store,"SELECT count(*) FROM r27_live_frozen f JOIN r31_improvement_cost c"
                            +" USING(policy_hash,target_ordinal) WHERE f.policy_hash IN "+roster+" AND f.target_ordinal="+from
                            +" AND f.frozen_at<f.deadline_at AND f.settled_at>f.frozen_at AND f.hit IN (0,1)"
                            +" AND c.cpu_nanos>0 AND length(c.freeze_hash)=64");
                    checks.equal(2L,paired,"Both persisted measured rows belong to exactly this paired scope");
                    checks.record("observers",java.util.Map.of("target",from,"acceleratedFixture",true,
                            "measuredSettled",paired,"claims",count(store,"SELECT count(*) FROM r31_improvement_claim"),
                            "formalProcesses",count(store,"SELECT count(*) FROM r27_eprocess WHERE policy_hash IN "+roster)));
                    checks.database("ENGINEERING_SYNTHETIC",TargetIssueResolver.fromSequenceOrdinalSU1(from),from-1,
                            com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(db));
                    System.out.println("R24_OBSERVERS accelerated_fixture=true measured=2 settled=2 claims=0 eprocess=0");
                }
            }finally{store.close();}
        };
    }

    static String publishPinnedCursor(DbStore store)throws Exception {
        return publishPinnedCursor(store,false);
    }
    private static String publishPinnedCursor(DbStore store,boolean staged)throws Exception {
        com.ethk3.novaonepro.Field173NativeEvidence.prepareResearchSchema(store);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_B05_CASE_SCHEMA"),db->{
            RuntimeSchemaR26.ensure(db);
            SchemaR27.ensure(db);
            for(String ddl:EvolutionPublicationStoreR31.DDL)db.execSQL(ddl);
            return 0;
        });
        com.ethk3.novaonepro.SchemaDomainCoordinatorR926.prepareResearchFunnelR344(store.readable(),store.coordinatorForResearchR952(),()->false);
        int inputRows = 3 * SplitR27.BLOCK + 64;
        ReplayDatasetBuildR341 original=staged?ReplayDatasetBuildR341.read(store.readable()):null;
        boolean committed=staged&&original==null&&count(store,"SELECT count(*) FROM r27_replay_dataset")>0;
        if(original==null&&!committed){
            assertEquals(inputRows,R344B05CheckpointNativeTest.saveHistory(store,canonicalHistory(inputRows)));
            if(staged){
                try(RuntimeR27 staging=new RuntimeR27(store,TEST_OWNER)){
                    RuntimeR27.DatasetTask task=staging.new DatasetTask();
                    for(int page=0;page<15;page++){
                        step(store,staging,task);
                        original=ReplayDatasetBuildR341.read(store.readable());
                        if(original!=null&&original.complete())break;
                    }
                }
                // Restart the worker. DbStore.close does not close the process singleton.
            }
        }
        String expected=null;
        if(staged){
            // If a prior process left a complete preparation in this sandbox,
            // never replace its rows, times or progression with a fresh fixture.
            ReplayDatasetBuildR341 retained=ReplayDatasetBuildR341.read(store.readable());
            List<com.ethk3.novaonepro.Models.Draw> generated=canonicalHistory(inputRows);
            String latest=generated.get(inputRows-1).issue;
            ReplayDatasetR27 d;
            if(!committed){
                assertNotNull(retained);assertNotNull(original);assertEquals(original.raw,retained.raw);
                assertTrue(retained.complete());assertEquals(inputRows,retained.rows);
                assertEquals(0L,count(store,"SELECT count(*) FROM r27_replay_dataset"));
                assertNull(ReplayPinReadbackR24.pendingCommit(store.readable(),latest));
                d=retained.assemble(store.readable());
                try(RuntimeR27 owner=new RuntimeR27(store,TEST_OWNER)){
                    assertEquals(1L,step(store,owner,owner.new DatasetTask()).units);
                }
                System.out.println("R24_STAGED pages="+retained.pages+" rows="+retained.rows+" expected="+d.datasetHash);
            }else{
                assertNull(retained);
                String hash=ReplayPinReadbackR24.pendingCommit(store.readable(),latest);
                assertNotNull(hash);
                d=ResearchInputPinR30R1.forDatasetOwnerR24(store.readable(),hash).pin.data;
            }
            assertTrue(!EvolutionPublicationStoreR31.CursorState.capture(store.readable(),RuntimeR27.LOOP).exists);
            assertNull(ReplayDatasetBuildR341.read(store.readable()));
            assertNull(ReplayPinReadbackR24.pendingCommit(store.readable(),generated.get(inputRows-2).issue));
            assertEquals(d.datasetHash,ReplayPinReadbackR24.pendingCommit(store.readable(),latest));
            assertEquals(inputRows,d.size());
            for(int i=0;i<inputRows;i++){
                assertEquals(generated.get(i).issue,d.issues[i]);
                org.junit.Assert.assertArrayEquals(generated.get(i).numbers,d.draws[i]);
            }
            expected=d.datasetHash;
            System.out.println("R24_NO_CURSOR rows="+inputRows+" retained="+committed+" expected="+expected);
        }
        try(RuntimeR27 runtime=new RuntimeR27(store,TEST_OWNER)){
            RuntimeR27.DatasetTask dataset=runtime.new DatasetTask();
            String published=null;
            ResearchPoolR27.Outcome last=null;
            for(int page=0;page<16&&published==null;page++){
                last=step(store,runtime,dataset);
                Object hash=ReplayKnowledgeStoreR31.report(store.readable()).get("datasetHash");
                if(hash instanceof String)published=(String)hash;
            }
            assertNotNull("The production DatasetTask persisted its fixed original. Last result: " + last.reason
                    + " / " + last.cursor + " / " + last.latest,published);
            if(staged){
                assertEquals(expected,published);
                assertEquals(1L,last.units);
                assertNull(ReplayDatasetBuildR341.read(store.readable()));
                assertEquals(1L,count(store,"SELECT count(*) FROM r27_replay_dataset"));
                assertEquals(1L,count(store,"SELECT count(*) FROM r30r1_analysis_run WHERE status='INPUT_DATASET_PINNED'"));
            }
            assertEquals(1L,researchSlicesR24(store,runtime,runtime.new EvolutionTask()).units);
            EvolutionPublicationStoreR31.CursorState state=EvolutionPublicationStoreR31.CursorState.capture(store.readable(),RuntimeR27.LOOP);
            assertEquals(published,state.dataset);
            assertEquals(2L,state.step);
            return published;
        }
    }

    private static List<com.ethk3.novaonepro.Models.Draw> canonicalHistory(int rows){
        List<com.ethk3.novaonepro.Models.Draw> history=new ArrayList<>();
        long now=System.currentTimeMillis();
        long first=TargetIssueResolver.sequenceOrdinalSU1("202611250001");
        java.util.Random random=new java.util.Random(344026);
        for(int n=0;n<rows;n++){
            com.ethk3.novaonepro.Models.Draw row=new com.ethk3.novaonepro.Models.Draw();
            row.issue=TargetIssueResolver.fromSequenceOrdinalSU1(first+n);
            row.openTime=now-2_000L-(rows-1-n)*60_000L;row.fetchTime=row.openTime+100;
            for(int k=0;k<10;k++)row.numbers[k]=k+1;
            for(int k=9;k>0;k--){int slot=random.nextInt(k+1),swap=row.numbers[k];row.numbers[k]=row.numbers[slot];row.numbers[slot]=swap;}
            history.add(row);
        }
        return history;
    }

    static RuntimeCoordinatorR26.Claim claim(DbStore store,String task){
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(RuntimeCoordinatorR26.controlContextR31("R344_B05_CASE_CLAIM"),db->{
            String boot=IssueTimelineWriterR30.bootId();
            db.execSQL("INSERT OR IGNORE INTO r26_session(session_id,user_enabled,boot_id,state,heartbeat,actual_progress) VALUES(?,1,?,'RUNNING',?,0)",
                    new Object[]{TEST_OWNER,boot,System.currentTimeMillis()});
            db.execSQL("INSERT OR IGNORE INTO r26_task(task_id,lane,mechanism,status) VALUES(?,'P2','REPLAY','READY')",new Object[]{task});
            db.execSQL("UPDATE r31_task_lease SET deadline_elapsed_ms=0,next_elapsed_ms=0 WHERE task_id=? AND owner_epoch=?",
                    new Object[]{task,TEST_OWNER});
            RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.claimWithinR31(db,task,TEST_OWNER,"R27",null);
            assertNotNull("The real writer granted a durable task lease",claim);
            return claim;
        });
    }

    private static ResearchPoolR27.Outcome step(DbStore store,RuntimeR27 runtime,ResearchPoolR27.Task task)throws Exception {
        R344B05CheckpointNativeTest.drainWriter(store);
        RuntimeCoordinatorR26.bindBackgroundClaim(claim(store,task.id()));
        try{return task.step(runtime.pool().new Worker(store.readable(),"B05-signed-case"));}
        finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
    }
    private static com.ethk3.novaonepro.DatabaseCoordinator.WriteContext migration(String operation) {
        return com.ethk3.novaonepro.DatabaseCoordinator.WriteContext.of(com.ethk3.novaonepro.DatabaseCoordinator.WriteClass.MIGRATION,operation);
    }
    private static void mutate(DbStore store,String sql,Object... bindings){
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_B05_CASE_FAULT"),db->{db.execSQL(sql,bindings);return 0;});
    }
    private static void pinFault(DbStore store,String trigger,String sql,Object... bindings){
        String ddl=scalar(store,"SELECT sql FROM sqlite_master WHERE name=?",trigger);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_B05_PIN_FAULT"),db->{
            db.execSQL("DROP TRIGGER "+trigger);
            db.execSQL(sql,bindings);
            db.execSQL(ddl);
            return 0;
        });
    }
    private static long projections(DbStore store){
        String operation="R27_"+com.ethk3.novaonepro.DatabaseCoordinator.ReplayDatasetPhaseR344.RECOVERY.operation;
        return count(store,"SELECT count(*) FROM r31_commit_receipt WHERE operation=? AND task_id=?",operation,DATASET_TASK);
    }
    private static long count(DbStore store,String sql,String... binds){return android.database.DatabaseUtils.longForQuery(store.readable(),sql,binds);}
    private static String scalar(DbStore store,String sql,String... binds){
        try(Cursor row=store.readable().rawQuery(sql,binds)){assertTrue(row.moveToFirst());return row.getString(0);}
    }
    private static String causes(Throwable failure){
        StringBuilder reason=new StringBuilder();
        for(Throwable cause=failure;cause!=null;cause=cause.getCause())reason.append(cause.getMessage()).append('|');
        return reason.toString();
    }

    private static ReplayDatasetR27 developmentHistory() {
        ReplayDatasetR27 synthetic = ReplayDatasetR27.synthetic(200, 343028L, new int[0]);
        long start = TargetIssueResolver.sequenceOrdinalSU1("202611240001");
        List<ReplayDatasetR27.Row> rows = new ArrayList<>(synthetic.size());
        for (int i = 0; i < synthetic.size(); i++) {
            long ordinal = start + i;
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal), ordinal, synthetic.draws[i]));
        }
        return ReplayDatasetR27.of(rows);
    }

    private static PolicySpecR27 policy(String ast) {
        return new PolicySpecR27(PolicyAstR27.parse(ast), 1, PolicySpecR27.Rule.QUANTILE,
                0d, .15d, 1d, true, .01d, .01d,
                IdeaFamilyR27.meta("I09", LOOP, 1, 343028L, "Synthetic database exercise"));
    }

    private static ReplayScoreR27 score(String split, int scheduled, int actions, double utility) {
        ReplayEvaluatorR27.Trace trace = new ReplayEvaluatorR27.Trace(scheduled, 0, scheduled, 1, 1d);
        for (int i = 0; i < scheduled; i++) {
            trace.skipped[i] = false;
            trace.act[i] = i < actions;
            trace.hit[i] = (byte) (trace.act[i] && i % 2 == 0 ? 1 : 0);
            trace.pHit[i] = .3d;
            trace.pActual[i] = .1d;
            trace.u[i] = utility;
        }
        return ReplayScoreR27.of(split, trace, 0, scheduled);
    }

    private static void putScores(DbStore store, EvalContextR27 eval, PolicySpecR27 first,
            PolicySpecR27 second, int scheduled, int actions, double utility) {
        StoreR27.EvolutionSink scores = new StoreR27.EvolutionSink(LOOP, eval.data.issues[0]);
        scores.score(first.policyHash(), eval.data.datasetHash, score(SplitR27.SELECT, 40, 40, 0.2));
        scores.score(second.policyHash(), eval.data.datasetHash, score(SplitR27.SELECT, scheduled, actions, utility));
        write(store, scores.batch);
    }

    private static long eligibleScoreRows(SQLiteDatabase db, String dataset) {
        try (Cursor rows = db.rawQuery("SELECT count(*) FROM r27_replay_score WHERE dataset_hash=? "
                + "AND split=? AND n_sched>=30 AND n_act>0 AND paired_u_lcb>0", new String[]{dataset, SplitR27.SELECT})) {
            assertTrue(rows.moveToFirst());
            return rows.getLong(0);
        }
    }

    private static void write(DbStore store, ResearchWriteQueueR27.Batch batch) {
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(LOOP, db -> {
            ResearchWriteQueueR27.execute(db, batch, LOOP);
            return 0;
        });
    }
}
