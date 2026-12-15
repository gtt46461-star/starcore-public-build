package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.R30DecisionChainAndroidTest.*;

/** Explicit non-release counterpart. It cannot satisfy signed positive cases. */
public final class InspectionGateR24AndroidTest {
    @Test public void inspectionNeverAcquiresTheOriginalOwnersTradeEvenWithACertificate()throws Exception{
        assertEquals("com.starcore.research.r13.inspection",BuildConfig.APPLICATION_ID);
        assertFalse(V51CandidateRealGateR915.releaseBoundary());
        long network=ApiClient.connectionAttemptsR24();
        try(Fixture f=new Fixture()){
            var result=originalOwnerAttempt(f,"SYNTHETIC_OWNER_R24");
            assertTrue(result.runtime.success);
            assertNotNull(result.commit);
            assertTrue(result.commit.success);
            assertEquals(V51Enums.DecisionAction.SHADOW,result.runtime.authorized.action);
            assertNotEquals(V51Enums.RejectCode.NONE,result.runtime.authorized.rejectCode);
            assertFalse(CertifiedPredictionR974.hasCanonicalBetR34(f.db,f.target));
            assertEquals(0,count(f.db,"SELECT count(*) FROM trades"));
            assertEquals(0,count(f.db,"SELECT count(*) FROM "+ExactOriginR24.TABLE));
            assertEquals(0,count(f.db,"SELECT count(*) FROM "+ExposureResultR24.TABLE));
            assertEquals(1,count(f.db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION
                    +" WHERE target_issue='"+f.target+"' AND pre_draw_frozen=1"));
        }
        assertEquals(network,ApiClient.connectionAttemptsR24());
    }
}
