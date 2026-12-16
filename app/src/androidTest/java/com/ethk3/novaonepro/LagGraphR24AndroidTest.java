package com.ethk3.novaonepro;

import android.app.Instrumentation;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LagGraphR24AndroidTest {
    static void draw(ResearchVisualDataR82.Panel p)throws Exception{
        Instrumentation runner=InstrumentationRegistry.getInstrumentation();
        AtomicReference<Throwable> problem=new AtomicReference<>();
        Runnable render=()->{
            Bitmap canvas=Bitmap.createBitmap(1080,1280,Bitmap.Config.ARGB_8888);
            try{
                LagGraphR24 graph=new LagGraphR24(runner.getTargetContext(),p,null);
                assertSame(p,graph.original);
                assertSame(p.lag,graph.window);
                assertEquals(0,graph.plot.currentEdges());
                assertEquals(0,graph.plot.drawSerial());
                graph.plot.measure(View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(1280,View.MeasureSpec.EXACTLY));
                graph.plot.layout(0,0,1080,1280);
                android.view.ViewGroup page=(android.view.ViewGroup)graph.targetLabel.getParent();
                android.widget.Button forward=(android.widget.Button)page.getChildAt(2);
                assertEquals("下一位",forward.getText().toString());
                int edges=0,taps=0;
                for(int at=0;at<4;at++){
                    if(at>0)graph.tabs[at].performClick();
                    assertEquals(LagGraphR24.LAGS[at],graph.lag);
                    for(int target=1;target<=10;target++){
                        assertEquals(target,graph.target);
                        assertEquals("目标 P"+target,graph.targetLabel.getText().toString());
                        assertEquals(0,graph.plot.currentEdges());
                        long serial=graph.plot.drawSerial();
                        graph.plot.draw(new Canvas(canvas));edges+=graph.plot.rendered;
                        assertTrue(graph.plot.rendered>0&&graph.plot.rendered<=9);
                        assertEquals(graph.plot.rendered,graph.plot.currentEdges());
                        assertTrue(graph.plot.drawSerial()>serial);
                        assertTrue(graph.plot.getContentDescription().toString().contains("目标 P"+target));
                        for(int s=1;s<=10;s++){
                            MotionEvent event=MotionEvent.obtain(3,5,MotionEvent.ACTION_UP,17,(s-.5f)*128,0);
                            try{assertTrue(graph.plot.onTouchEvent(event));}finally{event.recycle();}
                            assertEquals(s,graph.source);
                            assertEquals("跨位关系图，已选 "+p.lag.edge(s,target,graph.lag).label()+
                                    "，目标 P"+target+"，"+graph.heading.getText(),graph.plot.getContentDescription().toString());
                            assertTrue(graph.details.getText().toString().contains(p.lag.edge(s,target,graph.lag).label()));
                            assertTrue(graph.details.getText().toString().contains(p.lag.tensor));
                            assertTrue(graph.samples.getText().toString().contains(p.lag.sample(s,target,graph.lag,0)));
                            taps++;
                        }
                        graph.next.performClick();
                        assertTrue(graph.samples.getText().toString().contains(p.lag.sample(10,target,graph.lag,8)));
                        graph.previous.performClick();assertEquals(0,graph.start);
                        assertTrue(forward.performClick());
                        assertEquals(target%10+1,graph.target);
                        assertEquals(0,graph.plot.currentEdges());
                    }
                }
                System.out.println("R24_CH5_UI taps="+taps+" signedEdges="+edges+" tensor="+p.lag.tensor);
            }catch(Throwable t){problem.set(t);}
            finally{canvas.recycle();}
        };
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())render.run();
        else runner.runOnMainSync(render);
        if(problem.get()!=null)throw new AssertionError(problem.get());
    }
    @Test public void intersectionReopensTheWholeSameRunWithTenPositions()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.displayFixture(db,"R04");
            for(ResearchGraphSpecsR30R1.Spec spec:ResearchGraphSpecsR30R1.ALL)if("R04".equals(spec.id)){
                ResearchVisualDataR82.Panel p=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group).read(spec,null);
                assertTrue(p.status+" "+p.note,p.canDraw()&&p.intersection!=null);
                assertEquals(64,p.intersection.owner.length());assertTrue(p.intersection.size>100);
                for(int pos=1;pos<=10;pos++){
                    int seen=0;for(int i=0;i<p.intersection.size;i+=8)seen+=p.intersection.page(pos,i).size();
                    assertEquals(p.intersection.size,seen);
                }
                return;
            }
            fail("missing R04");
        }
    }
    @Test public void committedTensorReopensThroughWorkbenchWithDistinctTaps()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            LagBirthR24AndroidTest.displayFixture(db);
            db.execSQL("PRAGMA query_only=ON");
            for(ResearchGraphSpecsR30R1.Spec spec:ResearchGraphSpecsR30R1.ALL)if("R03".equals(spec.id)){
                ResearchVisualDataR82.Panel p=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group).read(spec,null);
                assertTrue(p.status+" "+p.note,p.canDraw()&&p.lag!=null&&p.drawableEdges>0);
                draw(p);return;
            }
            fail("missing R03");
        }
    }
}
