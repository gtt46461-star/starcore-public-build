package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.StrategyRepositorySU1.count;

@RunWith(AndroidJUnit4.class)
public class Su1QueueR24AndroidTest {
    static final String ISSUE="202610210021",TERMINAL=HashingSU1.text("settlement");
    static class Fixture implements AutoCloseable {
        SQLiteDatabase db;
        final Models.Draw draw=new Models.Draw();
        final long ordinal=LiveShadowLoopSU1.sequence(ISSUE),at=System.currentTimeMillis(),open=at+360000;
        String selected,strategy;
        Fixture(int count){this(count,null);}
        Fixture(int count,java.io.File file){
            db=file==null?SQLiteDatabase.create(null):SQLiteDatabase.openOrCreateDatabase(file,null);
            db.execSQL("PRAGMA foreign_keys=ON");assertEquals(1,count(db,"PRAGMA foreign_keys"));
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,open_time INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
            db.execSQL("CREATE VIEW "+DrawDependencyInputCP12.SOURCE+" AS SELECT * FROM draws");
            db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+"(target_issue TEXT PRIMARY KEY,status TEXT,settlement_hash TEXT,completed_at INTEGER,draw_hash TEXT)");
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            for(int i=0;!StrategySchemaSU1.ready(db);i++){assertTrue(i<1000);StrategySchemaSU1.advance(db);}
            draw.issue=ISSUE;draw.openTime=open;for(int i=0;i<10;i++)draw.numbers[i]=i+1;
            db.beginTransaction();
            try{
                String root=HashingSU1.text("fixture-family"),parent=PromotionPipelineSU1.nullBaseline(db);
                String campaign=StrategyRepositorySU1.beginCampaign(db,"LIVE_REFRESH",ordinal-1,"{\"test\":true}",at);
                for(int i=0;i<count;i++){
                    strategy=StrategyRepositorySU1.candidate(db,"EXPERT(0)",1,false,"EXPERT_MIX",null,campaign,
                            ordinal-1,HashingSU1.text("fixture-"+i),-1,at+i);
                    boolean last=i==count-1;
                    selected=PromotionPipelineSU1.register(db,strategy,last?null:parent,root,ISSUE,ordinal-1,1,
                            last?"PARENT_CHILD":"VS_NULL_BASELINE",last?"RESEARCH_FUTURE":"CONFIRM");
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertEquals(count,count(db,"SELECT count(*) FROM su1_eval_cohort"));
            assertEquals(count-1,count(db,"SELECT count(*) FROM su1_alpha_reservation"));
        }
        void terminal(){
            db.execSQL("INSERT INTO draws VALUES(?,0,?,1,2,3,4,5,6,7,8,9,10)",new Object[]{ISSUE,open});
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" VALUES(?,'COMPLETED',?,?,?)",
                    new Object[]{ISSUE,TERMINAL,open+1,DrawHashR36.sha256V2(draw)});
        }
        int settle(boolean commit){
            db.beginTransaction();
            try{
                int n=EvidenceLoopSU1.settleWithin(db,draw,TERMINAL,open+1);
                if(commit)db.setTransactionSuccessful();
                return n;
            }finally{db.endTransaction();}
        }
        void reopen(java.io.File file){
            db.close();db=SQLiteDatabase.openOrCreateDatabase(file,null);
            db.execSQL("PRAGMA foreign_keys=ON");assertEquals(1,count(db,"PRAGMA foreign_keys"));
            assertTrue(StrategySchemaSU1.ready(db));
        }
        public void close(){db.close();}
    }
    @Test public void thirtyThirdAndSixtyFifthAreStillInTheDenominatorAfterRestart(){
        for(int n:new int[]{31,32,33,65})try(var f=new Fixture(n)){
            f.terminal();
            f.settle(false);
            assertEquals(0,count(f.db,"SELECT count(*) FROM su1_opportunity_outcome"));
            for(int j=0;j<12;j++)assertEquals(0,f.settle(true));
            assertEquals("controlled cohorts="+n,n,count(f.db,"SELECT count(*) FROM su1_opportunity_outcome"));
            assertEquals(n,count(f.db,"SELECT count(*) FROM su1_opportunity"));
            assertEquals(0,count(f.db,"SELECT count(*) FROM su1_settlement"));
            assertEquals(0,count(f.db,"SELECT count(*) FROM su1_prediction"));
            assertEquals(1,count(f.db,"SELECT count(*) FROM su1_opportunity WHERE cohort_id='"+f.selected+"'"));
            System.out.println("R24_AD01_OPPORTUNITIES n="+n+" predicted=0 settled=0 miss="+n);
        }
    }
    static EventFrameSU1 frame(Fixture f){
        long[] issue=new long[20],available=new long[20];
        int[][] history=new int[20][10];
        for(int i=0;i<20;i++){
            issue[i]=202610210001L+i;available[i]=f.at-1000-60000L*(19-i);
            for(int k=0;k<10;k++)history[i][k]=1+(k+7*i)%10;
        }
        return new EventFrameSU1(Long.parseLong(ISSUE),f.open,System.currentTimeMillis(),
                "CANONICAL_PK10_V1",issue,available,history,EventFrameBuilderSU1.generation(f.db));
    }
    static List<EvidenceLoopSU1.Cohort> capture(Fixture f,EventFrameSU1 frame,int expected){
        f.db.execSQL("UPDATE su1_runtime_control SET mode='RESEARCH',reason='ISOLATED_TEST' WHERE singleton=1");
        var observations=new ArrayList<EvidenceLoopSU1.Cohort>();
        var map=new HashMap<String,EvidenceLoopSU1.Prediction>();
        var history=frame.history();var cache=new ScoreHistoryCacheSU1(2048,frame);
        var token=new BudgetTokenSU1(120000,10000000,null);
        var payload=SnapshotPayloadSU1.prepare(frame);
        try(var atoms=new AtomLiftSU1(history)){
            for(int i=0;i<10;i++){
                var page=new Su1EvidenceQueueR24.Page(f.db,Su1EvidenceQueueR24.Phase.CAPTURE,ISSUE);
                if(page.rows.isEmpty())break;
                assertTrue(page.rows.size()<=16);
                for(var c:page.rows)for(String id:new String[]{c.child,c.parent})if(id!=null&&!map.containsKey(id))
                    map.put(id,EvidenceLoopSU1.prepare(f.db,id,frame,history,atoms,cache,token));
                f.db.beginTransaction();
                try{
                    StrategyRepositorySU1.snapshot(f.db,frame,payload);
                    for(var c:page.rows)assertEquals(c.parent==null?1:2,EvidenceLoopSU1.save(f.db,c,frame,map));
                    page.advance(f.db,page.rows.get(page.rows.size()-1),false);
                    f.db.setTransactionSuccessful();
                }finally{f.db.endTransaction();}
                assertFalse(page.unchanged(f.db));
                observations.addAll(page.rows);
            }
        }
        assertEquals(expected,observations.size());return observations;
    }
    static void outcomeOnly(Fixture f,EvidenceLoopSU1.Cohort first){
            f.db.beginTransaction();
            try{
                String o=EvidenceLoopSU1.opportunity(f.db,first,ISSUE,f.open);
                var canonical=new StringBuilder("SU1_CANONICAL_DRAW_V1|").append(ISSUE).append('|').append(f.open);
                for(int i=1;i<=10;i++)canonical.append('|').append(i);
                String blob=StrategyRepositorySU1.blob(f.db,canonical.toString(),"SU1_CANONICAL_DRAW_V1",f.open+1);
                f.db.execSQL("INSERT INTO su1_opportunity_outcome VALUES(?,?,?,?,?,?,?)",
                        new Object[]{o,Long.parseLong(ISSUE),blob,TERMINAL,"CANONICAL_PK10_V1",f.open,f.open+1});
                f.db.setTransactionSuccessful();
            }finally{f.db.endTransaction();}
    }
    @Test public void originalPredictionsArePaidExactlyOnceIncludingALabelWithoutAnOutcomeDebt(){
        try(var f=new Fixture(33)){
            var frame=frame(f);
            var cohorts=capture(f,frame,33);
            assertEquals(65,count(f.db,"SELECT count(*) FROM su1_prediction"));
            assertEquals(65,count(f.db,"SELECT count(*) FROM su1_pending_settlement"));
            assertFalse(EvidenceLoopSU1.pending(f.db,ISSUE,Su1EvidenceQueueR24.Phase.CAPTURE));
            assertNull(Su1EvidenceQueueR24.next(f.db));
            f.terminal();
            var first=cohorts.get(0);
            outcomeOnly(f,first);
            assertEquals(1,count(f.db,"SELECT count(*) FROM su1_opportunity_outcome"));
            int pages=0,settled=0;
            while(Su1EvidenceQueueR24.next(f.db)!=null){
                assertTrue(++pages<=3);
                f.db.beginTransaction();try{
                    settled+=EvidenceLoopSU1.settle(f.db,f.draw,TERMINAL,f.open+1,Su1EvidenceQueueR24.Phase.RECOVER);
                    f.db.setTransactionSuccessful();
                }finally{f.db.endTransaction();}
            }
            assertEquals(3,pages);assertEquals(65,settled);assertEquals(0,f.settle(true));
            assertEquals(33,count(f.db,"SELECT count(*) FROM su1_opportunity_outcome"));
            assertEquals(0,count(f.db,"SELECT count(*) FROM su1_pending_settlement"));
            assertEquals(65,count(f.db,"SELECT count(DISTINCT prediction_id) FROM su1_settlement"));
            assertEquals(65,count(f.db,"SELECT count(*) FROM su1_prediction p JOIN su1_settlement s USING(prediction_id) "+
                    "WHERE s.actual=p.position AND s.hit=(s.actual IN(p.n1,p.n2,p.n3))"));
            System.out.println("R24_SU1_CONTROLLED 33=32+1 predictions=65 labels=65 pending=0 replay=0");
        }
    }
    @Test public void singleMissingLabelAndNoMissingOpportunitySurvivesReopenAndRollback()throws Exception{
        var tmp=java.io.File.createTempFile("su1-restart-",".db");
        try(var f=new Fixture(1,tmp)){
            var page=capture(f,frame(f),1);
            f.terminal();outcomeOnly(f,page.get(0));f.reopen(tmp);
            assertEquals(ISSUE,Su1EvidenceQueueR24.next(f.db)[0]);
            assertEquals(1,f.settle(false));
            f.reopen(tmp);
            assertEquals(0,count(f.db,"SELECT count(*) FROM su1_settlement"));
            assertEquals(ISSUE,Su1EvidenceQueueR24.next(f.db)[0]);
            assertEquals(1,f.settle(true));f.reopen(tmp);
            assertNull(Su1EvidenceQueueR24.next(f.db));
            assertEquals(0,f.settle(true));
            assertEquals(1,count(f.db,"SELECT count(*) FROM su1_settlement"));
            assertEquals(1,count(f.db,"SELECT count(*) FROM su1_opportunity_outcome"));
        }finally{tmp.delete();}
    }
    @Test public void durableKeyContinuesAfterReopenAndWrapsLateObligationsBehindIt()throws Exception{
        var tmp=java.io.File.createTempFile("su1-pages-",".db");
        try(var f=new Fixture(65,tmp)){
            var kind=Su1EvidenceQueueR24.Phase.CAPTURE;
            var first=new Su1EvidenceQueueR24.Page(f.db,kind,ISSUE);
            Set<String> unique=new LinkedHashSet<>();
            for(int i=0;i<5;i++){
                var p=new Su1EvidenceQueueR24.Page(f.db,kind,ISSUE);
                assertEquals(i<4?16:1,p.rows.size());
                for(var c:p.rows)assertTrue(unique.add(c.id));
                f.db.beginTransaction();try{
                    p.advance(f.db,p.rows.get(p.rows.size()-1),true);f.db.setTransactionSuccessful();
                }finally{f.db.endTransaction();}
                f.reopen(tmp);assertFalse(first.unchanged(f.db));
            }
            assertEquals(65,unique.size());
            assertEquals(first.rows.get(0).id,new Su1EvidenceQueueR24.Page(f.db,kind,ISSUE).rows.get(0).id);
            assertNull(Su1EvidenceQueueR24.Key.read(f.db,Su1EvidenceQueueR24.Phase.SETTLE));
            assertEquals(1,count(f.db,"SELECT count(*) FROM su1_runtime_checkpoint"));
            f.terminal();assertEquals(0,f.settle(true));
            f.reopen(tmp);assertEquals(16,count(f.db,"SELECT count(*) FROM su1_opportunity_outcome"));
            assertTrue(EvidenceLoopSU1.pending(f.db,ISSUE,Su1EvidenceQueueR24.Phase.RECOVER));
            for(int i=0;i<4;i++){f.settle(true);f.reopen(tmp);}
            assertEquals(65,count(f.db,"SELECT count(*) FROM su1_opportunity_outcome"));
            assertFalse(EvidenceLoopSU1.pending(f.db,ISSUE,Su1EvidenceQueueR24.Phase.RECOVER));
            assertEquals(0,count(f.db,"SELECT count(*) FROM su1_settlement"));
        }finally{tmp.delete();}
    }
}
