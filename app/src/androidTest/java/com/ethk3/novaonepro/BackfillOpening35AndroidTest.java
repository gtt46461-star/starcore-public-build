package com.ethk3.novaonepro;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** Observe the actual post to the background owner, never dispatch an HTTP call. */
public final class BackfillOpening35AndroidTest {
    private static final class Capture extends Handler {
        long delay=-1;
        int posts;
        Runnable callback;
        Capture(){super(Looper.getMainLooper());}
        @Override public boolean sendMessageAtTime(Message message,long at){
            delay=Math.max(0L,at-SystemClock.uptimeMillis());
            callback=message.getCallback();
            posts++;
            return true;
        }
    }
    private static void field(AutoFetchService service,String name,Object value) throws Exception {
        var f=AutoFetchService.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(service,value);
    }
    private static void reset(AutoFetchService service,long generation) throws Exception {
        var start=AutoFetchService.class.getDeclaredMethod("resetServiceLoopsR341",long.class);
        start.setAccessible(true);
        start.invoke(service,generation);
    }
    @Test public void startupForceCannotSpendTheHonestOpeningOnHistory() throws Exception {
        var work=new FutureTask<Void>(()->{
            var service=new AutoFetchService();
            var captured=new Capture();
            var app=InstrumentationRegistry.getInstrumentation().getTargetContext();
            DbStore store=new DbStore(app);
            try{
                field(service,"running",true);
                field(service,"backfillHandler",captured);
                field(service,"store",store);
                field(service,"apiClient",new ApiClient(store));
                reset(service,852L);
                var post=AutoFetchService.class.getDeclaredMethod("postBackfillCheck",boolean.class,String.class);
                post.setAccessible(true);
                long phase=StageClock.elapsedInMinute(System.currentTimeMillis());
                if(phase>=2000L&&phase<56000L) Thread.sleep(56000L-phase);
                long start=System.currentTimeMillis();
                phase=StageClock.elapsedInMinute(start);
                assertTrue("fixture outside opening: "+phase,phase<3000L||phase>=55000L);
                post.invoke(service,true,"forced page");
                long passed=System.currentTimeMillis()-start;
                assertEquals(1,captured.posts);
                assertNotNull(captured.callback);
                long due=(phase>=55000L?60000L:0L)+5000L-phase;
                System.out.println("R35_BACKFILL_OPEN phase="+phase+" due="+due+" posted="+captured.delay+" submitMs="+passed);
                assertTrue("forced history was posted into the protected opening",captured.delay+passed+25L>=due);
                assertTrue("missing retry after the opening",captured.delay<=due+1000L);
                var first=captured.callback;
                assertTrue("time remaining for rechecking the claimed ticket",due-passed>1000L);
                first.run();
                assertEquals("claimed during protected time, must requeue",2,captured.posts);
                assertTrue(captured.delay>0L);
                assertNotSame(first,captured.callback);
                first.run();
                assertEquals("duplicate invocation",2,captured.posts);
                var previous=captured.callback;
                reset(service,853L);
                field(service,"apiClient",null);
                previous.run();
                assertEquals("stale owner callback",2,captured.posts);
            }finally{field(service,"running",false);store.close();}
            return null;
        });
        new Thread(work,"r35-history-queue-test").start();
        work.get(150,TimeUnit.SECONDS);
    }
}
