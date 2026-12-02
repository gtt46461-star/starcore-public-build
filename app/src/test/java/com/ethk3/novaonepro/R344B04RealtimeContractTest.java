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
}
