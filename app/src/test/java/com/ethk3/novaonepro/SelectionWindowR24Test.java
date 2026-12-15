package com.ethk3.novaonepro;
import org.junit.Test;
import java.util.HashSet;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public final class SelectionWindowR24Test {
    static SelectionWindowR24.Key key(long generation){
        return new SelectionWindowR24.Key("G","base","target",generation,"request");
    }
    @Test public void coalescesOnlyIdenticalRequests(){
        var keys=new HashSet<SelectionWindowR24.Key>();
        assertTrue(keys.add(key(4)));
        assertFalse(keys.add(key(4)));
        assertTrue(keys.add(key(5)));
        assertTrue(keys.add(new SelectionWindowR24.Key("H","base","target",4,"request")));
        assertTrue(keys.add(new SelectionWindowR24.Key("G","base2","target",4,"request")));
        assertTrue(keys.add(new SelectionWindowR24.Key("G","base","target2",4,"request")));
        assertTrue(keys.add(new SelectionWindowR24.Key("G","base","target",4,"other")));
    }
    @Test public void noCrossDeviceEstimateRestartGapOrOverrun(){
        var b=new SelectionWindowR24.Budget();
        for(int i=50;i<=56;i++){b.observe(i,530,true);b.observe(i,5,true);}
        assertEquals(0,b.reserve(57));
        b.observe(57,932,true);
        assertEquals(1864,b.reserve(58));
        assertEquals(0,b.reserve(59));
        b.observe(58,20,false);assertEquals(0,b.reserve(59));
        for(int i=59;i<=66;i++)b.observe(i,90,true);
        assertEquals(1250,b.reserve(67));
        b.observe(68,90,true);assertEquals(0,b.reserve(69));
        for(int i=69;i<=76;i++)b.observe(i,90,true);
        b.observe(77,5001,true);assertEquals(0,b.reserve(78));
    }
    @Test public void noRollingFiveSecondsAndNoMixedBootOrWall(){
        var a=new SelectionWindowR24.Anchor("B","same",90000,90600,10600);
        assertEquals(13600,a.limit("B","same",90700,10700,150000,70000,1400,5000));
        assertEquals(13600,a.limit("B","same",93599,13599,150000,70000,1400,5000));
        assertEquals(0,a.limit("B","same",93600,13600,150000,70000,1400,5000));
        assertEquals(0,a.limit("B","other",90700,10700,150000,70000,1400,5000));
        assertEquals(0,a.limit("B","same",90700,10700,150000,70000,0,5000));
        assertEquals(0,a.limit("B","same",90700,10700,150000,70000,1400,59000));
        assertEquals(0,a.limit("B","same",90700,12500,150000,70000,1400,5000));
        assertEquals(0,a.limit("B","same",90700,10700,150001,70001,1400,5000));
        assertEquals(0,a.limit("B","same",90700,10700,150000,72000,1400,5000));
        assertEquals(0,a.limit("C","same",90700,10700,150000,70000,1400,5000));
    }
    @Test public void oneTimerOrReadyWinnerOrCancellation()throws Exception{
        var threads=Executors.newFixedThreadPool(3);
        try{
            for(int i=0;i<200;i++){
                var race=new SelectionWindowR24.Race(key(i),13000);
                assertFalse(race.win(true,13000));assertFalse(race.win(false,12999));
                var starts=new CyclicBarrier(3);var n=new AtomicInteger();
                Future<?> a=threads.submit(()->{starts.await();if(race.win(true,12999))n.incrementAndGet();return null;});
                Future<?> b=threads.submit(()->{starts.await();if(race.win(false,13000))n.incrementAndGet();return null;});
                Future<?> c=threads.submit(()->{starts.await();if(race.stop())n.incrementAndGet();return null;});
                a.get(5,TimeUnit.SECONDS);b.get(5,TimeUnit.SECONDS);c.get(5,TimeUnit.SECONDS);
                assertEquals(1,n.get());assertFalse(race.win(false,13001));assertFalse(race.stop());
            }
        }finally{threads.shutdownNow();}
    }
    @Test public void proofReturnedAtCutoffOrAfterCaptureCannotBeAdopted(){
        assertEquals(SelectionReceiptR24.VALID,SelectionReceiptR24.timing(93000,13000,12500,150000,92499,12499,93500));
        assertEquals("NO_TIMELY_RETURN",SelectionReceiptR24.timing(93000,13000,12500,150000,92500,12500,93500));
        assertEquals("NO_TIMELY_RETURN",SelectionReceiptR24.timing(93000,13000,12500,150000,92499,12499,92499));
        assertEquals("OUTSIDE_ORIGINAL_FIVE_SECONDS",SelectionReceiptR24.timing(97000,17000,17000,150000,95000,15000,97100));
        assertEquals("RETURN_CLOCK_CHANGED",SelectionReceiptR24.timing(93000,13000,12500,150000,92499,10000,93500));
    }
}
