package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ResearchPageR24AndroidTest {
    private static ResearchGraphSpecsR30R1.Spec spec(int id){return ResearchGraphSpecsR30R1.ALL.get(id-1);}

    private static void transfer(SQLiteDatabase db,SQLiteDatabase origin,String table,String run){
        try(Cursor rows=origin.rawQuery("SELECT * FROM "+table+" WHERE run_id=?",new String[]{run})){
            assertTrue(rows.getCount()>0);
            while(rows.moveToNext()){
                Object[] cols=new Object[rows.getColumnCount()];
                for(int i=0;i<cols.length;i++)if(!rows.isNull(i)){
                    if(rows.getType(i)==Cursor.FIELD_TYPE_INTEGER)cols[i]=rows.getLong(i);
                    else if(rows.getType(i)==Cursor.FIELD_TYPE_FLOAT)cols[i]=rows.getDouble(i);
                    else cols[i]=rows.getString(i);
                }
                db.execSQL("INSERT INTO "+table+" VALUES("+String.join(",",Collections.nCopies(cols.length,"?"))+")",cols);
            }
        }
    }
    private static void archive(SQLiteDatabase db,String earlier,String active){
        ResearchArchiveR24.Read r=new ResearchArchiveR24.Read(db,spec(5),Long.MAX_VALUE,null,null);
        assertNotNull(r.older);assertNull(r.newer);assertNotNull(r.selected);
        assertTrue(r.description,r.description.contains(earlier));
        assertTrue(r.panel.note,r.panel.note.contains("手动查阅"));
        assertEquals("HISTORICAL_WINDOW",r.panel.status);
        ResearchArchiveR24.Read previous=new ResearchArchiveR24.Read(db,spec(5),r.cap,r.older,null);
        assertTrue(previous.description,previous.description.contains(active));
        assertNull(previous.older);assertEquals(r.selected.frame,previous.newer.frame);
        assertEquals("HISTORICAL_WINDOW",previous.panel.status);
        assertEquals(r.selected.frame,new ResearchArchiveR24.Read(db,spec(5),r.cap,previous.newer,null).selected.frame);
        db.beginTransaction();
        try{
            db.execSQL("DELETE FROM r30r1_chart_cache WHERE frame_id=?",new Object[]{r.selected.frame});
            assertThrows(IllegalStateException.class,()->new ResearchArchiveR24.Read(db,spec(5),r.cap,previous.newer,null));
        }finally{db.endTransaction();}
    }
    static void late(SQLiteDatabase db,SQLiteDatabase other,String run){
        db.beginTransaction();
        try{
            for(String t:new String[]{"r30r1_analysis_run","r30r1_research_measure","r30r1_chart_cache"})transfer(db,other,t,run);
            db.execSQL("UPDATE r30r1_chart_cache SET updated_at=(SELECT MAX(updated_at)+50 FROM r30r1_chart_cache) WHERE run_id=?",
                    new Object[]{run});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }

    @Test public void overlappingDatasetsArchiveAndMissingCurrentRead()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null);SQLiteDatabase other=SQLiteDatabase.create(null)){
            ReplayDatasetR27 prior=ResearchHeadR24AndroidTest.create(other,1392);
            String earlier=ResearchHeadR24AndroidTest.publish(other,prior);
            ReplayDatasetR27 data=ResearchHeadR24AndroidTest.create(db);
            assertNotEquals(prior.datasetHash,data.datasetHash);
            Handler ui=new Handler(Looper.getMainLooper());
            CancellationSignal stop=new CancellationSignal();
            ResearchCardsR24 empty=new ResearchCardsR24(db,0,ui,stop,null,true);
            assertEquals("WAITING_ANALYSIS",empty.panels.get("R05").status);
            String active=ResearchHeadR24AndroidTest.publish(db,data);
            ResearchCardsR24 before=new ResearchCardsR24(db,0,ui,stop,empty,false);
            assertFalse(before.independent||before.changed);
            assertTrue(before.panels.get("R05").note,before.panels.get("R05").note.contains(active));
            late(db,other,earlier);
            ResearchCardsR24 after=new ResearchCardsR24(db,0,ui,stop,before,false);
            assertSame(before.panels.get("R01"),after.panels.get("R01"));
            assertNotSame(before.panels.get("R05"),after.panels.get("R05"));
            assertTrue(after.panels.get("R05").note.contains(active));
            assertFalse(after.panels.get("R05").note.contains(earlier));
            assertTrue(after.panels.get("R05").note.contains(data.datasetHash));
            assertEquals(before.displays.get("R05"),after.displays.get("R05"));
            archive(db,earlier,active);
            db.execSQL("DELETE FROM r30r1_chart_cache WHERE run_id=?",new Object[]{active});
            ResearchCardsR24 lost=new ResearchCardsR24(db,0,ui,stop,after,false);
            assertEquals("WAITING_ANALYSIS",lost.panels.get("R05").status);
            assertTrue(lost.panels.get("R05").note.contains("展示投影待恢复"));
            db.execSQL("DELETE FROM r33_research_input_head WHERE view_id='R05'");
            ResearchCardsR24 detached=new ResearchCardsR24(db,0,ui,stop,lost,false);
            assertEquals("HISTORICAL_WINDOW",detached.panels.get("R05").status);
            assertTrue(detached.panels.get("R05").note.contains(prior.datasetHash));
            stop.cancel();
            assertThrows(OperationCanceledException.class,()->new ResearchCardsR24(db,0,ui,stop,detached,false));
            System.out.println("RESEARCH_CARDS_R24 tested=WAITING,CURRENT,LATE_OTHER,LOST_OUTPUT,HISTORICAL,CANCELLED");
        }
    }
    @Test public void directReportAndPanelShareOneContentAddressAndSingleCallRefreshesOnlyR14()throws Exception{
        for(int id:new int[]{11,14,18})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            if(id==11)ConfirmationReadR24AndroidTest.evaluate(db);
            else if(id==14)NeuralReadR24AndroidTest.setUp(db);
            else ExactGraphR24AndroidTest.setup(db,3);
            ResearchGraphSpecsR30R1.Spec spec=spec(id);
            ResearchPageStampR24 stamp=new ResearchPageStampR24(db,spec.group,null);
            Map<String,Object> first=VisualProofR24.audit(db,spec,Collections.emptyMap());
            assertEquals(first.toString(),"DIRECT_ORIGINAL_PAGE_READ",first.get("status"));
            assertEquals(true,first.get("verified"));
            String proof=first.get("originalPageSha256").toString();
            assertEquals(64,proof.length());
            ResearchVisualDataR82.Panel panel=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group).read(spec,null);
            assertTrue(panel.note,panel.note.contains(proof));
            db.execSQL("CREATE TABLE unrelated(dummy)");
            db.execSQL("INSERT INTO unrelated VALUES(2)");
            assertEquals(proof,VisualProofR24.audit(db,spec,Collections.emptyMap()).get("originalPageSha256"));
            if(id==14){
                db.execSQL("INSERT INTO r30_model_call VALUES(?,?,NULL,?,1,'BLOCKED','NO_FROZEN_MODEL',NULL,1,?,NULL)",
                        new Object[]{"one_late_call",StatsR27.sha256("unseen policy"),21000001L,3});
                Map<String,Object> changed=VisualProofR24.audit(db,spec,Collections.emptyMap());
                assertEquals(changed.toString(),"DIRECT_ORIGINAL_PAGE_READ",changed.get("status"));
                assertNotEquals(proof,changed.get("originalPageSha256"));
                assertEquals(((Number)first.get("callAttempts")).longValue()+1,((Number)changed.get("callAttempts")).longValue());
                ResearchPageStampR24 after=new ResearchPageStampR24(db,spec.group,null);
                assertFalse(stamp.uncertain||after.uncertain);
                for(String key:stamp.keys.keySet())assertEquals(key,!"R14".equals(key),after.matches(stamp,key));
            }
            System.out.println("R24_VISIBLE_ORIGINAL "+spec.id+" "+proof+" rows="+first.get("pageRows"));
        }
    }
}
