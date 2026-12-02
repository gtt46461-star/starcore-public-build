package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public final class R344B04RealtimeContractTest {
    private static final String INDEX="r342_timestamped_events";
    private final RuntimeObservationScopeR341 scope=new RuntimeObservationScopeR341(
            "a".repeat(64),"b".repeat(40),"epoch-one","boot-one","unit-db",2000000,700000,null);

    private Map<String,Object> event(){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("release",scope.releaseId);row.put("sourceCommit",scope.sourceCommit);
        row.put("processEpoch",scope.processEpoch);row.put("bootId",scope.bootId);row.put("pid",71);
        row.put("elapsedMs",699999L);row.put("wallMs",1999999L);row.put("kind","java.lang.IllegalStateException");
        row.put("stage","REPORT_READ");row.put("stackPrefixSha256","c".repeat(64));
        return row;
    }

    @Test public void reopenedCrashWindowKeepsOnlySameProcessAndTime(){
        List<Object> rows=new ArrayList<>();rows.add(event());
        for(String field:List.of("release","sourceCommit","bootId","processEpoch","pid")){
            Map<String,Object> row=event();row.put(field,field.equals("pid")?72:"old");rows.add(row);
        }
        Map<String,Object> outside=event();outside.put("elapsedMs",99999L);rows.add(outside);
        Map<String,Object> future=event();future.put("elapsedMs",700001L);rows.add(future);
        Map<String,Object> missing=event();missing.remove("stackPrefixSha256");rows.add(missing);
        String serialized=JsonR27.write(rows);
        Map<String,Object> read=scope.appFailureWindowR344(Map.of(INDEX,serialized),71);
        assertEquals("BOUNDED_RECORDED_APP_EVENTS",read.get("status"));
        assertEquals(1,read.get("matchingAppEvents"));assertEquals(5,read.get("foreignScopeEntries"));
        assertEquals(1,read.get("outsideWindowEntries"));assertEquals(2,read.get("unresolvedEntries"));
        assertEquals(9,read.get("retainedIndexEntries"));assertNull(read.get("fatalCrashCount"));
        Map<?,?> locator=(Map<?,?>)((List<?>)read.get("originalLocators")).get(0);
        assertEquals(event().get("stackPrefixSha256"),locator.get("stackPrefixSha256"));
        assertEquals(V51ChecksumEngine.sha256(serialized),read.get("indexSha256"));
    }

    @Test public void absentAndDamagedIndexLeaveCurrentCountUnknown(){
        for(Map<String,?> prefs:List.<Map<String,?>>of(Map.of(),Map.of(INDEX,"{}"),Map.of(INDEX,"broken"))){
            Map<String,Object> result=scope.appFailureWindowR344(prefs,71);
            assertTrue(result.get("status").toString().startsWith("UNKNOWN_"));
            assertFalse(result.containsKey("matchingAppEvents"));assertNull(result.get("fatalCrashCount"));
        }
    }

    @Test public void actualOpportunityTimingKeepsBothThresholdEdgesAndMissingSource() throws Exception {
        String base="202612010701",first="202612010702",second="202612010703";
        long hour=1796200000000L;
        Map<String,Object> firstDraw=timelineDraw(first,"hash-first",hour+60000,60000,1000);
        Map<String,Object> secondDraw=timelineDraw(second,"hash-second",hour+120000,120000,1001);
        Map<String,Object> start=timelineDraw(base,"hash-start",hour,0,1000);
        Map<String,Object> firstFreeze=timelineFreeze(base,first,"hash-start",hour,5000);
        Map<String,Object> secondFreeze=timelineFreeze(first,second,"hash-first",hour+60000,65001);
        Map<?,?> metrics=opportunityTiming(base,second,List.of(start,firstDraw,secondDraw,firstFreeze,secondFreeze));
        assertBoundary(metrics,"publicationToSettlement",1000L,1001L);
        assertBoundary(metrics,"drawCommitToFreeze",5000L,5001L);
        secondDraw.remove("wall_source_published");
        metrics=opportunityTiming(base,second,List.of(start,firstDraw,secondDraw,firstFreeze,secondFreeze));
        assertEquals(1,((Map<?,?>)metrics.get("publicationToSettlement")).get("notMeasurable"));
        assertEquals(0,((Map<?,?>)metrics.get("publicationToSettlement")).get("overLimit"));
    }

    private static Map<String,Object> timelineDraw(String issue,String hash,long wall,long mono,long settle){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("issue",issue);row.put("event_id","draw-"+issue);row.put("event_role","LIVE");
        row.put("event_kind","DRAW");row.put("canonical_draw_head",true);row.put("draw_hash",hash);
        row.put("wall_source_published",wall);row.put("wall_first_observed",wall);
        row.put("mono_first_observed",mono);row.put("boot_first_observed","fixture-boot");
        row.put("mono_settled",mono+settle);row.put("boot_settled","fixture-boot");
        row.put("draw_durable_mono",mono);row.put("draw_durable_boot","fixture-boot");
        return row;
    }

    private static Map<String,Object> timelineFreeze(String base,String issue,String hash,long wall,long mono){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("issue",issue);row.put("event_id","freeze-"+issue);row.put("event_role","LIVE");
        row.put("event_kind","PREDICTION");row.put("source_issue",base);row.put("source_draw_hash",hash);
        row.put("precommit_wall_next_frozen",wall+4000);row.put("wall_next_frozen",wall+5000);
        row.put("wall_next_deadline",wall+60000);row.put("mono_next_frozen",mono);
        row.put("boot_next_frozen","fixture-boot");
        return row;
    }

    private static Map<?,?> opportunityTiming(String base,String end,List<Object> rows) throws Exception {
        var method=com.ethk3.novaonepro.strategyv2.IssueTimelineR30.class.getDeclaredMethod(
                "closedOpportunityTiming",String.class,String.class,List.class);
        method.setAccessible(true);
        return (Map<?,?>)method.invoke(null,base,end,rows);
    }

    private static void assertBoundary(Map<?,?> metrics,String name,long inclusive,long over) {
        Map<?,?> row=(Map<?,?>)metrics.get(name);
        assertEquals(inclusive,row.get("limitMs"));
        assertEquals(1,row.get("passed"));assertEquals(1,row.get("overLimit"));
        assertEquals(0,row.get("notMeasurable"));assertEquals(over,row.get("max"));
    }

    @Test public void cancelledOriginalLeaseClosesItsRankSpanBeforeModelWork() throws Exception {
        long now=System.currentTimeMillis();
        var request=new AnalysisSingleFlightR36.Request("202612010801","202612010802",71,now,now+30000,
                "R344 contract",V51ChecksumEngine.sha256("rank input"),V51ChecksumEngine.sha256("original history"));
        var lease=AnalysisSingleFlightR36.Lease.acquire(request);
        assertTrue(lease.token.requestCancelOnce("NEWER_TARGET:202612010803"));
        var trace=new RuntimeTraceR36(request.attemptId(),request.targetIssue,request.requestAt);
        var method=V51RuntimeOrchestrator.class.getDeclaredMethod("rankedSubstep",RuntimeTraceR36.class,
                AnalysisSingleFlightR36.Lease.class,String.class,String.class,java.util.function.Supplier.class);
        method.setAccessible(true);
        var computations=new java.util.concurrent.atomic.AtomicInteger();
        try{
            method.invoke(null,trace,lease,"PREDRAW_SUBSTEP_ORDER_1200","ACTION_RANK_DONE",
                    (java.util.function.Supplier<Integer>)computations::incrementAndGet);
            fail("Old lease accepted by ranked stage");
        }catch(java.lang.reflect.InvocationTargetException rejected){
            assertTrue(rejected.getCause() instanceof AnalysisSingleFlightR36.CancelledBeforeCommitException);
            assertTrue(rejected.getCause().getMessage().contains("NEWER_TARGET"));
        }
        assertEquals(0,computations.get());
        assertEquals(1,trace.spans().size());
        assertEquals("PREDRAW_SUBSTEP_ORDER_1200",trace.spans().get(0).stage);
        assertFalse(trace.spans().get(0).success);
    }
}
