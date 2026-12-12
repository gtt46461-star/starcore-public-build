package com.ethk3.novaonepro.r952;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Replay the uncommitted suffix of the original R342 synthetic registration
 * fixture on a closed copy of its interrupted sandbox. Never reinstall or
 * reinsert the committed prefix. Separate from original time-limit acceptance. */
@RunWith(AndroidJUnit4.class)
public class HistoryContinuationR24AndroidTest {
    private static int count(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table,null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }
    private static Models.Draw fixture(int i,long first){
        Models.Draw d=new Models.Draw();
        d.issue=String.format(Locale.ROOT,"20261125%04d",i);
        d.openTime=first+(i-1)*60000L;d.fetchTime=d.openTime+100;
        for(int j=0;j<10;j++)d.numbers[j]=1+(i+j)%10;
        return d;
    }
    private static long verify(SQLiteDatabase db,int total){
        long first=0;int n=0;
        try(Cursor c=db.rawQuery("SELECT d.issue,d.open_time,d.draw_hash_v2,d.dirty,a.canonical_draw_hash,a.status"
                +" FROM draws d LEFT JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+" a ON a.target_issue=d.issue ORDER BY d.issue",null)){
            while(c.moveToNext()){
                if(n==0)first=c.getLong(1);
                Models.Draw d=fixture(++n,first);
                assertEquals(d.issue,c.getString(0));assertEquals(d.openTime,c.getLong(1));assertEquals(0,c.getInt(3));
                assertEquals(DrawHashR36.sha256V2(d),c.getString(2));assertEquals(c.getString(2),c.getString(4));
                assertEquals("CONFIRMED_CANONICAL_DRAW",c.getString(5));
            }
        }
        assertEquals(total,n);return first;
    }
    @Test public void originalHistoryReceiptAndOnlyTheMissingSuffix(){
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        DbStore store=R343TrainingNativeTest.open(app);
        long start=SystemClock.elapsedRealtime();
        try{
            SQLiteDatabase db=store.readable();
            int previous=count(db,"draws");
            org.junit.Assume.assumeTrue(previous>0&&previous<520&&AtomCatalogImportCP12.completeCP12(db));
            long first=verify(db,previous);
            ArrayList<Models.Draw> rest=new ArrayList<>();
            for(int i=previous+1;i<=520;i++)rest.add(fixture(i,first));
            Log.i("R24_RESUME_HISTORY","before="+previous+" remaining="+rest.size());
            assertEquals(520-previous,store.saveDraws(rest));
            assertEquals(first,verify(db,520));
            Log.i("R24_RESUME_HISTORY","after="+count(db,"draws")+" elapsed="+(SystemClock.elapsedRealtime()-start));
            while(WriterHoldFaultsR31.deferResearch()){
                WriterHoldFaultsR31.drainControlSliceR32(store);
                assertTrue(SystemClock.elapsedRealtime()-start<1_800_000L);
            }
        }finally{store.close();}
        DbStore reopened=R343TrainingNativeTest.open(app);
        try{
            assertTrue(verify(reopened.readable(),520)>0);
            assertEquals(0,count(reopened.readable(),ResearchEvaluationRunR967.EVAL));
            assertEquals(0,count(reopened.readable(),"r952_artifact"));
        }finally{reopened.close();}
    }
}
