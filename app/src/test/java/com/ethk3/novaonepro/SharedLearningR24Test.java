package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;

public class SharedLearningR24Test {
    @Test public void retirementSuspendsOnlyOldOwners(){
        assertEquals(22,ResearchLearningContinuityR912.laneCount(true));
        assertEquals(4,ResearchLearningContinuityR912.laneCount(false));
        for(int lane=-1;lane<24;lane++){
            assertEquals(lane>=0&&lane<22,ResearchLearningContinuityR912.allowed(true,lane));
            assertEquals(lane==0||lane==2||lane==3||lane==13,ResearchLearningContinuityR912.allowed(false,lane));
        }
        assertEquals(" AND candidate_id IN ('lane:0','lane:2','lane:3','lane:13')",ResearchLearningContinuityR912.laneFilter(false,true));
    }
    @Test public void replayIdentityAndSweepCannotClaimMissingWork(){
        String id=SettlementOutboxR906.eventId("COMPACT","202612090005","A","one");
        assertEquals(id,SettlementOutboxR906.eventId("COMPACT","202612090005","A","one"));
        assertNotEquals(id,SettlementOutboxR906.eventId("COMPACT","202612090005","A","two"));
        assertNotEquals(id,SettlementOutboxR906.eventId("COMPACT","202612090006","A","one"));
        SettlementPostCommitSidecarR909.Sweep cursor=new SettlementPostCommitSidecarR909.Sweep("202612090006","");
        cursor.advanced("202612090003");
        assertTrue(cursor.outcome(true,false,1,0).startsWith("YIELD_MIRROR"));
        assertEquals("202612090003",cursor.cursor);
        assertTrue(cursor.outcome(false,true,1,0).startsWith("YIELD_MIRROR"));
        assertEquals(5000L,cursor.delay);
        assertEquals("",cursor.cursor);
        ResearchOutboxDrainR906.Batch work=new ResearchOutboxDrainR906.Batch();
        assertTrue(work.complete());
        work.remaining=true;assertFalse(work.complete());
        work.remaining=false;work.conflicts=1;assertFalse(work.complete());
    }
}
