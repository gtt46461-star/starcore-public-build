package com.ethk3.novaonepro.r952;

import android.app.Application;
import android.content.Intent;
import android.net.ConnectivityManager;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.*;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowSystemClock;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,packageName="com.starcore.research.r13.inspection",
        shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,
             ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,
             AuthorityR24Host.HostJce.class,LiveEngine35Host.NoConfig.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
public final class LiveEngine35Host {
    @Implements(value=KeyProvider.class,isInAndroidSdk=false)
    public static class NoConfig {
        @Implementation public static boolean isKeyReady(){return false;}
    }
    private static void main(Runnable r){InstrumentationRegistry.getInstrumentation().runOnMainSync(r);}
    private static long attempts()throws Exception{
        var m=ApiClient.class.getDeclaredMethod("connectionAttemptsR24");m.setAccessible(true);
        return ((Number)m.invoke(null)).longValue();
    }
    private static long value(Map<?,?> map,String key){
        Object x=map.get(key);
        return x instanceof Number?((Number)x).longValue():0L;
    }
    private long advanced,lastUptime;
    private void tick()throws Exception{
        Thread.sleep(90);
        long now=System.nanoTime()/1000000;
        long uptime=android.os.SystemClock.uptimeMillis();
        long elapsed=now-advanced;
        if(uptime-lastUptime<elapsed)ShadowSystemClock.advanceBy(Duration.ofMillis(elapsed-(uptime-lastUptime)));
        lastUptime=android.os.SystemClock.uptimeMillis();advanced=now;
    }
    @Test public void serviceStartsPollsAndStops()throws Exception{
        Application app=RuntimeEnvironment.getApplication();
        assertEquals("inspection",BuildConfig.BUILD_TYPE);
        assertEquals(BuildConfig.APPLICATION_ID,app.getPackageName());
        assertTrue(app.getPackageName().endsWith(".inspection"));
        assertFalse(app.getDatabasePath(AppConfig.DB_NAME).exists());
        assertFalse(KeyProvider.isKeyReady());
        var assets=app.getAssets();
        assertTrue((int)assets.getClass().getMethod("addAssetPath",String.class)
                .invoke(assets,System.getProperty("inspection"))>0);
        var root=app.getDataDir().getCanonicalFile();
        var fs=java.nio.file.Files.getFileStore(root.toPath());
        int unit=org.robolectric.shadows.ShadowStatFs.BLOCK_SIZE;
        org.robolectric.shadows.ShadowStatFs.registerStats(root,
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getTotalSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUnallocatedSpace()/unit)),
                Math.toIntExact(Math.min(Integer.MAX_VALUE,fs.getUsableSpace()/unit)));
        shadowOf(app.getSystemService(ConnectivityManager.class)).setActiveNetworkInfo(null);
        var heartbeat=new ServiceHeartbeatStore(app);
        heartbeat.setUserEnabled(true);assertTrue(heartbeat.isUserEnabled());
        long network=attempts();
        int failures=AutoFetchService.FETCH_R30.consecutiveFailures();
        var controller=Robolectric.buildService(AutoFetchService.class);
        var service=controller.get();
        var returned=new AtomicInteger(-10);
        AutoFetchService.PollCadenceR31 cadence=ReflectionHelpers.getField(service,"fetchCadenceR31");
        advanced=System.nanoTime()/1000000;lastUptime=android.os.SystemClock.uptimeMillis();
        long start=advanced,until=start+Long.getLong("r35.seconds",88L)*1000,firstReady=0,firstWakes=0;
        try{
            main(()->{controller.create();returned.set(service.onStartCommand(new Intent(AppConfig.ACTION_SERVICE_START),0,1));});
            long printAt=0,firstUp=lastUptime,firstMono=android.os.SystemClock.elapsedRealtime();
            while(advanced<until){
                tick();
                if(advanced<printAt)continue;
                var m=cadence.snapshot();
                var v=heartbeat.v57RuntimeTruth();
                var outcomes=(Map<?,?>)m.get("roundOutcomes");
                System.out.println("R35_SERVICE ms="+(advanced-start)+" up="+(lastUptime-firstUp)+
                        " mono="+(android.os.SystemClock.elapsedRealtime()-firstMono)+
                        " early="+m.get("earlyExplicitWakes")+" slots="+m.get("targetSlots")+" rc="+returned+" init="+heartbeat.getInitStatus()+
                        " ready="+heartbeat.getServiceReadyAt()+" hb="+heartbeat.getHeartbeatAt()+" service="+v.service+
                        " process="+v.process+" foreground="+v.foreground+" status="+v.overall+" stale="+v.reason+
                        " wakes="+m.get("wakes")+" outcomes="+outcomes+" err="+heartbeat.getInitLastError());
                if(firstReady==0&&"READY".equals(heartbeat.getInitStatus())&&heartbeat.getServiceReadyAt()>0){
                    firstReady=advanced;firstWakes=value(m,"wakes");
                }
                if(firstReady!=0&&advanced-firstReady>=8100)break;
                printAt=advanced+2000;
            }
            assertEquals(android.app.Service.START_STICKY,returned.get());
            assertEquals("READY",heartbeat.getInitStatus());
            assertTrue(firstReady>0&&heartbeat.getHeartbeatAt()>0);
            assertTrue(app.getDatabasePath(AppConfig.DB_NAME).isFile());
            var snapshot=cadence.snapshot();
            assertTrue(value(snapshot,"wakes")-firstWakes>=5);
            assertTrue(value((Map<?,?>)snapshot.get("roundOutcomes"),"KEY_NOT_READY")>=5);
            assertEquals(network,attempts());assertEquals(failures,AutoFetchService.FETCH_R30.consecutiveFailures());
            var truth=heartbeat.v57RuntimeTruth();
            System.out.println("R35_SERVICE_SUMMARY "+truth.summary()+" durable="+snapshot.get("durableRoundCountsR344")+
                    " sessions="+snapshot.get("activeSessions")+" missed="+snapshot.get("missed_tick"));
            assertEquals(0L,heartbeat.getLastFetchSuccessAt());
            assertFalse("zero requests with missing provider configuration cannot be healthy",truth.healthy());
            assertEquals("KEY_NOT_READY",truth.reason);
            assertEquals("WAITING",truth.fetch);
            assertTrue(value(snapshot,"earlyExplicitWakes")<=1);
        }finally{
            main(()->service.onStartCommand(new Intent(AppConfig.ACTION_SERVICE_STOP),0,2));
            for(int i=0;i<8;i++)tick();
            main(controller::destroy);
        }
        assertFalse(heartbeat.isUserEnabled());
        long stopped=value(cadence.snapshot(),"wakes");
        for(int i=0;i<18;i++)tick();
        assertEquals(stopped,value(cadence.snapshot(),"wakes"));
        assertEquals(network,attempts());
        System.out.println("R35_SERVICE_STOP wakes="+stopped+" connections="+(attempts()-network));
    }
}
