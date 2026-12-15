package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AssetDirectoryScreenR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class FactorChartR24AndroidTest {
    @Test public void fourPairedBlocksRenderAndDisappearWhenAnOriginalIsLost()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(file.getPath(),file.getPath().contains("/r30-instrumentation/"));assertFalse(file.exists());
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            com.ethk3.novaonepro.r952.FactorFrontierR24AndroidTest.renderFixture(db);
        }
        try(var screen=ActivityScenario.launch(AssetDirectoryActivityR24.class)){
            click(screen,"因子对照");await(screen,"实验组开发期领先");
            screen.recreate();await(screen,"实验组开发期领先");
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            screen.onActivity(a->{
                View tree=root(a),chart=tree.findViewWithTag("factor_blocks_r24");
                assertNotNull(chart);assertTrue(chart.isShown());assertTrue(chart.getHeight()>0);
                assertTrue(chart.getContentDescription().toString().contains("第 4 段，对照 6，实验 30"));
                Bitmap frame=Bitmap.createBitmap(tree.getWidth(),tree.getHeight(),Bitmap.Config.ARGB_8888);
                try(FileOutputStream output=new FileOutputStream(new File(a.getCacheDir(),"isolated-factor-control.png"))){
                    tree.draw(new Canvas(frame));assertTrue(frame.compress(Bitmap.CompressFormat.PNG,100,output));
                }catch(IOException e){throw new AssertionError(e);}
                finally{frame.recycle();}
            });
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("DELETE FROM r24_screen_timing WHERE generation=2");
            }
            click(screen,"刷新核对");await(screen,"R24_OPPORTUNITY_TIMING_COVERAGE");
            screen.onActivity(a->assertNull(root(a).findViewWithTag("factor_blocks_r24")));
        }
    }
}
