package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.EvolutionEvaluationR24AndroidTest;
import com.ethk3.novaonepro.strategyv2.RuntimeR27;
import com.ethk3.novaonepro.strategyv2.PolicyAstR27;
import com.ethk3.novaonepro.strategyv2.PolicySpecR27;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ResearchProgressR24AndroidTest {
    private static FormulaAccountsR24.Item observation(PolicyAstR27.Node n,String status){
        var spec=new PolicySpecR27(n,2,PolicySpecR27.Rule.MARGIN,.04,.30,1.,false,0,0,null);
        var row=new FormulaAccountsR24.Item(FormulaWindowR24.Domain.OBSERVE,"identity-"+spec.policyHash(),
                spec.policyHash(),spec.fullJson(),status);
        assertNotNull(row.formula);
        row.window.acts=7;
        return row;
    }
    @Test public void descriptorsAndRegisteredControlsNeverCountAsStructuralPrograms(){
        var view=new FormulaAccountsR24.Page();
        var g=observation(PolicyAstR27.leaf("gap",2),"OBSERVE_REPAIR1");
        var c=observation(PolicyAstR27.leaf("trans1"),"CONTROL_NULL");
        var p=observation(PolicyAstR27.leaf("trans2"),"OBSERVE_REPAIR1");
        assertTrue(g.reference());assertFalse(g.structured());assertFalse(g.control());
        assertTrue(c.control());assertFalse(c.reference());assertFalse(c.structured());
        assertTrue(p.structured());assertFalse(p.reference());
        assertEquals("基1",g.mark(0));assertEquals("对2",c.mark(1));assertEquals("3",p.mark(2));
        g.window.hits=7;c.window.hits=6;p.window.hits=2;
        view.items.add(g);view.items.add(c);view.items.add(p);
        assertEquals("结构公式 1 · 基础参考 1 · 对照 1",FormulaStatisticsActivityR24.breakdown(view));
        assertEquals(2,FormulaStatisticsActivityR24.initialSelection(view,-1));
        assertEquals(0,FormulaStatisticsActivityR24.initialSelection(view,0));
        var missing=new FormulaAccountsR24.Item(FormulaWindowR24.Domain.OBSERVE,"id","fake","{}","OBSERVE");
        view.items.add(missing);
        assertTrue(FormulaStatisticsActivityR24.breakdown(view).endsWith("未核实 1"));
        assertFalse(missing.reference()||missing.control()||missing.structured());
    }
    @Test public void structuralRowsUseOriginalIndicesAndNoUnsettledDenominator(){
        var page=new FormulaAccountsR24.Page();
        var a=observation(PolicyAstR27.leaf("trans1"),"OBSERVE_REPAIR1");
        var b=observation(PolicyAstR27.leaf("receipt_orbit",3),"OBSERVE_REPAIR1");
        a.window.hits=2;a.window.maxLosing=4;
        b.window.acts=0;b.window.pending=3;
        page.items.add(a);
        page.items.add(observation(PolicyAstR27.leaf("gap",2),"OBSERVE_REPAIR1"));
        page.items.add(observation(PolicyAstR27.leaf("trans1"),"CONTROL_NULL"));
        page.items.add(b);
        assertEquals(3,FormulaStatisticsActivityR24.nextStructural(page,0));
        assertEquals(0,FormulaStatisticsActivityR24.nextStructural(page,3));
        assertTrue(FormulaStatisticsActivityR24.comparisonLine(a,0).contains("2/7"));
        assertTrue(FormulaStatisticsActivityR24.comparisonLine(a,0).contains("最长连挂 4"));
        String waiting=FormulaStatisticsActivityR24.comparisonLine(b,3);
        assertTrue(waiting.startsWith("4 "));assertTrue(waiting.contains("暂无已结样本"));
        assertFalse(waiting.contains("%"));assertTrue(waiting.contains("待结 3"));
        assertTrue(b.formula.learning.contains("4096"));assertEquals("",a.formula.learning);
        page.items.remove(3);
        assertEquals(-1,FormulaStatisticsActivityR24.nextStructural(page,0));
    }
    @Test public void modelProgressOnlyFromSameCommittedPlanAndCheckpoint(){
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r33_atomnet_progress_head(owner TEXT PRIMARY KEY,publication_id,dataset_hash,state_hash,"+
                    "effective_phase,materialized_samples,materialization_required_samples,pretrain_samples,online_position_updates,"+
                    "epoch,phase_offset,next_position,published_at,numerical_abi)");
            db.execSQL("CREATE TABLE r29_model_checkpoint(owner TEXT PRIMARY KEY,dataset_hash,state_hash)");
            db.execSQL("CREATE TABLE r31_atomnet_publication(publication_id TEXT PRIMARY KEY,owner,status,dataset_hash,state_hash,materialized_samples)");
            db.execSQL("CREATE TABLE r24_atom_input_plan(namespace TEXT PRIMARY KEY,train_rows,select_rows,short_or_late)");
            db.execSQL("CREATE TABLE r24_atom_input(namespace,dense,issue,depth,PRIMARY KEY(namespace,dense))");
            String owner=com.ethk3.novaonepro.strategyv2.AtomNetSessionR30.OWNER;
            var stop=new CancellationSignal();
            assertTrue(ResearchProgressR24.load(db,stop,true,true,"").top().contains("等待首份"));
            db.execSQL("INSERT INTO r33_atomnet_progress_head VALUES(?,'p','d','s','MATERIALIZE',120,1000,0,0,0,0,1,1900000000000,?)",
                    new Object[]{owner,ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256});
            db.execSQL("INSERT INTO r29_model_checkpoint VALUES(?,'d','s')",new Object[]{owner});
            db.execSQL("INSERT INTO r31_atomnet_publication VALUES('p',?,'PREPARED','d','s',120)",new Object[]{owner});
            db.execSQL("INSERT INTO r24_atom_input_plan VALUES('d',80,20,5)");
            db.execSQL("INSERT INTO r24_atom_input VALUES('d',11,'202610122001',35),('d',99,'202610122089',123)");
            assertTrue(ResearchProgressR24.load(db,stop,true,true,"").top().contains("未能核对"));
            db.execSQL("UPDATE r31_atomnet_publication SET status='PUBLISHED'");
            var v=ResearchProgressR24.load(db,stop,true,true,"");
            assertTrue(v.problem,v.problem.isEmpty());assertTrue(v.top(),v.top().contains("12 / 100 期"));
            assertTrue(v.details().contains("使用此前 35 期"));assertTrue(v.details().contains("预训练累计 0 样本次"));
            db.execSQL("UPDATE r31_atomnet_publication SET materialized_samples=1000");
            db.execSQL("UPDATE r33_atomnet_progress_head SET effective_phase='TRAIN',materialized_samples=1000,"+
                    "pretrain_samples=864,epoch=1,phase_offset=64");
            v=ResearchProgressR24.load(db,stop,true,true,"");
            assertTrue(v.top(),v.top().contains("第 2 轮训练 64 / 800"));
            assertTrue(v.details().contains("使用此前 123 期"));assertTrue(v.details().contains("预训练累计 864 样本次"));
            db.execSQL("UPDATE r33_atomnet_progress_head SET effective_phase='EVAL_SELECT',pretrain_samples=1600");
            assertTrue(ResearchProgressR24.load(db,stop,true,true,"").top().contains("筛选集复核 64 / 200"));
            db.execSQL("UPDATE r33_atomnet_progress_head SET effective_phase='ONLINE',epoch=2,phase_offset=0,"+
                    "online_position_updates=23,next_position=4");
            v=ResearchProgressR24.load(db,stop,true,true,"");
            assertTrue(v.top(),v.top().contains("已更新 23 个位置"));
            assertTrue(v.details().contains("完成 2 轮筛选"));
            db.execSQL("UPDATE r33_atomnet_progress_head SET next_position=5");
            assertTrue(ResearchProgressR24.load(db,stop,true,true,"").top().contains("未能核对"));
            db.execSQL("UPDATE r33_atomnet_progress_head SET next_position=4");
            db.execSQL("UPDATE r29_model_checkpoint SET state_hash='old'");
            v=ResearchProgressR24.load(db,stop,true,true,"");
            assertFalse(v.top().contains("更新 23"));assertTrue(v.modelDetail.isEmpty());
            assertTrue(v.top().contains("未能核对"));
        }
    }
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
            var page=new FormulaAccountsR24.Page();
            var select=FormulaWindowR24.Domain.SELECT;
            var p=snap.samples.get(0);
            var item=new FormulaAccountsR24.Item(select,p.policy,p.policy,null,"BORN");
            page.items.add(item);
            assertTrue(FormulaStatisticsActivityR24.trainingFirst(select,true,page,snap));
            assertFalse(FormulaStatisticsActivityR24.trainingFirst(FormulaWindowR24.Domain.REAL,true,page,snap));
            assertFalse(FormulaStatisticsActivityR24.trainingFirst(select,false,page,snap));
            assertFalse(FormulaStatisticsActivityR24.trainingFirst(select,true,page,new ResearchProgressR24.Snapshot()));
            item.window.acts=1;
            assertFalse(FormulaStatisticsActivityR24.trainingFirst(select,true,page,snap));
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
            db.execSQL("UPDATE r26_task SET status='NEEDS_FIX' WHERE task_id='r27-evolution'");
            var both=ResearchProgressR24.load(db,null,true,true,"");
            assertTrue(both.impaired());assertTrue(both.evolutionPaused);
            assertTrue(both.alert(),both.alert().contains("创造与进化已停止，需要修复"));
            assertTrue(both.alert().contains("研究分析已隔离，等待自动复核"));
            assertTrue(both.jump().contains("待修复"));
            assertFalse(both.details().contains("internal-data"));
            db.execSQL("UPDATE r26_task SET status='READY',blocked_reason='' WHERE task_id='r27-study-r1'");
            var terminal=ResearchProgressR24.load(db,null,true,true,"");
            assertTrue(ResearchRunCardR24.summary(terminal).contains("已停止，需要修复"));
            assertFalse(terminal.alert().contains("等待自动复核"));
            db.execSQL("UPDATE r26_task SET status='READY',blocked_reason=''");
            var recovered=ResearchProgressR24.load(db,null,true,true,"");
            assertEquals("",recovered.alert());
            assertFalse(recovered.evolutionPaused);
        }
    }

    @Test public void activeProcessCannotMaskAnInterruptedGeneration(){
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r26_task(task_id TEXT PRIMARY KEY,status TEXT,blocked_reason TEXT,steps INTEGER,last_progress INTEGER)");
            String base="DEPENDENCY:category=DEPENDENCY;cause=";
            String suffix=";fingerprint=private:untrusted";
            db.execSQL("INSERT INTO r26_task VALUES('r27-evolution','BLOCKED',?,28,139)",
                    new Object[]{base+"IllegalStateException:R26_UNSLICED_COMPUTATION_CAPACITY"+suffix});
            var s=ResearchProgressR24.load(db,null,true,true,"");
            s.generation=3;s.phase=2;
            assertTrue(s.evolutionPaused);assertTrue(s.impaired());
            assertTrue(s.jump().contains("等待恢复"));assertTrue(s.alert().contains("计算超时"));
            assertTrue(s.stage().contains("上次保存于第 3 代"));
            assertFalse((s.top()+s.details()).contains("private"));
            assertFalse(s.top().contains("构造与变异"));
            assertTrue(ResearchRunCardR24.summary(s).contains("计算超时"));
            db.execSQL("UPDATE r26_task SET blocked_reason=?",new Object[]{
                    base+"CapacityUnavailable:R31_COMPUTE_CAPACITY_WAIT"+suffix});
            var w=ResearchProgressR24.load(db,null,true,true,"");
            assertTrue(w.impaired());assertTrue(w.alert().contains("等待调度"));
            assertFalse(w.alert().contains("计算超时"));
            db.execSQL("UPDATE r26_task SET status='YIELDED'");
            assertFalse(ResearchProgressR24.load(db,null,true,true,"").impaired());
            db.execSQL("UPDATE r26_task SET status='BLOCKED',blocked_reason='NO_NEW_EVENT'");
            assertFalse(ResearchProgressR24.load(db,null,true,true,"").impaired());
        }
    }

    @Test public void chooseAnAvailableDenominatorWithoutRankingWinsOrHidingPasses(){
        var state=new ResearchProgressR24.Snapshot();
        state.generation=3;state.phase=6;
        assertTrue(state.jump().contains("步骤 6/9"));
        state.home=true;state.service="后台开关已关闭";
        assertTrue(state.jump().contains("已关闭"));assertFalse(state.jump().contains("6/9"));
        state.paused.add("研究分析");assertTrue(state.jump().contains("已隔离"));
        state.problem="未知";assertTrue(state.jump().contains("读取不完整"));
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
        var view=new FormulaAccountsR24.Page();
        var random=new FormulaAccountsR24.Item(FormulaWindowR24.Domain.OBSERVE,"random","r",null,"CONTROL_I00");
        var shuffled=new FormulaAccountsR24.Item(FormulaWindowR24.Domain.OBSERVE,"shuffle","s",null,"CONTROL_NULL");
        var waiting=new FormulaAccountsR24.Item(FormulaWindowR24.Domain.OBSERVE,"formula","f",null,"OBSERVE_REPAIR1");
        view.items.add(random);view.items.add(shuffled);view.items.add(waiting);
        assertEquals(2,FormulaStatisticsActivityR24.initialSelection(view,-1));
        random.window.acts=random.window.hits=4;
        assertEquals(0,FormulaStatisticsActivityR24.initialSelection(view,-1));
        waiting.window.acts=4;
        assertEquals(2,FormulaStatisticsActivityR24.initialSelection(view,-1));
        assertEquals(1,FormulaStatisticsActivityR24.initialSelection(view,1));
        assertEquals("随机基线对照",FormulaStatisticsActivityR24.statusLabel(random.status));
        assertEquals("打乱标签对照",FormulaStatisticsActivityR24.statusLabel(shuffled.status));
        assertFalse(waiting.control());assertTrue(random.control());assertTrue(shuffled.control());
        assertEquals("miss",page.items.get(1).id);
    }
}
