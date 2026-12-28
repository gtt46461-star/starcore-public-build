package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** An already handed-off durable draw must not starve the next canonical draw writer. */
public final class SettlementHandoff35AndroidTest {
    private static final String TASK = DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final String ISSUE = "202612280333";
    private static final String PREVIOUS = "202612280332";

    private static Models.Draw example(String issue) {
        Models.Draw row = new Models.Draw();
        row.issue = issue;
        row.openTime = com.ethk3.novaonepro.research.slowstage.StageClock.due(issue);
        row.fetchTime = row.openTime + 123L;
        row.sourceLine = "SYNTHETIC_HANDOFF_R35";
        for (int i = 0; i < 10; i++) row.numbers[i] = 1 + i;
        return row;
    }

    private static String scalar(SQLiteDatabase db, String query, String... args) {
        try (var c = db.rawQuery(query, args)) {
            assertTrue(query, c.moveToFirst());
            String value = c.getString(0);
            assertFalse(query, c.moveToNext());
            return value;
        }
    }

    private static boolean handoff(DbStore store, Models.Draw draw) {
        return SettlementTaskStoreR36.handoffCurrentExactR914(store, draw);
    }

    private static void checkIndexAndReopen(SQLiteDatabase db) {
        var contract = SchemaDomainCoordinatorR926.criticalContract();
        String index = SettlementTaskStoreR36.CLASS_INDEX_R35;
        String ddl = SettlementTaskStoreR36.CLASS_DDL_R35;
        String journal = SchemaDomainCoordinatorR926.TABLE_JOURNAL;
        String step = "R31_LEGACY_CRITICAL_DDL:" + V51ChecksumEngine.sha256(ddl);
        String installed = "SELECT sql FROM main.sqlite_master WHERE name=?";
        String receipt = "SELECT before_hash||':'||after_hash FROM " + journal
                + " WHERE domain=? AND revision=? AND step_id=? AND status='COMPLETED'";
        String[] proof = {contract.domain,Integer.toString(contract.revision),step};
        assertEquals(ddl, scalar(db, installed, index));
        assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(db,contract));
        String sealed = SchemaDomainCoordinatorR926.fingerprint(db,contract);
        String original = scalar(db,receipt,proof);
        assertTrue(original.endsWith(":" + sealed));
        assertEquals("2",scalar(db,"SELECT count(*) FROM " + TASK));
        // Reconstruct a two-draw predecessor entirely under a test rollback. Exercise both
        // the interrupted DDL and the successful migration without changing the outer seal.
        db.beginTransaction();
        try {
            db.execSQL("DROP INDEX " + index);
            db.execSQL("DELETE FROM " + journal + " WHERE domain=? AND revision=? AND step_id=?",proof);
            SchemaDomainCoordinatorR926.verifyAndStamp(db,contract);
            String prior = SchemaDomainCoordinatorR926.fingerprint(db,contract);
            assertNotEquals(prior,sealed);
            db.execSQL("SAVEPOINT interrupted");
            SettlementTaskStoreR36.migrateClassIndexR35(db);
            assertEquals(prior + ":" + sealed,scalar(db,receipt,proof));
            db.execSQL("ROLLBACK TO interrupted");
            db.execSQL("RELEASE interrupted");
            assertEquals("0",scalar(db,"SELECT COUNT(*) FROM main.sqlite_master WHERE name=?",index));
            assertEquals("0",scalar(db,"SELECT COUNT(*) FROM " + journal + " WHERE step_id=?",step));
            assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(db,contract));
            db.execSQL("CREATE INDEX " + index + " ON " + TASK + "(created_at)");
            try {
                SettlementTaskStoreR36.migrateClassIndexR35(db);
                fail("A different index with the same name was authenticated");
            } catch (IllegalStateException refused) {
                assertEquals("R35_SETTLEMENT_CLASS_UNKNOWN_DEFINITION",refused.getMessage());
            }
            db.execSQL("DROP INDEX " + index);
            db.execSQL("CREATE INDEX r35_unrelated_drift ON " + TASK + "(updated_at)");
            try {
                SettlementTaskStoreR36.migrateClassIndexR35(db);
                fail("A drifted prior catalogue was authenticated");
            } catch (DatabaseCoordinator.SchemaPendingR31 refused) {
                assertTrue(refused.getMessage(),refused.getMessage().contains("UNTRUSTED_CRITICAL"));
            }
            db.execSQL("DROP INDEX r35_unrelated_drift");
            SettlementTaskStoreR36.migrateClassIndexR35(db);
            SettlementTaskStoreR36.migrateClassIndexR35(db);
            assertEquals(ddl,scalar(db,installed,index));
            assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(db,contract));
            assertEquals(prior + ":" + sealed,scalar(db,receipt,proof));
            assertEquals("2",scalar(db,"SELECT count(*) FROM " + TASK));
        } finally {
            db.endTransaction();
        }
        try (SQLiteDatabase open=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)) {
            assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(open,contract));
            assertEquals(ddl,scalar(open,installed,index));
            assertEquals(original,scalar(open,receipt,proof));
            assertEquals("2",scalar(open,"SELECT count(*) FROM " + TASK));
            System.out.println("SYNTHETIC_SETTLEMENT_INDEX predecessor=2 rollback=OK drift=refused reopen=MATCH");
        }
    }


    private static void repeatAfterClaim(DbStore store,Models.Draw draw)throws Exception{
        SQLiteDatabase db=store.readable();
        String query="SELECT source||':'||updated_at||':'||status||':'||lease_owner||':'||lease_generation"
                +"||':'||lease_until||':'||next_attempt_at||':'||attempts||':'||process_boot_id FROM "
                +TASK+" WHERE target_issue=?";
        var claim=SettlementTaskStoreR36.claim(store,draw.issue,"R35_CURRENT_OWNER",System.currentTimeMillis());
        assertNotNull(claim);
        String active=scalar(db,query,ISSUE);
        assertTrue(active,active.contains(":RUNNING:R35_CURRENT_OWNER:1:"));
        int count=Integer.parseInt(scalar(db,"SELECT count(*) FROM handoff_audit35"));
        assertTrue(handoff(store,example(ISSUE)));
        assertEquals("a poll may not rewrite an active settlement lease",active,scalar(db,query,ISSUE));
        assertEquals(count,Integer.parseInt(scalar(db,"SELECT count(*) FROM handoff_audit35")));
        // A direct current claim records a different original source. Both
        // owners must keep the lease and the first progress time unchanged.
        db.execSQL("UPDATE "+TASK+" SET source='R915_CURRENT_ATOMIC_CLAIM' WHERE target_issue=?",new Object[]{ISSUE});
        String promoted=scalar(db,query,ISSUE);
        FutureTask<Boolean> duplicate=new FutureTask<>(()->handoff(store,example(ISSUE)));
        try(var held=DatabaseCoordinator.acquireWriterGuardCP3()){
            new Thread(duplicate,"r35-replay-held-claim").start();
            assertTrue("live lease inspection needs no writer",duplicate.get(1500,TimeUnit.MILLISECONDS));
        }
        assertEquals(promoted,scalar(db,query,ISSUE));
        String id=com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.feedbackIdR35(ISSUE);
        String value=scalar(db,"SELECT payload FROM r26_feedback WHERE event_id=?",id);
        db.execSQL("UPDATE r26_feedback SET payload='conflict' WHERE event_id=?",new Object[]{id});
        assertFalse("a lease cannot vouch for altered feedback",handoff(store,draw));
        db.execSQL("UPDATE r26_feedback SET payload=? WHERE event_id=?",new Object[]{value,id});
        assertEquals(promoted,scalar(db,query,ISSUE));
        try(var reopened=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            assertEquals(promoted,scalar(reopened,query,ISSUE));
            assertEquals("ok",scalar(reopened,"PRAGMA integrity_check"));
        }
        // Leave an expired claim. Later service recovery still owns claim
        // normalization, and the poll has to take the regular repair path.
        db.execSQL("UPDATE "+TASK+" SET lease_until=1 WHERE target_issue=?",new Object[]{ISSUE});
        assertTrue(handoff(store,draw));
        assertEquals("R914_AUTHORITATIVE_CURRENT_HANDOFF",scalar(db,"SELECT source FROM "+TASK+" WHERE target_issue=?",ISSUE));
        db.execSQL("UPDATE "+TASK+" SET status='RETRY_WAIT',lease_until=0,lease_owner='',next_attempt_at=0,"
                +"last_error='R344_WAIT_FROZEN_ORIGINAL' WHERE target_issue=?",new Object[]{ISSUE});
        String waiting=scalar(db,query,ISSUE);
        assertTrue(handoff(store,draw));
        assertEquals("a ready retry stays ready without changing its timestamp",waiting,scalar(db,query,ISSUE));
        db.execSQL("UPDATE "+TASK+" SET status='PENDING',last_error='',attempts=0,lease_generation=0,"
                +"process_boot_id='',last_progress_at=0 WHERE target_issue=?",new Object[]{ISSUE});
        System.out.println("SYNTHETIC_CURRENT_HANDOFF active, queued, reopen, conflict and expiry verified");
    }

    @Test public void repeatDoesNotReopenTheWriterAndRepairsRemainLive() throws Exception {
        FutureTask<Void> owner = new FutureTask<>(() -> {
            DbStore store = new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull("use the disposable instrumentation database", store.getLatestDraw());
                SQLiteDatabase db = store.readable();
                assertEquals("baseline unavailable during first poll", "3", scalar(db,
                        "SELECT count(*) FROM main.sqlite_master WHERE tbl_name=? AND type IN ('table','trigger')",BaselineShadowR34.TABLE));
                Models.Draw prior = example(PREVIOUS), draw = example(ISSUE);
                assertTrue(store.saveDraw(prior) > 0);
                assertTrue(handoff(store, prior));
                assertTrue(store.saveDraw(draw) > 0);
                assertTrue(handoff(store, draw));
                checkIndexAndReopen(db);
                String current = "SELECT task_class FROM " + TASK + " WHERE target_issue=?";
                assertEquals("LIVE_RETRY", scalar(db, current, PREVIOUS));
                assertEquals("LIVE_CURRENT", scalar(db, current, ISSUE));
                String original = scalar(db, "SELECT updated_at FROM " + TASK + " WHERE target_issue=?", ISSUE);
                db.execSQL("CREATE TABLE handoff_audit35(issue TEXT NOT NULL)");
                db.execSQL("CREATE TRIGGER handoff_update35 AFTER UPDATE ON " + TASK
                        + " BEGIN INSERT INTO handoff_audit35 VALUES(NEW.target_issue); END");
                long start=System.nanoTime();
                for (int i = 0; i < 15; i++) assertTrue(handoff(store, example(ISSUE)));
                String changes = scalar(db, "SELECT count(*) FROM handoff_audit35 WHERE issue=?", ISSUE);
                System.out.println("SYNTHETIC_HANDOFF repeat=" + ISSUE + " requests=15 mutations=" + changes
                        + " elapsedNs=" + (System.nanoTime() - start));
                assertEquals("an identical poll cannot change settlement evidence", "0", changes);
                assertEquals(original, scalar(db, "SELECT updated_at FROM " + TASK + " WHERE target_issue=?", ISSUE));
                FutureTask<Boolean> replay = new FutureTask<>(() -> handoff(store, example(ISSUE)));
                try (var occupied = DatabaseCoordinator.acquireWriterGuardCP3()) {
                    new Thread(replay, "r35-duplicate-during-contention").start();
                    assertTrue("the existing complete handoff is readable while the writer is occupied",
                            replay.get(1500L, TimeUnit.MILLISECONDS));
                }
                Models.Draw conflict = example(ISSUE);
                conflict.numbers[0] = 2;
                conflict.numbers[1] = 1;
                assertFalse("conflicting draw was accepted", handoff(store, conflict));
                assertEquals("0", scalar(db, "SELECT count(*) FROM handoff_audit35 WHERE issue=?", ISSUE));
                // Simulate pending baseline work created by a different owner.
                db.execSQL("INSERT INTO " + BaselineShadowR34.TABLE
                        + "(game_code,target_issue,base_issue,role,position,mask,input_hash,numerical_abi,"
                        + "source_commit,deadline_wall,deadline_elapsed,frozen_wall,frozen_elapsed,boot_id,state)"
                        + " VALUES(?,?,?,'S0_BASELINE',1,14,'synthetic','abi','test',9,9,8,8,'boot','RETURN_NOT_OBSERVED')",
                        new Object[]{DatabaseCoordinator.GAME_CODE, ISSUE, PREVIOUS});
                assertTrue(handoff(store, draw));
                assertEquals("UNVERIFIED_PIT",scalar(db,"SELECT state FROM " + BaselineShadowR34.TABLE
                        + " WHERE target_issue=?",ISSUE));
                // The only feedback rows in this isolated database are synthetic.
                repeatAfterClaim(store,draw);
                String event = com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256("R26_SETTLED|" + ISSUE);
                String originalPayload = scalar(db,"SELECT payload FROM r26_feedback WHERE event_id=?",event);
                db.execSQL("UPDATE r26_feedback SET payload='conflicting' WHERE event_id=?",new Object[]{event});
                assertFalse("conflicting feedback was accepted",handoff(store,draw));
                db.execSQL("UPDATE r26_feedback SET payload=? WHERE event_id=?",new Object[]{originalPayload,event});
                assertTrue(handoff(store, draw));
                db.execSQL("UPDATE " + TASK + " SET priority=0,task_class='BACKLOG',next_attempt_at=1 WHERE target_issue=?",new Object[]{ISSUE});
                assertTrue(handoff(store, draw));
                assertEquals("LIVE_CURRENT", scalar(db, current, ISSUE));
                assertEquals("100:0", scalar(db, "SELECT priority||':'||next_attempt_at FROM " + TASK + " WHERE target_issue=?", ISSUE));
                db.execSQL("UPDATE " + TASK + " SET task_class='LIVE_CURRENT',priority=100 WHERE target_issue=?",new Object[]{PREVIOUS});
                assertTrue(handoff(store, draw));
                assertEquals("LIVE_RETRY", scalar(db,current,PREVIOUS));
                assertEquals("1", scalar(db, "SELECT count(*) FROM " + TASK + " WHERE task_class='LIVE_CURRENT'"));
                assertEquals("2", scalar(db,"SELECT count(*) FROM r26_feedback"));
                db.execSQL("UPDATE " + TASK + " SET status='COMPLETED',completed_at=123456 WHERE target_issue=?",new Object[]{ISSUE});
                assertTrue(handoff(store, draw));
                try (SQLiteDatabase open = SQLiteDatabase.openDatabase(db.getPath(), null, SQLiteDatabase.OPEN_READONLY)) {
                    assertEquals("COMPLETED:123456", scalar(open, "SELECT status||':'||completed_at FROM " + TASK + " WHERE target_issue=?", ISSUE));
                    assertEquals("LIVE_RETRY",scalar(open,current,PREVIOUS));
                    assertEquals("2", scalar(open, "SELECT count(DISTINCT event_id) FROM r26_feedback"));
                    System.out.println("INDEPENDENT_HANDOFF issue=" + ISSUE + " completed=123456 feedback=2 previous=LIVE_RETRY");
                }
            } finally {
                store.close();
            }
            return null;
        });
        new Thread(owner, "r35-handoff-instrumentation").start();
        owner.get(360L, TimeUnit.SECONDS);
    }
}
