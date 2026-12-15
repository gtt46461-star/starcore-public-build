package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.DatabaseCoordinator.WriteClass.*;

public class ColdStartTurnR24Test {
    @Test public void onlyAFreshMatchingOriginalAnchorCanYieldAndItsQuietWindowExpires() {
        String issue = "202612010845";
        long start = 50000L - AppConfig.REALTIME_OPEN_PREPARE_SEC * 1000L;
        long end = 50000L + AppConfig.R811_LIVE_QUIET_MS;
        var a = CountdownProjectionR971.Anchor.received(issue, 4L, "boot", 1010000L, 50000L, 40000L);
        for (long at : new long[] {start, 49999L, 50000L, end - 1}) {
            assertTrue(CountdownClock.insideOpeningR24(a, issue, 4L, "boot", at));
            assertFalse(CountdownClock.insideOpeningR24(a, issue, 5L, "boot", at));
            assertFalse(CountdownClock.insideOpeningR24(a, "202612010846", 4L, "boot", at));
            assertFalse(CountdownClock.insideOpeningR24(a, issue, 4L, "restart", at));
            assertFalse(CountdownClock.insideOpeningR24(null, issue, 4L, "boot", at));
        }
        for (long at : new long[] {39999L, start - 1, end, 300000L})
            assertFalse(CountdownClock.insideOpeningR24(a, issue, 4L, "boot", at));
        var future = CountdownProjectionR971.Anchor.received(issue, 4, "boot", 1010000L, 50000L, 50001L);
        assertFalse(CountdownClock.insideOpeningR24(future, issue, 4L, "boot", 50000L));
    }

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
