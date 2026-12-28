package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.BuildIdentity;
import com.ethk3.novaonepro.BuildProvenanceR815;
import com.ethk3.novaonepro.ReportArchiveCP4;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** Measure the target package, then close the file between producer and consumer. */
public final class InstalledLedger35Test {
    static void save(SQLiteDatabase db,String key,Map<String,Object> m) {
        db.execSQL("INSERT OR REPLACE INTO r27_chart_cache VALUES('r29',?,?,?)",
                new Object[]{key,JsonR27.write(m),5L});
    }
    static Map<String,Object> observed(ReportR27.R30Input input,String key){
        var m=new LinkedHashMap<String,Object>();
        MetricEvaluatorR29.currentMeasurement(input,key,m);
        return m;
    }
    private static void compareInstalledFile(Context app,File dbFile,Map<String,Object> identity)throws Exception{
        String apk=ReportArchiveCP4.hash(new File(app.getApplicationInfo().sourceDir));
        var measured=BuildProvenanceR815.verifyRuntime(app);
        assertEquals(identity.get("installedApkSha256"),apk);
        assertEquals(apk,measured.apkSha256);
        assertEquals(identity.get("signingCertificateSha256"),measured.certSha256);
        var source=new LinkedHashMap<String,Object>();
        source.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);source.put("apkSha256",apk);
        source.put("verifiedInstallationR341",BuildIdentity.observedReportIdentityR341(measured,apk));
        if(measured.valid)source.put("signingCertificateSha256",measured.certSha256);
        try(var db=SQLiteDatabase.openDatabase(dbFile.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            var input=ReportSnapshotR30.capture(db,source,null,t->null);
            assertTrue(input.errors.toString(),input.errors.isEmpty());
            // A valid, signed inspection APK need not be the release package.
            assertEquals(measured.valid?"PARTIAL":"INSUFFICIENT",observed(input,"M01").get("status"));
            source.put("apkSha256",StatsR27.sha256("substitute"));
            var swapped=ReportSnapshotR30.capture(db,source,null,t->null);
            assertEquals("FAIL",observed(swapped,"M01").get("status"));
            assertEquals(measured.valid?"PARTIAL":"INSUFFICIENT",observed(input,"M01").get("status"));
        }
    }
    @Test public void currentApkAndLedgerComparedOnDiskAfterUpgrade()throws Exception{
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var identity=BaselineIdentityR29.describe(app);
        var legacy=LegacyContinuityR27.preservation(app);
        assertEquals(BuildConfig.APPLICATION_ID,app.getPackageName());
        assertTrue(identity.toString(),BaselineIdentityR29.matchesInstallation(identity));
        assertTrue(legacy.toString(),LegacyContinuityR27.preservedCache(legacy));
        assertEquals(299L,legacy.get("fileCards"));
        assertEquals(1832L,legacy.get("notYetReverified"));
        assertEquals(0L,legacy.get("regressionReceipts"));
        File file=File.createTempFile("ledger35-",".db",app.getCacheDir());
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,"
                        +"PRIMARY KEY(panel_id,key))");
                for(int i=0;i<75;i++)PreservationCache35Test.record(db,"health","p"+i,"newer",i+99);
                PreservationCache35Test.record(db,"health","baseline-identity","wrong",205);
                PreservationCache35Test.record(db,"asset","legacy-preservation","wrong",206);
            }
            for(int scenario=0;scenario<=4;scenario++){
                var b=new LinkedHashMap<>(identity);
                var p=new LinkedHashMap<>(legacy);
                if(scenario==1)b.put("applicationId",app.getPackageName()+".other");
                if(scenario==2)b.put("sourceCommit","e60d20a39ad3fcd6173761779d892e885d47242a");
                if(scenario==3)p.put("regressionReceipts",1L);
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    save(db,"baseline-identity",b);
                    save(db,"legacy-preservation",p);
                }
                for(int pass=0;pass<2;pass++){
                    try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                        var input=ReportSnapshotR30.capture(db,null,null,table->null);
                        assertTrue(input.errors.toString(),input.errors.isEmpty());
                        assertEquals(ReportR29.cached(db,"baseline-identity"),input.data.get("baselineIdentity"));
                        assertEquals(ReportR29.cached(db,"legacy-preservation"),input.data.get("legacyPreservation"));
                        var m1=observed(input,"M01");
                        var m2=observed(input,"M02");
                        assertEquals(scenario==1||scenario==2?"FAIL":"PARTIAL",m1.get("status"));
                        assertEquals(scenario==3?"FAIL":"PARTIAL",m2.get("status"));
                        assertEquals(scenario==3?null:Long.valueOf(1832),m2.get("denominator"));
                        if(scenario==3)assertNull(m2.get("value"));
                        assertEquals(79L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r27_chart_cache",null));
                        assertEquals("ok",DatabaseUtils.stringForQuery(db,"pragma integrity_check",null));
                    }
                }
            }
            PreservationCache35Test.verifyPair(file,identity,legacy);
            compareInstalledFile(app,file,identity);
            android.util.Log.i("Ledger35","readbacks=10 source="+identity.get("sourceCommit")
                    +" apk="+identity.get("installedApkSha256")+" cert="+identity.get("signingCertificateSha256")
                    +" asset="+legacy.get("assetSha256"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
