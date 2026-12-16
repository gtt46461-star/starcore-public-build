package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.FROZEN;

/** Checks a committed GRAPH_V3 input against the original 1,200-way scoring
 * proof, then poisons one source at a time in a rolled-back transaction. */
@RunWith(AndroidJUnit4.class)
public final class FrozenGraphR24AndroidTest {
    private static final String P=FrozenCandidateAdapterR958.PREDRAW;
    private static final String PLAN=GlobalResearchScheduleR932.PLAN;
    static String create(SQLiteDatabase db)throws Exception{
        FrozenAccountR24AndroidTest.schema(db);
        db.execSQL("CREATE TABLE "+PLAN+"(target_issue TEXT PRIMARY KEY,input_hash TEXT)");
        PITSnapshotContractR952 pit=FrozenGraphFixtureR24.train(db);
        db.beginTransaction();
        try{
            for(Models.Draw priorDraw:pit.history)RollingFixtureR24.save(db,priorDraw);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        String issue=pit.targetIssue,prior=pit.lastIssue,snapshot=sha256("isolated snapshot "+prior);
        String id;
        try(Cursor c=db.rawQuery("SELECT candidate_id FROM "+ResearchEvaluationRunR967.ALL,null)){
            assertTrue(c.moveToFirst());id=c.getString(0);assertFalse(c.moveToNext());
        }
        var model=FrozenCandidateAdapterR958.load(db,id);
        String key="algorithm:"+id;
        try(var graph=FrozenCandidateAdapterR958.prepareContextCP8(db,model,pit,System.currentTimeMillis())){
            assertEquals(1,graph.frozenMatrices.size());
            var scores=FrozenCandidateAdapterR958.score(model.ast,model.model,pit,graph,true);
            var action=K3ActionSpaceEngine.enumerateIdentityUniverse()[scores.ordinal];
            String input=sha256(snapshot+'|'+pit.snapshotHash+'|'+graph.contextHash);
            String record=sha256("R958_FROZEN_PREDRAW|"+id+'|'+issue+'|'+input+'|'+scores.proof.scoreHash+'|'+scores.ordinal);
            db.beginTransaction();
            try{
                db.execSQL("INSERT INTO "+PLAN+" VALUES(?,?)",new Object[]{issue,snapshot});
                db.execSQL("INSERT INTO "+P+"(target_issue,candidate_id,record_hash,input_hash,position,n1,n2,n3,score,captured_at,"+
                        "frozen_context,context_hash) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{issue,id,record,input,action.position,
                        action.n1,action.n2,action.n3,scores.scores[scores.ordinal],System.currentTimeMillis(),
                        graph.canonicalJson(),graph.contextHash});
                scores.proof.freeze(db,key,model.structure,input,prior,issue,record);
                ResearchCaptureLedgerR932.record(db,issue,key,"FROZEN","EVALUATION_ONLY_NO_TRAINING",record,1,true);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        var before=detail(db,id);
        assertEquals(1,before.window.pending);assertTrue(before.origins.isEmpty());
        Models.Draw draw=new Models.Draw();
        draw.issue=issue;draw.openTime=System.currentTimeMillis()+60000;
        for(int i=0;i<10;i++)draw.numbers[i]=1+(i+8)%10;
        String hash=DrawHashR36.sha256V2(draw),settlement=sha256("settle "+issue);
        db.beginTransaction();
        try{
            RollingFixtureR24.save(db,draw);
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" VALUES(?,?,?,'COMPLETED',?,?)",
                    new Object[]{issue,issue,hash,settlement,draw.openTime+50});
            db.execSQL("INSERT INTO "+DbHelper.TABLE_R811_DRAW_CANONICAL+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?)",
                    new Object[]{issue,hash});
            assertEquals(1,FrozenCandidateAdapterR958.settleOneR24(db,draw,settlement,id));
            assertEquals(0,FrozenCandidateAdapterR958.settleOneR24(db,draw,settlement,id));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return id;
    }
    private static FormulaAccountsR24.Item detail(SQLiteDatabase db,String id){
        var page=new FormulaAccountsR24(db,new CancellationSignal()).load(FROZEN,-1,"",id,"");
        assertEquals(page.status,1,page.items.size());
        var item=page.items.get(0);
        assertEquals(id,item.id);assertEquals(item.note,0,item.window.invalid);
        return item;
    }

    @Test public void originalTrainingAndFrozenMatrixSurviveARegistryChange()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("r24-graph",".db",app.getCacheDir());
        try{
            String id;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                id=create(db);
                db.execSQL("DROP TABLE research_atom_spec_v2");
            }
            String valid;
            FrozenFormulaR24.Origin origin;
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var item=detail(db,id);
                assertEquals(1,item.window.acts);assertEquals(1,item.origins.size());
                origin=item.origins.get(item.window.first);assertNotNull(origin);
                valid=origin.read(db,new CancellationSignal());
                for(String term:new String[]{"矩阵输入 · TransitionMatrix","窗口 50 期","position:3|sourcePosition:4|lag:1",
                        "计算步骤","CP4:n3  = CP4:n0 − CP4:n1","逐项核对原始输入",
                        "第 4 位 → 第 3 位  ·  滞后 1 期","目标号码 1","同行总次数 + 5","冻结值  ",
                        "线性多分类","CP4:","SUBTRACT","sourceSmoothedRowV2~0","训练样本 300","信息熵",origin.issue,origin.input})
                    assertTrue(term,valid.contains(term));
                CancellationSignal cancel=new CancellationSignal();cancel.cancel();
                assertThrows(android.os.OperationCanceledException.class,()->origin.read(db,cancel));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:new String[]{
                        "UPDATE "+PLAN+" SET input_hash='"+sha256("other")+"'",
                        "UPDATE "+P+" SET target_issue='"+origin.base+"'",
                        "UPDATE "+P+" SET captured_at=captured_at+1",
                        "UPDATE "+P+" SET context_hash='"+sha256("alternate")+"'",
                        "UPDATE "+P+" SET frozen_context=replace(frozen_context,'0x','-0x')",
                        "UPDATE "+P+" SET frozen_context=replace(frozen_context,'sourcePosition:4','sourcePosition:3')",
                        "UPDATE "+P+" SET frozen_context=zeroblob(262145)",
                        "UPDATE "+P+" SET settled=0",
                        "UPDATE "+P+" SET record_hash='"+sha256("another prediction")+"'"}){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql);
                        assertThrows(IllegalArgumentException.class,()->origin.read(db,new CancellationSignal()));
                    }finally{db.endTransaction();}
                }
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+ResearchEvaluationRunR967.ALL+" SET trained_until_issue=(SELECT min(issue) FROM draws)");
                    var invalid=new FormulaAccountsR24(db,new CancellationSignal()).load(FROZEN,-1,"",id,"").items.get(0);
                    assertEquals(1,invalid.window.invalid);assertEquals(0,invalid.window.acts);
                    assertTrue(invalid.origins.isEmpty());
                }finally{db.endTransaction();}
                assertEquals(valid,origin.read(db,new CancellationSignal()));
                db.execSQL("DELETE FROM "+PLAN);
                assertTrue(origin.read(db,new CancellationSignal()).startsWith("缺少该期原始调度快照"));
                assertEquals(1,detail(db,id).window.acts);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void projectedSourceRowsKeepTheSelectedLagAndDoNotRenameEarlierMetrics(){
        String type="TransitionMatrix",part="position:10|sourcePosition:2|lag:12";
        String prior=FrozenFormulaR24.transition(type,part,"sourceSmoothedRowV2~9",120,10);
        assertTrue(prior,prior.contains("第 2 位 → 第 10 位")&&prior.contains("目标号码 10")
                &&prior.contains("滞后 12 期")&&prior.contains("120 期")&&prior.contains("10% 先验"));
        String row=FrozenFormulaR24.transition(type,"position:5|lag:3","sourceRowV2~4",50,5);
        assertTrue(row,row.contains("第 5 位 → 第 5 位")&&row.contains("目标号码 5")&&row.contains("保留缺值"));
        assertFalse(row.contains("10% 先验"));
        for(String metric:new String[]{"latestRow~9","latestSmoothedRow~0","sourceRowV2~10","sourceRowV2~-1","sourceRowV2~",""})
            assertEquals("",FrozenFormulaR24.transition(type,part,metric,120,10));
        assertEquals("",FrozenFormulaR24.transition(type,part,"sourceRowV2~2",120,9));
        assertEquals("",FrozenFormulaR24.transition(type,part+"|regime:2","sourceRowV2~2",120,10));
        assertEquals("",FrozenFormulaR24.transition("FrequencyMatrix",part,"sourceRowV2~2",120,10));
    }
}
