package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class KeepCensusR24Test {
    @Test public void everyProtectedSourceRequiresItsExactOwnArchiveAndOriginalOrder() {
        List<String> wanted = new ArrayList<>();
        List<String> names = new ArrayList<>(ResearchRetentionR30.PROTECTED_TABLES);
        for (String name : names) {
            String copy = "r30_keep_" + name;
            Set<String> tables = new HashSet<>();
            tables.add(name);
            tables.add(copy.toUpperCase(Locale.ROOT));
            tables.add("r30_keep_unrelated");
            assertEquals(0, KeepArchiveRetirementR31.guardsForTablesR24(tables).length);
            tables.remove(name);
            tables.add(copy);
            tables.add(name.toUpperCase(Locale.ROOT));
            assertEquals(0, KeepArchiveRetirementR31.guardsForTablesR24(tables).length);
            tables.add(name);
            var result = KeepArchiveRetirementR31.guardsForTablesR24(tables);
            if (name.equals(KeepMismatchReferenceR31.SOURCE)) {
                assertEquals(0, result.length);
            } else {
                String ddl = KeepArchiveRetirementR31.guardDdl(name);
                assertArrayEquals(new String[]{ddl}, result);
                wanted.add(ddl);
            }
        }
        assertTrue(wanted.size() > 40);
        Collections.reverse(names);
        Set<String> reversed = new LinkedHashSet<>();
        for (String name : names) {
            reversed.add("r30_keep_" + name);
            reversed.add(name);
        }
        assertArrayEquals(wanted.toArray(new String[0]), KeepArchiveRetirementR31.guardsForTablesR24(reversed));
    }
}
