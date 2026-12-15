package com.ethk3.novaonepro;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class LifecycleCatalogR24Test {
    private static String table(String suffix) {
        return "CREATE TABLE IF NOT EXISTS r31_gc_probe_" + suffix + "(x INTEGER PRIMARY KEY)";
    }

    @Test public void aLargeCompositeCatalogRetainsOrderedUnitsAndClosedInputLimits() {
        String[] definitions = new String[272];
        for (int n = 0; n < definitions.length; ++n) definitions[n] = table(String.valueOf(n));
        String[] core = Arrays.copyOfRange(definitions, 0, 64);
        String[] guards = Arrays.copyOfRange(definitions, 64, 203);
        String[] tail = Arrays.copyOfRange(definitions, 203, 271);
        var result = LifecycleSchemaR31.orderedCatalogR24(core, guards, tail);
        assertEquals(271, result.size());
        for (int i = 0; i < result.size(); ++i) {
            assertEquals("r31_gc_probe_" + i, result.get(i).name);
            assertEquals("OBJECT:r31_gc_probe_" + i + ":" +
                    V51ChecksumEngine.sha256(LifecycleSchemaR31.canonical(definitions[i])), result.get(i).unit);
        }
        var small = LifecycleSchemaR31.orderedCatalogR24(core, new String[0], tail);
        assertEquals(132, small.size());
        assertEquals(256, LifecycleSchemaR31.definitions(Arrays.copyOf(definitions, 256)).size());
        for (int i = 0; i < 3; ++i) {
            String[][] sections = {core, guards, tail};
            sections[i] = Arrays.copyOf(definitions, 257);
            assertEquals("R31_LIFECYCLE_OBJECT_BOUND",
                    assertThrows(IllegalArgumentException.class, () -> LifecycleSchemaR31.orderedCatalogR24(
                            sections[0], sections[1], sections[2])).getMessage());
        }
    }

    @Test public void conflictsAcrossIndividuallyValidGroupsAreRejected() {
        String[] core = {table("owner")};
        String[] guards = {table("g")};
        for (String alias : new String[] {"owner", "OWNER", "g", "G"}) {
            assertEquals("R31_LIFECYCLE_DUPLICATE_OBJECT", assertThrows(IllegalArgumentException.class,
                    () -> LifecycleSchemaR31.orderedCatalogR24(core, guards, new String[]{table(alias)})).getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> LifecycleSchemaR31.orderedCatalogR24(
                core, guards, new String[]{"CREATE TABLE IF NOT EXISTS trades(x TEXT)"}));
        assertThrows(IllegalArgumentException.class, () -> LifecycleSchemaR31.orderedCatalogR24(
                core, new String[]{"DROP TABLE r31_gc_probe_owner"}, guards));
        String[] empty = {};
        assertThrows(IllegalArgumentException.class, () -> LifecycleSchemaR31.orderedCatalogR24(empty, empty, guards));
        assertThrows(IllegalArgumentException.class, () -> LifecycleSchemaR31.orderedCatalogR24(core, empty, empty));
    }

    @Test public void parsedInputsCannotPinASupersededGuardOrLeakMutableResults() {
        String[] core = {table("a")}, refs = {table("b")}, policies = {table("c")};
        var first = LifecycleSchemaR31.orderedCatalogR24(core, refs, policies);
        String unit = first.get(1).unit;
        refs[0] = table("b").replace("INTEGER PRIMARY KEY", "TEXT PRIMARY KEY");
        var revised = LifecycleSchemaR31.orderedCatalogR24(core, refs, policies);
        assertNotEquals(unit, revised.get(1).unit);
        assertEquals(unit, first.get(1).unit);
        revised.clear();
        assertEquals(3, LifecycleSchemaR31.orderedCatalogR24(core, refs, policies).size());
        refs[0] = table("d");
        assertEquals("r31_gc_probe_d", LifecycleSchemaR31.orderedCatalogR24(core, refs, policies).get(1).name);
        refs[0] = "DROP TABLE trades";
        assertThrows(IllegalArgumentException.class, () -> LifecycleSchemaR31.orderedCatalogR24(core, refs, policies));
    }
}
