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
}
