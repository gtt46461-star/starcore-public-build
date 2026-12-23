package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardRaceR24.*;

/** Controlled dates and receipts. This does not create a real exposure. */
@RunWith(AndroidJUnit4.class)
public final class BoardTurnStoreR24AndroidTest {
    private static final String SOURCE=StatsR27.sha256("controlled training record");
    private static void store(SQLiteDatabase db,int gen,Map<String,Object> rec){
        db.execSQL("INSERT INTO r27_generation VALUES(?,?,?,?)",new Object[]{gen,RuntimeR27.LOOP,SOURCE,JsonR27.write(rec)});
    }
    private static Map<String,Object> record(int gen,boolean legacy){
        var rec=new LinkedHashMap<String,Object>();rec.put("generation",gen);rec.put("datasetHash",SOURCE);
        if(legacy)return rec;
        var trial=new LinkedHashMap<String,Object>();
        var fixed=new Lane(0,1,2);var updated=new Lane(0,1,2);
        var q=new BoardGrowthR24.Proposal(PolicyAstR27.leaf(BoardProgramR24.TRANSPORT,1,0));
        q.fixed=fixed;q.lane=updated;
        int[] y={1,2,3,4,5,6,7,8,9,10},masks={14,7,7,7,7,7,7,7,7,7};
        fixed.submit(0,true,0,masks,y,.34);updated.submit(0,true,1,masks,y,.35);
        fixed.submit(1,false,0,masks,y,.34);updated.submit(1,true,1,masks,y,.35);
        select(Collections.singletonList(q),q,Collections.emptySet(),trial);
        trial.put("policy","frozen");trial.put("state","PROPOSED");trial.put("scope","H_TRAIN");
        trial.put("formal",false);trial.put("independent",false);trial.put("positions",1023);
        var m=new LinkedHashMap<String,Object>();m.put("abi",BoardProcessNoteR24.ABI);
        m.put("dataset",SOURCE);m.put("generation",gen);m.put("scope","H_TRAIN_AND_SELECT");
        m.put("formal",false);m.put("independent",false);m.put("positions",1023);
        m.put("outcomes",Collections.emptyMap());
        publish(m,Collections.singletonList(trial));
        rec.put(BoardProcessNoteR24.KEY,m);
        ResearchSheetR24.seal(rec);
        return rec;
    }
    private static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r27_generation(generation INTEGER,loop TEXT,dataset_hash TEXT,detail_json TEXT)");
    }
    @Test public void theK3PairReaderKeepsAssignmentAndSelectionSeparate(){
        var data=ReplayDatasetR27.synthetic(1010,400243L,null);
        var stats=new LinkedHashMap<String,Object>();
        var rng=new StatsR27.SplitMix(23318);
        try(var db=SQLiteDatabase.create(null);var f=new FeatureCacheR27(data);
                var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            schema(db);
            var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            var g=ctx.board=new BoardGrowthR24(c,new CreationBudgetR31(15,1L<<40,1L<<32),0,stats);
            assertNull(new IdeaI11ComplementaryEnsembleR27().propose(rng,ctx));
            var p=new IdeaI06RegimeSwitchR27().propose(rng,ctx);
            assertNotNull(p);assertEquals(0,p.position);assertEquals(BoardChoiceR24.OP,BoardPreferenceR24.base(p.ast));
            var measured=(Number)g.issued.get(p.ast).get("assignmentFit");
            assertTrue(measured.intValue()>0);
            g.bind(Collections.singletonList(p));
            var trial=new SuccessiveHalvingR27.Candidate(p,c.selectTrace(p,1.),1.);
            var result=SuccessiveHalvingR27.run(Collections.singletonList(trial),c.split,data);
            BoardProcessNoteR24.record(stats,0,data.datasetHash,result);
            stats.put("generation",0L);stats.put("datasetHash",data.datasetHash);
            ResearchSheetR24.seal(stats);
            db.execSQL("INSERT INTO r27_generation VALUES(?,?,?,?)",
                    new Object[]{0,RuntimeR27.LOOP,data.datasetHash,JsonR27.write(stats)});
            var signal=new CancellationSignal();
            String info=DiscoverySummaryR24.recent(db,signal);
            assertTrue(info,info.contains(BoardChoiceR24.NAME)&&info.contains("训练反馈 "+measured+" 期次"));
            assertTrue(info,info.contains("缺少两个不同来源的十位父公式"));
            assertTrue(info,info.contains("重新组合")&&info.contains("各来源不可相加"));
            assertTrue(info,info.contains("整盘迁移 · 历史提案 1 条")&&info.contains("十位共同反馈 "+measured+" 期次"));
            for(int width:new int[]{10,100,1000,4096})assertTrue(info,info.contains("近 "+width+" 期 · 有效迁移 "));
            assertTrue(info,info.contains("误差改善")&&info.contains("跨窗对照 · 已用")&&info.contains("若全用"));
            assertTrue(info,info.contains("同路径比较 · 历史训练 1 组")&&info.contains("共同信号"));
            db.execSQL("UPDATE r27_generation SET detail_json=replace(detail_json,?,?)",
                    new Object[]{BoardScalePathR24.VERSION,"OTHER_FIELD"});
            String broken=DiscoverySummaryR24.recent(db,signal);
            assertTrue(broken,broken.contains("未通过核对")&&!broken.contains("误差改善"));
            stats.put("padding",new String(new char[DiscoverySummaryR24.BYTE_CAP+1]).replace('\0','a'));
            db.execSQL("UPDATE r27_generation SET detail_json=?",new Object[]{JsonR27.write(stats)});
            assertEquals(info,DiscoverySummaryR24.recent(db,signal));
            db.execSQL("UPDATE r27_generation SET detail_json=replace(detail_json,?,?)",
                    new Object[]{BoardChoiceR24.ABI,"ALIEN_AXIS"});
            String altered=DiscoverySummaryR24.recent(db,signal);
            assertTrue(altered,altered.contains("未通过核对")&&!altered.contains("重新组合"));
            db.execSQL("UPDATE r27_generation SET detail_json=?",new Object[]{JsonR27.write(stats)});
            db.execSQL("UPDATE r27_generation SET detail_json=replace(detail_json,?,?)",
                    new Object[]{"PAIR_PARENT","RULE_PARENT"});
            String bad=DiscoverySummaryR24.recent(db,signal);
            assertTrue(bad,bad.contains("未通过核对")&&!bad.contains(BoardChoiceR24.NAME));
        }
    }
    @Test public void epochWeightsAndOutOfOrderFeedbackSurviveThePagedStore(){
        var data=ReplayDatasetR27.synthetic(1010,400243L,null);
        var stats=new LinkedHashMap<String,Object>();
        var rng=new StatsR27.SplitMix(23318);
        try(var db=SQLiteDatabase.create(null);var f=new FeatureCacheR27(data);
                var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            schema(db);
            var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            var g=ctx.board=new BoardGrowthR24(c,new CreationBudgetR31(15,1L<<40,1L<<32),0,stats);
            assertNull(new IdeaI11ComplementaryEnsembleR27().propose(rng,ctx));
            var p=g.induce(rng,BoardEpochR24.OP);
            assertNotNull(p);assertEquals(0,p.position);assertEquals(BoardEpochR24.OP,BoardPreferenceR24.base(p.ast));
            var measured=(Number)g.issued.get(p.ast).get("assignmentFit");
            assertTrue(measured.intValue()>0);
            g.bind(Collections.singletonList(p));
            var trial=new SuccessiveHalvingR27.Candidate(p,c.selectTrace(p,1.),1.);
            var result=SuccessiveHalvingR27.run(Collections.singletonList(trial),c.split,data);
            BoardProcessNoteR24.record(stats,0,data.datasetHash,result);
            stats.put("generation",0L);stats.put("datasetHash",data.datasetHash);
            ResearchSheetR24.seal(stats);
            db.execSQL("INSERT INTO r27_generation VALUES(?,?,?,?)",
                    new Object[]{0,RuntimeR27.LOOP,data.datasetHash,JsonR27.write(stats)});
            var signal=new CancellationSignal();
            String info=DiscoverySummaryR24.recent(db,signal);
            assertTrue(info,info.contains(BoardEpochR24.NAME)&&info.contains("训练反馈 "+measured+" 期次"));
            assertTrue(info,info.contains("缺少两个不同来源的十位父公式"));
            assertTrue(info,info.contains("预测来源平均权重")&&info.contains("分段半衰期权重"));
            stats.put("padding",new String(new char[DiscoverySummaryR24.BYTE_CAP+1]).replace('\0','a'));
            db.execSQL("UPDATE r27_generation SET detail_json=?",new Object[]{JsonR27.write(stats)});
            assertEquals(info,DiscoverySummaryR24.recent(db,signal));
            db.execSQL("UPDATE r27_generation SET detail_json=replace(detail_json,?,?)",
                    new Object[]{BoardEpochR24.ABI,"ALIEN_AXIS"});
            String altered=DiscoverySummaryR24.recent(db,signal);
            assertTrue(altered,altered.contains("未通过核对")&&!altered.contains("预测来源平均权重"));
            db.execSQL("UPDATE r27_generation SET detail_json=?",new Object[]{JsonR27.write(stats)});
            db.execSQL("UPDATE r27_generation SET detail_json=replace(detail_json,?,?)",
                    new Object[]{"PAIR_PARENT","RULE_PARENT"});
            String bad=DiscoverySummaryR24.recent(db,signal);
            assertTrue(bad,bad.contains("未通过核对")&&!bad.contains(BoardEpochR24.NAME));
        }
    }
    @Test public void sealedJointFitAndPendingParentsRoundTripFromTheProductionReader(){
        var data=ReplayDatasetR27.synthetic(1010,400243L,null);
        var stats=new LinkedHashMap<String,Object>();
        var rng=new StatsR27.SplitMix(23318);
        try(var db=SQLiteDatabase.create(null);var f=new FeatureCacheR27(data);
                var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            schema(db);
            var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            var g=ctx.board=new BoardGrowthR24(c,new CreationBudgetR31(15,1L<<40,1L<<32),0,stats);
            assertNull(new IdeaI11ComplementaryEnsembleR27().propose(rng,ctx));
            var p=new SetIntersectionPolicyR30().propose(rng,ctx);
            assertNotNull(p);assertEquals(0,p.position);assertEquals(BoardTriplesR24.OP,BoardPreferenceR24.base(p.ast));
            var measured=(Number)g.issued.get(p.ast).get("assignmentFit");
            assertTrue(measured.intValue()>0);
            g.bind(Collections.singletonList(p));
            var trial=new SuccessiveHalvingR27.Candidate(p,c.selectTrace(p,1.),1.);
            var result=SuccessiveHalvingR27.run(Collections.singletonList(trial),c.split,data);
            BoardProcessNoteR24.record(stats,0,data.datasetHash,result);
            stats.put("generation",0L);stats.put("datasetHash",data.datasetHash);
            ResearchSheetR24.seal(stats);
            db.execSQL("INSERT INTO r27_generation VALUES(?,?,?,?)",
                    new Object[]{0,RuntimeR27.LOOP,data.datasetHash,JsonR27.write(stats)});
            var signal=new CancellationSignal();
            String info=DiscoverySummaryR24.recent(db,signal);
            assertTrue(info,info.contains(BoardTriplesR24.NAME)&&info.contains("训练反馈 "+measured+" 期次"));
            assertTrue(info,info.contains("缺少两个不同来源的十位父公式"));
            assertTrue(info,info.contains("家族独立选路")&&info.contains("未计入正式结算"));
            stats.put("padding",new String(new char[DiscoverySummaryR24.BYTE_CAP+1]).replace('\0','a'));
            db.execSQL("UPDATE r27_generation SET detail_json=?",new Object[]{JsonR27.write(stats)});
            assertEquals(info,DiscoverySummaryR24.recent(db,signal));
            db.execSQL("UPDATE r27_generation SET detail_json=replace(detail_json,?,?)",
                    new Object[]{BoardAxisStudyR24.ABI,"ALIEN_AXIS"});
            String altered=DiscoverySummaryR24.recent(db,signal);
            assertTrue(altered,altered.contains("未通过核对")&&!altered.contains("家族独立选路"));
            db.execSQL("UPDATE r27_generation SET detail_json=?",new Object[]{JsonR27.write(stats)});
            db.execSQL("UPDATE r27_generation SET detail_json=replace(detail_json,?,?)",
                    new Object[]{"PAIR_PARENT","RULE_PARENT"});
            String bad=DiscoverySummaryR24.recent(db,signal);
            assertTrue(bad,bad.contains("未通过核对")&&!bad.contains(BoardTriplesR24.NAME));
        }
    }
    @Test public void readAndRejectAlteredOrCancelledReceipt(){
        try(var db=SQLiteDatabase.create(null)){
            var signal=new CancellationSignal();
            assertNull(BoardTurnStoreR24.latest(db,signal).report);
            schema(db);
            store(db,3,record(3,true));assertNull(BoardTurnStoreR24.latest(db,signal).report);
            var r=record(4,false);store(db,4,r);store(db,5,record(5,true));
            var page=BoardTurnStoreR24.latest(db,signal);
            assertEquals(5,page.latest);assertEquals(4,page.report.generation);
            assertEquals(1,page.report.half(0).savedAt(1));
            assertEquals(1,page.report.half(1).single(0,true));
            assertTrue(DiscoverySummaryR24.recent(db,signal).contains("两路共同信号 1"));
            var invalid=record(6,false);invalid.put(ResearchSheetR24.KEY,StatsR27.sha256("different"));
            store(db,6,invalid);
            assertThrows(IllegalStateException.class,()->BoardTurnStoreR24.latest(db,signal));
            signal.cancel();
            assertThrows(OperationCanceledException.class,()->BoardTurnStoreR24.latest(db,signal));
        }
    }
    @Test public void pagedFullSealStillRequiredAndSourceCannotBeSubstituted(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            var x=record(6,false);x.put("unrelated",new String(new char[DiscoverySummaryR24.BYTE_CAP+12]).replace('\0','x'));
            store(db,6,x);
            var page=BoardTurnStoreR24.latest(db,new CancellationSignal());
            assertEquals(6,page.report.generation);assertEquals(1,page.report.whole().recovered());
            db.execSQL("UPDATE r27_generation SET dataset_hash=?",new Object[]{StatsR27.sha256("wrong file")});
            assertThrows(IllegalStateException.class,()->BoardTurnStoreR24.latest(db,new CancellationSignal()));
        }
    }
}
