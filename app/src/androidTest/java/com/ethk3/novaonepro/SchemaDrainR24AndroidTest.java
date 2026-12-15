package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SchemaDrainR24AndroidTest {
    private static final String LABEL = "R24_COLD_SCHEMA_SPOOL";
    private static int count(SQLiteDatabase db, String sql) {
        try (Cursor cursor = db.rawQuery(sql, null)) {
            assertTrue(cursor.moveToFirst());
            int n = cursor.getInt(0);
            assertFalse(cursor.moveToNext());
            return n;
        }
    }
    private static long read(String field) {
        return ((Number) WriterHoldFaultsR31.snapshot().get(field)).longValue();
    }

    @Test public void idleMigrationSharesControlSlicesBeforeTheFirstHistoryAdmission() throws Exception {
        FutureTask<Void> call = new FutureTask<>(() -> {
            DbStore store = new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                SQLiteDatabase db = store.readable();
                assertEquals(0, count(db, "SELECT count(*) FROM draws"));
                var owner = store.coordinatorForResearchR952();
                final int events = 96;
                for (int i = 0; i < events; ++i)
                    WriterHoldFaultsR31.observe(store.contextForR26(), LABEL, false, i, 211, false,
                            DatabaseCoordinator.CommitOutcome.COMMITTED);
                assertTrue(read("spooledOriginals") >= events);
                assertTrue(WriterHoldFaultsR31.deferResearch());
                // Explicit short owners and nested callers may not start another control unit.
                long attempts = read("drainAttempts");
                try (var guard = DatabaseCoordinator.acquireWriterGuardCP3()) {
                    DbStore.drainBeforeSchemaStepR24(owner);
                    assertEquals(attempts, read("drainAttempts"));
                }
                try (var deadline = DatabaseCoordinator.withWriterDeadlineCP3(TimeSourceR811.monoNowMs()+250L)) {
                    DbStore.drainBeforeSchemaStepR24(owner);
                    assertEquals(attempts, read("drainAttempts"));
                }
                var slice = ResearchWorkBudgetR927.enter(250L);
                try {
                    DbStore.drainBeforeSchemaStepR24(owner);
                    assertEquals(attempts, read("drainAttempts"));
                } finally {
                    ResearchWorkBudgetR927.leave(slice);
                }
                RealtimePressureGateR811.beginAnalysis();
                try {
                    DbStore.drainBeforeSchemaStepR24(owner);
                    assertEquals(attempts, read("drainAttempts"));
                } finally {
                    RealtimePressureGateR811.endAnalysis();
                }
                assertTrue(SettlementExecutionGateR819.tryEnter());
                try {
                    DbStore.drainBeforeSchemaStepR24(owner);
                    assertEquals(attempts, read("drainAttempts"));
                } finally {
                    SettlementExecutionGateR819.exit();
                }
                assertTrue(WriterHoldFaultsR31.deferResearch());
                long start = read("persistedFaultReceipts");
                long limit = SystemClock.elapsedRealtime() + 150000L;
                int steps = 0;
                boolean ready = false;
                do {
                    long old = read("persistedFaultReceipts");
                    var step = ResearchSchemaCoordinatorR926.ensureOneStepResult(owner);
                    ++steps;
                    long retired = read("persistedFaultReceipts") - old;
                    assertTrue(retired >= 0 && retired <= 4);
                    ready = step.ready;
                    if (ready) break;
                    if (!step.enteredWriter) SystemClock.sleep(15L);
                } while (SystemClock.elapsedRealtime() < limit && steps < 1024);
                long verified = read("persistedFaultReceipts") - start;
                System.out.println("COLD_HISTORY ready=" + ready + " steps=" + steps
                        + " verified=" + verified + " pending=" + read("spooledOriginals")
                        + " failures=" + read("drainFailures"));
                assertTrue(ResearchSchemaCoordinatorR926.summary(), ready);
                List<Models.Draw> rows = new ArrayList<>();
                for (int i = 1; i <= 80; ++i) {
                    Models.Draw d = new Models.Draw();
                    d.issue = Long.toString(202611020000L + i);
                    d.openTime = 1793577600000L + 60000L * i;
                    d.fetchTime = d.openTime + 200;
                    for (int j = 0; j < 10; ++j) d.numbers[j] = 1 + (j+i)%10;
                    rows.add(d);
                }
                try {
                    assertEquals(80, store.saveDraws(rows));
                } catch (RuntimeException failed) {
                    System.out.println("COLD_FAILURE draws=" + count(db,"SELECT count(*) FROM draws")
                            + " verified=" + read("persistedFaultReceipts") + " pending=" + read("spooledOriginals")
                            + " failures=" + read("drainFailures"));
                    throw failed;
                }
                assertTrue("Schema startup failed to serve any pending batch", verified > 0);
                assertFalse(WriterHoldFaultsR31.deferResearch());
                String original = " FROM r31_runtime_fault WHERE operation='" + LABEL + "'";
                for (int i = 0; i < 32 && count(db, "SELECT count(*)" + original) < events; ++i)
                    WriterHoldFaultsR31.drainControlSliceR32(store);
                try (SQLiteDatabase reader = SQLiteDatabase.openDatabase(db.getPath(), null, SQLiteDatabase.OPEN_READONLY)) {
                    assertEquals(events, count(reader, "SELECT count(*)" + original));
                    assertEquals(events, count(reader, "SELECT count(DISTINCT event_id)" + original));
                    assertEquals(0, count(reader, "SELECT count(*)" + original
                            + " AND (occurrences<>1 OR commit_outcome<>'COMMITTED')"));
                    assertEquals(80, count(reader, "SELECT count(*) FROM draws"));
                    assertEquals(80, count(reader, "SELECT count(*) FROM " + DbHelper.TABLE_R36_SETTLEMENT_TASK));
                    assertEquals(80, count(reader, "SELECT count(DISTINCT target_issue) FROM "
                            + DbHelper.TABLE_R36_SETTLEMENT_TASK));
                    assertEquals(0, count(reader, "SELECT count(*) FROM trades"));
                }
            } finally {
                store.close();
            }
            return null;
        });
        new Thread(call, "r24-spool-before-schema").start();
        call.get(240, TimeUnit.SECONDS);
    }
}
