package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public final class FetchTrace35Test {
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

    @Test public void rejectedWriterKeepsTimingUntilARealReadBackWithoutTouchingTheLiveReceipt() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            DbStore store = new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull(store.getLatestDraw());
                String path = store.readable().getPath();
                var coordinator=store.coordinatorForResearchR952();
                var fixture=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                        "R344_B05_CHECKPOINT_FIXTURE_SCHEMA");
                coordinator.runAtomicWriteOrThrowF01(fixture, db -> {
                    FetchLedgerR925.ensureR31Timing(db);
                    db.execSQL("CREATE TRIGGER r35_trace_refusal BEFORE INSERT ON r31_fetch_timing "
                            + "BEGIN SELECT RAISE(ABORT,'ISOLATED_TIMING_REFUSAL'); END");
                    return 0;
                });
                String first,failed;
                String issue="202612010134";
                long original;
                try(var batch=new FetchTimingBatchR24();
                    var owner=new FetchLedgerR925.RoundHttpR344(new LinkedHashMap<>(),batch)){
                    failed=receipt(store, 429);
                    first=receipt(store, 200);
                    FetchLedgerR925.payload(store, first, "ENGINEERING_ONLY", issue, true, "observed");
                }
                barrier(store);
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals(0,count(db,"r31_fetch_timing",first));
                    assertEquals(0,count(db,"r31_fetch_timing",failed));
                    assertEquals(1,count(db,SchemaRevisionR925.TABLE_FETCH_LEDGER,failed));
                    try(Cursor c=db.rawQuery("SELECT first_available_at,status FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+
                            " WHERE request_id=?",new String[]{first})){
                        assertTrue(c.moveToFirst());original=c.getLong(0);
                        assertTrue(original>0);
                        assertEquals("HTTP_PAYLOAD_ACCEPTED",c.getString(1));
                    }
                }
                coordinator.runAtomicWriteOrThrowF01(fixture,db->{
                    db.execSQL("DROP TRIGGER r35_trace_refusal");
                    return 0;
                });
                String last;
                try(var batch=new FetchTimingBatchR24();
                    var owner=new FetchLedgerR925.RoundHttpR344(new LinkedHashMap<>(),batch)){
                    last=receipt(store,200);
                    assertNotEquals(first,last);
                }
                barrier(store);
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY)){
                    System.out.println("R35_RETRY_TIMING first="+count(db,"r31_fetch_timing",first)+
                            " failed="+count(db,"r31_fetch_timing",failed)+" next="+count(db,"r31_fetch_timing",last));
                    for(String id:new String[]{first,failed,last}){
                        assertEquals(1,count(db,SchemaRevisionR925.TABLE_FETCH_LEDGER,id));
                        assertEquals(1,count(db,"r31_fetch_timing",id));
                    }
                    try(Cursor c=db.rawQuery("SELECT l.first_available_at,l.status,t.issue,t.accepted,t.payload_hash,"
                            +"t.boot_id,t.request_wall_ms FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+
                            " l JOIN r31_fetch_timing t USING(request_id) WHERE request_id=?",new String[]{first})){
                        assertTrue(c.moveToFirst());
                        assertEquals(original,c.getLong(0));
                        assertEquals("HTTP_PAYLOAD_ACCEPTED",c.getString(1));
                        assertEquals(issue,c.getString(2));assertEquals(1,c.getInt(3));
                        assertEquals(RawHttpIdentityR34.payloadSha256("fixture-200"),c.getString(4));
                        assertEquals("isolated-api34",c.getString(5));
                        assertTrue(c.getLong(6)>0&&c.getLong(6)<=original);
                    }
                }
            } finally {store.close();}
            return null;
        });
        new Thread(task, "r35-fetch-trace-rollback").start();
        task.get(180, TimeUnit.SECONDS);
    }
}
