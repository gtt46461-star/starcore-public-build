package com.ethk3.novaonepro;

import static org.junit.Assert.*;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

/** Real SQLite selection/lease races on an empty instrumentation package. */
public final class BacklogClaim35AndroidTest {
    private static final String TASK = DbHelper.TABLE_R36_SETTLEMENT_TASK;

    private static Models.Draw save(DbStore store, String target) {
        Models.Draw d = new Models.Draw();
        d.issue = target;
        d.openTime = StageClock.due(target);
        d.fetchTime = d.openTime + 137L;
        d.sourceLine = "SYNTHETIC_HISTORY";
        d.rawJson = "{\"synthetic\":\"" + target + "\"}";
        for (int i=0; i<10; i++) d.numbers[i]=i+1;
        assertTrue("persist " + target, store.saveDraw(d)>0);
        return d;
    }

    private static String scalar(SQLiteDatabase db, String query, String... args) {
        try (var c = db.rawQuery(query, args)) {
            assertTrue(query, c.moveToFirst());
            String value = c.getString(0);
            assertFalse(c.moveToNext());
            return value;
        }
    }

    private static String task(DbStore store, String target) {
        return scalar(store.readable(), "SELECT task_class||'/'||priority||'/'||source||'/'||status"
                + "||'/'||coalesce(attempts,0)||'/'||coalesce(lease_generation,0)||'/'||draw_hash"
                + "||'/'||coalesce(lease_owner,'')||'/'||coalesce(next_attempt_at,0)||'/'||coalesce(lease_until,0)"
                + "||'/'||coalesce(settlement_hash,'') FROM " + TASK + " WHERE target_issue=?", target);
    }

