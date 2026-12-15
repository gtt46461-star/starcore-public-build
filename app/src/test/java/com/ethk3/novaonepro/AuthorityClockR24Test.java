package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;

public class AuthorityClockR24Test {
    private static String reason(long w,long m){
        return ClaimRecoveryR24.freezeRefusalR24(100000,900000,100000+w,900000+m);
    }

    @Test public void explicitRefusalsAndExactBoundaries(){
        assertNull(reason(60000,60000));
        assertNull(reason(55000,55000));
        assertNull(reason(55000,56000));
        assertEquals("PIT_OPEN_WINDOW_EXHAUSTED",reason(54999,55000));
        assertEquals("PIT_OPEN_WINDOW_EXHAUSTED",reason(55000,54999));
        assertEquals("PIT_OPEN_WINDOW_EXHAUSTED",reason(5000,5000));
        assertEquals("PIT_CLOCK_DISAGREEMENT",reason(55000,56001));
        assertEquals("PIT_CLOCK_DISAGREEMENT",reason(56001,55000));
        assertEquals("PIT_BEFORE_OPEN",reason(60001,60000));
        assertEquals("PIT_BEFORE_OPEN",reason(60000,60001));
        assertEquals("PIT_CUTOFF_RESERVE",reason(4999,5000));
        assertEquals("PIT_DEADLINE",reason(-1,0));
        assertEquals("PIT_CLOCK_UNAVAILABLE",ClaimRecoveryR24.freezeRefusalR24(0,10,59999,60010));
        assertEquals("PIT_CLOCK_UNAVAILABLE",ClaimRecoveryR24.freezeRefusalR24(10,0,60010,59999));
    }

    @Test public void allowedSetStillNeedsBothOpenWindowsAndSkew(){
        for(long w=-1;w<=61000;w+=97)for(long m=-1;m<=61000;m+=101){
            boolean accepted=w>=55000&&m>=55000&&w<=60000&&m<=60000&&Math.abs(w-m)<=1000;
            assertEquals(accepted,reason(w,m)==null);
        }
    }
}
