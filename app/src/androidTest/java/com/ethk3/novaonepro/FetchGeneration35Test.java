package com.ethk3.novaonepro;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** Deterministically pause a real posted ticket exactly between claim() and work.run(). */
public final class FetchGeneration35Test {
    private static Field field(Object o,String name)throws Exception{
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f;
    }
    static Object get(Object o,String name)throws Exception{return field(o,name).get(o);}
    static void set(Object o,String name,Object value)throws Exception{field(o,name).set(o,value);}
    static Method method(Object o,String name,Class<?>...types)throws Exception{
        Method m=o.getClass().getDeclaredMethod(name,types);m.setAccessible(true);return m;
    }
    private static Runnable take(AutoFetchService service,ServiceLoopTicketR341 owner)throws Exception{
        method(service,"postFetchNow").invoke(service);
        Object ticket=get(owner,"pending");
        assertNotNull(ticket);
        assertEquals(Boolean.TRUE,method(owner,"claim",ticket.getClass()).invoke(owner,ticket));
        assertNull(get(owner,"pending"));
        return (Runnable)get(ticket,"work");
    }
    @Test public void lateRoundStaysInHistoryAndCannotSetBackoffForTheNewSession(){
        var c=new AutoFetchService.PollCadenceR31();
        c.beginSession(1000);c.wake(1000);
        var old=c.beginRoundClocks(17);
        c.endSession(1030);c.beginSession(1200);
        c.wake(1200);
        c.finishRoundR342("current","DRAW_INGEST_RETURNED",1250,1,1,1,1);
        String active=c.overrunReasonR342();
        c.retainRound(old,"old","KEY_NOT_READY",2800);
        c.finishRoundR342("old","KEY_NOT_READY",3000,4,4,3,2,false);
        var snapshot=c.snapshot();
        assertEquals("current",snapshot.get("lastTarget"));
        assertEquals(active,c.overrunReasonR342());
        assertEquals(1L,((java.util.Map<?,?>)snapshot.get("roundOutcomes")).get("KEY_NOT_READY"));
        assertEquals(1L,((java.util.Map<?,?>)snapshot.get("durableRoundCountsR344")).get("observed"));
        assertEquals(17L,((java.util.Map<?,?>)((java.util.List<?>)snapshot.get("recentRoundClocks")).get(0)).get("generation"));
        System.out.println("R35_GEN_HISTORY staleRetained=1 currentTarget=current reason="+active);
    }

    @Test public void claimedWakeCannotAdoptTheNextServiceGeneration()throws Exception{
        var service=new AutoFetchService();
        var owner=(ServiceLoopTicketR341)get(service,"fetchTicketR341");
        var cadence=(AutoFetchService.PollCadenceR31)get(service,"fetchCadenceR31");
        var reset=method(service,"resetServiceLoopsR341",long.class);
        var lane=new HandlerThread("r35-claim-handoff");
        var entered=new CountDownLatch(1);
        var resume=new CountDownLatch(1);
        lane.start();
        Handler h=new Handler(lane.getLooper());
        try{
            assertTrue(h.post(()->{
                entered.countDown();
                try{resume.await(60,TimeUnit.SECONDS);}
                catch(InterruptedException it){Thread.currentThread().interrupt();}
            }));
            assertTrue(entered.await(20,TimeUnit.SECONDS));
            set(service,"fetchHandler",h);
            // Block the network worker, not the wake. A legitimate wake still advances the clock.
            set(service,"fetchBusy",true);
            reset.invoke(service,71L);
            set(service,"running",true);
            cadence.beginSession(SystemClock.elapsedRealtime());
            Runnable old=take(service,owner);
            set(service,"running",false);
            set(service,"userRequestedStopV5",true);
            reset.invoke(service,72L);
            cadence.endSession(SystemClock.elapsedRealtime());
            method(service,"postFetchNow").invoke(service);
            assertNull(get(owner,"pending"));
            set(service,"userRequestedStopV5",false);
            reset.invoke(service,73L);
            cadence.beginSession(SystemClock.elapsedRealtime());
            set(service,"running",true);
            var before=cadence.snapshot();
            old.run();
            var after=cadence.snapshot();
            System.out.println("R35_CLAIM_PROBE old=71 current=73 wakes="+after.get("wakes")
                    +" posted="+(get(owner,"pending")!=null));
            assertEquals("old wake consumed a slot of the replacement",before.get("wakes"),after.get("wakes"));
            assertEquals(before.get("nextTargetElapsedMs"),after.get("nextTargetElapsedMs"));
            assertNull("old owner issued a new-generation request",get(owner,"pending"));
            Runnable replaced=take(service,owner);
            set(service,"fetchHandler",new Handler(lane.getLooper()));
            replaced.run();
            assertEquals("old lane is still dispatching",0L,cadence.snapshot().get("wakes"));
            assertNull(get(owner,"pending"));
            Runnable current=take(service,owner);
            current.run();
            assertEquals(1L,cadence.snapshot().get("wakes"));
            Object valid=get(owner,"pending");assertNotNull(valid);
            assertEquals(73L,get(valid,"generation"));
            set(service,"userRequestedStopV5",true);
            ((Runnable)valid).run();
            assertEquals("explicit stop must revoke even an already posted wake",1L,cadence.snapshot().get("wakes"));
            assertNull(get(owner,"pending"));
        }finally{
            set(service,"running",false);
            reset.invoke(service,74L);
            h.removeCallbacksAndMessages(null);
            resume.countDown();
            lane.quitSafely();
            lane.join(10000);
            assertFalse(lane.isAlive());
        }
    }
}
