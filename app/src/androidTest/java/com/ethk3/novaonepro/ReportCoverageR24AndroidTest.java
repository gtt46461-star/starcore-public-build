package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.CheckMetricCrosswalkR31;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import org.json.JSONObject;
import org.junit.Test;
import java.io.IOException;
import java.util.*;
import static org.junit.Assert.*;

public class ReportCoverageR24AndroidTest {
    static final String JOB="aac6df146f519f67a1532e4af9bb01e414c86b0441c10aa6377b1c21bc11014d";
    static final String HASH="11f3ea1e37af9fe622849f35567a5593f5c3b7af9718c2285b9996fcb3fa2398";
    private static JSONObject check(int index,String state)throws Exception {
        return new JSONObject().put("kind","check_result")
                .put("id",CheckMetricCrosswalkR31.checks().get(index).id).put("execution_state",state);
    }
    private static ReportCoverageR24 build(int completed,int failed,Map<String,Object> checks)throws Exception {
        ReportCoverageR24 count=new ReportCoverageR24();
        for(int i=0;i<96;i++) {
            String state=i<completed?"EXECUTED":i<completed+failed?"READ_ERROR":"CANCELLED";
            JSONObject record=check(i,state);
            checks.put(record.getString("id"),Collections.singletonMap("execution_state",state));
            count.observe(record);
        }
        return count;
    }
    @Test public void sameCatalogReopenedForPartialFullAndCancelled()throws Exception {
        for(int[] scenario:new int[][]{{85,11},{82,14},{96,0},{0,95}}) {
            Map<String,Object> checks=new LinkedHashMap<>();
            ReportCoverageR24 count=build(scenario[0],scenario[1],checks);
            JSONObject input=new JSONObject().put("coverage","PENDING_CATALOG_READBACK").put("snapshotSha256",HASH);
            JSONObject sealed=count.seal(input,JOB,HASH,HASH);
            assertEquals("PENDING_CATALOG_READBACK",input.getString("coverage"));
            JSONObject tally=sealed.getJSONObject("coverageR24");
            assertEquals(scenario[0],tally.getInt("executed"));
            assertEquals(scenario[1],tally.getInt("readErrors"));
            assertEquals(96-scenario[0]-scenario[1],tally.getInt("cancelled"));
            assertTrue(sealed.getString("coverage").contains(scenario[0]+"/96"));
            Map<String,Object> assessment=ReportSemanticVerifierR31.assessChecksR342(checks);
            ReportCoverageR24.verify((Map<?,?>)JsonR27.parse(sealed.toString()),assessment,JOB,HASH);
            tally.put("executed",scenario[0]+1);
            try {
                ReportCoverageR24.verify((Map<?,?>)JsonR27.parse(sealed.toString()),assessment,JOB,HASH);
                fail("changed count");
            } catch(IOException e) {assertEquals("REPORT_COVERAGE_MISMATCH",e.getMessage());}
        }
    }
    @Test public void foreignDuplicateMissingAndFaultySourcesRejected()throws Exception {
        ReportCoverageR24 count=new ReportCoverageR24();
        count.observe(check(0,"EXECUTED"));
        for (JSONObject row:Arrays.asList(check(0,"EXECUTED"),check(1,"READ_ERROR").put("id","foreign"))) {
            try { count.observe(row);fail("foreign or duplicate"); }
            catch(IOException e){assertEquals("REPORT_COVERAGE_DUPLICATE_OR_FOREIGN",e.getMessage());}
        }
        try {count.seal(new JSONObject(),JOB,HASH,HASH);fail("missing");}
        catch(IOException e){assertEquals("REPORT_COVERAGE_INCOMPLETE",e.getMessage());}
        try {new ReportCoverageR24().observe(check(0,"ASSUMED"));fail("unrecognized execution");}
        catch(IOException e){assertEquals("REPORT_COVERAGE_EXECUTION",e.getMessage());}
        try {build(96,0,new LinkedHashMap<>()).seal(new JSONObject().put("snapshotSha256",JOB),JOB,HASH,HASH);fail("mismatched snapshot");}
        catch(IOException e){assertEquals("REPORT_COVERAGE_IDENTITY",e.getMessage());}
    }
}
