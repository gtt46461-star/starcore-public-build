package com.ethk3.novaonepro;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.r952.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static com.ethk3.novaonepro.OriginalChartR24AndroidTest.property;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ChartTouchR24AndroidTest {
    private static int dp(Context c,int n) {return Math.round(c.getResources().getDisplayMetrics().density*n);}
    private static void tap(ResearchChartViewR82 view,int type,float x,float y) {
        MotionEvent event=MotionEvent.obtain(10,100,type,x,y,0);
        try{view.onTouchEvent(event);}finally{event.recycle();}
    }
    private static void draw(ResearchChartViewR82 view,int width) throws Exception {
        view.measure(View.MeasureSpec.makeMeasureSpec(dp(view.getContext(),width),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        view.layout(0,0,view.getMeasuredWidth(),view.getMeasuredHeight());
        Bitmap bitmap=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        try{view.draw(new Canvas(bitmap));assertNull(property(view,"lastDrawingFailure"));}
        finally{bitmap.recycle();}
    }
    private static void checkHeat(Context context) throws Exception {
        double tiny=1.125609806635133E-6;
        Point single=new Point("全盘",tiny,Double.NaN,Double.NaN,12,"未舍入");
        ResearchChartViewR82 compact=new ResearchChartViewR82(context,new Panel(
                "research-workbench","R07","HEATMAP","test","test","","OK",Collections.singletonList(single),null));
        draw(compact,320);
        assertEquals(1,compact.drawnDataElements());
        assertTrue(compact.sampleDescription(0).contains(Double.toString(tiny)));
        List<Point> sample=new ArrayList<>();List<String> names=new ArrayList<>();
        for(int i=0;i<28;i++){
            String full=String.format(Locale.ROOT,"%064x/%064x",12,i+100);
            names.add(full);sample.add(new Point(full,i==3?Double.NaN:i,Double.NaN,Double.NaN,1,"test only"));
        }
        Panel panel=new Panel(new Panel("research-workbench","R12","HEATMAP","test","test","","OK",
                sample,null),Collections.singletonList("对照"),names);
        for(int w:new int[]{320,360,412,640}){
            ResearchChartViewR82 v=new ResearchChartViewR82(context,panel);
            AtomicInteger opens=new AtomicInteger();
            v.setOnClickListener(view->opens.incrementAndGet());
            int checked=0;
            for(;;){
                draw(v,w);
                HeatGridR24 g=v.heatGrid();assertNotNull(g);
                assertEquals(g.end-g.start-(g.start<=3&&g.end>3?1:0),v.drawnDataElements());
                int clicks=opens.get();
                if(checked>0){
                    tap(v,MotionEvent.ACTION_UP,g.left+1,g.top+1);
                    assertEquals("finger started on retired page",clicks,opens.get());
                    assertEquals(-1,property(v,"selected"));
                }
                for(int i=g.start;i<g.end;i++){
                    int x=g.x(i),y=g.y(i);
                    tap(v,MotionEvent.ACTION_DOWN,x+1,y+2);tap(v,MotionEvent.ACTION_UP,x+1,y+2);
                    assertEquals(i,property(v,"selected"));assertEquals(++clicks,opens.get());
                    assertEquals(names.get(i),panel.points.get((Integer)property(v,"selected")).label);
                    tap(v,MotionEvent.ACTION_UP,x+g.side,y+2);assertEquals(-1,property(v,"selected"));
                    tap(v,MotionEvent.ACTION_UP,x,y-1);assertEquals(-1,property(v,"selected"));
                    assertEquals(clicks,opens.get());checked++;
                }
                if(g.page+1>=g.pages)break;
                tap(v,MotionEvent.ACTION_DOWN,g.left+1,g.top+1);v.turnHeatPage(1);
            }
            assertEquals(28,checked);
        }
    }
    private static void checkLines(Context context)throws Exception{
        List<String> names=new ArrayList<>();double[] scores=new double[12];
        for(int i=0;i<12;i++){names.add("dimension-"+i);scores[i]=i==0?Double.NaN:i;}
        Point only=new Point("sample",Double.NaN,Double.NaN,Double.NaN,12,"",Double.NaN,Double.NaN,scores);
        Panel lines=new Panel("test","R02","LINES","test","test","","OK",Collections.singletonList(only),null,null,names);
        ResearchChartViewR82 v=new ResearchChartViewR82(context,lines);
        draw(v,320);assertEquals(11,v.drawnDataElements());
        for(int i=0;i<11;i++)v.showSeries(i,false);
        draw(v,320);assertEquals(1,v.drawnDataElements());
        double[] r=ChartGeometryR82.range(scores);
        float x=ChartGeometryR82.x(0,1,dp(context,56),v.getWidth()-dp(context,18));
        float y=ChartGeometryR82.y(11,r[0],r[1],dp(context,217),v.getHeight()-dp(context,50));
        tap(v,MotionEvent.ACTION_UP,x,y);assertEquals(11,property(v,"selectedComponent"));
        tap(v,MotionEvent.ACTION_UP,x,dp(context,8));assertEquals(-1,property(v,"selected"));
        v.showSeries(11,false);draw(v,320);assertEquals(0,v.drawnDataElements());
        Point zero=new Point("A",0,Double.NaN,Double.NaN,0,"",Double.NaN,Double.NaN,new double[]{0,Double.NaN});
        v=new ResearchChartViewR82(context,new Panel("test","R16","STACK","test","test","","OK",
                Collections.singletonList(zero),null,null,Arrays.asList("cpu","missing")));
        draw(v,320);assertEquals(1,v.drawnDataElements());
    }
    @Test public void tinyCaptionKeepsTheFullObservationInDetails() {
        assertEquals("约 0.0000011256",ResearchChartViewR82.cellLabelR24(1.125609806635133E-6));
        assertEquals("-0.75",ResearchChartViewR82.cellLabelR24(-.75));
        assertEquals("0",ResearchChartViewR82.cellLabelR24(0.));
        assertEquals("无有效观测",ResearchChartViewR82.cellLabelR24(Double.NaN));
        assertTrue(ResearchChartViewR82.cellLabelR24(Double.MAX_VALUE).length()<=16);
        assertFalse("0".equals(ResearchChartViewR82.cellLabelR24(1.e-24)));
    }
    @Test public void exactMatrixAndSeriesTouches() {
        Instrumentation runner=InstrumentationRegistry.getInstrumentation();
        AtomicReference<Throwable> error=new AtomicReference<>();
        Runnable render=()->{
            try{checkHeat(runner.getTargetContext());checkLines(runner.getTargetContext());}
            catch(Throwable t){error.set(t);}
        };
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())render.run();
        else runner.runOnMainSync(render);
        if(error.get()!=null)throw new AssertionError("matrix and series touch",error.get());
    }
}
