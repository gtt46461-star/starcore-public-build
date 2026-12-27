package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.*;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.Fixture;
import static com.ethk3.novaonepro.VersionDelivery35Test.*;

public final class ShadowDelivery35Test {
    @Rule public final TemporaryFolder home=new TemporaryFolder();

    @Test public void independentFilesReopenedMergedAndDeliveredWithoutChangingEitherSource()throws Exception{
        File job=home.newFolder(JOB).getCanonicalFile(),primary=new File(job,"main.db");
        try(var f=new Fixture(48,primary)){
            ShadowReport35Test.five(f);
            f.stop();f.main.close();
            String hash=ReportArchiveCP4.hash(primary),side=ReportArchiveCP4.hash(f.f);
            JSONObject one,two;
            try(var db=SQLiteDatabase.openDatabase(primary.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                one=VersionWindowR35.capture(db,VersionWindow35Test.scope(db,hash),()->true);
                two=ShadowReportR35.observe(f.f,db,f.owner,hash,f.clock.get(),()->true);
            }
            JSONObject receipt=envelope(job,hash,one);
            var plan=new StringWriter();
            ReportAttachmentClosureCP12.attachResearchR35(job,receipt,plan,two,hash,f.owner,()->true);
            JSONObject entry=new JSONObject(plan.toString()),ref=receipt.getJSONObject(ShadowReportR35.KEY);
            assertEquals("SHADOW_OBSERVATION",entry.getString("sourceKind"));
            assertEquals(ref.getString("sha256"),entry.getString("sha256"));
            var summary=ShadowReportR35.reopen(job,ref,hash,f.owner,()->true);
            assertEquals(5,summary.getInt("paired"));
            assertEquals(40,summary.getInt("verifiedArms"));
            var index=deliveryIdentity(receipt);
            assertTrue(VersionReportR35.research(index).contains("未附"));
            VersionReportR35.publish(index,receipt,JOB,()->true);
            String text=VersionReportR35.research(new JSONObject(index.toString()));
            assertTrue(text,text.contains("八路复核 5 期，共 40 条"));
            assertTrue(text,text.contains("待回执 1"));
            assertTrue(text,text.contains("第 0 代，谱系深度 1，选择样本 0"));
            for(String field:new String[]{"tickets","verifiedArms","matched","hitUpper","comparedEarly","learned","early"}){
                JSONObject changed=new JSONObject(index.toString());
                JSONObject totals=changed.getJSONObject(VersionReportR35.KEY).getJSONObject(ShadowReportR35.KEY).getJSONObject("summary");
                totals.put(field,totals.getInt(field)+1);
                assertThrows(field,IOException.class,()->VersionReportR35.research(changed));
            }
            for(String field:new String[]{"common","rescued","netExcessPerPeriod"}){
                JSONObject changed=new JSONObject(index.toString());
                JSONObject pair=changed.getJSONObject(VersionReportR35.KEY).getJSONObject(ShadowReportR35.KEY).getJSONObject("summary")
                        .getJSONArray("generations").getJSONObject(0).getJSONObject("naive");
                pair.put(field,pair.getDouble(field)+1);
                assertThrows(field,IOException.class,()->VersionReportR35.research(changed));
            }
            System.out.println("R35_DUAL_LEDGER attachment="+entry.getLong("bytes")+" view="+
                    index.getJSONObject(VersionReportR35.KEY).toString().length()+" ui="+text.length());
            assertEquals(hash,ReportArchiveCP4.hash(primary));assertEquals(side,ReportArchiveCP4.hash(f.f));
            assertThrows(InterruptedIOException.class,()->ShadowReportR35.reopen(job,ref,hash,f.owner,()->false));
            assertThrows(IOException.class,()->ShadowReportR35.reopen(job,ref,side,f.owner,()->true));
            var sources=new ArrayList<Map<?,?>>();
            ReportSourceStateR341.calendarsR35(sources,(Map<?,?>)JsonR27.parse(receipt.toString()));
            assertEquals(3,sources.size());assertEquals("SOURCE_OK",sources.get(2).get("state"));
            File member=new File(job,entry.getString("path"));
            try(RandomAccessFile body=new RandomAccessFile(member,"rw")){
                int b=body.read();body.seek(0);body.write(b^1);
            }
            assertThrows(IOException.class,()->ShadowReportR35.reopen(job,ref,hash,f.owner,()->true));
        }
    }
    @Test public void oldEmptyUnobservableAndCorruptHaveDistinctSourceStates()throws Exception{
        List<Map<?,?>> sources=new ArrayList<>();
        ReportSourceStateR341.calendarsR35(sources,Map.of());
        assertTrue(sources.isEmpty());
        for(String state:new String[]{"EMPTY_LEDGER","NO_LEDGER","CHANGED_DURING_READ","LEDGER_OR_SCOPE_UNVERIFIED"}){
            var summary=Map.of("summary",Map.of("state",state));
            ReportSourceStateR341.calendarsR35(sources,Map.of(ShadowReportR35.KEY,summary));
        }
        assertEquals(4,sources.size());
        var result=ReportSourceStateR341.merge(sources);
        assertEquals(1,result.get("empty"));assertEquals(3,result.get("unavailable"));
    }
}
