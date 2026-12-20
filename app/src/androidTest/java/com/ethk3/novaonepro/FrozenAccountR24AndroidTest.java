package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.CandidateAstR952;
import com.ethk3.novaonepro.r952.CandidateCompilerR952;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.FROZEN;

/** Controlled inputs exercise original learning, scoring, 1200-action proof
 * and settlement. The isolated ledger cannot claim future performance. */
@RunWith(AndroidJUnit4.class)
public final class FrozenAccountR24AndroidTest {
    private static final String CAP=ResearchCaptureLedgerR932.TABLE,EXEC=CandidateExecutionAuditR932.TABLE;
    private static final String P=FrozenCandidateAdapterR958.PREDRAW,T=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final String C=DbHelper.TABLE_R811_DRAW_CANONICAL,F=ResearchEvaluationRunR967.ALL;
    private final List<Models.Draw> history=new ArrayList<>();
    private final CandidateAstR952 graph=new CandidateAstR952(CandidateAstR952.Operator.MARKOV_TRANSITION,2,20);
    private CandidateCompilerR952.Model model=CandidateCompilerR952.Model.initial();
    private String owner,key,structure;
    private static String issue(int i){return String.format(Locale.ROOT,"20261127%04d",i);}
    private static Models.Draw draw(int i,long at){
        Models.Draw d=new Models.Draw();d.issue=issue(i);d.openTime=at;
        for(int j=0;j<10;j++)d.numbers[j]=1+(i+7*j)%10;
        assertTrue(d.isValid());return d;
    }
    static void schema(SQLiteDatabase db){
            RollingFixtureR24.source(db);
            db.execSQL("CREATE TABLE "+T+"(target_issue TEXT PRIMARY KEY,draw_issue,draw_hash,status,settlement_hash,completed_at)");
            db.execSQL("CREATE TABLE "+C+"(target_issue TEXT PRIMARY KEY,status,canonical_draw_hash)");
            db.execSQL("CREATE TABLE "+F+"(candidate_id TEXT PRIMARY KEY,learner_id,ast,model_payload,structural_hash,model_hash,"+
                    "trained_until_issue,created_issue,run_hash,rule_hash,integrity_epoch,update_endpoint,created_at,source_artifact)");
            db.execSQL("CREATE TABLE "+P+"(target_issue,candidate_id,record_hash,input_hash,position,n1,n2,n3,score REAL,captured_at INTEGER,frozen_context TEXT DEFAULT '',context_hash TEXT DEFAULT '',"+
                    "settled DEFAULT 0,hit DEFAULT -1,label_hash DEFAULT '',settlement_hash DEFAULT '',proof_error DEFAULT '',"+
                    "PRIMARY KEY(target_issue,candidate_id))");
            AtomAdmissionAuditR932.schema(db);
            CandidateExecutionAuditR932.schema(db);
            // Exact CP4 resource DDL from ResearchMigrationRegistryR952.
            db.execSQL("CREATE TABLE IF NOT EXISTS research_cp4_candidate_resource(candidate_key TEXT NOT NULL,target_issue TEXT NOT NULL,prediction_hash TEXT NOT NULL,execution_proof_hash TEXT NOT NULL,position INTEGER NOT NULL CHECK(position BETWEEN 1 AND 10),regime_id INTEGER NOT NULL CHECK(regime_id BETWEEN 0 AND 3),regime_policy_hash TEXT NOT NULL,drift_js REAL NOT NULL CHECK(drift_js>=0),elapsed_ns INTEGER NOT NULL CHECK(elapsed_ns>0),heap_increment_bytes INTEGER NOT NULL CHECK(heap_increment_bytes>=0),heap_samples INTEGER NOT NULL CHECK(heap_samples>0),measured INTEGER NOT NULL CHECK(measured IN(0,1)),history_n INTEGER NOT NULL CHECK(history_n=100),created_at INTEGER NOT NULL,record_hash TEXT NOT NULL,PRIMARY KEY(candidate_key,target_issue),FOREIGN KEY(candidate_key,target_issue) REFERENCES research_candidate_execution_r932(candidate_key,target_issue));\n");
            ResearchCaptureLedgerR932.schema(db);
    }
    private void setup(SQLiteDatabase db){
        db.beginTransaction();
        try{
            schema(db);
            CandidateCompilerR952.Program compiled=CandidateCompilerR952.compile(graph);
            for(int i=1;i<=160;i++){
                Models.Draw next=draw(i,10000L+i*1000);
                if(i>20)model=model.update(compiled.features(history),next.getNumberAtPosition(graph.position));
                RollingFixtureR24.save(db,next);history.add(0,next);
            }
            assertEquals(140L,model.updates);
            structure=FrozenCandidateAdapterR958.structure(graph,model);
            owner=FrozenCandidateAdapterR958.PREFIX+structure.substring(0,24);
            key="algorithm:"+owner;
            db.execSQL("INSERT INTO "+F+" VALUES(?,?,?,?,?,?,?,?,'','','',0,?,?)",
                    new Object[]{owner,"learner",graph.canonical,model.payload(),structure,model.hash(),
                            issue(160),issue(161),System.currentTimeMillis(),sha256("model origin")});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private void predict(SQLiteDatabase db,int i,boolean reveal,boolean win)throws Exception{
        String target=issue(i),base=issue(i-1);
        FrozenCandidateAdapterR958.Scored scores=FrozenCandidateAdapterR958.score(graph,model,history,true);
        K3ActionSpaceEngine.ActionIdentity action=K3ActionSpaceEngine.enumerateIdentityUniverse()[scores.ordinal];
        String input=sha256("bounded control "+base);
        String record=sha256("R958_FROZEN_PREDRAW|"+owner+'|'+target+'|'+input+'|'+scores.proof.scoreHash+'|'+scores.ordinal);
        db.beginTransaction();
        try{
            db.execSQL("INSERT INTO "+P+"(target_issue,candidate_id,record_hash,input_hash,position,n1,n2,n3,score,captured_at)"+
                    " VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{target,owner,record,input,action.position,action.n1,
                    action.n2,action.n3,scores.scores[scores.ordinal],System.currentTimeMillis()});
            scores.proof.freeze(db,key,structure,input,base,target,record);
            ResearchCaptureLedgerR932.record(db,target,key,"FROZEN","EVALUATION_ONLY_NO_TRAINING",record,1,true);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        if(!reveal)return;
        Models.Draw result=draw(i,System.currentTimeMillis()+10000L*i);
        int[] ns=result.numbers;
        for(int j=0;j<10;j++){
            if((ns[j]==action.n1||ns[j]==action.n2||ns[j]==action.n3)==win){
                int old=ns[action.position-1];ns[action.position-1]=ns[j];ns[j]=old;break;
            }
        }
        String settle=sha256("settle control "+target),hash=DrawHashR36.sha256V2(result);
        db.beginTransaction();
        try{
            RollingFixtureR24.save(db,result);
            db.execSQL("INSERT INTO "+T+" VALUES(?,?,?,'COMPLETED',?,?)",new Object[]{target,target,hash,settle,result.openTime+50});
            db.execSQL("INSERT INTO "+C+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?)",new Object[]{target,hash});
            assertEquals(1,FrozenCandidateAdapterR958.settleOneR24(db,result,settle,owner));
            assertEquals(0,FrozenCandidateAdapterR958.settleOneR24(db,result,settle,owner));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        history.add(0,result);
    }

    private FormulaAccountsR24.Page read(SQLiteDatabase db,long ceiling,String previous){
        FormulaAccountsR24.Page p=new FormulaAccountsR24(db,new CancellationSignal()).load(FROZEN,ceiling,"",owner,previous);
        assertEquals(p.status,1,p.items.size());return p;
    }
    private void intact(FormulaWindowR24 w){
        assertEquals(4,w.scheduled);assertEquals(1,w.pending);assertEquals(1,w.pass);
        assertEquals(0,w.invalid);assertEquals(2,w.acts);assertEquals(1,w.hits);
        assertEquals(FormulaWindowR24.WIN+FormulaWindowR24.MISS,w.cents);
        assertEquals(2,w.series.size());assertEquals(issue(161),w.series.get(0).key);
        assertEquals(issue(162),w.series.get(1).key);assertEquals(FormulaWindowR24.WIN,w.series.get(0).cents);
        assertEquals(-FormulaWindowR24.MISS,w.maxDrawdown);
    }

    void exercise(SQLiteDatabase db)throws Exception{
        setup(db);
        FormulaAccountsR24.Page empty=new FormulaAccountsR24(db,new CancellationSignal()).load(FROZEN,-1,"","","");
        assertEquals(FROZEN.empty,empty.status);
        predict(db,161,true,true);predict(db,162,true,false);predict(db,163,false,false);
        ResearchCaptureLedgerR932.record(db,issue(164),key,"NOT_SELECTED","CONTROL","",0,false);
    }
    @Test public void compositionalSensitivityKeepsBothSerializedInputsAndModelImmutable()throws Exception{
        double[] x={.02,.07,.1,.2,.08,.03,.11,.05,.13,.21};
        double[] original=x.clone();
        CandidateCompilerR952.Model frequency=CandidateCompilerR952.Model.parse(
                CandidateCompilerR952.Model.LEGACY_REVISION+"|0|"+CandidateCompilerR952.encode(new double[10]));
        for(CandidateCompilerR952.Model m:new CandidateCompilerR952.Model[]{frequency,CandidateCompilerR952.Model.initial()}){
            String before=m.payload();
            org.json.JSONObject measure=FrozenInputStabilityR82.evaluate(m,x);
            assertEquals("COMPLETE",measure.getString("status"));
            assertEquals("R82_COMPOSITIONAL_INPUT_1PCT_V2",measure.getString("revision"));
            assertFalse(measure.getBoolean("may_authorize_real"));
            assertEquals(16,measure.getInt("attempted_n"));
            org.json.JSONArray rows=measure.getJSONArray("observations");
            assertEquals(16,rows.length());
            for(int j=0;j<16;j++){
                int index=j/2,sign=j%2==0?-1:1;
                org.json.JSONObject r=rows.getJSONObject(j);
                assertEquals(index,r.getInt("feature_index"));
                assertEquals(sign,r.getInt("sign"));
                // Both start with zero output weights. Changing one part's odds
                // by a factor k moves twice that part's change in L1 distance.
                double part=x[index],k=1+.01*sign;
                assertEquals(2*Math.abs(k*part/(1-part+k*part)-part),r.getDouble("l1"),1e-12);
            }
            assertArrayEquals(original,x,0);
            assertEquals(before,m.payload());
            double[] invalid=x.clone();invalid[9]-=.01;
            try{FrozenInputStabilityR82.evaluate(m,invalid);fail("invalid original accepted");}
            catch(IllegalArgumentException rejected){assertEquals("R958_PROBABILITY_SUM",rejected.getMessage());}
        }
    }

    @Test public void reopensExactDrawsAndRejectsWrongModelExecutionAndLabel()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("frozen-statistics",".db",app.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                exercise(db);
            }
            long ceiling;
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                FormulaAccountsR24.Page list=new FormulaAccountsR24(db,new CancellationSignal()).load(FROZEN,-1,"","","");
                assertEquals(list.status,1,list.items.size());
                assertTrue(list.items.get(0).note,list.items.get(0).note.contains("同位相邻期条件转移 · 窗口上限 20 期"));
                assertTrue(list.items.get(0).origins.isEmpty());
                assertEquals(owner,list.items.get(0).id);ceiling=list.ceiling;
                intact(list.items.get(0).window);intact(read(db,ceiling,"").items.get(0).window);
                var item=read(db,ceiling,"").items.get(0);
                var agg=new FormulaAccountsR24(db,new CancellationSignal()).stability(item,ceiling,"").all();
                assertEquals(4,agg.span);assertEquals(2,agg.acts);assertEquals(1,agg.hits);
                assertEquals(1,agg.waiting);assertEquals(1,agg.pass);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(String sql:new String[]{
                        "UPDATE "+EXEC+" SET payload=payload||' '",
                        "UPDATE "+EXEC+" SET action_count=1199",
                        "UPDATE "+EXEC+" SET max_error=0.5",
                        "UPDATE "+P+" SET n1=n2",
                        "UPDATE "+P+" SET captured_at=9223372036854775807",
                        "UPDATE "+P+" SET hit=1-hit",
                        "UPDATE "+P+" SET label_hash='"+sha256("wrong")+"'" ,
                        "UPDATE "+P+" SET score=0",
                        "UPDATE "+T+" SET status='PENDING'",
                        "UPDATE "+C+" SET canonical_draw_hash='"+sha256("other")+"'" ,
                        "DELETE FROM "+ResearchCaptureLedgerR932.EVENT,
                        "DELETE FROM "+P}){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql+" WHERE target_issue=?",new Object[]{issue(161)});
                        FormulaWindowR24 w=read(db,ceiling,"").items.get(0).window;
                        assertEquals(sql,1,w.invalid);assertEquals(1,w.acts);assertEquals(0,w.hits);
                        assertEquals(FormulaWindowR24.MISS,w.cents);
                    }finally{db.endTransaction();}
                }
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+F+" SET model_hash=?",new Object[]{sha256("unseen model")});
                    FormulaWindowR24 w=read(db,ceiling,"").items.get(0).window;
                    assertEquals(4,w.invalid);assertEquals(0,w.acts);
                }finally{db.endTransaction();}
                for(int i=165;i<=224;i++)
                    ResearchCaptureLedgerR932.record(db,issue(i),key,"NOT_SELECTED","CONTROL","",0,false);
                intact(read(db,ceiling,"").items.get(0).window);
                FormulaAccountsR24.Item current=read(db,-1,"").items.get(0);
                assertEquals(60,current.window.pass);assertEquals(0,current.window.acts);
                assertEquals(issue(165),current.earlier);
                intact(read(db,-1,current.earlier).items.get(0).window);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
