package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.DatabaseCoordinator.WriteClass.*;

public class ColdStartTurnR24Test {
    @Test public void yieldIsExactAndCannotInterfereWithAReentrantOrLiveWrite() {
        int yielding = 0;
        String[] names = {"R34_RUNTIME_BASE", "R31_LEGACY_SCHEMA_PREPARE", "R26_SU2_SCHEMA",
                "R967_LANE_CLAIM", "R34_RETENTION_UNIT", "R932_DOMAIN_ROUTE", "R914_DRAW_HISTORY_BATCH",
                "R366_ANALYSIS_CLAIM", "R914_SETTLEMENT_HANDOFF_CURRENT", "R31_WRITER_HOLD_FAULT",
                "R34_RUNTIME_BASE_OTHER", "R967_LANE_CLAIM_REPLAY", "", null};
        for (DatabaseCoordinator.WriteClass kind : DatabaseCoordinator.WriteClass.values()) {
            for (int i = 0; i < names.length; ++i) {
                assertFalse(DatabaseCoordinator.deferColdStartR24(kind, names[i], true));
                boolean expected = (kind == MIGRATION && i < 3) || (kind == RESEARCH_CONTROL && i == 3);
                boolean actual = DatabaseCoordinator.deferColdStartR24(kind, names[i], false);
                assertEquals(kind + "/" + names[i], expected, actual);
                if (actual) ++yielding;
            }
        }
        assertEquals(4, yielding);
    }
}
