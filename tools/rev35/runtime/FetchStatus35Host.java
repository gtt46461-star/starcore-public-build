package com.ethk3.novaonepro;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import org.junit.Test;
import org.junit.Before;
import static org.junit.Assert.*;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Uses only fresh JVM inspection contexts. No app data or transport required. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection")
public final class FetchStatus35Host {
    private ServiceHeartbeatStore status;
    private SharedPreferences prefs;
    @Before public void setUp(){
        Application app=RuntimeEnvironment.getApplication();
        assertTrue(app.getPackageName().endsWith(".inspection"));
        prefs=app.getSharedPreferences("v20_service_runtime_light", Context.MODE_PRIVATE);
        assertFalse(prefs.contains("service_starting_at"));
        status=new ServiceHeartbeatStore(app);
        status.setUserEnabled(true);
        status.markServiceStarting("TEST");
        status.markStart("TEST");
        status.markForegroundNotification();
        status.markServiceReady("TEST");
        assertEquals("READY",status.getInitStatus());
    }
    private void ageStartup(){
        long prior=System.currentTimeMillis()-120000;
        assertTrue(prefs.edit().putLong("last_start_at",prior).putLong("service_starting_at",prior)
                .putLong("service_ready_at",prior).commit());
    }
    private void waitFor(String overall,String fetch){
        var v=status.v57RuntimeTruth();
        assertEquals(v.summary(),overall,v.overall);
        assertEquals(overall,status.getBusinessHealth());
        assertEquals(fetch,v.fetch);
        assertFalse(v.healthy());assertFalse(v.needsServiceRecoveryR35());
    }
    @Test public void readinessNeedsTheFirstSuccessfulFetchAndFailuresAreVisible(){
        waitFor("WAITING_FIRST_FETCH","WAITING");
        status.markFetchFailed("","NETWORK_UNAVAILABLE");
        waitFor("FETCH_RETRY","FAILED");
        status.markFetchWaitingForConfigurationR35();
        waitFor("WAITING_FOR_CONFIGURATION","WAITING");
        assertEquals(0L,status.getLastFetchSuccessAt());
        assertEquals("KEY_NOT_READY",status.v57RuntimeTruth().reason);
        status.markFetchSuccess("202612290013");
        assertEquals("OK",status.v57RuntimeTruth().fetch);
        assertTrue(status.v57RuntimeTruth().healthy());
        status.markFetchFailed("","PAYLOAD_INVALID");
        waitFor("FETCH_RETRY","FAILED");
        status.markFetchSuccess("202612290014");
        assertTrue(status.v57RuntimeTruth().healthy());
    }
    @Test public void staleWaitDoesNotHideAStoppedOrUnresponsivePoller(){
        ageStartup();status.markFetchWaitingForConfigurationR35();
        assertTrue(prefs.edit().putLong("fetch_stage_at",System.currentTimeMillis()-16000).commit());
        assertEquals("FETCH_STALE",status.getBusinessStaleReason());
        assertTrue(status.v57RuntimeTruth().needsServiceRecoveryR35());
        status.markFetchWaitingForConfigurationR35();
        assertTrue(prefs.edit().putLong("fetch_stage_at",System.currentTimeMillis()+60000).commit());
        assertEquals("FETCH_STALE",status.getBusinessStaleReason());
        status.markFetchWaitingForConfigurationR35();
        status.markStop("TEST");
        assertEquals("PROCESS_DOWN",status.v57RuntimeTruth().overall);
        assertTrue(status.v57RuntimeTruth().needsServiceRecoveryR35());
        status.setUserEnabled(false);
        assertEquals("USER_STOPPED",status.v57RuntimeTruth().overall);
    }
    @Test public void unfinishedSettlementOrAnalysisMustStillTriggerRecovery(){
        ageStartup();status.markFetchWaitingForConfigurationR35();status.setPendingSettlementCount(2);
        assertEquals("SETTLEMENT_STALE",status.getBusinessStaleReason());
        assertTrue(status.v57RuntimeTruth().needsServiceRecoveryR35());
        status.markAnalysisFailed("202612290013","TEST");
        assertEquals("ANALYSIS_FAILED",status.getBusinessStaleReason());
        assertTrue(status.v57RuntimeTruth().needsServiceRecoveryR35());
    }
    @Test public void oldSnapshotIsUnhealthyWithoutShorteningTheLiveRecoveryLease(){
        status.markFetchSuccess("202612290013");
        long prior=System.currentTimeMillis()-21000;
        assertTrue(prefs.edit().putLong("heartbeat_at",prior)
                .putLong("foreground_notification_at",prior).commit());
        var v=status.v57RuntimeTruth();
        assertFalse(v.healthy());
        assertFalse(v.summary(),v.needsServiceRecoveryR35());
        assertTrue(prefs.edit().putLong("heartbeat_at",
                System.currentTimeMillis()-AppConfig.SERVICE_RUNTIME_STALE_MS-1L).commit());
        assertTrue(status.v57RuntimeTruth().needsServiceRecoveryR35());
    }
    @Test public void previousRunCannotStandInForTheCurrentProcess(){
        status.markFetchSuccess("202612290013");
        long old=System.currentTimeMillis()-125000L;
        assertTrue(prefs.edit().putLong("last_fetch_success_at",old).putLong("fetch_stage_at",old).commit());
        waitFor("WAITING_FIRST_FETCH","WAITING");
        status.markFetchWaitingForConfigurationR35();
        assertTrue(prefs.edit().putLong("fetch_stage_at",old+50).commit());
        waitFor("WAITING_FIRST_FETCH","WAITING");
        status.markInitFailure("TEST");
        assertEquals("INIT_FAILED",status.v57RuntimeTruth().overall);
        assertTrue(status.v57RuntimeTruth().needsServiceRecoveryR35());
    }
}
