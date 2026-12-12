package com.ethk3.novaonepro.r952;
import org.junit.Test;
import static org.junit.Assert.*;
public class PostQueueR24Test {
    @Test public void retryIsPerKeyAndBounded(){
        assertEquals(1000,PostQueueR24.delay(1));
        assertEquals(2000,PostQueueR24.delay(2));
        assertEquals(300000,PostQueueR24.delay(55));
        assertEquals(300000,PostQueueR24.delay(Integer.MAX_VALUE));
    }
}
