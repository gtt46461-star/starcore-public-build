package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.RuntimeReportR26;
import java.io.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class LegacyReportBinding35AndroidTest {
    private static void render(File file,String body)throws IOException{
        try(Writer out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file),
                java.nio.charset.StandardCharsets.UTF_8),16384)){
            out.write(body);
        }
    }

    private static JSONObject chapter(JSONObject document,String id)throws Exception{
        JSONArray chapters=document.getJSONArray("sections");
        for(int i=0;i<chapters.length();i++){
            JSONObject value=chapters.getJSONObject(i);
            if(id.equals(value.getString("sectionId")))return value;
        }
        throw new AssertionError(id);
    }

    @Test public void renderedLegacyDocumentMustBelongToThePinnedSource()throws Exception{
        File dir=ReportCustody35Test.home();
        try{
            File database=new File(dir,"legacy.db");
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(database,null)){
                db.execSQL("CREATE TABLE prior_rows(id INTEGER PRIMARY KEY)");
                db.execSQL("INSERT INTO prior_rows VALUES(31)");
            }
            String snapshot=ReportArchiveCP4.hash(database);
            Map<String,Object> source=new HashMap<>();
            source.put("snapshotSha256",snapshot);
            source.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);
            source.put("sourceTreeSha256",V51ChecksumEngine.sha256("fixture-tree"));
            source.put("apkSha256",V51ChecksumEngine.sha256("fixture-apk"));
            source.put("generatedRuleSha256",V51ChecksumEngine.sha256("fixture-rules"));
            File legacy=new File(dir,LegacyReportBindingR35.MEMBER);
            for(boolean withCertificate:new boolean[]{false,true}){
                if(withCertificate)source.put("signingCertificateSha256",V51ChecksumEngine.sha256("fixture-cert"));
                StringWriter writer=new StringWriter();
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(database.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    RuntimeReportR26.writeSnapshot(db,new JSONObject(source),null,new CancellationSignal(),step->{},writer);
                }
                String raw=writer.toString();
                render(legacy,raw);
                String sha=ReportArchiveCP4.hash(legacy);
                assertEquals(sha,LegacyReportBindingR35.read(dir,snapshot,source,()->true));
                assertThrows(InterruptedIOException.class,()->LegacyReportBindingR35.read(dir,snapshot,source,()->false));
                assertEquals(sha,ReportArchiveCP4.hash(legacy));
                for(String key:new String[]{"snapshot","section","repeat","version","app","cert","metric","registry","time","duplicate"}){
                    JSONObject doc=new JSONObject(raw);
                    JSONObject build=chapter(doc,"BUILD_IDENTITY").getJSONObject("metricResults");
                    switch(key){
                        case "snapshot":doc.put("snapshotHash","another");break;
                        case "section":chapter(doc,"SOURCE").put("sourceSnapshotId","another");break;
                        case "repeat":chapter(doc,"MERGE").put("sectionId","SOURCE");break;
                        case "version":build.getJSONObject("versionCode").put("value",BuildConfig.VERSION_CODE-1);break;
                        case "app":build.getJSONObject("applicationId").put("value",BuildConfig.APPLICATION_ID+".other");break;
                        case "cert":build.getJSONObject("signature").put("status","OBSERVED")
                                .put("value",V51ChecksumEngine.sha256("other-certificate"));break;
                        case "metric":chapter(doc,"SOURCE").getJSONObject("metricResults").remove("filesIndexed");break;
                        case "registry":doc.put("metricRegistrySha256",V51ChecksumEngine.sha256("different"));break;
                        case "time":chapter(doc,"IDENTITY").getJSONObject("metricResults")
                                .getJSONObject("exportedAt").put("value",0);break;
                    }
                    String bytes="duplicate".equals(key)?"{\"schema\":\"R26_REPORT_2\","+raw.substring(1):doc.toString();
                    render(legacy,bytes);
                    IOException refusal=assertThrows(key,IOException.class,()->LegacyReportBindingR35.read(
                            dir,snapshot,source,()->true));
                    assertTrue(key+":"+refusal,refusal.getMessage().startsWith("REPORT_SEMANTIC_R26_"));
                }
                render(legacy,raw);
                assertEquals(sha,LegacyReportBindingR35.read(dir,snapshot,source,()->true));
                assertEquals(snapshot,ReportArchiveCP4.hash(database));
                System.out.println("R35_LEGACY_BINDING snapshot="+snapshot+" certificate="+withCertificate
                        +" sha256="+sha+" rejected=10");
            }
        }finally{ReportBudgetSU2.deleteTree(dir);}
    }
}
