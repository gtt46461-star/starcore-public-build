package com.ethk3.novaonepro.r952;

import android.os.*;
import com.ethk3.novaonepro.*;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import static org.junit.Assert.*;

/** Drive the real liveness Runnable with the projection owner held. Intercept
 * only the DB boundary. No connection to a user or app database is opened. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection",
        shadows=LivenessOwner35Host.Projection.class)
@LooperMode(LooperMode.Mode.PAUSED)
public final class LivenessOwner35Host {
    static final List<String> writes=new CopyOnWriteArrayList<>();
    @Implements(value=DbStore.class,isInAndroidSdk=false)
    public static final class Projection {
        @Implementation public boolean trySetTelemetryStatesR77(Map<String,String> values){
            writes.add("business:"+Thread.currentThread().getName());return true;
        }
        @Implementation public void setStates(Map<String,String> values){
            writes.add((values.containsKey("r919_background_capability_at")?"capability:":"other:")
                    +Thread.currentThread().getName());
        }
        @Implementation public void setState(String key,String value){writes.add("error:"+key);}
    }
    static final class Held extends Handler {
        boolean reject;
        final List<Runnable> callbacks=new ArrayList<>();
        long due;
        Held(){super(Looper.getMainLooper());}
        @Override public boolean sendMessageAtTime(Message msg,long at){
            if(reject)return false;
            callbacks.add(msg.getCallback());due=at;return true;
        }
    }
    private final Held liveness=new Held(), projection=new Held();
    private HandlerThread background;
    private AutoFetchService service;
    private Runnable pulse;
    private Field field(String key)throws Exception{
        var f=AutoFetchService.class.getDeclaredField(key);f.setAccessible(true);return f;
    }
    private void set(String key,Object value)throws Exception{field(key).set(service,value);}
    @Before public void start()throws Exception{
        writes.clear();
        assertTrue(BuildConfig.APPLICATION_ID.endsWith(".inspection"));
        service=Robolectric.buildService(AutoFetchService.class).get();
        background=new HandlerThread("test-queued-capability");background.start();
        set("running",true);set("runtimeGuardHandler",new Handler(Looper.getMainLooper()));
        set("analysisWatchdogThread",background);
        set("livenessHandlerR817",liveness);
        set("backfillHandler",projection);
        set("store",Shadow.newInstanceOf(DbStore.class));
        pulse=(Runnable)field("lightweightHeartbeatLoopR817").get(service);
    }
    @After public void stop()throws Exception{
        if(service!=null)set("running",false);
        if(background!=null){background.quit();background.join(5000);assertFalse(background.isAlive());}
    }
    private void drain()throws Exception{
        var handler=new Handler(background.getLooper());
        for(Runnable task:projection.callbacks){
            var future=new FutureTask<Void>(task,null);
            assertTrue(handler.post(future));future.get(10,TimeUnit.SECONDS);
        }
        projection.callbacks.clear();
    }
    @Test public void blockedProjectionCannotDelayHeartbeatOrQueueDuplicates()throws Exception{
        pulse.run();
        assertTrue("pulse executed database work "+writes,writes.isEmpty());
        assertEquals(1,projection.callbacks.size());
        assertTrue(new ServiceHeartbeatStore(service).getHeartbeatAt()>0);
        for(int i=0;i<4;i++){set("lastB13ServicePulseAtR817",0L);pulse.run();}
        assertEquals(1,projection.callbacks.size());
        assertTrue(writes.isEmpty());
        drain();
        assertEquals(List.of("business:test-queued-capability","capability:test-queued-capability"),writes);
    }
    @Test public void heartbeatDeadlineFitsInsideExistingFiveSecondFreshnessWindow(){
        long start=SystemClock.uptimeMillis();
        pulse.run();
        assertEquals(List.of(pulse),liveness.callbacks);
        assertTrue("delay="+(liveness.due-start),liveness.due>start&&liveness.due-start<=3000);
        assertTrue(new ServiceHeartbeatStore(service).getHeartbeatAt()>0);
    }
    @Test public void rejectedPostMustRetryOnTheNextPulse()throws Exception{
        projection.reject=true;pulse.run();
        assertTrue(writes.isEmpty());assertTrue(projection.callbacks.isEmpty());
        projection.reject=false;pulse.run();
        assertEquals(1,projection.callbacks.size());
        drain();assertEquals(2,writes.size());
    }
    @Test public void stoppedOrReplacedServiceCannotProjectAStaleSnapshot()throws Exception{
        pulse.run();set("fetchGenerationR31",1L);drain();
        assertTrue(writes.isEmpty());
        set("running",false);liveness.callbacks.clear();
        pulse.run();assertTrue(liveness.callbacks.isEmpty());assertTrue(writes.isEmpty());
    }
    @Test public void aUserStopInvalidatesAlreadyQueuedWorkAndCannotRearm()throws Exception{
        pulse.run();assertEquals(1,projection.callbacks.size());
        set("userRequestedStopV5",true);
        drain();assertTrue(writes.isEmpty());
        liveness.callbacks.clear();
        pulse.run();
        assertTrue(projection.callbacks.isEmpty());assertTrue(liveness.callbacks.isEmpty());
    }
    @Test public void replacingTheStoreOrWorkerRejectsTheOldCapability()throws Exception{
        pulse.run();assertEquals(1,projection.callbacks.size());
        set("store",Shadow.newInstanceOf(DbStore.class));
        drain();assertTrue(writes.isEmpty());
        set("lastB13ServicePulseAtR817",0L);
        pulse.run();assertEquals(1,projection.callbacks.size());
        set("backfillHandler",new Held());drain();assertTrue(writes.isEmpty());
    }
    @Test public void completionDoesNotTurnTheSlowProjectionIntoAPerPulseWrite()throws Exception{
        pulse.run();drain();assertEquals(2,writes.size());
        for(int k=0;k<6;k++)pulse.run();
        assertTrue(projection.callbacks.isEmpty());
        assertEquals(7,liveness.callbacks.size());
        assertEquals(2,writes.size());
    }
}
