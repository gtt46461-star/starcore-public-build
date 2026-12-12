package com.ethk3.novaonepro.r952;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class RecoveryLineageR24Test {
    @Test public void clockRollbackAndMalformedHoldsDoNotBlockReview(){
        for(String text:new String[]{"","garbage","|HOLD","12|","-2|HOLD","9223372036854775807|HOLD"})
            assertFalse(text,RecoveryLineageR24.deferred(text,55));
        assertFalse(RecoveryLineageR24.deferred("40000|WAIT",39000));
        assertTrue(RecoveryLineageR24.deferred("40000|WAIT",99999));
        assertFalse(RecoveryLineageR24.deferred("40000|WAIT",100000));
    }
    @Test public void historicalReceiptBytesAndStringGenerationAreStable(){
        String json=TrainingRecoveryR343.recoveryJson("t","s","c","p","i","a","FEATURES|64","7");
        Map<String,Object> data=StrictCanonicalJson.readContextObject(json);
        assertEquals("7",data.get("oldGeneration"));assertEquals("FEATURES|64",data.get("oldCursor"));
        assertEquals("FAILED_TERMINAL",data.get("oldTaskStatus"));assertEquals("REJECTED",data.get("oldActionState"));
        assertEquals("QUARANTINED",data.get("oldCandidateState"));assertEquals(TrainingRecoveryR343.REASON,data.get("oldError"));
        assertEquals(Boolean.FALSE,data.get("realAuthority"));assertEquals(0,((Number)data.get("futureCount")).intValue());
        assertEquals(0,((Number)data.get("newStrategyCount")).intValue());assertEquals(17,data.size());
        assertEquals(json,StrictCanonicalJson.writeContext(data));
    }
}
