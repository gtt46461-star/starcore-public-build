package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.*;
import com.ethk3.novaonepro.AutoFetchService;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.ApiClient;
import com.ethk3.novaonepro.KeyProvider;
import com.ethk3.novaonepro.PrivateApiCredentialCP12;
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

/** A real Service callback, HandlerThread and poll owner. Only enable a
 * synthetic credential while the recovery owner holds the transport slot. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public final class NetworkWake35Host {
    private Field credential;
    private Object saved;
    private PrivateApiCredentialCP12 local;
    private void ready()throws Exception{
        assertTrue(AutoFetchService.FETCH_R30.inFlight());
        local.configure("SyntheticCredential35".toCharArray());
        assertTrue(KeyProvider.isKeyReady());
    }
    private void missing(boolean free)throws Exception{
        credential.set(null,null);
        assertFalse(KeyProvider.isKeyReady());
        if(free){slot.close();slot=null;}
    }
    private long attempts()throws Exception{
        var method=ApiClient.class.getDeclaredMethod("connectionAttemptsR24");
        method.setAccessible(true);
        return (long)method.invoke(null);
    }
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
        credential=KeyProvider.class.getDeclaredField("credential");
        credential.setAccessible(true);
        saved=credential.get(null);
        local=new PrivateApiCredentialCP12(new PrivateApiCredentialCP12.Storage(){
            String value="";
            @Override public String read(){return value;}
            @Override public void write(String sealed){value=sealed;}
            @Override public byte[] encrypt(byte[] in){return in.clone();}
            @Override public byte[] decrypt(byte[] in){return in.clone();}
        });
        credential.set(null,local);ready();
        set("apiClient",new ApiClient());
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
        if(credential!=null)credential.set(null,saved);
        if(slot!=null)slot.close();
        if(AutoFetchService.FETCH_R30.tryBegin())AutoFetchService.FETCH_R30.end(true);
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
    @Test public void absentKeyDoesNotEnterTheBusyRecoverySlot()throws Exception{
        missing(false);
        long rejected=AutoFetchService.FETCH_R30.rejectedConcurrent();
        call("postFetchNow");drain();
        assertEquals(rejected,AutoFetchService.FETCH_R30.rejectedConcurrent());
        assertTrue(AutoFetchService.FETCH_R30.inFlight());
        assertEquals(Map.of("KEY_NOT_READY",1L),cadence.snapshot().get("roundOutcomes"));
        credential.set(null,local);
        call("postFetchNow");drain();
        assertEquals(rejected+1L,AutoFetchService.FETCH_R30.rejectedConcurrent());
        assertEquals(Map.of("KEY_NOT_READY",1L,"HTTP_OWNER_BUSY",1L),cadence.snapshot().get("roundOutcomes"));
    }
    @Test public void missingCredentialIsNotAProviderFailure()throws Exception{
        missing(true);
        long before=attempts();
        for(int i=0;i<6;i++){call("postFetchNow");drain();}
        assertEquals(before,attempts());
        assertFalse(AutoFetchService.FETCH_R30.inFlight());
        assertEquals(0,AutoFetchService.FETCH_R30.consecutiveFailures());
        Map<?,?> snapshot=cadence.snapshot();
        assertEquals(Map.of("KEY_NOT_READY",6L),snapshot.get("roundOutcomes"));
        assertEquals("KEY_NOT_READY",snapshot.get("scheduleReason"));
        Map<?,?> counts=(Map<?,?>)snapshot.get("durableRoundCountsR344");
        assertEquals(6L,counts.get("observed"));
        assertEquals(6L,counts.get("withoutDurableReadback"));
        assertEquals(0L,counts.get("failed"));
        assertEquals(0L,counts.get("newCommits"));
    }
    @Test public void pendingKeyMustNotRearmAnExpiredServerPenalty()throws Exception{
        missing(true);
        for(int i=0;i<6;i++){
            assertTrue(AutoFetchService.FETCH_R30.tryBegin());
            AutoFetchService.FETCH_R30.end(false);
        }
        call("postFetchNow");drain();
        assertEquals(6,AutoFetchService.FETCH_R30.consecutiveFailures());
        assertEquals("KEY_NOT_READY",cadence.snapshot().get("scheduleReason"));
        slot=AutoFetchService.FETCH_R30.tryRecoveryR24();assertNotNull(slot);
        credential.set(null,local);
        call("postFetchNow");drain();
        assertEquals(Map.of("KEY_NOT_READY",1L,"HTTP_OWNER_BUSY",1L),cadence.snapshot().get("roundOutcomes"));
        assertEquals(6,AutoFetchService.FETCH_R30.consecutiveFailures());
    }
    @Test public void pendingCredentialDoesNotCancelAnActiveRateLimit()throws Exception{
        missing(true);
        arm("HTTP_FAILURE_OR_429_BACKOFF");drain();noRound();
        slot=AutoFetchService.FETCH_R30.tryRecoveryR24();assertNotNull(slot);
        credential.set(null,local);
        call("postFetchNow");drain();noRound();
    }
    /** Revoke after the admission read. The real client must reject before
     * opening a connection. No process credential is available in this test. */
    @Implements(value=KeyProvider.class,isInAndroidSdk=false)
    public static final class RevokedKey {
        static boolean revoke;
        static int checks;
        @Implementation public static boolean isKeyReady(){return !revoke || ++checks==1;}
    }
    @Config(shadows=RevokedKey.class)
    @Test public void revocationBetweenAdmissionAndClientDoesNotCountAsHttp()throws Exception{
        credential.set(null,null);
        slot.close();slot=null;
        RevokedKey.checks=0;RevokedKey.revoke=true;
        try{
            long before=attempts();
            call("postFetchNow");drain();
            assertEquals(2,RevokedKey.checks);
            assertEquals(before,attempts());
            assertFalse(AutoFetchService.FETCH_R30.inFlight());
            assertEquals(0,AutoFetchService.FETCH_R30.consecutiveFailures());
            assertEquals(Map.of("KEY_NOT_READY",1L),cadence.snapshot().get("roundOutcomes"));
            slot=AutoFetchService.FETCH_R30.tryRecoveryR24();
            assertNotNull(slot);
        }finally{RevokedKey.revoke=false;}
    }
}
