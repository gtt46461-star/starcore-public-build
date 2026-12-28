package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static com.ethk3.novaonepro.AttemptWindow35Test.*;
import static org.junit.Assert.*;

/** Compare the very same release requests after an older group finishes late. */
public final class WarmTiming35Test {
    private static File timing(String requested,String prior) throws Exception {
        File dir=job(),path=new File(dir,"snapshot.db");
        try(SQLiteDatabase empty=make(dir,240,0,false)){}
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            db.execSQL("UPDATE "+EVENT+" SET target_issue=attempt_id");
            db.execSQL("ALTER TABLE "+EVENT+" ADD COLUMN stage TEXT");
            db.execSQL("ALTER TABLE "+EVENT+" ADD COLUMN payload_text TEXT");
            for(String key:new String[]{"request_at","runtime_at","durable_at","queue_ms","compute_ms","commit_ms","total_ms"})
                db.execSQL("ALTER TABLE "+CARD+" ADD COLUMN "+key+" INTEGER");
            db.execSQL("ALTER TABLE "+CARD+" ADD COLUMN target_issue TEXT");
            db.execSQL("ALTER TABLE "+CARD+" ADD COLUMN process_id TEXT");
            db.execSQL("UPDATE "+CARD+" SET target_issue=attempt_id,process_id='test',"+
                    "durable_at=(CASE WHEN CAST(substr(attempt_id,4) AS INTEGER)<=112 THEN 90000 ELSE 130000 END)+CAST(substr(attempt_id,4) AS INTEGER),queue_ms=20,compute_ms=100,commit_ms=15,total_ms=135");
            db.execSQL("UPDATE "+CARD+" SET durable_at=120000,"+prior+
                    " WHERE CAST(substr(attempt_id,4) AS INTEGER) BETWEEN 113 AND 120");
            db.execSQL("UPDATE "+CARD+" SET durable_at=110000,"+requested+
                    " WHERE CAST(substr(attempt_id,4) AS INTEGER) BETWEEN 121 AND 128");
            db.execSQL("UPDATE "+CARD+" SET request_at=durable_at-total_ms,runtime_at=durable_at-total_ms+queue_ms");
            db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_ANALYSIS_REQUEST+
                    "(target_issue,status,attempts,request_at,deadline_at,last_transition_at,"+
                    "error_code,first_error_code,last_stage,generation,request_hash,history_hash,repair_version)");
            for(String key:new String[]{"execution_id","target_issue","elapsed_ms","heap_peak_bytes",
                    "heap_samples","gc_count","gc_time_ms","gc_status","lock_wait_ms","lock_wait_max_ms",
                    "db_body_max_ms","db_slice_overruns","budget_hash","stage_samples","reason"})
                db.execSQL("ALTER TABLE "+RESOURCE+" ADD COLUMN "+key+" TEXT");
            db.execSQL("ALTER TABLE "+RESOURCE+" ADD COLUMN release_code INTEGER DEFAULT "+RELEASE);
            db.execSQL("UPDATE "+RESOURCE+" SET target_issue=attempt_id");
        }
        return path;
    }
    private static String expand(File directory,String value)throws Exception{
        if(!value.startsWith(ReportTextCP12.REF_BEGIN))return value;
        String[] ref=value.substring(ReportTextCP12.REF_BEGIN.length(),value.length()-ReportTextCP12.REF_END.length()).split("\\|");
        File body=new File(directory,ref[0]);
        assertEquals(ref[1],ReportArchiveCP4.hash(body));
        assertEquals(Long.parseLong(ref[2]),body.length());
        try(FileInputStream in=new FileInputStream(body);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] page=new byte[8192];
            for(int n;(n=in.read(page))>=0;)out.write(page,0,n);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private static String capture(File path,String expected)throws Exception{
        String hash=ReportArchiveCP4.hash(path);
        String body;
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.toString(),null,SQLiteDatabase.OPEN_READONLY);
            ReportReadContextCP4 ctx=open(db,hash,new CancellationSignal())){
            String[] rendered={null};
            ctx.runCheck("RSEC-018",unused->{
                rendered[0]=RuntimeObservabilityR925.performanceSnapshotCP4(ctx,ctx);
                return new ReportCatalogCP4.CheckResult("NOT_PROVEN","synthetic",rendered[0]);
            },null,ReportCheckSliceR344.CHECK_MS);
            body=expand(ctx.jobDirectory(),rendered[0]);
        }
        assertEquals(hash,ReportArchiveCP4.hash(path));
        String prefix="B05_WARM_ACCEPTANCE=";
        int off=body.indexOf(prefix);
        assertTrue(off>=0);
        String actual=body.substring(off+prefix.length(),body.indexOf('\n',off));
        System.out.println("R35_WARM_WINDOW snapshot="+hash+" expected="+expected+" observed="+actual);
        assertEquals(expected,actual);
        return body;
    }
    private static final String FAST="total_ms=135", SLOW="queue_ms=3000,compute_ms=2900,total_ms=5915",
            CPU="compute_ms=3100,total_ms=3135",PASS="PASS_P95_WITHIN_BUDGET",FAIL="FAIL_P95_OVER_BUDGET",
            INCOMPLETE="INCOMPLETE_OR_FAILED_ATTEMPT_WINDOW";

    @Test public void newerSlowRequestsCannotBeDisplacedByEarlierFastOnes()throws Exception{
        File file=timing(SLOW,FAST);
        assertEquals(capture(file,FAIL),capture(file,FAIL));
    }
    @Test public void olderSlowAttemptsCannotDisplaceNewerValidRequests()throws Exception{
        File file=timing(FAST,SLOW);
        assertEquals(capture(file,PASS),capture(file,PASS));
    }
    @Test public void computeP95AlsoUsesTheRequestedWindow()throws Exception{
        capture(timing(CPU,FAST),FAIL);
    }
    @Test public void indexedRequestSequenceSurvivesReopenAboveIntRange()throws Exception{
        File file=timing(FAST,SLOW);
        long shift=1L<<40;
        try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(file,null)){
            writer.execSQL("UPDATE "+EVENT+" SET seq=seq+?",new Object[]{shift});
            writer.execSQL("ANALYZE");
        }
        assertEquals(capture(file,PASS),capture(file,PASS));
        org.json.JSONObject state=saved(new File(file.getParentFile(),CURSOR));
        assertEquals(120,state.getInt("distinct"));
        assertEquals(shift+480,state.getJSONArray("requests").getJSONObject(0).getLong("seq"));
    }
    @Test public void restoredSequenceMustStillPointToTheOriginalRequest()throws Exception{
        File file=timing(FAST,FAST);
        capture(file,PASS);
        File cursor=new File(file.getParentFile(),CURSOR);
        org.json.JSONObject receipt=new org.json.JSONObject(ReportJobJournalCP12.readAtomic(cursor,65536));
        org.json.JSONObject state=saved(cursor);
        org.json.JSONObject first=state.getJSONArray("requests").getJSONObject(0);
        assertEquals("id-240",first.getString("id"));
        // Same ID, same target, same game, but the next event is CANONICAL.
        first.put("seq",first.getLong("seq")+1);
        String body=state.toString();
        receipt.put("body",body).put("sha256",V51ChecksumEngine.sha256(receipt.getString("scope")+"|"+body));
        ReportJobJournalCP12.writeAtomic(cursor,receipt.toString());
        capture(file,INCOMPLETE);
    }
    @Test public void negativeOrMissingTimesCannotCountAsZeroLatency()throws Exception{
        capture(timing("total_ms=-1",FAST),INCOMPLETE);
        capture(timing("compute_ms=NULL",FAST),INCOMPLETE);
    }

    @Test public void liveAndSnapshotUseTheSameSelectedDistributions()throws Exception{
        for(String duration:new String[]{FAST,SLOW,CPU}){
            File file=timing(duration,FAST);
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY);
                ReportReadContextCP4 ctx=open(db,ReportArchiveCP4.hash(file),new CancellationSignal())){
                var live=RuntimeAttemptObservabilityR926.warmWindowR35(db);
                assertNotNull(live);
                assertEquals(120,live.total.size());
                assertEquals(duration.equals(SLOW)?5915:duration.equals(CPU)?3135:135,
                        Batch2ContractCoreR926.latencyStats(live.total,5000).p95);
                ctx.runCheck("RSEC-018",unused->{
                    var export=RuntimeAttemptObservabilityR926.warmSnapshotR35(ctx);
                    assertNotNull(export);
                    for(java.util.List<Long> field:java.util.List.of(export.queue,export.compute,export.commit,export.total,
                            live.queue,live.compute,live.commit,live.total))java.util.Collections.sort(field);
                    assertEquals(live.queue,export.queue);assertEquals(live.compute,export.compute);
                    assertEquals(live.commit,export.commit);assertEquals(live.total,export.total);
                    return new ReportCatalogCP4.CheckResult("NOT_PROVEN","synthetic","same selected attempts");
                },null,ReportCheckSliceR344.CHECK_MS);
            }
        }
    }

    private static void mismatch(String sql)throws Exception{
        File file=timing(FAST,FAST);
        try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(file,null)){writer.execSQL(sql);}
        capture(file,INCOMPLETE);
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            assertNull(RuntimeAttemptObservabilityR926.warmWindowR35(db));
        }
    }
    @Test public void cannotUseAnotherTargetsTiming()throws Exception{
        mismatch("UPDATE "+CARD+" SET target_issue='wrong' WHERE attempt_id='id-240'");
    }
    @Test public void cannotUseAnotherGamesCanonicalWrite()throws Exception{
        mismatch("UPDATE "+EVENT+" SET game_code='foreign' WHERE attempt_id='id-240' AND event_type='CANONICAL'");
    }
    @Test public void cannotUseAnotherReleasesResourceConfirmation()throws Exception{
        mismatch("UPDATE "+RESOURCE+" SET release_code="+(RELEASE-1)+" WHERE attempt_id='id-240'");
    }
    @Test public void cannotUseAnotherTargetsResourceConfirmation()throws Exception{
        mismatch("UPDATE "+RESOURCE+" SET target_issue='foreign' WHERE attempt_id='id-240'");
    }

    @Test public void invalidLegacyDurationsAreNotRenderedAsZeroMillisecondSamples()throws Exception{
        File file=timing(FAST,FAST);
        try(SQLiteDatabase writer=SQLiteDatabase.openOrCreateDatabase(file,null)){
            writer.execSQL("UPDATE "+CARD+" SET total_ms=NULL WHERE sample_class='WARM_MONOTONIC'");
            writer.execSQL("UPDATE "+CARD+" SET compute_ms=-1 WHERE attempt_id='id-239'");
        }
        String report=capture(file,INCOMPLETE);
        String display=report.substring(report.indexOf("WARM_MONOTONIC N="),report.indexOf("B05_WARM_ACCEPTANCE="));
        assertTrue(display,display.startsWith("WARM_MONOTONIC N=120"));
        assertTrue(display,display.contains("compute P50=N/A P95=N/A P99=N/A"));
        assertTrue(display,display.contains("requestToDurable P50=N/A P95=N/A P99=N/A"));
        assertTrue(display,display.contains("queue P50=20ms"));
        assertTrue(display,display.contains("commit P50=15ms"));
    }
}
