package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ReportCheckSliceR344Test {
    private ReportReadContextCP4 open(SQLiteDatabase db,String job,String hash,CancellationSignal signal) {
        return new ReportReadContextCP4(db,job,hash,12345L,new ReportReadContextCP4.RuntimeObservationCP4("{}"),
                new ReportReadContextCP4.SourceManifestCP4("{}"),signal,4L<<20);
    }

    @Test public void businessScopeKeepsTheCompleteIdentityEnvelope() throws Exception {
        android.content.Context app = InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        ServiceHeartbeatStore heartbeat = new ServiceHeartbeatStore(app);
        RuntimeHealthLedgerR36.BusinessTruth truth = new RuntimeHealthLedgerR36.BusinessTruth();
        String database = "344".repeat(21) + "a";
        heartbeat.writeBusinessTruth(truth, "UNKNOWN", "UNKNOWN", database);
        String scope = heartbeat.readBusinessTruth().observationScope;
        assertTrue(scope.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 300);
        JSONObject parsed = new JSONObject(scope);
        assertEquals(BuildConfig.SOURCE_COMMIT_R26, parsed.getString("sourceCommit"));
        assertEquals(database, parsed.getString("databaseIdentity"));
        assertTrue(parsed.getLong("sampleMonoAt") >= 0);
        assertFalse(parsed.getString("processEpoch").isEmpty());
    }
    @Test public void businessScopeRoundTripsEscapesAndRejectsDamagedHistory() throws Exception {
        JSONObject scope = new JSONObject(new RuntimeObservationScopeR341("a".repeat(64),"b".repeat(40),
                "进程\"一", "boot", "数据库\\路径".repeat(90), 12345, 7, null).exportEnvelope());
        String raw = scope.toString();
        assertTrue(raw.length()>433);
        assertEquals(raw,RuntimeObservationScopeR341.checkedBusinessScope(raw));
        scope.remove("bootId");
        for (String invalid : new String[]{raw.substring(0,300), scope.toString(), "{"}) {
            try { RuntimeObservationScopeR341.checkedBusinessScope(invalid); fail("invalid scope"); }
            catch (RuntimeException expected) { assertFalse(expected instanceof ClassCastException); }
        }
    }

    private static void emitMemo(String check, String terminal, int calls, long budget, String reason)
            throws Exception {
        JSONObject row=new JSONObject().put("check",check).put("terminal",terminal)
                .put("factoryCalls",calls).put("budgetMs",budget).put("reason",reason);
        android.os.Bundle observation=new android.os.Bundle();
        observation.putString("r344Memo",row.toString());
        InstrumentationRegistry.getInstrumentation().sendStatus(2,observation);
    }

    @Test public void localBudgetRetriesStableSqlErrorIsSharedAndGlobalCancelStops() throws Exception {
        File dir=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),"memo-"+UUID.randomUUID());
        assertTrue(dir.mkdir());
        File file=new File(dir,"snapshot.db");
        try (SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)) {
            db.execSQL("CREATE TABLE fixture(n INTEGER)");
            db.execSQL("INSERT INTO fixture VALUES(37)");
        }
        CancellationSignal global=new CancellationSignal();
        try (SQLiteDatabase db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY);
             ReportReadContextCP4 ctx=open(db,"memo-job",ReportArchiveCP4.hash(file),global)) {
            AtomicInteger calls=new AtomicInteger();
            ReportCatalogCP4.CheckRunner query=unused -> {
                long n=ctx.memo("budget-fixture",Long.class,()->{
                    if (calls.incrementAndGet()==1) return ctx.scalarLong("WITH RECURSIVE t(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM t WHERE n<50000000) SELECT sum(n) FROM t",null);
                    return ctx.scalarLong("SELECT n FROM fixture",null);
                });
                assertEquals(37,n);
                return new ReportCatalogCP4.CheckResult("OBSERVED","fixture",Long.toString(n));
            };
            try {ctx.runCheck("A",query,null,25);fail("missing local timeout");}
            catch(ReportReadContextCP4.ReportReadFailureCP4 error) {
                assertTrue(error.code.startsWith("REPORT_CHECK_TIMEOUT|A|"));
                emitMemo("A","LOCAL_TIMEOUT",calls.get(),25,error.code);
            }
            ctx.runCheck("B",query,null,1000);
            assertEquals(2,calls.get());
            emitMemo("B","EXECUTED",calls.get(),1000,"37");
            assertEquals("separate",ctx.memo("budget-fixture",String.class,()->"separate"));
            String fingerprint=null;
            AtomicInteger missing=new AtomicInteger();
            for (String id : new String[]{"A","B"}) {
                try {
                    ctx.runCheck(id,unused->{
                        ctx.memo("missing-fixture",Long.class,()->{missing.incrementAndGet();return ctx.scalarLong("SELECT n FROM missing_fixture",null);});
                        return null;
                    },null,1000);
                    fail("expected missing dependency");
                } catch(ReportReadContextCP4.ReportReadFailureCP4 failure) {
                    String actual=ReportReadContextCP4.dependencyFailure(failure);
                    assertNotNull(actual);
                    if (fingerprint!=null) assertEquals(fingerprint,actual);
                    fingerprint=actual;
                    assertEquals(1,missing.get());
                    emitMemo(id,"SOURCE_UNAVAILABLE",missing.get(),1000,actual);
                }
            }
            assertEquals(37,ctx.scalarLong("SELECT n FROM fixture",null));
            emitMemo("C","EXECUTED",0,1000,"37");
            global.cancel();
            for (String id : new String[]{"A","B","C"}) {
                try {ctx.runCheck(id,query,null,1000);fail("cancelled job executed");}
                catch (ReportReadContextCP4.ReportReadFailureCP4 expected) {
                    assertEquals("REPORT_CONTEXT_CANCELLED",expected.code);
                    emitMemo(id,"CANCELLED",calls.get(),1000,expected.code);
                }
            }
        }
    }

    private void emitCursor(String input,String actual) throws Exception {
        android.os.Bundle obs=new android.os.Bundle();
        obs.putString("r344Cursor",new JSONObject().put("input",input).put("actual",actual).toString());
        InstrumentationRegistry.getInstrumentation().sendStatus(2,obs);
    }

    @Test public void damagedForeignAndExhaustedCursorsCannotComplete() throws Exception {
        File dir=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),"audit-"+UUID.randomUUID());
        assertTrue(dir.mkdir());
        File file=new File(dir,"snapshot.db");
        try (SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)) {
            db.execSQL("CREATE TABLE fixture(n INTEGER)");
            db.execSQL("INSERT INTO fixture VALUES(37)");
        }
        String hash=ReportArchiveCP4.hash(file);
        try (SQLiteDatabase db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)) {
            try (ReportReadContextCP4 ctx=open(db,"job",hash,new CancellationSignal());
                 ReportCheckSliceR344 slice=new ReportCheckSliceR344(ctx)) {
                assertNull(slice.next("RSEC-018"));
                assertEquals("37",ReportCheckSliceR344.auditSection(ctx,0,()->""+ctx.scalarLong("SELECT n FROM fixture",null)));
                try { slice.retryAfterTimeout("RSEC-018"); fail("must yield"); }
                catch (IOException expected) {assertEquals(ReportCheckSliceR344.YIELD,expected.getMessage());}
            }
            File cursor=new File(dir,"audit-018-0.json");
            String saved=ReportJobJournalCP12.readAtomic(cursor,8192);
            JSONObject corrupt=new JSONObject(saved).put("body","{}");
            ReportJobJournalCP12.writeAtomic(cursor,corrupt.toString());
            try (ReportReadContextCP4 ctx=open(db,"job",hash,new CancellationSignal())) {
                try {ReportCheckSliceR344.auditSection(ctx,0,()->"unexpected");fail("damaged cursor");}
                catch (ReportReadContextCP4.ReportReadFailureCP4 error) {
                    assertEquals("REPORT_AUDIT_CURSOR_INVALID",error.code);emitCursor("changed-output",error.code);
                }
            }
            ReportJobJournalCP12.writeAtomic(cursor,saved);
            try (ReportReadContextCP4 ctx=open(db,"job","a".repeat(64),new CancellationSignal())) {
                try {ReportCheckSliceR344.auditSection(ctx,0,()->"unexpected");fail("foreign cursor");}
                catch (ReportReadContextCP4.ReportReadFailureCP4 error) {
                    assertEquals("REPORT_AUDIT_CURSOR_INVALID",error.code);emitCursor("changed-snapshot",error.code);
                }
            }
            try (ReportReadContextCP4 ctx=open(db,"job",hash,new CancellationSignal());
                 ReportCheckSliceR344 slice=new ReportCheckSliceR344(ctx)) {
                assertNull(slice.next("RSEC-018"));
                assertEquals("37",ReportCheckSliceR344.auditSection(ctx,0,()->{throw new AssertionError("recomputed");}));
                slice.retryAfterTimeout("RSEC-018");
                emitCursor("second-timeout","RETRY_EXHAUSTED");
            }
        }
    }

    @Test public void deliveryShowsExecutedCountAndOriginalScopeIndependently() throws Exception {
        JSONObject index=new JSONObject().put("evidenceComplete",true).put("allChecksPassed",false)
                .put("performedChecksR344",new JSONObject().put("executed",56).put("registered",96))
                .put("rawPayloadCoverageR341",new JSONObject().put("mode","DIAGNOSTIC"));
        String text=CompleteReportFileR927.deliverySummary(index);
        assertTrue(text.contains("已核验") && text.contains("56/96") && text.contains("通过=false")
                && text.contains("诊断包"));
        index.put("rawPayloadCoverageR341",new JSONObject().put("mode","FULL_RAW").put("allRequestedRawPayload",false));
        assertTrue(CompleteReportFileR927.deliverySummary(index).contains("请求的原件未齐"));
        assertTrue(CompleteReportFileR927.deliverySummary(new JSONObject()).contains("范围见清单"));
    }

    @Test public void sealedPrefixKeepsErrorsAndTextAfterClosingReader() throws Exception {
        File dir=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),"slice-"+UUID.randomUUID());
        assertTrue(dir.mkdir());
        File image=new File(dir,"snapshot.db");
        try (SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(image,null)) {
            db.execSQL("CREATE TABLE fixture(n INTEGER)");
            db.execSQL("INSERT INTO fixture VALUES(37)");
        }
        String hash=ReportArchiveCP4.hash(image);
        AtomicLong clock=new AtomicLong(100);
        String row=new JSONObject().put("kind","check_result").put("id","RSEC-001")
                .put("execution_state","READ_ERROR").put("domain_outcome","SOURCE_UNAVAILABLE").toString();
        try (SQLiteDatabase db=SQLiteDatabase.openDatabase(image.toString(),null,SQLiteDatabase.OPEN_READONLY)) {
            try (ReportReadContextCP4 ctx=open(db,"job",hash,new CancellationSignal());
                 ReportCheckSliceR344 slice=new ReportCheckSliceR344(ctx,clock::get)) {
                assertNull(slice.next("RSEC-001"));
                assertEquals(37,ctx.scalarLong("SELECT n FROM fixture",null));
                ctx.recordSourceFailureR341("test","SQLITE_READ_FAILED");
                ReportTextCP12 text=new ReportTextCP12(ctx);
                for(int i=0;i<1024;i++) text.append("immutable stream member ");
                assertTrue(text.toString().startsWith(ReportTextCP12.REF_BEGIN));
                slice.append(row);
                clock.addAndGet(ReportCheckSliceR344.SLICE_MS);
                try {slice.next("RSEC-002"); fail("missing slice boundary");}
                catch (IOException stop) {assertEquals(ReportCheckSliceR344.YIELD,stop.getMessage());}
            }
            try (ReportReadContextCP4 ctx=open(db,"job",hash,new CancellationSignal());
                 ReportCheckSliceR344 slice=new ReportCheckSliceR344(ctx,clock::get)) {
                assertEquals("READ_ERROR",slice.next("RSEC-001").getString("execution_state"));
                slice.append(row);
                assertNull(slice.next("RSEC-002"));
                assertEquals("SQLITE_READ_FAILED",ctx.sourceFailuresR341().get(0).get("reason"));
                assertEquals(37,ctx.scalarLong("SELECT n FROM fixture",null));
            }
            try (ReportReadContextCP4 ctx=open(db,"other-job",hash,new CancellationSignal());
                 ReportCheckSliceR344 slice=new ReportCheckSliceR344(ctx,clock::get)) {
                assertNull(slice.next("RSEC-001"));
            }
            AtomicInteger calls=new AtomicInteger();
            CancellationSignal signal=new CancellationSignal();
            try (ReportReadContextCP4 ctx=open(db,"job",hash,signal)) {
                for(int attempt=0;attempt<2;attempt++) {
                    try {ctx.memo("fixture",()->{calls.incrementAndGet();return ctx.scalarLong("SELECT missing FROM fixture",null);});fail();}
                    catch(RuntimeException failure){assertNotNull(ReportReadContextCP4.dependencyFailure(failure));}
                }
                assertEquals(1,calls.get());
                signal.cancel();
                try {ctx.memo("fixture",()->1);fail();}
                catch(RuntimeException cancelled){assertNull(ReportReadContextCP4.dependencyFailure(cancelled));}
            }
            try (ReportReadContextCP4 fresh=open(db,"job",hash,new CancellationSignal())) {
                assertEquals(Long.valueOf(37),fresh.memo("fixture",()->fresh.scalarLong("SELECT n FROM fixture",null)));
            }
        }
    }

    @Test public void completeCatalogSurvivesAnInterruptedLaterSection() throws Exception {
        File dir = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "finished-checks-" + UUID.randomUUID());
        assertTrue(dir.mkdir());
        File image = new File(dir, "snapshot.db");
        try (SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(image, null)) {
            db.execSQL("CREATE TABLE fixture(n INTEGER)");
            db.execSQL("INSERT INTO fixture VALUES(37)");
        }
        String hash = ReportArchiveCP4.hash(image);
        File manifest = new File(dir, "render-artifacts.jsonl");
        String manifestHash;
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(image.toString(), null, SQLiteDatabase.OPEN_READONLY);
             ReportReadContextCP4 ctx = open(db, "job", hash, new CancellationSignal());
             ReportCheckSliceR344 slice = new ReportCheckSliceR344(ctx, () -> 100L)) {
            ReportTextCP12 text = new ReportTextCP12(ctx);
            for (int i = 0; i < 1024; i++) text.append("complete catalog evidence ");
            String member = text.toString();
            ctx.recordSourceFailureR341("fixture", "READ_ERROR");
            for (int i = 1; i <= 96; i++) {
                String id = String.format(Locale.ROOT, "RSEC-%03d", i);
                assertNull(slice.next(id));
                slice.append(new JSONObject().put("kind", "check_result").put("id", id)
                        .put("evidence", member).put("health", "UNKNOWN").toString());
            }
            slice.finishCatalog();
            manifestHash = ReportArchiveCP4.hash(manifest);
        }
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(image.toString(), null, SQLiteDatabase.OPEN_READONLY);
             ReportReadContextCP4 ctx = open(db, "job", hash, new CancellationSignal());
             ReportCheckSliceR344 slice = new ReportCheckSliceR344(ctx, () -> 200_000L)) {
            for (int i = 1; i <= 96; i++) {
                String id = String.format(Locale.ROOT, "RSEC-%03d", i);
                JSONObject restored = slice.next(id);
                assertEquals("UNKNOWN", restored.getString("health"));
                slice.append(restored.toString());
            }
            slice.finishCatalog();
            ctx.finishArtifacts();
            assertEquals("READ_ERROR", ctx.sourceFailuresR341().get(0).get("reason"));
            assertEquals(manifestHash, ReportArchiveCP4.hash(manifest));
            assertEquals(96, new JSONObject(ReportJobJournalCP12.readAtomic(
                    new File(dir, "check-slice.json"), 8192)).getInt("completed"));
        }
    }
}
