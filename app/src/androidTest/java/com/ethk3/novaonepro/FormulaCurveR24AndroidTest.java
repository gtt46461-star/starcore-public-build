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

    @Test public void jointSelectorIsAppliedBeforeThePageBoundaryAndNeverToMoney()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            replay(db);
            var r=reader(db);
            var board=new CurveSourceR24(db,true,0,.3);
            for(int i=0;i<11;i++)new CurveSourceR24(db,i%2==0,i%10+1,i<10?.35:.40);
            String target=board.policy.policyHash();
            var selected=TrainingReadR24.recent(db,null,true);
            assertEquals(1,selected.size());
            assertEquals(target,selected.get(0).policy);
            assertNotNull(selected.get(0).sites);
            assertFalse(selected.get(0).first.isEmpty());
            for(var row:r.load(SELECT,-1,"","","",true).items)assertNotEquals(target,row.id);
            assertThrows(IllegalArgumentException.class,()->r.load(REAL,-1,"","","",false,true));
            assertThrows(IllegalArgumentException.class,()->r.load(FROZEN,-1,"","","",false,true));
            for(boolean recent:new boolean[]{false,true}){
                var page=r.load(SELECT,-1,"","","",recent,true);
                assertEquals(1,page.items.size());assertTrue(page.next.isEmpty());
                assertEquals(target,page.items.get(0).id);assertTrue(page.items.get(0).hasCurve());
                assertTrue(page.items.get(0).formula.board);
                assertTrue(page.items.get(0).jointPlot());
                var item=r.load(SELECT,page.ceiling,"",target,"",recent,true).items.get(0);
                assertEquals(page.items.get(0).sites.summary(),item.sites.summary());
                String proof=page.items.get(0).learningLine();
                assertTrue(proof,proof.contains("训练段 "+item.training.train+" 期"));
                assertTrue(proof,proof.contains("实际更新 "+item.training.changed+" 步"));
                assertTrue(proof,proof.contains(item.sites.distinct+"/10 位"));
                assertTrue(item.formula.contextLength>=1);
                assertTrue(item.formula.timeBasis().contains("4096"));
                assertFalse(item.formula.mechanismTitle().contains("回溯"));
            }
        }
        try(var db=SQLiteDatabase.create(null)){
            String id=BoardFeedReaderR24AndroidTest.chartWithPending(db);
            for(int i=0;i<13;i++){
                var s=new IdeaI04CrossPositionR27().generate(new StatsR27.SplitMix(i+91),new IdeaFamilyR27.Context());
                s=s.withSelector(s.position,PolicySpecR27.Rule.MARGIN,.003*(1+i),1,s.meta);
                db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,"+
                        "reason,promoted_at,updated_at,base_policy) VALUES(?,?,1,?,0,?,'',1,1,?)",
                        new Object[]{RuntimeR27.observerId(s.policyHash()),s.fullJson(),new byte[80],RuntimeR27.OBSERVE,s.policyHash()});
            }
            var r=reader(db);long base=writes(db);
            var page=r.load(OBSERVE,-1,"","","",false,true);
            assertEquals(page.status,1,page.items.size());assertEquals(id,page.items.get(0).id);
            var detail=r.load(OBSERVE,page.ceiling,"",id,"",false,true).items.get(0);
            assertEquals(detail.note,6,detail.boards.size());assertEquals(base,writes(db));
            assertTrue(page.items.get(0).jointPlot());assertTrue(detail.jointPlot());
            var mixed=new FormulaAccountsR24.Page();
            var fixed=new PolicySpecR27(PolicyAstR27.leaf("trans2"),2,PolicySpecR27.Rule.MARGIN,.04,.30,1.,false,0,0,null);
            var other=new FormulaAccountsR24.Item(OBSERVE,"fixture-"+fixed.policyHash(),
                    fixed.policyHash(),fixed.fullJson(),RuntimeR27.OBSERVE);
            assertTrue(other.structured());assertFalse(other.jointPlot());
            assertTrue(other.learningLine().isEmpty());assertTrue(other.formula.timeBasis().isEmpty());
            String receipt=page.items.get(0).learningLine();
            assertEquals(detail.learningLine(),receipt);
            var last=detail.boards.get(0);
            assertTrue(receipt,receipt.contains(last.issue+" 期 · 第 10 位"));
            assertTrue(receipt,receipt.contains("冻结前已用 46 期反馈"));
            assertFalse(last.settled);assertTrue(last.acted);
            assertFalse(receipt.contains("命中"));assertFalse(receipt.contains("未中"));
            for(int k=0;k<4;k++)assertEquals(.25,last.horizonWeight(k),0.);
            assertThrows(IllegalArgumentException.class,()->last.horizonWeight(-1));
            assertThrows(IllegalArgumentException.class,()->last.horizonWeight(4));
            assertEquals(base,writes(db));
            other.window.settle(detail.boards.get(0).issue,true,null,"isolated");
            mixed.items.add(other);mixed.items.add(page.items.get(0));
            assertEquals(1,FormulaStatisticsActivityR24.initialSelection(mixed,-1));
            assertEquals(0,FormulaStatisticsActivityR24.initialSelection(mixed,0));
            var sites=BoardReceiptR24.positions(detail.boards);
            assertEquals(1,sites.waiting);assertEquals(1,sites.waiting(9));assertEquals(0,sites.waiting(8));
            assertEquals(0,sites.actions(9));assertEquals(0,sites.actions(8));
            assertEquals(6,sites.distinct);assertEquals(5,sites.changes);
            assertEquals(2,sites.signals);assertEquals(3,sites.abstained);
            assertEquals(detail.window.acts,sites.signals);assertEquals(detail.window.pending,sites.waiting);
            assertEquals(detail.window.pass,sites.abstained);assertEquals(detail.window.hits,sites.hits);
        }
    }

    @Test public void tenPositionOriginalSurvivesPublicationAndReadOnlyPaging()throws Exception{
        File f=File.createTempFile("board-sites-R24-",".db",ApplicationProvider.getApplicationContext().getCacheDir());
        try{
            CurveSourceR24 s;
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                replay(db);s=new CurveSourceR24(db,true,0,.3);
                s.publish(db);
                assertEquals(1,count(db,"r24_formula_sites"));
                s.failInsideTransaction(db);
                assertEquals(1,count(db,"r24_formula_sites"));
                for(String stmt:new String[]{"UPDATE r24_formula_sites SET seal='invalid'",
                        "DELETE FROM r24_formula_sites","INSERT OR REPLACE INTO r24_formula_sites SELECT execution,curve,n,sites,'wrong' FROM r24_formula_sites"}){
                    assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL(stmt));
                }
            }
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                long baseline=writes(db);
                var summary=account(db);
                assertTrue(summary.note,summary.hasCurve());
                assertTrue(summary.formula.board);assertNotNull(summary.sites);
                var sites=summary.sites;assertTrue(sites.distinct>1);assertTrue(sites.changes>0);
                assertEquals(s.aggregate.nAct,sites.acts);assertEquals(s.aggregate.hits,sites.hits);
                var recent=com.ethk3.novaonepro.strategyv2.TrainingReadR24.recent(db,null).get(0);
                assertEquals(0,recent.position);assertEquals(sites.summary(),recent.sites.summary());
                int seen=0,signals=0;
                String before="";
                do{
                    var item=reader(db).load(SELECT,-1,"",s.policy.policyHash(),before).items.get(0);
                    int end=item.training.before(before);
                    int j=0;
                    for(int k=Math.max(0,end-60);k<end;k++){
                        int t=k+s.split.selectFrom;seen++;
                        assertEquals(s.trace.skipped[t]?0:s.trace.at(t),item.sites.site(k));
                        if(s.trace.skipped[t]){assertEquals(0,item.sites.members(k));continue;}
                        int mask=0;
                        for(int x=0;x<3;x++)mask|=1<<s.trace.k3[3*t+x];
                        assertEquals(mask,item.sites.members(k));
                        if(!s.trace.act[t])continue;
                        var step=item.window.series.get(j++);
                        assertEquals(s.data.issues[t],step.key);
                        assertTrue(step.detail,step.detail.contains(item.sites.detail(k)));
                        signals++;
                    }
                    before=item.earlier;
                }while(!before.isEmpty());
                assertEquals(sites.n,seen);assertEquals(sites.acts,signals);
                assertEquals(baseline,writes(db));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                db.execSQL("DROP TRIGGER r24_formula_sites_update");
                db.execSQL("UPDATE r24_formula_sites SET sites=zeroblob(length(sites))");
                assertFalse(account(db).hasCurve());
                assertEquals(0,account(db).window.acts);
                db.execSQL("DROP TRIGGER r24_formula_sites_delete");
                db.execSQL("DELETE FROM r24_formula_sites");
                var legacy=account(db);
                assertTrue(legacy.hasCurve());assertNull(legacy.sites);
                assertTrue(legacy.note,legacy.note.contains("没有选位明细"));
                assertEquals(0,count(db,"r24_formula_sites"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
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
