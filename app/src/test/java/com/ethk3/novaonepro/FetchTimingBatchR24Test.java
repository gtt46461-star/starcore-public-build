package com.ethk3.novaonepro;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class FetchTimingBatchR24Test {
    @Test public void onlyALaterSnapshotOfTheSameOriginalCanReplaceWork() {
        List<String> calls = new ArrayList<>();
        Object writer = new Object();
        FetchTimingBatchR24 batch = new FetchTimingBatchR24();
        batch.register("first", "hash-a");
        batch.register("second", "hash-b");
        assertFalse(batch.defer("other", "hash-a", writer, () -> fail("foreign")));
        assertTrue(batch.defer("first", "hash-a", writer, () -> fail("initial")));
        assertTrue(batch.defer("second", "hash-b", writer, () -> calls.add("rejected")));
        batch.register("first", "forged");
        assertFalse(batch.defer("first", "forged", writer, () -> fail("new response")));
        assertFalse(batch.defer("first", "hash-a", new Object(), () -> fail("new DB")));
        assertTrue(batch.defer("first", "hash-a", writer, () -> calls.add("parsed")));
        assertTrue(calls.isEmpty());
        batch.close();
        batch.close();
        assertEquals(List.of("parsed", "rejected"), calls);
        batch.register("late", "hash");
        assertFalse(batch.defer("late", "hash", writer, () -> fail("after close")));
    }

    @Test public void onlyTheRejectedBodyIsRemoved() {
        List<String> calls = new ArrayList<>();
        Object writer = new Object();
        try (FetchTimingBatchR24 batch = new FetchTimingBatchR24()) {
            batch.register("original", "kept");
            batch.register("conflict", "rejected");
            assertTrue(batch.defer("original", "kept", writer, () -> calls.add("first")));
            assertTrue(batch.defer("conflict", "rejected", writer, () -> fail("rejected")));
            batch.rejectOriginal("original", "rejected");
            batch.rejectOriginal("conflict", "rejected");
            assertFalse(batch.defer("conflict", "rejected", writer, () -> fail("retired")));
        }
        assertEquals(List.of("first"), calls);
    }

    @Test public void exceptionalExitFlushesRetainedRowsAndOverflowStaysWithCaller() {
        List<Integer> seen = new ArrayList<>();
        Object writer = new Object();
        IllegalStateException lostConnection = new IllegalStateException("connection");
        try (FetchTimingBatchR24 batch = new FetchTimingBatchR24()) {
            for (int n = 0; n < 20; ++n) {
                final int position = n;
                String id = "id-" + n;
                batch.register(id, "hash");
                Runnable submit = () -> seen.add(position);
                boolean retained = batch.defer(id, "hash", writer, submit);
                assertEquals(n < 16, retained);
                if (!retained) submit.run();
            }
            assertEquals(List.of(16, 17, 18, 19), seen);
            throw lostConnection;
        } catch (IllegalStateException actual) {
            assertSame(lostConnection, actual);
        }
        assertEquals(20, seen.size());
        for (int i = 0; i < 20; ++i) assertEquals((i + 16) % 20, (int)seen.get(i));
    }
}
