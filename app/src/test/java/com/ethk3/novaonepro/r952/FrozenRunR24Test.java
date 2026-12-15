package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FrozenRunR24Test {
    static String after(String issue, int delta) {
        return TargetIssueResolver.fromSequenceOrdinalSU1(TargetIssueResolver.sequenceOrdinalSU1(issue) + delta);
    }
    static List<Models.Draw> calendar(int count) {
        List<Models.Draw> rows = new ArrayList<>();
        // Leap day and the 1440 -> 0001 rollover are inside the long window.
        String first = "202402281431";
        for (int i = 0; i < count; ++i) {
            Models.Draw d = new Models.Draw();
            d.issue = after(first, i);
            d.openTime = 1709164260000L + 60000L * i;
            d.fetchTime = d.openTime + 25L;
            for (int p = 0; p < 10; ++p) d.numbers[p] = 1 + (p + i) % 10;
            rows.add(d);
        }
        return rows;
    }
    static String digest(List<Models.Draw> rows, String target) {
        StringBuilder b = new StringBuilder("R958_PIT_V2|").append(target);
        for (int i = rows.size()-1; i >= 0; --i)
            b.append('|').append(rows.get(i).issue).append(':').append(rows.get(i).numbersText());
        return V51ChecksumEngine.sha256(b.toString());
    }
    static PITSnapshotContractR952 freeze(List<Models.Draw> rows, String target) {
        return PITSnapshotContractR952.fromFrozenHistory(target, rows, digest(rows, target));
    }
    private static void reject(String reason, PITSnapshotContractR952 pin) {
        assertEquals(reason, assertThrows(IllegalArgumentException.class, pin::requireConsecutive).getMessage());
    }

    @Test public void allBreaksRemainVisibleAndTheOriginalTwentyRowRuleIsPreserved() {
        for (int k = 0; k <= 48; ++k) {
            var rows = calendar(50);
            String target = after(rows.get(49).issue, 1);
            rows.remove(49-k);
            var pin = freeze(rows, target);
            String reason = k == 0 ? "PIT_TARGET_GAP" : "HISTORY_SEQUENCE_GAP";
            for (int read = 0; read < 3; ++read) {
                reject(reason, pin);
                var visible = pin.newestContiguous();
                if (k < 20) assertSame(pin, visible);
                else {
                    assertEquals(k, visible.history.size());
                    assertEquals(digest(rows.subList(49-k, 49), target), visible.snapshotHash);
                    visible.requireConsecutive();
                }
                reject(reason, pin);
            }
        }
    }

    @Test public void targetGapWinsOverInternalGapAndOneSnapshotCannotVouchForAnother() {
        var rows = calendar(42);
        String head = rows.get(41).issue;
        var good = freeze(rows, after(head, 1));
        good.requireConsecutive();
        rows.remove(10);
        var both = freeze(rows, after(head, 2));
        var inside = freeze(rows, after(head, 1));
        reject("PIT_TARGET_GAP", both);
        reject("PIT_TARGET_GAP", both.newestContiguous());
        reject("HISTORY_SEQUENCE_GAP", inside);
        good.requireConsecutive();
        assertSame(good, good.newestContiguous());
        assertThrows(IllegalArgumentException.class, () ->
                PITSnapshotContractR952.fromFrozenHistory(good.targetIssue, rows, good.snapshotHash));
    }

    @Test public void concurrentReadersUseOnlyTheOwnedImmutableFiveThousandIssues() throws Exception {
        List<Models.Draw> rows = calendar(5000);
        String target = after(rows.get(4999).issue, 1);
        var visible = freeze(rows, target);
        String original = rows.get(0).issue;
        rows.get(0).issue = target;
        rows.clear();
        var escaped = visible.history.get(4999);
        escaped.issue = target;
        escaped.numbers[0] = -1;
        var pool = Executors.newFixedThreadPool(4);
        var begin = new CountDownLatch(1);
        List<Future<String>> seen = new ArrayList<>();
        try {
            for (int i = 0; i < 8; ++i) {
                seen.add(pool.submit(() -> {
                    begin.await();
                    for (int run = 0; run < 4; ++run) {
                        visible.requireConsecutive();
                        assertSame(visible, visible.newestContiguous());
                    }
                    return visible.history.get(4999).issue;
                }));
            }
            begin.countDown();
            for (var read : seen) assertEquals(original, read.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, visible.history.get(4999).numbers[0]);
    }
}
