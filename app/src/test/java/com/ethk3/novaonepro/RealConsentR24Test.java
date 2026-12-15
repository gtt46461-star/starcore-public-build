package com.ethk3.novaonepro;

import static com.ethk3.novaonepro.RealConsentR24.*;
import static org.junit.Assert.*;
import com.ethk3.novaonepro.strategyv2.*;
import org.junit.Test;

public class RealConsentR24Test {
    @Test public void fourOwnerPrefixesAreDistinctAndUnknownObjectsHaveNoRoute(){
        String id=HashingSU1.text("controlled identity");
        assertEquals(Route.SU2,route(CertificateSU2.PREFIX+id));
        assertEquals(Route.SU1,route(CertificateSU1.PREFIX+id));
        assertEquals(Route.R31_R27,route(MainlineFreezeProofR31.PREFIX+id));
        assertEquals(Route.R958,route(FrozenCandidateAdapterR958.PREFIX+id));
        assertNull(route(null));assertNull(route("R27:"+id));assertNull(route("SHADOW_"+id));
        assertNull(route("R31-R27-wrong"));assertNull(route(CertificateSU1.PREFIX));
    }
    @Test public void bareSettingsCannotExpandIntoScopeAndEachIdentityIsLengthBound(){
        for(String old:new String[]{"1","0","","ALL","SU2","R31_R27","ON","true"}){
            for(Route r:Route.values())assertFalse(parse(seal(old),old).enabled(r));
        }
        String a=digest("123","4","SU1","owner","cert","roster",8,"t",2,ALLOW);
        assertNotEquals(a,digest("12","34","SU1","owner","cert","roster",8,"t",2,ALLOW));
        assertNotEquals(a,digest("123","4","SU2","owner","cert","roster",8,"t",2,ALLOW));
        assertNotEquals(a,digest("123","4","SU1","owner","cert","roster",8,"t",3,ALLOW));
        assertNotEquals(a,digest("123","4","SU1","owner","cert","roster",8,"t",2,OFF));
    }
}
