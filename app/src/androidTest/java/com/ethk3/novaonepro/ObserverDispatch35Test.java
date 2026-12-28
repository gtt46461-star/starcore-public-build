package com.ethk3.novaonepro;

import java.io.File;
import java.nio.file.Files;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** The collector is called sequentially for a report. A completed get() must
 * not leave it competing with itself for the just-returned reader. */
public final class ObserverDispatch35Test {
    private final String id="f".repeat(64);
    private final File dir;
    public ObserverDispatch35Test()throws Exception{
        dir=Files.createTempDirectory("r35-dispatch").toFile().getCanonicalFile();
    }
    @Test public void serialCompletionsDoNotRejectTheNextReader()throws Exception {
        int count=10000,missing=0;
        AtomicInteger calls=new AtomicInteger();
        Set<Long> threads=ConcurrentHashMap.newKeySet();
        for(int i=0;i<count;i++){
            JSONObject one=new JSONObject();String value="result"+i;
            ReportJobJournalCP12.collectObservation(dir,id,one,"fast",()->{
                threads.add(Thread.currentThread().getId());
                calls.incrementAndGet();
                return value;
            });
            if("OBSERVATION_CAPACITY_WAIT".equals(one.getString("fast")))missing++;
            else assertEquals(value,one.getString("fast"));
        }
        System.out.println("SERIAL ownerCalls="+calls+" expected="+count+" capacityWait="+missing+" threads="+threads.size());
        assertEquals(0,missing);
        assertEquals(count,calls.get());
        assertTrue(threads.size()<=2);
    }
    @Test public void twoReportsHaveAtMostTwoOutstandingCallsAcrossEveryHandoff()throws Exception {
        AtomicInteger running=new AtomicInteger(),maximum=new AtomicInteger(),reads=new AtomicInteger();
        CountDownLatch start=new CountDownLatch(1);
        Callable<Integer> batch=()->{
            start.await();
            int missed=0;
            for(int i=0;i<5000;i++){
                String value=Thread.currentThread().getName()+i;
                JSONObject target=new JSONObject();
                ReportJobJournalCP12.collectObservation(dir,id,target,"next",()->{
                    int active=running.incrementAndGet();
                    try{
                        maximum.accumulateAndGet(active,Math::max);
                        reads.incrementAndGet();
                        return value;
                    }finally{running.decrementAndGet();}
                });
                String result=target.getString("next");
                if("OBSERVATION_CAPACITY_WAIT".equals(result))missed++;
                else assertEquals(value,result);
            }
            return missed;
        };
        FutureTask<Integer> first=new FutureTask<>(batch),second=new FutureTask<>(batch);
        new Thread(first,"reportA").start();new Thread(second,"reportB").start();
        start.countDown();
        int missing=first.get(5,TimeUnit.MINUTES)+second.get(5,TimeUnit.MINUTES);
        System.out.println("PAIRED ownerCalls="+reads+" expected=10000 capacityWait="+missing+" peak="+maximum);
        assertEquals(0,missing);
        assertEquals(10000,reads.get());
        assertTrue(maximum.get()<=2);
    }
    @Test public void callerInterruptionDoesNotFreeTheActualBlockedReader()throws Exception {
        CountDownLatch entered=new CountDownLatch(2),release=new CountDownLatch(1),interrupted=new CountDownLatch(2),exited=new CountDownLatch(2);
        AtomicInteger callers=new AtomicInteger(),extra=new AtomicInteger();
        Callable<String> blocked=()->{
            entered.countDown();
            try{
                for(;;){
                    try{release.await();break;}catch(InterruptedException ignored){interrupted.countDown();}
                }
                return "discarded";
            }finally{exited.countDown();}
        };
        Runnable collect=()->{
            try{ReportJobJournalCP12.collectObservation(dir,id,new JSONObject(),"blocked",blocked);}
            catch(Exception e){
                if(Thread.currentThread().isInterrupted()&&"REPORT_OBSERVATION_CANCELLED".equals(e.getMessage()))callers.incrementAndGet();
            }
        };
        Thread a=new Thread(collect),b=new Thread(collect);
        a.start();b.start();
        try{
            assertTrue(entered.await(4,TimeUnit.SECONDS));
            a.interrupt();b.interrupt();a.join(2000);b.join(2000);
            assertEquals(2,callers.get());assertTrue(interrupted.await(2,TimeUnit.SECONDS));
            for(int i=0;i<64;i++){
                JSONObject out=new JSONObject();
                ReportJobJournalCP12.collectObservation(dir,id,out,"extra",()->"wrong"+extra.incrementAndGet());
                assertEquals("OBSERVATION_CAPACITY_WAIT",out.getString("extra"));
            }
            assertEquals(0,extra.get());
            assertEquals(2L,exited.getCount());
        }finally{release.countDown();assertTrue(exited.await(2,TimeUnit.SECONDS));}
        JSONObject next=new JSONObject();
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
        do{
            ReportJobJournalCP12.collectObservation(dir,id,next,"recovered",()->"ready");
        }while(!"ready".equals(next.optString("recovered"))&&System.nanoTime()<end);
        assertEquals("ready",next.getString("recovered"));
        assertEquals(0,extra.get());
    }
}
