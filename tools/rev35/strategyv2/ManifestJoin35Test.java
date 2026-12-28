package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Capture both sides through the normal SQLite reader, with no device or W claim. */
public final class ManifestJoin35Test {
    final Map<String,Object> cached=new LinkedHashMap<>(),owner=new LinkedHashMap<>(),source=new LinkedHashMap<>();
    final String digest=StatsR27.sha256("test-installed-apk"),cert=StatsR27.sha256("test-certificate");

    public ManifestJoin35Test(){
        cached.put("schema","R29_BASELINE_IDENTITY_1");cached.put("status","MEASURED");
        cached.put("applicationId",BuildConfig.APPLICATION_ID);cached.put("versionName",BuildConfig.VERSION_NAME);
        cached.put("versionCode",BuildConfig.VERSION_CODE);cached.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        cached.put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256);
        cached.put("installedApkSha256",digest);cached.put("signingCertificateSha256",cert);
        owner.put("state","VERIFIED_INSTALLATION");owner.put("apkSha256",digest);
        owner.put("certificateSha256",cert);owner.put("installedVersionCode",BuildConfig.VERSION_CODE);
        owner.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);owner.put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256);
        source.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);source.put("apkSha256",digest);
        source.put("signingCertificateSha256",cert);source.put("verifiedInstallationR341",owner);
    }
    void check(String expected,boolean recorded)throws Exception{
        File file=File.createTempFile("manifest-join-",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
                if(recorded)db.execSQL("INSERT INTO r27_chart_cache VALUES('r29','baseline-identity',?,17)",new Object[]{JsonR27.write(cached)});
            }
            for(int i=0;i<2;i++){
                try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    var input=ReportSnapshotR30.capture(db,source,null,t->null);
                    assertTrue(input.errors.toString(),input.errors.isEmpty());
                    var result=new LinkedHashMap<String,Object>();
                    MetricEvaluatorR29.currentMeasurement(input,"M01",result);
                    assertEquals(expected,result.get("status"));
                    Map<String,Object> exported=null;
                    for(var row:input.metricResults)if("M01".equals(row.get("metricId")))exported=row;
                    assertNotNull(exported);assertEquals(expected,exported.get("status"));
                    assertEquals("PARTIAL".equals(expected)?1L:0L,exported.get("sampleCount"));
                    if(!"PARTIAL".equals(expected)){
                        assertNull(result.get("value"));assertNull(result.get("numerator"));assertNull(result.get("denominator"));
                    }
                    assertEquals(recorded?cached.get("installedApkSha256"):null,
                            recorded?ReportR29.cached(db,"baseline-identity").get("installedApkSha256"):ReportR29.cached(db,"baseline-identity"));
                }
            }
        }finally{file.delete();}
    }
    @Test public void originalStillNeedsExternalReceipt()throws Exception {check("PARTIAL",true);}
    @Test public void replacedApkOfTheSameNameAndCommitIsRejected()throws Exception{
        cached.put("installedApkSha256",StatsR27.sha256("different build"));check("FAIL",true);
    }
    @Test public void cachedSignerIsNotCurrent()throws Exception{
        cached.put("signingCertificateSha256",StatsR27.sha256("old signer"));check("FAIL",true);
    }
    @Test public void swappedManifestIsRejected()throws Exception{
        source.put("apkSha256",StatsR27.sha256("different manifest input"));check("FAIL",true);
    }
    @Test public void sourceWithNoCertificateCannotBorrowOneFromSqlite()throws Exception{
        owner.put("state","UNVERIFIED_IDENTITY");owner.remove("certificateSha256");source.remove("signingCertificateSha256");
        check("INSUFFICIENT",true);
    }
    @Test public void wrongReleaseDoesNotSupplyEvidence()throws Exception{
        owner.put("releaseManifestSha256",StatsR27.sha256("another release"));check("FAIL",true);
    }
    @Test public void noHealthTurnAtCaptureCanStillUseDirectlyMeasuredOriginal()throws Exception{
        check("PARTIAL",false);
    }
    @Test public void alternateOwnerCannotUseTheSameReport()throws Exception{
        owner.put("certificateSha256",StatsR27.sha256("foreign"));check("FAIL",true);
        owner.put("certificateSha256",cert);
        owner.put("installedVersionCode",BuildConfig.VERSION_CODE+0.5);check("FAIL",true);
    }
    @Test public void missingMeasurementsDoNotPromoteOrFailAnUnknownPackage()throws Exception{
        source.clear();check("INSUFFICIENT",false);
    }
    @Test public void conflictingSnapshotsAreRejectedEvenIfTheCacheIsEmpty()throws Exception{
        owner.put("apkSha256",StatsR27.sha256("other capture"));check("FAIL",false);
    }
}
