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
    @Test public void fourScaleChartSelectsThePredrawRecordEvenBelowThePositionRows()throws Exception{
        BoardTrailR24.Sample[] frames;
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String id=com.ethk3.novaonepro.strategyv2.BoardFeedReaderR24AndroidTest.chartWithPending(db);
            var item=reader(db).load(OBSERVE,-1,"",id,"",false,true).items.get(0);
            frames=BoardTrailR24.copy(item.boards);
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context app=ApplicationProvider.getApplicationContext();
            var picked=new AtomicInteger(-1);
            var trail=new BoardTrailR24(app,frames,picked::set);
            float d=app.getResources().getDisplayMetrics().density;
            int w=Math.round(d*258),h=Math.round(d*240);
            trail.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            trail.layout(0,0,w,h);
            var bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            try{
                trail.draw(new Canvas(bitmap));
                for(int j=0;j<frames.length;j++){
                    for(int k=0;k<4;k++){
                        float x=trail.center(j),y=h-d*(78-16*k);
                        assertEquals(BoardTrailR24.hue(.25),bitmap.getPixel((int)x,(int)y));
                        tap(trail,x,y);
                        assertEquals(j,picked.get());
                        String label=trail.getContentDescription().toString();
                        assertTrue(label,label.startsWith(frames[j].issue+" 期"));
                        assertTrue(label,label.contains("冻结前反馈 "+(46-j)+" 期"));
                    }
                }
                assertNotEquals(BoardTrailR24.hue(.25),BoardTrailR24.hue(.75));
                assertThrows(IllegalArgumentException.class,()->BoardTrailR24.hue(Double.NaN));
                var mixed=frames.clone();mixed[1]=new BoardTrailR24.Sample("other",2,false);
                assertThrows(IllegalArgumentException.class,()->new BoardTrailR24(app,mixed,picked::set));
            }finally{bitmap.recycle();}
        });
    }
    @Test public void allSitesAppearWithoutTurningPendingOrSkippedRowsIntoLosses()throws Exception{
        com.ethk3.novaonepro.strategyv2.BoardReceiptR24.Positions sites;
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String id=com.ethk3.novaonepro.strategyv2.BoardFeedReaderR24AndroidTest.chartWithPending(db);
            var r=reader(db);var page=r.load(OBSERVE,-1,"","","",false,true);
            var item=r.load(OBSERVE,page.ceiling,"",id,"",false,true).items.get(0);
            sites=com.ethk3.novaonepro.strategyv2.BoardReceiptR24.positions(item.boards);
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context app=ApplicationProvider.getApplicationContext();
            var view=new BoardDistributionR24(app,sites);
            String label=view.getContentDescription().toString();
            for(int i=1;i<=10;i++)assertTrue(label,label.contains("第 "+i+" 位，选位 "+(i<5?0:1)+" 次"));
            assertTrue(label,label.contains("待结 1 次"));
            assertTrue(label,label.contains("第 10 位，选位 1 次，已结信号 0 次"));
            float d=app.getResources().getDisplayMetrics().density;
            int w=Math.round(d*258),h=Math.round(d*252);
            view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            view.layout(0,0,w,h);
            Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            try{
                view.draw(new Canvas(image));
                for(int j=0;j<10;j++){
                    int color=image.getPixel(w/4,(int)((j+.5)*h/10));
                    assertEquals(sites.actions(j)>0,color==0xff5485b8||color==0xff54dbc5);
                }
            }finally{image.recycle();}
        });
    }
    @Test public void allSixtyOriginalsRemainSelectableInOrderAlongTheTenPositions(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context app=ApplicationProvider.getApplicationContext();
            int n=60;var rows=new BoardTrailR24.Sample[n];
            for(int i=0;i<n;i++)rows[i]=new BoardTrailR24.Sample("p"+(n-i),i%10+1,i%3==0);
            var choice=new AtomicInteger(-1);
            var trail=new BoardTrailR24(app,rows,choice::set);
            float density=app.getResources().getDisplayMetrics().density;
            int w=Math.round(density*258),h=Math.round(density*168);
            trail.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            trail.layout(0,0,w,h);
            Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            try{
                trail.draw(new Canvas(image));
                assertTrue(trail.center(n-1)<trail.center(0));assertEquals(-1,trail.hit(0));assertEquals(-1,trail.hit(w));
                for(int i=n-1;i>=0;i--){
                    tap(trail,trail.center(i),h*.45f);
                    assertEquals(i,choice.get());
                    String label=trail.getContentDescription().toString();
                    assertTrue(label,label.startsWith("p"+(n-i)+" 期，原选第 "+(i%10+1)+" 位"));
                    assertTrue(label,label.contains(i%3==0?"发出信号":"跳过"));
                }
                for(int key:new int[]{KeyEvent.KEYCODE_DPAD_LEFT,KeyEvent.KEYCODE_DPAD_RIGHT}){
                    assertTrue(trail.onKeyDown(key,new KeyEvent(KeyEvent.ACTION_DOWN,key)));
                    assertEquals(key==KeyEvent.KEYCODE_DPAD_LEFT?1:0,choice.get());
                }
                // Scroll through the chart: no accidental selection.
                for(int a:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP}){
                    MotionEvent e=MotionEvent.obtain(80,150,a,trail.center(9),a==MotionEvent.ACTION_MOVE?h*.85f:h*.25f,0);
                    try{trail.onTouchEvent(e);}finally{e.recycle();}
                }
                assertEquals(0,choice.get());
            }finally{image.recycle();}
            try{new BoardTrailR24.Sample("no-site",0,false);fail();}catch(IllegalArgumentException expected){}
        });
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
            screen.onActivity(a->{
                assertTrue(find(root(a),"命中率").isSelected());
                View plot=root(a).findViewWithTag("formula_plot_r24");
                assertTrue(plot.getContentDescription().toString().contains("参考目标 35%"));
            });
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
