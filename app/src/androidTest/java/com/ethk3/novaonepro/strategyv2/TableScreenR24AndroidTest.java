package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.ResearchTablesActivityR31;
import com.ethk3.novaonepro.AppConfig;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.TableWindowR24AndroidTest.*;

public final class TableScreenR24AndroidTest {
    private static Button button(View v,String label){
        if(v instanceof Button&&label.contentEquals(((Button)v).getText()))return (Button)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            Button match=button(((ViewGroup)v).getChildAt(i),label);if(match!=null)return match;
        }
        return null;
    }
    private static View root(ResearchTablesActivityR31 a){return a.getWindow().getDecorView();}
    private static void tap(ActivityScenario<ResearchTablesActivityR31> screen,String label){
        screen.onActivity(a->{
            Button b=button(root(a),label);assertNotNull(b);assertTrue(b.isEnabled());assertTrue(b.performClick());
        });
    }
    private static String rawPage(ActivityScenario<ResearchTablesActivityR31> screen){
        StringBuilder page=new StringBuilder();
        screen.onActivity(a->{
            View r=root(a);
            ListView list=r.findViewWithTag("r24_table_list");
            if(list.getVisibility()==View.VISIBLE){
                for(int n=0;n<list.getCount();n++)page.append(list.getItemAtPosition(n));
            }else page.append(((TextView)r.findViewWithTag("r24_table_rows")).getText());
        });
        String text=page.toString();
        java.util.Map<?,?> value=(java.util.Map<?,?>)JsonR27.parse(text);
        java.util.Map<Object,Object> original=new java.util.TreeMap<>(value);
        Object receipt=original.remove("receiptSha256");
        assertEquals(receipt,StatsR27.sha256(JsonR27.write(original)));
        return text;
    }
    private static void expect(ActivityScenario<ResearchTablesActivityR31> screen,String scope,String content,boolean prev,boolean next){
        long deadline=SystemClock.elapsedRealtime()+30000;
        StringBuilder detail=new StringBuilder();AtomicBoolean ok=new AtomicBoolean();
        do{
            screen.onActivity(a->{
                View r=root(a);
                String applied=((TextView)r.findViewWithTag("r24_applied")).getText().toString();
                ListView list=r.findViewWithTag("r24_table_list");
                String text=list.getVisibility()==View.VISIBLE&&list.getCount()>0?
                        list.getItemAtPosition(0).toString():((TextView)r.findViewWithTag("r24_table_rows")).getText().toString();
                String measurement=String.valueOf(com.ethk3.novaonepro.R30RepairChartsAndroidTest.field(a,"readTimingR24"));
                detail.setLength(0);detail.append(measurement).append(" ").append(applied).append(" ").append(text,0,Math.min(text.length(),150));
                if(applied.contains(scope)&&text.contains(content)){
                    assertEquals(prev,button(r,"上一页").isEnabled());assertEquals(next,button(r,"下一页").isEnabled());ok.set(true);
                }
            });
            if(ok.get()){System.out.println("R24_TABLE_SCREEN "+detail.toString().split(" · ")[0]);return;}
            SystemClock.sleep(100);
        }while(SystemClock.elapsedRealtime()<deadline);
        fail("unexpected cursor "+detail);
    }
    @Test public void editAndAppliedFilterStayDistinctWhenPageIsRecreated(){
        Context app=ApplicationProvider.getApplicationContext();
        File f=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(f.getPath().contains("/r30-instrumentation/"));assertFalse(f.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            db.beginTransaction();
            try{schema(db);for(int i=0;i<40;i++)insert(db,i);db.setTransactionSuccessful();}
            finally{db.endTransaction();}
            try(ActivityScenario<ResearchTablesActivityR31> screen=ActivityScenario.launch(ResearchTablesActivityR31.class)){
                expect(screen,"已应用角色 全部","匹配 40",false,true);
                tap(screen,"校验原文");
                String first=rawPage(screen);
                tap(screen,"分行查看");
                expect(screen,"已应用角色 全部","匹配 40",false,true);
                tap(screen,"校验原文");assertEquals(first,rawPage(screen));
                tap(screen,"分行查看");
                screen.onActivity(a->((EditText)root(a).findViewWithTag("r24_role_edit")).setText("SELECT"));
                tap(screen,"下一页");expect(screen,"已应用角色 全部","匹配 40",true,false);
                screen.recreate();expect(screen,"已应用角色 全部","匹配 40",true,false);
                tap(screen,"读取");expect(screen,"已应用角色 SELECT","匹配 20",false,false);
                screen.onActivity(a->((EditText)root(a).findViewWithTag("r24_role_edit")).setText(""));
                tap(screen,"读取");expect(screen,"已应用角色 全部","匹配 40",false,true);
                db.execSQL("UPDATE r30r1_analysis_run SET recorded_at=100 WHERE run_id='run-100'");
                tap(screen,"下一页");expect(screen,"未核实","来源或顺序已变化",false,false);
                tap(screen,"校验原文");
                expect(screen,"未核实","来源或顺序已变化",false,false);
                tap(screen,"分行查看");
                screen.onActivity(a->{
                    for(int i=0;i<3;i++)assertTrue(button(root(a),"读取").performClick());
                    ((Spinner)root(a).findViewWithTag("r24_view")).setSelection(8);
                });
                expect(screen,"T09","EMPTY_NO_ROWS",false,false);
            }
        }
    }
}
