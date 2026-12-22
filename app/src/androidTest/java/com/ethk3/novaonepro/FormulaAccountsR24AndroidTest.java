package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class FormulaAccountsR24AndroidTest {
    static final String DS=sha("isolated");
    static final String POLICY=MainlineFreezeProofR31.PREFIX+sha("example-policy");
    static String sha(String s){return V51ChecksumEngine.sha256(s);}
    static FormulaAccountsR24 reader(SQLiteDatabase db){return new FormulaAccountsR24(db,new CancellationSignal());}
    static long writes(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT total_changes()",null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    static void authorization(SQLiteDatabase db,int n){
        ExactGraphR24AndroidTest.setup(db,n);
        String trade=DbHelper.TABLE_TRADES,task=DbHelper.TABLE_R36_SETTLEMENT_TASK;
        db.execSQL("ALTER TABLE "+trade+" ADD COLUMN k3_mask INTEGER");
        db.execSQL("ALTER TABLE "+trade+" ADD COLUMN final_p REAL");
        for(int k=1;k<=10;k++)db.execSQL("ALTER TABLE draws ADD COLUMN n"+k+" INTEGER");
        db.execSQL("CREATE TABLE research_exact_probability_f05(game_code,trade_id,candidate_id,model_hash,"+
                "certificate_hash,proof_hash,action_hash,authorization_hash,selected_hit_p,captured_at,committed_at,target_issue)");
        for(String source:new String[]{"r974_exact_real_receipt",ResearchMainlineContributionAuditR922.TABLE})
            db.execSQL("UPDATE "+source+" SET candidate_id=? WHERE candidate_id='R31-R27-current-experiment'",new Object[]{POLICY});
        db.execSQL("INSERT INTO research_exact_probability_f05 SELECT ?,trade_id,candidate_id,model_hash,certificate_hash,"+
                "proof_hash,action_hash,authorization_hash,0.4,890,1000,target_issue FROM r974_exact_real_receipt WHERE trade_id>42",
                new Object[]{V51Repository.GAME_CODE});
        for(int i=1;i<=n;i++){
            Models.Draw draw=new Models.Draw();
            draw.issue=String.format(Locale.ROOT,"20261127%04d",881+i);draw.openTime=2000;
            boolean win=i%3==1;
            draw.numbers=win?new int[]{1,2,3,4,5,6,7,8,9,10}:new int[]{9,2,3,4,5,6,7,8,1,10};
            int actual=draw.numbers[0];
            db.execSQL("UPDATE draws SET n1=?,n2=2,n3=3,n4=4,n5=5,n6=6,n7=7,n8=8,n9=?,n10=10 WHERE issue=?",
                    new Object[]{actual,draw.numbers[8],draw.issue});
            db.execSQL("UPDATE "+trade+" SET final_p=0.4,k3_mask=?,result=?,actual_number=?,hit=?,pnl=? WHERE target_issue=?",
                    new Object[]{AppConfig.buildK3Mask(1,2,3),win?"WIN":"MISS",actual,win?1:0,win?6.9:-3,draw.issue});
            String digest=DrawHashR36.sha256V2(draw),real=sha("R36_REAL|"+(42+i)+"|"+digest+"|"+actual+"|"+(win?1:0));
            String terminal=sha("R36_SETTLEMENT|"+digest+"|"+sha("test-label"+i)+"|"+real+"|COMPLETED");
            db.execSQL("UPDATE "+task+" SET draw_hash=?,settlement_hash=? WHERE target_issue=?",
                    new Object[]{digest,terminal,draw.issue});
        }
    }
    static FormulaWindowR24 real(SQLiteDatabase db){
        return reader(db).load(REAL,-1,"",POLICY,"").items.get(0).window;
    }
    @Test public void authorizedPrincipalReconcilesOriginalDrawAndTerminal() {
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            assertTrue(reader(db).load(REAL,-1,"","","").status.contains("等待来源表"));
            authorization(db,3);
            long before=writes(db);
            FormulaWindowR24 book=real(db);
            assertEquals(0,book.invalid);
            assertEquals(1,reader(db).load(REAL,-1,"",MainlineFreezeProofR31.PREFIX+"fixture-experiment","").items.get(0).window.invalid);
            var verified=reader(db).load(REAL,-1,"",POLICY,"");
            var aggregate=reader(db).stability(verified.items.get(0),verified.ceiling,"").all();
            assertEquals(3,aggregate.acts);assertEquals(1,aggregate.hits);assertEquals(90,aggregate.net);
            assertEquals(600,aggregate.drawdown);
            assertEquals(3,book.acts);assertEquals(1,book.hits);assertEquals(90,book.cents);
            assertEquals(3,book.series.size());assertEquals(600,book.maxDrawdown);
            assertEquals(before,writes(db));
            String issue="202611270882",trade=DbHelper.TABLE_TRADES;
            List<String> changes=Arrays.asList(trade+" SET hit=0",trade+" SET pnl=69",trade+" SET k3_mask=0",trade+" SET final_p=0.41",
                    trade+" SET actual_number=9",trade+" SET result='MISS'",trade+" SET settled_at=12,settle_time=12",
                    "r974_exact_real_receipt SET proof_hash='altered'",
                    "research_exact_probability_f05 SET model_hash='swapped'",
                    "research_exact_probability_f05 SET captured_at=1001",
                    "research_exact_probability_f05 SET committed_at=999",
                    V51Repository.AUTH+" SET authorization_hash='different'",
                    ResearchMainlineContributionAuditR922.TABLE+" SET applied=0",
                    DbHelper.TABLE_R35_SHADOW_OBSERVATION+" SET commit_at=2100",
                    DbHelper.TABLE_R36_SETTLEMENT_TASK+" SET settlement_hash='other'");
            for(String change:changes){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+change+" WHERE target_issue=?",new Object[]{issue});
                    FormulaWindowR24 rejected=real(db);
                    assertEquals(change,1,rejected.invalid);assertEquals(-600,rejected.cents);
                }finally{db.endTransaction();}
            }
            db.execSQL("UPDATE draws SET n9=10,n10=9 WHERE issue=?",new Object[]{issue});
            assertEquals(1,real(db).invalid);
            db.execSQL("UPDATE "+trade+" SET settled=0 WHERE target_issue='202611270883'");
            FormulaWindowR24 changed=real(db);assertEquals(1,changed.pending);assertEquals(-300,changed.cents);
            System.out.println("FORMULA_STAT_RECEIPTS controlled 3 identities | invalid="+(changes.size()+1)+" | pending=1");
        }
    }
    static void replay(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_replay_score(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_live_shadow(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_chart_cache(")
                ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_live_frozen("))db.execSQL(sql);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time,first_seen_at,dirty,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
        db.execSQL("CREATE TABLE r30_pit_violation(policy_hash,target_ordinal)");
    }
    static PolicySpecR27 add(SQLiteDatabase db,int index){
        PolicySpecR27 p=new IdeaI04CrossPositionR27().generate(new StatsR27.SplitMix(index+1894),new IdeaFamilyR27.Context());
        p=p.withSelector(p.position,PolicySpecR27.Rule.MARGIN,.003*(1+index),1,p.meta);
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,3,"",DS,"ACTIVE","",100,100});
        for(String ds:new String[]{DS,sha("other")})db.execSQL("INSERT INTO r27_replay_score VALUES(?,?,'H_SELECT',200,100,?,0,0,0,0,2,0,0,8,?)",
                new Object[]{p.policyHash(),ds,ds.equals(DS)?30:91,ds.equals(DS)?300:400});
        db.execSQL("INSERT INTO r27_replay_score VALUES(?,?,'H_HOLDOUT',200,100,96,0,0,0,0,2,0,0,8,500)",
                new Object[]{p.policyHash(),DS});
        return p;
    }
    static String observed(SQLiteDatabase db,int n){
        PolicySpecR27 p=add(db,42);
        String id=RuntimeR27.observerId(p.policyHash());
        db.execSQL("INSERT INTO r27_live_shadow VALUES(?,?,1,X'00',1,'OBSERVE_REPAIR1','',1,2,-1,?,'')",
                new Object[]{id,p.fullJson(),p.policyHash()});
        int k=p.position;
        for(int i=1;i<=n;i++){
            String issue=String.format(Locale.ROOT,"20261127%04d",i);
            long ordinal=TargetIssueResolver.sequenceOrdinalSU1(issue),time=900000+i*60000L;
            db.execSQL("INSERT INTO draws VALUES(?,?,?,0,1,2,3,4,5,6,7,8,9,10)",new Object[]{issue,time,time+1});
            int[] picks={k,k%10+1,(k+1)%10+1};
            Arrays.sort(picks);
            double[] probabilities=new double[10];
            Arrays.fill(probabilities,.01);
            for(int v:picks)probabilities[v-1]=.31;
            db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,1,'FROZEN',?,?,1,?)",
                    new Object[]{id,ordinal,issue,k,StoreR27.pack(probabilities),picks[0],picks[1],picks[2],time-6000,time,time+2});
        }
        return id;
    }
    @Test public void inputTimesSeparateLateGapsAndDirtyWithoutInventingAnAction(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);
            for(int i=1;i<=136;i++){
                long time=1795710000000L+60000L*i;
                db.execSQL("INSERT INTO draws VALUES(?,?,?,0,1,2,3,4,5,6,7,8,9,10)",
                        new Object[]{String.format(Locale.ROOT,"20261127%04d",i),time,time+55000});
            }
            var good=reader(db).load(OBSERVE,-1,"","","");
            assertTrue(good.items.isEmpty());
            var times=good.input;assertNotNull(times);assertEquals(100,times.size);
            assertEquals(100,times.totals[0]);assertEquals(100,times.ten);assertEquals(100,times.thirtyTwo);
            // A receipt at the cutoff is usable, one millisecond later is not.
            db.execSQL("UPDATE draws SET first_seen_at=first_seen_at+1 WHERE issue='202611270135'");
            db.execSQL("UPDATE draws SET dirty=1 WHERE issue='202611270124'");
            db.execSQL("UPDATE draws SET n9=10 WHERE issue='202611270112'");
            db.execSQL("DELETE FROM draws WHERE issue='202611270104'");
            var changed=reader(db).load(OBSERVE,-1,"","","");
            assertTrue(changed.items.isEmpty());
            times=changed.input;
            assertEquals(0,times.length[0]);assertEquals(InputReadinessR24.LATE,times.reason[0]);
            assertArrayEquals(new int[]{96,1,1,2},times.totals);
            assertTrue(times.thirtyTwo<times.ten&&times.ten<100);
            assertTrue(times.detail().contains("开奖前 5 秒"));
            assertNull(reader(db).load(SELECT,-1,"","","").input);
            db.execSQL("DROP TABLE draws");
            assertTrue(InputReadinessR24.read(db,new CancellationSignal()).title().contains("无法读取"));
            var stop=new CancellationSignal();stop.cancel();
            assertThrows(android.os.OperationCanceledException.class,()->InputReadinessR24.read(db,stop));
        }
    }
    @Test public void shadowWindowsRemainDisjointAndCorrectedRowsAreNotCounted(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);
            String id=observed(db,61);
            FormulaAccountsR24.Item first=reader(db).load(OBSERVE,-1,"",id,"").items.get(0);
            var ceiling=reader(db).load(OBSERVE,-1,"",id,"").ceiling;
            var aggregate=reader(db).stability(first,ceiling,"");
            assertEquals(61,aggregate.count());assertEquals(61,aggregate.all().hits);
            assertEquals(24,aggregate.recent(24).hits);assertEquals(24,aggregate.earlier(24).hits);
            assertEquals(60,first.window.acts);assertEquals(60,first.window.hits);
            assertEquals(41400,first.window.cents);assertEquals("202611270002",first.earlier);
            FormulaAccountsR24.Item earlier=reader(db).load(OBSERVE,-1,"",id,first.earlier).items.get(0);
            assertEquals(1,earlier.window.acts);assertEquals("",earlier.earlier);
            assertEquals("202611270001",earlier.window.first);
            db.execSQL("UPDATE r27_live_frozen SET hit=-1,settled_at=0 WHERE target_issue='202611270060'");
            db.execSQL("UPDATE r27_live_frozen SET hit=0 WHERE target_issue='202611270059'");
            db.execSQL("UPDATE r27_live_frozen SET act=0 WHERE target_issue='202611270058'");
            db.execSQL("UPDATE r27_live_frozen SET frozen_at=deadline_at WHERE target_issue='202611270057'");
            db.execSQL("UPDATE draws SET dirty=1 WHERE issue='202611270056'");
            db.execSQL("INSERT INTO r30_pit_violation SELECT policy_hash,target_ordinal FROM r27_live_frozen WHERE target_issue='202611270055'");
            db.execSQL("PRAGMA query_only=ON");
            assertThrows(IllegalStateException.class,()->reader(db).stability(first,ceiling,""));
            var repaired=reader(db).load(OBSERVE,-1,"",id,"").items.get(0);
            var checked=reader(db).stability(repaired,ceiling,"").all();
            assertEquals(55,checked.acts);assertEquals(1,checked.waiting);
            assertEquals(1,checked.pass);assertEquals(4,checked.invalid);
            assertEquals(1,reader(db).stability(earlier,ceiling,first.earlier).count());
            FormulaWindowR24 w=reader(db).load(OBSERVE,-1,"",id,"").items.get(0).window;
            assertEquals(54,w.acts);assertEquals(1,w.pending);assertEquals(1,w.pass);assertEquals(4,w.invalid);
            CancellationSignal signal=new CancellationSignal();signal.cancel();
            assertThrows(android.os.OperationCanceledException.class,()->new FormulaAccountsR24(db,signal).load(OBSERVE,-1,"","",""));
            System.out.println("FORMULA_STAT_SHADOW controlled 61=60+1, after changes act="+w.acts+" blocked="+w.invalid);
        }
    }
    @Test public void stableInventorySkipsUnrelatedWindowsAndNeverReadsConfirmationAsSelection(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);
            for(int i=0;i<FormulaAccountsR24.PAGE+1;i++)add(db,i);
            FormulaAccountsR24.Page first=reader(db).load(SELECT,-1,"","","");
            assertEquals(FormulaAccountsR24.PAGE,first.items.size());assertFalse(first.next.isEmpty());
            Set<String> ids=new HashSet<>();
            for(FormulaAccountsR24.Item item:first.items){
                assertEquals(30,item.window.hits);assertEquals(8,item.window.invalid);
                assertEquals(-300,item.window.cents);assertTrue(ids.add(item.id));
            }
            PolicySpecR27 more=add(db,30);
            FormulaAccountsR24.Page last=reader(db).load(SELECT,first.ceiling,first.next,"","");
            assertEquals(1,last.items.size());assertEquals("",last.next);
            assertTrue(ids.add(last.items.get(0).id));assertFalse(ids.contains(more.policyHash()));
            db.execSQL("UPDATE r27_policy SET spec_json='{}'");
            assertEquals(0,reader(db).load(SELECT,-1,"","","").items.get(0).window.acts);
        }
    }
}
