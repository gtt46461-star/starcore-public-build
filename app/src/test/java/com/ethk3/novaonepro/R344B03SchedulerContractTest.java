package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.SchemaUnitPlanR34;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public final class R344B03SchedulerContractTest {
    @Test public void newHeadsRetainAgeAndDifferentTicketsCannotStealOrReleaseTheTurn() {
        WriteBudgetR341.DatasetService lane=new WriteBudgetR341.DatasetService();
        lane.ready("original",1000);
        lane.ready("new-head",5800);
        lane.prepared("input","owner-fence-payload",5900);
        assertFalse(lane.isTurn("owner-fence-payload",5999));
        assertTrue(lane.isTurn("owner-fence-payload",6000));
        assertFalse(lane.isTurn("another-payload",6000));
        lane.release("another-payload");
        assertTrue(lane.isTurn("owner-fence-payload",6001));
        assertFalse(lane.due(6001,1));
        assertEquals("SATURATED_CURRENT_FREEZE",lane.snapshot(6001,1).get("status"));
        assertFalse(lane.isTurn("owner-fence-payload",6100));
        lane.prepared("input","second",6101);
        lane.committed("second","sqlite-receipt",6102);
        assertFalse(lane.isTurn("second",6103));
        assertEquals("sqlite-receipt",lane.snapshot(6103,0).get("lastCommit"));
    }

    @Test public void dependencyWaitsAndDatasetPhasesAreExplicit() {
        assertEquals(250L,SchemaUnitPlanR34.retryDelayMs(SchemaUnitPlanR34.Wait.INPUT_CHANGED,0));
        assertEquals(8000L,SchemaUnitPlanR34.retryDelayMs(SchemaUnitPlanR34.Wait.WRITER_BUSY,20));
        Set<String> operations=new HashSet<>();
        for(DatabaseCoordinator.ReplayDatasetPhaseR344 phase:DatabaseCoordinator.ReplayDatasetPhaseR344.values())
            assertTrue(operations.add(phase.operation));
        assertEquals(6,operations.size());
    }
}
