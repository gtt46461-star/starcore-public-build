package com.ethk3.novaonepro;
import static org.junit.Assert.*;
import org.junit.Test;
public class FaultProcess35Test {
    @Test public void missingOwnerCannotClaimArchive(){
        assertFalse(RuntimeFaultOriginalStoreR335.mainProcess(null));
        for(String owner:new String[]{null,"","app"})
            for(String observed:new String[]{null,"","app","app:worker"})
                assertEquals("app".equals(owner)&&"app".equals(observed),
                        RuntimeFaultOriginalStoreR335.matchesProcessR35(owner,observed));
    }
}
