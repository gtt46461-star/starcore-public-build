package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaAccountsR24AndroidTest.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.*;

@RunWith(AndroidJUnit4.class)
public class FormulaPlotR24AndroidTest {
    static void tap(View v,float x,float y){
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
            MotionEvent e=MotionEvent.obtain(80,100,action,x,y,0);
            try{assertTrue(v.onTouchEvent(e));}finally{e.recycle();}
        }
    }
    @Test public void bothMetricsEveryBarAndBothEndsOfTheLedger(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);String id=observed(db,61);
            for(int i=0;i<12;i++)add(db,i);
            FormulaAccountsR24.Page selection=reader(db).load(SELECT,-1,"","","");
            FormulaAccountsR24.Page observation=reader(db).load(OBSERVE,-1,"",id,"");
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                Context app=ApplicationProvider.getApplicationContext();
                float density=app.getResources().getDisplayMetrics().density;
                int w=Math.round(density*302),h=Math.round(density*206);
                Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                try{
                    for(boolean money:new boolean[]{true,false})for(boolean curve:new boolean[]{true,false}){
                        AtomicInteger chosen=new AtomicInteger(-1);
                        FormulaPlotR24 plot=new FormulaPlotR24(app,curve?observation:selection,money,curve,0,chosen::set);
                        plot.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
                        plot.layout(0,0,w,h);plot.draw(new Canvas(image));
                        int n=curve?60:FormulaAccountsR24.PAGE;
                        assertEquals(n,plot.size());assertTrue(plot.x(n-1)>plot.x(0));
                        for(int i=0;i<n;i++){
                            tap(plot,plot.x(i),h*.45f);
                            assertEquals(i,chosen.get());assertTrue(plot.getContentDescription().toString().contains(plot.label(i)));
                        }
                        tap(plot,0,h*.5f);assertEquals(n-1,chosen.get());
                        assertEquals(money?(curve?41400:-300):(curve?1:.3),plot.value(n-1),1e-9);
                    }
                }finally{image.recycle();}
            });
        }
    }
    static TextView find(View view,String text){
        if(view instanceof TextView&&text.contentEquals(((TextView)view).getText()))return (TextView)view;
        if(view instanceof ViewGroup){
            ViewGroup g=(ViewGroup)view;
            for(int i=0;i<g.getChildCount();i++){
                TextView result=find(g.getChildAt(i),text);if(result!=null)return result;
            }
        }
        return null;
    }
    static View root(FormulaStatisticsActivityR24 a){return a.getWindow().getDecorView();}
    static void loaded(ActivityScenario<FormulaStatisticsActivityR24> screen,String snippet){
        long until=SystemClock.elapsedRealtime()+30000;
        AtomicBoolean ok=new AtomicBoolean();
        StringBuilder latest=new StringBuilder();
        while(SystemClock.elapsedRealtime()<until){
            screen.onActivity(a->{
                TextView selected=root(a).findViewWithTag("formula_selected_r24");
                if(selected!=null){
                    latest.setLength(0);latest.append(selected.getText());
                    ok.set(latest.toString().contains(snippet));
                }
            });
            if(ok.get())return;
            SystemClock.sleep(60);
        }
        fail("Missing "+snippet+" in "+latest);
    }
    static void empty(ActivityScenario<FormulaStatisticsActivityR24> screen,String snippet){
        long until=SystemClock.elapsedRealtime()+30000;
        AtomicBoolean found=new AtomicBoolean();
        while(SystemClock.elapsedRealtime()<until){
            screen.onActivity(a->{
                TextView v=root(a).findViewWithTag("formula_empty_r24");
                if(v==null)return;
                assertNull(root(a).findViewWithTag("formula_selected_r24"));
                assertNull(root(a).findViewWithTag("formula_plot_r24"));
                assertTrue(v.getText().toString(),v.getText().toString().contains(snippet));
                assertFalse(v.getText().toString().matches("(?s).*(%|[+-]?[0-9]+[.][0-9]+).*"));
                found.set(true);
            });
            if(found.get())return;
            SystemClock.sleep(60);
        }
        fail("Missing empty state "+snippet);
    }
    static void click(ActivityScenario<FormulaStatisticsActivityR24> s,String text){
        s.onActivity(a->{TextView v=find(root(a),text);assertNotNull(text,v);assertTrue(v.performClick());});
    }
    static void capture(ActivityScenario<FormulaStatisticsActivityR24> s,String name){
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        s.onActivity(a->{
            View v=root(a);
            Bitmap bitmap=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
            try(FileOutputStream w=new FileOutputStream(new File(a.getCacheDir(),"isolated-account-"+name+".png"))){
                v.draw(new Canvas(bitmap));assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,w));
            }catch(IOException e){throw new AssertionError(e);}
            finally{bitmap.recycle();}
        });
    }
    @Test public void isolatedScreenPagingMetricsAndRecreation(){
        Context app=ApplicationProvider.getApplicationContext();File f=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(f.getPath(),f.getPath().contains("/r30-instrumentation/"));
        assertFalse("fresh isolated test database required",f.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            replay(db);observed(db,61);for(int i=0;i<12;i++)add(db,i);
        }
        try(ActivityScenario<FormulaStatisticsActivityR24> screen=ActivityScenario.launch(FormulaStatisticsActivityR24.class)){
            loaded(screen,"+414.00");
            click(screen,"逐笔明细");loaded(screen,"第 60 笔");
            click(screen,"命中率");loaded(screen,"100.0%");
            screen.recreate();loaded(screen,"第 60 笔");
            screen.onActivity(a->assertTrue(find(root(a),"命中率").isSelected()));
            click(screen,"较早记录");loaded(screen,"202611270001");
            click(screen,"较新记录");loaded(screen,"第 60 笔");
            click(screen,"影子模拟净值");loaded(screen,"+414.00");
            capture(screen,"detail");
            click(screen,"回列表");loaded(screen,"+414.00");
            click(screen,"历史筛选");loaded(screen,"-3.00");
            click(screen,"命中率");loaded(screen,"30.0%");
            capture(screen,"history");
            click(screen,"下一页");loaded(screen,"-3.00");
            screen.onActivity(a->{assertNull(find(root(a),"下一页"));assertNotNull(find(root(a),"上一页"));});
            screen.recreate();loaded(screen,"-3.00");click(screen,"上一页");loaded(screen,"30.0%");
            click(screen,"正式出手");empty(screen,"来源不完整");
            capture(screen,"missing-real");
            click(screen,"刷新");click(screen,"逐期观察");
            loaded(screen,"+414.00");
        }
    }
}
