package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static org.junit.Assert.*;

/** Synthetic missing-source and stale-write controls, never phone results. */
@RunWith(AndroidJUnit4.class)
public final class RecoveryLineageR24AndroidTest {
    static final String Q=ResearchTaskQueueR967.TABLE,R=TrainingRecoveryR343.TABLE;
    static String[] existing(SQLiteDatabase db){
        PreparedTurnsR24AndroidTest.setupQueue(db,0);
        tx(db,()->{
            db.execSQL("ALTER TABLE r952_candidate ADD state");
            db.execSQL("ALTER TABLE r952_candidate ADD future_n");
            db.execSQL("ALTER TABLE r952_candidate ADD may_create_real");
            db.execSQL("ALTER TABLE research_training_input_v2 ADD row_count");
            db.execSQL("CREATE TABLE research_action_v2(action_id PRIMARY KEY,child_id,state,last_error,finding_id)");
            db.execSQL("CREATE TABLE r952_artifact(candidate_id)");
            db.execSQL("CREATE TABLE r952_learning_cursor(consumer_id)");
            TrainingEvidenceR24.install(db);
        });
        List<Map<String,Object>> absent=TrainingRecoveryR343.recoveryReport(db);
        assertEquals(5,absent.size());
        for(Map<String,Object> m:absent)assertEquals("ORIGINAL_ABSENT",m.get("resolution"));
        String[] k=new String[5];int i=0;
        for(String key:new String[]{"failed","candidate","protocol","input","action"})k[i++]=(String)absent.get(0).get(key);
        tx(db,()->db.execSQL("INSERT INTO "+Q+"(task_id,kind,candidate_id,target_issue,stream_seq,input_hash,authority_ref,"
                +"status,generation,cursor,last_error,created_at,updated_at) VALUES(?,'TRAIN_CANDIDATE',?,?,?,?,?,"
                +"'FAILED_TERMINAL',7,'FEATURES|64',?,1,2)",new Object[]{k[0],k[1],issue(0),k[2],k[3],k[4],TrainingRecoveryR343.REASON}));
        return k;
    }
    @Test public void currentTerminalOnlyAndRollbackPreserveCooldown(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            String[] k=existing(db);
            assertEquals("WAIT_ORIGINAL_CANDIDATE",RecoveryLineageR24.inspect(db,k).get("resolution"));
            db.beginTransaction();
            try{assertTrue(RecoveryLineageR24.hold(db,k[0],"WAIT_ORIGINAL_CANDIDATE",9000));}
            finally{db.endTransaction();}
            assertEquals("",RecoveryLineageR24.readHold(db,k[0]));
            tx(db,()->{
                assertTrue(RecoveryLineageR24.hold(db,k[0],"WAIT_ORIGINAL_CANDIDATE",9000));
                assertFalse(RecoveryLineageR24.hold(db,k[0],"STALE",9001));
            });
            Map<String,Object> m=RecoveryLineageR24.inspect(db,k);
            assertEquals(69000L,m.get("recheckAfter"));assertEquals("WAIT_ORIGINAL_CANDIDATE",m.get("lastHold"));
            assertEquals(7L,m.get("oldGeneration"));assertEquals("FEATURES|64",m.get("oldCursor"));
            assertEquals(false,m.get("verifiedDevelopment"));assertNull(m.get("successor"));
            assertEquals("0",value(db,"SELECT count(*) FROM "+R));
        }
    }
    @Test public void successorNeedsMatchingReceiptAndCannotAcceptOldHold(){
        for(int mode:new int[]{0,1,2}){
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                String[] k=existing(db);
                db.beginTransaction();
                try{
                    String ast=sha("graph");
                    String next=ResearchTaskQueueR967.enqueue(db,"TRAIN_CANDIDATE",k[1],issue(2),k[2],
                            mode==2?sha("swapped"):k[3],k[4]);
                    String receipt=TrainingRecoveryR343.recoveryJson(k[0],next,k[1],k[2],k[3],ast,"FEATURES|64",mode==1?"6":"7");
                    db.execSQL("INSERT INTO "+R+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                        sha("R343_INFRA_RECOVERY|"+k[0]+'|'+next),k[0],next,k[1],k[2],k[3],ast,k[4],
                        sha(TrainingRecoveryR343.REASON),receipt,sha(receipt),8});
                    assertFalse(RecoveryLineageR24.hold(db,k[0],"STALE",99000));
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                Map<String,Object> row=RecoveryLineageR24.inspect(db,k);
                assertEquals(mode==1?"RECOVERY_SOURCE_CONFLICT":mode==2?"SUCCESSOR_IDENTITY_CONFLICT":
                        "SUCCESSOR_PENDING",row.get("resolution"));
                assertEquals(false,row.get("verifiedDevelopment"));assertEquals("",RecoveryLineageR24.readHold(db,k[0]));
                assertEquals("1",value(db,"SELECT count(*) FROM "+Q+" WHERE status='FAILED_TERMINAL'"));
            }
        }
    }
}
