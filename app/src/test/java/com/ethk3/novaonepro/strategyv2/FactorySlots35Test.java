package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.FactoryCapabilityExperimentR31.*;

public final class FactorySlots35Test {
    private static final String SOURCE="a".repeat(40);

    @Test public void cannotSkipAnIncompleteOrUnregisteredSlot() {
        try(var first=new Independent(SOURCE,0,0);var second=new Independent(SOURCE,0,1);
            var journal=new FactoryCapabilityExperimentR31(SOURCE)) {
            assertThrows(IllegalArgumentException.class,()->new Independent(SOURCE,0,120));
            assertThrows(IllegalArgumentException.class,()->new Independent(SOURCE,34,20));
            assertThrows(IllegalArgumentException.class,()->new Independent(SOURCE,0,-1));
            assertThrows(IllegalStateException.class,()->journal.acceptNext(second));
            assertThrows(IllegalStateException.class,()->journal.acceptNext(first));
            assertEquals(0,journal.nextSlot());
            assertFalse(journal.complete());
            assertNull(journal.pendingArtifact());
            assertEquals(0,journal.summary().get("completedTrials"));
            assertFalse((Boolean)journal.summary().get("realPermission"));
        }
    }
    @Test public void firstStepResumesOnlyForSameRegisteredSourceAndOrdinal() {
        try(var a=new Independent(SOURCE,34,7);var b=new Independent(SOURCE,34,7);
            var foreign=new Independent(SOURCE,37,7);var other=new Independent(SOURCE,34,8);
            var build=new Independent("c".repeat(40),34,7)) {
            a.advance();String saved=a.checkpoint();
            b.resume(saved);
            assertEquals(saved,b.checkpoint());
            assertFalse(b.finished());
            assertThrows(IllegalArgumentException.class,()->b.resume(saved));
            assertThrows(IllegalArgumentException.class,()->foreign.resume(saved));
            assertThrows(IllegalArgumentException.class,()->other.resume(saved));
            assertThrows(IllegalArgumentException.class,()->build.resume(saved));
            assertThrows(IllegalArgumentException.class,()->other.resume(saved+" "));
            assertThrows(IllegalArgumentException.class,()->FactoryCapabilityExperimentR31.restore(saved));
        }
    }
}
