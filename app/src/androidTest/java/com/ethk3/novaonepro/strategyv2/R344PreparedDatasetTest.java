package com.ethk3.novaonepro.strategyv2;

import android.database.DatabaseUtils;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DatabaseCoordinator.ReplayDatasetPhaseR344;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.RealtimePressureGateR811;
import com.ethk3.novaonepro.SchemaDomainCoordinatorR926;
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
                Field173NativeEvidence.prepareResearchSchema(store);
                DatabaseCoordinator coordinator=store.coordinatorForResearchR952();
                String boot=IssueTimelineWriterR30.bootId();
                long wall=System.currentTimeMillis();
                coordinator.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"R344_TEST_DATASET_SCHEMA"),db->{
                    RuntimeSchemaR26.ensure(db);
                    SchemaDomainCoordinatorR926.migrateR31Observations(db);
                    SchemaDomainCoordinatorR926.migrateR31WriteProtocol(db);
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
