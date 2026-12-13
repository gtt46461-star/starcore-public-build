package com.ethk3.novaonepro;

import android.app.Instrumentation;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.r952.ResearchChartViewR82;
import com.ethk3.novaonepro.strategyv2.*;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class OriginalChartR24AndroidTest {
    static Object property(ResearchChartViewR82 view,String name)throws Exception{
        Field f=ResearchChartViewR82.class.getDeclaredField(name);f.setAccessible(true);return f.get(view);
    }
    @SuppressWarnings("unchecked")
    static void draw(Panel panel)throws Exception{
        Instrumentation runner=InstrumentationRegistry.getInstrumentation();
        AtomicReference<Throwable> problem=new AtomicReference<>();
        Runnable render=()->{
            Bitmap canvas=Bitmap.createBitmap(1080,960,Bitmap.Config.ARGB_8888);
            try{
                ResearchChartViewR82 v=new ResearchChartViewR82(runner.getTargetContext(),panel);
                v.measure(View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(960,View.MeasureSpec.EXACTLY));
                v.layout(0,0,1080,960);
                v.draw(new Canvas(canvas));assertNull(property(v,"lastDrawingFailure"));
                assertTrue(panel.title,v.drawnDataElements()>0);
                if("GRAPH".equals(panel.kind)){
                    assertEquals(panel.drawableNodes+panel.drawableEdges,v.drawnDataElements());
                    Map<String,float[]> centers=(Map<String,float[]>)property(v,"nodes");
                    Set<String> locations=new HashSet<>();
                    for(int i=0;i<panel.points.size();i++){
                        Point point=panel.points.get(i);float[] xy=centers.get(point.label);
                        assertNotNull(point.label,xy);assertTrue(locations.add(Arrays.toString(xy)));
                        assertTrue(xy[0]>0&&xy[0]<1080&&xy[1]>0&&xy[1]<960);
                        MotionEvent tap=MotionEvent.obtain(100,120,MotionEvent.ACTION_UP,xy[0],xy[1],0);
                        try{v.onTouchEvent(tap);}finally{tap.recycle();}
                        assertEquals(point.label,i,property(v,"selected"));
                        assertFalse(point.details.isEmpty());
                    }
                }
                System.out.println("R24_DRAW_ORIGINAL "+panel.title+" nodes="+panel.drawableNodes+" edges="
                        +panel.drawableEdges+" marks="+v.drawnDataElements()+" scope=ENGINEERING_ONLY");
            }catch(Throwable e){problem.set(e);}finally{canvas.recycle();}
        };
        if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())render.run();
        else runner.runOnMainSync(render);
        if(problem.get()!=null)throw new AssertionError(panel.title,problem.get());
    }
    @Test public void actualPairedStudiesCanBeSelectedAfterCommit()throws Exception{
        Set<String> requested=new LinkedHashSet<>(Arrays.asList("R01","R02","R05","R06","R07","R08","R10","R12","R15"));
        for(ResearchGraphSpecsR30R1.Spec spec:ResearchGraphSpecsR30R1.ALL){
            if(!requested.remove(spec.id))continue;
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                System.out.println("R24_PAIRED_CHART "+spec.id);
                StudyPageR24Fixture.build(db,spec);
                db.execSQL("PRAGMA query_only=ON");
                Panel panel=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group).read(spec,null);
                assertTrue(panel.title+" "+panel.status+" "+panel.note,panel.canDraw());
                assertFalse(panel.points.isEmpty());
                if("R05".equals(spec.id)){
                    assertTrue(panel.note,panel.note.contains("核实训练 1"));
                    assertTrue(panel.edges.size()>=3);assertTrue(panel.points.size()>=4);
                }
                if("R07".equals(spec.id))assertTrue(panel.note,panel.note.contains("暂无已核对的出生记录"));
                if("R08".equals(spec.id)){
                    assertEquals(2,panel.points.size());assertEquals(1,panel.edges.size());
                    assertTrue(panel.note,panel.note.contains("暂无对应的子代训练回执"));
                }
                draw(panel);
            }
        }
        assertTrue(requested.toString(),requested.isEmpty());
    }
    @Test public void signedExpertPairsCalibrationServiceAndRemovalAreReadable()throws Exception{
        for(ResearchGraphSpecsR30R1.Spec spec:ResearchGraphSpecsR30R1.ALL){
            if(!Arrays.asList("R09","R13","R16","R17").contains(spec.id))continue;
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                MemoryR24AndroidTest.displayFixture(db,spec.id);
                db.execSQL("PRAGMA query_only=ON");
                ResearchWorkbenchRepositoryR30R1.Page page=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group);
                Panel panel=page.read(spec,null);
                assertTrue(panel.title+" "+panel.status+" "+panel.note,panel.canDraw());
                if("R09".equals(spec.id)){
                    assertEquals(2,panel.points.size());assertTrue(panel.note,panel.note.contains("原始处方共 2"));
                    assertTrue(panel.points.get(0).value*panel.points.get(1).value<0);
                }
                if("R13".equals(spec.id))assertTrue(panel.note,panel.note.contains("ECE")&&panel.note.contains("暂无已核对的出生记录"));
                if("R17".equals(spec.id)){
                    assertEquals(2,panel.points.size());assertEquals(1,panel.edges.size());
                    assertTrue(panel.points.get(1).details.contains("复验"));
                }
                if(OriginalResearchR24.supports(spec.id)){
                    Map<String,Object> details=new OriginalResearchR24.Reader(db,spec.id,"",3).read(0);
                    assertFalse(details.toString(),details.isEmpty());
                }
                draw(panel);
            }
        }
    }
    @Test public void originalsRenderWithoutSelectOrCacheAndEveryGraphNodeIsSelectable()throws Exception{
        for(ResearchGraphSpecsR30R1.Spec spec:ResearchGraphSpecsR30R1.ALL){
            if(!Arrays.asList("R11","R14","R18").contains(spec.id))continue;
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                if("R11".equals(spec.id))ConfirmationReadR24AndroidTest.evaluate(db);
                else if("R14".equals(spec.id))NeuralReadR24AndroidTest.setUp(db);
                else ExactGraphR24AndroidTest.setup(db,3);
                db.execSQL("PRAGMA query_only=ON");
                ResearchWorkbenchRepositoryR30R1.Page page=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group);
                Panel panel=page.read(spec,null);
                assertTrue(panel.title+" "+panel.status+" "+panel.note,panel.canDraw());draw(panel);
            }
        }
    }
}
