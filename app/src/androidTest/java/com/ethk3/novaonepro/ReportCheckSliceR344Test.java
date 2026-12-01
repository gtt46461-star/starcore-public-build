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
