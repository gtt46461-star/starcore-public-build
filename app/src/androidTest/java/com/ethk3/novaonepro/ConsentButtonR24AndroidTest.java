package com.ethk3.novaonepro;

import android.app.AlertDialog;
import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Launch only on the separate inspection package and a fresh, isolated DB. */
@RunWith(AndroidJUnit4.class)
public class ConsentButtonR24AndroidTest {
    static Button button(View node,String label){
        if(node instanceof Button&&label.contentEquals(((Button)node).getText()))return (Button)node;
        if(node instanceof ViewGroup)for(int i=0;i<((ViewGroup)node).getChildCount();i++){
            Button child=button(((ViewGroup)node).getChildAt(i),label);
            if(child!=null)return child;
        }
        return null;
    }
    static void tap(ActivityScenario<StrategyResearchActivitySU1> screen,int stringId){
        screen.onActivity(a->{
            Button b=button(a.getWindow().getDecorView(),a.getString(stringId));
            assertNotNull(b);assertTrue(b.performClick());
        });
    }
    static AlertDialog active(StrategyResearchActivitySU1 a){
        try{
            var field=StrategyResearchActivitySU1.class.getDeclaredField("activeReview");
            field.setAccessible(true);
            return (AlertDialog)field.get(a);
        }catch(Exception failure){throw new AssertionError(failure);}
    }
    static void choose(ActivityScenario<StrategyResearchActivitySU1> screen,int count,int index,String action){
        long until=SystemClock.elapsedRealtime()+90000;
        AtomicBoolean success=new AtomicBoolean();
        do{
            screen.onActivity(a->{
                var dialog=active(a);
                if(dialog==null||!dialog.isShowing())return;
                var list=dialog.getListView();
                if(count>0&&(list==null||list.getCount()!=count))return;
                if(action!=null){
                    var b=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                    if(b==null||!action.contentEquals(b.getText()))return;
                    success.set(b.performClick());
                }else if(list!=null&&list.getChildCount()>index){
                    success.set(list.performItemClick(list.getChildAt(index),index,list.getAdapter().getItemId(index)));
                }
            });
            if(success.get())return;
            SystemClock.sleep(100);
        }while(SystemClock.elapsedRealtime()<until);
        fail("dialog wait count="+count+" index="+index+" action="+action);
    }
    static long await(DbStore store,boolean desired,long after){
        long until=SystemClock.elapsedRealtime()+90000;
        do{
            var consent=RealConsentR24.read(store.readable());
            if(!RevocationR24.pending()&&consent.generation>after&&consent.enabled(RealConsentR24.Route.SU2)==desired){
                assertEquals(desired?"1":"0",store.getState(RealAuthoritySU2.USER_SWITCH,"missing"));
                return consent.generation;
            }
            SystemClock.sleep(100);
        }while(SystemClock.elapsedRealtime()<until);
        throw new AssertionError("consent readback desired="+desired+" after="+after);
    }
    @Test public void originalButtonsWithSecondPageConsentAndControlPlaneRevocation()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        assertTrue(app.getPackageName(),app.getPackageName().endsWith(".inspection"));
        assertFalse(V51CandidateRealGateR915.releaseBoundary());
        var file=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(file.getPath().contains("/r30-instrumentation/"));assertFalse(file.exists());
        var store=new DbStore(app);
        try{
            assertEquals(0,RealConsentR24.read(store.readable()).mask);
            try(var screen=ActivityScenario.launch(StrategyResearchActivitySU1.class)){
                tap(screen,R.string.su2_real_disable);
                long off=await(store,false,0);
                var a=CohortFinalR24AndroidTest.directoryFixture(store.readable(),32,System.currentTimeMillis()-1);
                tap(screen,R.string.su2_real_enable);
                choose(screen,4,3,null);choose(screen,32,-1,"下一页");
                choose(screen,1,0,null);
                assertFalse(RealConsentR24.enabled(store.readable(),RealConsentR24.Route.SU2));
                choose(screen,0,-1,"确认授权");
                long grant=await(store,true,off);
                assertFalse(RealConsentR24.enabled(store.readable(),RealConsentR24.Route.R31_R27));
                tap(screen,R.string.su2_real_disable);
                long revoked=await(store,false,grant);
                assertNotNull(CertificateSU2.read(store.readable(),a.genome,System.currentTimeMillis()));
                assertEquals(0,RealConsentR24.read(store.readable()).mask);
                System.out.println("R24_BUTTONS inspected=true isolated=true generations="+off+","+grant+","+revoked);
            }
        }finally{store.close();}
    }
}
