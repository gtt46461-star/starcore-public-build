package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.*;
import com.ethk3.novaonepro.AutoFetchService;
import com.ethk3.novaonepro.BuildConfig;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.shadows.ShadowNetworkCapabilities;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** A real Service callback, HandlerThread and poll owner. Hold the history
 * request slot throughout so this fixture cannot send an outside request. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public final class NetworkWake35Host {
    private HandlerThread thread;
    private Handler worker;
    private AutoFetchService service;
    private AutoFetchService.PollCadenceR31 cadence;
    private ConnectivityManager.NetworkCallback callback;
    private Network network;
    private AutoCloseable slot;
    private final CountDownLatch release=new CountDownLatch(1);
    private static Field field(String name)throws Exception{
        Field f=AutoFetchService.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private void set(String key,Object value)throws Exception{field(key).set(service,value);}
    private void call(String name)throws Exception{
        var m=AutoFetchService.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(service);
    }
    private void drain()throws Exception{
        for(int i=0;i<3;i++){
            var done=new CountDownLatch(1);
            assertTrue(worker.post(done::countDown));
            assertTrue(done.await(20,TimeUnit.SECONDS));
        }
    }
    private static NetworkCapabilities caps(boolean validated){
        NetworkCapabilities result=ShadowNetworkCapabilities.newInstance();
        shadowOf(result).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        if(validated)shadowOf(result).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        return result;
    }
    @Before public void start()throws Exception{
        assertTrue(BuildConfig.APPLICATION_ID.endsWith(".inspection"));
        service=Robolectric.buildService(AutoFetchService.class).get();
        slot=AutoFetchService.FETCH_R30.tryRecoveryR24();
        assertNotNull(slot);
        thread=new HandlerThread("R35-network-probe");thread.start();
        worker=new Handler(thread.getLooper());
        set("fetchHandler",worker);set("running",true);
        var manager=(ConnectivityManager)service.getSystemService(Context.CONNECTIVITY_SERVICE);
        network=ShadowNetwork.newInstance(25);
        var register=AutoFetchService.class.getDeclaredMethod("registerNetworkWakeR341",long.class);
        register.setAccessible(true);register.invoke(service,0L);
        callback=(ConnectivityManager.NetworkCallback)field("networkCallbackR341").get(service);
        assertTrue(shadowOf(manager).getNetworkCallbacks().contains(callback));
        cadence=(AutoFetchService.PollCadenceR31)field("fetchCadenceR31").get(service);
        long now=SystemClock.elapsedRealtime();
        cadence.beginSession(now);cadence.wake(now);
    }
    @After public void close()throws Exception{
        release.countDown();
        if(service!=null){set("running",false);call("unregisterNetworkWakeR341");}
        if(thread!=null){thread.quit();thread.join(10000);assertFalse(thread.isAlive());}
        if(slot!=null)slot.close();
    }
    private void arm(String reason)throws Exception{
        set("offlineStreakR31",5);
        cadence.nextDelay(SystemClock.elapsedRealtime(),15000,reason,1);
        call("postFetchNow");
    }
    private void block()throws Exception{
        var entered=new CountDownLatch(1);
        assertTrue(worker.post(()->{
            entered.countDown();
            try{assertTrue(release.await(30,TimeUnit.SECONDS));}
            catch(InterruptedException ex){throw new AssertionError(ex);}
        }));
        assertTrue(entered.await(15,TimeUnit.SECONDS));
    }
    private void noRound(){assertTrue(((Map<?,?>)cadence.snapshot().get("roundOutcomes")).isEmpty());}
    private void oneRound(){
        var snapshot=cadence.snapshot();
        assertEquals(Map.of("HTTP_OWNER_BUSY",1L),snapshot.get("roundOutcomes"));
        assertEquals(1L,((Map<?,?>)snapshot.get("durableRoundCountsR344")).get("withoutDurableReadback"));
        assertTrue(AutoFetchService.FETCH_R30.inFlight());
    }
    @Test public void onlyValidatedConnectivityReleasesARealTimedTicket()throws Exception{
        arm("NETWORK_UNAVAILABLE_BACKOFF");
        callback.onCapabilitiesChanged(network,caps(false));drain();noRound();
        NetworkCapabilities valid=caps(true);
        for(int i=0;i<100;i++)callback.onCapabilitiesChanged(network,valid);
        drain();oneRound();
    }
    @Test public void callbackDuringOfflineProbeRunsAfterItsBackoffIsArmed()throws Exception{
        block();
        callback.onCapabilitiesChanged(network,caps(true));
        arm("NETWORK_UNAVAILABLE_BACKOFF");
        release.countDown();drain();oneRound();
    }
    @Test public void neitherLossNorAnObsoleteGenerationCanWakeTheOwner()throws Exception{
        arm("NETWORK_UNAVAILABLE_BACKOFF");
        block();
        callback.onCapabilitiesChanged(network,caps(true));callback.onLost(network);
        release.countDown();drain();noRound();
        set("fetchGenerationR31",1L);
        callback.onCapabilitiesChanged(network,caps(true));drain();noRound();
    }
    @Test public void providerRateLimitSurvivesValidatedNetwork()throws Exception{
        arm("HTTP_FAILURE_OR_429_BACKOFF");
        callback.onCapabilitiesChanged(network,caps(true));drain();noRound();
        assertEquals(1L,cadence.snapshot().get("wakes"));
    }
}
