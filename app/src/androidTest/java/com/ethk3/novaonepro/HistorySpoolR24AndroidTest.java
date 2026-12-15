package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.io.File;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HistorySpoolR24AndroidTest {
    private static long count(SQLiteDatabase db, String sql) {
        try(Cursor c=db.rawQuery(sql,null)){
            assertTrue(c.moveToFirst());
            long value=c.getLong(0); assertFalse(c.moveToNext()); return value;
        }
    }
    private static Models.Draw row(int number) {
        Models.Draw draw=new Models.Draw();
        draw.issue=String.valueOf(202611020000L+number);
        draw.openTime=1793577600000L+60000L*number;
        draw.fetchTime=draw.openTime+200;
        for(int i=0;i<10;i++)draw.numbers[i]=(i+number)%10+1;
        return draw;
    }

    @Test public void durableBacklogAfterACommittedPrefixYieldsExactlyOneTaskPerIssue() throws Exception {
        FutureTask<Void> run = new FutureTask<>(() -> {
            DbStore store = new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            // The runner routes Application storage before the database owner opens.
            // The raw instrumentation context can point outside that sandbox.
            android.content.Context app = store.contextForR26();
            try {
                assertNull("isolated database required", store.getLatestDraw());
                List<Models.Draw> draws = new ArrayList<>();
                for (int i = 1; i <= 80; i++) draws.add(row(i));
                assertEquals(8, store.saveDraws(draws.subList(0, 8)));
                String path = store.readable().getPath();
                String operation = "R24_DISK_ADMISSION";
                for (int n = 0; n < 48; ++n)
                    WriterHoldFaultsR31.observe(app, operation, false, 0, 211, false,
                            DatabaseCoordinator.CommitOutcome.COMMITTED);
                Map<String, JSONObject> originals = new HashMap<>();
                File directory = new File(app.getNoBackupFilesDir(), "r344-writer-fault-spool");
                File[] files = directory.listFiles((dir, name) -> name.endsWith(".evt"));
                assertNotNull("missing application spool", files);
                for (File file : files) {
                    JSONObject envelope = new JSONObject(ReportJobJournalCP12.readAtomic(file, 8192));
                    String body = envelope.getString("body");
                    assertEquals(envelope.getString("sha256"), HashingSU1.fields(envelope.getString("session"), body));
                    JSONObject event = new JSONObject(body);
                    if (operation.equals(event.getString("operation"))) {
                        assertEquals("COMMITTED", event.getString("outcome"));
                        assertNull(originals.put(event.getString("id"), event));
                    }
                }
                assertEquals(48, originals.size());
                Map<String, Object> status = WriterHoldFaultsR31.snapshot();
                assertTrue(status.toString(), ((Number)status.get("spooledOriginals")).longValue() >= 48);
                assertTrue(WriterHoldFaultsR31.deferResearch());
                // No manual drain between the first eight and the next 72 draws.
                try {
                    assertEquals(72, store.saveDraws(draws.subList(8, 80)));
                } catch (RuntimeException failure) {
                    Map<String, Object> after = WriterHoldFaultsR31.snapshot();
                    System.out.println("DISK_AFTER_REFUSAL queued=" + after.get("spooledOriginals")
                            + " phase=" + after.get("drainStatus") + " receipts=" + after.get("persistedFaultReceipts"));
                    throw failure;
                }
                assertFalse(WriterHoldFaultsR31.deferResearch());
                String seen = "SELECT count(*) FROM r31_runtime_fault WHERE operation='R24_DISK_ADMISSION'";
                assertTrue(count(store.readable(), seen) > 0);
                for (int i = 0; i < 32 && count(store.readable(), seen) < 48; ++i)
                    WriterHoldFaultsR31.drainControlSliceR32(store);
                for (Models.Draw draw : draws)
                    assertArrayEquals(draw.numbers, store.getDrawByIssue(draw.issue).numbers);
                try (SQLiteDatabase other = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY)) {
                    assertEquals(48, count(other, seen));
                    assertEquals(48, count(other, seen.replace("count(*)","count(DISTINCT event_id)")));
                    try (Cursor rows = other.rawQuery("SELECT event_id,cause_chain_json,commit_outcome,boot_id,"
                            + "first_wall_ms,first_elapsed_ms,occurrences FROM r31_runtime_fault WHERE operation=?",
                            new String[]{operation})) {
                        while (rows.moveToNext()) {
                            JSONObject original = originals.remove(rows.getString(0));
                            assertNotNull("missing or duplicate original", original);
                            assertEquals(original.getString("details"), rows.getString(1));
                            assertEquals(original.getString("outcome"), rows.getString(2));
                            assertEquals(original.getString("boot"), rows.getString(3));
                            assertEquals(original.getLong("wall"), rows.getLong(4));
                            assertEquals(original.getLong("elapsed"), rows.getLong(5));
                            assertEquals(1, rows.getInt(6));
                        }
                    }
                    assertTrue("unconsumed originals", originals.isEmpty());
                    assertEquals(80, count(other, "SELECT count(*) FROM draws"));
                    String tasks = " FROM " + DbHelper.TABLE_R36_SETTLEMENT_TASK;
                    assertEquals(80, count(other, "SELECT count(*)" + tasks));
                    assertEquals(80, count(other, "SELECT count(DISTINCT target_issue)" + tasks));
                    assertEquals(0, count(other, "SELECT count(*) FROM trades"));
                }
            } finally {
                store.close();
            }
            return null;
        });
        new Thread(run, "r24-isolated-history-disk").start();
        run.get(180, TimeUnit.SECONDS);
    }
}
