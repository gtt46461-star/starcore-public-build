package com.ethk3.novaonepro;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public final class V20TailR24Test {
    @Test public void originalJournalOrderAndAllDeclarationsArePreserved() throws Exception {
        String[] first=V20TailR24.tables();
        assertEquals(16,new HashSet<>(Arrays.asList(first)).size());
        first[0]="mutated";
        assertEquals("pre_draw_feature",V20TailR24.tables()[0]);
        StringBuilder text=new StringBuilder();
        for(String table:V20TailR24.tables())text.append(table).append('\n');
        Set<String> columns=new HashSet<>();
        V20TailR24.visit((name,type)->{
            assertTrue(columns.add(name.toLowerCase(Locale.ROOT)));
            text.append(name).append(' ').append(type).append('\n');
        });
        assertEquals(155,columns.size());
        StringBuilder hex=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8)))
            hex.append(String.format(Locale.ROOT,"%02x",b&255));
        assertEquals("94d413b20396006b70c41d9454614d5cea733e2080f18fe5fd0948b70a352c9b",hex.toString());
    }

    @Test public void earlierLayoutsKeepTypesOrderDefaultsAndUnsupportedSyntax() {
        String previous="_id INTEGER PRIMARY KEY, POSITION TEXT DEFAULT 93";
        ColdColumnsR24 plan=new ColdColumnsR24();
        plan.add("pre_draw_feature","target_issue","target_issue INTEGER DEFAULT 47");
        V20TailR24.pristine(plan);
        assertEquals(previous,plan.expand("pre_draw_feature",previous));
        plan.collecting=false;
        assertThrows(IllegalStateException.class,()->V20TailR24.pristine(plan));
        String ddl=plan.expand("pre_draw_feature",previous);
        assertTrue(ddl.startsWith(previous+", target_issue INTEGER DEFAULT 47, state_key TEXT, number INTEGER DEFAULT 0"));
        assertFalse(ddl.contains(", position "));
        assertEquals(previous,plan.expand("unregistered_table",previous));
        String custom="key TEXT CHECK(key IN ('a','b'))";
        assertEquals(custom,plan.expand("pre_draw_feature",custom));
        assertTrue(V20TailR24.GENERIC_BODY.startsWith("_id INTEGER PRIMARY KEY AUTOINCREMENT,record_key TEXT UNIQUE,"));
        assertEquals(164,V20TailR24.GENERIC_BODY.split(",",-1).length);
    }
}
