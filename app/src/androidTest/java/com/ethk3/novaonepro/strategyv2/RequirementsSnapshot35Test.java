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

    private static byte[] rawAsset(String path)throws Exception{
        var app=InstrumentationRegistry.getInstrumentation().getTargetContext();
        try(var input=app.getAssets().open(path);var bytes=new java.io.ByteArrayOutputStream()){
            byte[] buffer=new byte[8192];int n;
            while((n=input.read(buffer))!=-1)bytes.write(buffer,0,n);
            return bytes.toByteArray();
        }
    }

    @Test public void originalTraceAndUnifiedCardsShareTheFrozenInstallation()throws Exception{
        var app=InstrumentationRegistry.getInstrumentation().getTargetContext();
        var capture=com.ethk3.novaonepro.ReportAttachmentClosureCP12.class.getDeclaredMethod(
                "captureRequirementsR35",android.content.Context.class,java.io.Writer.class,
                com.ethk3.novaonepro.ReportNativeCP4.Control.class,JSONObject.class,JSONObject.class);
        capture.setAccessible(true);
        var descriptors=new StringWriter();
        var metadata=source();var assets=new JSONObject();metadata.put("assets",assets);
        com.ethk3.novaonepro.ReportNativeCP4.Control allow=()->true;
        capture.invoke(null,app,descriptors,allow,assets,metadata);
        assertEquals(descriptors.toString(),2,assets.length());
        String[] lines=descriptors.toString().split("\n");
        assertEquals(2,lines.length);
        for(String line:lines){
            var d=new JSONObject(line);
            assertEquals("ASSET",d.getString("sourceKind"));
            String path=d.getString("source");
            byte[] original=rawAsset(path);
            assertEquals(StatsR27.sha256(original),d.getString("sha256"));
            assertEquals(original.length,d.getInt("bytes"));
            assertEquals(assets.getJSONObject(path).getString("member"),d.getString("name"));
        }
        byte[] trace=rawAsset(RequirementRegistryR35.TRACE),cards=rawAsset(RequirementRegistryR35.CARDS);
        assertEquals(RequirementRegistryR35.measure(trace,cards),metadata.getString(RequirementRegistryR35.KEY));
        trace[41]^=1;
        assertThrows(IllegalArgumentException.class,()->RequirementRegistryR35.measure(trace,cards));
        trace[41]^=1;cards[cards.length/2]^=1;
        assertThrows(IllegalArgumentException.class,()->RequirementRegistryR35.measure(trace,cards));
        com.ethk3.novaonepro.ReportNativeCP4.Control stop=()->false;
        var refused=new StringWriter();
        var cancelled=assertThrows(java.lang.reflect.InvocationTargetException.class,
                ()->capture.invoke(null,app,refused,stop,new JSONObject(),new JSONObject()));
        assertTrue(cancelled.getCause() instanceof java.io.IOException);
        assertEquals("",refused.toString());

        File file=database(true);Map<String,Object> original=ledger();
        pair(file,baseline(),original);
        for(int cycle=0;cycle<2;cycle++){
            var chapter=reopen(file,new JSONObject(metadata.toString()));
            assertEquals("PARTIAL",chapter.getString("status"));
            var results=chapter.getJSONObject("metricResults");
            assertEquals("OBSERVED",results.getJSONObject("P001_P124").getString("status"));
            assertEquals(124,results.getJSONObject("P001_P124").getInt("value"));
            assertEquals("OBSERVED",results.getJSONObject("newCards").getString("status"));
            var counts=results.getJSONObject("newCards").getJSONObject("value");
            assertEquals(128,counts.getInt("unified"));assertEquals(80,counts.getInt("afterR24"));
            assertEquals(48,counts.getInt("R24"));assertEquals(16,counts.getInt("R26"));
            assertEquals(32,counts.getInt("A"));assertEquals(32,counts.getInt("B"));
            assertEquals(1832,results.getJSONObject("1832Legacy").getInt("value"));
            assertEquals(299,results.getJSONObject("299Cards").getInt("value"));
        }
        for(String change:new String[]{"absent","digest","member","decimal","summary","unknown","changed"}){
            var copy=new JSONObject(metadata.toString());
            var references=copy.getJSONObject("assets");
            var row=references.getJSONObject(RequirementRegistryR35.CARDS);
            switch(change){
                case "absent":references.remove(RequirementRegistryR35.TRACE);break;
                case "digest":row.put("sha256",StatsR27.sha256("other"));break;
                case "member":row.put("member","other.json");break;
                case "decimal":row.put("bytes",(double)RequirementRegistryR35.CARDS_BYTES);break;
                case "summary":copy.remove(RequirementRegistryR35.KEY);break;
                case "unknown":copy.put(RequirementRegistryR35.KEY,new JSONObject());break;
                case "changed":copy.put(RequirementRegistryR35.KEY,metadata.getString(RequirementRegistryR35.KEY)
                        .replace("ORIGINALS_ONLY_NOT_REVERIFIED","VERIFIED"));break;
                default:fail(change);
            }
            restored(reopen(file,copy),original,true);
        }
        var different=new JSONObject(metadata.toString());
        different.put("apkSha256",StatsR27.sha256("other install"));
        withheld(file,different);
        System.out.println("R35_ORIGINAL_REPORT trace=124 links=32 unified=128 newAfterR24=80 retained=1832 reopen=2 mutations=7");
    }
}
