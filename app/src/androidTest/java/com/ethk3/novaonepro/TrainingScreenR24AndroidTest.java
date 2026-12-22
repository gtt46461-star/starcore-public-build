package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.EvolutionEvaluationR24AndroidTest;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TrainingScreenR24AndroidTest {
    private static void snapshot(ActivityScenario<FormulaStatisticsActivityR24> screen){
        empty(screen,"暂无样本");
        screen.onActivity(a->{
            TextView status=root(a).findViewWithTag("formula_progress_r24");
            assertNotNull(status);assertTrue(status.getText().toString(),status.getText().toString().contains("800 期"));
            TextView scope=root(a).findViewWithTag("training_banner_r24");
            assertNotNull(scope);assertTrue(scope.getText().toString().contains("历史筛选"));
            for(int index=0;index<2;index++){
                ProgressBar bar=root(a).findViewWithTag("training_rate_"+index);
                assertNotNull(bar);assertTrue(bar.getMax()>0&&bar.getMax()<=240);
                assertTrue(bar.getProgress()<=bar.getMax());assertTrue(bar.getContentDescription().toString().contains("历史命中率"));
            }
            assertNull(root(a).findViewWithTag("formula_plot_r24"));
        });
    }
    @Test public void emptyObservationShowsRealDevelopmentReceiptsWithoutPromotingThem()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        java.io.File path=context.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(path.getPath().contains("/r30-instrumentation/"));assertFalse(path.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            EvolutionEvaluationR24AndroidTest.trainingFixture(db);
            for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_live_frozen(")
                    ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_replay_score("))db.execSQL(sql);
        }
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(FormulaStatisticsActivityR24.class)){
            snapshot(screen);
            capture(screen,"progress-observation");
            screen.recreate();snapshot(screen);
            click(screen,"查看历史训练与已生成公式");
            long until=android.os.SystemClock.elapsedRealtime()+30000;
            java.util.concurrent.atomic.AtomicBoolean arrived=new java.util.concurrent.atomic.AtomicBoolean();
            while(!arrived.get()&&android.os.SystemClock.elapsedRealtime()<until){
                screen.onActivity(a->arrived.set(root(a).findViewWithTag("formula_row_0")!=null));
                if(!arrived.get())android.os.SystemClock.sleep(75);
            }
            assertTrue("history list",arrived.get());
            click(screen,"逐期观察");snapshot(screen);
        }
    }
}
