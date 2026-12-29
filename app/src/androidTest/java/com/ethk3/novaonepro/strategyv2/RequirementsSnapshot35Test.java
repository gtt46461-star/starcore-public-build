package com.ethk3.novaonepro.strategyv2;

import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.BuildConfig;
import java.io.File;
import java.io.StringWriter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Read the installed registry and the persisted health pair through the R26 export. */
public final class RequirementsSnapshot35Test {
    private static final String APK=PolicyIdentityR26.sha256("controlled inspection APK");
    private static final String CERT=PolicyIdentityR26.sha256("controlled inspection signer");
    private static Map<String,Object> baseline(){
        Map<String,Object> b=new LinkedHashMap<>();
        b.put("schema","R29_BASELINE_IDENTITY_1");
        b.put("status","MEASURED");
        b.put("applicationId",BuildConfig.APPLICATION_ID);
        b.put("versionName",BuildConfig.VERSION_NAME);
        b.put("versionCode",(long)BuildConfig.VERSION_CODE);
        b.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
        b.put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256);
        b.put("installedApkSha256",APK);
        b.put("signingCertificateSha256",CERT);
        assertTrue(BaselineIdentityR29.matchesInstallation(b));
        return b;
    }
    private static JSONObject source() throws Exception {
        JSONObject owner=new JSONObject().put("state","VERIFIED_INSTALLATION")
                .put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26).put("releaseManifestSha256",BuildConfig.RELEASE_MANIFEST_SHA256)
                .put("installedVersionCode",BuildConfig.VERSION_CODE).put("apkSha256",APK).put("certificateSha256",CERT);
        return new JSONObject().put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26)
                .put("snapshotSha256",PolicyIdentityR26.sha256("controlled snapshot"))
                .put("apkSha256",APK).put("signingCertificateSha256",CERT)
                .put("verifiedInstallationR341",owner);
    }
    private static JSONObject reopen(File f,JSONObject source)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            StringWriter writer=new StringWriter();
            RuntimeReportR26.writeSnapshot(db,source,null,new CancellationSignal(),step->{},writer);
            JSONObject report=new JSONObject(writer.toString());
            assertEquals("INCOMPLETE",report.getString("overallAcceptance"));
            assertEquals("ok",DatabaseUtils.stringForQuery(db,"pragma integrity_check",null));
            JSONArray sections=report.getJSONArray("sections");
            for(int i=0;i<sections.length();i++){
                JSONObject chapter=sections.getJSONObject(i);
                if("REQUIREMENTS".equals(chapter.getString("sectionId")))return chapter;
            }
            throw new AssertionError("missing R26 REQUIREMENTS");
        }
    }
    private static File database(boolean cards)throws Exception{
        File file=File.createTempFile("r35-owner-", ".db",
                InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.beginTransaction();
            try {
                RuntimeSchemaR26.ensure(db);
                StrategySchemaSU2.ensure(db);
                SchemaR27.ensure(db);
                if(cards)db.execSQL("INSERT OR REPLACE INTO r27_chart_cache VALUES('asset','r27_cards','[]',8)");
                db.execSQL("INSERT OR REPLACE INTO r27_chart_cache VALUES('other','legacy-preservation','{}',90)");
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        }
        return file;
    }
    private static Map<String,Object> ledger() {
        Map<String,Object> m=LegacyContinuityR27.preservation(
                InstrumentationRegistry.getInstrumentation().getTargetContext());
        assertTrue(m.toString(),LegacyContinuityR27.preservedCache(m));
        return m;
    }
    private static void pair(File f,Map<String,Object> b,Map<String,Object> m)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            db.beginTransaction();
            try {
                InstalledLedger35Test.save(db,"baseline-identity",b);
                InstalledLedger35Test.save(db,"legacy-preservation",m);
                db.setTransactionSuccessful();
            } finally {db.endTransaction();}
        }
    }
    private static void restored(JSONObject c,Map<String,Object> ledger,boolean cards)throws Exception{
        JSONObject m=c.getJSONObject("metricResults");
        assertEquals("OBSERVED",m.getJSONObject("1832Legacy").getString("status"));
        assertEquals(1832,m.getJSONObject("1832Legacy").getInt("value"));
        assertEquals(299,m.getJSONObject("299Cards").getInt("value"));
        assertEquals(ledger.get("byOriginalStatus"),JsonR27.parse(m.getJSONObject("statusCounts").getJSONObject("value").toString()));
        assertEquals("PARTIAL",c.getString("status"));
        assertEquals(cards?2:1,c.getLong("exportedRows"));
        assertEquals(c.getLong("expectedRows"),c.getLong("availableRows"));
        assertEquals(c.getLong("exportedRows"),c.getLong("availableRows"));
        JSONArray rows=c.getJSONArray("metrics");
        if(cards)assertEquals("r27_cards",rows.getJSONObject(0).getString("key"));
        JSONObject row=rows.getJSONObject(rows.length()-1);
        assertEquals("legacy-preservation",row.getString("key"));
        assertEquals("r29",row.getString("panel_id"));
        assertEquals(ledger,JsonR27.parse(row.getString("payload_json")));
        assertEquals("INSUFFICIENT",m.getJSONObject("newCards").getString("status"));
        assertTrue(m.getJSONObject("P001_P124").isNull("value"));
    }
    @Test public void bothReadersReopenTheOriginalPairWithOrWithoutOldCards()throws Exception{
        Map<String,Object> good=ledger();
        for(boolean cards:new boolean[]{true,false}){
            File f=database(cards);
            try{
                pair(f,baseline(),good);
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals(good,ReportR29.cached(db,"legacy-preservation"));
                    assertEquals("PARTIAL",ReportR29.probes(baseline(),ReportR29.cached(db,"legacy-preservation")).get("M02").status);
                }
                restored(reopen(f,source()),good,cards);
                restored(reopen(f,source()),good,cards);
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }

    private static void withheld(File f,JSONObject source)throws Exception{
        JSONObject c=reopen(f,source);
        assertEquals(c.optString("reason"),"INSUFFICIENT",c.getString("status"));
        assertEquals(1,c.getInt("exportedRows"));
        assertEquals("r27_cards",c.getJSONArray("metrics").getJSONObject(0).getString("key"));
        JSONObject m=c.getJSONObject("metricResults");
        for(String k:new String[]{"1832Legacy","299Cards","statusCounts","newCards","P001_P124"}){
            assertEquals(k,"INSUFFICIENT",m.getJSONObject(k).getString("status"));
            assertTrue(k,m.getJSONObject(k).isNull("value"));
        }
    }

    @Test public void missingSwappedAndUnverifiedInstallationsNeverBorrowCoverage()throws Exception{
        File f=database(true);
        try {
            var good=ledger();
            withheld(f,source());
            pair(f,baseline(),good);
            withheld(f,source().put("sourceCommit","unknown"));
            withheld(f,source().put("snapshotSha256",""));
            withheld(f,source().put("apkSha256",CERT));
            withheld(f,source().put("signingCertificateSha256",APK));
            JSONObject unverified=source();
            unverified.getJSONObject("verifiedInstallationR341").put("state","INSUFFICIENT");
            withheld(f,unverified);
            JSONObject wrong=source();
            wrong.getJSONObject("verifiedInstallationR341").put("installedVersionCode",BuildConfig.VERSION_CODE-1L);
            withheld(f,wrong);
            var stale=baseline();stale.put("sourceCommit","0000000000000000000000000000000000000000");
            pair(f,stale,good);
            withheld(f,source());
            pair(f,baseline(),good);
            restored(reopen(f,source()),good,true);
        } finally {SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void equalCountsDoNotHideCorruptLedgerOrMixedSamples()throws Exception{
        File f=database(true);
        try{
            Map<String,Object> good=ledger();
            for(String statement:new String[]{
                    "UPDATE r27_chart_cache SET updated_at=6 WHERE key='legacy-preservation' AND panel_id='r29'",
                    "UPDATE r27_chart_cache SET updated_at=0 WHERE panel_id='r29'",
                    "DELETE FROM r27_chart_cache WHERE panel_id='r29' AND key='baseline-identity'",
                    "DELETE FROM r27_chart_cache WHERE panel_id='r29' AND key='legacy-preservation'",
                    "UPDATE r27_chart_cache SET payload_json=zeroblob(32769) WHERE panel_id='r29'",
                    "UPDATE r27_chart_cache SET payload_json='{}' WHERE panel_id='r29'",
                    "UPDATE r27_chart_cache SET payload_json=payload_json || 'x' WHERE panel_id='r29'",
                    "UPDATE r27_chart_cache SET payload_json=replace(payload_json,'NOT_VERIFIED','VERIFIED') WHERE panel_id='r29'"}){
                pair(f,baseline(),good);
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){db.execSQL(statement);}
                withheld(f,source());
            }
            for(String k:new String[]{"assetSha256","regressionReceipts","status","fileCards","unknownPrivateField"}){
                var bad=new LinkedHashMap<>(good);
                bad.put(k,"untrusted");
                pair(f,baseline(),bad);
                withheld(f,source());
            }
            pair(f,baseline(),good);
            restored(reopen(f,source()),good,true);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void cancellationDoesNotRewriteOriginalPair()throws Exception{
        File f=database(true);
        try{
            var good=ledger();
            pair(f,baseline(),good);
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                CancellationSignal signal=new CancellationSignal();
                StringWriter sink=new StringWriter();
                assertThrows(android.os.OperationCanceledException.class,()->RuntimeReportR26.writeSnapshot(
                        db,source(),null,signal,s->{if(s.contains("历史要求保全"))signal.cancel();},sink));
                assertEquals("",sink.toString());
                assertEquals(good,ReportR29.cached(db,"legacy-preservation"));
            }
            restored(reopen(f,source()),good,true);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
