package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.*;
import static com.ethk3.novaonepro.FormulaAccountsR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class FormulaCurveR24AndroidTest {
    static FormulaAccountsR24.Item account(SQLiteDatabase db){
        return reader(db).load(SELECT,-1,"","","").items.get(0);
    }
    static long count(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }

    @Test public void newestExecutedFirstWithFrozenPagesAndVerifiedDetail()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);
            var all=reader(db).load(SELECT,-1,"","","",true);
            assertFalse(all.recent);assertFalse(all.hasExecutions);
            var ids=new ArrayList<String>();
            CurveSourceR24 newest=null;
            for(int i=0;i<12;i++){
                var s=new CurveSourceR24(db,i%2==0,i%10+1,i<10?.35:.40);
                newest=s;ids.add(0,s.policy.policyHash());
            }
            assertEquals(12,new HashSet<>(ids).size());
            long base=writes(db);
            var first=reader(db).load(SELECT,-1,"","","",true);
            assertTrue(first.recent);assertTrue(first.hasExecutions);
            assertEquals(10,first.items.size());assertFalse(first.next.isEmpty());
            for(int i=0;i<10;i++){
                var item=first.items.get(i);
                assertEquals(ids.get(i),item.id);assertTrue(item.hasCurve());
            }
            var row=TrainingReadR24.recent(db,null).get(0);
            assertEquals(ids.get(0),row.policy);
            var detail=reader(db).load(SELECT,first.ceiling,"",row.policy,"",true).items.get(0);
            assertEquals(60,detail.window.scheduled);
            int shown=0;
            for(int i=newest.split.selectTo-60;i<newest.split.selectTo;i++){
                if(newest.trace.skipped[i]||!newest.trace.act[i])continue;
                assertEquals(newest.data.issues[i],detail.window.series.get(shown++).key);
            }
            assertTrue(shown>0&&shown<60);
            assertEquals(shown,detail.window.series.size());
            assertEquals(row.actions,reader(db).stability(detail,first.ceiling,"").all().acts);
            assertEquals(base,writes(db));
            var newRun=new CurveSourceR24(db,false,4,.42);
            long base2=writes(db);
            var next=reader(db).load(SELECT,first.ceiling,first.next,"","",true);
            assertEquals(2,next.items.size());assertEquals("",next.next);
            assertEquals(ids.get(10),next.items.get(0).id);assertEquals(ids.get(11),next.items.get(1).id);
            assertEquals(ids.get(0),reader(db).load(SELECT,first.ceiling,"","","",true).items.get(0).id);
            assertEquals(newRun.policy.policyHash(),reader(db).load(SELECT,-1,"","","",true).items.get(0).id);
            assertThrows(IllegalArgumentException.class,()->reader(db).load(SELECT,first.ceiling,"e0","","",true));
            assertThrows(IllegalArgumentException.class,()->reader(db).load(SELECT,first.ceiling,"e99999","","",true));
            assertThrows(IllegalArgumentException.class,()->reader(db).load(REAL,-1,"","","",true));
            assertEquals(base2,writes(db));
            db.execSQL("UPDATE r27_policy SET birth_generation=birth_generation+1 WHERE policy_hash=?",
                    new Object[]{newRun.policy.policyHash()});
            db.execSQL("UPDATE r27_policy SET dataset_hash=? WHERE policy_hash=?",new Object[]{sha("another"),ids.get(0)});
            db.execSQL("UPDATE r27_policy SET state='REJECTED' WHERE policy_hash=?",new Object[]{ids.get(1)});
            var accepted=reader(db).load(SELECT,-1,"","","",true);
            assertEquals(ids.get(2),accepted.items.get(0).id);
            assertEquals(10,accepted.items.size());assertTrue(accepted.next.isEmpty());
            assertThrows(IllegalStateException.class,()->reader(db).load(SELECT,first.ceiling,"",ids.get(0),"",true));
            assertFalse(reader(db).load(SELECT,-1,"","","").recent);
        }
    }

    @Test public void progressCardUsesOnlyVerifiedCurveFromSameExecution()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);new CurveSourceR24(db,true);
            var valid=account(db);
            assertTrue(valid.hasCurve());
            var snapshot=com.ethk3.novaonepro.strategyv2.TrainingReadR24.recent(db,null);
            assertEquals(1,snapshot.size());var receipt=snapshot.get(0);
            var curve=valid.training;
            assertEquals(curve.stability,receipt.stability);
            assertEquals(curve.acts,receipt.actions);
            StringBuilder tape=new StringBuilder();
            for(int i=0;i<curve.n;i++){
                int value=curve.state(i);
                if(value==com.ethk3.novaonepro.strategyv2.FormulaCurveR24.HIT)tape.append('1');
                if(value==com.ethk3.novaonepro.strategyv2.FormulaCurveR24.MISS)tape.append('0');
            }
            assertTrue(tape.length()>0);
            assertEquals(tape.substring(Math.max(0,tape.length()-60)),receipt.actionsInOrder());
            db.beginTransaction();
            try{
                db.execSQL("DROP TRIGGER r24_formula_curve_seal");
                db.execSQL("INSERT OR REPLACE INTO r24_formula_curve SELECT execution,scope,n,zeroblob(length(outcomes)),proof FROM r24_formula_curve");
                var damaged=com.ethk3.novaonepro.strategyv2.TrainingReadR24.recent(db,null).get(0);
                assertEquals("",damaged.actionsInOrder());
                assertTrue(damaged.stability.contains("校验不通过"));
                assertEquals(receipt.hits,damaged.hits);
            }finally{db.endTransaction();}
            assertEquals(receipt.actionsInOrder(),com.ethk3.novaonepro.strategyv2.TrainingReadR24.recent(db,null).get(0).actionsInOrder());
        }
    }
    @Test public void earlyRetirementKeepsEveryHistoricalDecisionAcrossRestartAndRetries()throws Exception{
        File f=File.createTempFile("select-R24-",".db",ApplicationProvider.getApplicationContext().getCacheDir());
        try{
            CurveSourceR24 s;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                replay(db);
                s=new CurveSourceR24(db,false);
                s.publish(db);
                assertEquals(0,count(db,"r27_replay_score"));
                for(String table:new String[]{"r24_formula_interval","r24_formula_execution","r24_formula_curve"})
                    assertEquals(1,count(db,table));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                long baseline=writes(db);
                var total=account(db);
                assertTrue(total.hasCurve());
                assertTrue(total.formula.learnedPermutation);
                assertEquals(s.aggregate.nSched,total.window.scheduled);
                assertEquals(s.aggregate.nAct,total.window.acts);
                assertEquals(s.aggregate.hits,total.window.hits);
                assertEquals(s.aggregate.skippedGap,total.window.invalid);
                assertEquals(s.aggregate.maxLosingStreak,total.window.maxLosing);
                assertTrue(total.note.contains("无最终轮评分"));
                String after="";
                int to=s.split.selectTo;
                long acts=0,hits=0,gaps=0,pass=0,net=0;
                Set<String> seen=new HashSet<>();
                do{
                    var item=reader(db).load(SELECT,-1,"",s.policy.policyHash(),after).items.get(0);
                    var w=item.window;
                    int from=Math.max(s.split.selectFrom,to-60);
                    var page=reader(db).load(SELECT,-1,"",s.policy.policyHash(),after);
                    var all=reader(db).stability(item,page.ceiling,after).all();
                    int begin=Math.max(s.split.selectFrom,to-1440),shots=0,wins=0;
                    for(int v=begin;v<to;v++)if(!s.trace.skipped[v]&&s.trace.act[v]){
                        shots++;wins+=s.trace.hit[v];
                    }
                    assertEquals(s.data.issues[to-1],all.last);assertEquals(s.data.issues[begin],all.first);
                    assertEquals(shots,all.acts);assertEquals(wins,all.hits);
                    assertEquals(690L*wins-300L*(shots-wins),all.net);
                    assertEquals(to-from,w.scheduled);
                    assertEquals(s.data.issues[from],w.first);
                    assertEquals(s.data.issues[to-1],w.last);
                    long local=0,n=0;
                    for(int i=from;i<to;i++){
                        assertTrue(seen.add(s.data.issues[i]));
                        if(s.trace.skipped[i]){gaps++;continue;}
                        if(!s.trace.act[i]){pass++;continue;}
                        FormulaWindowR24.Step step=w.series.get((int)n++);
                        assertEquals(s.data.issues[i],step.key);
                        acts++;hits+=s.trace.hit[i];
                        local+=s.trace.hit[i]==1?690:-300;
                        assertEquals(local,step.cents);
                        assertEquals(n,step.n);
                    }
                    net+=local;assertEquals(w.cents,local);
                    after=item.earlier;
                    assertEquals(from==s.split.selectFrom,after.isEmpty());
                    to=from;
                }while(!after.isEmpty());
                assertEquals(s.split.selectSize(),seen.size());
                assertEquals(acts,total.window.acts);assertEquals(hits,total.window.hits);
                assertEquals(net,total.window.cents);assertEquals(gaps,total.window.invalid);
                assertEquals(pass,total.window.pass);assertEquals(baseline,writes(db));
                assertEquals(0,count(db,"r27_live_frozen"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void changedScoresWrongGenerationLostOwnersAndCorruptTapesHaveNoReturn()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);
            var s=new CurveSourceR24(db,true);
            var valid=account(db);
            assertTrue(valid.hasCurve());assertEquals("",valid.note);
            for(String sql:new String[]{
                    "UPDATE r27_replay_score SET hits=hits+1",
                    "UPDATE r27_replay_score SET n_act=n_act+1",
                    "UPDATE r27_replay_score SET max_losing_streak=max_losing_streak+1",
                    "UPDATE r27_replay_score SET skipped_gap=skipped_gap+1",
                    "UPDATE r27_replay_score SET hits=hits+0.25",
                    "UPDATE r27_policy SET birth_generation=4",
                    "DELETE FROM r24_formula_execution",
                    "DELETE FROM r24_formula_curve",
                    "DELETE FROM r24_formula_interval",
                    "INSERT OR REPLACE INTO r24_formula_curve SELECT execution,scope,n,zeroblob(length(outcomes)),proof FROM r24_formula_curve",
                    "INSERT OR REPLACE INTO r24_formula_interval SELECT scope,issues||'1' FROM r24_formula_interval"}){
                db.beginTransaction();
                try{
                    if(sql.startsWith("INSERT")){
                        String table=sql.contains("curve")?"r24_formula_curve":"r24_formula_interval";
                        db.execSQL("DROP TRIGGER "+table+"_seal");
                    }
                    db.execSQL(sql);
                    var blocked=account(db);
                    assertEquals(sql,0,blocked.window.scheduled);
                    assertEquals(sql,0,blocked.window.cents);
                    assertFalse(sql,blocked.hasCurve());assertFalse(sql,blocked.note.isEmpty());
                }finally{db.endTransaction();}
            }
            assertEquals(s.aggregate.nAct,account(db).window.acts);
            CancellationSignal cancelled=new CancellationSignal();
            cancelled.cancel();
            assertThrows(android.os.OperationCanceledException.class,()->FormulaCurveR24.reopen(
                    db,cancelled,s.policy.policyHash(),s.data.datasetHash,3,true));
        }
    }

    @Test public void theOriginalQueueRollsBackTheWholeIntervalAlongWithItsCurve()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            replay(db);
            var s=new CurveSourceR24(db,true);
            assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL(
                    "INSERT OR IGNORE INTO r24_formula_curve SELECT execution,scope,n+1,outcomes,proof FROM r24_formula_curve"));
            String[] tables={"r24_formula_curve","r24_formula_interval","r24_formula_execution","r27_replay_score"};
            for(String table:tables)db.execSQL("DELETE FROM "+table);
            s.failInsideTransaction(db);
            for(String table:tables)assertEquals(table,0,count(db,table));
            s.publish(db);
            for(String table:tables)assertEquals(table,1,count(db,table));
            assertTrue(account(db).hasCurve());
        }
    }
}
