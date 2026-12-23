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
import com.ethk3.novaonepro.strategyv2.BoardFeedReaderR24AndroidTest;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.*;

/** Exercise the actual navigation, asynchronous source reader and visible
 * region of the live chart, without opening an installed user's data. */
@RunWith(AndroidJUnit4.class)
public final class FormulaPositionScreenR24AndroidTest {
    @Test public void selectedRecordOpensVisiblePositionChartAndReturnsToTheSamePage()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File f=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(f.getPath(),f.getPath().contains("/r30-instrumentation/"));
        assertFalse("fresh isolated test database required",f.exists());
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            BoardFeedReaderR24AndroidTest.chartWithPending(db);
        }
        try(var screen=ActivityScenario.launch(FormulaStatisticsActivityR24.class)){
            loaded(screen,"十位联选");
            screen.onActivity(a->{
                TextView actual=root(a).findViewWithTag("formula_learning_source_r24");
                assertNotNull(actual);assertTrue(actual.isShown());
                assertTrue(actual.getText().toString().contains("冻结前已用 46 期反馈"));
                assertTrue(actual.getText().toString().contains("第 10 位"));
                View view=root(a).findViewWithTag("formula_input_timing_r24");
                assertNotNull(view);
                View panel=root(a).findViewWithTag("formula_input_panel_r24");
                assertEquals(View.GONE,panel.getVisibility());
                assertTrue(view.performClick());
                assertTrue(panel.isShown());
                assertTrue(root(a).findViewWithTag("formula_input_bars_r24").isShown());
                assertTrue(view.performClick());
                assertEquals(View.GONE,panel.getVisibility());
            });
            click(screen,"位置图");
            loaded(screen,"本页可核对 6 期");
            var shown=new AtomicBoolean();
            long until=SystemClock.elapsedRealtime()+10000;
            while(!shown.get()&&SystemClock.elapsedRealtime()<until){
                screen.onActivity(a->{
                    View graph=root(a).findViewWithTag("formula_live_position_plot_r24");
                    var visible=new Rect();
                    if(graph!=null&&graph.getGlobalVisibleRect(visible)&&visible.height()>graph.getHeight()/2){
                        TextView summary=root(a).findViewWithTag("formula_live_position_count_r24");
                        String label=summary.getText().toString();
                        assertTrue(label,label.contains("覆盖 6/10 位")&&label.contains("已结信号 2")&&
                                label.contains("待结 1")&&label.contains("跳过 3"));
                        shown.set(true);
                    }
                });
                if(!shown.get())SystemClock.sleep(50);
            }
            assertTrue("position chart never reached the visible viewport",shown.get());
            capture(screen,"positions");
            click(screen,"前后段对照");
            screen.onActivity(a->{
                assertFalse(root(a).findViewWithTag("formula_live_position_plot_r24").isShown());
                assertTrue(root(a).findViewWithTag("formula_site_contrast_r24").isShown());
                View order=root(a).findViewWithTag("formula_board_order_r24");
                assertNotNull(order);assertTrue(order.performClick());
                View rows=root(a).findViewWithTag("formula_board_rankings_r24");
                assertTrue(rows.isShown());
                TextView top=rows.findViewWithTag("formula_board_place_r24_1");
                TextView tail=rows.findViewWithTag("formula_board_place_r24_10");
                TextView lead=root(a).findViewWithTag("formula_board_lead_r24");
                assertTrue(lead.getText().toString().contains("领先次高"));
                assertTrue(top.getText().toString().contains("原选"));
                assertFalse(tail.getText().toString().contains("原选"));
                assertTrue(tail.performClick());
                TextView cell=root(a).findViewWithTag("formula_board_cell_r24");
                assertTrue(cell.getText().toString().contains("未选"));
                assertFalse(cell.getText().toString().contains("本位开出"));
                assertTrue(root(a).findViewWithTag("formula_board_earlier_r24").performClick());
                assertTrue(rows.isShown());
                TextView moved=rows.findViewWithTag("formula_board_place_r24_1");
                assertNotSame(top,moved);
                assertTrue(moved.getText().toString().contains("原选"));
                assertTrue(cell.getText().toString().contains("已选"));
                assertTrue(order.performClick());assertFalse(rows.isShown());
            });
            click(screen,"回列表");loaded(screen,"十位联选");
            screen.onActivity(a->assertTrue(find(root(a),"位置图").isEnabled()));
        }
    }
}
