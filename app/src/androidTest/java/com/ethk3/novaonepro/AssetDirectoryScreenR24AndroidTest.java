package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.view.*;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.find;

@RunWith(AndroidJUnit4.class)
public final class AssetDirectoryScreenR24AndroidTest {
    static View root(AssetDirectoryActivityR24 a){return a.getWindow().getDecorView();}
    static void click(ActivityScenario<AssetDirectoryActivityR24> s,String button){
        s.onActivity(a->{
            var b=find(root(a),button);assertNotNull(button,b);assertTrue(button,b.isEnabled());
            assertTrue(b.performClick());
        });
    }
    static void await(ActivityScenario<AssetDirectoryActivityR24> s,String part){
        long until=SystemClock.elapsedRealtime()+30000;
        AtomicReference<String> msg=new AtomicReference<>("");
        while(SystemClock.elapsedRealtime()<until){
            s.onActivity(a->{
                TextView result=root(a).findViewWithTag("asset_summary_r24");
                msg.set(result.getText().toString());
                assertTrue(find(root(a),"全部关闭").isEnabled());
            });
            if(msg.get().contains(part))return;
            SystemClock.sleep(80);
        }
        fail(part+" missing in "+msg.get());
    }
    @Test public void readOnlyNavigationRejectsBrokenOriginalAfterReopen(){
        Context app=ApplicationProvider.getApplicationContext();
        File file=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(file.getPath(),file.getPath().contains("/r30-instrumentation/"));assertFalse(file.exists());
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){ArbitrationR24AndroidTest.populate(db,true);}
        try(var screen=ActivityScenario.launch(AssetDirectoryActivityR24.class)){
            click(screen,"影子排序");click(screen,"逐期仲裁");await(screen,"SHADOW|MODEL_NOT_PROVEN");
            screen.recreate();await(screen,"202610010010");
            screen.onActivity(a->{
                assertNotNull(find(root(a),"公式盈亏"));assertFalse(find(root(a),"上期").isEnabled());
                assertFalse(find(root(a),"下期").isEnabled());
                for(int i=0;i<=AssetDirectoryR24.FACTORS;i++)
                    assertNotNull(find(root(a),AssetDirectoryR24.name(i)));
            });
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("DELETE FROM r974_prediction_rejection WHERE candidate_id='R958-F-b'");
            }
            click(screen,"刷新核对");await(screen,"无法核实");
            screen.onActivity(a->assertTrue(find(root(a),"查期号").isEnabled()));
        }
    }
}
