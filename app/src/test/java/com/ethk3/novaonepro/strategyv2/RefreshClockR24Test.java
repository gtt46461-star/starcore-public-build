package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;

public final class RefreshClockR24Test {
    @Test public void roleChangeIsNeverDelayedToTheNextOrdinaryRefresh(){
        long b=3999L*SplitR27.BLOCK;
        for(int r=1;r<RuntimeR27.REFRESH_NEW_ROWS;r++){
            long pin=b-r;
            assertEquals(0,RefreshClockR24.pending(pin,b-1));
            assertEquals(1,RefreshClockR24.pending(pin,b));
            assertEquals(6,RefreshClockR24.pending(pin,b+5));
        }
        assertEquals(0,RefreshClockR24.pending(b,b));
        assertEquals(0,RefreshClockR24.pending(b,b-10));
    }
    @Test public void originalCadenceAndOverflowArePreservedAwayFromTheGrid(){
        for(long pin:new long[]{-3L*SplitR27.BLOCK,0,9000L*SplitR27.BLOCK}){
            assertEquals(0,RefreshClockR24.pending(pin,pin+RuntimeR27.REFRESH_NEW_ROWS-1));
            assertEquals(1,RefreshClockR24.pending(pin,pin+RuntimeR27.REFRESH_NEW_ROWS));
        }
        assertEquals(0,RefreshClockR24.pending(Long.MAX_VALUE-1,Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE,RefreshClockR24.pending(Long.MIN_VALUE,Long.MAX_VALUE));
    }
}
