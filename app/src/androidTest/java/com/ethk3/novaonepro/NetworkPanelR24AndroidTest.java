package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.NetworkBoardR24AndroidTest;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class NetworkPanelR24AndroidTest {
    private File created;
    @org.junit.After public void removeIsolatedFixture(){
        if(created!=null&&created.exists()){
            assertTrue(created.getPath().contains("/r30-instrumentation/"));
            assertTrue(SQLiteDatabase.deleteDatabase(created));
        }
    }
    private static boolean includes(android.view.View view,String value){
        if(view==null||view.getVisibility()!=android.view.View.VISIBLE)return false;
        if(view instanceof android.widget.TextView)
            return ((android.widget.TextView)view).getText().toString().contains(value);
        if(view instanceof android.view.ViewGroup){
            android.view.ViewGroup g=(android.view.ViewGroup)view;
            for(int i=0;i<g.getChildCount();i++)if(includes(g.getChildAt(i),value))return true;
        }
        return false;
    }
    private static void shown(ActivityScenario<FormulaStatisticsActivityR24> s,String text){
        java.util.concurrent.atomic.AtomicBoolean ok=new java.util.concurrent.atomic.AtomicBoolean();
        long until=android.os.SystemClock.elapsedRealtime()+20000L;
        while(android.os.SystemClock.elapsedRealtime()<until){
            s.onActivity(a->ok.set(includes(root(a).findViewWithTag("network_panel_r24"),text)));
            if(ok.get())return;
            android.os.SystemClock.sleep(75);
        }
        fail("Missing network card field "+text);
    }
    @Test public void networkCardUsesOnlyItsOwnOriginalAndDoesNotImpersonateAFrozenR958Model()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File f=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(f.getPath().contains("/r30-instrumentation/"));
        assertFalse("requires isolated instrumentation namespace",f.exists());
        String issue;
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            created=f;issue=NetworkBoardR24AndroidTest.fill(db,true,10);
        }
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(FormulaStatisticsActivityR24.class)){
            click(screen,"模型观察");shown(screen,"十位神经网络");shown(screen,"开奖前锁定 1 期");
            shown(screen,issue);shown(screen,"原选第");shown(screen,"校准段");
            screen.onActivity(a->{
                assertNotNull(root(a).findViewWithTag("network_sites_r24"));
                assertFalse(root(a).findViewWithTag("network_older_r24").isEnabled());
                assertFalse(root(a).findViewWithTag("network_newer_r24").isEnabled());
                assertNull(root(a).findViewWithTag("formula_plot_r24"));
            });
            click(screen,"十位明细");shown(screen,"反馈 10/10 位");shown(screen,"候选号码");
            capture(screen,"ten-position-network");
            click(screen,"收起明细");click(screen,"正式出手");
            screen.onActivity(a->assertNull(root(a).findViewWithTag("network_panel_r24")));
            click(screen,"模型观察");shown(screen,issue);
        }
    }
    @Test public void trainingRebuildHasAVisibleProgressCardButNoPredictionSeries()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File f=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(f.getPath().contains("/r30-instrumentation/"));
        assertFalse("requires isolated instrumentation namespace",f.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            created=f;NetworkBoardR24AndroidTest.fill(db,false,0);
        }
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(FormulaStatisticsActivityR24.class)){
            click(screen,"模型观察");
            shown(screen,"十位神经网络");shown(screen,"训练补录 1");shown(screen,"网络训练");
            shown(screen,"本批尚无已核对的十位预测");
            screen.onActivity(a->{
                assertNotNull(root(a).findViewWithTag("network_progress_r24"));
                assertNull(root(a).findViewWithTag("network_sites_r24"));
                assertNull(root(a).findViewWithTag("network_chosen_r24"));
            });
        }
    }
}
