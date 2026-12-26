package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.ModelStoreSU2;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.PostQueueR24.*;

public final class PostDelivery35Test {
    private static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK, FIRST="202612230001";
    static void tx(SQLiteDatabase db,Runnable body){
        db.beginTransaction();
        try{body.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static String first(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){return c.moveToFirst()?c.getString(0):"";}
    }
    static String at(int issue){return String.format(Locale.ROOT,"20261223%04d",issue);}
    static Models.Draw draw(String issue){
        Models.Draw d=new Models.Draw();d.issue=issue;d.openTime=StageClock.due(issue);d.fetchTime=d.openTime+50;
        for(int k=0;k<10;k++)d.numbers[k]=1+(k+Integer.parseInt(issue.substring(8)))%10;
        return d;
    }
    static String revision(String issue){return V51ChecksumEngine.sha256("FIXTURE|"+issue);}
    static void setup(SQLiteDatabase db){
        install(db);PostDeliveryR35.ensure(db);
        db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,draw_issue TEXT,status TEXT,completed_at INTEGER,settlement_hash TEXT,draw_hash TEXT)");
        db.execSQL("CREATE TABLE draw_dependency_source_cp12(issue TEXT PRIMARY KEY,open_time INTEGER,first_seen_at INTEGER,draw_hash_v2 TEXT,dirty INTEGER)");
        db.execSQL("CREATE TABLE r952_candidate_predraw(target_issue,candidate_id,settled,proof_error,label_hash,evidence_role,settlement_hash)");
        db.execSQL("CREATE TABLE r958_frozen_predraw(target_issue,candidate_id,settled,proof_error,label_hash,settlement_hash)");
        db.execSQL("CREATE TABLE research_bound_source_r80(target_issue,candidate_id,settled,proof_error,cohort_hash)");
        db.execSQL("CREATE TABLE r80_probe_forecast(target_issue,forecast_hash)");
        db.execSQL("CREATE TABLE r80_probe_label(forecast_hash)");
        db.execSQL("CREATE TABLE r952_matrix_feedback(target_issue)");
        db.execSQL("CREATE TABLE r952_research_outbox(target_issue,candidate_id)");
        db.execSQL("CREATE TABLE r952_learning_cursor(consumer_id TEXT PRIMARY KEY,trained_until_issue TEXT,artifact_hash,last_delivery_hash,updated_at)");
        db.execSQL("CREATE TABLE r952_artifact(target_issue,candidate_id)");
        db.execSQL("CREATE TABLE r974_computation_receipt(target_issue,candidate_id)");
        db.execSQL("CREATE TABLE "+RollingLearnerR343.EVENT+"(target_issue TEXT PRIMARY KEY,draw_hash TEXT NOT NULL,settlement_hash TEXT NOT NULL,completed_at INTEGER NOT NULL,receipt_hash TEXT UNIQUE)");
        db.execSQL("CREATE TABLE su2_live_decision(sequence_ordinal INTEGER PRIMARY KEY,genome_key TEXT,position INTEGER,number_mask INTEGER,act INTEGER,frozen_at INTEGER,target_open_time INTEGER,hit INTEGER,settled_at INTEGER)");
    }
    static void put(SQLiteDatabase db,int index){
        String issue=at(index);
        Models.Draw d=draw(issue);String hash=DrawHashR36.sha256V2(d);
        db.execSQL("INSERT INTO "+TASK+" VALUES(?,?,'COMPLETED',?,?,?)",new Object[]{issue,issue,d.openTime+300,revision(issue),hash});
        db.execSQL("INSERT INTO draw_dependency_source_cp12 VALUES(?,?,?,?,0)",new Object[]{issue,d.openTime,d.fetchTime,hash});
        db.execSQL("INSERT INTO su2_live_decision VALUES(?,'frozen_genome',2,7,1,?,?,NULL,NULL)",
                new Object[]{TargetIssueResolver.sequenceOrdinalSU1(issue),d.openTime-55000,d.openTime});
        register(db,issue,revision(issue),hash,d.openTime+300);
    }
    static void deliver(SQLiteDatabase db,Job j,String owner){
        var d=draw(j.target);
        requireOwner(db,j,owner,d);
        if("ROLLING".equals(j.source))RollingLearnerR343.settled(db,d,j.terminal,j.completed);
        else{
            assertEquals("BRIDGE",j.source);
            assertEquals(1,ModelStoreSU2.settle(db,TargetIssueResolver.sequenceOrdinalSU1(j.target),d.numbers,j.completed));
        }
        ack(db,j.source,j.target,j.terminal,j,owner);
    }
    @Test public void continuousOneAttemptSuccessDoesNotStarveTheOldestOfEitherReceiver(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            tx(db,()->{for(int i=1;i<=8;i++)put(db,i);});
            ArrayList<String> work=new ArrayList<>();
            for(int n=0;n<12;n++){
                final int index=n+9;
                tx(db,()->{
                    put(db,index);Job j=due(db,System.currentTimeMillis());assertNotNull(j);
                    work.add(j.source.substring(0,1)+j.target.substring(8));
                    assertTrue(claim(db,j,"owner"));deliver(db,j,"owner");
                });
            }
            String old=first(db,"SELECT COUNT(*) FROM "+TABLE+" WHERE target=? AND state='DONE'",FIRST);
            System.out.println("SYNTHETIC newest arrivals "+work+" oldestDone="+old);
            assertEquals("2",old);
            assertTrue(work.contains("B0001")&&work.contains("R0001"));
            assertTrue(work.stream().anyMatch(s->s.startsWith("B00")&&Integer.parseInt(s.substring(1))>=9));
            assertTrue(work.stream().anyMatch(s->s.startsWith("R00")&&Integer.parseInt(s.substring(1))>=9));
        }
    }
    static void consume(SQLiteDatabase db,String owner){
        Job j=due(db,System.currentTimeMillis());assertNotNull(j);
        tx(db,()->assertTrue(claim(db,j,owner)));
        tx(db,()->deliver(db,j,owner));
        assertTrue(PostDeliveryR35.delivered(db,j.source,j.target,j.terminal));
    }
    @Test public void locked1122ReceiverKeysRollbackReopenAndVerifyBeforeAnyTrainingClaim()throws Exception{
        File file=File.createTempFile("post35_",".sqlite");
        long start=System.nanoTime();
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db);
                tx(db,()->{for(int i=1;i<=561;i++)put(db,i);});
                assertEquals("1122",first(db,"SELECT count(*) FROM "+TABLE+" WHERE state='RETRY' AND attempts=0"));
                Job abandoned=due(db,System.currentTimeMillis());
                db.beginTransaction();
                try{assertTrue(claim(db,abandoned,"first"));deliver(db,abandoned,"first");}
                finally{db.endTransaction();}
                assertEquals(0L,PostDeliveryR35.read(db).turn);
                assertEquals("0",first(db,"SELECT COUNT(*) FROM "+RollingLearnerR343.EVENT));
                assertEquals("0",first(db,"SELECT COUNT(*) FROM "+PostDeliveryR35.RECEIPT));
                tx(db,()->assertTrue(claim(db,abandoned,"first")));
                assertThrows(IllegalStateException.class,()->tx(db,()->ack(db,abandoned.source,abandoned.target,
                        abandoned.terminal,abandoned,"first")));
                for(int i=0;i<67;i++)consume(db,"serve1");
                // First owner's uncommitted work and process disappear. Its live lease remains.
                assertEquals("67",first(db,"SELECT count(*) FROM "+TABLE+" WHERE state='DONE'"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                PostDeliveryR35.ensure(db);
                assertEquals(68L,PostDeliveryR35.read(db).turn);
                db.execSQL("UPDATE "+TABLE+" SET lease_until=1 WHERE owner='first'");
                for(int i=67;i<1122;i++)consume(db,"serve2");
                assertNull(due(db,System.currentTimeMillis()));
                assertEquals("0",first(db,"SELECT count(*) FROM "+TABLE+" WHERE state<>'DONE'"));
                assertEquals("1122",first(db,"SELECT count(*) FROM "+PostDeliveryR35.RECEIPT));
                assertEquals("561",first(db,"SELECT count(*) FROM "+RollingLearnerR343.EVENT));
                assertEquals("561",first(db,"SELECT count(*) FROM su2_live_decision WHERE hit IN (0,1)"));
                assertEquals("1123",first(db,"SELECT sum(attempts) FROM "+TABLE));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                PostDeliveryR35.ensure(db);
                for(int i=1;i<=561;i++){
                    String target=at(i);
                    for(String source:new String[]{"ROLLING","BRIDGE"})
                        assertTrue(PostDeliveryR35.delivered(db,source,target,revision(target)));
                    int n=draw(target).numbers[1];
                    assertEquals(n<=3?"1":"0",first(db,"SELECT hit FROM su2_live_decision WHERE sequence_ordinal=?",
                            Long.toString(TargetIssueResolver.sequenceOrdinalSU1(target))));
                }
                assertEquals("ok",first(db,"PRAGMA integrity_check"));
                assertEquals("",first(db,"PRAGMA foreign_key_check"));
                System.out.println("SYNTHETIC retries=1122 distinct=561 reclaims=1 hot=0 outstanding=0 rollingEvents=561 SU2=561"
                        +" trainingClaims=0 independentReopen=1122 wallMs="+(System.nanoTime()-start)/1000000L);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void directAckReplaysAndFencedReceiversCannotMintProof(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db);tx(db,()->put(db,1));
            var d=draw(FIRST);
            assertThrows(IllegalStateException.class,()->tx(db,()->ack(db,"BRIDGE",FIRST,revision(FIRST),null,null)));
            assertThrows(IllegalStateException.class,()->tx(db,()->ack(db,"ROLLING",FIRST,revision(FIRST),null,null)));
            for(int k=0;k<2;k++)tx(db,()->{
                RollingLearnerR343.settled(db,d,revision(FIRST),d.openTime+300);
                ack(db,"ROLLING",FIRST,revision(FIRST),null,null);
            });
            assertTrue(PostDeliveryR35.delivered(db,"ROLLING",FIRST,revision(FIRST)));
            assertEquals("0",first(db,"SELECT attempts FROM "+TABLE+" WHERE source='ROLLING'"));
            Job old=due(db,System.currentTimeMillis());
            tx(db,()->assertTrue(claim(db,old,"owner")));
            db.execSQL("UPDATE "+TABLE+" SET lease_until=1 WHERE state='RUNNING'");
            Job next=due(db,System.currentTimeMillis());
            tx(db,()->assertTrue(claim(db,next,"new")));
            assertThrows(IllegalStateException.class,()->tx(db,()->ack(db,old.source,FIRST,old.terminal,old,"owner")));
            tx(db,()->deliver(db,next,"new"));
            assertTrue(PostDeliveryR35.delivered(db,"BRIDGE",FIRST,revision(FIRST)));
            db.execSQL("UPDATE su2_live_decision SET hit=1-hit");
            assertFalse(PostDeliveryR35.delivered(db,"BRIDGE",FIRST,revision(FIRST)));
            assertEquals("2",first(db,"SELECT COUNT(*) FROM "+PostDeliveryR35.RECEIPT));
            db.execSQL("UPDATE "+TASK+" SET settlement_hash=?",new Object[]{revision("new revision")});
            assertThrows(IllegalStateException.class,()->PostDeliveryR35.delivered(db,"ROLLING",FIRST,revision(FIRST)));
        }
    }
    @Test public void unclaimedBudgetAndDeferredPageAreNeverAcknowledgedAsEffective(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db);tx(db,()->put(db,1));
            Job selected=due(db,System.currentTimeMillis());
            assertFalse(runway(100L,100L));
            assertFalse(runway(100L,25000099L));assertTrue(runway(100L,25000100L));
            tx(db,()->PostDeliveryR35.reserve(db,true,"LOOKUP_BUDGET"));
            assertTrue(PostDeliveryR35.read(db).owed);
            assertEquals(0,PostDeliveryR35.read(db).turn);
            Job j=due(db,System.currentTimeMillis());
            assertArrayEquals(selected.key(),j.key());
            tx(db,()->assertTrue(claim(db,j,"claimed")));
            assertFalse(PostDeliveryR35.read(db).owed);
            long now=System.currentTimeMillis();
            tx(db,()->assertEquals(Result.RESCHEDULED,release(db,j,"claimed","WAIT_SU2_SCHEMA",now)));
            assertEquals("1",first(db,"SELECT COUNT(*) FROM "+TABLE+" WHERE state='RETRY' AND wake_after=?",
                    Long.toString(now+1000)));
            Job bridge=due(db,now);
            assertEquals("BRIDGE",bridge.source);
            tx(db,()->{
                assertTrue(claim(db,bridge,"bridge"));
                assertEquals(Result.RESCHEDULED,release(db,bridge,"bridge","EVIDENCE_PAGE",now));
                assertEquals(Result.CLAIM_LOST,release(db,bridge,"bridge","EVIDENCE_PAGE",now));
            });
            assertNull(due(db,now+99));assertEquals("BRIDGE",due(db,now+100).source);
            assertEquals("0",first(db,"SELECT count(*) FROM "+PostDeliveryR35.RECEIPT));
            assertEquals("2",first(db,"SELECT count(*) FROM "+PostDeliveryR35.TRACE+" WHERE phase='RETRY' AND hits=1"));
            db.execSQL("UPDATE "+TABLE+" SET wake_after=0,input_hash='FOREIGN'");
            assertNull(due(db,now));
            for(int i=0;i<2;i++)tx(db,()->assertTrue(reconcile(db,now)));
            assertEquals("2",first(db,"SELECT count(*) FROM "+TABLE+" WHERE state='CONFLICT'"));
        }
    }
    public static String serve(DbStore store,long end){return drainOneR35(store,end).name();}
}
