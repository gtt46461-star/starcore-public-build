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
    private static Models.Draw fixture(int i,long first,int total){
        if(total==1050){
            long ordinal=TargetIssueResolver.sequenceOrdinalSU1("202611270001");
            Models.Draw d=R343TrainingNativeTest.draw(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal+i-1),i-1);
            d.openTime=first+(i-1)*60000L;d.fetchTime=d.openTime+100;
            return d;
        }
        Models.Draw d=new Models.Draw();
        d.issue=String.format(Locale.ROOT,"20261125%04d",i);
        d.openTime=first+(i-1)*60000L;d.fetchTime=d.openTime+100;
        for(int j=0;j<10;j++)d.numbers[j]=1+(i+j)%10;
        return d;
    }
    static long verify(SQLiteDatabase db,int expected,int total){
        long first=0;int n=0;
        try(Cursor c=db.rawQuery("SELECT d.issue,d.open_time,d.draw_hash_v2,d.dirty,a.canonical_draw_hash,a.status"
                +" FROM draws d LEFT JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+" a ON a.target_issue=d.issue ORDER BY d.issue",null)){
            while(c.moveToNext()){
                if(n==0)first=c.getLong(1);
                Models.Draw d=fixture(++n,first,total);
                assertEquals(d.issue,c.getString(0));assertEquals(d.openTime,c.getLong(1));assertEquals(0,c.getInt(3));
                assertEquals(DrawHashR36.sha256V2(d),c.getString(2));assertEquals(c.getString(2),c.getString(4));
                assertEquals("CONFIRMED_CANONICAL_DRAW",c.getString(5));
            }
        }
        assertEquals(expected,n);return first;
    }
    // Separate process-control inputs for fresh API-34 emulator runs. They
    // never stand for field data or for a crash of the original installation.
    @Test public void createFixedPrefixOnEmptyInspectionDatabase(){
        prefix(176,520);
    }
    @Test public void createLinearPrefixOnEmptyInspectionDatabase(){
        prefix(352,1050);
    }
    private static void prefix(int size,int total){
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/")
                &&app.getPackageName().equals("com.starcore.research.r13.inspection")
                &&!V51CandidateRealGateR915.releaseBoundary());
        long first=System.currentTimeMillis()-total*60_000L;
        ResearchBootstrapR24AndroidTest.requireOfflineInspection();
        long start=SystemClock.elapsedRealtime();
        DbStore store=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=store.readable();
            assertTrue(AtomCatalogImportCP12.completeCP12(db));
            assertEquals(0,count(db,"draws"));
            assertEquals(0,count(db,"trades"));
            ArrayList<Models.Draw> input=new ArrayList<>();
            for(int i=1;i<=size;i++)input.add(fixture(i,first,total));
            assertEquals(size,total==1050?R344B05CheckpointNativeTest.saveHistory(store,input):store.saveDraws(input));
            assertEquals(first,verify(db,size,total));
            assertEquals(0,count(db,ResearchEvaluationRunR967.EVAL));
            assertEquals(0,count(db,"r952_artifact"));
            assertEquals(0,count(db,"trades"));
            ResearchBootstrapR24AndroidTest.requireOfflineInspection();
            Log.i("R24_RESUME_HISTORY","prefix="+size+" of="+total+" elapsed="+
                    (SystemClock.elapsedRealtime()-start)+" noTrades=true");
        }finally{store.close();}
    }

    @Test public void originalHistoryReceiptAndOnlyTheMissingSuffix(){
        recover(520);
    }
    @Test public void interruptedLinearRegistrationFromItsOwnCommittedPrefix(){
        recover(1050);
    }
    private static void recover(int total){
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        DbStore store=R343TrainingNativeTest.open(app);
        long start=SystemClock.elapsedRealtime();
        try{
            SQLiteDatabase db=store.readable();
            int previous=count(db,"draws");
            org.junit.Assume.assumeTrue(previous>0&&previous<total&&AtomCatalogImportCP12.completeCP12(db));
            long first=verify(db,previous,total);
            ArrayList<Models.Draw> rest=new ArrayList<>();
            for(int i=previous+1;i<=total;i++)rest.add(fixture(i,first,total));
            Log.i("R24_RESUME_HISTORY","before="+previous+" remaining="+rest.size());
            assertEquals(total-previous,total==1050?R344B05CheckpointNativeTest.saveHistory(store,rest):store.saveDraws(rest));
            assertEquals(first,verify(db,total,total));
            Log.i("R24_RESUME_HISTORY","after="+count(db,"draws")+" elapsed="+(SystemClock.elapsedRealtime()-start));
            while(WriterHoldFaultsR31.deferResearch()){
                WriterHoldFaultsR31.drainControlSliceR32(store);
                assertTrue(SystemClock.elapsedRealtime()-start<1_800_000L);
            }
        }finally{store.close();}
        DbStore reopened=R343TrainingNativeTest.open(app);
        try{
            assertTrue(verify(reopened.readable(),total,total)>0);
            assertEquals(0,count(reopened.readable(),ResearchEvaluationRunR967.EVAL));
            assertEquals(0,count(reopened.readable(),"r952_artifact"));
        }finally{reopened.close();}
    }
}
