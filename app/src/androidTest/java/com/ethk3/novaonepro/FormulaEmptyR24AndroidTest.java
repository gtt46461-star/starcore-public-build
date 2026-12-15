package com.ethk3.novaonepro;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.*;
import static com.ethk3.novaonepro.FormulaAccountsR24AndroidTest.*;

/** An empty, readable ledger must not be rendered as a rate of zero.
 * Construct the database only inside a new test-runner sandbox. */
@RunWith(AndroidJUnit4.class)
public final class FormulaEmptyR24AndroidTest {
    @Test public void noDenominatorShowsEmptyOnDirectOpenAndRecreation(){
        Context app=ApplicationProvider.getApplicationContext();
        File path=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(path.getPath().contains("/r30-instrumentation/"));
        assertFalse("fresh isolated database required",path.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            authorization(db,1);
            // Empty only the old test receipt collection. Other tables retain
            // their hits and P/L: the app must not infer any formal sample.
            assertTrue(db.delete("r974_exact_real_receipt",null,null)>0);
            var empty=reader(db).load(FormulaWindowR24.Domain.REAL,-1,"","","");
            assertTrue(empty.items.isEmpty());
            assertEquals(FormulaWindowR24.Domain.REAL.empty,empty.status);
        }
        Intent open=new Intent(app,FormulaStatisticsActivityR24.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("openFormalAccount",true);
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(open)){
            empty(screen,"暂无样本");
            click(screen,"命中率");empty(screen,"暂无样本");
            screen.recreate();empty(screen,"暂无样本");
            capture(screen,"empty-formal");
            click(screen,"逐期观察");empty(screen,"来源不完整");
            click(screen,"正式出手");empty(screen,"暂无样本");
        }
    }
}
