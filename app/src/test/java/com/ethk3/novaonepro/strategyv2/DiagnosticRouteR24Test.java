package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class DiagnosticRouteR24Test {
    @Test public void completeCatalogUsesSeparateObjectAndNeedKeysAndNoExportCommand(){
        Map<String,Object> source=new LinkedHashMap<>();
        source.put("sourceCommit",String.join("",Collections.nCopies(40,"a")));
        source.put("sourceSnapshot","one");
        Map<?,?> first=(Map<?,?>)RepairDiagnosisR32.build(source).get("improvementCasesR335");
        List<?> cases=(List<?>)first.get("cases");
        assertTrue(cases.size()>=165);
        Map<?,?> counts=(Map<?,?>)first.get("needRoutingR24");
        int registered=0;
        for(Object item:CapabilityNeedRegistryR335.needs())registered+=((List<?>)((Map<?,?>)item).get("relatedObjects")).size();
        assertEquals(registered,counts.get("registryLinks"));
        assertEquals(cases.size(),counts.get("objects"));
        Set<String> objectIds=new HashSet<>();
        source.put("sourceSnapshot","two");
        List<?> second=(List<?>)((Map<?,?>)RepairDiagnosisR32.build(source).get("improvementCasesR335")).get("cases");
        for(int i=0;i<cases.size();i++){
            Map<?,?> row=(Map<?,?>)cases.get(i),later=(Map<?,?>)second.get(i);
            assertTrue(objectIds.add((String)row.get("objectKey")));
            assertEquals(row.get("needKey"),row.get("objectKey"));
            assertEquals(row.get("caseKey"),later.get("caseKey"));
            assertNotEquals(row.get("occurrenceId"),later.get("occurrenceId"));
            assertEquals("RESTORE_SOURCE_COLLECTION",row.get("diagnosticAction"));
            assertEquals(Boolean.FALSE,row.get("caseCanEnqueue"));
            assertNull(row.get("executionCommit"));
            List<?> links=(List<?>)row.get("needLinksR24");
            assertFalse(links.isEmpty());
            for(Object link:links) {
                Map<?,?> edge=(Map<?,?>)link;
                assertTrue(((List<?>)counts.get("registeredNeeds")).contains(edge.get("needKey")));
                assertNotNull(edge.get("ownerBatch"));
            }
        }
        System.out.println("R24_ROUTE_TEST "+JsonR27.write(counts));
    }
    @Test public void sharedOwnerReadOnlyAndVersionedRegistryExtensionAreDistinct(){
        String digest=StatsR27.sha256("input");
        Map<String,Object> shared=new LinkedHashMap<>();
        shared.put("sourceObjectSha256",digest);
        shared.put("rootCauseStatus","OBSERVED_SHARED_OWNER_REASON_NOT_OBJECT_ROOT_CAUSE");
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("group","capabilities");row.put("id","F01");
        row.put("implemented",true);row.put("callable",true);
        row.put("firstKnownGap","PERSISTED_OBJECT_BLOCKER_RECORDED");
        DiagnosticRouteR24.Role f=DiagnosticRouteR24.role("capabilities","F01");
        assertEquals("RECHECK_SHARED_OWNER",DiagnosticRouteR24.route(row,shared,f));
        shared.put("rootCauseStatus","OBSERVED_EXPERT_OWNER_REASON_REPLAY_UNCONFIRMED");
        assertEquals("REPLAY_EXACT_EXPERT_INPUT",DiagnosticRouteR24.route(row,shared,
                DiagnosticRouteR24.role("capabilities","E01")));
        shared.remove("rootCauseStatus");
        row.put("inputAvailable",false);
        assertEquals("WAIT_FOR_ELIGIBLE_INPUT",DiagnosticRouteR24.route(row,shared,f));
        for(String chr:Arrays.asList("R11","R14","R18"))
            assertEquals("VERIFY_READ_ONLY_SOURCE",DiagnosticRouteR24.route(row,shared,
                    DiagnosticRouteR24.role("researchCharts",chr)));
        List<Map<String,Object>> more=new ArrayList<>();
        for(int i=0;i<166;i++){
            Map<String,Object> a=new LinkedHashMap<>(row);
            a.put("id","future"+i);a.put("evidenceContract",shared);more.add(a);
        }
        Map<?,?> after=ReportRepairCaseIndexR335.capture(more,"v","s",more.size(),new DiagnosticRouteR24());
        assertEquals(166,after.get("count"));
        Map<?,?> last=(Map<?,?>)((List<?>)after.get("cases")).get(165);
        assertEquals("REGISTER_MECHANISM_OWNER",last.get("diagnosticAction"));
        try{ReportRepairCaseIndexR335.capture(more,"v","s",165,new DiagnosticRouteR24());fail();}
        catch(IllegalArgumentException expected){assertEquals("R335_CASE_INDEX_BOUND",expected.getMessage());}
        more.set(165,more.get(0));
        try{ReportRepairCaseIndexR335.capture(more,"v","s",166,new DiagnosticRouteR24());fail();}
        catch(IllegalArgumentException expected){assertEquals("R335_CASE_OBJECT_IDENTITY",expected.getMessage());}
    }
}
