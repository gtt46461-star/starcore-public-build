package com.ethk3.novaonepro;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class PredrawLink35Test {
    private static int touched;
    static final class Cold {
        static { touched++; }
        private static final class Nested {
            static { touched++; }
        }
    }
    @Test public void noInitialization() {
        assertEquals(0, touched);
        PredrawLinkR35.resolve(Cold.class);
        assertEquals(0, touched);
    }
    @Test public void allProductionOwnersCanLinkBeforeDataExists() {
        int first = PredrawLinkR35.link(() -> false);
        assertTrue(first >= 30);
        assertEquals(first,PredrawLinkR35.link(() -> false));
    }
    @Test public void yieldsBetweenClassesAndDoesNotClearInterrupt() {
        AtomicInteger calls = new AtomicInteger();
        assertEquals(4,PredrawLinkR35.link(() -> calls.getAndIncrement() >= 4));
        assertEquals(0,PredrawLinkR35.link(() -> true));
        try {
            Thread.currentThread().interrupt();
            assertEquals(0,PredrawLinkR35.link(() -> false));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        assertTrue(PredrawLinkR35.link(() -> false)>4);
    }
}