    private static void mutate(DbStore store, String target, String change, String... args) {
        store.coordinatorR36().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.SETTLEMENT, "R36_SETTLEMENT_CLAIM"),
                db -> {
                    Object[] values = java.util.Arrays.copyOf(args, args.length+1, Object[].class);
                    values[args.length]=target;
                    db.execSQL("UPDATE " + TASK + " SET " + change + " WHERE target_issue=?", values);
                    assertEquals("1",scalar(db,"SELECT changes()"));
                    return 1;
                });
    }

    private static void race(DbStore store, Models.Draw d, String change, String... args) {
        String[] after = {null};
        SettlementCoordinatorR815.afterDrainSelectionR344.set(target -> {
            assertNull("changed selection must yield",after[0]);
            assertEquals(d.issue,target);
            mutate(store,target,change,args);
            after[0]=task(store,target);
        });
        try {
            assertEquals(change,0,SettlementCoordinatorR815.drainBacklog(store,3));
            assertNotNull("no selection",after[0]);
            assertEquals(change,after[0],task(store,d.issue));
            assertNull(SettlementTaskStoreR36.terminal(store,d.issue));
        } finally {
            SettlementCoordinatorR815.afterDrainSelectionR344.remove();
        }
    }

    private static void replayClosed(DbStore store, Models.Draw current, String original) throws Exception {
        String issue=current.issue;
        assertTrue(original,original.contains("/NO_PREDRAW_CANONICAL_TERMINAL/"));
        String settled=scalar(store.readable(),"SELECT completed_at||'/'||settlement_hash FROM "
                + TASK + " WHERE target_issue=?",issue);
        FutureTask<Boolean> replay=new FutureTask<>(() -> SettlementTaskStoreR36.handoffCurrentExactR914(store,current));
        try (var occupied=DatabaseCoordinator.acquireWriterGuardCP3()) {
            new Thread(replay,"r35-already-terminal").start();
            try {
                assertTrue("closed issue handoff failed", replay.get(2,TimeUnit.SECONDS));
            } catch(java.util.concurrent.TimeoutException busy) {
                throw new AssertionError("duplicate request for a closed issue queued behind a busy writer",busy);
            }
        } finally {
            replay.get(10,TimeUnit.SECONDS);
        }
        assertEquals(original,task(store,issue));
        assertEquals(settled,scalar(store.readable(),"SELECT completed_at||'/'||settlement_hash FROM "
                + TASK + " WHERE target_issue=?",issue));
        System.out.println("SYNTHETIC_TERMINAL_REPLAY writer=held target="+issue+" unchanged="+settled);
    }

    private static void openingWhileQueued(DbStore store, Models.Draw recent, CountdownClock clock)
            throws Exception {
        FutureTask<Integer> queued=new FutureTask<>(() ->
                SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,16));
        try (var held=DatabaseCoordinator.acquireWriterGuardCP3()) {
            int waiting=store.coordinatorR36().snapshotB03().waitingWriters;
            new Thread(queued,"r35-audit-awaits-writer").start();
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
            while (!queued.isDone() && store.coordinatorR36().snapshotB03().waitingWriters<=waiting
                    && System.nanoTime()<until) Thread.sleep(5);
            assertTrue("the audit must have queued before the opening",
                    store.coordinatorR36().snapshotB03().waitingWriters>waiting);
            clock.start();
            long now=System.currentTimeMillis();
            clock.committedOpeningR24(recent.issue,now-80,now,TimeSourceR811.monoNowMs());
            assertTrue(CountdownClock.nearLiveOpeningR24());
        }
        assertEquals("a queued audit must check again after acquiring the writer",
                Integer.valueOf(0),queued.get(10,TimeUnit.SECONDS));
        assertTrue(CountdownClock.nearLiveOpeningR24());
    }

    @Test public void selectedGenerationMustSurviveUntilTheLease() throws Exception {
        var future = new FutureTask<Void>(() -> {
            var app = InstrumentationRegistry.getInstrumentation().getTargetContext();
            DbStore store = new DbStore(app);
            try {
                assertNull("requires a disposable instrumentation store",store.getLatestDraw());
                BaselineShadowR34.schema(store.readable());
                Models.Draw draw = save(store,"202612280349");
                String target = draw.issue;
                String prior = task(store,target);
                assertTrue(prior,prior.startsWith("BACKLOG/"));
                String prefix = prior.substring(0,prior.indexOf("/PENDING/"));
                String v2 = DrawHashR36.sha256V2(draw);
                String legacy = DrawHashR36.sha256(draw);
                assertNotEquals(v2,legacy);
                race(store,draw,"lease_generation=7");
                race(store,draw,"next_attempt_at=4102444800000");
                mutate(store,target,"next_attempt_at=0");
                race(store,draw,"status='RUNNING',lease_owner='concurrent',lease_until=4102444800000");
                mutate(store,target,"status='PENDING',lease_owner='',lease_until=0");
                race(store,draw,"task_class='LIVE_CURRENT',priority=100");
                mutate(store,target,"task_class='BACKLOG',priority=0");
                race(store,draw,"draw_hash=?",legacy);
                race(store,draw,"lease_generation=8");
                assertTrue(task(store,target).contains("/8/"+legacy+"/"));
                assertEquals(1, SettlementCoordinatorR815.drainBacklog(store,3));
                String settled = task(store,target);
                assertTrue(settled,settled.startsWith(prefix + "/NO_PREDRAW_CANONICAL_TERMINAL/1/9/" + v2 + "/"));
                assertEquals(64,SettlementTaskStoreR36.terminal(store,target).settlementHash.length());
                Models.Draw current=save(store,"202612280350");
                SettlementCoordinatorR815.settleNow(store,current,SettlementCoordinatorR815.Reason.AUTHORITATIVE_LATEST);
                String live=task(store,current.issue);
                assertTrue(live,live.startsWith("LIVE_CURRENT/100/R915_CURRENT_ATOMIC_CLAIM/NO_PREDRAW_CANONICAL_TERMINAL/1/1/"));
                replayClosed(store,current,live);
                // A terminal must not hide conflicting numbers or a damaged event payload.
                Models.Draw conflict = new Models.Draw();
                conflict.issue=current.issue;
                conflict.openTime=current.openTime;
                for (int i=0;i<10;i++) conflict.numbers[i]=10-i;
                assertFalse(SettlementTaskStoreR36.handoffCurrentExactR914(store,conflict));
                assertEquals(live,task(store,current.issue));
                String event=com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.feedbackIdR35(current.issue);
                String payload=scalar(store.readable(),"SELECT payload FROM r26_feedback WHERE event_id=?",event);
                store.readable().execSQL("UPDATE r26_feedback SET payload='wrong' WHERE event_id=?",new Object[]{event});
                assertFalse(SettlementTaskStoreR36.handoffCurrentExactR914(store,current));
                store.readable().execSQL("UPDATE r26_feedback SET payload=? WHERE event_id=?",new Object[]{payload,event});
                assertEquals(live,task(store,current.issue));
                Models.Draw historical=save(store,"202612280351");
                SettlementCoordinatorR815.settleNow(store,historical,SettlementCoordinatorR815.Reason.HISTORICAL_BACKFILL);
                String history=task(store,historical.issue);
                assertTrue(history,history.startsWith(prefix+"/NO_PREDRAW_CANONICAL_TERMINAL/1/1/"));
                Models.Draw postponed=save(store,"202612280352");
                // Even an exact terminal must route through the writer when another active
                // current row still needs reclassification. Restore the fixture for the lease race.
                mutate(store,postponed.issue,"task_class='LIVE_CURRENT',priority=100");
                assertTrue(SettlementTaskStoreR36.handoffCurrentExactR914(store,current));
                assertTrue(task(store,postponed.issue).startsWith("LIVE_RETRY/50/"));
                assertEquals(live,task(store,current.issue));
                mutate(store,postponed.issue,"task_class='BACKLOG',priority=0,status='RUNNING',lease_until=1,next_attempt_at=4102444800000");
                String held=task(store,postponed.issue);
                Models.Draw ready=save(store,"202612280353");
                assertEquals(1,SettlementCoordinatorR815.drainBacklog(store,3));
                assertEquals(held,task(store,postponed.issue));
                assertTrue(task(store,ready.issue).startsWith(prefix+"/NO_PREDRAW_CANONICAL_TERMINAL/1/1/"));
                mutate(store,postponed.issue,"next_attempt_at=0");
                store.close();
                store=new DbStore(app);
                assertEquals(1,SettlementCoordinatorR815.drainBacklog(store,3));
                assertTrue(task(store,postponed.issue).startsWith(prefix+"/NO_PREDRAW_CANONICAL_TERMINAL/1/1/"));
                assertEquals(0,SettlementCoordinatorR815.drainBacklog(store,3));
                assertEquals(0,SettlementCoordinatorR815.drainCurrent(store,3));
                assertEquals(settled,task(store,target));
                assertEquals(live,task(store,current.issue));
                assertEquals(history,task(store,historical.issue));
                replayClosed(store,current,live);
                assertEquals("5",scalar(store.readable(),"SELECT count(*) FROM r26_feedback"));
                assertEquals("0",scalar(store.readable(),"SELECT count(*) FROM trades"));
                // Do not take the writer for a negative historical classification
                // during an opening. Current exact work must remain runnable.
                Models.Draw old=save(store,"202612280354");
                Models.Draw recent=save(store,"202612280355");
                String queued=task(store,old.issue);
                assertTrue(SettlementTaskStoreR36.handoffCurrentExactR914(store,recent));
                CountdownClock clock=new CountdownClock();
                assertFalse(CountdownClock.nearLiveOpeningR24());
                try {
                    openingWhileQueued(store,recent,clock);
                    assertEquals(queued,task(store,old.issue));
                    assertEquals("audit started inside the opening",0,
                            SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,16));
                    assertEquals(queued,task(store,old.issue));
                    SettlementCoordinatorR815.settleNow(store,recent,SettlementCoordinatorR815.Reason.AUTHORITATIVE_LATEST);
                    assertTrue(task(store,recent.issue).contains("/NO_PREDRAW_CANONICAL_TERMINAL/1/1/"));
                    assertEquals(queued,task(store,old.issue));
                } finally {
                    clock.stop();
                }
                assertFalse(CountdownClock.nearLiveOpeningR24());
                store.close();
                store=new DbStore(app);
                assertEquals(queued,task(store,old.issue));
                assertEquals(1,SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,16));
                assertEquals(0,SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,16));
                assertTrue(task(store,old.issue).contains("/NO_PREDRAW_CANONICAL_TERMINAL/0/0/"));
                assertEquals("7",scalar(store.readable(),"SELECT count(*) FROM r26_feedback"));
                assertEquals("0",scalar(store.readable(),"SELECT count(*) FROM trades"));
                System.out.println("SYNTHETIC_AUDIT live=1 reserved=0 afterRestart=1 replay=0 feedback=7 trades=0");
                assertEquals("ok",scalar(store.readable(),"PRAGMA integrity_check"));
            } finally {store.close();}
            return null;
        });
        new Thread(future,"backlog-claim-r35").start();
        future.get(360, TimeUnit.SECONDS);
    }
}
