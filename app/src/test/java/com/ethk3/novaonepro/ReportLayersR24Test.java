package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.ReportAssessmentR33;
import java.io.IOException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ReportLayersR24Test {
    static final String H="0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static Map<String,Object> measurement(String id,String role){
        var definition=Map.of("id",id,"version","v1","minimumSample",250);
        Map<String,Object> evaluation=new TreeMap<>(definition);
        evaluation.put("role",role);evaluation.put("samples",300);evaluation.put("value",0.4);
        evaluation.put("status","PASS");evaluation.put("receiptHash",H);
        var row=new HashMap<String,Object>();
        row.put("metricId",id);row.put("sampleCount",300);row.put("value",0.4);
        row.put("denominator",300);row.put("sourceReceiptSha256",H);
        row.put("sourceReceiptKind","VERIFIED_ORIGINAL_MEASUREMENT");
        row.put("role",role);row.put("definitionVersion","v1");row.put("r31Definition",definition);
        row.put("status","PASS");row.put("r31Evaluation",evaluation);return row;
    }
    static boolean included(Map<String,Object> row,String group){
        var assessment=ReportAssessmentR33.evaluate(List.of(row),List.of());
        var view=(Map<?,?>)assessment.get(group);
        return ((List<?>)view.get("verifiedMetricIds")).contains(row.get("metricId"));
    }
    @Test @SuppressWarnings("unchecked") public void originalAndDenominatorMustAgreeAtBothLayers(){
        var row=measurement("Q01","NATURAL_FUTURE");
        assertTrue(included(row,"naturalQuality"));
        for(Object x:new Object[]{null,0,-1,Double.NaN,Double.POSITIVE_INFINITY,"300",false}){
            row.put("denominator",x);assertFalse(included(row,"naturalQuality"));
        }
        row.put("denominator",300);row.remove("sourceReceiptKind");
        assertFalse(included(row,"naturalQuality"));
        row.put("sourceReceiptKind","SNAPSHOT_PROJECTION_ONLY");assertFalse(included(row,"naturalQuality"));
        row.put("sourceReceiptKind","VERIFIED_ORIGINAL_MEASUREMENT");
        ((Map<String,Object>)row.get("r31Evaluation")).put("role","SYNTHETIC");
        assertFalse(included(row,"naturalQuality"));
        var control=measurement("Q08","SYNTHETIC");
        assertTrue(included(control,"syntheticValidation"));
        assertFalse(included(control,"naturalQuality"));
    }
    @Test public void onlyCommittedObjectsWithValuesMayClaimAPass()throws IOException{
        var life=new LinkedHashMap<String,Object>(Map.of("id","R01","kind","RESEARCH_CHART","ran","COMMITTED",
                "produced","VALUES","consumed","YES","effective","YES","status","PASS"));
        var original=Map.of("id","R01","objectId","R01","objectKind","RESEARCH_CHART","lifecycleR31",life);
        var data=Map.of("objects",List.of(original),"total",1,"expected",1,"shown",1,"omitted",0);
        assertEquals(1,ReportLayersR24.group(data,"RESEARCH_CHART",Map.of()).get("consumed"));
        for(String k:List.of("id","ran","produced","effective")){
            Object old=life.put(k,"UNKNOWN");
            assertThrows(IOException.class,()->ReportLayersR24.group(data,"RESEARCH_CHART",Map.of()));
            life.put(k,old);
        }
        var duplicate=Map.of("objects",List.of(original,original),"total",2,"expected",2,"shown",2,"omitted",0);
        assertThrows(IOException.class,()->ReportLayersR24.group(duplicate,"RESEARCH_CHART",Map.of()));
    }
    @Test public void foreignPagesAndCancelledCompletionAreRejected()throws IOException{
        Map<String,Object> old=Map.of("id","T01","status","EMPTY_NO_ROWS","readSourceVersion",2,"returnedRows",0);
        var view=new LinkedHashMap<>(old);
        view.put("objectKind","LOGICAL_TABLE");
        var table=Map.of("objects",List.of(view),"total",1,"expected",1,"shown",1,"omitted",0);
        assertEquals(0,ReportLayersR24.group(table,"LOGICAL_TABLE",Map.of("T01",old)).get("nonemptyPages"));
        view.put("readSourceVersion",3);
        assertThrows(IOException.class,()->ReportLayersR24.group(table,"LOGICAL_TABLE",Map.of("T01",old)));
        var check=Map.of("execution_state","CANCELLED","domain_outcome","FAIL","health","FAIL","completes_contract",true);
        assertThrows(IOException.class,()->ReportLayersR24.checks(Map.of("RSEC-001",check)));
    }
    @Test public void newJobCannotBorrowAnEarlierSettlement()throws IOException{
        var w=Map.of("sourceCommit","a","factsReadAt",30L,"reportJobId","j","sourceManifest",Map.of("snapshotSha256","s"));
        var r=new HashMap<String,Object>();
        r.put("format","R24_SOURCE_JOURNEY_1");r.put("stage","SNAPSHOT_READ");
        r.put("jobId","j");r.put("sourceCommit","a");r.put("factsReadAt",30L);
        r.put("snapshotSha256","s");r.put("canGrant",false);r.put("canClaimFuture",false);
        r.put(ReportJourneyR24.CURRENT,Map.of("stage","NO_CLEAN_BASE"));
        r.put(ReportJourneyR24.LAST,Map.of("stage","NO_REQUEST"));
        r.put(ReportJourneyR24.PAID,Map.of("stage","NO_EXACT_RESULT"));
        var sources=Map.of(ReportJourneyR24.KEY,r);
        assertEquals("SNAPSHOT_READ",ReportLayersR24.journey(sources,w).get("stage"));
        for(String k:List.of("jobId","sourceCommit","factsReadAt","snapshotSha256","canGrant","canClaimFuture")){
            Object old=r.put(k,"foreign");
            assertThrows(IOException.class,()->ReportLayersR24.journey(sources,w));
            r.put(k,old);
        }
    }
    @Test public void rolesMustShowGapsOrTheirOwnMeasuredResults()throws Exception{
        var stale=new HashMap<String,Object>();
        stale.put("stage","STALE_BASE");stale.put("target","202701010002");
        stale.put("base","202612311440");stale.put("missing",1L);
        ReportLayersR24.scope(ReportJourneyR24.CURRENT,stale,"STALE_BASE");
        assertThrows(IOException.class,()->ReportLayersR24.scope(ReportJourneyR24.PAID,stale,"STALE_BASE"));
        stale.put("missing",2L);
        assertThrows(IOException.class,()->ReportLayersR24.scope(ReportJourneyR24.CURRENT,stale,"STALE_BASE"));
        var row=new HashMap<String,Object>();
        row.put("target","202701010001");row.put("stage","MISSING_REQUEST");
        ReportLayersR24.scope(ReportJourneyR24.LAST,row,"MISSING_REQUEST");
        row.put("result",H);
        assertThrows(IOException.class,()->ReportLayersR24.scope(ReportJourneyR24.LAST,row,"MISSING_REQUEST"));
        row.put("base","202612311440");row.put("requestAt",1L);row.put("requestToken",H);
        row.put("proof",H);row.put("certificate",H);row.put("version",H);row.put("serviceBound",true);
        row.put("frozenAt",2L);row.put("committedAt",3L);row.put("settledAt",4L);
        row.put("hit",0);row.put("net",-1);row.put("learning",Map.of("state","UPDATE_PENDING"));
        String stage="SETTLED_FEEDBACK_INCOMPLETE";
        row.put("stage",stage);
        ReportLayersR24.scope(ReportJourneyR24.PAID,row,stage);
        for(String k:List.of("version","certificate","proof","result","requestToken","requestAt","serviceBound","hit","net")){
            Object was=row.remove(k);
            assertThrows(k,IOException.class,()->ReportLayersR24.scope(ReportJourneyR24.PAID,row,stage));
            row.put(k,was);
        }
        row.put("committedAt",5L);
        assertThrows(IOException.class,()->ReportLayersR24.scope(ReportJourneyR24.PAID,row,stage));
        row.put("committedAt",3L);
        row.put("learning",Map.of("state","UPDATED_AND_USED"));
        assertThrows(IOException.class,()->ReportLayersR24.scope(ReportJourneyR24.PAID,row,stage));
    }
}
