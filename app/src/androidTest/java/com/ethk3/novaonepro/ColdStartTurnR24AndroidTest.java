package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class ColdStartTurnR24AndroidTest {
    private static void refused(DatabaseCoordinator owner, AtomicInteger entered) {
        DatabaseCoordinator.WriteRejectedR31 e = assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                () -> owner.runRuntimeBaseMigrationR344(db -> entered.incrementAndGet()));
        assertEquals("R34_RUNTIME_BASE", e.operation);
        assertEquals("TEMP_TIMEOUT", e.category);
        assertEquals("WAIT", e.phase);
        assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK, e.commitOutcome);
        assertEquals(0, entered.get());
    }

    @Test public void runningTargetHoldsBackgroundStartAndExpiredOrStoppedTargetReleasesIt() throws Exception {
        FutureTask<Void> test = new FutureTask<>(() -> {
            var owner = DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
            SQLiteDatabase live = owner.writable();
            AtomicInteger entered = new AtomicInteger();
            CountdownClock clock = new CountdownClock();
            try (var turn = owner.startupRetentionTurnR343()) {
                assertTrue(turn.acquire());
                clock.syncIssueOnly("202612010844");
                clock.forceNextOpenTime(System.currentTimeMillis() + 500L);
                assertFalse(CountdownClock.nearLiveOpeningR24());
                clock.start();
                try {
                    assertTrue(CountdownClock.nearLiveOpeningR24());
                    refused(owner, entered);
                    clock.forceNextOpenTime(System.currentTimeMillis() - AppConfig.R811_LIVE_QUIET_MS - 1L);
                    assertFalse(CountdownClock.nearLiveOpeningR24());
                    int actual = owner.runRuntimeBaseMigrationR344(db -> {
                        assertEquals(live.getPath(), db.getPath());
                        assertTrue(db.inTransaction());
                        return entered.incrementAndGet();
                    });
                    assertEquals(1, actual);
                    clock.syncIssueOnly("202612010845");
                    assertFalse(CountdownClock.nearLiveOpeningR24());
                    clock.forceNextOpenTime(System.currentTimeMillis() + 500L);
                    assertTrue(CountdownClock.nearLiveOpeningR24());
                } finally {
                    clock.stop();
                }
                assertFalse(CountdownClock.nearLiveOpeningR24());
                assertEquals(1, entered.get());
            }
            return null;
        });
        new Thread(test, "r24-opening-preemption").start();
        test.get(180, TimeUnit.SECONDS);
    }

    @Test public void activeDecisionOrSettlementKeepsHeavyDdlOutOfTheWriterUntilIdle() throws Exception {
        FutureTask<Void> test = new FutureTask<>(() -> {
            var owner = DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
            SQLiteDatabase live = owner.writable();
            AtomicInteger entered = new AtomicInteger();
            try (var turn = owner.startupRetentionTurnR343()) {
                assertTrue(turn.acquire());
                RealtimePressureGateR811.beginAnalysis();
                try {
                    refused(owner, entered);
                    // Live operations still reach the ordinary writer with this same pressure.
                    int value = owner.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                            DatabaseCoordinator.WriteClass.LIVE_FREEZE, "R932_DOMAIN_ROUTE"), db -> {
                        assertSame(live, db);
                        assertTrue(db.inTransaction());
                        return 7;
                    });
                    assertEquals(7, value);
                } finally {
                    RealtimePressureGateR811.endAnalysis();
                }
                assertTrue(SettlementExecutionGateR819.tryEnter());
                try {
                    refused(owner, entered);
                } finally {
                    SettlementExecutionGateR819.exit();
                }
                assertEquals(0, entered.get());
                int result = owner.runRuntimeBaseMigrationR344(db -> {
                    assertEquals(live.getPath(), db.getPath());
                    assertTrue(db.inTransaction());
                    return entered.incrementAndGet();
                });
                assertEquals(1, result);
                assertEquals(1, entered.get());
                assertTrue(live.isOpen());
            }
            return null;
        });
        new Thread(test, "r24-runtime-base-preemption").start();
        test.get(180, TimeUnit.SECONDS);
    }

    @Test public void durableOpenKeepsDdlOutAfterClockAdvancedButNeverStopsALiveWrite() throws Exception {
        FutureTask<Void> test=new FutureTask<>(()->{
            var owner=DatabaseCoordinator.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
            owner.writable();
            AtomicInteger entered=new AtomicInteger();
            CountdownClock clock=new CountdownClock();
            clock.syncIssueOnly("202612010844");
            clock.forceNextOpenTime(System.currentTimeMillis()+55000L);
            clock.start();
            try{
                assertFalse(CountdownClock.nearLiveOpeningR24());
                long wall=TimeSourceR811.wallNowMs(),mono=TimeSourceR811.monoNowMs();
                clock.committedOpeningR24("202612010845",wall-5500,wall,mono);
                clock.committedOpeningR24("invalid",wall,wall,mono);
                assertFalse(CountdownClock.nearLiveOpeningR24());
                clock.committedOpeningR24("202612010845",wall,wall,mono);
                clock.syncIssueOnly("202612010845");
                clock.forceNextOpenTime(wall+60000L);
                assertTrue(CountdownClock.nearLiveOpeningR24());
                assertTrue(CountdownClock.waitingForOpeningR24("202612010846"));
                var live=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.LIVE_FREEZE,"R932_DOMAIN_ROUTE");
                assertEquals(1,(int)owner.runAtomicWriteOrThrowF01(live,db->{
                    assertTrue(db.inTransaction());
                    return 1;
                }));
                var migration=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R26_RUNTIME_SCHEMA");
                var e=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                        ()->owner.runAtomicWriteOrThrowF01(migration,db->entered.incrementAndGet()));
                assertEquals("TEMP_TIMEOUT",e.category);
                assertEquals("WAIT",e.phase);
                assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,e.commitOutcome);
                assertEquals(0,entered.get());
            }finally{clock.stop();}
            assertFalse(CountdownClock.nearLiveOpeningR24());
            var migration=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R26_RUNTIME_SCHEMA");
            assertEquals(1,(int)owner.runAtomicWriteOrThrowF01(migration,db->entered.incrementAndGet()));
            assertEquals(1,entered.get());
            return null;
        });
        new Thread(test,"r24-committed-opening").start();
        test.get(180,TimeUnit.SECONDS);
    }
}
