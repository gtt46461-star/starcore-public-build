package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ExpertFlowR24AndroidTest {
    private static Map<String,Object> row(String label,int a,int b,int n){
        var p=new LinkedHashMap<String,Object>();
        p.put("label",label);p.put("gateVerifiedR24",true);p.put("position",0);
        p.put("jointLossR24","TEN_ALIGNED_ROWS_HALF_BRIER_PER_DRAW_1");
        p.put("matchedBoards",n);p.put("rankedBoards",n);p.put("siteDifferences",a==b?0:n);
        p.put("n",n/64*64);p.put("completeBlocks",n/64);
        var totals=new ArrayList<>(Collections.nCopies(20,0));
        totals.set(a*2,n);totals.set(b*2+1,n);
        var pairs=new ArrayList<>(Collections.nCopies(100,0));
        pairs.set(a*10+b,n);
        p.put("siteChoicesR24",totals);p.put("sitePairsR24",pairs);
        if(n>=256)p.put("value",-0.006);
        return p;
    }
    @SafeVarargs private static Panel panel(Map<String,Object>... rows){
        var spec=ResearchGraphSpecsR30R1.group(1).stream().filter(s->s.id.equals("R09")).findFirst().get();
        var frame=new LinkedHashMap<String,Object>();
        frame.put("points",Arrays.asList(rows));
        return ResearchWorkbenchRepositoryR30R1.panel(spec,frame,"fixture","SELECT",997L,"fixture");
    }
    @Test public void freshCountsAllowInspectionWithoutGainWhileMissingOrDamagedCountsFailClosed(){
        var p=panel(row("E03",9,3,11));
        assertTrue(ExpertFlowR24.available(p));assertFalse(Double.isFinite(p.points.get(0).value));
        assertFalse(ExpertFlowR24.available(panel(row("E03",1,0,0))));
        Map<String,Object> damaged=row("E04",2,8,372);damaged.put("siteDifferences",1);
        assertThrows(IllegalArgumentException.class,()->panel(damaged));
        damaged.remove("sitePairsR24");
        assertFalse(ExpertFlowR24.available(panel(damaged)));
        assertFalse(ExpertFlowR24.available(new Panel(p.page,p.title,p.kind,p.source,p.window,p.note,
                "SOURCE_ERROR",p.points,p.edges)));
    }
    @Test public void compactTouchGridKeepsParentRowsAndChildColumnsWhenPaging(){
        Panel p=panel(row("E04",9,0,456),row("E07",4,4,88));
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context c=ApplicationProvider.getApplicationContext();
            ExpertFlowR24 view=new ExpertFlowR24(c,p);
            int width=ResearchRunCardR24.dp(view.root,320),height=ResearchRunCardR24.dp(view.root,536);
            view.root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
            view.root.layout(0,0,width,height);
            Bitmap frame=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            try{view.root.draw(new Canvas(frame));}finally{frame.recycle();}
            assertEquals(width,view.root.getWidth());assertTrue(view.close.getHeight()>0);
            assertFalse(view.prev.isEnabled());assertTrue(view.next.isEnabled());
            assertEquals("456",view.cells[90].getText().toString());
            assertTrue(view.cells[90].isSelected());assertTrue(view.cells[90].getWidth()>0);
            assertTrue(view.cells[9].performClick());
            assertEquals("父第 1 位 → 子第 10 位    0 期",view.selection.getText().toString());
            assertFalse(view.cells[90].isSelected());assertTrue(view.cells[9].isSelected());
            assertTrue(view.next.performClick());assertFalse(view.next.isEnabled());
            assertEquals("88",view.cells[44].getText().toString());assertTrue(view.cells[44].isSelected());
            assertTrue(view.stats.getText().toString().contains("同位 88 期"));
            assertTrue(view.summary.getText().toString().contains("完整块不足"));
            assertTrue(view.prev.performClick());assertTrue(view.cells[90].isSelected());
        });
    }
}
