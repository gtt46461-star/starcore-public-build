package com.ethk3.novaonepro;

import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.List;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real credential and mirror preference writers. Keep the test service and alarms off the device. */
public class ManualStart35Test {
    static final String START="ui_manual_start_r323",RETRY="ui_manual_verify_rearm_r323";
    static final class Scope extends ContextWrapper {
        final String scope="request35-"+UUID.randomUUID().toString()+"-";
        final Scope mirror;
        int starts;
        Intent last;
        Scope(Context parent,boolean primary){super(parent);mirror=primary?new Scope(parent,false):null;}
        @Override public Context getApplicationContext(){return this;}
        @Override public Context createDeviceProtectedStorageContext(){return mirror;}
        @Override public SharedPreferences getSharedPreferences(String key,int mode){
            return super.getSharedPreferences(scope+key,mode);
        }
        @Override public Object getSystemService(String name){
            if(ALARM_SERVICE.equals(name)||JOB_SCHEDULER_SERVICE.equals(name)||USER_SERVICE.equals(name))return null;
            return super.getSystemService(name);
        }
        @Override public ComponentName startForegroundService(Intent i){return startService(i);}
        @Override public ComponentName startService(Intent i){last=new Intent(i);starts++;return i.getComponent();}
        SharedPreferences prefs(){return getSharedPreferences("v20_service_runtime_light",0);}
        String history(){return prefs().getString(EnabledWindowJournalR335.PREF_KEY,"");}
        List<EnabledWindowJournalR335.Event> events(){return EnabledWindowJournalR335.parse(history()).events;}
    }
    static Scope scope(){return new Scope(InstrumentationRegistry.getInstrumentation().getTargetContext(),true);}
    static void check(Scope app,int count,String last,boolean enabled){
        assertEquals(count,app.events().size());
        assertEquals(last,app.events().get(count-1).assignment);
        assertEquals(enabled,new ServiceHeartbeatStore(app).isUserEnabled());
        assertEquals(app.history(),app.mirror.history());
        assertEquals(enabled,app.mirror.prefs().getBoolean("user_enabled",!enabled));
    }
    @Test public void oneClickHasOneAssignmentAndBothClocks(){
        Scope app=scope();
        assertTrue(BootReceiver.forceRearmAutoFetchService(app,START));
        assertEquals(1,app.starts);
        assertEquals(AppConfig.ACTION_SERVICE_START,app.last.getAction());
        assertTrue(app.last.getBooleanExtra("force_business_reconcile",false));
        check(app,1,"1",true);
        for(Scope s:List.of(app,app.mirror)){
            long t=s.prefs().getLong("last_enable_at",0);
            assertTrue(t>0);assertEquals(t,s.prefs().getLong("ui_start_requested_at",0));
            assertEquals(START,s.prefs().getString("ui_start_requested_reason",""));
            assertEquals(AppConfig.FINAL_INTEGRATION_FIX_VERSION,s.prefs().getString("runtime_version",""));
        }
    }
    @Test public void lateVerificationNeverReopensAStoppedWindow(){
        for(String reason:List.of(RETRY,"FORCE_REARM:delayed")){
            Scope app=scope();ServiceHeartbeatStore h=new ServiceHeartbeatStore(app);
            h.setUserEnabled(true);h.setUserEnabled(false);h.markStop("stop");
            String previous=app.history();
            assertFalse(reason,BootReceiver.forceRearmAutoFetchService(app,reason));
            assertFalse(BootReceiver.startAutoFetchService(app,reason));
            assertFalse(BootReceiver.reconcileAutoFetchService(app,reason));
            assertEquals(0,app.starts);
            assertEquals(previous,app.history());
            check(app,2,"0",false);
        }
    }
    @Test public void recoveryMayDeliverAStartButCannotCreateAnotherPermission(){
        Scope app=scope();new ServiceHeartbeatStore(app).setUserEnabled(true);
        String before=app.history();
        assertTrue(BootReceiver.forceRearmAutoFetchService(app,RETRY));
        assertEquals(1,app.starts);assertEquals(before,app.history());
        assertFalse(app.prefs().contains("ui_start_requested_at"));
        check(app,1,"1",true);
    }
    @Test public void maintenanceRecordsOnlyOneRefusal(){
        Scope app=scope();new ServiceHeartbeatStore(app).setUserEnabled(false);
        DatabaseCoordinator.beginExplicitMaintenanceR82(app);
        try{
            assertFalse(BootReceiver.forceRearmAutoFetchService(app,START));
            assertEquals(0,app.starts);
            check(app,2,"R",false);
        }finally{DatabaseCoordinator.endExplicitMaintenanceR82();}
        assertTrue(BootReceiver.forceRearmAutoFetchService(app,START));
        check(app,3,"1",true);
    }
}
