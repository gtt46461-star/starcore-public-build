package com.ethk3.novaonepro;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.*;
import java.io.File;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FeedbackCursorR24.*;

/** Disposable original CP12 inputs. No result from this fixture is an independent outcome. */
@RunWith(AndroidJUnit4.class)
public final class FeedbackCursorR24AndroidTest {
    static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final String ACK="research_projection_ack_v2",OBS="research_formal_observation_cp12";
    static String h(String s){return V51ChecksumEngine.sha256(s);}
    static String issue(int i){return TargetIssueResolver.fromSequenceOrdinalSU1(
            TargetIssueResolver.sequenceOrdinalSU1("202608201434")+i);}
    static String scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    static void tx(SQLiteDatabase db,Runnable action){
        db.beginTransaction();try{action.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static SQLiteDatabase open(File path){return SQLiteDatabase.openOrCreateDatabase(path,null);}
    static File path()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        return File.createTempFile("feedback-",".db",c.getCacheDir());
    }
    static Models.Draw draw(int i){
        Models.Draw d=new Models.Draw();d.issue=issue(i);d.openTime=1770000000000L+i*60000L;
        for(int k=0;k<10;k++)d.numbers[k]=k+1;
        return d;
    }
    static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        db.execSQL("CREATE TABLE v57_research_task_r967(task_id,status)");
        RollingFixtureR24.source(db);
        db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,draw_issue,draw_hash,status,settlement_hash,completed_at)");
        db.execSQL("CREATE TABLE "+ACK+"(consumer,source_hash,result_hash,through_issue,created_at,PRIMARY KEY(consumer,source_hash))");
        db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,ast,structural_hash,state)");
        db.execSQL("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,state,child_id)");
        db.execSQL("CREATE TABLE research_finding_v2(candidate_version,problem_type,source_issue)");
        db.execSQL("CREATE TABLE research_cp4_frozen_lifetime(lifetime_id TEXT PRIMARY KEY,identity_hash,identity_json,"
                +"hypothesis_id,first_issue,last_issue)");
        db.execSQL("CREATE TABLE research_cp4_window_binding(window_id TEXT PRIMARY KEY,lifetime_id,plan_hash)");
        db.execSQL("CREATE TABLE research_fixed_window_r932(window_id TEXT PRIMARY KEY,candidate_key,structural_hash,"
                +"first_issue,last_issue)");
        db.execSQL("CREATE TABLE research_fixed_pair_r932(window_id TEXT,target_issue TEXT,candidate_hash,candidate_hit,"
                +"champion_hit,settled_at,frozen_at,calibration_hash,position,n1,n2,n3,selected_hit_p,PRIMARY KEY(window_id,target_issue))");
        db.execSQL("CREATE TABLE "+ResearchEvaluationRunR967.ALL+"(candidate_id TEXT PRIMARY KEY,learner_id,ast,"
                +"model_payload,structural_hash,model_hash,trained_until_issue,created_issue,run_hash,rule_hash,integrity_epoch,update_endpoint INTEGER,created_at INTEGER,source_artifact TEXT)");
        db.execSQL("CREATE TABLE r958_frozen_predraw(candidate_id,target_issue,record_hash,position,n1,n2,n3,hit,settled,"
                +"label_hash,settlement_hash,captured_at,proof_error,input_hash,PRIMARY KEY(candidate_id,target_issue))");
        db.execSQL("CREATE TABLE "+ResearchPlatformStoreR929.TABLE_CERTIFICATE+"(certificate_hash TEXT PRIMARY KEY,state,reason,updated_at)");
        db.execSQL("CREATE TABLE "+ResearchPlatformStoreR929.TABLE_CERT_GATE+"(certificate_hash,gate_id,source_hash)");
        db.execSQL("CREATE TABLE "+ResearchPlatformStoreR929.TABLE_REVOCATION+"(certificate_hash TEXT PRIMARY KEY,reason,revoked_at)");
        ResearchFeedbackCP12.schemaCP12(db);FeedbackCursorR24.index(db);FindingWorkR24.install(db);PeerSearchR24.install(db);
    }
    static final class Original {
        final CandidateAstR952 ast=new CandidateAstR952(CandidateAstR952.Operator.POSITION_FREQUENCY,1,20);
        final String id,key,structure,identity,json;
        Original(SQLiteDatabase db)throws Exception{
            CandidateCompilerR952.Model model=CandidateCompilerR952.Model.initial();
            double[] probabilities=new double[10];Arrays.fill(probabilities,.1);
            for(int i=0;i<120;i++)model=model.update(probabilities,1+i%10);
            structure=FrozenCandidateAdapterR958.structure(ast,model);
            id=FrozenCandidateAdapterR958.PREFIX+structure.substring(0,24);key="algorithm:"+id;
            db.execSQL("INSERT INTO "+ResearchEvaluationRunR967.ALL+" VALUES(?,'parent',?,?,?,?,?,?,'','','',0,?,?)",
                new Object[]{id,ast.canonical,model.payload(),structure,model.hash(),issue(-2),issue(-1),1L,V51ChecksumEngine.sha256("fixture|"+id)});
            db.execSQL("INSERT INTO r952_candidate VALUES('parent',?,?,'ACTIVE')",new Object[]{ast.canonical,ast.structuralHash});
            JSONObject o=new JSONObject().put("candidate",key).put("structure",structure);
            StringBuilder b=new StringBuilder("CP4_FREEZE1|"+key+'|'+structure);
            for(String label:new String[]{"bundle","selector","calibration","program","state","code","schema","atom"}){
                o.put(label,h(label));b.append('|').append(h(label));
            }
            json=o.put("family","FREQUENCY").toString();
            identity=h(b+"|FULL1200_SINGLE_POSITION_FIXED_K3|FREQUENCY");
        }
        void add(SQLiteDatabase db,int i,int life,boolean ready){
            String w="w"+life,l="l"+life,target=issue(i),source=h("source"+i),settle=h("settle"+i);
            Models.Draw d=draw(i);long freeze=d.openTime-3000,at=d.openTime+200;
            db.execSQL("INSERT OR IGNORE INTO research_cp4_frozen_lifetime VALUES(?,?,?,?,?,?)",
                new Object[]{l,identity,json,h("hyp"+life),issue(0),issue(25)});
            db.execSQL("INSERT OR IGNORE INTO research_cp4_window_binding VALUES(?,?,?)",new Object[]{w,l,h(w)});
            db.execSQL("INSERT OR IGNORE INTO research_fixed_window_r932 VALUES(?,?,?,?,?)",new Object[]{w,key,structure,issue(0),issue(25)});
            db.execSQL("INSERT INTO research_fixed_pair_r932 VALUES(?,?,?,1,0,?,?,?,1,1,2,3,0.3)",
                new Object[]{w,target,source,at,freeze,h("calibration")});
            db.execSQL("INSERT INTO r958_frozen_predraw VALUES(?,?,?,1,1,2,3,1,1,?,?,?,'',?)",
                new Object[]{id,target,source,h("R958_EVAL_LABEL|"+source+'|'+settle+"|1"),settle,freeze,h("input"+i)});
            db.execSQL("INSERT INTO "+TASK+" VALUES(?,?,?,'COMPLETED',?,?)",
                new Object[]{target,target,DrawHashR36.sha256V2(d),settle,at});
            if(ready)RollingFixtureR24.save(db,d);
        }
    }
    static Ticket claim(SQLiteDatabase db,long now){
        Ticket[] ticket={null};tx(db,()->ticket[0]=FeedbackCursorR24.take(db,now));return ticket[0];
    }
    static ResearchFeedbackCP12.PreparedR24 prepare(SQLiteDatabase db,Ticket t){
        return ResearchFeedbackCP12.prepareR24(null,db,t,Long.MAX_VALUE);
    }
    static void consume(SQLiteDatabase db,Ticket t){
        ResearchFeedbackCP12.PreparedR24 p=prepare(db,t);
        tx(db,()->{
            assertTrue(p.commit(db,Long.MAX_VALUE));
            assertFalse(p.commit(db,Long.MAX_VALUE));
        });
    }
    private void stalled(int count)throws Exception{
        File path=path();
        try{
            try(SQLiteDatabase db=open(path)){
                tx(db,()->schema(db));
                Original original=new Original(db);
                tx(db,()->{
                    for(int i=1;i<=count;i++)original.add(db,i,i,false);
                    original.add(db,count+1,count+1,true);original.add(db,count+2,1,true);
                    RollingFixtureR24.evict(db,issue(count+1));
                });
                for(int i=1;i<=count;i++){
                    Ticket t=claim(db,1);assertNotNull(t);assertEquals(issue(i),t.issue);
                    IllegalStateException missing=assertThrows(IllegalStateException.class,()->prepare(db,t));
                    assertEquals("RESEARCH_DRAW_SOURCE_NOT_READY",missing.getMessage());
                    tx(db,()->{
                        assertFalse(ResearchFeedbackCP12.rejectR24(db,t,missing.getMessage()));
                        defer(db,t,missing.getMessage(),2);
                    });
                }
                assertEquals("0",scalar(db,"SELECT count(*) FROM "+ACK));
                assertEquals(Integer.toString(count),scalar(db,"SELECT count(*) FROM "+WORK+" WHERE state='WAIT'"));
            }
            try(SQLiteDatabase db=open(path)){
                Ticket t=claim(db,3);assertNotNull(t);assertEquals(issue(count+1),t.issue);
                consume(db,t);assertEquals("1",scalar(db,"SELECT count(*) FROM "+ACK));
                assertNull(claim(db,4));
                assertEquals("1",scalar(db,"SELECT count(*) FROM "+WORK+" WHERE reason='WAIT_LIFETIME_PREDECESSOR'"));
                tx(db,()->{for(int i=1;i<=count;i++)RollingFixtureR24.save(db,draw(i));});
                // Original arrival wakes the source even before its retry time.
                Ticket next=claim(db,5);assertNotNull(next);assertTrue(next.generation>=2);consume(db,next);
                for(int i=0;i<20;i++){
                    Ticket due=claim(db,2000+2000L*i);if(due!=null)consume(db,due);
                    if(Integer.toString(count+2).equals(scalar(db,"SELECT count(*) FROM "+ACK)))break;
                }
                assertEquals(Integer.toString(count+2),scalar(db,"SELECT count(*) FROM "+ACK));
                assertEquals(Integer.toString(count+2),scalar(db,"SELECT count(*) FROM "+WORK+" WHERE state='ACK' AND length(receipt)=64"));
                assertEquals("0",scalar(db,"SELECT count(*) FROM research_feedback_rejection_cp12"));
                assertEquals(issue(1)+","+issue(count+2),scalar(db,"SELECT group_concat(target_issue) FROM "
                        +"(SELECT target_issue FROM "+OBS+" WHERE lifetime_id='l1' ORDER BY rowid)"));
                assertNull(claim(db,200000));assertEquals("ok",scalar(db,"PRAGMA quick_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
    @Test public void fourWaitingThenReadyAfterReopen()throws Exception{stalled(4);}
    @Test public void fiveWaitingThenReadyAfterReopen()throws Exception{stalled(5);}
    @Test public void obsoleteGenerationDriftAndTransactionRollbackCannotAcknowledge()throws Exception{
        File path=path();
        try(SQLiteDatabase db=open(path)){
            tx(db,()->schema(db));Original o=new Original(db);o.add(db,1,1,true);
            Ticket old=claim(db,10);
            ResearchFeedbackCP12.PreparedR24 first=prepare(db,old);
            Ticket now=claim(db,40000);assertTrue(now.generation>old.generation);
            tx(db,()->{assertFalse(first.commit(db,Long.MAX_VALUE));defer(db,old,"STALE",40001);assertTrue(current(db,now));});
            ResearchFeedbackCP12.PreparedR24 p=prepare(db,now);
            db.beginTransaction();
            try{assertTrue(p.commit(db,Long.MAX_VALUE));}finally{db.endTransaction();}
            assertEquals("0",scalar(db,"SELECT count(*) FROM "+ACK));
            assertEquals("0",scalar(db,"SELECT count(*) FROM "+OBS));
            tx(db,()->{
                db.execSQL("UPDATE r958_frozen_predraw SET label_hash=?",new Object[]{h("tamper")});
                assertFalse(p.commit(db,Long.MAX_VALUE));assertFalse(ResearchFeedbackCP12.rejectR24(db,now,"RESEARCH_LABEL_HASH"));
            });
            Ticket bad=claim(db,40002);
            assertEquals("RESEARCH_LABEL_HASH",assertThrows(IllegalStateException.class,()->prepare(db,bad)).getMessage());
            tx(db,()->{
                String cert=h("test-certificate");
                db.execSQL("INSERT INTO "+ResearchPlatformStoreR929.TABLE_CERTIFICATE+" VALUES(?,'ACTIVE','',1)",new Object[]{cert});
                db.execSQL("INSERT INTO "+ResearchPlatformStoreR929.TABLE_CERT_GATE+" VALUES(?,'CP4_LIFETIME','l1')",new Object[]{cert});
                assertFalse(ResearchFeedbackCP12.rejectR24(db,bad,"RESEARCH_FORMAL_INTEGRITY"));
                assertTrue(ResearchFeedbackCP12.rejectR24(db,bad,"RESEARCH_LABEL_HASH"));
                assertFalse(ResearchFeedbackCP12.rejectR24(db,bad,"RESEARCH_LABEL_HASH"));
            });
            assertEquals("0",scalar(db,"SELECT count(*) FROM "+ACK));
            assertEquals("REJECTED",scalar(db,"SELECT state FROM "+WORK));
            assertEquals("REVOKED",scalar(db,"SELECT state FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE));
            assertEquals("1",scalar(db,"SELECT count(*) FROM "+ResearchPlatformStoreR929.TABLE_REVOCATION));
            assertEquals("1",scalar(db,"SELECT count(*) FROM research_feedback_rejection_cp12"));
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
}
