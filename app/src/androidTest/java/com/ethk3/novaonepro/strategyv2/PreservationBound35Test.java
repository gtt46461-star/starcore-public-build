package com.ethk3.novaonepro.strategyv2;

import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

/** When an export carries its own package measurement, M02 must refer to that same install. */
public final class PreservationBound35Test {
    private static final String APK=StatsR27.sha256("installed inspection bytes");
    private static final String CERT=StatsR27.sha256("active signer");
    private static Map<String,Object> source() {
        var proof=new LinkedHashMap<String,Object>();
        proof.put("state","VERIFIED_INSTALLATION");
        proof.put("installedVersionCode",(long)BuildConfig.VERSION_CODE);
        proof.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        proof.put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256);
        proof.put("apkSha256",APK);proof.put("certificateSha256",CERT);
        var source=new LinkedHashMap<String,Object>();
        source.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        source.put("verifiedInstallationR341",proof);
        source.put("apkSha256",APK);source.put("signingCertificateSha256",CERT);
        source.put("snapshotSha256",StatsR27.sha256("controlled immutable report"));
        return source;
    }
    private static Map<String,Object> identity() {
        var b=new LinkedHashMap<String,Object>();
        b.put("schema","R29_BASELINE_IDENTITY_1");b.put("status","MEASURED");
        b.put("versionCode",(long)BuildConfig.VERSION_CODE);
        b.put("versionName",BuildConfig.VERSION_NAME);b.put("applicationId",BuildConfig.APPLICATION_ID);
        b.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        b.put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256);
        b.put("installedApkSha256",APK);b.put("signingCertificateSha256",CERT);
        assertTrue(BaselineIdentityR29.matchesInstallation(b));
        return b;
    }
    private static File database() throws Exception {
        File f=File.createTempFile("preservation-capture-", ".db",
                InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir());
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,"
                    +"PRIMARY KEY(panel_id,key))");
        }
        return f;
    }
    private static Map<String,Object> ledger() {
        var doc=LegacyContinuityR27.preservation(InstrumentationRegistry.getInstrumentation().getTargetContext());
        assertTrue(LegacyContinuityR27.preservedCache(doc));
        return doc;
    }
    private static void measure(File file,Map<String,Object> source,String wanted,String marker) {
        try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            var view=ReportSnapshotR30.capture(db,source,null,t->null);
            assertTrue(view.errors.toString(),view.errors.isEmpty());
            var status=InstalledLedger35Test.observed(view,"M02");
            System.out.println("PRESERVATION_CAPTURE "+marker+" expected="+wanted+" observed="+status.get("status")
                    +" numerator="+status.get("numerator")+" denominator="+status.get("denominator"));
            assertEquals(marker,wanted,status.get("status"));
            if("PARTIAL".equals(wanted)){
                assertEquals(1832L,status.get("numerator"));assertEquals(1832L,status.get("denominator"));
                assertEquals("PARTIAL",InstalledLedger35Test.observed(view,"M01").get("status"));
            }else{
                assertNull(status.get("value"));assertNull(status.get("denominator"));assertNull(status.get("numerator"));
            }
            assertEquals("ok",DatabaseUtils.stringForQuery(db,"pragma integrity_check",null));
        }
    }
    @Test public void originalPairSurvivesRollbackAndTwoReopens() throws Exception {
        File f=database();
        try{
            var doc=ledger();
            assertNotNull(PreservationCache35Test.put(f,identity(),doc,19,true));
            measure(f,source(),"PARTIAL","first");
            var changed=identity();changed.put("installedApkSha256",CERT);
            PreservationCache35Test.put(f,changed,doc,20,false);
            measure(f,source(),"PARTIAL","after-rollback");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void sameCountFromDifferentApkCannotBeAttributedToManifest() throws Exception {
        File f=database();
        try{
            var b=identity();b.put("installedApkSha256",CERT);
            PreservationCache35Test.put(f,b,ledger(),21,true);
            measure(f,source(),"FAIL","different-apk");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void staleLedgerAndMixedTimestampsDoNotBecomeCoverage() throws Exception {
        File f=database();
        try{
            var doc=ledger();
            String[] changes={"updated_at=20","updated_at=21.25","updated_at='21-other'",
                    "payload_json=payload_json||' '","updated_at=0","payload_json=CAST(payload_json AS BLOB)"};
            for(int i=0;i<changes.length;i++){
                PreservationCache35Test.put(f,identity(),doc,21,true);
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    db.execSQL("UPDATE r27_chart_cache SET "+changes[i]+" WHERE panel_id='r29' AND key='legacy-preservation'");
                }
                measure(f,source(),"FAIL","mismatch-"+i);
            }
            PreservationCache35Test.put(f,identity(),doc,22,true);
            measure(f,source(),"PARTIAL","fresh");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void absentOrUnmeasuredInstallationWithholdsCoverage() throws Exception {
        File f=database();
        try{
            PreservationCache35Test.put(f,identity(),ledger(),21,true);
            var m=source(); m.remove("verifiedInstallationR341");
            measure(f,m,"INSUFFICIENT","missing-proof");
            m=source();m.remove("snapshotSha256");
            measure(f,m,"INSUFFICIENT","missing-snapshot");
            m=source();m.put("signingCertificateSha256",APK);
            measure(f,m,"FAIL","wrong-signature");
            m=source();m.put("sourceCommit","1111111111111111111111111111111111111111");
            measure(f,m,"FAIL","wrong-source");
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                db.execSQL("DELETE FROM r27_chart_cache WHERE panel_id='r29' AND key='baseline-identity'");
            }
            measure(f,source(),"INSUFFICIENT","unpaired");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void installedPairRejectsDriftInBothCopiesAndRecovers() throws Exception {
        File f=database();
        try{
            var doc=ledger();
            for(String statement:new String[]{
                    "UPDATE r27_chart_cache SET payload_json=CAST(payload_json AS BLOB) WHERE key='baseline-identity'",
                    "UPDATE r27_chart_cache SET updated_at=19.75",
                    "UPDATE r27_chart_cache SET updated_at=0",
                    "UPDATE r27_chart_cache SET payload_json=replace(payload_json,'NOT_VERIFIED','VERIFIED')",
                    "UPDATE r27_chart_cache SET payload_json=payload_json||' ' WHERE key='baseline-identity'"}){
                PreservationCache35Test.put(f,identity(),doc,19,true);
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){db.execSQL(statement);}
                measure(f,source(),"FAIL","invalid-pair");
            }
            var extra=new LinkedHashMap<String,Object>(doc);
            extra.put("unsupportedOverride",true);
            PreservationCache35Test.put(f,identity(),extra,20,true);
            measure(f,source(),"FAIL","unknown-ledger-field");
            PreservationCache35Test.put(f,identity(),doc,21,true);
            measure(f,source(),"PARTIAL","restored");
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
