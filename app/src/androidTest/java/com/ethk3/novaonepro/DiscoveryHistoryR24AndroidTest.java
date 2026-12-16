package com.ethk3.novaonepro;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.DiscoverySummaryR24;
import com.ethk3.novaonepro.strategyv2.RuntimeR27;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaPlotR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class DiscoveryHistoryR24AndroidTest {
    private static void visible(ActivityScenario<FormulaStatisticsActivityR24> screen,boolean detail){
        long end=SystemClock.elapsedRealtime()+30000;
        AtomicBoolean found=new AtomicBoolean();
        while(SystemClock.elapsedRealtime()<end){
            screen.onActivity(a->{
                TextView v=root(a).findViewWithTag("formula_discovery_detail");
                if(v==null)return;
                if(!detail){found.set(v.getVisibility()==View.GONE);return;}
                String text=v.getText().toString();
                if(v.getVisibility()!=View.VISIBLE||!text.contains("第 5 代"))return;
                assertTrue(text,text.contains("第 3 代")&&text.contains("记录不完整")&&text.contains("独立于本页盈亏"));
                assertFalse(text,text.contains("第 2 代")||text.contains("第 6 代")||text.contains("%"));
                found.set(true);
            });
            if(found.get())return;
            SystemClock.sleep(60);
        }
        fail("history section not ready");
    }
    @Test public void onlySelectedHistoryReadsThreeMainGenerationsWithoutWriting() {
        Context app=ApplicationProvider.getApplicationContext();
        File path=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(path.getPath().contains("/r30-instrumentation/"));assertFalse(path.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            bounded(db);
        }
        Intent open=new Intent(app,FormulaStatisticsActivityR24.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("openFormalAccount",true);
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(open)){
            empty(screen,"来源不完整");
            screen.onActivity(a->assertNull(root(a).findViewWithTag("formula_discovery")));
            click(screen,"历史筛选");visible(screen,false);
            click(screen,"查看最近三代的筛选记录");visible(screen,true);
            click(screen,"收起筛选记录");visible(screen,false);
            click(screen,"查看最近三代的筛选记录");click(screen,"正式出手");
            empty(screen,"来源不完整");
            screen.onActivity(a->assertNull(root(a).findViewWithTag("formula_discovery_detail")));
            click(screen,"历史筛选");visible(screen,false);
            screen.recreate();visible(screen,false);
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            assertEquals(6,android.database.DatabaseUtils.queryNumEntries(db,"r27_generation"));
        }
    }

    static void bounded(SQLiteDatabase db){
        assertTrue(DiscoverySummaryR24.recent(db,new CancellationSignal()).contains("暂无"));
        db.execSQL("CREATE TABLE r27_generation(generation INTEGER,loop TEXT,dataset_hash TEXT,"
                +"detail_json TEXT,PRIMARY KEY(loop,generation))");
        String source="0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        for(int i=1;i<=6;i++){
            String record="{\"generation\":"+i+",\"datasetHash\":\""+source+"\"}";
            if(i==4)record="{";
            if(i==3)record=new String(new char[400000]).replace('\0','x');
            db.execSQL("INSERT INTO r27_generation VALUES(?,?,?,?)",
                    new Object[]{i,i==6?"MAIN":RuntimeR27.LOOP,source,record});
        }
        var stop=new CancellationSignal();
        String text=DiscoverySummaryR24.recent(db,stop);
        assertTrue(text,text.startsWith("第 5 代")&&text.contains("本代未记录公式搜索")&&text.contains("第 3 代"));
        assertEquals(2,text.split("未通过核对",-1).length-1);
        assertFalse(text.contains("第 6 代")||text.contains("第 2 代"));
        stop.cancel();
        assertThrows(OperationCanceledException.class,()->DiscoverySummaryR24.recent(db,stop));
    }
}
