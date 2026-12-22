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
    @Test public void oneCellKeepsItsValueWithoutFullHeightAndNarrowGridKeepsPaging(){
        try(ActivityScenario<ResearchTablesActivityR31> screen=ActivityScenario.launch(ResearchTablesActivityR31.class)){
            screen.onActivity(activity->{
                float density=activity.getResources().getDisplayMetrics().density;
                for(int columns:new int[]{1,20}){
                    var points=new ArrayList<Point>();var labels=new ArrayList<String>();
                    for(int i=0;i<columns;i++){
                        points.add(new Point("数据 "+i,i/10.,Double.NaN,Double.NaN,1,"来源",Double.NaN,
                                Double.NaN,new double[]{i}));
                        labels.add("列 "+i);
                    }
                    Panel plain=new Panel("research-workbench","矩阵","HEATMAP","test","1","fixture","READY",
                            points,null,null,Collections.emptyList());
                    var mounted=(LinearLayout)ChartMountR24.create(activity,
                            new Panel(plain,Collections.singletonList("行一"),labels));
                    int width=Math.round(302*density);
                    mounted.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                    mounted.layout(0,0,width,mounted.getMeasuredHeight());
                    var plot=(com.ethk3.novaonepro.r952.ResearchChartViewR82)mounted.getChildAt(0);
                    assertTrue(plot.getHeight()<=Math.ceil(120*density));
                    var bitmap=android.graphics.Bitmap.createBitmap(width,plot.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
                    try{
                        plot.draw(new android.graphics.Canvas(bitmap));
                        assertTrue(plot.drawnDataElements()>0);
                        LinearLayout bar=mounted.findViewWithTag("research_heat_controls_r24");
                        assertEquals(View.VISIBLE,bar.getChildAt(1).getVisibility());
                        if(columns==1){
                            assertEquals(1,plot.drawnDataElements());
                            assertEquals(View.GONE,bar.getChildAt(0).getVisibility());
                            assertEquals(View.GONE,bar.getChildAt(2).getVisibility());
                        }else{
                            assertTrue(plot.heatPages()>1);assertTrue(bar.getChildAt(2).performClick());
                            assertEquals(1,plot.heatPage());
                            assertTrue(bar.getChildAt(0).performClick());assertEquals(0,plot.heatPage());
                        }
                    }finally{bitmap.recycle();}
                }
            });
        }
    }
    @Test public void zeroBecomesVisibleOnlyAfterScroll() {
        Context app=ApplicationProvider.getApplicationContext();
        assertTrue(app.getNoBackupFilesDir().getPath().contains("r30-instrumentation"));
        Panel zero=testPanel("first"),second=testPanel("replaced");
        String signature=ChartVisitsR24.digest(zero);
        AtomicReference<ScrollView> scroll=new AtomicReference<>();
        AtomicReference<com.ethk3.novaonepro.r952.ResearchChartViewR82> plot=new AtomicReference<>();
        AtomicReference<String> lastFrame=new AtomicReference<>("none");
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
                View child=ChartMountR24.create(activity,zero,frame->{
                    lastFrame.set("submitted="+frame.submitted+" visible="+frame.visible+" fault="+frame.failure);
                    visits.observe(KEY,signature,frame);
                });
                vertical.addView(child);
                plot.set(R30GalleryCaptureR30.findChart(child));
                activity.setContentView(owner);
            });
            long until=SystemClock.elapsedRealtime()+20000;
            AtomicReference<Boolean> ready=new AtomicReference<>(false);
            AtomicReference<String> bounds=new AtomicReference<>("unobserved");
            do{
                screen.onActivity(a->{
                    ScrollView v=scroll.get();
                    ready.set(v.hasWindowFocus()&&v.isLaidOut()&&plot.get().isLaidOut()&&plot.get().getHeight()>0);
                    bounds.set("focused="+v.hasWindowFocus()+" attached="+v.isAttachedToWindow()+" scroll="+v.isLaidOut()+
                            "/"+v.getHeight()+" plot="+plot.get().isLaidOut()+"/"+plot.get().getHeight());
                    if(ready.get())v.scrollTo(0,0);
                });
                if(!ready.get())SystemClock.sleep(150);
            }while(!ready.get()&&SystemClock.elapsedRealtime()<until);
            assertTrue("window not ready "+bounds.get(),ready.get());
            SystemClock.sleep(700);
            screen.onActivity(a->assertFalse(plot.get().getLocalVisibleRect(new android.graphics.Rect())));
            assertNull(observe(app,zero).get("shown"));
            screen.onActivity(activity->{
                ScrollView owner=scroll.get();
                android.graphics.Rect r=new android.graphics.Rect();
                plot.get().getDrawingRect(r);owner.offsetDescendantRectToMyCoords(plot.get(),r);
                owner.scrollTo(0,r.centerY()-owner.getHeight()/2);
                assertTrue("actually scrolled",owner.getScrollY()>0);
            });
            long end=SystemClock.elapsedRealtime()+20000;
            Map<String,Object> row;
            do{
                SystemClock.sleep(120);row=observe(app,zero);
                if(Boolean.TRUE.equals(row.get("shown")))break;
            }while(SystemClock.elapsedRealtime()<end);
            AtomicReference<String> geometry=new AtomicReference<>();
            screen.onActivity(activity->{
                android.graphics.Rect visible=new android.graphics.Rect();
                boolean intersects=plot.get().getLocalVisibleRect(visible);
                geometry.set("y="+scroll.get().getScrollY()+" h="+plot.get().getHeight()+" focus="+plot.get().hasWindowFocus()+
                        " shown="+plot.get().isShown()+" intersects="+intersects+" "+visible+" marks="+plot.get().drawnDataElements());
                assertTrue(geometry.get(),intersects);
            });
            assertEquals(geometry.get()+" last="+lastFrame.get()+" "+ChartVisitsR24.read(app),true,row.get("shown"));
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
