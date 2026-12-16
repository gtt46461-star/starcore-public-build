package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.DatabaseCoordinator.WriteClass.*;

public class StartupPoolR24Test {
    @Test public void detachedSetupHasItsOwnRegisteredOwnerAndSamePriorityAsItsClient() {
        String[][] operations = {
                {"R34_RUNTIME_POOL_OPEN","R34_RUNTIME_BASE"},
                {"R34_SU2_POOL_OPEN","R26_SU2_SCHEMA"},
                {"R34_RETENTION_POOL_OPEN","R34_RETENTION_UNIT"},
                {"R34_GROWTH_POOL_OPEN","R344_RETENTION_METER_INSTALL"}
        };
        for (String[] pair : operations) {
            assertEquals(MIGRATION, DatabaseCoordinator.OPERATION_REGISTRY_R31.get(pair[0]));
            assertEquals(DatabaseCoordinator.deferColdStartR24(MIGRATION, pair[1], false),
                    DatabaseCoordinator.deferColdStartR24(MIGRATION, pair[0], false));
            assertFalse(DatabaseCoordinator.deferColdStartR24(MIGRATION, pair[0], true));
            assertFalse(DatabaseCoordinator.deferColdStartR24(SETTLEMENT, pair[0], false));
            assertFalse(DatabaseCoordinator.deferColdStartR24(MIGRATION, pair[0]+"_RETRY", false));
        }
    }

    @Test public void deadlineAtTheExactBoundaryStillRejectsBeforeBody() {
        DatabaseCoordinator.WriteContext context = DatabaseCoordinator.WriteContext.of(MIGRATION,
                "R34_RUNTIME_BASE").withDeadlineMonoMs(110).withDeadlineMonoMs(5000);
        WriteBudgetR341 budget = WriteBudgetR341.forLane(context,context.deadlineMonoMs,100);
        assertTrue(budget.canAdmit(109));
        budget.acquired(109);
        DatabaseCoordinator.WriteRejectedR31 refusal = assertThrows(DatabaseCoordinator.WriteRejectedR31.class,
                () -> budget.beforeStatement("BEFORE_SQL",110));
        assertEquals("R34_RUNTIME_BASE",refusal.operation);
        assertEquals("TEMP_TIMEOUT",refusal.category);
        assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,refusal.commitOutcome);
        assertEquals(200L,WriteBudgetR341.HARD_HOLD_MS);
    }
}
