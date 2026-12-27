package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.TrialPipeline35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

public final class ShadowReport35Test {
    private static final String HASH=V51ChecksumEngine.sha256("fixture read only snapshot");
    static JSONObject capture(Fixture f)throws Exception{
        return ShadowReportR35.observe(f.f,f.main,f.owner,HASH,f.clock.get(),()->true);
    }
    static JSONObject row(JSONObject body,String issue)throws Exception{
        var rows=body.getJSONArray("rows");
        for(int i=0;i<rows.length();i++)if(issue.equals(rows.getJSONObject(i).getString("issue")))return rows.getJSONObject(i);
        throw new AssertionError("Missing "+issue);
    }
    static void five(Fixture f){
        first(f);String issue=TARGET;
        for(int i=1;i<=5;i++){
            long t=i*60000L;draw(f,issue,i,true);
            for(long lag:new long[]{250,251,4000,6000,7000})f.run(t+lag);
            issue=next(issue);
        }
    }
    @Test public void fivePaidOnePendingAcrossTwoReopens()throws Exception{
        try(var f=new Fixture(48)){
            five(f);f.stop();
            String original=ReportArchiveCP4.hash(f.f);
            for(int i=0;i<2;i++){
                var body=capture(f);
                var totals=ShadowReportR35.verify(body,HASH,f.owner);
                assertEquals("OBSERVED",totals.getString("state"));
                assertFalse(body.getBoolean("canGrant"));
                assertEquals(5,totals.getInt("learned"));
                assertEquals(5,totals.getInt("matched"));
                assertEquals(5,totals.getInt("paired"));
                assertEquals(40,totals.getInt("verifiedArms"));
                assertEquals(1,totals.getInt("pendingReceipts"));
                assertEquals(1,totals.getInt("trialOutstanding"));
                var target=row(body,TARGET);
                assertTrue(target.getBoolean("early"));
                assertEquals(48,target.getInt("depth"));
                assertTrue(target.has("risk"));
                assertEquals(0,target.getInt("generation"));
                assertEquals(1,target.getInt("lineageDepth"));
                assertEquals("INITIAL",target.getString("selection"));
                assertEquals(0,target.getInt("support"));
                assertTrue(target.getBoolean("linked"));
                assertEquals(8,target.getJSONArray("arms").length());
                assertFalse(target.has("parentHit"));
                assertThrows(IOException.class,()->ShadowReportR35.verify(body,HASH,"foreign"));
                totals=body.getJSONObject("summary");
                totals.put("learned",6);
                assertThrows(IOException.class,()->ShadowReportR35.verify(body,HASH,f.owner));
            }
            assertEquals(original,ReportArchiveCP4.hash(f.f));
        }
    }
    @Test public void mismatchedPrimaryReceiptNeverEarnsResearchCredit()throws Exception{
        try(var f=new Fixture(48)){
            first(f);
            draw(f,TARGET,1,true);
            for(int t:new int[]{60250,60251,64000,66000,67000})f.run(t);
            f.stop();
            var before=capture(f).getJSONObject("summary");
            assertEquals(1,before.getInt("paired"));
            f.main.execSQL("UPDATE "+SettlementReceipt35Test.TASK+" SET settlement_hash=? WHERE target_issue=?",
                    new Object[]{V51ChecksumEngine.sha256("changed"),TARGET});
            var after=capture(f);
            var totals=after.getJSONObject("summary");
            assertEquals(1,totals.getInt("unknownLabels"));
            assertEquals(0,totals.getInt("matched"));
            assertEquals(0,totals.getInt("paired"));
            assertFalse(row(after,TARGET).has("hit"));
            assertEquals(0,totals.getInt("learned"));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_learn"));
            assertEquals("0",f.sql("SELECT count(*) FROM s35_conflict"));
        }
    }
    @Test public void insufficientAndInterruptedReadsNeverBecomeScoreZeroOrDurableLearning()throws Exception{
        try(var f=new Fixture(13)){
            f.insert();f.run(3999);f.run(4000);f.stop();
            var body=capture(f);var t=row(body,TARGET);
            assertEquals(13,t.getInt("depth"));
            assertFalse(t.has("risk"));
            assertEquals(0,body.getJSONObject("summary").getInt("learned"));
            assertEquals(1,body.getJSONObject("summary").getInt("shortHistory"));
            var checks=new AtomicInteger();
            assertThrows(InterruptedIOException.class,()->ShadowReportR35.observe(f.f,f.main,f.owner,HASH,
                    f.clock.get(),()->checks.incrementAndGet()<3));
            File missing=new File(f.f.getParentFile(),f.f.getName()+".missing");
            assertEquals("NO_LEDGER",ShadowReportR35.observe(missing,f.main,f.owner,HASH,f.clock.get(),()->true)
                    .getJSONObject("summary").getString("state"));
            assertFalse(missing.exists());
        }
    }
}
