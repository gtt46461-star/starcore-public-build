package com.ethk3.novaonepro;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1;
import com.ethk3.novaonepro.strategyv2.ResearchFrameBoundR30R1;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static org.junit.Assert.*;

/** Run the R17 display samples against the actual compiled registry, widgets and Canvas. */
@RunWith(AndroidJUnit4.class)
public final class RenderControlsR24AndroidTest {
    private static void ui(java.util.function.Consumer<Context> action){
        Instrumentation runner=InstrumentationRegistry.getInstrumentation();
        AtomicReference<Throwable> error=new AtomicReference<>();
        Runnable check=()->{
            try{action.accept(runner.getTargetContext());}catch(Throwable bad){error.set(bad);}
        };
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())check.run();
        else runner.runOnMainSync(check);
        if(error.get()!=null)throw new AssertionError(error.get());
    }

    @Test public void pinnedHeadingIncludesTheExactOriginalTitleIconAndReaderDescription(){
        ui(context->{
            TextView title=new TextView(context);
            String id="status",raw="研究状态（同报告快照）";
            Panel status=new Panel("test",raw,"STATUS","source","","","WAITING_SOURCE",null,null);
            ChartHeadingR17.attach(title,id,status);
            String expected="status  "+raw;
            assertEquals(expected,R30GalleryCaptureR30.checkHeading(title,id,raw));
            assertThrows(AssertionError.class,()->R30GalleryCaptureR30.checkHeading(title,"R03",raw));
            for(String wrong:Arrays.asList(raw,"status "+raw,"status  "+expected,expected+"X")){
                title.setText(wrong);
                assertThrows(AssertionError.class,()->R30GalleryCaptureR30.checkHeading(title,id,raw));
            }
            title.setText(expected);title.setContentDescription("other");
            assertThrows(AssertionError.class,()->R30GalleryCaptureR30.checkHeading(title,id,raw));
            ChartHeadingR17.attach(title,id,status);
            title.setCompoundDrawablesRelative(null,null,null,null);
            assertThrows(AssertionError.class,()->R30GalleryCaptureR30.checkHeading(title,id,raw));
        });
    }

    @Test public void allHeadersHaveIconsAndPreserveMissingStatus(){
        ui(context->{
            TextView fallback=new TextView(context);
            ChartHeadingR17.attach(fallback,"interval",new Panel("test","interval","STATUS","source","","","WAITING_SOURCE",null,null));
            assertEquals("interval",fallback.getText().toString());
            Set<String> seen=new HashSet<>();
            for(ChartRegistryR31.Entry entry:ChartRegistryR31.all()){
                String id=entry.id;
                assertTrue(id,seen.add(id));
                ChartHeadingR17.Header spec=ChartHeadingR17.lookup(id);
                assertFalse(id,spec.title.isEmpty());assertNotEquals(id,id,spec.title);
                TextView title=new TextView(context);
                Panel missing=new Panel("test",id,"STATUS","source","","","WAITING_SOURCE",null,null);
                ChartHeadingR17.attach(title,id,missing);
                assertEquals(title.getText().toString(),R30GalleryCaptureR30.checkHeading(title,id,missing.title));
                assertTrue(title.getText().toString().contains(id));
                assertTrue(title.getContentDescription().toString().contains("WAITING_SOURCE"));
                android.graphics.drawable.Drawable glyph=title.getCompoundDrawablesRelative()[0];
                assertNotNull(id,glyph);assertTrue(id,glyph.getBounds().width()>0);
                Bitmap pixels=Bitmap.createBitmap(glyph.getBounds().width(),glyph.getBounds().height(),Bitmap.Config.ARGB_8888);
                try{
                    glyph.draw(new Canvas(pixels));
                    boolean visible=false;
                    for(int x=0;x<pixels.getWidth()&&!visible;x++)for(int y=0;y<pixels.getHeight();y++)
                        if(Color.alpha(pixels.getPixel(x,y))>0){visible=true;break;}
                    assertTrue("missing glyph "+id,visible);assertFalse(missing.canDraw());
                }finally{pixels.recycle();}
            }
            assertEquals(47,seen.size());
        });
    }

    private static Panel panel(int n,Map<String,Object> raw){
        return ResearchWorkbenchRepositoryR30R1.panel(ResearchGraphSpecsR30R1.ALL.get(n-1),
                ResearchFrameBoundR30R1.project(raw),"dataset","SELECT",321,"trace");
    }

    private static ResearchChartViewR82 render(Context context,Panel panel,boolean legend){
        ResearchChartViewR82 plot=new ResearchChartViewR82(context,panel);
        float dpi=context.getResources().getDisplayMetrics().density;
        plot.measure(View.MeasureSpec.makeMeasureSpec(Math.round(320*dpi),View.MeasureSpec.EXACTLY),
                     View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        plot.layout(0,0,plot.getMeasuredWidth(),plot.getMeasuredHeight());
        Bitmap pixels=Bitmap.createBitmap(plot.getWidth(),plot.getHeight(),Bitmap.Config.ARGB_8888);
        Set<String> labels=new HashSet<>();Set<Integer> colors=new HashSet<>();
        try{
            Canvas canvas=new Canvas(pixels){
                @Override public void drawText(String text,float x,float y,Paint p){
                    if(text.contains("axis-"))labels.add(text);
                    super.drawText(text,x,y,p);
                }
                @Override public void drawLine(float x,float y,float end,float bottom,Paint p){
                    if(x==Math.round(6*dpi)&&end==Math.round(24*dpi)&&y==bottom)colors.add(p.getColor());
                    super.drawLine(x,y,end,bottom,p);
                }
            };
            plot.draw(canvas);
            if(legend){
                assertEquals(labels.toString(),12,labels.size());assertEquals(12,colors.size());
            }
        }finally{pixels.recycle();}
        return plot;
    }

    @Test public void twelveSeriesAndCalibrationSupportMatchTheSelectedSample(){
        ui(context->{
            List<String> names=new ArrayList<>();List<Double> values=new ArrayList<>();
            for(int i=0;i<12;i++){names.add("axis-"+i);values.add(i==0?.1234:i==11?.9876:i*.075);}
            Panel multi=panel(2,Map.of("series",names,"points",List.of(
                    Map.of("label","ordinal:1","value",values.get(0),"stack",values,"n",64))));
            ResearchChartViewR82 lines=render(context,multi,true);
            assertEquals(12,lines.drawnDataElements());
            lines.openSample(0);
            String body=lines.getContentDescription().toString();
            assertTrue(body,body.contains("0.1234")&&body.contains("0.9876")&&body.contains("axis-11"));
            com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1.Spec spec=ResearchGraphSpecsR30R1.ALL.get(12);
            assertEquals("R13",spec.id);
            Map<String,Object> cal=Map.of("points",List.of(Map.of("label","confidence[0.3,0.4)",
                    "value",.25,"expected",.3501,"n",4,"binaryBrier",.19752001,"supported",false)));
            Panel checks=panel(13,cal);
            assertTrue(checks.note,checks.canDraw());
            assertEquals(Boolean.FALSE,checks.points.get(0).supported);
            ResearchChartViewR82 view=render(context,checks,false);
            assertEquals(1,view.drawnDataElements());
            String detail=view.sampleDescription(0);
            assertTrue(detail,detail.contains("0.3501")&&detail.contains("0.19752001")&&detail.contains("样本支持 不足"));
            Panel zero=panel(16,Map.of("points",List.of(Map.of("label","task","value",0,"stack",List.of(0),"n",2))));
            Panel missing=panel(16,Map.of("points",List.of(Map.of("label","task","n",2))));
            assertTrue(zero.canDraw());assertEquals(1,render(context,zero,false).drawnDataElements());
            assertFalse(missing.canDraw());assertNotEquals("HAS_DATA",missing.displayState);
        });
    }

    @Test public void largeToolbarCannotTakeTheChartViewportAndEveryActionRemainsReachable(){
        ui(context->{
            float scale=context.getResources().getDisplayMetrics().density;
            android.widget.LinearLayout root=new android.widget.LinearLayout(context);
            root.setOrientation(android.widget.LinearLayout.VERTICAL);
            ChartViewportR24 viewport=new ChartViewportR24(context);
            android.widget.LinearLayout first=viewport.row();
            final int[] refresh={0};
            android.widget.Button button=viewport.command(first,"刷新图表",1,v->refresh[0]++);
            viewport.command(first,"R27 工具",1,v->{});
            TextView status=new TextView(context);
            status.setText(java.util.Collections.nCopies(25,"读取进度与当前状态\n").toString());
            viewport.status(status);
            android.widget.LinearLayout last=viewport.row();
            android.widget.Button route=viewport.command(last,"公式统计 · 胜率与盈亏",1,v->refresh[0]+=10);
            android.widget.LinearLayout cards=new android.widget.LinearLayout(context);
            cards.setOrientation(android.widget.LinearLayout.VERTICAL);
            TextView title=new TextView(context);
            title.setText("标题与图面");
            cards.addView(title);
            View plot=new View(context);
            cards.addView(plot,new android.widget.LinearLayout.LayoutParams(-1,Math.round(scale*480)));
            viewport.attach(root,cards);
            for(int[] size:new int[][]{{320,540},{680,300},{280,360},{400,715}}){
                int width=Math.round(scale*size[0]),height=Math.round(scale*size[1]);
                root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
                root.layout(0,0,width,height);
                android.widget.ScrollView body=(android.widget.ScrollView)cards.getParent();
                assertTrue(viewport.getHeight()>0&&viewport.getHeight()<=height/3);
                assertEquals(height-viewport.getHeight(),body.getHeight());
                assertTrue(body.getHeight()-title.getHeight()>=body.getHeight()/5);
                assertTrue(viewport.controls.getHeight()>viewport.getHeight());
                viewport.scrollTo(0,0);assertTrue(button.performClick());
                viewport.scrollTo(0,viewport.controls.getHeight());
                assertTrue(viewport.getScrollY()>0);
                assertTrue(route.getBottom()+last.getTop()-viewport.getScrollY()<=viewport.getHeight());
                assertTrue(route.performClick());assertEquals(0,body.getScrollY());
            }
            assertEquals(44,refresh[0]);
        });
    }
}
