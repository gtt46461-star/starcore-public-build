package com.ethk3.novaonepro;

import java.io.File;
import java.io.IOException;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static com.ethk3.novaonepro.VersionDelivery35Test.*;
import static org.junit.Assert.*;

public final class DeliveryCounts35Test {
    @Rule public final TemporaryFolder home=new TemporaryFolder();

    @Test public void publicationRejectsNarrowedOrSubstitutedCounters()throws Exception {
        JSONObject good=envelope(home.newFolder(JOB));
        for(Object bad:new Object[]{95L+(1L<<32),"95",95.25,95.0}){
            JSONObject receipt=new JSONObject(good.toString());
            receipt.getJSONObject("coverageR24").put("executed",bad);
            JSONObject index=deliveryIdentity(receipt);
            assertThrows(IOException.class,()->VersionReportR35.publish(index,receipt,JOB,()->true));
            assertFalse(index.has(VersionReportR35.KEY));
        }
        for(String key:new String[]{"EXECUTED","READ_ERROR","CANCELLED"}){
            JSONObject receipt=new JSONObject(good.toString());
            JSONObject counts=receipt.getJSONObject("checkAssessmentR342").getJSONObject("execution");
            counts.put(key,counts.optInt(key,0)+(1L<<32));
            assertThrows(IOException.class,()->VersionReportR35.publish(deliveryIdentity(receipt),receipt,JOB,()->true));
        }
    }
    @Test public void reopenedIndexRejectsCoverageAndHitFabrication()throws Exception{
        File job=home.newFolder(JOB);
        JSONObject receipt=envelope(job),index=deliveryIdentity(receipt);
        VersionReportR35.publish(index,receipt,JOB,()->true);
        JSONObject saved=new JSONObject(index.toString());
        String text=VersionReportR35.render(saved,true);
        assertTrue(text.contains("95 / 96"));
        assertTrue(VersionReportR35.render(saved,false).contains("原版 414"));
        for(String key:new String[]{"registered","executed","readErrors","cancelled"}){
            JSONObject damaged=new JSONObject(saved.toString());
            JSONObject coverage=damaged.getJSONObject(VersionReportR35.KEY).getJSONObject("coverage");
            coverage.put(key,coverage.getLong(key)+1);
            assertThrows(IOException.class,()->VersionReportR35.render(damaged,true));
        }
        for(String key:new String[]{"hitUpper","hitLower","pending","paid","submitted","durable","calendar","gaps"}){
            JSONObject damaged=new JSONObject(saved.toString());
            JSONObject m=damaged.getJSONObject(VersionReportR35.KEY).getJSONObject("calendar")
                    .getJSONObject("summary").getJSONObject("rev35");
            m.put(key,m.getLong(key)+(1L<<32));
            assertThrows(IOException.class,()->VersionReportR35.render(damaged,true));
        }
    }
    @Test public void impossiblePendingHitAndStageBoundsAreRejected()throws Exception{
        JSONObject receipt=envelope(home.newFolder(JOB)),index=deliveryIdentity(receipt);
        VersionReportR35.publish(index,receipt,JOB,()->true);
        for(String key:new String[]{"hitUpper","hitLower","paid","pending","submitted","durable","invalid"}){
            JSONObject damaged=new JSONObject(index.toString());
            JSONObject m=damaged.getJSONObject(VersionReportR35.KEY).getJSONObject("calendar")
                    .getJSONObject("summary").getJSONObject("rev35");
            m.put(key,"invalid".equals(key)?-1:"durable".equals(key)?m.getInt("calendar")+1:m.getInt(key)+1);
            assertThrows(key,IOException.class,()->VersionReportR35.render(damaged,true));
        }
    }
}
