package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

/** Keep card and requirement denominators fixed while corrupting the underlying identity. */
@SuppressWarnings("unchecked")
public final class PreservedScope35Test {
    static List<Map<String,Object>> rows(Map<String,Object> doc,String name){
        return (List<Map<String,Object>>)doc.get(name);
    }
    static Map<String,Object> input()throws Exception{
        return (Map<String,Object>)JsonR27.parse(R29BaselineTest.asset());
    }
    private static Map<String,Object> audit(Map<String,Object> doc,Map<String,String> receipts) {
        return LegacyContinuityR27.preservation(JsonR27.write(doc),receipts);
    }
    static void reject(Map<String,Object> doc) {
        Map<String,Object> summary=audit(doc,Collections.emptyMap());
        assertEquals(1832L,summary.get("requirements"));assertEquals(299L,summary.get("fileCards"));
        assertEquals("FAIL",summary.get("status"));
        assertEquals("FAIL",ReportR29.probes(null,summary).get("M02").status);
    }
    @Test public void resolvableButWrongRequirementLink() throws Exception {
        var d=input();
        List<String> links=(List<String>)rows(d,"fileCards").get(0).get("requirements");
        String different=rows(d,"requirements").stream().map(r->(String)r.get("id"))
                .filter(id->!links.contains(id)).findFirst().get();
        links.set(0,different);
        reject(d);
    }
    @Test public void intactCountsButWrongCardPath()throws Exception{
        var d=input();rows(d,"fileCards").get(0).put("path","app/src/no-such-class.java");reject(d);
    }
    @Test public void intactCountsButMissingCardId()throws Exception{
        var d=input();rows(d,"fileCards").get(0).remove("id");reject(d);
    }
    @Test public void crossedRegistryDigests()throws Exception{
        var d=input();d.put("cardsRegistrySha256",d.get("requirementsRegistrySha256"));reject(d);
    }
    @Test public void textChangeCannotHideBehindAValidLength()throws Exception{
        var d=input();rows(d,"requirements").get(0).put("textSha256",StatsR27.sha256("different text"));reject(d);
    }
    @Test public void blankReceiptCannotPromoteAnUnpaidRequirement()throws Exception{
        var d=input();var req=rows(d,"requirements").get(0);req.put("closure","VERIFIED");
        for(String bad:new String[]{null,"","   "}){
            var result=audit(d,Collections.singletonMap((String)req.get("id"),bad));
            assertEquals(0L,result.get("regressionReceipts"));assertEquals(1L,result.get("completionClaimsWithoutReceipt"));
            assertEquals("FAIL",result.get("status"));assertEquals("FAIL",ReportR29.probes(null,result).get("M02").status);
        }
    }
    @Test public void originalAndReopenedRegistryStayUnverifiedUntilMeasured()throws Exception{
        var summary=LegacyContinuityR27.preservation(R29BaselineTest.asset(),Collections.emptyMap());
        assertEquals(true,summary.get("ledgerComplete"));assertEquals(7084L,summary.get("cardRequirementLinks"));
        assertEquals(1832L,summary.get("notYetReverified"));
        assertEquals("PARTIAL",ReportR29.probes(null,summary).get("M02").status);
        assertEquals(summary.get("status"),audit(input(),Collections.emptyMap()).get("status"));
    }
    @Test public void staleCompleteFlagCannotMaskMissingRowsOrAnotherAsset()throws Exception{
        var original=LegacyContinuityR27.preservation(R29BaselineTest.asset(),Collections.emptyMap());
        Map<String,Object> faults=new LinkedHashMap<>();
        faults.put("assetSha256",StatsR27.sha256("another asset"));
        faults.put("requirements",1831L);faults.put("fileCards",298L);
        faults.put("cardRequirementLinks",7083L);faults.put("missingStatusOwnerOrEvidencePath",1L);
        faults.put("unresolvedCardLinks",1L);faults.put("duplicateIds",1L);
        faults.put("regressionReceipts",null);faults.put("notYetReverified",1831L);
        faults.put("status","PASS");faults.put("requirementsRegistrySha256",original.get("cardsRegistrySha256"));
        for(var f:faults.entrySet()){
            var reopening=new LinkedHashMap<>(original);
            reopening.put(f.getKey(),f.getValue());
            assertEquals(f.getKey(),"FAIL",ReportR29.probes(null,reopening).get("M02").status);
        }
    }
}
