package com.ethk3.novaonepro;

import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.TrialPipeline35Test.*;

/** Synthetic progression through an actual 192-period structural boundary.
 * The window is fixed here before any outcomes. No authority or qualification. */
public final class ShadowGeneration35Host {
    @Test public void fullCalendarAndImmutableParentComparison()throws Exception{
        try(var f=new Fixture(48)){
            first(f);String issue=TARGET;
            for(int n=1;n<=225;n++){
                long t=n*60000L;
                draw(f,issue,n,true);
                for(long lag:new long[]{250,251,4000,6000,7000})f.run(t+lag);
                issue=next(issue);
                if(n%48==0)System.out.println("SYNTHETIC_CALENDAR_DRAW "+n+" "+f.f.length());
            }
            f.stop();
            String prior=ReportArchiveCP4.hash(f.f);
            long started=System.nanoTime();
            var b=ShadowReport35Test.capture(f);
            var totals=b.getJSONObject("summary");
            int bytes=b.toString().getBytes(StandardCharsets.UTF_8).length;
            System.out.println("SYNTHETIC_CALENDAR_REOPEN elapsedMs="+(System.nanoTime()-started)/1_000_000L
                    +" bytes="+bytes+" totals="+totals);
            assertTrue(bytes<=1048576);
            assertEquals(120,totals.getInt("calendar"));
            // The owner schedules the next target after the 4s early cut.
            // At t+7000 the last target has not even reached that cut yet.
            assertEquals(issue,totals.getString("lastInput"));
            assertEquals(next(issue),totals.getString("last"));
            assertEquals(119,totals.getInt("confirmed"));
            var last=ShadowReport35Test.row(b,next(issue));
            assertTrue(last.getJSONObject("acks").has("PLAN"));
            assertFalse(last.has("confirmed"));
            assertFalse(last.has("receipt"));
            assertEquals(118,totals.getInt("paired"));assertEquals(1,totals.getInt("pendingReceipts"));
            assertEquals(0,totals.getInt("rowErrors"));
            var groups=totals.getJSONArray("generations");assertEquals(2,groups.length());
            assertEquals(0,groups.getJSONObject(0).getInt("generation"));
            var study=groups.getJSONObject(1);
            assertEquals(1,study.getInt("generation"));
            assertTrue(study.getInt("support")>=96);assertEquals(33,study.getInt("calendar"));
            assertEquals(2,study.getInt("lineageDepth"));
            int wins=0,losses=0,observed=0;
            for(int n=0;n<120;n++){
                var row=b.getJSONArray("rows").getJSONObject(n);
                if(row.optInt("generation",-1)!=1||!row.has("parentHit"))continue;
                observed++;
                int child=row.getInt("childHit"),parent=row.getInt("parentHit");
                if(child==1&&parent==0)wins++;if(child==0&&parent==1)losses++;
            }
            assertEquals(33,observed);
            var pair=study.getJSONObject("parent");
            assertEquals(wins,pair.getInt("rescued"));
            assertEquals(losses,pair.getInt("lost"));
            assertEquals(wins-losses,pair.getInt("netCommon"));
            assertEquals(prior,ReportArchiveCP4.hash(f.f));
        }
    }
}
