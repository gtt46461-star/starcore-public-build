package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public final class InheritedReadback35Test {
    static Map<String,Object> original() throws Exception {
        String json=new String(Files.readAllBytes(Paths.get("app/src/main/assets/"+LegacyContinuityR27.PRESERVATION_ASSET)),
                java.nio.charset.StandardCharsets.UTF_8);
        return LegacyContinuityR27.preservation(json,Collections.emptyMap());
    }
    static void reopen(Map<String,Object> ledger,boolean good) throws Exception {
        File file=File.createTempFile("legacy-readback-",".db");
        try {
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
                db.execSQL("INSERT INTO r27_chart_cache VALUES('r29','legacy-preservation',?,10)",
                        new Object[]{JsonR27.write(ledger)});
            }
            for(int pass=0;pass<2;pass++){
                try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    var source=ReportSnapshotR30.capture(db,null,null,t->null);
                    assertTrue(source.errors.toString(),source.errors.isEmpty());
                    assertEquals(ReportR29.cached(db,"legacy-preservation"),source.data.get("legacyPreservation"));
                    var measured=new LinkedHashMap<String,Object>();
                    MetricEvaluatorR29.currentMeasurement(source,"M02",measured);
                    assertEquals(good?"PARTIAL":"FAIL",measured.get("status"));
                    if(good)assertEquals(1832L,measured.get("denominator"));
                    else for(String k:new String[]{"numerator","denominator","value"})assertNull(measured.get(k));
                }
            }
        } finally {file.delete();}
    }
    @Test public void retainedOriginalIsNeverARegressionPass()throws Exception{reopen(original(),true);}
    @Test public void forgedClosureCannotBorrowTheOriginalDenominator()throws Exception{
        var row=original();row.put("byClosure",Collections.singletonMap("VERIFIED",1832L));reopen(row,false);
    }
    @Test public void redistributedHistoricalStatusesDoNotChangeTheTotal()throws Exception{
        var row=original();
        @SuppressWarnings("unchecked") var buckets=(Map<String,Long>)row.get("byOriginalStatus");
        buckets.put("DESIGN_BOUND",buckets.get("DESIGN_BOUND")+1);
        buckets.put("DUPLICATE_ALIAS",buckets.get("DUPLICATE_ALIAS")-1);
        reopen(row,false);
    }
    @Test public void incompatibleCardExpectationIsNotFullCoverage() throws Exception {
        var row=original();row.put("expectedFileCards",300L);reopen(row,false);
    }
    @Test public void missingOriginalDispositionsFailClosed() throws Exception {
        var row=original();row.remove("byOriginalStatus");reopen(row,false);
    }
    @Test public void installReadFailureRollbackAndDeletedCacheAreRetried()throws Exception{
        File file=File.createTempFile("ledger-roundtrip",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            }
            var id=new LinkedHashMap<String,Object>();
            id.put("schema","R29_BASELINE_IDENTITY_1");id.put("status","MEASURED");
            id.put("applicationId",BuildConfig.APPLICATION_ID);id.put("versionName",BuildConfig.VERSION_NAME);
            id.put("versionCode",BuildConfig.VERSION_CODE);id.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            id.put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256);
            id.put("installedApkSha256",StatsR27.sha256("test APP"));id.put("signingCertificateSha256",StatsR27.sha256("test cert"));
            PreservationCache35Test.verifyPair(file,id,original());
        }finally{file.delete();}
    }
}
