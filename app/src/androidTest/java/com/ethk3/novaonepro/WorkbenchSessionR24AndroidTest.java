package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.R30RepairChartsAndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class WorkbenchSessionR24AndroidTest {
    private static Button button(View v,String text){
        if(v instanceof Button&&text.contentEquals(((Button)v).getText()))return (Button)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            Button b=button(((ViewGroup)v).getChildAt(i),text);
            if(b!=null)return b;
        }
        return null;
    }
    private static void tap(ResearchWorkbenchActivityR30R1 activity,String label){
        Button target=button(activity.getWindow().getDecorView(),label);
        assertNotNull(label,target);assertTrue(target.performClick());
    }
    private static void snapshot(ResearchWorkbenchActivityR30R1 a,int group,ResearchCardsR24 result){
        View view=a.getWindow().getDecorView();
        Bitmap bitmap=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        String name="workbench-"+group;
        try(FileOutputStream bytes=new FileOutputStream(new File(a.getCacheDir(),name+".png"));
                PrintWriter out=new PrintWriter(new File(a.getCacheDir(),name+".txt"),"UTF-8")){
            view.draw(new Canvas(bitmap));
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes));
            out.println(BuildConfig.SOURCE_COMMIT_R26+" isolated engineering fixture, no future or formal data");
            out.println("dimensions="+bitmap.getWidth()+"x"+bitmap.getHeight());
            for(String id:result.panels.keySet()){
                ResearchVisualDataR82.Panel p=result.panels.get(id);
                out.println(id+" "+p.status+" "+p.sourceScope+" "+p.finitePointCount+" "+result.displays.get(id));
            }
        }catch(IOException error){throw new AssertionError(error);}
        finally{bitmap.recycle();}
    }
    static void ready(ActivityScenario<ResearchWorkbenchActivityR30R1> screen,int group,String text,
                      String status,boolean picture){
        long end=SystemClock.elapsedRealtime()+65_000L;
        AtomicBoolean match=new AtomicBoolean();
        StringBuilder last=new StringBuilder();
        do{
            screen.onActivity(a->{
                LinearLayout rows=cards(a);
                ResearchCardsR24 page=(ResearchCardsR24)field(a,"page");
                last.setLength(0);last.append(((TextView)field(a,"status")).getText());
                if(page==null||rows.getChildCount()!=6||page.changed)return;
                for(int i=0;i<6;i++){
                    String id=String.format(Locale.ROOT,"R%02d",6*group+i+1);
                    if(!id.equals(rows.getChildAt(i).getTag()))return;
                    assertNotNull(button(rows.getChildAt(i),"查看来源与分析口径"));
                    assertNotNull(button(rows.getChildAt(i),"浏览已保存的研究帧"));
                }
                if(group==0){
                    ResearchVisualDataR82.Panel p=page.panels.get("R05");
                    last.append(' ').append(p.status).append(' ').append(p.note);
                    if(!p.note.contains(text)||status!=null&&!status.equals(p.status))return;
                }
                if(picture)snapshot(a,group,page);
                match.set(true);
            });
            if(match.get())return;
            SystemClock.sleep(250L);
        }while(SystemClock.elapsedRealtime()<end);
        fail("Group "+group+" expected "+text+" got "+last);
    }

    @Test public void foregroundReceiptRefreshSwitchStopAndArchive()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=app.getDatabasePath(AppConfig.DB_NAME);
        assertTrue(file.getAbsolutePath().contains("/r30-instrumentation/"));
        assertFalse(file.exists());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            ReplayDatasetR27 data=ResearchHeadR24AndroidTest.create(db);
            ResearchHeadR24AndroidTest.waitForStudents(db,data);
            try(ActivityScenario<ResearchWorkbenchActivityR30R1> s=ActivityScenario.launch(ResearchWorkbenchActivityR30R1.class)){
                ready(s,0,"WAITING_STUDENT_DATASET","WAITING_ANALYSIS",false);
                String run=ResearchHeadR24AndroidTest.publish(db,data);
                ready(s,0,run,null,true);
                s.onActivity(a->{
                    tap(a,"质量与应用");tap(a,"结构与归因");tap(a,"创造与融合");
                });
                ready(s,1,"",null,true);
                s.onActivity(a->tap(a,"质量与应用"));
                ready(s,2,"",null,true);
                s.recreate();
                ready(s,2,"",null,false);
                s.onActivity(a->tap(a,"结构与归因"));
                ready(s,0,run,null,false);
                s.onActivity(a->assertTrue(button(cards(a).getChildAt(4),"浏览已保存的研究帧").performClick()));
                AtomicBoolean opened=new AtomicBoolean();
                long end=SystemClock.elapsedRealtime()+20_000;
                while(!opened.get()&&SystemClock.elapsedRealtime()<end){
                    s.onActivity(a->{
                        ResearchArchiveR24 archive=(ResearchArchiveR24)field(a,"archive");
                        ResearchArchiveR24.Read read=(ResearchArchiveR24.Read)field(archive,"current");
                        if(read!=null){
                            assertTrue(read.description.contains(run));assertNull(read.older);assertNull(read.newer);
                            assertEquals("HISTORICAL_WINDOW",read.panel.status);
                            archive.dismiss();
                            opened.set(true);
                        }
                    });
                    if(!opened.get())SystemClock.sleep(150);
                }
                assertTrue("original archive did not open",opened.get());
                s.moveToState(androidx.lifecycle.Lifecycle.State.CREATED);
                db.execSQL("DELETE FROM r30r1_chart_cache WHERE run_id=?",new Object[]{run});
                s.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
                ready(s,0,"展示投影待恢复","WAITING_ANALYSIS",false);
            }
        }
    }
}
