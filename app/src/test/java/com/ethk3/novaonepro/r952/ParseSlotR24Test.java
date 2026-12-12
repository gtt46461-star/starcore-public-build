package com.ethk3.novaonepro.r952;

import org.junit.Test;
import static org.junit.Assert.*;

public final class ParseSlotR24Test {
    @Test public void replacementIsBoundedAndCannotDisplaceActiveReaders(){
        MemoryBudgetCP4 b=new MemoryBudgetCP4(4096);
        MemoryBudgetCP4.ParseSlotR24<String> first=new MemoryBudgetCP4.ParseSlotR24<>(String.class);
        MemoryBudgetCP4.ParseSlotR24<String> second=new MemoryBudgetCP4.ParseSlotR24<>(String.class);
        assertTrue(first.offer(b,"once",512));assertNull(second.get(b));
        assertTrue(first.offer(b,"twice",768));assertEquals(768,b.used());
        assertEquals("twice",first.get(b));
        assertFalse(first.offer(b,"too large",1025));assertNull(first.get(b));assertEquals(0,b.used());
        try(MemoryBudgetCP4.Lease active=b.acquire(3584)){
            assertFalse(first.offer(b,"large",768));
            assertTrue(second.offer(b,"small",512));assertEquals(4096,b.used());
            try(MemoryBudgetCP4.Lease extra=b.acquire(128)){
                assertNull(second.get(b));assertEquals(3712,b.used());
            }
            b.trimReusableR24();assertEquals(3584,b.used());
        }
        assertEquals(0,b.used());
    }
}
