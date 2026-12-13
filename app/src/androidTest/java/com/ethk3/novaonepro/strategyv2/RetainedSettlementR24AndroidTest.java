package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.File;
import java.util.List;

/** No network, identity, decision or order route. Reopen physical data between settlement and receipt. */
@RunWith(AndroidJUnit4.class)
public class RetainedSettlementR24AndroidTest {
    static final String ID=StatsR27.sha256("independent-test-owner");
    static final String ISSUE="202608201439";
    static final long ORD=TargetIssueResolver.sequenceOrdinalSU1(ISSUE), AT=1740000000000L;
    static final String TABLE=DrawDependencyInputCP12.TABLE;
    static String issue(int i){return TargetIssueResolver.fromSequenceOrdinalSU1(ORD+i);}
    static long value(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getLong(0);}
    }
    static void tx(SQLiteDatabase db,Runnable r){
        db.beginTransaction();try{r.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void apply(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,boolean commit)throws Exception{
        db.beginTransaction();
        try{
            if(b.before!=null)assertEquals(Integer.valueOf(0),b.before.call(db));
            for(ResearchWriteQueueR27.Op o:b.ops)db.execSQL(o.sql,o.args);
            if(b.after!=null)assertEquals(Integer.valueOf(0),b.after.call(db));
            if(commit)db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void setup(SQLiteDatabase db,boolean research){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+"(target_issue TEXT PRIMARY KEY,draw_issue,draw_hash,status,settlement_hash,completed_at)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R811_DRAW_CANONICAL+"(target_issue TEXT PRIMARY KEY)");
        db.execSQL("CREATE TABLE "+ResearchTaskQueueR967.TABLE+"(kind,status,task_id)");
        RollingFixtureR24.source(db);
        if(!research)return;
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                " VALUES(?,'{}',1.0,?,1,'ACTIVE','fixture',?,?)",new Object[]{ID,new byte[80],AT-100000,AT-100000});
        db.execSQL("INSERT INTO r29_qual_calendar VALUES(?,?,?,'REGISTERED_BEFORE_FUTURE')",new Object[]{ID,ORD,AT-100000});
        SequentialQualificationR27.State s=new SequentialQualificationR27.State(ID,1,.19);
        db.execSQL("INSERT INTO r27_eprocess VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            new Object[]{ID,1,s.alpha,s.logUp,s.logDown,s.n,s.acts,s.hits,s.sumU,s.sumU2,s.lastOrdinal,s.state,s.targetActRate,AT-100000});
    }
    static void freeze(SQLiteDatabase db,int i){
        long at=AT+60000L*i-9900;
        if(i!=0){insert(db,i,issue(i),at,AT+60000L*i);return;}
        recorded(db,i,issue(i),at,AT+60000L*i,"proof-boot",at+100,"proof-boot",200);
    }
    static void recorded(SQLiteDatabase db,int i,String issue,long at,long deadline,String before,long returned,String boot,long mono){
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        FreezeReturnR24.Attempt attempt=new FreezeReturnR24.Attempt(b,
                java.util.Collections.singletonList(new FreezeReturnR24.Key(ID,ORD+i)),
                new FreezeReturnR24.Edge(before,at-50,50));
        try{
            db.beginTransaction();
            try{
                assertEquals(Integer.valueOf(0),b.before.call(db));
                insert(db,i,issue,at,deadline);
                assertEquals(Integer.valueOf(0),b.after.call(db));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            FreezeReturnR24.Edge edge=new FreezeReturnR24.Edge(boot,returned,mono);
            var batches=attempt.returned(edge);assertEquals(1,batches.size());
            for(var batch:batches)apply(db,batch,true);
            assertTrue(attempt.returned(edge).isEmpty());
        }catch(Exception e){throw new AssertionError(e);}
    }
    static void insert(SQLiteDatabase db,int i,String issue,long frozen,long deadline){
        double[] p={.1,.2,.05,.05,.05,.05,.35,.05,.05,.05};
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,-1,0)",
                new Object[]{ID,ORD+i,issue,1,StoreR27.pack(p),1,2,7,1,frozen,deadline});
    }
    static void draw(SQLiteDatabase db,int i){
        Models.Draw d=new Models.Draw();d.issue=issue(i);d.openTime=AT+60000L*i;
        for(int j=0;j<10;j++)d.numbers[j]=j+1;
        RollingFixtureR24.save(db,d);
    }
    static void evict(SQLiteDatabase db){
        tx(db,()->{
            for(int i=0;i<5000;i++)draw(db,i);
            assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,issue(5000)));
            draw(db,5000);
        });
        assertEquals(5000,value(db,"SELECT count(*) FROM draws"));
        assertEquals(0,value(db,"SELECT count(*) FROM draws WHERE issue='"+ISSUE+"'"));
    }
    static List<ResearchWriteQueueR27.Batch> settle(SQLiteDatabase db){
        return LiveShadowsR27.settleOutcomeChunksR31(db,ORD+5000,new long[1],12);
    }
    static QualificationInboxR29.Pass consume(SQLiteDatabase db)throws Exception{
        return QualificationInboxR29.consume(db,(operation,batch)->{apply(db,batch,true);return true;},"('ACTIVE')",ORD);
    }
    @Test public void evictionRollbackRestartReceiptAndLastRelease()throws Exception{
        File file=File.createTempFile("retained-","test.db");
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,true);freeze(db,0);evict(db);
                assertEquals(1,value(db,"SELECT count(*) FROM "+TABLE));
                List<ResearchWriteQueueR27.Batch> pending=settle(db);assertEquals(1,pending.size());
                apply(db,pending.get(0),false);
                assertEquals(-1,value(db,"SELECT hit FROM r27_live_frozen"));
                tx(db,()->assertEquals(0,RollingFixtureR24.release(db)));
                apply(db,settle(db).get(0),true);
                assertEquals(1,value(db,"SELECT hit FROM r27_live_frozen"));
                assertTrue(settle(db).isEmpty());
                tx(db,()->assertEquals(0,RollingFixtureR24.release(db)));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(1,consume(db).consumed);
                assertEquals(0,consume(db).consumed);
                assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_receipt WHERE hit=1"));
                tx(db,()->assertEquals(1,RollingFixtureR24.release(db)));
                assertEquals(0,value(db,"SELECT count(*) FROM "+TABLE));
                assertEquals(1,value(db,"SELECT n FROM r27_eprocess"));
            }
        }finally{file.delete();}
    }
    @Test public void noResearchSchemaRequiresNoExtraHistory(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,false);evict(db);
            assertEquals(0,value(db,"SELECT count(*) FROM "+TABLE));
        }
    }
    @Test public void oneHundredAndTwentyEightSleepingGroupsDoNotHideOneOlderDebt()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);long now=System.currentTimeMillis();
            for(int i=0;i<129;i++){
                freeze(db,i);
                if(i>0)db.execSQL("INSERT INTO r29_pending_draw VALUES(?,?,1,1,?,?,9,0)",new Object[]{ORD+i,issue(i),now,now});
            }
            for(int i=0;i<2;i++)QualificationInboxR29.reconcilePendingDrawsR31(db,(op,b)->{apply(db,b,true);return true;},ORD+130);
            assertEquals(129,value(db,"SELECT count(*) FROM r29_pending_draw"));
            assertEquals(1,value(db,"SELECT checks FROM r29_pending_draw WHERE target_ordinal="+ORD));
        }
    }
    @Test public void conflictingDuplicateAndRetainedDigestCannotManufactureAnOutcome()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);freeze(db,0);draw(db,0);
            tx(db,()->RollingFixtureR24.evict(db,ISSUE));
            assertEquals(1,settle(db).size());
            draw(db,0); // same label, different first observation or original row identity
            db.execSQL("UPDATE draws SET first_seen_at=first_seen_at+10");
            assertTrue(settle(db).isEmpty());
            assertEquals(-1,QualificationInboxR29.rows(db,ID,ORD-1,1).get(0).actual);
            db.execSQL("DELETE FROM draws");
            assertEquals(1,settle(db).size());
            db.execSQL("DROP TRIGGER cp12_draw_dependency_immutable");
            db.execSQL("UPDATE "+TABLE+" SET input_hash='damaged'");
            assertTrue(settle(db).isEmpty());
            assertEquals(0,consume(db).consumed);
            assertEquals(-1,value(db,"SELECT hit FROM r27_live_frozen"));
            assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_receipt"));
        }
    }
    @Test public void commitRejectsSameHitAfterTimestampOrUnselectedValueChanges()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);freeze(db,0);draw(db,0);
            ResearchWriteQueueR27.Batch batch=settle(db).get(0);
            db.execSQL("UPDATE draws SET first_seen_at=first_seen_at+1");
            assertEquals(Integer.valueOf(-1),batch.before.call(db));
            db.execSQL("UPDATE draws SET first_seen_at=first_seen_at-1");
            db.execSQL("UPDATE draws SET n9=n10,n10=n9");
            assertEquals(Integer.valueOf(-1),batch.before.call(db));
            assertTrue(settle(db).isEmpty());
            db.execSQL("UPDATE draws SET n9=n10,n10=n9,draw_hash_version=1");
            assertTrue(settle(db).isEmpty());
            db.execSQL("UPDATE draws SET draw_hash_version=2,dirty=1");
            assertTrue(settle(db).isEmpty());
            db.execSQL("UPDATE draws SET dirty=0");
            apply(db,settle(db).get(0),true);
            final boolean[] altered={false};
            QualificationInboxR29.Pass pass=QualificationInboxR29.consume(db,(op,b)->{
                if(!op.equals("R29_QUAL_CONSUME")){apply(db,b,true);return true;}
                db.execSQL("UPDATE draws SET first_seen_at=first_seen_at+100");
                assertEquals(Integer.valueOf(-1),b.before.call(db));altered[0]=true;return false;
            },"('ACTIVE')",ORD);
            assertTrue(altered[0]);assertEquals(0,pass.consumed);
            assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_receipt"));
        }
    }
    @Test public void soleRecoveryCursorHoldsJustItsTargetAndResolvesOnOriginalArrival()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);draw(db,0);
            db.execSQL("INSERT INTO r29_qual_cursor VALUES(?,?,'MISSING_OPPORTUNITY',0,0,1)",new Object[]{ID,ORD});
            tx(db,()->RollingFixtureR24.evict(db,ISSUE));
            tx(db,()->assertEquals(0,RollingFixtureR24.release(db)));
            db.execSQL("UPDATE r29_qual_cursor SET blocked_ordinal=-1,blocked_reason='NONE'");
            db.execSQL("INSERT INTO r29_pending_draw VALUES(?,?,1,1,1,1,1,0)",new Object[]{ORD,ISSUE});
            tx(db,()->assertEquals(0,RollingFixtureR24.release(db)));
            QualificationInboxR29.reconcilePendingDrawsR31(db,(op,b)->{apply(db,b,true);return true;},ORD+1);
            assertTrue(value(db,"SELECT resolved_at FROM r29_pending_draw")>0);
            tx(db,()->assertEquals(1,RollingFixtureR24.release(db)));
        }
    }
}
