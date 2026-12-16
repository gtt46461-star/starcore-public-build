package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.ChartsActivityR83;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.app.AlertDialog;
import android.view.View;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Robolectric;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** Host activity control for selection, stale reads and state restoration.
 * Run with R24_STUDY=chart-switch and the matching isolated inspection APK. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,packageName="com.starcore.research.r13.inspection",qualifiers="w360dp-h540dp-port")
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class ChartSwitchR24Host{
    static Object get(Object a,String k)throws Exception{
        java.lang.reflect.Field f=a.getClass().getDeclaredField(k);f.setAccessible(true);return f.get(a);
    }
    static Button button(ChartsActivityR83 a){
        return a.getWindow().getDecorView().findViewWithTag("r24_browse_position");
    }
    static AlertDialog open(ChartsActivityR83 a)throws Exception{
        assertTrue(button(a).performClick());
        ShadowLooper.idleMainLooper();
        AlertDialog dialog=(AlertDialog)get(a,"chooser");
        assertTrue(dialog.isShowing());
        assertEquals(11,dialog.getListView().getCount());
        return dialog;
    }
    static void pick(ChartsActivityR83 a,int index)throws Exception{
        AlertDialog d=open(a);
        ListView list=d.getListView();
        list.setSelectionFromTop(index,0);
        ShadowLooper.idleMainLooper();
        View item=list.getChildAt(index-list.getFirstVisiblePosition());
        assertNotNull(item);
        LinearLayout cards=(LinearLayout)get(a,"charts");
        View stale=new View(a);
        cards.addView(stale);
        CancellationSignal old=(CancellationSignal)get(a,"pending");
        assertTrue(list.performItemClick(item,index,list.getItemIdAtPosition(index)));
        assertTrue(old.isCanceled());assertNotSame(old,get(a,"pending"));
        assertNull(stale.getParent());
        ShadowLooper.idleMainLooper();
        assertNull(get(a,"chooser"));assertEquals(index,get(a,"browsePosition"));
    }
    @Test public void navigate()throws Exception{
        Bundle b=new Bundle();
        try(var controller=Robolectric.buildActivity(ChartsActivityR83.class)){
            var a=controller.setup().get();
            assertEquals(0,get(a,"browsePosition"));
            var dialog=open(a);
            CancellationSignal pending=(CancellationSignal)get(a,"pending");
            dialog.cancel();ShadowLooper.idleMainLooper();
            assertSame(pending,get(a,"pending"));
            assertEquals(0,get(a,"browsePosition"));
            pick(a,3);
            pick(a,10);
            assertTrue(button(a).getText().toString().contains("第10位"));
            controller.saveInstanceState(b);
        }
        try(var controller=Robolectric.buildActivity(ChartsActivityR83.class)){
            var a=controller.create(b).start().restoreInstanceState(b).resume().visible().get();
            assertEquals(10,get(a,"browsePosition"));
            assertTrue(button(a).getText().toString().contains("第10位"));
            pick(a,0);
            assertTrue(button(a).getText().toString().contains("自动"));
            AlertDialog d=open(a);controller.pause().stop();
            assertFalse(d.isShowing());assertNull(get(a,"chooser"));
        }
        System.out.println("HOST_ONLY cancel automatic 3 10 recreate automatic stop OK");
    }
}
