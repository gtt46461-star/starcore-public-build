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
            android.widget.LinearLayout strip=root(a).findViewWithTag("formula_steps_r24");
            assertNotNull(strip);assertEquals(9,strip.getChildCount());
            assertTrue(strip.getContentDescription().toString().contains("训练与历史评分"));
            assertNotNull(status);assertTrue(status.getText().toString(),status.getText().toString().contains("800 期"));
            TextView scope=root(a).findViewWithTag("training_banner_r24");
            assertNotNull(scope);assertTrue(scope.getText().toString().contains("历史筛选"));
            for(int index=0;index<2;index++){
                ProgressBar bar=root(a).findViewWithTag("training_rate_"+index);
                assertNotNull(bar);assertTrue(bar.getMax()>0&&bar.getMax()<=240);
                assertTrue(bar.getProgress()<=bar.getMax());assertTrue(bar.getContentDescription().toString().contains("历史命中率"));
                android.widget.Button open=root(a).findViewWithTag("training_formula_"+index);
                TextView detail=root(a).findViewWithTag("training_expression_"+index);
                assertNotNull(open);assertNotNull(detail);
                assertEquals(android.view.View.GONE,detail.getVisibility());
                assertTrue(open.performClick());
                String recipe=detail.getText().toString();
                assertEquals(android.view.View.VISIBLE,detail.getVisibility());
                assertTrue(recipe,recipe.contains("出手条件")&&recipe.contains("计算表达式")&&recipe.contains("公式编号"));
                assertTrue(recipe,recipe.contains("思路族")||recipe.contains("基础特征"));
                assertFalse(recipe,recipe.contains("PolicyAstR27$Node@"));
                ResearchRunCardR24.Trail trail=root(a).findViewWithTag("training_tail_"+index);
                assertNotNull(trail);assertEquals(Math.min(60,bar.getMax())+1,trail.cents.length);
                assertEquals(0L,trail.cents[0]);
                int hits=0;
                for(int m=1;m<trail.cents.length;m++){
                    long outcome=trail.cents[m]-trail.cents[m-1];
                    if(outcome==FormulaWindowR24.WIN)hits++;else assertEquals(FormulaWindowR24.MISS,outcome);
                }
                assertTrue(hits<=bar.getProgress());
                assertTrue(bar.getProgress()-hits<=Math.max(0,bar.getMax()-60));
                assertTrue(open.performClick());assertEquals(android.view.View.GONE,detail.getVisibility());
            }
            assertNull(root(a).findViewWithTag("formula_plot_r24"));
        });
    }
    @Test public void savedBatchOpensDuringColdStartupWithoutAnyScore()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        var file=java.io.File.createTempFile("offline-saved-drafts-",".db",context.getCacheDir());
        try{
            try(var writer=SQLiteDatabase.openOrCreateDatabase(file,null)){
                com.ethk3.novaonepro.strategyv2.DraftReadR24AndroidTest.installSavedProposals(writer);
            }
            try(var read=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                var handler=new android.os.Handler(android.os.Looper.getMainLooper());
                var snapshot=ResearchRunCardR24.read(context,read,new android.os.CancellationSignal(),handler,true);
                assertNotNull(snapshot.top(),snapshot.saved);
                assertTrue(snapshot.samples.isEmpty());assertEquals(0,snapshot.history.size());
                assertTrue(snapshot.top(),snapshot.top().contains("候选草稿 2 条"));
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                    var box=new android.widget.LinearLayout(context);
                    DraftPanelR24.add(box,snapshot.saved,true);
                    TextView status=box.findViewWithTag("draft_structure_r24");
                    assertTrue(status.getText().toString().contains("策略族 1"));
                    android.view.View toggle=box.findViewWithTag("draft_open_r24");
                    assertTrue(toggle.performClick());
                    android.view.View row=box.findViewWithTag("draft_slot_r24_3");
                    assertNotNull(row);assertTrue(row.performClick());
                    TextView detail=box.findViewWithTag("draft_more_r24_3");
                    String text=detail.getText().toString();
                    assertTrue(text,text.contains("表达式")&&text.contains("思路族")&&text.contains("field_interaction_tree"));
                    assertTrue(toggle.performClick());
                    assertNull(box.findViewWithTag("draft_slot_r24_3"));
                });
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void jointStageProvidesScrollableChoicesWithoutAnyFinalOrFutureReceipt()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            EvolutionEvaluationR24AndroidTest.boardTrainingFixture(db);
            var s=ResearchProgressR24.load(db,null,true,true,"",true);
            assertEquals(s.problem,1,s.samples.size());
            var sites=s.samples.get(0).sites;
            assertNotNull(sites);assertEquals(240,sites.n);
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                var box=new android.widget.LinearLayout(context);
                ResearchRunCardR24.preview(box,s,2);
                android.view.View toggle=box.findViewWithTag("training_sites_toggle_0");
                assertNotNull(toggle);assertTrue(toggle.performClick());
                assertNotNull(box.findViewWithTag("training_sites_rates_0"));
                BoardTrailR24 chart=box.findViewWithTag("training_sites_curve_0");
                assertEquals(30,chart.points.length);
                TextView detail=box.findViewWithTag("training_sites_choice_0");
                assertTrue(detail.getText().toString().contains(sites.detail(239)));
                chart.track(4);assertTrue(chart.performClick());
                assertTrue(detail.getText().toString().contains(sites.detail(235)));
                android.view.View back=box.findViewWithTag("training_sites_older_0");
                android.view.View next=box.findViewWithTag("training_sites_newer_0");
                assertFalse(next.isEnabled());
                for(int i=1;i<=7;i++)assertTrue(back.performClick());
                assertFalse(back.isEnabled());assertTrue(next.isEnabled());
                assertTrue(detail.getText().toString().contains(sites.detail(29)));
                assertTrue(next.performClick());
                assertTrue(detail.getText().toString().contains(sites.detail(59)));
                assertNull(box.findViewWithTag("training_open_0"));
                assertTrue(toggle.performClick());
                assertEquals(android.view.View.GONE,box.findViewWithTag("training_sites_panel_0").getVisibility());
            });
        }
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
            screen.onActivity(a->{
                android.widget.Button jump=root(a).findViewWithTag("formula_training_jump_r24");
                assertNotNull(jump);assertTrue(jump.performClick());
                assertNotNull(root(a).findViewWithTag("formula_training_card_r24"));
                assertNotNull(root(a).findViewWithTag("formula_tasks_r24"));
            });
            click(screen,"逐期观察");snapshot(screen);
        }
    }
}
