package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class FetchTimingR24AndroidTest {
    private static void barrier(DbStore store) throws Exception {
        store.coordinatorForResearchR952().submitBackgroundWrite("R31_FETCH_TIMING", db -> {})
                .get(15, TimeUnit.SECONDS);
    }

    private static int count(SQLiteDatabase db, String table, String id) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + table + " WHERE request_id=?", new String[]{id})) {
            assertTrue(c.moveToFirst());
            return c.getInt(0);
        }
    }

    private static String receipt(DbStore store, int code) {
        String id = FetchLedgerR925.begin(store, "GET", "https://fixture.invalid/no-network");
        ApiClient.RawHttpResult raw = new ApiClient.RawHttpResult();
        raw.requestStartWallMs = raw.headersWallMs = raw.firstByteWallMs =
                raw.bodyCompleteWallMs = raw.finishedWallMs = System.currentTimeMillis();
        raw.requestStartMonoMs = raw.headersMonoMs = raw.firstByteMonoMs =
                raw.bodyCompleteMonoMs = raw.finishedMonoMs = android.os.SystemClock.elapsedRealtime();
        raw.bootId = "isolated-api34";
        raw.body = "fixture-" + code;
        raw.httpCode = code;
        raw.ok = code == 200;
        FetchLedgerR925.complete(store, id, 1, raw);
        return id;
    }

    @Test public void durableReceiptPrecedesTimingSubmissionAndEveryAttemptSurvives() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            DbStore store = new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull(store.getLatestDraw());
                String path = store.readable().getPath();
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                        "R344_B05_CHECKPOINT_FIXTURE_SCHEMA"), db -> { FetchLedgerR925.ensureR31Timing(db); return 0; });
                Map<String, Object> round = new LinkedHashMap<>();
                String failed, ok;
                FetchTimingBatchR24 batch = new FetchTimingBatchR24();
                try (var scope = new FetchLedgerR925.RoundHttpR344(round, batch)) {
                    failed = receipt(store, 429);
                    ok = receipt(store, 200);
                    FetchLedgerR925.payload(store, ok, "ENGINEERING_ONLY", "202612010123", true, "observed");
                    Models.ApiResult api = new Models.ApiResult();
                    api.rawJson = "fixture-200";
                    FetchLedgerR925.bindRawResultR82(api, ok);
                    FetchLedgerR925.bindParsedResultR82(api, new Models.ApiResult());
                }
                barrier(store);
                try (SQLiteDatabase db = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY)) {
                    assertEquals(1, count(db, SchemaRevisionR925.TABLE_FETCH_LEDGER, failed));
                    assertEquals(1, count(db, SchemaRevisionR925.TABLE_FETCH_LEDGER, ok));
                    assertEquals(0, count(db, "r31_fetch_timing", ok));
                    assertEquals(0, count(db, "r31_fetch_timing", failed));
                    try (Cursor c = db.rawQuery("SELECT http_code,status,latest_issue,first_available_at,payload_hash "
                            + "FROM " + SchemaRevisionR925.TABLE_FETCH_LEDGER + " WHERE request_id=?", new String[]{ok})) {
                        assertTrue(c.moveToFirst());
                        assertEquals(200, c.getInt(0));
                        assertEquals("HTTP_PAYLOAD_ACCEPTED", c.getString(1));
                        assertEquals("202612010123", c.getString(2));
                        assertTrue(c.getLong(3) > 0);
                        assertEquals(RawHttpIdentityR34.payloadSha256("fixture-200"), c.getString(4));
                    }
                }
                batch.close();
                batch.close();
                barrier(store);
                List<?> attempts = (List<?>)round.get("httpAttempts");
                assertEquals(2, attempts.size());
                assertEquals(1, round.get("http429Count"));
                for (Object rawAttempt : attempts) {
                    Map<?, ?> attempt = (Map<?, ?>)rawAttempt;
                    boolean good = ok.equals(attempt.get("requestId"));
                    if (!good) assertEquals(failed, attempt.get("requestId"));
                    long prior = ((Number)attempt.get("bodyCompleteMono")).longValue();
                    for (String stage : new String[]{"receiptSubmitMono", "receiptEnterMono", "receiptBodyEndMono",
                            "receiptReturnMono", "payloadSubmitMono", "payloadEnterMono", "payloadReturnMono"}) {
                        if (stage.startsWith("payload") && !good) {
                            assertFalse(attempt.containsKey(stage));
                            continue;
                        }
                        long at = ((Number)attempt.get(stage)).longValue();
                        assertTrue(stage, at >= prior);
                        prior = at;
                    }
                }
                try (SQLiteDatabase db = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY)) {
                    for (String id : new String[]{ok, failed}) {
                        assertEquals(1, count(db, "r31_fetch_timing", id));
                        boolean good = ok.equals(id);
                        try (Cursor c = db.rawQuery("SELECT issue,accepted,parse_mono_ms,validated_mono_ms,"
                                + "payload_hash,boot_id FROM r31_fetch_timing WHERE request_id=?", new String[]{id})) {
                            assertTrue(c.moveToFirst());
                            assertEquals(good ? "202612010123" : "", c.getString(0));
                            assertEquals(good ? 1 : 0, c.getInt(1));
                            assertEquals(!good, c.isNull(2));
                            assertEquals(!good, c.isNull(3));
                            assertEquals(RawHttpIdentityR34.payloadSha256(good ? "fixture-200" : "fixture-429"), c.getString(4));
                            assertEquals("isolated-api34", c.getString(5));
                        }
                    }
                }
                final String bad = FetchLedgerR925.begin(store, "GET", "https://fixture.invalid/conflict");
                barrier(store);
                assertEquals(1, count(store.readable(), SchemaRevisionR925.TABLE_FETCH_LEDGER, bad));
                String original = RawHttpIdentityR34.payloadSha256("original");
                var fixture = DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                        "R344_B05_CHECKPOINT_FIXTURE_SCHEMA");
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(fixture, db -> {
                    db.execSQL("UPDATE " + SchemaRevisionR925.TABLE_FETCH_LEDGER
                            + " SET payload_hash=? WHERE request_id=?", new Object[]{original, bad});
                    return 0;
                });
                try (var conflict = new FetchTimingBatchR24();
                     var scope = new FetchLedgerR925.RoundHttpR344(new LinkedHashMap<>(), conflict)) {
                    ApiClient.RawHttpResult raw = new ApiClient.RawHttpResult();
                    raw.bootId = "isolated-api34";
                    raw.body = "other";
                    raw.ok = true;
                    raw.httpCode = 200;
                    raw.requestStartWallMs = raw.bodyCompleteWallMs = raw.finishedWallMs = System.currentTimeMillis();
                    raw.requestStartMonoMs = raw.bodyCompleteMonoMs = raw.finishedMonoMs =
                            android.os.SystemClock.elapsedRealtime();
                    FetchLedgerR925.complete(store, bad, 1, raw);
                }
                barrier(store);
                try (SQLiteDatabase db = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY);
                     Cursor c = db.rawQuery("SELECT payload_hash FROM " + SchemaRevisionR925.TABLE_FETCH_LEDGER
                            + " WHERE request_id=?", new String[]{bad})) {
                    assertTrue(c.moveToFirst());
                    assertEquals(original, c.getString(0));
                    assertEquals(0, count(db, "r31_fetch_timing", bad));
                }
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(fixture, db -> {
                    db.execSQL("CREATE TRIGGER r24_trace_refusal BEFORE INSERT ON r31_fetch_timing "
                            + "BEGIN SELECT RAISE(ABORT,'ISOLATED_TIMING_REFUSAL'); END");
                    return 0;
                });
                String deferred;
                long issuesBefore = ((Number)FetchLedgerR925.transportTimingSnapshotR31().get("deferredOrRejectedWrites")).longValue();
                try (var scopeBatch = new FetchTimingBatchR24();
                     var owner = new FetchLedgerR925.RoundHttpR344(new LinkedHashMap<>(), scopeBatch)) {
                    deferred = receipt(store, 200);
                    FetchLedgerR925.payload(store, deferred, "ENGINEERING_ONLY", "202612010124", true, "observed");
                }
                barrier(store);
                assertTrue(((Number)FetchLedgerR925.transportTimingSnapshotR31()
                        .get("deferredOrRejectedWrites")).longValue() > issuesBefore);
                try (SQLiteDatabase db = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY);
                     Cursor c = db.rawQuery("SELECT status,payload_hash FROM " + SchemaRevisionR925.TABLE_FETCH_LEDGER
                            + " WHERE request_id=?", new String[]{deferred})) {
                    assertTrue(c.moveToFirst());
                    assertEquals("HTTP_PAYLOAD_ACCEPTED", c.getString(0));
                    assertEquals(RawHttpIdentityR34.payloadSha256("fixture-200"), c.getString(1));
                    assertEquals(0, count(db, "r31_fetch_timing", deferred));
                }
            } finally {store.close();}
            return null;
        });
        new Thread(task, "r24-timing-isolated").start();
        task.get(180, TimeUnit.SECONDS);
    }
}
