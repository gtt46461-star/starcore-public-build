package com.ethk3.novaonepro;

import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.r952.PITSnapshotContractR952;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

public class FrozenRunR24AndroidTest {
    private static Models.Draw row(int offset) {
        long first = TargetIssueResolver.sequenceOrdinalSU1("202611011410");
        Models.Draw d = new Models.Draw();
        d.issue = TargetIssueResolver.fromSequenceOrdinalSU1(first + offset);
        d.openTime = 1793575800000L + offset * 60000L;
        d.fetchTime = d.openTime + 200L;
        for (int i = 0; i < 10; ++i) d.numbers[i] = 1 + (i + offset) % 10;
        return d;
    }

    @Test public void durableBackfillReopensANewRunWithoutRepairingTheFrozenGap() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            DbStore store = new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull(store.getLatestDraw());
                String target = row(64).issue;
                var history = new ArrayList<Models.Draw>();
                for (int i = 0; i < 64; ++i) if (i != 31) history.add(row(i));
                assertEquals(63, store.saveDraws(history));
                var frozen = PITSnapshotContractR952.capture(store, target, 5000);
                var suffix = frozen.newestContiguous();
                assertEquals(32, suffix.history.size());
                assertEquals(row(32).issue, suffix.firstIssue);
                suffix.requireConsecutive();
                assertEquals("HISTORY_SEQUENCE_GAP", assertThrows(IllegalArgumentException.class,
                        frozen::requireConsecutive).getMessage());
                assertNull(store.getDrawByIssue(row(31).issue));
                assertEquals(1, store.saveDraws(Collections.singletonList(row(31))));
                assertNotNull(store.getDrawByIssue(row(31).issue));
                var current = PITSnapshotContractR952.capture(store, target, 5000);
                assertEquals(64, current.history.size());
                assertNotEquals(frozen.snapshotHash, current.snapshotHash);
                assertSame(current, current.newestContiguous());
                current.requireConsecutive();
                var replay = PITSnapshotContractR952.fromFrozenHistory(target, frozen.history, frozen.snapshotHash);
                for (var old : new PITSnapshotContractR952[] {frozen, replay}) {
                    assertEquals("HISTORY_SEQUENCE_GAP", assertThrows(IllegalArgumentException.class,
                            old::requireConsecutive).getMessage());
                    assertEquals(suffix.snapshotHash, old.newestContiguous().snapshotHash);
                }
                assertNull(store.getDrawByIssue(target));
                assertEquals(1, store.saveDraws(Collections.singletonList(row(64))));
                assertEquals("R952_POST_DRAW_FREEZE_REJECTED", assertThrows(IllegalStateException.class,
                        () -> PITSnapshotContractR952.capture(store, target, 5000)).getMessage());
                current.requireConsecutive();
                assertEquals(64, current.history.size());
            } finally {
                store.close();
            }
            return null;
        });
        new Thread(task, "r24-frozen-run").start();
        task.get(200, TimeUnit.SECONDS);
    }
}
