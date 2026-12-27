package com.ethk3.novaonepro.r952;

import android.app.AlarmManager;
import android.content.*;
import android.os.*;
import com.ethk3.novaonepro.*;
import java.lang.reflect.Field;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** A bound Service and real HandlerThreads, isolated from the installed package.
 * Do not call onCreate here: hold initialization at the point of task removal. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public final class TaskRemoval35Host {
    private AutoFetchService service;
    private HandlerThread pulse,guard;
    private Handler fallback,owner;
    private Context app;
    private SharedPreferences prefs;
    private CountDownLatch release;
    private static Field field(String name)throws Exception{
        var f=AutoFetchService.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private void set(String name,Object value)throws Exception{field(name).set(service,value);}
    private static HandlerThread launch(String name){
        HandlerThread t=new HandlerThread(name);t.start();return t;
    }
    @Before public void setup()throws Exception{
        service=Robolectric.buildService(AutoFetchService.class).get();
        app=service.getApplicationContext();assertNotNull(app);
        assertSame(RuntimeEnvironment.getApplication(),app);assertTrue(BuildConfig.APPLICATION_ID.endsWith(".inspection"));
        prefs=app.getSharedPreferences("v20_service_runtime_light",Context.MODE_PRIVATE);
        new ServiceHeartbeatStore(app).setUserEnabled(true);
        assertTrue(prefs.getBoolean("user_enabled",false));
        pulse=launch("fixture-pulse");fallback=new Handler(pulse.getLooper());
        guard=launch("fixture-guard");owner=new Handler(guard.getLooper());
        set("livenessHandlerR817",fallback);
        release=new CountDownLatch(1);
    }
    @After public void close()throws Exception{
        if(release!=null)release.countDown();
        for(HandlerThread t:new HandlerThread[]{pulse,guard}){
            if(t!=null){t.quitSafely();t.join(10000);assertFalse(t.isAlive());}
        }
    }
    private static void drain(Handler h)throws Exception{
        CountDownLatch done=new CountDownLatch(1);
        assertTrue(h.post(done::countDown));assertTrue(done.await(20,TimeUnit.SECONDS));
    }
    private void block(Handler h)throws Exception{
        CountDownLatch gate=new CountDownLatch(1);
        assertTrue(h.post(()->{gate.countDown();
            try{assertTrue(release.await(30,TimeUnit.SECONDS));}catch(InterruptedException stop){throw new AssertionError(stop);}
        }));
        assertTrue(gate.await(15,TimeUnit.SECONDS));
    }
    private void removed(){service.onTaskRemoved(new Intent(Intent.ACTION_MAIN));}
    private void finished()throws Exception{
        var pending=(java.util.concurrent.atomic.AtomicReference<?>)field("removalR35").get(service);
        long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
        while(pending.get()!=null&&System.nanoTime()<limit)Thread.sleep(10);
        assertNull("recovery never completed",pending.get());
    }
    private void armed()throws Exception{
        long stop=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(!prefs.contains("alarm_schedule_reason")&&System.nanoTime()<stop)Thread.sleep(15);

        finished();
        assertTrue("missing task-removal receipt",prefs.getLong("last_task_removed_at",0)>0);
        assertEquals("R924_TASK_REMOVED",prefs.getString("alarm_schedule_reason",""));
        assertTrue("no watchdog alarm",!Shadows.shadowOf(app.getSystemService(AlarmManager.class)).getScheduledAlarms().isEmpty());
        System.out.println("R35_BACKGROUND_REARM "+prefs.getString("alarm_status","")+" trigger="+prefs.getLong("alarm_trigger_at",0));
    }
    @Test public void removedWhileInitializationIsStillBlocked()throws Exception{
        set("runtimeInitializationRunning",true);
        block(fallback);removed();
        assertFalse("main looper must not write",prefs.contains("last_task_removed_at"));
        release.countDown();drain(fallback);armed();
        assertFalse(field("running").getBoolean(service));
    }
    @Test public void deadGuardCannotDropAnEnabledRecovery()throws Exception{
        guard.quitSafely();guard.join(10000);assertFalse(guard.isAlive());
        set("running",true);set("runtimeGuardHandler",owner);
        removed();drain(fallback);armed();
    }
    @Test public void disableWhileQueuedMustNotReviveTheOwner()throws Exception{
        block(fallback);removed();new ServiceHeartbeatStore(app).setUserEnabled(false);
        release.countDown();drain(fallback);finished();
        assertFalse(prefs.contains("alarm_schedule_reason"));assertFalse(prefs.contains("last_task_removed_at"));
        assertFalse(new ServiceHeartbeatStore(app).isUserEnabled());
    }
    @Test public void oneBlockedHandlerGetsOnlyOneRequest()throws Exception{
        AtomicInteger count=new AtomicInteger();
        var measured=new Handler(guard.getLooper()){
            @Override public boolean sendMessageAtTime(Message message,long at){
                count.incrementAndGet();return super.sendMessageAtTime(message,at);
            }
        };
        set("running",true);set("runtimeGuardHandler",measured);
        block(owner);
        try{for(int i=0;i<256;i++)removed();}
        finally{set("userRequestedStopV5",true);release.countDown();drain(owner);drain(fallback);}
        assertEquals(1,count.get());
        assertFalse(prefs.contains("alarm_schedule_reason"));assertFalse(prefs.contains("last_task_removed_at"));
    }
    @Test public void acceptedButBlockedGuardIsRescuedOnlyOnce()throws Exception{
        set("running",true);set("runtimeGuardHandler",owner);
        block(owner);
        try{
            removed();
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(1200));
            drain(fallback);armed();
            long first=prefs.getLong("last_task_removed_at",0);
            assertTrue(guard.isAlive());assertSame(owner,field("runtimeGuardHandler").get(service));
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1));
            release.countDown();drain(owner);
            assertEquals(first,prefs.getLong("last_task_removed_at",0));
        }finally{release.countDown();}
    }
    @Test public void previousFetchSessionCannotRearmANewerSession()throws Exception{
        set("running",true);set("runtimeGuardHandler",owner);
        block(owner);removed();set("fetchGenerationR31",1L);
        release.countDown();drain(owner);drain(fallback);finished();
        assertFalse(prefs.contains("last_task_removed_at"));
        assertFalse(prefs.contains("alarm_schedule_reason"));
    }
    private void replayFromStartupOwner()throws Exception{
        var replay=AutoFetchService.class.getDeclaredMethod("replayPendingStartAfterInitR32");
        replay.setAccessible(true);
        FutureTask<Void> run=new FutureTask<>(()->{replay.invoke(service);return null;});
        assertTrue(fallback.post(run));run.get(15,TimeUnit.SECONDS);
    }
    @Test public void deadCommandOwnerIsReplacedBeforeTheOriginalPendingStartIsConsumed()throws Exception{
        set("runtimeGuardHandler",owner);set("runtimeGuardThread",guard);
        guard.quitSafely();guard.join(10000);assertFalse(guard.isAlive());
        set("runtimeInitialized",true);set("running",true);
        set("pendingStartAction",AppConfig.ACTION_SERVICE_START);set("pendingStartId",73);
        try{
            replayFromStartupOwner();
            Handler handler=(Handler)field("runtimeGuardHandler").get(service);
            assertNotSame("submitted into the exited guard",owner,handler);
            drain(handler);drain(handler);
            assertTrue(handler.getLooper().getThread().isAlive());
            assertSame(handler.getLooper().getThread(),field("runtimeGuardThread").get(service));
            assertEquals(73,prefs.getInt("r341_service_android_start_id",-1));
            assertEquals(AppConfig.ACTION_SERVICE_START,prefs.getString("on_start_command_reason",""));
            assertEquals("onStartCommand",prefs.getString("alarm_schedule_reason",""));
            replayFromStartupOwner();drain(handler);
            assertSame(handler,field("runtimeGuardHandler").get(service));
        }finally{
            set("running",false);set("userRequestedStopV5",true);
            var replacement=(HandlerThread)field("runtimeGuardThread").get(service);
            if(replacement!=guard){replacement.quitSafely();replacement.join(10000);assertFalse(replacement.isAlive());}
        }
    }
    @Test public void lateReplayAfterStopNeverCreatesAReplacementOrAWatchdog()throws Exception{
        set("runtimeGuardHandler",owner);set("runtimeGuardThread",guard);
        guard.quitSafely();guard.join(10000);
        set("runtimeInitialized",true);set("pendingStartId",75);
        new ServiceHeartbeatStore(app).setUserEnabled(false);
        replayFromStartupOwner();
        assertSame(guard,field("runtimeGuardThread").get(service));assertFalse(guard.isAlive());
        assertFalse(new ServiceHeartbeatStore(app).isUserEnabled());assertFalse(prefs.contains("alarm_schedule_reason"));
        assertFalse(prefs.contains("r341_service_android_start_id"));
    }
    @Test public void stickyRedeliveryReachesOneReplacementCommandQueue()throws Exception{
        set("runtimeGuardHandler",owner);set("runtimeGuardThread",guard);
        guard.quitSafely();guard.join(10000);assertFalse(guard.isAlive());
        set("runtimeInitialized",true);set("running",true);set("startupInitHandler",fallback);
        try{
            block(fallback);
            assertEquals(android.app.Service.START_STICKY,service.onStartCommand(null,0,84));
            assertFalse(prefs.contains("on_start_command_at"));
            release.countDown();drain(fallback);
            Handler next=(Handler)field("runtimeGuardHandler").get(service);
            assertNotSame(owner,next);drain(next);
            assertEquals(84,prefs.getInt("r341_service_android_start_id",-1));
            assertEquals("ANDROID_STICKY_REDELIVERY",prefs.getString("r341_service_start_source",""));
            assertEquals("onStartCommand",prefs.getString("alarm_schedule_reason",""));
        }finally{
            release.countDown();set("running",false);set("userRequestedStopV5",true);drain(fallback);
            var replacement=(HandlerThread)field("runtimeGuardThread").get(service);
            if(replacement!=guard){replacement.quitSafely();replacement.join(10000);assertFalse(replacement.isAlive());}
        }
    }
}
