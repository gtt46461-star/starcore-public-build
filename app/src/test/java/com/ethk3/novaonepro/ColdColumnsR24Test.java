package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ColdColumnsR24Test {
    @Test public void sqliteOrderAndFallback(){
        ColdColumnsR24 plan=new ColdColumnsR24();
        plan.add("t","A","A INTEGER DEFAULT 1");
        plan.add("t","bonus","bonus REAL DEFAULT 0.2");
        plan.add("t","BONUS","BONUS INTEGER DEFAULT 3");
        plan.add("t","next","next TEXT");
        plan.add("unsafe","x","x INTEGER CHECK (x>1)");
        String base="a INTEGER PRIMARY KEY, b TEXT NOT NULL, UNIQUE(a, b)";
        assertEquals(base,plan.expand("t",base));plan.collecting=false;
        assertEquals("a INTEGER PRIMARY KEY, b TEXT NOT NULL, bonus REAL DEFAULT 0.2, next TEXT, UNIQUE(a, b)",
                plan.expand("t",base));
        assertEquals(base,plan.expand("unsafe",base));
        assertEquals(base,plan.expand("u",base));
        String custom="id TEXT, x TEXT DEFAULT 'a,b'";
        assertEquals(custom,plan.expand("t",custom));
    }
}
