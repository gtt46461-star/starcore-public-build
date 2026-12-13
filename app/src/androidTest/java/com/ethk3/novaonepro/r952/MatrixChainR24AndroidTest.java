package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static org.junit.Assert.*;

/** Synthetic masks and labels in a disposable database. No eligibility or authority rows. */
@RunWith(AndroidJUnit4.class)
public final class MatrixChainR24AndroidTest {
    static final String C="controlled",P=sha("payload"),M=sha("feature"),T=sha("terminal"),
            F="0.4 0.6",A=sha("tree"),V=sha("model"),W=sha("output"),IN=sha("R958_INPUT|"+F+'|'+P);
    private static String fixture(SQLiteDatabase db){
        RollingFixtureR24.source(db);
        ComputationReceiptR974.schema(db);
        db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,draw_hash,status,settlement_hash,completed_at)");
        db.execSQL("CREATE TABLE r952_matrix_snapshot(target_issue TEXT PRIMARY KEY,snapshot_hash,feature_hash,payload_hash,state,created_at)");
        db.execSQL("CREATE TABLE r952_candidate_predraw(target_issue TEXT,candidate_id TEXT,snapshot_hash,captured_at,"
                +"position,prediction_mask,input_hash,frozen_features,settled,actual_number,hit,label_hash,settlement_hash,"
                +"proof_error,evidence_role,structure_hash,model_hash,PRIMARY KEY(target_issue,candidate_id))");
        db.execSQL("CREATE TABLE r952_matrix_feedback(target_issue TEXT PRIMARY KEY,snapshot_hash,settlement_hash,label_hash,"
                +"effective_from_issue,actual_numbers,feedback_hash TEXT UNIQUE,frozen_at,completed_at)");
        db.execSQL("CREATE TABLE r952_research_outbox(delivery_hash TEXT PRIMARY KEY,target_issue TEXT,candidate_id TEXT,"
                +"settlement_hash,label_hash,model_input_hash,event_type,state,attempt_count,lease_until,last_error,created_at,updated_at)");
        String delivery=null;
        for(int i=1;i<=2;i++){
            Models.Draw d=row(i);long t=d.openTime;
            String matrix=sha("MATRIX1|"+d.issue+'|'+M+'|'+P);
            db.execSQL("INSERT INTO r952_matrix_snapshot VALUES(?,?,?,?,'PREDRAW_FROZEN',?)",
                    new Object[]{d.issue,matrix,M,P,t-30});
            db.execSQL("INSERT INTO r952_candidate_predraw VALUES(?,?,?,?,1,7,?,?,0,0,-1,'','','',?,?,?)",
                    new Object[]{d.issue,C,P,t-20,IN,F,ResearchEvaluationRunR967.ROLE,A,V});
            String receipt=sha("R974_COMPUTATION|"+d.issue+'|'+C+'|'+A+'|'+V+'|'+IN+'|'+W+"|7");
            db.execSQL("INSERT INTO r974_computation_receipt VALUES(?,?,?,?,?,?,?,?,7,'trace',?,?)",
                    new Object[]{d.issue,C,A,V,IN,sha("input"),W,F,receipt,t-10});
            if(i==2)break;
            RollingFixtureR24.save(db,d);
            db.execSQL("INSERT INTO "+TASK+" VALUES(?,?,'COMPLETED',?,?)",
                    new Object[]{d.issue,DrawHashR36.sha256V2(d),T,t+30});
            int actual=d.numbers[0];
            String label=sha("R958_LABEL|"+d.issue+'|'+C+"|7|1|"+actual+'|'+T+'|'+P);
            db.execSQL("UPDATE r952_candidate_predraw SET settled=1,actual_number=?,hit=1,label_hash=?,settlement_hash=? WHERE target_issue=?",
                    new Object[]{actual,label,T,d.issue});
            String link=FeedbackMatrixRegistryR952.postDraw(db,d.issue,T);
            assertEquals(link,FeedbackMatrixRegistryR952.postDraw(db,d.issue,T));
            delivery=ResearchOutboxR952.enqueue(db,d.issue,C,T,label,IN);
            assertEquals(delivery,ResearchOutboxR952.enqueue(db,d.issue,C,T,label,IN));
        }
        return delivery;
    }
    private static String create(File file){
        try(SQLiteDatabase db=open(file)){
            db.beginTransaction();
            try{String id=fixture(db);db.setTransactionSuccessful();return id;}
            finally{db.endTransaction();}
        }
    }
    @Test public void predrawPayloadFeedbackAndDeliveryHaveDistinctOwners()throws Exception{
        File f=file();
        try{
            String id=create(f);
            try(SQLiteDatabase db=open(f)){
                MatrixChainR24.requireTraining(db,issue(1),C,id);
                Map<String,Object> first=MatrixChainR24.report(db);
                assertEquals(2,first.get("distinctSnapshots"));assertEquals(1,first.get("distinctCandidates"));
                assertEquals(2,first.get("linkedPredrawRows"));assertEquals(1,first.get("pending"));
                assertEquals(1,first.get("settledFeedback"));assertEquals(1,first.get("linkedDeliveries"));
                assertEquals(0,first.get("completedDeliveries"));assertEquals(0,first.get("unproven"));
                assertNull(first.get("formalSettlement"));assertNull(first.get("independentFutureQuality"));
                db.execSQL("UPDATE r952_research_outbox SET state='COMPLETED'");
                assertEquals(1,MatrixChainR24.report(db).get("completedDeliveries"));
                try{MatrixChainR24.requireTraining(db,issue(2),C,id);fail("pending");}
                catch(IllegalStateException expected){assertTrue(expected.getMessage().startsWith("R24_MATRIX_CHAIN_"));}
                try{MatrixChainR24.requireTraining(db,issue(1),C,sha("substituted"));fail("wrong identity");}
                catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("DELIVERY"));}
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void noCorruptOrAmbiguousOwnerCanBeUsedAsTraining()throws Exception{
        File f=file();
        try{
            String id=create(f);
            try(SQLiteDatabase db=open(f)){
                String p="UPDATE r952_candidate_predraw SET ",m="UPDATE r952_matrix_feedback SET ";
                String[] mutations={p+"snapshot_hash='wrong'",p+"frozen_features='shifted'",p+"proof_error='STALE'",
                        p+"position=2",p+"actual_number=3",p+"hit=0",p+"prediction_mask=15",p+"captured_at=captured_at+20",
                        p+"label_hash='wrong'",p+"model_hash='changed'","UPDATE r952_matrix_snapshot SET snapshot_hash='changed'",
                        m+"effective_from_issue=target_issue",m+"frozen_at=frozen_at-1",m+"actual_numbers='1,2'",
                        m+"settlement_hash='foreign'",m+"label_hash='different'",m+"completed_at=completed_at+1",
                        "UPDATE "+TASK+" SET draw_hash='other'","UPDATE draws SET n1=n2,n2=n1",
                        "UPDATE draws SET dirty=1","UPDATE draws SET first_seen_at=open_time-10",
                        "UPDATE r952_research_outbox SET model_input_hash='changed'",
                        "INSERT INTO r952_research_outbox(delivery_hash,target_issue,candidate_id) SELECT 'x',target_issue,candidate_id FROM r952_research_outbox",
                        "DELETE FROM draws","DELETE FROM r974_computation_receipt","DELETE FROM r952_research_outbox"};
                for(String sql:mutations){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql);
                        try{MatrixChainR24.requireTraining(db,issue(1),C,id);fail(sql);}
                        catch(IllegalStateException expected){assertTrue(sql,expected.getMessage().startsWith("R24_MATRIX_CHAIN_"));}
                        Map<String,Object> report=MatrixChainR24.report(db);
                        assertEquals(sql,0,report.get("linkedDeliveries"));assertTrue(sql,(Integer)report.get("unproven")>0);
                        if(sql.startsWith(m)){
                            try{FeedbackMatrixRegistryR952.postDraw(db,issue(1),T);fail(sql);}
                            catch(IllegalStateException expected){assertEquals("R958_FEEDBACK_REPLAY_DRIFT",expected.getMessage());}
                        }
                    }finally{db.endTransaction();}
                }
                MatrixChainR24.requireTraining(db,issue(1),C,id);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
