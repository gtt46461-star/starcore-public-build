package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.*;
import static org.junit.Assert.*;

/** The original frozen recipe must be readable in the real activity, with
 * neither a migrated registry nor a fresh prediction or payment. */
@RunWith(AndroidJUnit4.class)
public final class FrozenRecipePlotR24AndroidTest {
    private static void checkTabs(ActivityScenario<FormulaStatisticsActivityR24> screen){
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        screen.onActivity(a->{
            for(var d:FormulaWindowR24.Domain.values()){
                TextView v=root(a).findViewWithTag("formula_domain_"+d.name());
                assertNotNull(d.name(),v);assertEquals(d.label,v.getText().toString());
                assertEquals(d.label,1,v.getLineCount());
                assertEquals(0,v.getLayout().getEllipsisCount(0));
                assertTrue(d.label,v.getHeight()>=Math.round(48*a.getResources().getDisplayMetrics().density));
                assertEquals(d==FormulaWindowR24.Domain.FROZEN,v.isSelected());
            }
            TextView h=root(a).findViewWithTag("formula_headline_r24");
            assertNotNull(h);String text=h.getText().toString();
            assertTrue(text,text.contains("/1")&&text.contains("单注回算")&&text.contains("%"));
        });
    }
    private static void awaitGraph(ActivityScenario<FormulaStatisticsActivityR24> screen){
        long deadline=SystemClock.elapsedRealtime()+25000;
        AtomicBoolean found=new AtomicBoolean();
        while(SystemClock.elapsedRealtime()<deadline){
            screen.onActivity(a->{
                TextView v=root(a).findViewWithTag("formula_recipe_r24");
                assertNotNull(v);assertEquals(View.VISIBLE,v.getVisibility());
                String text=v.getText().toString();
                if(text.startsWith("正在核对"))return;
                assertTrue(text.contains("第 4 位 → 第 3 位  ·  滞后 1 期"));
                assertTrue(text.contains("目标号码 1"));
                assertTrue(text.contains("同行总次数 + 5"));
                assertTrue(text.contains("CP4:n3  = CP4:n0 − CP4:n1"));
                assertTrue(text.contains("矩阵输入 · TransitionMatrix"));
                assertTrue(text.contains("position:3|sourcePosition:4|lag:1"));
                assertTrue(text.contains("sourceSmoothedRowV2~0"));
                assertTrue(text.contains("输入摘要 "));
                found.set(true);
            });
            if(found.get())return;
            SystemClock.sleep(60);
        }
        fail("missing original graph");
    }
    @Test public void originalInputsStayOnSelectedObservationOnly()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File f=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(f.getPath(),f.getPath().contains("/r30-instrumentation/"));
        assertFalse("isolated test database required",f.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            FrozenGraphR24AndroidTest.create(db);
            db.execSQL("DROP TABLE research_atom_spec_v2");
        }
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(FormulaStatisticsActivityR24.class)){
            click(screen,"模型观察");loaded(screen,"已结预测覆盖 1/1");checkTabs(screen);
            screen.onActivity(a->assertNull(root(a).findViewWithTag("formula_recipe_toggle_r24")));
            click(screen,"逐笔明细");loaded(screen,"训练样本 300");checkTabs(screen);
            click(screen,"查看冻结计算图");awaitGraph(screen);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            screen.onActivity(a->{
                TextView v=root(a).findViewWithTag("formula_recipe_r24");
                int offset=v.getText().toString().indexOf("第 4 位 → 第 3 位");
                int start=v.getLayout().getLineTop(v.getLayout().getLineForOffset(offset));
                int height=Math.max(1,root(a).getHeight()/2);
                v.requestRectangleOnScreen(new Rect(0,start,v.getWidth(),start+height),true);
            });
            capture(screen,"model-graph");
            click(screen,"收起计算图");
            screen.onActivity(a->{
                TextView v=root(a).findViewWithTag("formula_recipe_r24");
                assertEquals(View.GONE,v.getVisibility());assertEquals(0,v.length());
            });
            click(screen,"查看冻结计算图");click(screen,"正式出手");empty(screen,"来源不完整");
            screen.onActivity(a->assertNull(root(a).findViewWithTag("formula_recipe_r24")));
            click(screen,"模型观察");loaded(screen,"已结预测覆盖 1/1");checkTabs(screen);
        }
    }
}
