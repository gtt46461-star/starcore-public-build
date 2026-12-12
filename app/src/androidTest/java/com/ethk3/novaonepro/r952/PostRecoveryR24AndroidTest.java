package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Disposable Android SQLite only. No formal authorization, certificates or real trades. */
@RunWith(AndroidJUnit4.class)
public final class PostRecoveryR24AndroidTest {
    private static final String T="202610020017";
    private static final String TERMINAL=V51ChecksumEngine.sha256("FIXTURE_TERMINAL");
    private static Models.Draw draw(){
        Models.Draw d=new Models.Draw();
        d.issue=T;d.openTime=1790812800000L;d.fetchTime=d.openTime+100;
        for(int i=0;i<10;i++)d.numbers[i]=i+1;
        return d;
    }
    private static int count(SQLiteDatabase db,String where){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM r24_post_retry WHERE "+where,null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }
    private static void sources(SQLiteDatabase db){
        db.execSQL("CREATE TABLE v57_settlement_task_r36(target_issue TEXT PRIMARY KEY,status TEXT,completed_at INTEGER,settlement_hash TEXT,draw_hash TEXT)");
        db.execSQL("CREATE TABLE draw_dependency_source_cp12(issue TEXT PRIMARY KEY,open_time INTEGER,first_seen_at INTEGER,draw_hash_v2 TEXT,dirty INTEGER)");
        db.execSQL("CREATE TABLE r952_candidate_predraw(target_issue,candidate_id,settled,proof_error,label_hash,evidence_role,settlement_hash)");
        db.execSQL("CREATE TABLE r958_frozen_predraw(target_issue,candidate_id,settled,proof_error,label_hash,settlement_hash)");
        db.execSQL("CREATE TABLE research_bound_source_r80(target_issue,candidate_id,settled,proof_error,cohort_hash)");
        db.execSQL("CREATE TABLE r80_probe_forecast(target_issue,forecast_hash)");
        db.execSQL("CREATE TABLE r80_probe_label(forecast_hash)");
        db.execSQL("CREATE TABLE r952_matrix_feedback(target_issue)");
        db.execSQL("CREATE TABLE r952_research_outbox(target_issue,candidate_id)");
        db.execSQL("CREATE TABLE r952_learning_cursor(consumer_id TEXT PRIMARY KEY,trained_until_issue TEXT NOT NULL DEFAULT '',artifact_hash TEXT NOT NULL DEFAULT '',last_delivery_hash TEXT NOT NULL DEFAULT '',updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE r952_artifact(target_issue,candidate_id)");
        db.execSQL("CREATE TABLE r974_computation_receipt(target_issue,candidate_id)");
        Models.Draw d=draw();
        db.execSQL("INSERT INTO v57_settlement_task_r36 VALUES(?,'COMPLETED',?,?,?)",
                new Object[]{T,d.openTime+250,TERMINAL,DrawHashR36.sha256V2(d)});
        db.execSQL("INSERT INTO draw_dependency_source_cp12 VALUES(?,?,?,?,0)",
                new Object[]{T,d.openTime,d.openTime+100,DrawHashR36.sha256V2(d)});
    }
    @Test public void ownerTakeoverAndDurableIndependentRead(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            PostQueueR24.install(db);PostQueueR24.install(db);sources(db);
            db.beginTransaction();
            try{
                for(int i=0;i<2;i++)PostQueueR24.register(db,T,TERMINAL,DrawHashR36.sha256V2(draw()),draw().openTime+250);
                assertEquals(2,count(db,"state='RETRY'"));
                PostQueueR24.ack(db,"ROLLING",T,TERMINAL,null,null);
                PostQueueR24.ack(db,"BRIDGE",T,TERMINAL,null,null);
                db.execSQL("INSERT INTO r958_frozen_predraw VALUES(?,'a',0,'',NULL,NULL),(?,'b',0,'late',NULL,NULL)",new Object[]{T,T});
                PostQueueR24.Job j=PostQueueR24.due(db,System.currentTimeMillis());
                assertEquals("a",j.candidate);
                assertTrue(PostQueueR24.claim(db,j,"first"));
                assertFalse(PostQueueR24.claim(db,j,"other"));
                PostQueueR24.requireOwner(db,j,"first",draw());
                db.execSQL("UPDATE r24_post_retry SET lease_until=1 WHERE owner='first'");
                PostQueueR24.Job next=PostQueueR24.due(db,System.currentTimeMillis());
                assertTrue(PostQueueR24.claim(db,next,"second"));
                try{PostQueueR24.requireOwner(db,j,"first",draw());fail("stale owner accepted");}
                catch(IllegalStateException expected){assertEquals("R24_POST_OWNER_FENCE",expected.getMessage());}
                PostQueueR24.requireOwner(db,next,"second",draw());
                db.execSQL("UPDATE r958_frozen_predraw SET settled=1,label_hash=?,settlement_hash=? WHERE candidate_id='a'",
                        new Object[]{V51ChecksumEngine.sha256("fixture_label"),TERMINAL});
                db.execSQL("UPDATE r24_post_retry SET lease_until=1 WHERE owner='second'");
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertTrue(PostQueueR24.ready(db));
            db.beginTransaction();
            try{assertTrue(PostQueueR24.reconcile(db,System.currentTimeMillis()));db.setTransactionSuccessful();}
            finally{db.endTransaction();}
            assertFalse(PostQueueR24.ready(db));
            assertEquals(3,count(db,"state='DONE'"));
            assertEquals(1,count(db,"generation=2 AND reason='INDEPENDENT_REOPEN'"));
        }
    }
    @Test public void wrongIndexOwnerOrOrderFailsClosed(){
        for(boolean alien:new boolean[]{true,false})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL(PostQueueR24.DDL);
            db.execSQL("CREATE TABLE other_queue(state,wake_after,target)");
            db.execSQL("CREATE INDEX idx_r24_post_due ON "+(alien?"other_queue(state,wake_after,target)":
                    "r24_post_retry(target,wake_after,state)"));
            try{PostQueueR24.install(db);fail("unusable index");}
            catch(IllegalStateException expected){
                assertEquals("R24_POST_INDEX_"+(alien?"OWNER":"COLUMNS")+":idx_r24_post_due",expected.getMessage());
            }
        }
    }
    private static int available(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM ("+PostQueueR24.OUTBOX+")",null)){
            assertTrue(c.moveToFirst());return c.getInt(0);
        }
    }
    @Test public void cursorUsesTheExactLearningOwnerAndWatermark(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            PostQueueR24.install(db);sources(db);
            db.execSQL("INSERT INTO r952_candidate_predraw VALUES(?,'X',1,'',?,'TRAIN_STREAM_V2',?)",
                    new Object[]{T,V51ChecksumEngine.sha256("label"),TERMINAL});
            assertEquals(0,available(db));
            db.execSQL("INSERT INTO r974_computation_receipt VALUES(?,'X')",new Object[]{T});
            assertEquals(1,available(db));
            db.execSQL("INSERT INTO r952_learning_cursor(consumer_id,trained_until_issue,updated_at)"+
                    " VALUES('X',?,1),('R952:Y',?,1),('R952:X','202610020016',1)",new Object[]{T,T});
            assertEquals(1,available(db));
            db.execSQL("UPDATE r952_learning_cursor SET trained_until_issue=? WHERE consumer_id='R952:X'",new Object[]{T});
            assertEquals(0,available(db));
            db.execSQL("UPDATE r952_learning_cursor SET trained_until_issue='202610020018' WHERE consumer_id='R952:X'");
            assertEquals(0,available(db));
        }
    }
    @Test public void rollbackDoesNotPublishObligations(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            PostQueueR24.install(db);
            db.beginTransaction();
            try{PostQueueR24.register(db,T,TERMINAL,DrawHashR36.sha256V2(draw()),draw().openTime+250);}
            finally{db.endTransaction();}
            assertEquals(0,count(db,"1"));
        }
    }
}
