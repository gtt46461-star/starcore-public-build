package com.ethk3.novaonepro;

import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.view.View;
import android.view.ViewGroup;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.CanonicalAck35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;

@RunWith(AndroidJUnit4.class)
public final class ConsoleClockView35Test {
    @Test public void hiddenAndReplacedCardsNeverClaimThePriorDisplay()throws Exception{
        final ConsoleClockR35 confirmed,waiting;
        try(var db=SQLiteDatabase.create(null)){
            createSchema(db);
            tx(db,()->commit(db));
            observe(db,at(4900,4905,0));
            confirmed=ConsoleClockR35.read(db,TARGET);
            waiting=ConsoleClockR35.read(db,BASE);
        }
        // Attach just the inflated real card to a visible lab window. No
        // synthetic target or state is written to the application store.
        Intent intent=new Intent(ApplicationProvider.getApplicationContext(),DiagnosisActivity.class)
                .putExtra("title","本地时钟测试").putExtra("body","测试").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try(var scenario=ActivityScenario.<DiagnosisActivity>launch(intent)){
            scenario.onActivity(activity->{
                View root=activity.getLayoutInflater().inflate(R.layout.activity_main,null,false);
                ConsoleClockViewR35 view=root.findViewById(R.id.txt_early_clock);
                assertSame(view,root.findViewWithTag("r35_target_clock"));
                ((ViewGroup)view.getParent()).removeView(view);
                view.setVisibility(View.INVISIBLE);
                activity.setContentView(view);
                view.reset(TARGET);
                view.bind(confirmed);
                assertTrue(view.getText().toString().contains("已确认 +4905 ms"));
                assertTrue(view.performClick());
            });
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity->{
                ConsoleClockViewR35 view=activity.findViewById(R.id.txt_early_clock);
                assertTrue(view.getText().toString().contains("本页首次绘制 未记录"));
                view.setVisibility(View.VISIBLE);
            });
            var visible=new AtomicBoolean();
            for(int i=0;i<40&&!visible.get();i++){
                Thread.sleep(150);
                scenario.onActivity(activity->{
                    ConsoleClockViewR35 view=activity.findViewById(R.id.txt_early_clock);
                    String text=view.getText().toString();
                    visible.set(text.contains("本页首次绘制 ")&&!text.contains("本页首次绘制 未记录"));
                });
            }
            assertTrue("no visible frame",visible.get());
            scenario.onActivity(activity->{
                ConsoleClockViewR35 view=activity.findViewById(R.id.txt_early_clock);
                view.reset(BASE);
                view.bind(confirmed);
                assertFalse(view.isEnabled());
                assertFalse(view.getText().toString().contains(TARGET));
                view.bind(waiting);
                assertTrue(view.isEnabled());
                assertTrue(view.getText().toString().contains("无正式冻结原件"));
                assertFalse(view.getText().toString().contains("+4905"));
                assertTrue(view.performClick());
                assertFalse(view.getText().toString().contains("上期计划"));
            });
        }
    }
}
