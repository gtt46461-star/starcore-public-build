package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.GenerationWindowR24.Page;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ChartScopeR24AndroidTest {
    static final String S=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    static final String L=DbHelper.TABLE_R35_OOS_LABEL;
    static String hash(String s){return V51ChecksumEngine.sha256(s);}
    static String issue(int n){return "202611"+String.format(java.util.Locale.ROOT,"27%04d",n);}
    static Panel chart(SQLiteDatabase db,String kind){
        Panel p=ChartsRepositoryR83.loadPanel("r83_"+kind,db,new CancellationSignal(),new ChartsRepositoryR83.ReadContext());
        assertNotEquals(kind+" "+p.note,"READ_ERROR",p.status);
        return p;
    }
    static void schema(SQLiteDatabase db){
        db.beginTransaction();
        try {
            DbHelper.ensureR35Schema(db);
            DbHelper.ensureR36Schema(db);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty)");
    }
    static void pair(SQLiteDatabase db,int n,String version,int label,double probability){
        int actual=label==1?2:9;
        String target=issue(n),base=issue(n-1),proof=hash("proof"+target);
        String record=hash(proof+"|"+actual+"|"+(label==1?1:0));
        db.execSQL("INSERT INTO "+S+"(target_issue,game_code,base_issue,position,n1,n2,n3,selected_hit_p,"+
                "lane,decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,record_hash,"+
                "created_at,commit_at,settled,actual_number,hit_label,settled_at,settlement_hash,runtime_version)"+
                " VALUES(?,'Binance1-PK10',?,1,1,2,3,?,'SHADOW','SHADOW','',?,?,?,?,9,10,1,?,?,30,?,?)",
                new Object[]{target,base,probability,hash("bundle"),hash("semantics"),hash("authorization"),hash(target),
                        actual,label,record,version});
        db.execSQL("INSERT INTO "+L+"(target_issue,game_code,base_issue,position,n1,n2,n3,selected_hit_p,"+
                "actual_number,hit_label,strict_oos,pre_draw_frozen,prediction_created_at,draw_open_time,settled_at,"+
                "provenance_hash,record_hash) VALUES(?,'Binance1-PK10',?,1,1,2,3,?,?,?,1,1,10,20,30,?,?)",
                new Object[]{target,base,probability,actual,label==1?1:0,proof,record});
    }
    @Test public void frozenK3MustMatchPositionAndExplorationHasIndependentCalendar(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            ExplorationLaneR83.ensure(db);
            for(int i=2;i<=26;i++){
                db.execSQL("INSERT INTO draws VALUES(?,2,1,3,4,5,6,7,8,9,10,0)",new Object[]{issue(i)});
                if(i<=23)pair(db,i,"model",1,.5);
                if(i<=20)db.execSQL("INSERT INTO "+ExplorationLaneR83.TABLE+
                        " VALUES(?,1,1,2,3,.5,.3,20,.3,'EXPLORE','TEST',9)",new Object[]{issue(i)});
            }
            assertTrue(chart(db,"act_hit").points.isEmpty());
            assertEquals(3,chart(db,"all_hit").points.size());
            for(int i=21;i<=23;i++)db.execSQL("INSERT INTO "+ExplorationLaneR83.TABLE+
                    " VALUES(?,?,1,2,3,.5,.3,20,.3,?,'TEST',9)",new Object[]{issue(i),i==23?2:1,i==22?"REAL":"EXPLORE"});
            Panel p=chart(db,"act_hit");
            assertEquals(p.window,1,p.points.size());
            assertTrue(p.window,p.window.contains("20/25"));
            assertEquals(1,p.points.get(0).value,0);
            assertTrue(p.window.endsWith("不匹配的期数 1"));
            double end=chart(db,"action_candles").points.get(3).value;
            assertEquals(AppConfig.WIN_NET_PROFIT*20,end,1e-8);
            db.execSQL("UPDATE "+S+" SET hit_label=0 WHERE target_issue=?",new Object[]{issue(3)});
            assertTrue(chart(db,"act_hit").points.isEmpty());
            db.execSQL("DELETE FROM "+ExplorationLaneR83.TABLE);
            assertTrue(chart(db,"act_hit").points.isEmpty());
            assertFalse(chart(db,"all_hit").points.isEmpty());
        }
    }
    @Test public void oldBrierWindowVerifiesFrozenModelDrawPositionAndLabel(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            db.beginTransaction();
            try{
                AtomicToolWorldR943.schema(db);db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            db.execSQL("CREATE VIEW "+DrawDependencyInputCP12.SOURCE+" AS SELECT * FROM draws");
            String t=AtomicToolWorldR943.CONTEXT;
            double[] x=new double[240],probs=new double[480],ablation=new double[7];
            for(int i=2;i<=22;i++){
                String h=hash("model"+i);
                String r=AtomicToolWorldR943.recordHash(issue(i),issue(i-1),3,2,3,4,x,probs,.6,ablation,h,issue(i-1));
                db.execSQL("INSERT INTO "+t+" VALUES(?,?,3,2,3,4,?,?,.6,?,?,?,?,1,30)",new Object[]{
                        issue(i),issue(i-1),AtomicToolWorldR943.pack(x),AtomicToolWorldR943.pack(probs),
                        AtomicToolWorldR943.pack(ablation),h,issue(i-1),r});
                db.execSQL("INSERT INTO draws VALUES(?,1,2,3,4,5,6,7,8,9,10,0)",new Object[]{issue(i)});
            }
            Panel p=chart(db,"brier20");
            assertEquals(p.note,2,p.points.size());assertEquals(.16,p.points.get(0).value,1e-12);
            db.execSQL("UPDATE "+t+" SET hit=2 WHERE target_issue=?",new Object[]{issue(12)});
            assertEquals(1,chart(db,"brier20").points.size());
            for(String change:new String[]{"position=4","network_probability=.7","record_hash='fake'","trained_until=target_issue"}){
                db.beginTransaction();
                try {
                    db.execSQL("UPDATE "+t+" SET "+change+" WHERE target_issue=?",new Object[]{issue(15)});
                    assertTrue(change,chart(db,"brier20").points.isEmpty());
                }finally{db.endTransaction();}
            }
            db.execSQL("UPDATE draws SET n3=1,n1=3 WHERE issue=?",new Object[]{issue(2)});
            assertTrue(chart(db,"brier20").points.isEmpty());
        }
    }
    @Test public void mostObservedSixtyAreChosenBeforeSortingAndControlsStaySeparate(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_live_shadow(policy_hash TEXT PRIMARY KEY,base_policy TEXT,spec_json TEXT,status TEXT)");
            db.execSQL("CREATE TABLE r27_live_frozen(policy_hash TEXT,target_ordinal INTEGER,target_issue TEXT,status TEXT,hit INTEGER,act INTEGER)");
            for(int k=0;k<=60;k++){
                String id="alg"+(100+k);
                String role=k==5?"CONTROL_NULL":k==6?"OBSERVE_REPAIR1":"ACTIVE_REPAIR1";
                db.execSQL("INSERT INTO r27_live_shadow VALUES(?,'','{}',?)",new Object[]{id,role});
                int n=k==60?1:k==7?3:2;
                for(int i=0;i<n;i++)db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,'FROZEN',?,1)",
                        new Object[]{id,i,issue(i+2),k==60||k==5?1:0});
            }
            db.execSQL("INSERT INTO r27_live_frozen VALUES('alg107',7,?,'FROZEN',1,1)",new Object[]{issue(2)});
            db.execSQL("INSERT INTO r27_live_frozen VALUES('alg160',1,?,'FROZEN',2,1)",new Object[]{issue(3)});
            Panel p=chart(db,"algorithm_all");
            assertEquals(p.window,60,p.points.size());assertTrue(p.window,p.window.contains("全池 61"));
            assertTrue(p.points.get(58).label.startsWith("观察"));
            assertTrue(p.points.get(59).label.startsWith("对照"));
            for(Point pt:p.points){
                assertEquals(2,pt.n);
                assertTrue(pt.details.contains("校正分母 61"));
                assertFalse(pt.details.contains("alg160"));
            }
        }
    }
    @Test public void epochResetQuarantineMissingProofAndSmallDenominatorsStaySeparate(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String g=LegacyGenomeWindowR24.G,p=LegacyGenomeWindowR24.P,h=AlgorithmProofRecoveryR948.HEAD;
            String a=CandidateExecutionAuditR932.TABLE,c=ResearchCaptureLedgerR932.TABLE,q=AlgorithmProofRecoveryR948.QUARANTINE;
            db.execSQL("CREATE TABLE "+g+"(genome_id TEXT PRIMARY KEY,display_name_zh,status,dev_n,dev_hit_rate,structural_hash,generation,trained_until_issue,earliest_use_issue)");
            db.execSQL("CREATE TABLE "+p+"(genome_id TEXT,target_issue TEXT,position,n1,n2,n3,actual_number,hit_label,record_hash,outcome_hash,frozen_at,settled_at,PRIMARY KEY(genome_id,target_issue))");
            db.execSQL("CREATE TABLE "+h+"(genome_id TEXT PRIMARY KEY,status,epoch_start_issue)");
            db.execSQL("CREATE TABLE "+a+"(candidate_key,target_issue,prediction_hash,action_count)");
            db.execSQL("CREATE TABLE "+c+"(candidate_key,target_issue,record_hash,frozen,full1200)");
            db.execSQL("INSERT INTO "+h+" VALUES('alpha','RESET_CLEAN',?)",new Object[]{issue(21)});
            db.execSQL("INSERT INTO "+g+" VALUES('alpha','A','WATCH',10,.5,?,8,'','')",new Object[]{hash("structure")});
            for(int i=1;i<=39;i++){
                String target=issue(i),record=hash("r908"+i);
                int right=i<21?1:0,actual=right==1?1:4;
                String result=hash("R908_ALG_OUTCOME|"+record+"|"+actual+"|"+right);
                db.execSQL("INSERT INTO "+p+" VALUES('alpha',?,1,1,2,3,?,?,?,?,10,30)",new Object[]{target,actual,right,record,result});
                db.execSQL("INSERT INTO "+a+" VALUES('algorithm:alpha',?,?,1200)",new Object[]{target,record});
                db.execSQL("INSERT INTO "+c+" VALUES('algorithm:alpha',?,?,1,1)",new Object[]{target,record});
            }
            assertEquals("SOURCE_NOT_PRESENT",chart(db,"algorithm_rank").status);
            db.execSQL("CREATE TABLE "+q+"(genome_id TEXT,invalid_issue TEXT,reason TEXT)");
            Panel r=chart(db,"algorithm_rank"),curve=chart(db,"best_curve");
            assertEquals(r.window,1,r.points.size());assertEquals(20,r.points.get(0).n);
            assertTrue(r.points.get(0).details.contains("重置前"));
            assertEquals(curve.window,20,curve.points.size());assertEquals(1,curve.points.get(19).value,0);
            // A revised outcome can leave the hit and the whole aggregate
            // unchanged. The curve is valid only for the original selected rows.
            var picked=new LegacyGenomeWindowR24(db,null);
            String change="UPDATE "+p+" SET actual_number=?,outcome_hash=? WHERE target_issue=?";
            db.execSQL(change,new Object[]{2,hash("R908_ALG_OUTCOME|"+hash("r9084")+"|2|1"),issue(4)});
            var changedSource=assertThrows(IllegalStateException.class,()->picked.curve(db,null));
            assertEquals("SOURCE_CHANGED",changedSource.getMessage());
            db.execSQL(change,new Object[]{1,hash("R908_ALG_OUTCOME|"+hash("r9084")+"|1|1"),issue(4)});
            assertEquals(20,picked.curve(db,null).points.size());
            Page shortWindow=LegacyGenomeWindowR24.page(db,true,"alpha",0,null,null);
            assertTrue(shortWindow.body,shortWindow.body.contains("重置后"));
            assertEquals(19,shortWindow.axes.get(0).points.size());
            assertEquals(0,shortWindow.axes.get(0).points.get(18).value,0);
            db.execSQL("INSERT INTO "+q+" VALUES('alpha',?,'WRONG_PROOF')",new Object[]{issue(2)});
            assertTrue(chart(db,"best_curve").points.isEmpty());
            db.execSQL("UPDATE "+a+" SET action_count=1199 WHERE target_issue=?",new Object[]{issue(25)});
            db.execSQL("UPDATE "+p+" SET outcome_hash='wrong' WHERE target_issue=?",new Object[]{issue(26)});
            db.execSQL("UPDATE "+c+" SET full1200=0 WHERE target_issue=?",new Object[]{issue(27)});
            Page rejected=LegacyGenomeWindowR24.page(db,true,"alpha",0,null,null);
            assertTrue(rejected.body,rejected.body.contains("无效或缺证 4"));
            assertEquals(16,rejected.axes.get(1).points.size());
            try{LegacyGenomeWindowR24.page(db,true,"alpha",0,shortWindow.anchor,null);fail("stale evidence");}
            catch(IllegalStateException changed){assertEquals("SOURCE_CHANGED",changed.getMessage());}
        }
    }
    @Test public void gapsBreakTrajectoriesAndOmissionHasOnlyAnObservedLowerBound(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            db.execSQL("INSERT INTO draws VALUES('202611261440',1,2,3,4,5,6,7,8,9,10,0)");
            db.execSQL("INSERT INTO draws VALUES('202611270001',2,1,3,4,5,6,7,8,9,10,0)");
            db.execSQL("INSERT INTO draws VALUES('202611270002',1,2,3,4,5,6,7,8,9,10,1)");
            db.execSQL("INSERT INTO draws VALUES('202611270003',3,2,1,4,5,6,7,8,9,10,0)");
            assertEquals("WAITING_POSITION",chart(db,"number_line").status);
            pair(db,4,"A",1,.55);
            Panel line=chart(db,"number_line");
            assertEquals(3,line.points.size());
            assertFalse(line.points.get(1).breakBefore);
            assertTrue(line.points.get(2).breakBefore);
            assertTrue(line.window.contains("断点 1"));
            Panel bars=chart(db,"number_candles");
            assertEquals(2,bars.points.size());assertEquals(2,bars.points.get(0).n);
            assertEquals(1,bars.points.get(1).n);assertEquals(3,bars.points.get(1).open,0);
            Panel heat=chart(db,"omission_heat");
            assertEquals(100,heat.points.size());
            assertTrue(Double.isNaN(heat.points.get(0).value));assertEquals(1,heat.points.get(0).n);
            assertTrue(heat.points.get(0).details.contains("至少遗漏 1"));
            assertEquals(0,heat.points.get(2).value,0);
            Panel hot=chart(db,"hot_cold");
            assertEquals(3,hot.points.get(0).n);
            assertTrue(hot.points.get(0).details.contains("Wilson 95%"));
            db.execSQL("UPDATE draws SET n1=2 WHERE issue='202611270003'");
            Panel invalid=ChartsRepositoryR83.loadPanel("r83_number_line",db,null,new ChartsRepositoryR83.ReadContext());
            assertEquals("READ_ERROR",invalid.status);
        }
    }

    @Test public void sameProbabilityStaysInTwoVersionsAndInvalidLabelsNeverCountAsMisses(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            schema(db);
            pair(db,2,"A",1,.55);pair(db,3,"B",0,.55);pair(db,4,"B",2,.55);
            Panel p=chart(db,"calibration");
            assertEquals(p.window,2,p.points.size());
            assertTrue(p.window.contains("非法标签 1"));
            assertEquals(0,p.points.get(0).value,0);
            assertEquals(1,p.points.get(1).value,0);
            for(Point pt:p.points){
                assertEquals(1,pt.n);assertEquals(.55,pt.expected,0);assertTrue(pt.breakBefore);
            }
            pair(db,5,"A",1,-1);pair(db,6,"",0,.55);pair(db,7,"A",1,.55);
            pair(db,8,"A",1,0);pair(db,9,"A",0,1);
            db.execSQL("UPDATE "+L+" SET n3=5 WHERE target_issue=?",new Object[]{issue(7)});
            Panel more=chart(db,"calibration");
            assertEquals(more.window,4,more.points.size());
            for(String reason:new String[]{"未记录概率 1","未知 ABI 1","原件不匹配 1"})assertTrue(more.window,more.window.contains(reason));
            for(int i=10;i<132;i++)pair(db,i,"v"+i,1,.55);
            Panel bounded=chart(db,"calibration");assertEquals(120,bounded.points.size());
            Page p1=ShadowCalibrationR24.page(db,false,"",0,null,null);
            assertEquals(11,p1.count);
            Page last=ShadowCalibrationR24.page(db,false,"",10,p1.anchor,null);
            assertEquals(6,last.axes.get(0).points.size());
            assertTrue(last.body.contains("B · 位置 1"));
            Page row=ShadowCalibrationR24.page(db,true,issue(4),0,null,null);
            assertTrue(row.body.contains("非法标签"));assertTrue(row.body.contains(hash(issue(4))));
            db.execSQL("UPDATE "+L+" SET provenance_hash=? WHERE target_issue=?",new Object[]{hash("wrong"),issue(2)});
            try{ShadowCalibrationR24.page(db,false,"",1,p1.anchor,null);fail("changed record");}
            catch(IllegalStateException gone){assertEquals("SOURCE_CHANGED",gone.getMessage());}
            assertEquals(5,ShadowCalibrationR24.page(db,false,"",10,null,null).axes.get(0).points.size());
        }
    }
}
