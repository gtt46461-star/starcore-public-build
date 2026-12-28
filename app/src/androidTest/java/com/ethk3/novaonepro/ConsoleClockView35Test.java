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

    private static void waitFocus(ActivityScenario<DiagnosisActivity> scenario,boolean want)throws Exception{
        var observed=new AtomicBoolean();
        for(int i=0;i<40&&!observed.get();i++){
            scenario.onActivity(activity->observed.set(activity.hasWindowFocus()==want));
            if(!observed.get())Thread.sleep(150);
        }
        assertTrue("lab window did not reach focus="+want,observed.get());
    }

    @Test public void anUnfocusedDrawStaysUnrecordedUntilTheFirstRefocusedFrame()throws Exception{
        int flag=android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        Intent intent=new Intent(ApplicationProvider.getApplicationContext(),DiagnosisActivity.class)
                .putExtra("title","焦点恢复测试").putExtra("body","测试").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try(var scenario=ActivityScenario.<DiagnosisActivity>launch(intent)){
            waitFocus(scenario,true);
            scenario.onActivity(activity->activity.getWindow().addFlags(flag));
            waitFocus(scenario,false);
            var frames=new java.util.concurrent.CountDownLatch(1);
            scenario.onActivity(activity->{
                var view=new ConsoleClockViewR35(activity,null);
                view.setId(R.id.txt_early_clock);
                view.reset(TARGET);
                view.bind(ConsoleClockR35.missing(TARGET,ConsoleClockR35.WAIT));
                assertTrue(view.performClick());
                view.getViewTreeObserver().addOnDrawListener(frames::countDown);
                activity.setContentView(view);
            });
            assertTrue("missing unfocused draw",frames.await(6,java.util.concurrent.TimeUnit.SECONDS));
            scenario.onActivity(activity->{
                ConsoleClockViewR35 view=activity.findViewById(R.id.txt_early_clock);
                assertFalse(view.hasWindowFocus());
                assertTrue(view.getText().toString().contains("本页首次绘制 未记录"));
                activity.getWindow().clearFlags(flag);
            });
            waitFocus(scenario,true);
            var text=new java.util.concurrent.atomic.AtomicReference<String>();
            for(int i=0;i<40&&text.get()==null;i++){
                scenario.onActivity(activity->{
                    ConsoleClockViewR35 view=activity.findViewById(R.id.txt_early_clock);
                    var row=view.getText().toString();
                    if(row.contains("本页首次绘制 ")&&!row.contains("本页首次绘制 未记录"))text.set(row);
                });
                if(text.get()==null)Thread.sleep(150);
            }
            assertNotNull("no first frame after regaining focus",text.get());
            scenario.onActivity(activity->{
                ConsoleClockViewR35 view=activity.findViewById(R.id.txt_early_clock);
                view.bind(ConsoleClockR35.missing(TARGET,ConsoleClockR35.WAIT));
                assertEquals(text.get(),view.getText().toString());
            });
        }
    }
}
