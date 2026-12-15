package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class DecisionClockR24Test {
    static Map<String,Object> paid(long cut,long n){
        return Map.of("state","BOUND","policyHash","id",
                "calendar",Map.of("first_ordinal",1000L,"origin","REGISTERED_BEFORE_FUTURE"),
                "eprocess",Map.of("n",n,"last_ordinal",cut,"acts",250L,"hits",155L));
    }
    @Test public void sameCoverageVerdictDoesNotHideOneUnpaidPeriod(){
        var e=new CertificateGateR27.Evidence();e.policyHash="id";e.acts=250;e.hits=155;
        var head=CertificateGateR27.futureSummary(301,250,155);
        var lag=CertificateGateR27.futureSummary(300,250,155);
        assertEquals(true,head.get("coveragePass"));assertEquals(true,lag.get("coveragePass"));
        assertNotEquals(JsonR27.write(lag),JsonR27.write(head));
        assertEquals("WAIT_FUTURE_CALENDAR_PREFIX",
                CertificateGateR27.futurePrefixProblem(paid(1299,300),e,1300,1299,head));
        assertFalse(DecisionClockR24.exact(DecisionClockR24.record(1000,1300,1299,300),1301,paid(1299,300)));
        assertFalse(DecisionClockR24.exact(DecisionClockR24.record(1000,1300,1300,300),1301,paid(1300,300)));
        assertNull(CertificateGateR27.futurePrefixProblem(paid(1300,301),e,1300,1300,head));
        assertEquals("WAIT_FUTURE_PREFIX_SUMMARY",
                CertificateGateR27.futurePrefixProblem(paid(1300,301),e,1300,1300,lag));
        var clock=DecisionClockR24.record(1000,1300,1300,301);
        assertTrue(DecisionClockR24.exact(JsonR27.parse(JsonR27.write(clock)),1301,paid(1300,301)));
        System.out.println("R24_D127_PREFIX paid=300 gap=300 required=301 head=1300 target=1301");
    }
    @Test public void noSingleClockFieldOrImplicitTargetCanBeChanged(){
        var clock=DecisionClockR24.record(1000,1300,1300,301);
        for(String field:clock.keySet()){
            var changed=new LinkedHashMap<>(clock);
            changed.put(field,(Long)clock.get(field)+1);
            assertFalse(field,DecisionClockR24.exact(changed,1301,paid(1300,301)));
            changed.remove(field);
            assertFalse(field,DecisionClockR24.exact(changed,1301,paid(1300,301)));
        }
        assertFalse(DecisionClockR24.exact(clock,1302,paid(1300,301)));
        assertFalse(DecisionClockR24.exact(clock,1301,Map.of()));
        assertFalse(DecisionClockR24.exact(null,1301,paid(1300,301)));
    }
}
