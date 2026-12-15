package com.ethk3.novaonepro;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormalCalendarR24.*;

public class FormalCalendarR24Test {
    static Map<String,Object> sample(int horizon){
        Totals t=new Totals();t.choices=340;t.nominated=335;
        for(long id=1;id<=300;id++){
            var row=new HashMap<String,Object>();row.put("tradeId",id);row.put("state","BET_AWAITING_SETTLEMENT");
            if(id<=200){row.put("state","SETTLED_EXACT");row.put("hit",id%2);row.put("pnl",id%2==1?6.9:-3.0);}
            assertTrue(t.accept(row));
        }
        var r=t.finish(horizon);
        r.put("first","202611271440");r.put("through",TargetIssueResolver.fromSequenceOrdinalSU1(
                TargetIssueResolver.sequenceOrdinalSU1("202611271440")+horizon-1));
        r.put("origin",StatsR27.sha256("CONTROLLED_ORIGIN"));r.put("originalsSha256",StatsR27.sha256("CONTROLLED_LEDGER"));
        r.put("sourceAtStart",BuildConfig.SOURCE_COMMIT_R26);
        r.put("population","R932_FIRST_DEPLOYMENT_THROUGH_ALL_DUE_ORDINALS");
        r.put("evidenceSha256",StatsR27.sha256(JsonR27.write(r)));return r;
    }
    static Map<String,Object> consume(Map<String,Object> r){
        var data=new LinkedHashMap<String,Object>();data.put(KEY,r);
        var in=new ReportR27.R30Input(Collections.emptyMap(),Collections.emptyMap(),data,Collections.emptyList());
        for(var row:in.metricResults)if("Q02".equals(row.get("metricId")))return row;
        throw new AssertionError("Q02");
    }
    @Test public void separateMinimumAndTargetAreReadBackFromTheSameReceipt(){
        for(int n:new int[]{1000,1001,2000,2001}){
            var issue=sample(n);var metric=consume(issue);
            assertEquals(n<=2000?"PASS":"FAIL",metric.get("qualityDecision"));
            assertEquals(n==1000,metric.get("targetMet"));
            assertEquals(300L,metric.get("numerator"));assertEquals((long)n,metric.get("denominator"));
            assertEquals(300d/n,(double)metric.get("value"),0);
            assertEquals(.50,(double)issue.get("settledHitRate"),0);
            assertEquals(390d,(double)issue.get("netPnl"),1e-7);
            assertEquals("FORMAL_DEPLOYMENT_ONLY",metric.get("role"));
        }
    }
    @Test public void newDigestCannotRedefineScopeOrThresholdOrNominations(){
        for(String name:Arrays.asList("population","origin","sourceAtStart","originalsSha256","observationFloor","target",
                "notNominated","nominatedWithoutAction","coverageOnNominations","netPnl")){
            var r=sample(2001);r.remove("evidenceSha256");
            r.put(name,r.get(name) instanceof String?"bad":0L);
            r.put("evidenceSha256",StatsR27.sha256(JsonR27.write(r)));
            assertFalse(name,consistent(r));assertEquals(name,"DATA_CONFLICT",consume(r).get("status"));
        }
    }
    @Test public void editingCountsEvenWithARecomputedDigestCannotInventEligibility(){
        var r=sample(2001);r.put("periods",2000L);
        assertEquals("DATA_CONFLICT",consume(r).get("status"));
        r.remove("evidenceSha256");r.put("evidenceSha256",StatsR27.sha256(JsonR27.write(r)));
        assertEquals("DATA_CONFLICT",consume(r).get("status"));
        var absent=consume(missing("NOT_DEPLOYED"));
        assertEquals("NOT_DEPLOYED",absent.get("status"));assertNull(absent.get("value"));
        assertNull(consume(missing("ARCHIVE_PREFIX_REQUIRED")).get("denominator"));
    }
}
