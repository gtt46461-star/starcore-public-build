package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock;
import org.junit.Test;
import static org.junit.Assert.*;

public final class HistoryTurn35Test {
    @Test public void elapsedTimeNeverUsesWallMinuteZeroInsteadOfTheDrawCalendar() {
        long p=StageClock.due("202612280530");
        assertEquals(0L,AutoFetchService.historyDelayR35(0L));
        assertEquals(0L,AutoFetchService.historyDelayR35(p-18001));
        assertEquals(23000L,AutoFetchService.historyDelayR35(p-18000));
        assertEquals(6896L,AutoFetchService.historyDelayR35(p-1896));
        assertEquals(5215L,AutoFetchService.historyDelayR35(p-215));
        assertEquals(5000L,AutoFetchService.historyDelayR35(p));
        assertEquals(1001L,AutoFetchService.historyDelayR35(p+3999));
        assertEquals(1L,AutoFetchService.historyDelayR35(p+4999));
        assertEquals(0L,AutoFetchService.historyDelayR35(p+5000));
        assertEquals(0L,AutoFetchService.historyDelayR35(p+41999));
    }

    @Test public void aLateCallbackGetsAnotherBoundedWindowAndHistoryProgressRemainsPossible(){
        long p=StageClock.due("202612281440");
        long allowed=0;
        for(int ms=-60000;ms<60000;ms++){
            long now=p+ms;
            long delay=AutoFetchService.historyDelayR35(now);
            if(delay==0){
                allowed++;
                assertTrue(StageClock.elapsedInMinute(now)>=5000);
                assertTrue(StageClock.elapsedInMinute(now)<42000);
            }else{
                assertTrue(delay>0 && delay<=23000);
                assertEquals(5000,StageClock.elapsedInMinute(now+delay));
                assertEquals(0,AutoFetchService.historyDelayR35(now+delay));
            }
        }
        assertEquals(74000L,allowed);
        long due=p-3993+AutoFetchService.historyDelayR35(p-3993);
        assertEquals(p+5000,due);
        assertEquals(p+65000,due+55555+AutoFetchService.historyDelayR35(due+55555));
    }
}
