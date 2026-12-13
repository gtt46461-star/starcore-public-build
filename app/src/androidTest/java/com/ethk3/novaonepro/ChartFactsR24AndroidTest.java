package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static com.ethk3.novaonepro.strategyv2.ChartPublicationFixtureR24.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ChartFactsR24AndroidTest {
    static final String C="p04_seven_counters",F="p07_funnel",H="p13_runtime_health",M="p12_mainline_weight";
    static final String A=ResearchMainlineContributionAuditR922.TABLE;
    static Panel panel(SQLiteDatabase db,String id){
        build(db,id);
        return ChartsRepositoryR27.cached(db,new CancellationSignal(),id);
    }
    @Test public void missingAndMeasuredZero(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            db.execSQL("CREATE TABLE r27_generation(loop,generation,detail_json,started_at,finished_at INTEGER,dataset_hash)");
            db.execSQL("CREATE TABLE r27_certificate(status)");
            db.execSQL("INSERT INTO r27_certificate VALUES('ACTIVE'),('EXPIRED')");
            Panel p=panel(db,F);
            assertEquals(p.note,"PARTIAL",p.status);assertEquals(8,p.points.size());
            assertTrue(Double.isNaN(p.points.get(0).value));assertEquals(0,p.points.get(4).value,0);
            assertEquals(1,p.points.get(7).value,0);
            assertTrue(p.points.get(6).details.contains("SOURCE_MISSING"));
            db.execSQL("INSERT INTO r27_generation VALUES('MAIN_REPAIR1',18,?,12,45,'hash-18'),('MAIN',19,'{}',19,46,'old')",
                    new Object[]{"{\"counters\":{\"attempts\":0,\"uniquePolicies\":2,\"behaviorNovel\":-1,"+
                            "\"researchAccepted\":3.5},\"funnel\":[7,5,0,null]}"});
            db.execSQL("CREATE TABLE r31_task_observation(task_id,work_cpu_ms)");
            db.execSQL("INSERT INTO r31_task_observation VALUES('r27-evolution',27),('other',990)");
            p=panel(db,C);
            assertEquals(p.note,"PARTIAL",p.status);assertEquals(1,p.points.size());
            Point row=p.points.get(0);
            assertEquals("G18",row.label);assertTrue(row.details.contains("hash-18"));
            assertTrue(p.note,p.note.contains("27")&&!p.note.contains("990"));
            assertEquals(7,row.stack.length);assertEquals(0,row.stack[0],0);assertEquals(2,row.stack[1],0);
            for(int k=2;k<7;k++)assertTrue(Double.isNaN(row.stack[k]));
            p=panel(db,F);
            assertEquals(7,p.points.get(0).value,0);assertEquals(0,p.points.get(2).value,0);
            assertTrue(Double.isNaN(p.points.get(3).value));
            p=panel(db,H);
            assertTrue(Double.isNaN(p.points.get(0).value));assertTrue(Double.isNaN(p.points.get(1).value));
            db.execSQL("CREATE TABLE r27_thread_cpu(cpu_ms,wall_ms,updated_at INTEGER)");
            db.execSQL("INSERT INTO r27_thread_cpu VALUES(20,40,?),(70,100,1)",new Object[]{System.currentTimeMillis()});
            db.execSQL("CREATE TABLE r26_service_total(cpu_ms,wall_ms)");
            db.execSQL("INSERT INTO r26_service_total VALUES(30,10)");
            p=panel(db,H);
            assertEquals(.5,p.points.get(0).value,0);assertEquals(3,p.points.get(1).value,0);
            db.execSQL("UPDATE r27_thread_cpu SET wall_ms=0");
            assertTrue(Double.isNaN(panel(db,H).points.get(0).value));
            assertEquals("SOURCE_MISSING",panel(db,M).status);
            db.execSQL("CREATE TABLE "+A+"(target_issue,candidate_name,candidate_id,applied,influence_weight,status)");
            assertEquals("EMPTY_ALLOWED_ZERO",panel(db,M).status);
            db.execSQL("INSERT INTO "+A+" VALUES('202611270001','one','a',1,0.25,'ok'),"+
                    "('202611270002','two','b',0,0,'inactive'),('202611270003','three','c',0,0.9,'bad')");
            p=panel(db,M);
            assertEquals("PARTIAL",p.status);assertEquals(25,p.points.get(0).value,0);
            assertEquals(0,p.points.get(1).value,0);assertTrue(Double.isNaN(p.points.get(2).value));
        }
    }
    @Test public void official(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            FormulaAccountsR24AndroidTest.authorization(db,3);
            String win="202611270882",loss="202611270883",pending="202611270884";
            Set<String> all=new LinkedHashSet<>(Arrays.asList(win,loss,pending));
            assertEquals(all,FormulaAccountsR24.originalResults(db,all).keySet());
            String trade=DbHelper.TABLE_TRADES;
            db.execSQL("UPDATE "+trade+" SET pnl=69 WHERE target_issue=?",new Object[]{win});
            db.execSQL("UPDATE "+trade+" SET settled=0 WHERE target_issue=?",new Object[]{pending});
            Map<String,Map<String,Object>> r=FormulaAccountsR24.originalResults(db,all);
            assertFalse(r.containsKey(win));assertEquals("SETTLED_EXACT",r.get(loss).get("state"));
            assertEquals("BET_AWAITING_SETTLEMENT",r.get(pending).get("state"));
            db.execSQL("ALTER TABLE "+A+" ADD COLUMN influence_weight REAL DEFAULT 0.15");
            db.execSQL("ALTER TABLE "+A+" ADD COLUMN status TEXT DEFAULT 'ok'");
            db.execSQL("ALTER TABLE "+A+" ADD COLUMN candidate_name TEXT DEFAULT 'original'");
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            String auth=V51Repository.AUTH,key=V51Repository.SELECTED;
            for(String field:new String[]{"decision_id","created_at","game_code"})
                db.execSQL("ALTER TABLE "+auth+" ADD COLUMN "+field);
            db.execSQL("UPDATE "+auth+" SET decision_id='dec-'||target_issue,created_at=720,game_code=?",new Object[]{V51Repository.GAME_CODE});
            db.execSQL("CREATE TABLE "+key+" AS SELECT target_issue,decision_id,authorization_hash,game_code,bundle_hash,"+
                    "contract_hash,'BET' decision_action,'' reject_code FROM "+auth);
            Panel p=panel(db,M);
            assertTrue(p.note,p.note.contains("最近已登记授权与决策")&&p.note.contains("dec-"+pending));
            assertTrue(p.note,p.note.contains("已核 1 条，待结 1 条"));
            for(Point x:p.points){
                if(win.equals(x.label))assertFalse(x.details.contains("SETTLED_EXACT"));
                if(loss.equals(x.label))assertTrue(x.details,x.details.contains("盈亏 -3")&&x.details.contains("dec-"+loss));
                if(pending.equals(x.label))assertTrue(x.details.contains("BET_AWAITING_SETTLEMENT"));
            }
        }
    }
}
