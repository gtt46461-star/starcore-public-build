package com.ethk3.novaonepro;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** Block only a disposable Looper. The actual IO owner and the UI remain responsive. */
public final class MainQueueProbe35AndroidTest {
    private static final class Local extends ContextWrapper {
        final String prefix;
        Local(Context app,String prefix){super(app);this.prefix=prefix;}
        @Override public Context getApplicationContext(){return this;}
        @Override public SharedPreferences getSharedPreferences(String name,int mode){
            return super.getSharedPreferences(prefix+name,mode);
        }
    }

    @Test public void delayedOwnerPublishesOneRecoveryStackAndTheSameFirstObservation() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        Local app=new Local(context,"probe35-"+UUID.randomUUID()+"-");
        HandlerThread owner=new HandlerThread("probe35-disposable");
        CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1),drained=new CountDownLatch(1);
        owner.start();
        try {
            Handler queue=new Handler(owner.getLooper());
            assertTrue(queue.post(()->{
                entered.countDown();
                try{release.await(45,TimeUnit.SECONDS);}
                catch(InterruptedException ex){Thread.currentThread().interrupt();}
            }));
            assertTrue(entered.await(10,TimeUnit.SECONDS));
            int[] observed={0};
            LifecycleHealthR963.MainQueueProbe probe=new LifecycleHealthR963.MainQueueProbe(
                    queue::post,SystemClock::uptimeMillis,(at,ms,trace)->{
                        observed[0]++;
                        LifecycleHealthR963.recordDelay(app,at,ms,trace);
                    });
            probe.sample();
            assertTrue(queue.post(drained::countDown));
            SystemClock.sleep(4100);
            probe.sample();probe.sample();
            assertEquals(1,observed[0]);
            assertEquals(1L,drained.getCount());
            SharedPreferences p=app.getSharedPreferences("r963_lifecycle_health",0);
            long first=p.getLong("stall_at",0),minimum=p.getLong("stall_ms",0);
            assertTrue(first>0 && minimum>=4000);
            assertTrue(LifecycleHealthR963.summary(app).contains("stackUnavailableWhileBlocked=1"));
            release.countDown();
            assertTrue(drained.await(10,TimeUnit.SECONDS));
            probe.sample();
            assertEquals(2,observed[0]);
            String read=LifecycleHealthR963.summary(new Local(context,app.prefix));
            assertTrue(read.contains("mainStallAt="+first+"|"));
            assertTrue(p.getLong("stall_ms",0)>=minimum);
            assertTrue(read.contains("stackAtRecoveryOnly=1"));
            assertTrue(read.contains("MainQueueProbe$Ping.run"));
            assertFalse(read.contains("MAIN_CALLBACK_PENDING"));
            assertEquals(ReleaseManifestR926.VERSION_NAME,p.getString("stall_version",""));
        } finally {
            release.countDown();
            owner.quitSafely();owner.join(10000);
            assertFalse(owner.isAlive());
        }
    }
}
