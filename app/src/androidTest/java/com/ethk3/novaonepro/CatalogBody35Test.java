package com.ethk3.novaonepro;

import java.io.IOException;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** A truthful negative observation is a completed read. A missing body is not. */
public final class CatalogBody35Test {
    @Test public void emptyBodiesDoNotCompleteAnAssertionOrADiagnostic() {
        int observed=0;
        for(var spec:ReportCheckRegistryCP12.checks(null)){
            boolean reference=spec.kind==ReportCatalogCP4.CheckKind.REFERENCE;
            String outcome=reference?"N/A":"PASS";
            String health=reference?"NOT_APPLICABLE":"PASS";
            for(String empty:new String[]{null,""," \t\n"}){
                var value=new ReportCatalogCP4.CheckResult("EXECUTED",outcome,health,"fixture",empty);
                assertFalse(spec.id,ReportCatalogCP4.hasCompleteResult(spec,value));
                assertFalse(spec.id,ReportCatalogCP4.isHealthy(spec,value));
            }
            var actual=new ReportCatalogCP4.CheckResult("EXECUTED",outcome,health,"fixture","controlled readback");
            assertTrue(spec.id,ReportCatalogCP4.hasCompleteResult(spec,actual));
            observed++;
        }
        assertEquals(96,observed);
    }
    @Test public void retainNegativeOutcomesWithoutReportingSourceErrorsAsSuccess(){
        var spec=ReportCheckRegistryCP12.checks(null).get(0);
        var failed=new ReportCatalogCP4.CheckResult("EXECUTED","FAIL","FAIL","owner blocked","first failure");
        assertTrue(ReportCatalogCP4.hasCompleteResult(spec,failed));
        assertFalse(ReportCatalogCP4.isHealthy(spec,failed));
        var readError=new ReportCatalogCP4.CheckResult("READ_ERROR","SOURCE_UNAVAILABLE","UNKNOWN","query failed","missing");
        assertFalse(ReportCatalogCP4.hasCompleteResult(spec,readError));
    }

    private static JSONObject contract(ReportCatalogCP4.CheckSpec spec,boolean raw)throws Exception {
        return new JSONObject().put("kind","check_contract").put("id",spec.id).put("section",spec.section)
                .put("source_path",spec.sourcePath).put("source_method",spec.sourceMethod)
                .put("query_contract",spec.queryContract).put("required",spec.required)
                .put("check_kind",spec.kind.name()).put("evidence_member",raw?spec.evidenceMember:"DIAGNOSTIC_SCOPE.json");
    }
    private static JSONObject body(ReportCatalogCP4.CheckSpec spec)throws Exception {
        boolean ref=spec.kind==ReportCatalogCP4.CheckKind.REFERENCE;
        return new JSONObject().put("kind","check_result").put("id",spec.id).put("execution_state","EXECUTED")
                .put("domain_outcome",ref?"N/A":"FAIL").put("state",ref?"N/A":"FAIL")
                .put("health",ref?"NOT_APPLICABLE":"FAIL").put("evidence","first observation")
                .put("completes_contract",true);
    }
    @Test public void allContractsAndOriginalsMustBePairedEvenAcrossPageBoundaries()throws Exception{
        for(boolean raw:new boolean[]{false,true}){
            var stream=new ReportCatalogCP4.ReadableChecksR35(raw);
            for(var spec:ReportCheckRegistryCP12.checks(null)){
                stream.accept(contract(spec,raw));
                assertThrows(IOException.class,stream::finish);
                stream.accept(body(spec));
            }
            stream.finish();
            var first=ReportCheckRegistryCP12.checks(null).get(0);
            assertThrows(IOException.class,()->stream.accept(contract(first,raw)));
        }
    }
    @Test public void wrongMemberChangedMethodHiddenFailureAndEmptyBodyStopPublication()throws Exception{
        var stream=new ReportCatalogCP4.ReadableChecksR35(false);
        var first=ReportCheckRegistryCP12.checks(null).get(0);
        assertThrows(IOException.class,()->stream.accept(contract(first,true)));
        for(String field:new String[]{"source_path","source_method","query_contract","check_kind","section","required"})
            assertThrows(field,IOException.class,()->stream.accept(contract(first,false).put(field,"wrong")));
        assertThrows(IOException.class,()->stream.accept(body(first)));
        stream.accept(contract(first,false));
        assertThrows(IOException.class,()->stream.accept(body(first).put("evidence"," ")));
        assertThrows(IOException.class,()->stream.accept(body(first).put("state","PASS")));
        assertThrows(IOException.class,()->stream.accept(body(first).put("id","RSEC-002")));
        assertThrows(IOException.class,()->stream.accept(body(first).put("completes_contract",false)));
        var failure=new JSONObject().put("id",first.id).put("kind","check_result").put("state","READ_ERROR")
                .put("domain_outcome","READ_ERROR").put("execution_state","READ_ERROR").put("completes_contract",false);
        assertThrows(IOException.class,()->stream.accept(failure));
        stream.accept(failure.put("reason","missing original"));
    }
}
