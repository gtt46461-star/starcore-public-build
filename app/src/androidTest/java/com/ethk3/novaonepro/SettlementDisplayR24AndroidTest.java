package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class SettlementDisplayR24AndroidTest {
    private static long count(SQLiteDatabase db, String sql) {
        try (Cursor c = db.rawQuery(sql, null)) {
            assertTrue(c.moveToFirst());
            long value = c.getLong(0);
            assertFalse(c.moveToNext());
            return value;
        }
    }

    private static void reopen(String path, long expectedDeadline, String original,
            SettlementCoordinatorR815.CurrentDisplayR24 display, boolean published) {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY);
        try {
            String requests = " FROM v57_analysis_request_r36 WHERE target_issue='202610150501'";
            assertEquals(1, count(db, "SELECT count(*)" + requests));
            assertEquals(expectedDeadline, count(db, "SELECT deadline_at" + requests));
            assertEquals(1, count(db, "SELECT count(*) FROM v57_settlement_task_r36 "
                    + "WHERE target_issue='202610150500' AND status='" + original + "'"));
            assertEquals(0, count(db, "SELECT count(*) FROM trades"));
            for (Map.Entry<String, String> e : display.state.entrySet()) {
                try (Cursor c = db.rawQuery("SELECT state_value FROM app_state WHERE state_key=?",
                        new String[] {e.getKey()})) {
                    assertEquals(e.getKey(), published, c.moveToFirst());
                    if (published) {
                        assertEquals(e.getKey(), e.getValue(), c.getString(0));
                        assertFalse(c.moveToNext());
                    }
                }
            }
        } finally {
            db.close();
        }
    }

    @Test public void rolledBackDisplayCannotLoseTheNextRequestOrReopenTheSettledDraw() throws Exception {
        FutureTask<Void> test = new FutureTask<>(() -> {
            DbStore store = new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull("fresh isolated database", store.getLatestDraw());
                Models.Draw draw = new Models.Draw();
                draw.issue = "202610150500";
                draw.openTime = System.currentTimeMillis() - 1000;
                draw.fetchTime = draw.openTime + 1;
                draw.sourceLine = "SYNTHETIC_R24_DISPLAY_ONLY";
                for (int i = 0; i < 10; ++i) draw.numbers[i] = i + 1;
                assertTrue(store.saveDraw(draw) > 0);
                SQLiteDatabase db = store.readable();
                long deadline = TargetIssueResolver.predrawDeadlineWallR20261008(store.getLatestDraw());
                var reason = SettlementCoordinatorR815.Reason.RECONCILER;
                var display = new SettlementCoordinatorR815.CurrentDisplayR24();
                assertTrue(SettlementCoordinatorR815.queueCurrentExactR914(store, draw, reason, display));
                assertEquals("DURABLE_REQUESTED", display.state.get("r947_request_first_status"));
                assertEquals("DURABLE_QUEUED", display.state.get("r914_current_exact_handoff_status"));
                SettlementCoordinatorR815.closeCurrentExactR906(store, draw, reason, display);
                var terminal = SettlementTaskStoreR36.terminal(store, draw.issue);
                assertNotNull(terminal);
                assertEquals(SettlementTaskStoreR36.NO_PREDRAW_CANONICAL_TERMINAL, terminal.status);
                assertEquals(terminal.status, display.state.get("r909_current_exact_terminal"));
                assertEquals("0", display.state.get("r909_current_exact_settled_prediction"));
                assertEquals(11, display.state.size());
                reopen(db.getPath(), deadline, terminal.status, display, false);
                db.execSQL("CREATE TRIGGER r24_display_abort BEFORE INSERT ON app_state "
                        + "WHEN NEW.state_key='r909_current_exact_settled_prediction' "
                        + "BEGIN SELECT RAISE(ABORT,'R24_DISPLAY_LAST_ROW'); END");
                try {
                    assertFalse(display.publish(store));
                    reopen(db.getPath(), deadline, terminal.status, display, false);
                } finally {
                    db.execSQL("DROP TRIGGER r24_display_abort");
                }
                assertTrue(display.publish(store));
                reopen(db.getPath(), deadline, terminal.status, display, true);
                SettlementCoordinatorR815.closeCurrentExactR906(store, draw, reason);
                reopen(db.getPath(), deadline, terminal.status, display, true);
            } finally {
                store.close();
            }
            return null;
        });
        new Thread(test, "r24-isolated-settlement-display").start();
        test.get(180, TimeUnit.SECONDS);
    }
}
