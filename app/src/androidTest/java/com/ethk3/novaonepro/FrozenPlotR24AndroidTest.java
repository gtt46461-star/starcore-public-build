package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.*;
import static org.junit.Assert.*;

/** Actual account screen in the disposable instrumentation namespace only. */
@RunWith(AndroidJUnit4.class)
public final class FrozenPlotR24AndroidTest {
    @Test public void trainedModelShowsOnlyTwoSettlementsAndSurvivesRecreation()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File f=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(f.getPath(),f.getPath().contains("/r30-instrumentation/"));
        assertFalse("fresh isolated test database required",f.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            new FrozenAccountR24AndroidTest().exercise(db);
        }
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(FormulaStatisticsActivityR24.class)){
            click(screen,"模型观察");loaded(screen,"已结预测覆盖 2/4");
            loaded(screen,"未冻结 1");loaded(screen,"待结 1");loaded(screen,"命中 1 / 2");
            click(screen,"命中率");loaded(screen,"50.0%");
            capture(screen,"model-observation");
            click(screen,"逐笔明细");loaded(screen,"第 2 笔");loaded(screen,"202611270162");
            loaded(screen,"结算凭据");screen.recreate();loaded(screen,"第 2 笔");
            screen.onActivity(a->{
                assertTrue(find(root(a),"模型观察").isSelected());
                assertTrue(find(root(a),"命中率").isSelected());
                assertNotNull(root(a).findViewWithTag("formula_plot_r24"));
            });
            click(screen,"模型单注回算");loaded(screen,"第 2 笔");
            capture(screen,"model-settlement");
            click(screen,"回列表");loaded(screen,"已结预测覆盖 2/4");
            click(screen,"正式出手");empty(screen,"来源不完整");
            click(screen,"模型观察");loaded(screen,"命中 1 / 2");
        }
    }
}
