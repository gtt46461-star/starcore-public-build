package com.ethk3.novaonepro;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ChartViewportR24AndroidTest {
    private static final String KEY="p04_seven_counters";
    private static Panel testPanel(String label){
        return new Panel("charts","test","STACK","test fixture","0","test only","READY",
                Collections.singletonList(new Point(label,0,Double.NaN,Double.NaN,0,"zero",Double.NaN,
                        Double.NaN,new double[]{0})),null,null,Collections.singletonList("zero"));
    }
    private static Map<String,Object> observe(Context c,Panel p){
        Map<String,Object> row=new LinkedHashMap<>();
        ChartReadbackR24.record(row,KEY,p,true,ChartVisitsR24.read(c));
        return row;
    }
    @Test public void zeroBecomesVisibleOnlyAfterScroll() {
        Context app=ApplicationProvider.getApplicationContext();
        assertTrue(app.getNoBackupFilesDir().getPath().contains("r30-instrumentation"));
        Panel zero=testPanel("first"),second=testPanel("replaced");
        String signature=ChartVisitsR24.digest(zero);
        AtomicReference<ScrollView> scroll=new AtomicReference<>();
        AtomicReference<ChartVisitsR24.Page> session=new AtomicReference<>();
        try(ActivityScenario<ResearchTablesActivityR31> screen=ActivityScenario.launch(ResearchTablesActivityR31.class)){
            screen.onActivity(activity->{
                ScrollView owner=new ScrollView(activity);scroll.set(owner);
                LinearLayout vertical=new LinearLayout(activity);vertical.setOrientation(LinearLayout.VERTICAL);
                owner.addView(vertical);
                vertical.addView(new View(activity),new LinearLayout.LayoutParams(-1,
                        activity.getResources().getDisplayMetrics().heightPixels*2));
                ChartVisitsR24.Page visits=new ChartVisitsR24.Page(activity,"test-only");
                session.set(visits);
                vertical.addView(ChartMountR24.create(activity,zero,frame->visits.observe(KEY,signature,frame)));
                activity.setContentView(owner);
            });
            SystemClock.sleep(900);
            assertNull(observe(app,zero).get("shown"));
            screen.onActivity(activity->scroll.get().fullScroll(View.FOCUS_DOWN));
            long end=SystemClock.elapsedRealtime()+20000;
            Map<String,Object> row;
            do{
                SystemClock.sleep(120);row=observe(app,zero);
                if(Boolean.TRUE.equals(row.get("shown")))break;
            }while(SystemClock.elapsedRealtime()<end);
            assertEquals(row.toString(),true,row.get("shown"));
            assertNull(observe(app,second).get("shown"));
            screen.onActivity(a->{session.get().retire();scroll.get().scrollTo(0,0);});
            SystemClock.sleep(700);
            Map<String,Object> journal=ChartVisitsR24.read(app);
            assertEquals("CHECKSUM_VERIFIED",journal.get("status"));
            List<?> rows=(List<?>)journal.get("rows");
            assertEquals(1,rows.size());
            assertEquals(1L,((Map<?,?>)rows.get(0)).get("visibleMarks"));
            assertNotNull(((Map<?,?>)rows.get(0)).get("firstVisibleMs"));
        }
    }
}
