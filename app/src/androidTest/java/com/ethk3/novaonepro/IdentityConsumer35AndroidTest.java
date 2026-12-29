package com.ethk3.novaonepro;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.UUID;
import org.junit.Test;
import static com.ethk3.novaonepro.BuildIdentity.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static org.junit.Assert.*;

/** No candidate and no permission. A stale status alone must never pass the identity check. */
public final class IdentityConsumer35AndroidTest {
    @Test public void staleStatusDoesNotReachTheCandidateChecks(){
        DbStore store=DeferredFlow35AndroidTest.store("stale"+UUID.randomUUID().toString().replace("-","").substring(0,16));
        try{
            var old=new LinkedHashMap<String,String>();
            old.put(STATE_STATUS,STATUS_OK);
            old.put(STATE_HARD_BLOCK,"1");
            old.put(STATE_VERSION_NAME,"previous-version");
            old.put(STATE_PACKAGE,"prior.package");
            store.setStates(old);
            var gate=new DecisionGateEngine();
            var decision=gate.decide(store,null,rows(BASE,240),Collections.emptyList(),Collections.emptyList());
            assertNotNull(decision);
            boolean blocked=decision.reasonSummary.contains("V48_BUILD_IDENTITY_BLOCK");
            System.out.println("R35_GATE_PROBE identityBlocked="+blocked+" action="+decision.decision+" code="+decision.blockCode);
            assertEquals("0",AnalysisAttempts35Test.text(store.readable(),"SELECT COUNT(*) FROM trades"));
            assertTrue("stale identity reached the next check",blocked);
            assertEquals(AppConfig.DECISION_HOLD,decision.decision);
        }finally{store.close();}
    }
}
