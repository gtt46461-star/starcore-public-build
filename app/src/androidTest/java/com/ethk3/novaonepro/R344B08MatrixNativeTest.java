package com.ethk3.novaonepro;

import android.app.Instrumentation;
import android.content.Intent;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class R344B08MatrixNativeTest {
    @Test public void tableNavigationFollowsActualBoundariesAndReopensFilter() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                String dataset = StatsR27.sha256("B08 signed pagination");
                SQLiteDatabase db = store.writable();
                db.beginTransaction();
                try {
                    for (int i = 0; i < 14; i++) {
                        int bytes = i < 7 ? 70000 : i < 12 ? 125000 : i == 12 ? 263000 : 100;
                        char[] summary = new char[bytes];
                        Arrays.fill(summary,'a');
                        String run = StatsR27.sha256(dataset + i);
                        db.execSQL("INSERT INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                                new Object[]{run,dataset,run,"SYNTHETIC",BuildConfig.SOURCE_COMMIT_R26,1,0,1,
                                        StatsR27.sha256(new String(summary)),"COMMITTED",new String(summary),9000-i});
                    }
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
                Instrumentation ui = InstrumentationRegistry.getInstrumentation();
                ResearchTablesActivityR31 page = (ResearchTablesActivityR31) ui.startActivitySync(
                        new Intent(app, ResearchTablesActivityR31.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                List<Map<String,Object>> observations = new ArrayList<>();
                try {
                    View root=page.getWindow().getDecorView();
                    ui.runOnMainSync(() -> {
                        first(root,EditText.class,null).setText("SYNTHETIC");
                        first(root,Button.class,"读取").performClick();
                    });
                    for (int i=0;i<5;i++) {
                        int offset=new int[]{0,7,11,7,0}[i];
                        if (i>0) click(ui,root,i<3?"下一页":"上一页");
                        observations.add(observe(ui,page,"SYNTHETIC",offset,14L));
                    }
                    click(ui,root,"下一页");
                    observe(ui,page,"SYNTHETIC",7,14L);
                    click(ui,root,"下一页");
                    observe(ui,page,"SYNTHETIC",11,14L);
                    click(ui,root,"下一页");
                    Map<String,Object> blocked=observe(ui,page,"SYNTHETIC",12,14L);
                    checks.equal("READ_ERROR",blocked.get("status"),"oversized first row");
                    checks.equal(13L,blocked.get("nextOffset"),"only the blocked original skipped");
                    observations.add(blocked);
                    click(ui,root,"下一页");
                    observations.add(observe(ui,page,"SYNTHETIC",13,14L));
                    ui.runOnMainSync(() -> {
                        first(root,EditText.class,null).setText("FUTURE");
                        first(root,Button.class,"读取").performClick();
                    });
                    observations.add(observe(ui,page,"FUTURE",0,null));
                } finally {
                    ui.runOnMainSync(page::finish);
                    ui.waitForIdleSync();
                }
                long actual=DatabaseUtils.longForQuery(db,"SELECT count(*) FROM r30r1_analysis_run WHERE dataset_hash=?",new String[]{dataset});
                checks.equal(14L,actual,"table navigation preserved the rows");
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",dataset,"read-only paginated fixture");
                checks.record("pages",observations);
                checks.record("preserved",actual);
            } finally {
                store.close();
            }
        });
    }

    private static void click(Instrumentation ui,View root,String title) {
        ui.runOnMainSync(() -> {
            Button button=first(root,Button.class,title);
            assertNotNull(button);
            assertTrue(button.isEnabled());
            assertTrue(button.performClick());
        });
    }

    private static <T extends TextView> T first(View view,Class<T> type,String text) {
        if(type.isInstance(view)) {
            T match=type.cast(view);
            if(text==null||text.contentEquals(match.getText())) return match;
        }
        if(view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) {
                T match=first(group.getChildAt(i),type,text);
                if(match!=null) return match;
            }
        }
        return null;
    }

    private static Map<String,Object> observe(Instrumentation ui,ResearchTablesActivityR31 page,
                                               String role,long offset,Long total) throws Exception {
        TextView contents=(TextView)R30RepairChartsAndroidTest.field(page,"contents");
        long deadline=SystemClock.elapsedRealtime()+20000;
        while(SystemClock.elapsedRealtime()<deadline) {
            AtomicReference<CharSequence> value=new AtomicReference<>();
            ui.runOnMainSync(()->value.set(contents.getText()));
            String text=value.get().toString();
            if(text.startsWith("{")) {
                Map<?,?> actual=(Map<?,?>)JsonR27.parse(text);
                if(((Number)actual.get("offset")).longValue()==offset &&
                        role.equals(((Map<?,?>)actual.get("filters")).get("role"))) {
                    if(total!=null) assertEquals(total.longValue(),((Number)actual.get("totalMatchingRows")).longValue());
                    Map<String,Object> result=new LinkedHashMap<>();
                    for(String key:Arrays.asList("id","offset","nextOffset","shown","hasMore","status","reason",
                            "totalMatchingRows","paginationConsistency","filterHash","readSourceVersion"))
                        result.put(key,actual.get(key));
                    result.put("role",role);
                    return result;
                }
            }
            SystemClock.sleep(40);
        }
        throw new AssertionError("Missing actual page at "+offset+" for "+role);
    }
}
