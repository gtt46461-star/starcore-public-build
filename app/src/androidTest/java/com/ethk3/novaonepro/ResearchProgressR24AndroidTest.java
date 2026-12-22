package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.EvolutionEvaluationR24AndroidTest;
import com.ethk3.novaonepro.strategyv2.RuntimeR27;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ResearchProgressR24AndroidTest {
    @Test public void readsSubmittedPagesWhileFinalScoresAreStillAbsent()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            EvolutionEvaluationR24AndroidTest.trainingFixture(db);
            db.execSQL("CREATE TABLE r26_task(task_id TEXT PRIMARY KEY,status TEXT,blocked_reason TEXT,steps INTEGER,last_progress INTEGER)");
            db.execSQL("INSERT INTO r26_task VALUES('r27-evolution','RUNNING','',3,1846346769)");
            db.execSQL("INSERT INTO r26_task VALUES('r27-live','BLOCKED','NO_NEW_EVENT',2,1846346769)");
            db.execSQL("CREATE TABLE r27_generation(loop TEXT,generation INTEGER,births INTEGER,survivors INTEGER,retired INTEGER,duplicates INTEGER)");
            db.execSQL("INSERT INTO r27_generation VALUES('OTHER',301,900,600,300,0)");
            db.execSQL("PRAGMA query_only=ON");
            var snap=ResearchProgressR24.load(db,null,true,true,"");
            assertEquals("",snap.problem);assertEquals(4,snap.phase);assertEquals(800,snap.rows);
            assertEquals(2,snap.replays);assertEquals(0,snap.observers);
            assertEquals(2,snap.samples.size());assertTrue(snap.history.isEmpty());
            assertTrue(snap.details().contains("创造与进化"));assertTrue(snap.details().contains("等待新开奖"));
            assertTrue(snap.top().contains("历史评分"));assertTrue(snap.top().contains("800 期"));
            assertTrue(ResearchRunCardR24.performance(snap.samples.get(0)).contains("命中"));
        }
    }
    @Test public void offlineSnapshotDistinguishesMissingTablesAndInvalidRecordsFromZero(){
        try(var db=SQLiteDatabase.create(null)){
            var empty=ResearchProgressR24.load(db,null,false,false,"");
            assertEquals(-1,empty.observers);assertEquals(-1,empty.replays);
            assertTrue(empty.top().contains("开关已关闭"));assertTrue(empty.samples.isEmpty());
            db.execSQL("CREATE TABLE r27_generation(loop TEXT,generation INTEGER,births INTEGER,survivors INTEGER,retired INTEGER,duplicates INTEGER)");
            db.execSQL("INSERT INTO r27_generation VALUES(?,0,30,-1,12,0)",new Object[]{RuntimeR27.LOOP});
            var bad=ResearchProgressR24.load(db,null,true,false,"UNREADY");
            assertTrue(bad.problem.contains("代际"));assertTrue(bad.history.isEmpty());
            assertEquals("",ResearchProgressR24.token("not a reason or an exception dump"));
            var stop=new CancellationSignal();stop.cancel();
            try{ResearchProgressR24.load(db,stop,true,false,"");fail();}
            catch(OperationCanceledException expected){}
        }
    }
    @Test public void expertPrescriptionReadIsSeparateFromAttributionAndDoesNotRequireTheProjection()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            com.ethk3.novaonepro.strategyv2.ExpertPageR24AndroidTest.displayFixture(db);
            db.execSQL("DELETE FROM r30r1_chart_cache WHERE view_id='R09'");
            db.execSQL("PRAGMA query_only=ON");
            String read=ExpertProgressR24.original(db,null);
            assertTrue(read,read.contains("原始处方共 2 份"));
            assertTrue(read,read.contains("可核对配对 2"));
            assertTrue(read,read.contains("不计作已证实的增益"));
        }
    }

    @Test public void quarantineIsVisibleEvenWhenTheProcessStillRunsAndNoHashIsExposed(){
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r26_task(task_id TEXT PRIMARY KEY,status TEXT,blocked_reason TEXT,steps INTEGER,last_progress INTEGER)");
            db.execSQL("INSERT INTO r26_task VALUES('r27-evolution','QUARANTINED','FAULT:FAULT:internal-data',7,10)");
            db.execSQL("INSERT INTO r26_task VALUES('r27-study-r1','QUARANTINED','FAULT:INTEGRITY:private',4,11)");
            var stalled=ResearchProgressR24.load(db,null,true,true,"");
            stalled.generation=0;stalled.phase=5;stalled.observers=0;
            String brief=ResearchRunCardR24.summary(stalled);
            assertTrue(brief,brief.contains("创造与进化、研究分析已隔离"));
            assertTrue(brief,brief.contains("第 5 步"));
            assertFalse(stalled.top().contains("正在核对"));
            assertTrue(stalled.details().contains("完整性校验失败"));
            assertFalse(stalled.details().contains("private"));
            assertFalse(stalled.details().contains("internal-data"));
            db.execSQL("UPDATE r26_task SET status='READY',blocked_reason=''");
            var recovered=ResearchProgressR24.load(db,null,true,true,"");
            assertEquals("",recovered.alert());
            assertFalse(recovered.evolutionPaused);
        }
    }

    @Test public void chooseAnAvailableDenominatorWithoutRankingWinsOrHidingPasses(){
        assertEquals("第 3 代 · 已淘汰",FormulaStatisticsActivityR24.statusLabel("第 3 代 · RETIRED"));
        assertEquals("保留研究",FormulaStatisticsActivityR24.statusLabel("ACTIVE"));
        assertEquals("INACTIVE",FormulaStatisticsActivityR24.statusLabel("INACTIVE"));
        var page=new FormulaAccountsR24.Page();
        assertEquals(-1,FormulaStatisticsActivityR24.initialSelection(page,-1));
        for(String id:new String[]{"noAct","miss","hit"})
            page.items.add(new FormulaAccountsR24.Item(FormulaWindowR24.Domain.SELECT,id,id,null,""));
        assertEquals(0,FormulaStatisticsActivityR24.initialSelection(page,-1));
        page.items.get(1).window.acts=1;
        page.items.get(2).window.acts=page.items.get(2).window.hits=1;
        assertEquals(1,FormulaStatisticsActivityR24.initialSelection(page,-1));
        assertEquals(0,FormulaStatisticsActivityR24.initialSelection(page,0));
        assertEquals(2,FormulaStatisticsActivityR24.initialSelection(page,2));
        assertEquals("noAct",page.items.get(0).id);
        assertEquals("miss",page.items.get(1).id);
    }
}
