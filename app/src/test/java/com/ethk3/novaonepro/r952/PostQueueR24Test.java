package com.ethk3.novaonepro.r952;
import org.junit.Test;
import static org.junit.Assert.*;
public class PostQueueR24Test {
    @Test public void separateSourcesHaveTheirOwnNaturalKey(){
        String[] names={"R952","R958","BOUND","PROBE","MATRIX","OUTBOX","ROLLING","BRIDGE"};
        for(int i=0;i<names.length;i++){
            String sql=PostQueueR24.query(i,false);
            assertTrue(sql.contains("SELECT '"+names[i]+"'"));
            assertTrue(sql.contains("r.terminal=t.settlement_hash"));
            assertTrue(sql.contains("r.candidate=p.candidate"));
            assertTrue(sql.contains("p.target DESC"));
            assertTrue(PostQueueR24.query(i,true).contains("p.target ASC"));
        }
    }
    @Test public void retryIsPerKeyAndBounded(){
        assertEquals(1000,PostQueueR24.delay(1));
        assertEquals(2000,PostQueueR24.delay(2));
        assertEquals(300000,PostQueueR24.delay(55));
        assertEquals(300000,PostQueueR24.delay(Integer.MAX_VALUE));
    }
}
