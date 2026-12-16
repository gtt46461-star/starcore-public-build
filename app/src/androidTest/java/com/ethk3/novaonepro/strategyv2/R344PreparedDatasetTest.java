package com.ethk3.novaonepro.strategyv2;

import android.database.DatabaseUtils;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DatabaseCoordinator.ReplayDatasetPhaseR344;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.RealtimePressureGateR811;
import com.ethk3.novaonepro.SettlementExecutionGateR819;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class R344PreparedDatasetTest {
    private static final String TASK="r27-replay-dataset", OWNER="engineering-r344-dataset", HEAD="202611270600";

    @Test public void agedPreparedPageGetsOneRealWriterTurn() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                schema(store);
                DatabaseCoordinator coordinator=store.coordinatorForResearchR952();
                String boot=IssueTimelineWriterR30.bootId();
                long wall=System.currentTimeMillis();
                coordinator.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"R344_TEST_DATASET_SCHEMA"),db->{
                    db.execSQL("CREATE TABLE r344_dataset_fixture(k TEXT PRIMARY KEY, value INTEGER NOT NULL)");
                    db.execSQL("INSERT INTO r26_session(session_id,user_enabled,boot_id,state,heartbeat,actual_progress) VALUES(?,1,?,'RUNNING',?,0)",
                            new Object[]{OWNER,boot,wall});
                    db.execSQL("INSERT OR REPLACE INTO r26_task(task_id,lane,mechanism,owner,fence,status) VALUES(?,'P2','r344-fixture',?,1,'RUNNING')",
                            new Object[]{TASK,OWNER});
                    db.execSQL("INSERT OR REPLACE INTO r31_task_lease(task_id,owner_epoch,fence,boot_id,deadline_elapsed_ms,next_elapsed_ms) VALUES(?,?,1,?,?,0)",
                            new Object[]{TASK,OWNER,boot,SystemClock.elapsedRealtime()+120_000});
                    return 0;
                });
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                RuntimeCoordinatorR26.bindBackgroundClaim(new RuntimeCoordinatorR26.Claim(TASK,OWNER,1,0));
                ResearchWriteQueueR27.ImmutableBatch page=prepared(1,1);
                DatabaseCoordinator.replayDatasetDueR341(HEAD);
                DatabaseCoordinator.replayDatasetUnavailableR341(HEAD);
                DatabaseCoordinator.replayDatasetDueR341(HEAD);
                RealtimePressureGateR811.beginAnalysis();
                long began=SystemClock.elapsedRealtime();
                try {
                    assertFalse(submit(queue,page));
                    Thread.sleep(30_000);
                    assertTrue(RealtimePressureGateR811.hasActiveCriticalWork());
                    assertTrue(SettlementExecutionGateR819.tryEnter());
                    try {
                        assertFalse(submit(queue,page));
                        assertEquals(0L,rows(store));
                    } finally { SettlementExecutionGateR819.exit(); }
                    assertTrue(submit(queue,page));
                    assertEquals(1L,rows(store));
                    checks.record("continuousPressureMs",SystemClock.elapsedRealtime()-began);
                } finally { RealtimePressureGateR811.endAnalysis(); }

                assertTrue(submit(queue,page));
                assertEquals(1L,rows(store));
                assertEquals(1L,DatabaseUtils.longForQuery(store.readable(),
                        "SELECT count(*) FROM r31_commit_receipt WHERE commit_key=? AND payload_hash=?",
                        new String[]{page.commitKey,page.payloadHash}));
                RuntimeCoordinatorR26.bindBackgroundClaim(new RuntimeCoordinatorR26.Claim(TASK,OWNER,2,0));
                try {
                    submit(queue,prepared(2,2));
                    fail("Wrong task fence wrote to the dataset");
                } catch (IllegalStateException stale) {
                    assertTrue(stale.toString(),stale instanceof DatabaseCoordinator.WriteRejectedR31);
                    assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,
                            ((DatabaseCoordinator.WriteRejectedR31)stale).commitOutcome);
                }
                assertEquals(1L,rows(store));
                checks.require(rows(store)==1L,"Exactly the reviewed page is committed and read back");
                checks.record("pageCommit",page.commitKey);
                checks.record("pagePayload",page.payloadHash);
                checks.record("inputSnapshot",page.identityR31.inputSnapshot);
                checks.record("owner",OWNER);
                checks.record("fence",1);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",
                        com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                        "Prepared replay page commit and stale lease rejection");
            } finally {
                RuntimeCoordinatorR26.bindBackgroundClaim(null);
                DatabaseCoordinator.replayDatasetUnavailableR341(HEAD);
                store.close();
            }
        });
    }

    private static RetentionMigrationR34.Session migrationSession(DbStore store,String owner) {
        RetentionMigrationR34.Writer writer=(context,step)->store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(context,db->{
            step.run(db);return null;
        });
        return new RetentionMigrationR34.Session(store.readable(),writer,owner);
    }

    public static void stopAfterCommittedUnit() throws Exception {
        android.content.Context app=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        android.os.Bundle arguments=androidx.test.platform.app.InstrumentationRegistry.getArguments();
        int expected=Integer.parseInt(arguments.getString("r344BeforeCount"));
        DbStore store=new DbStore(app);
        try{
            if(expected==0)
                com.ethk3.novaonepro.SchemaDomainCoordinatorR926.prepareResearchFunnelR344(store.readable(),store.coordinatorForResearchR952(),()->false);
            String owner="engineering-"+java.util.UUID.randomUUID();
            RetentionMigrationR34.Session session=migrationSession(store,owner);
            long before=count(store.readable(),"SELECT count(*) FROM r34_schema_unit_receipt");
            assertEquals(expected,before);
            boolean done=false;
            long end=SystemClock.elapsedRealtime()+45000;
            long after=before;
            while(!done && after==before && SystemClock.elapsedRealtime()<end){
                done=session.step();
                after=count(store.readable(),"SELECT count(*) FROM r34_schema_unit_receipt");
            }
            assertEquals(before+1,after);
            org.json.JSONObject actual=new org.json.JSONObject().put("before",before).put("after",after)
                    .put("prepareNs",session.prepareNanos).put("queueNs",session.queueNanos).put("sqlNs",session.sqlNanos)
                    .put("source",com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26).put("pid",android.os.Process.myPid())
                    .put("owner",owner).put("done",done).put("unitCount",SchemaUnitPlanR34.PROTECTED_TABLES_095.size());
            try(android.database.Cursor c=store.readable().rawQuery("SELECT phase,unit_index,source_table,commit_key,payload_hash,owner_fence FROM r34_schema_unit_receipt WHERE owner_epoch=?",new String[]{owner})){
                assertTrue(c.moveToFirst());
                actual.put("phase",c.getString(0)).put("index",c.getInt(1)).put("table",c.getString(2)).put("commitKey",c.getString(3)).put("payloadHash",c.getString(4)).put("fence",c.getLong(5));
                assertFalse(c.moveToNext());
            }
            com.ethk3.novaonepro.R344B03SchedulerNativeTest.emit("r344Unit",actual);
            SystemClock.sleep(120000);
            fail("Host did not stop the live process following the verified unit commit");
        }finally{store.close();}
    }

    public static void startupNegatives() throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                schema(store);
                RetentionMigrationR34.Session stale=migrationSession(store,"first-owner");
                stale.step();
                RetentionMigrationR34.Session current=migrationSession(store,"successor-owner");
                current.step();
                long before=count(store.readable(),"SELECT count(*) FROM r34_schema_unit_receipt");
                try{stale.step();fail("Fenced owner admitted");}
                catch(IllegalStateException expected){checks.equal("R34_STALE_MIGRATION_OWNER",expected.getMessage(),"Stale owner refused");}
                checks.equal(before,count(store.readable(),"SELECT count(*) FROM r34_schema_unit_receipt"),"Refused owner advanced no unit");
                try{com.ethk3.novaonepro.SchemaDomainCoordinatorR926.prepareResearchFunnelR344(store.readable(),store.coordinatorForResearchR952(),()->true);fail("Cancelled cache admitted");}
                catch(IllegalStateException expected){checks.equal("R34_STARTUP_CANCELLED",expected.getMessage(),"Cancel checked on an installed schema");}
                R341StartupTestCases.invalidatedSourceProof(app);
                String prior=RuntimeCoordinatorR26.startupDependencyRevisionR342(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_CHANGED_INPUT_PROOF"),db->{
                    db.execSQL("CREATE TABLE r344_changed_schema(unit INTEGER)");return null;
                });
                String next=RuntimeCoordinatorR26.startupDependencyRevisionR342(store);
                checks.require(!prior.equals(next),"DDL changes the live dependency");
                checks.record("beforeRevision",prior);checks.record("afterRevision",next);
                checks.record("receiptsAfterReject",before);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),"Changed original, cancelled cache and stale owner");
            }finally{store.close();}
        });
    }

    private static DatabaseCoordinator.WriteContext migration(String operation) {
        return DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,operation);
    }

    private static void schema(DbStore store) {
        Field173NativeEvidence.prepareResearchSchema(store);
        DatabaseCoordinator coordinator=store.coordinatorForResearchR952();
        coordinator.runAtomicWriteOrThrowF01(migration("R344_FIXTURE_STARTUP"),db->{
            RuntimeSchemaR26.ensure(db);
            SchemaR27.ensure(db);
            return null;
        });
        com.ethk3.novaonepro.SchemaDomainCoordinatorR926.prepareResearchFunnelR344(store.readable(),coordinator,()->false);
    }

    private static RuntimeCoordinatorR26.Claim startClaim(DbStore store) {
        return startClaim(store,TASK);
    }
    private static RuntimeCoordinatorR26.Claim startClaim(DbStore store,String task) {
        String boot=IssueTimelineWriterR30.bootId();
        return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                RuntimeCoordinatorR26.controlContextR31("R344_FIXTURE_CLAIM"),db->{
            db.execSQL("INSERT OR IGNORE INTO r26_session(session_id,user_enabled,boot_id,state,heartbeat,actual_progress) VALUES(?,1,?,'RUNNING',?,0)",
                    new Object[]{OWNER,boot,System.currentTimeMillis()});
            db.execSQL("INSERT OR IGNORE INTO r26_task(task_id,lane,mechanism,status) VALUES(?,'P2','REPLAY','READY')",new Object[]{task});
            RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.claimWithinR31(db,task,OWNER,"R27",null);
            assertNotNull("actual lease admission",claim);
            RuntimeCoordinatorR26.requireFence(db,claim);
            return claim;
        });
    }

    private static com.ethk3.novaonepro.Models.Draw draw(String issue,long open) {
        com.ethk3.novaonepro.Models.Draw row=new com.ethk3.novaonepro.Models.Draw();
        row.issue=issue;
        row.openTime=open;
        row.fetchTime=open+200;
        for(int i=0;i<10;i++)row.numbers[i]=i+1;
        return row;
    }

    private static long count(android.database.sqlite.SQLiteDatabase db,String sql,String... args) {
        return DatabaseUtils.longForQuery(db,sql,args.length==0?null:args);
    }

    private static java.util.Map<String,Object> work(DbStore store) {
        return ResearchStoreR30R1.ownedWorkR344(store.readable(),OWNER).get(TASK);
    }

    private static boolean submitTruncatedOriginal(DbStore store,RuntimeCoordinatorR26.Claim claim,String input) {
        String run=HashingSU1.fields("truncated-research"),key=HashingSU1.fields("truncated-receipt");
        ResearchWriteQueueR27.ImmutableBatch batch=new ResearchWriteQueueR27.Batch()
                .add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",run,input,
                        StatsR27.sha256("truncated-policy"),"SELECT",com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,
                        0,0,0,StatsR27.sha256("{"),"COMMITTED","{",2L)
                .prepareR31("R344_TRUNCATED_ORIGINAL",key,TASK,OWNER,claim.fence,input,2,"R344_NEGATIVE");
        return new ResearchWriteQueueR27(store).submit(batch.operation,batch,()->false);
    }

    public static void placeholderRejected() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            ResearchPoolR27 other=null;
            try{
                schema(store);
                RuntimeCoordinatorR26.Claim claim=startClaim(store);
                RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                String run=HashingSU1.fields("disposable-empty-research"),input=HashingSU1.fields("no-dataset");
                String body="{}",contract=StatsR27.sha256(body),key=HashingSU1.fields("receipt-without-research");
                ResearchWriteQueueR27.ImmutableBatch placeholder=new ResearchWriteQueueR27.Batch()
                        .add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",run,input,
                            StatsR27.sha256("placeholder-policy"),"SELECT",com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,
                            0,0,0,contract,"COMMITTED",body,1L)
                        .prepareR31("R344_EMPTY_ENGINEERING_ORIGINAL",key,TASK,OWNER,claim.fence,input,1,"R344_NEGATIVE");
                checks.require(new ResearchWriteQueueR27(store).submit(placeholder.operation,placeholder,()->false),
                        "Disposable empty object really reached the sole writer");
                checks.equal(DatabaseCoordinator.CommitOutcome.COMMITTED,store.coordinatorForResearchR952().resolveCommitReceiptR31(placeholder.identityR31),
                        "Matching immutable receipt really exists");
                java.util.Map<String,Object> scoped=work(store);
                checks.equal(0L,scoped.get("artifactCommitted"),"Matching hashes of a placeholder cannot certify research");
                checks.equal(1L,scoped.get("unverified"),"Missing source original remains unknown");
                checks.record("placeholder",scoped);
                checks.record("runId",run);checks.record("commitKey",key);
                checks.equal(1L,count(store.readable(),"SELECT count(*) FROM r31_commit_receipt WHERE commit_key=? AND payload_hash=?",key,placeholder.payloadHash),"Orphan receipt retained");
                checks.require(submitTruncatedOriginal(store,claim,input),
                        "The incomplete disposable original has a real writer receipt");
                java.util.Map<String,Object> damaged=work(store);
                checks.equal(0L,damaged.get("artifactCommitted"),"Incomplete records cannot prove work");
                checks.equal(2L,damaged.get("unverified"),"Both invalid originals remain visible to this owner");
                checks.record("truncated",damaged);
                RuntimeCoordinatorR26.Claim different=new RuntimeCoordinatorR26.Claim(TASK,"other-fault-owner",claim.fence,0);
                RuntimeException foreignFault=null;
                try {RuntimeCoordinatorR26.requireFence(store.readable(),different);}
                catch(IllegalStateException expected){foreignFault=expected;}
                assertNotNull("Another owner failed the production fence",foreignFault);
                RuntimeCoordinatorR26.unbindBackgroundClaimR31();
                other=new ResearchPoolR27(store,different.owner,1);
                other.record(TASK,null,foreignFault,new ResearchPoolR27.ResourceBudget(null,0,0,java.util.Collections.emptyMap()),0,null,"CLAIM_WAIT",0);
                checks.equal(1L,count(store.readable(),"SELECT count(*) FROM r31_runtime_fault WHERE owner_epoch=? AND task_id=?",different.owner,TASK),"Other owner fault was written");
                checks.equal(0L,count(store.readable(),"SELECT count(*) FROM r31_runtime_fault WHERE owner_epoch=? AND task_id=?",OWNER,TASK),"It was not attributed to the current owner");
                checks.equal(null,work(store).get("currentFaultFingerprint"),"Other owner's cause excluded from this report window");
                checks.record("foreignOwnerFaults",count(store.readable(),"SELECT count(*) FROM r31_runtime_fault WHERE owner_epoch=?",different.owner));
                RuntimeCoordinatorR26.RuntimeHealthSnapshot health=RuntimeCoordinatorR26.captureHealthSnapshotR31(store.readable(),OWNER,IssueTimelineWriterR30.bootId(),
                        System.currentTimeMillis(),SystemClock.elapsedRealtime(),"ALIVE_OWNER_RUNNING",null);
                java.util.Map<String,Object> task=null;
                for(java.util.Map<String,Object> candidate:health.tasksImmutable)if(TASK.equals(candidate.get("taskId")))task=candidate;
                assertNotNull(task);
                checks.equal(null,task.get("hasArtifact"),"Public task report keeps unsupported original unknown");
                checks.record("hasArtifactUnknown",task.containsKey("hasArtifact") && task.get("hasArtifact")==null);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),"Malformed input and a different owner's real fence rejection");
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();if(other!=null)other.close();store.close();}
        });
    }

    public static void realArtifactFunnel() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                schema(store);
                long wall=System.currentTimeMillis();
                assertEquals(2,store.saveDraws(java.util.Arrays.asList(draw("202611250100",wall-120000),draw("202611250101",wall-60000))));
                ReplayDatasetR27 data=StoreR27.loadDataset(store.readable(),2);
                assertEquals(2,data.size());
                RuntimeCoordinatorR26.Claim claim=startClaim(store);
                ResearchPoolR27 pool=new ResearchPoolR27(store,OWNER,1);
                ResearchPoolR27.ResourceBudget budget=new ResearchPoolR27.ResourceBudget(null,0,0,java.util.Collections.emptyMap());
                for(int i=0;i<100;i++) {
                    ResearchPoolR27.Outcome outcome=ResearchPoolR27.Outcome.idle(i==0?"NO_NEW_EVENT":"WAITING_SOURCE",0,0);
                    pool.record(TASK,outcome,null,budget,0,null,"CLAIM_WAIT",0);
                }
                java.util.Map<String,Object> waiting=work(store);
                checks.equal(100L,waiting.get("attempt"),"The actual observation writer counted one hundred attempts");
                checks.equal(0L,waiting.get("claim"),"Unclaimed waits have no observed claim");
                checks.equal(99L,waiting.get("wait"),"Dependency waits kept separately");
                checks.equal(1L,waiting.get("noNewEvent"),"No new event kept separately");
                checks.equal(0L,waiting.get("artifactCommitted"),"Waiting did not create an immutable original");
                checks.record("before",waiting);
                DatabaseCoordinator.replayDatasetDueR341(HEAD);
                long pressureStart=SystemClock.elapsedRealtime();
                RealtimePressureGateR811.beginAnalysis();
                try {
                    SystemClock.sleep(30500);
                } catch (RuntimeException failure) { RealtimePressureGateR811.endAnalysis(); throw failure; }
                // Renew an expired genuine lease through its original claim owner after the fair clock has aged.
                claim=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        RuntimeCoordinatorR26.controlContextR31("R344_RENEW_LEASE"),
                        db->RuntimeCoordinatorR26.claimWithinR31(db,TASK,OWNER,"R27",null));
                assertNotNull(claim);
                RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                long revision=ResearchInputPinR30R1.revision(store.readable(),data.datasetHash);
                ResearchWriteQueueR27.Batch body=new ResearchWriteQueueR27.Batch();
                ResearchInputPinR30R1.append(body,data,revision,wall);
                ReplayKnowledgeStoreR31.appendR31(body,data,revision,"NEW_INPUT_PINNED",wall);
                ReplayDatasetPhaseR344 phase=ReplayDatasetPhaseR344.PUBLICATION;
                ResearchWriteQueueR27.ImmutableBatch pin=body.prepareR31(phase.operation,HashingSU1.fields("b03-pin",data.datasetHash),
                        TASK,OWNER,claim.fence,data.datasetHash,1,"R344_DISPOSABLE_INGRESS");
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                assertFalse(queue.submit(pin.operation,pin,()->true,false,phase));
                try {queue.submit(pin.operation,pin,()->false,false,ReplayDatasetPhaseR344.PAGE);fail("phase mismatch accepted");}
                catch(IllegalArgumentException expected){checks.record("wrongPhase",expected.getMessage());}
                assertNull(ResearchInputPinR30R1.load(store.readable(),data.datasetHash));
                try {
                    checks.require(RealtimePressureGateR811.hasActiveCriticalWork(),"Broad pressure active on publication");
                    assertTrue(SettlementExecutionGateR819.tryEnter());
                    try {
                        java.util.Map<?,?> saturated=(java.util.Map<?,?>)DatabaseCoordinator.writeProtocolSnapshotR31().get("replayDatasetServiceR341");
                        checks.equal("SATURATED_ACTIVE_SETTLEMENT",saturated.get("status"),"Real settlement reported at the writer");
                        checks.record("settlementStatus",saturated.get("status"));
                        assertFalse(queue.submit(pin.operation,pin,()->false,false,phase));
                    }
                    finally {SettlementExecutionGateR819.exit();}
                    assertTrue(queue.submit(pin.operation,pin,()->false,false,phase));
                    checks.record("broadPressureMs",SystemClock.elapsedRealtime()-pressureStart);
                } finally {RealtimePressureGateR811.endAnalysis();}
                assertTrue(queue.submit(pin.operation,pin,()->false,false,phase));
                checks.equal(DatabaseCoordinator.CommitOutcome.COMMITTED,store.coordinatorForResearchR952().resolveCommitReceiptR31(pin.identityR31),"Original commit independently resolved");
                ResearchInputPinR30R1.Pin loaded=ResearchInputPinR30R1.load(store.readable(),data.datasetHash);
                checks.equal(2,loaded.data.size(),"Both ingress rows reopened");
                checks.equal(data.datasetHash,loaded.data.datasetHash,"Actual replay input");
                // The continuation releases its thread binding before the pool records the result.
                // The original receipt transaction still verifies the passed claim before closing its lease.
                RuntimeCoordinatorR26.unbindBackgroundClaimR31();
                pool.record(TASK,ResearchPoolR27.Outcome.progress(1,1),null,budget,200,claim,"PUBLISH",0);
                pool.record(TASK,ResearchPoolR27.Outcome.idle("COOPERATIVE_PREPARED_STEP",1,1),null,budget,0,null,"CONTROL",0);
                checks.equal(1L,count(store.readable(),"SELECT task_receipts_committed FROM r31_task_observation WHERE task_id=?",TASK),"Actual task receipt survived the publish and control attempts");
                java.util.Map<String,Object> after=work(store);
                checks.equal(1L,after.get("artifactCommitted"),"One producer object including replay");
                checks.equal(1L,after.get("claim"),"One observed publishing lease");
                checks.equal(1L,after.get("prepared"),"One immutable preparation");
                checks.equal(1L,after.get("admitted"),"A receipt replay does not re-enter business code");
                checks.equal(1L,after.get("control"),"Heartbeat accounted separately");
                checks.equal(0L,after.get("consumed"),"No produced model or proposal consumer was asserted");
                checks.equal(pin.commitKey,after.get("commitKey"),"Native SQLite writer receipt joined");
                checks.equal(after,work(store),"Re-reading the report counts nothing twice");
                checks.require(ResearchStoreR30R1.ownedWorkR344(store.readable(),"another-owner").isEmpty(),"Owner isolation");
                checks.record("after",after);
                checks.record("dataRows",loaded.data.size());
                checks.record("payloadHash",pin.payloadHash);
                checks.record("source",com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26);
                RuntimeCoordinatorR26.Claim next=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        RuntimeCoordinatorR26.controlContextR31("R344_NEXT_INPUT"),
                        db->RuntimeCoordinatorR26.claimWithinR31(db,TASK,OWNER,"R27",null));
                assertNotNull("Completed lease admits the next real input",next);
                RuntimeCoordinatorR26.bindBackgroundClaim(next);
                try {
                    checks.require(submitTruncatedOriginal(store,next,data.datasetHash),"Truncated neighbor committed");
                } finally {RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                java.util.Map<String,Object> mixed=work(store);
                checks.equal(1L,mixed.get("artifactCommitted"),"Healthy pinned input survives a broken neighbor");
                checks.equal(1L,mixed.get("unverified"),"Broken neighbor stays unknown");
                checks.equal(pin.commitKey,mixed.get("commitKey"),"Same real original reopens");
                checks.record("mixed",mixed);
                // Damage only the disposable observation link. The immutable ingress original and writer receipt survive.
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_NEGATIVE_LINK"),db->{
                    db.execSQL("UPDATE r344_research_object SET content_hash=? WHERE commit_key=?",
                            new Object[]{HashingSU1.fields("wrong proof"),pin.commitKey});
                    return null;
                });
                java.util.Map<String,Object> corrupt=work(store);
                checks.equal(0L,corrupt.get("artifactCommitted"),"Wrong original hash is excluded");
                checks.equal(2L,corrupt.get("unverified"),"Both damaged originals are visible");
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_FOREIGN_SOURCE"),db->{
                    db.execSQL("UPDATE r344_research_object SET source_commit='archived-source' WHERE commit_key=?",new Object[]{pin.commitKey});
                    return null;
                });
                checks.equal(0L,work(store).get("artifactCommitted"),"Cross-source artifact excluded");
                checks.equal(1L,count(store.readable(),"SELECT count(*) FROM r31_commit_receipt WHERE commit_key=?",pin.commitKey),"Orphan task receipt survives and counts zero");
                checks.record("corrupt",corrupt);
                checks.record("crossSource",work(store));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),"Two inserted calendar rows and a genuine immutable dataset");
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();store.close();}
        });
    }

    public static void groupedConsumption() throws Exception {
        Field173NativeEvidence.run(groupedCaseR24());
    }
    public static Field173NativeEvidence.CheckedCase groupedCaseR24(){
        return groupedCaseR24(false);
    }
    public static Field173NativeEvidence.CheckedCase groupedCaseR24(boolean priorFirst){
        return (app,checks)->{
            DbStore store=new DbStore(app);
            try {
                schema(store);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration("R344_EVOLUTION_SCHEMA"),db->{
                    for(String ddl:EvolutionPublicationStoreR31.DDL) db.execSQL(ddl);
                    return 0;
                });
                ResearchPoolR27 pool=new ResearchPoolR27(store,OWNER,1);
                try {
                    Map<String,Object> facts=groupedConsumerFixture(store,pool.new Worker(store.readable(),"engineering-consumer"),priorFirst);
                    if(priorFirst){
                        checks.equal(0L,facts.get("consumedAfterStale"),"No stale first-birth observation");
                        checks.equal("DUPLICATE_BEHAVIOR",facts.get("stateAfterRefresh"),"Earlier rejection is not an absent policy");
                        checks.equal(0L,facts.get("refreshReceipts"),"No first-birth receipt after live refresh");
                        checks.record("earlyRejection",facts);
                        checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                                "A rejected policy arrives after freeze and before publication");
                        return;
                    }
                    recordGroupedConsumer(checks,facts,com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()));
                } finally {RuntimeCoordinatorR26.unbindBackgroundClaimR31();pool.close();}
            } finally {store.close();}
        };
    }

    static void recordGroupedConsumer(Field173NativeEvidence.Checks checks,Map<String,Object> facts,String databaseIdentity) throws Exception {
        Map<?,?> report=(Map<?,?>)facts.get("report");
        checks.equal(facts.get("runId"),report.get("runId"),"Reopened producer identity");
        checks.equal(facts.get("receipt"),report.get("consumerReceiptHash"),"Reopened the original consumer receipt");
        checks.equal(1L,report.get("consumed"),"Exactly one produced run was consumed");
        checks.equal(0L,facts.get("consumedAfterStale"),"A changed input refused the prepared birth");
        checks.equal(0L,facts.get("rowsAfterAbort"),"The final callback rolled back the entire publication");
        checks.require(!facts.get("firstBirthChild").equals(facts.get("retryChild")),"An archived rejection cannot prove absence");
        checks.equal(1L,facts.get("receiptsAfterReplay"),"The duplicate commit reused its sole receipt");
        for(Map.Entry<String,Object> entry:facts.entrySet()) checks.record(entry.getKey(),entry.getValue());
        checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",databaseIdentity,
                "R03 production measurement, family proposal and BORN transaction on disposable generated draws");
    }

    private static RuntimeR27.StagedEvolutionR24 stagePublication(
            ResearchPoolR27.Worker worker,EvolutionPublicationStoreR31.Prepared publication)throws Exception{
        for(ResearchWriteQueueR27.Batch page:publication.stagingBatches()){
            if(page.ops.isEmpty()||page.ops.size()>8)throw new AssertionError("R24_STAGE_OPS:"+page.ops.size());
        }
        return RuntimeR27.stageEvolutionR24(worker,publication,3);
    }

    static Map<String,Object> groupedConsumerFixture(DbStore store,ResearchPoolR27.Worker worker) throws Exception {
        return groupedConsumerFixture(store,worker,false);
    }
    private static Map<String,Object> groupedConsumerFixture(DbStore store,ResearchPoolR27.Worker worker,boolean priorFirst) throws Exception {
        SQLiteDatabase db=worker.ro;
        Map<String,Object> facts=new LinkedHashMap<>();
        String source=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
        // Deterministic engineering input exercises the actual producer, family and birth gates.
        ReplayDatasetR27 generated=ReplayDatasetR27.synthetic(5000,901,new int[0]).planted(.8,902);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        long first=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1("202610240001");
        for(int i=0;i<generated.size();i++) rows.add(new ReplayDatasetR27.Row(
                com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(first+i),first+i,generated.draws[i]));
        ReplayDatasetR27 data=ReplayDatasetR27.of(rows);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data)) {
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null);
            String task=ResearchObservatoryR30R1.SCHEDULER_R335;
            RuntimeCoordinatorR26.bindBackgroundClaim(startClaim(store,TASK));
            long revision=SchemaR27.liveSourceRevision(db);
            ResearchWriteQueueR27.Batch pin=new ResearchWriteQueueR27.Batch();
            ResearchInputPinR30R1.append(pin,data,revision,1);
            RuntimeR27.submit(worker,"REPLAY_DATASET",pin,false,data.datasetHash);
            RuntimeCoordinatorR26.unbindBackgroundClaimR31();
            long start=System.nanoTime();
            Map<String,Object> frame=ResearchObservatoryR30R1.compute("R03",ctx,Collections.emptyList(),revision);
            RuntimeCoordinatorR26.Claim producer=startClaim(store,task);
            RuntimeCoordinatorR26.bindBackgroundClaim(producer);
            RuntimeR27.submit(worker,"RESEARCH_R03",ResearchObservatoryR30R1.product("R03",
                    ResearchMeasureKindR31.POSITION_COMPATIBILITY.name(),ctx,revision,frame,System.nanoTime()-start,2),false,data.datasetHash);
            RuntimeCoordinatorR26.unbindBackgroundClaimR31();
            ResearchPoolR27.ResourceBudget budget=new ResearchPoolR27.ResourceBudget(null,0,0,Collections.emptyMap());
            worker.pool().record(task,ResearchPoolR27.Outcome.progress(1,1),null,budget,0,producer,"PUBLISH",0);
            ResearchContextR30R1 research=ResearchContextR30R1.read(db,ctx);
            IdeaFamilyR27.Context idea=new IdeaFamilyR27.Context();
            idea.generation=0;idea.maxDepth=BirthGateR27.MAX_DEPTH;idea.evaluation=ctx;idea.research=research;
            PolicySpecR27 selected=null;
            for(long seed=1;seed<=100 && selected==null;seed++) {
                PolicySpecR27 candidate=research.proposeFamilyR31(new IdeaI04CrossPositionR27(),new StatsR27.SplitMix(seed),idea);
                if(!ResearchContextR30R1.references(candidate).isEmpty()) selected=candidate;
            }
            assertNotNull("The family must reference a produced R03 input",selected);
            String child=selected.policyHash(),run=ResearchContextR30R1.references(selected).get(0);
            // One publication, two independent duties. A child with an old
            // REJECTED row can never attest ABSENT -> BORN for a research run.
            // Exercise the ordinary new-input retry on a distinct graph.
            IdeaFamilyR27.Context other=new IdeaFamilyR27.Context();
            other.evaluation=ctx;other.maxDepth=BirthGateR27.MAX_DEPTH;
            BirthGateR27 gate=new BirthGateR27(cache,ctx.split.trainTo);
            assertTrue(gate.checkCandidate(selected).ok);
            PolicySpecR27 retry=null;
            for(long seed=1;seed<=100&&retry==null;seed++){
                var candidate=new IdeaI03TransitionChainR27().generate(new StatsR27.SplitMix(seed),other);
                if(candidate!=null&&ResearchContextR30R1.references(candidate).isEmpty()
                        &&gate.checkCandidate(candidate).ok)retry=candidate;
            }
            assertNotNull(retry);
            String retryKey=retry.policyHash();
            assertFalse(retryKey.equals(child));
            facts.put("firstBirthChild",child);facts.put("retryChild",retryKey);
            String birthIssue=data.issues[data.size()-1];
            StoreR27.EvolutionSink stage=new StoreR27.EvolutionSink(RuntimeR27.LOOP,birthIssue);
            EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
            cfg.nullControl=false;
            try(EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,stage,()->1)) {
                loop.addPendingForTest(selected);
                loop.addPendingForTest(retry);
                loop.researchContext=research;
                loop.stageResearchHypotheses(stage.batch,3);
                RuntimeCoordinatorR26.Claim claim=startClaim(store,"r27-evolution");
                RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                RuntimeR27.submit(worker,"EVOLUTION_HYPOTHESES",stage.batch,false,data.datasetHash);
                StoreR27.EvolutionSink birth=new StoreR27.EvolutionSink(RuntimeR27.LOOP,birthIssue);
                loop.setSink(birth);
                loop.step=3;
                String beforeGate=loop.snapshot();
                loop.revalidateResearchAdmissions(db);
                loop.step();
                assertEquals("BORN",loop.pendingState(child));
                assertEquals("BORN",loop.pendingState(retryKey));
                loop.commitResearchAdmissions(birth.batch,4);
                birth.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) VALUES(?,?,?,?,?,?,?)",
                        RuntimeR27.LOOP,loop.generation,loop.step,data.datasetHash,loop.rng.state,loop.snapshot(),System.currentTimeMillis());
                EvolutionPublicationStoreR31.CursorState expected=EvolutionPublicationStoreR31.CursorState.capture(db,RuntimeR27.LOOP);
                String reason="BIRTH_REJECTED(OUTPUT):AVAILABLE_ROWS=17",previous=StatsR27.sha256("R344_DISPOSABLE_OLDER_INPUT");
                try(EvolutionPublicationStoreR31.Prepared absent=RuntimeR27.prepareEvolutionPublicationR344(db,birth,claim,source,expected)) {
                    var staleTurn=stagePublication(worker,absent);
                    // This earlier-format policy lacks its rejection archive. It arrives after the new-input snapshot.
                    StoreR27.EvolutionSink legacy=new StoreR27.EvolutionSink(RuntimeR27.LOOP,birthIssue);
                    legacy.policy(priorFirst?selected:retry,"REJECTED",reason,0,previous);
                    ResearchWriteQueueR27.Batch legacyRow=new ResearchWriteQueueR27.Batch();
                    for(ResearchWriteQueueR27.Op op:legacy.batch.ops)
                        if(op.sql.startsWith("INSERT OR IGNORE INTO r27_policy(")) legacyRow.ops.add(op);
                    assertEquals(1,legacyRow.ops.size());
                    RuntimeR27.submit(worker,"ENGINEERING_LEGACY_REJECTION_ROW",legacyRow,false,previous);
                    try {staleTurn.publish();fail("Stale birth accepted");}
                    catch(RuntimeException stale) {if(!ResearchStoreR30R1.stale(stale))throw stale;}
                    long afterStale=count(db,"SELECT count(*) FROM r30r1_consume WHERE child_policy_hash=?",child);
                    assertEquals(0,afterStale);facts.put("consumedAfterStale",afterStale);
                }
                if(priorFirst){
                    // Replay the same checkpoint. The source admission changed, the
                    // candidate identity did not. Preserve the old rejection.
                    StoreR27.EvolutionSink cold=new StoreR27.EvolutionSink(RuntimeR27.LOOP,birthIssue);
                    try(var refreshed=EvolutionLoopR27.restore(beforeGate,cfg,cache,cold,()->1)){
                        refreshed.revalidateResearchAdmissions(db);
                        refreshed.step();
                        assertEquals("DUPLICATE_BEHAVIOR",refreshed.pendingState(child));
                        assertEquals("BORN",refreshed.pendingState(retryKey));
                        refreshed.commitResearchAdmissions(cold.batch,4);
                        cold.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor(loop,generation,step,dataset_hash,rng_state,snapshot,updated_at) VALUES(?,?,?,?,?,?,?)",
                                RuntimeR27.LOOP,refreshed.generation,refreshed.step,data.datasetHash,refreshed.rng.state,refreshed.snapshot(),System.currentTimeMillis());
                        try(var fresh=RuntimeR27.prepareEvolutionPublicationR344(db,cold,claim,source,expected)){
                            stagePublication(worker,fresh).publish();
                        }
                        assertEquals(1,count(db,"SELECT count(*) FROM r27_policy WHERE policy_hash=? AND dataset_hash=? AND state='REJECTED' AND state_reason=?",child,previous,reason));
                        assertEquals(1,count(db,"SELECT count(*) FROM r27_policy WHERE policy_hash=? AND dataset_hash=? AND state='BORN'",retryKey,data.datasetHash));
                        assertEquals(0,count(db,"SELECT count(*) FROM r344_research_object WHERE kind='CONSUME'"));
                        facts.put("stateAfterRefresh",refreshed.pendingState(child));
                        facts.put("refreshReceipts",count(db,"SELECT count(*) FROM r30r1_consume WHERE child_policy_hash=?",child));
                        return facts;
                    }
                }
                String archive="R27:REJECTED:"+retryKey+":"+previous;
                // Put the injected rollback on the original logical envelope,
                // before its operations and guards are frozen by the real owner.
                java.util.concurrent.atomic.AtomicBoolean abortOnce=new java.util.concurrent.atomic.AtomicBoolean(true);
                birth.batch.guardAfter(tx->{
                    if(abortOnce.getAndSet(false))throw new IllegalStateException("R344_ENGINEERING_AFTER_REAL_CONSUMER");
                    return 0;
                });
                try(EvolutionPublicationStoreR31.Prepared publication=RuntimeR27.prepareEvolutionPublicationR344(db,birth,claim,source,expected)) {
                    var admitted=stagePublication(worker,publication);
                    try {admitted.publish();fail("Injected abort committed");}
                    catch(RuntimeException failure) {
                        Throwable cause=failure;
                        while(cause.getCause()!=null && !("R344_ENGINEERING_AFTER_REAL_CONSUMER".equals(cause.getMessage()))) cause=cause.getCause();
                        assertEquals("R344_ENGINEERING_AFTER_REAL_CONSUMER",cause.getMessage());
                    }
                    long rolledBack=count(db,"SELECT (SELECT count(*) FROM r344_research_object WHERE kind='CONSUME')"
                            +"+(SELECT count(*) FROM r30r1_consume WHERE child_policy_hash=?)+(SELECT count(*) FROM r26_evolution WHERE attempt_id=?)"
                            +"+(SELECT count(*) FROM r27_policy WHERE policy_hash IN (?,?) AND state='BORN')",child,archive,child,retryKey);
                    assertEquals(0,rolledBack);facts.put("rowsAfterAbort",rolledBack);
                    assertEquals(1,count(db,"SELECT count(*) FROM r27_policy WHERE policy_hash=? AND state='REJECTED' AND dataset_hash=?",retryKey,previous));
                    assertEquals(0,count(db,"SELECT count(*) FROM r27_policy WHERE policy_hash=?",child));
                    ResearchWriteQueueR27.Batch finalBatch=admitted.publish();
                    String operation="EVOLUTION_STEP_"+EvolutionLoopR27.STEPS[3];

                    long archiveRows=count(db,"SELECT count(*) FROM r26_evolution WHERE attempt_id=? AND policy_hash=? AND operation=? AND category='ORIGINAL_INPUT_REJECTION'",archive,retryKey,reason);
                    assertEquals(1,archiveRows);facts.put("archivedPriorRejection",archiveRows);
                    assertEquals(2,count(db,"SELECT count(*) FROM r27_policy WHERE policy_hash IN (?,?) AND state='BORN' AND dataset_hash=?",child,retryKey,data.datasetHash));
                    assertEquals(0,count(db,"SELECT count(*) FROM r30r1_consume WHERE child_policy_hash=?",retryKey));
                    try(Cursor c=db.rawQuery("SELECT t.commit_key,t.task_id,t.owner_epoch,t.fence,t.input_snapshot,t.chunk_seq,t.operator_version,"
                            +"t.payload_hash,a.object_id,a.content_hash FROM r344_research_object a JOIN r31_commit_receipt t ON t.commit_key=a.commit_key"
                            +" AND t.payload_hash=a.payload_hash AND t.task_id=a.task AND t.owner_epoch=a.owner AND t.fence=a.fence AND t.input_snapshot=a.input_hash"
                            +" WHERE a.kind='CONSUME' AND a.task=? AND a.owner=? AND a.source_commit=?",new String[]{claim.task,claim.owner,source})) {
                        assertTrue("Grouped consumer must bind its actual writer",c.moveToFirst());
                        ResearchWriteQueueR27.ImmutableBatch same=finalBatch.prepareR31(operation,c.getString(0),c.getString(1),c.getString(2),
                                c.getLong(3),c.getString(4),c.getLong(5),c.getString(6));
                        assertEquals(c.getString(7),same.payloadHash);
                        facts.put("consumerCommitKey",same.commitKey);facts.put("consumerPayloadHash",same.payloadHash);
                        facts.put("proposal",c.getString(8));facts.put("receipt",c.getString(9));
                        assertFalse(c.moveToNext());
                        assertTrue(worker.writes().submit(operation,same,()->false,false));
                    }
                    long received=count(db,"SELECT count(*) FROM r30r1_consume WHERE child_policy_hash=?",child);
                    assertEquals(1,received);facts.put("receiptsAfterReplay",received);
                }
                Map<String,Object> reported=ResearchStoreR30R1.ownedWorkR344(db,claim.owner).get(task);
                assertNotNull(reported);
                for(String step:new String[]{"attempt","claim","prepared","admitted","artifactCommitted","consumed"})
                    assertEquals(step,1L,reported.get(step));
                assertEquals(run,reported.get("runId"));assertEquals(facts.get("receipt"),reported.get("consumerReceiptHash"));
                assertEquals(reported,ResearchStoreR30R1.ownedWorkR344(db,claim.owner).get(task));
                facts.put("report",reported);facts.put("runId",run);facts.put("childHash",child);facts.put("source",source);
                return facts;
            } finally {RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        }
    }

    public static void backlogRetry() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                schema(store);
                DatabaseCoordinator coordinator=store.coordinatorForResearchR952();
                coordinator.runAtomicWriteOrThrowF01(migration("R344_CURSOR_FIXTURE"),db->{
                    db.execSQL("CREATE TABLE r344_retry_cursor(id INTEGER PRIMARY KEY,cursor INTEGER NOT NULL)");
                    db.execSQL("INSERT INTO r344_retry_cursor VALUES(1,0)");
                    return null;
                });
                RuntimeCoordinatorR26.Claim claim=startClaim(store);
                RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                ResearchWriteQueueR27.ImmutableBatch slice=new ResearchWriteQueueR27.Batch()
                        .add("UPDATE r344_retry_cursor SET cursor=cursor+1 WHERE id=1 AND cursor=0")
                        .prepareR31("R344_BACKLOG_CURSOR",HashingSU1.fields("retry","1"),TASK,OWNER,claim.fence,HashingSU1.fields("input-page"),1,"R344_NATIVE");
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                for(int i=0;i<WriterHoldFaultsR31.RESEARCH_BACKPRESSURE_AT+4;i++)
                    WriterHoldFaultsR31.observe("R344_B03_HOLD",false,0,220,false,DatabaseCoordinator.CommitOutcome.COMMITTED);
                checks.require(WriterHoldFaultsR31.deferResearch(),"The actual hold outbox raised admission pressure");
                // A backlogged coordinator still owes one fair research transaction every five seconds.
                // Commit a separate prepared row in that slot before testing the next ordinary admission.
                ResearchWriteQueueR27.ImmutableBatch competitor=new ResearchWriteQueueR27.Batch()
                        .add("INSERT INTO r344_retry_cursor VALUES(2,0)")
                        .prepareR31("R344_COMPETING_RESEARCH",HashingSU1.fields("competing-fair-turn"),TASK,OWNER,
                                claim.fence,HashingSU1.fields("competing-input"),0,"R344_NATIVE");
                long turnDeadline=SystemClock.elapsedRealtime()+8000;
                boolean usedTurn=false;
                while (!usedTurn && SystemClock.elapsedRealtime()<turnDeadline) {
                    usedTurn=queue.submit(competitor.operation,competitor,()->false);
                    if (!usedTurn) SystemClock.sleep(25);
                }
                checks.require(usedTurn,"A real competing slice used the fair service slot");
                checks.equal(1L,count(store.readable(),"SELECT count(*) FROM r344_retry_cursor WHERE id=2"),"Competing research committed");
                checks.require(WriterHoldFaultsR31.deferResearch() && !DatabaseCoordinator.researchDataDueR335(),
                        "Backlog and occupied service slot at ordinary admission");
                checks.record("competingCommit",competitor.commitKey);
                DatabaseCoordinator.WriteContext ordinary=DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R27_"+slice.operation)
                        .withWorkload(slice.opCount,slice.bindBytes,slice.opCount,0,false);
                try {
                    coordinator.runIdempotentAtomicWriteR31(ordinary,slice.identityR31,db->{
                        ResearchWriteQueueR27.execute(db,slice,slice.operation);
                        return 0;
                    },0);
                    fail("Ordinary backlogged admission unexpectedly committed");
                } catch (DatabaseCoordinator.WriteRejectedR31 rejected) {
                    String reason=rejected.category+"/"+rejected.phase+"/"+rejected.commitOutcome+"/"+rejected.getCause().getMessage();
                    checks.equal("RESOURCE_QUEUE/ADMISSION/ROLLED_BACK/R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN",
                            reason,"The ordinary coordinator emitted the typed backlog refusal");
                    checks.record("rejection",reason);
                }
                checks.require(!queue.submit(slice.operation,slice,()->false),"Production admission rejected immutable slice");
                checks.equal(0L,count(store.readable(),"SELECT cursor FROM r344_retry_cursor WHERE id=1"),"Rolled-back cursor");
                checks.equal(0L,count(store.readable(),"SELECT count(*) FROM r31_commit_receipt WHERE commit_key=?",slice.commitKey),"No partial receipt");
                checks.record("pendingBefore",WriterHoldFaultsR31.snapshot().get("totalPendingOriginals"));
                long deadline=SystemClock.elapsedRealtime()+60000;
                while(WriterHoldFaultsR31.deferResearch() && SystemClock.elapsedRealtime()<deadline){
                    WriterHoldFaultsR31.drainControlSliceR32(store);SystemClock.sleep(100);
                }
                checks.require(!WriterHoldFaultsR31.deferResearch(),"Outbox retired actual verified originals");
                checks.require(queue.submit(slice.operation,slice,()->false),"Same frozen payload retried successfully");
                checks.require(queue.submit(slice.operation,slice,()->false),"Duplicate call resolved by its existing receipt");
                checks.equal(1L,count(store.readable(),"SELECT cursor FROM r344_retry_cursor WHERE id=1"),"Exactly one cursor increment");
                checks.equal(1L,count(store.readable(),"SELECT count(*) FROM r31_commit_receipt WHERE commit_key=? AND payload_hash=? AND input_snapshot=?",slice.commitKey,slice.payloadHash,slice.identityR31.inputSnapshot),"All three identities survived rejection and retry");
                checks.record("cursor",count(store.readable(),"SELECT cursor FROM r344_retry_cursor WHERE id=1"));
                checks.record("commitKey",slice.commitKey);checks.record("payloadHash",slice.payloadHash);
                checks.record("input",slice.identityR31.inputSnapshot);checks.record("resolved",coordinator.resolveCommitReceiptR31(slice.identityR31).name());
                new R335PreparedWriterRetryTest().deferredPreparedWriterCanResumeOnce();
                java.util.List<String> refusals=new java.util.ArrayList<>();
                for(String category:new String[]{"DEPENDENCY","RESOURCE_QUEUE"}){
                    String exact="R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN";
                    for(Object[] negative:new Object[][]{{"ADMISSION",DatabaseCoordinator.CommitOutcome.UNKNOWN,exact},{"ADMISSION",DatabaseCoordinator.CommitOutcome.COMMITTED,exact},{"BUSINESS",DatabaseCoordinator.CommitOutcome.ROLLED_BACK,exact},{"ADMISSION",DatabaseCoordinator.CommitOutcome.ROLLED_BACK,"OTHER_RESOURCE"}}) {
                        DatabaseCoordinator.WriteRejectedR31 error=new DatabaseCoordinator.WriteRejectedR31(category,"R344_BACKLOG_CURSOR",(String)negative[0],(DatabaseCoordinator.CommitOutcome)negative[1],new IllegalStateException((String)negative[2]));
                        checks.require(!ResearchWriteQueueR27.writerBusy(error),"Unsafe retry classification");
                        refusals.add(category+"/"+negative[0]+"/"+negative[1]+"/"+negative[2]);
                    }
                }
                checks.record("refusals",refusals);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(store.readable()),"One bounded cursor and the production fault outbox");
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();store.close();}
        });
    }

    private static ResearchWriteQueueR27.ImmutableBatch prepared(long fence,long number) {
        return new ResearchWriteQueueR27.Batch().add("INSERT INTO r344_dataset_fixture VALUES(?,?)","page-"+number,number)
                .prepareR31(ReplayDatasetPhaseR344.PAGE.operation,HashingSU1.fields("r344 page",Long.toString(number)),
                        TASK,OWNER,fence,HashingSU1.fields("r344 synthetic replay input"),number,"R344_ENGINEERING");
    }

    private static boolean submit(ResearchWriteQueueR27 queue,ResearchWriteQueueR27.ImmutableBatch page) {
        return queue.submit(page.operation,page,()->false,false,ReplayDatasetPhaseR344.PAGE);
    }

    private static long rows(DbStore store) {
        return DatabaseUtils.longForQuery(store.readable(),"SELECT count(*) FROM r344_dataset_fixture",null);
    }
}
