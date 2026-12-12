package com.ethk3.novaonepro.r952;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.concurrent.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingLearnerR343.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24.*;
import static org.junit.Assert.*;

/** Isolated writer, event and receipt tests. The fixture has no prediction or trade owner. */
@RunWith(AndroidJUnit4.class)
public class RollingDutyR24AndroidTest {
    static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static String sha(String s){return V51ChecksumEngine.sha256(s);}
    static String issue(int i){return TargetIssueResolver.fromSequenceOrdinalSU1(
            TargetIssueResolver.sequenceOrdinalSU1("202608201439")+i);}
    static String value(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    static void tx(SQLiteDatabase db,Runnable r){
        db.beginTransaction();
        try{r.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void setup(SQLiteDatabase db){
        tx(db,()->{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
            db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,state TEXT)");
            db.execSQL("CREATE TABLE research_training_protocol_v2(candidate_id TEXT UNIQUE,protocol_hash TEXT PRIMARY KEY,validation_last TEXT)");
            db.execSQL("CREATE TABLE research_development_receipt_v2(protocol_hash TEXT UNIQUE,receipt_hash TEXT PRIMARY KEY)");
            db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,draw_issue,draw_hash,status,settlement_hash,completed_at)");
            db.execSQL("CREATE TABLE "+DbHelper.TABLE_R811_DRAW_CANONICAL+"(target_issue TEXT PRIMARY KEY)");
            db.execSQL("CREATE TABLE "+ResearchTaskQueueR967.TABLE+"(kind,status,task_id)");
            RollingFixtureR24.source(db);schema(db);RollingStorageAccountingR343.schema(db);install(db);
        });
    }
    static String[] identity(SQLiteDatabase db,String who){
        db.execSQL("INSERT INTO r952_candidate VALUES(?,'ACTIVE')",new Object[]{who});
        db.execSQL("INSERT INTO research_training_protocol_v2 VALUES(?,?,?)",new Object[]{who,sha(who),issue(0)});
        db.execSQL("INSERT INTO research_development_receipt_v2 VALUES(?,?)",new Object[]{sha(who),sha("dev"+who)});
        return new String[]{who,"unused",sha("ast"),"",issue(0),sha(who),sha("dev"+who)};
    }
    static Models.Draw row(int i){
        Models.Draw d=new Models.Draw();d.issue=issue(i);d.openTime=1770000000000L+60000L*i;
        for(int j=0;j<10;j++)d.numbers[j]=1+(j+i)%10;
        return d;
    }
    static void task(SQLiteDatabase db,int i,boolean emit){
        Models.Draw d=row(i);
        db.execSQL("INSERT INTO "+TASK+" VALUES(?,?,?,'COMPLETED',?,?)",
            new Object[]{d.issue,d.issue,DrawHashR36.sha256V2(d),sha("settle"+i),100+i});
        if(emit){
            settled(db,d,sha("settle"+i),100+i);
            settled(db,d,sha("settle"+i),100+i);
        }
    }
    static void version(SQLiteDatabase db,String who,String id,String target,String parent,boolean original){
        db.execSQL("INSERT INTO "+VERSION+"(version_id,candidate_id,predecessor,cutoff_issue,input_first_issue,ast_hash,"
                +"protocol_hash,protocol_json,input_hash,input_bytes,input_blob,train_n,train_first,train_last,validation_first,"
                +"validation_last,seed,state,prefix_hash,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,1,x'00',300,?,?,?,?,"
                +"42,'FEATURES',?,1,1)",new Object[]{id,who,parent,target,issue(0),sha("ast"),sha("p"+id),
                "{\"requiresOriginal\":"+original+"}",sha("in"),issue(0),issue(0),issue(1),target,sha("prefix")});
        db.execSQL("INSERT OR IGNORE INTO "+HEAD+"(candidate_id,updated_at) VALUES(?,1)",new Object[]{who});
    }
    static File file()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        return File.createTempFile("rolling-",".sqlite",ctx.getCacheDir());
    }
    static SQLiteDatabase open(File f){return SQLiteDatabase.openOrCreateDatabase(f,null);}
    static void consume(SQLiteDatabase db,String[] id,int i,long now){
        Job job=offer(db,id,now);assertNotNull(job);assertEquals(issue(i),job.target);
        assertEquals("",job.reason);assertTrue(permit(db,id,job,false,now,""));
        String v="v"+i;
        version(db,id[0],v,job.target,id[3],false);claim(db,job,v,now);
        assertFalse(permit(db,id,job,false,now,""));
        defer(db,job,"STALE_WORKER",now);
        assertNotEquals("STALE_WORKER",value(db,"SELECT last_reason FROM "+HEAD));
        assertEquals("",beforeCommit(db,v));
        db.execSQL("UPDATE "+TASK+" SET settlement_hash='changed' WHERE target_issue=?",new Object[]{issue(i)});
        assertEquals("WAIT_EXACT_SETTLEMENT",beforeCommit(db,v));
        db.execSQL("UPDATE "+TASK+" SET settlement_hash=? WHERE target_issue=?",new Object[]{sha("settle"+i),issue(i)});
        assertEquals("",beforeCommit(db,v));
        db.execSQL("UPDATE "+VERSION+" SET state='COMPLETE' WHERE version_id=?",new Object[]{v});
        db.execSQL("UPDATE "+HEAD+" SET version_id=?,through_issue=? WHERE candidate_id=?",new Object[]{v,job.target,id[0]});
        close(db,v,"COMPLETE",sha(v),now);
        id[3]=v;id[4]=job.target;
    }
    @Test public void reorderedSettlementRollbackReopenAndReplay()throws Exception{
        File f=file();
        try{
            String[] id;
            try(SQLiteDatabase db=open(f)){
                setup(db);id=identity(db,"model");
                tx(db,()->{
                    task(db,3,true);Job job=offer(db,id,10);
                    assertEquals("WAIT_EARLIER_AUTHORITY",job.reason);
                    assertNull(offer(db,id,11));assertEquals("1",value(db,"SELECT count(*) FROM "+TABLE));
                });
                db.beginTransaction();
                try{task(db,1,true);assertEquals(issue(1),offer(db,id,12).target);}
                finally{db.endTransaction();}
                assertEquals("1",value(db,"SELECT count(*) FROM "+EVENT));
            }
            try(SQLiteDatabase db=open(f)){
                tx(db,()->{task(db,1,true);consume(db,id,1,20);});
                tx(db,()->{task(db,2,true);consume(db,id,2,30);});
                tx(db,()->{assertNull(offer(db,id,31));consume(db,id,3,2000);});
                assertEquals("3",value(db,"SELECT count(*) FROM "+TABLE+" WHERE state='COMPLETE' AND length(output_hash)=64"));
                assertEquals("3",value(db,"SELECT count(*) FROM "+EVENT));
                assertEquals("3",value(db,"SELECT count(*) FROM "+VERSION));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("UPDATE "+TABLE+" SET state='WAIT'"));
                tx(db,()->assertNull(offer(db,id,4000)));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    private static Callable<Boolean> competitor(SQLiteDatabase db,String[] id,Job job,CyclicBarrier gate){
        return ()->{
            gate.await(60,TimeUnit.SECONDS);db.beginTransaction();
            try{
                boolean won=permit(db,id,job,true,300,"");
                if(won){
                    version(db,id[0],id[0],job.target,"",true);claim(db,job,id[0],300);
                    db.execSQL("INSERT INTO "+ResearchTaskQueueR967.TABLE+"(kind,status) VALUES(?,'READY')",new Object[]{KIND});
                }
                db.setTransactionSuccessful();return won;
            }finally{db.endTransaction();}
        };
    }
    @Test public void twoConnectionsContendForLastSeatAndCannotCreateOrphans()throws Exception{
        File f=file();ExecutorService pool=Executors.newFixedThreadPool(2);
        try(SQLiteDatabase a=open(f);SQLiteDatabase b=open(f)){
            setup(a);String[] x=identity(a,"x"),y=identity(a,"y");
            Job[] p=new Job[2];
            tx(a,()->{
                task(a,1,true);
                for(String who:new String[]{"a","b","c"}){
                    identity(a,who);version(a,who,who,issue(1),"",false);
                }
                assertEquals("WAIT_CANDIDATE_ALREADY_ACTIVE",capacity(a,"a",false));
                p[0]=offer(a,x,100);p[1]=offer(a,y,100);
                assertEquals("",capacity(a,"x",true));
            });
            tx(b,()->assertEquals("",capacity(b,"y",true)));
            CyclicBarrier gate=new CyclicBarrier(2);
            Future<Boolean> one=pool.submit(competitor(a,x,p[0],gate)),two=pool.submit(competitor(b,y,p[1],gate));
            assertNotEquals(one.get(90,TimeUnit.SECONDS),two.get(90,TimeUnit.SECONDS));
            assertEquals("4",value(a,"SELECT count(*) FROM "+VERSION+" WHERE "+ACTIVE));
            assertEquals("1",value(b,"SELECT count(*) FROM "+TABLE+" WHERE state='ACTIVE'"));
            assertEquals("1",value(a,"SELECT count(*) FROM "+TABLE+" WHERE state='WAIT' AND reason='WAIT_ROLLING_FOUR_SEATS'"));
            assertEquals("1",value(b,"SELECT count(*) FROM "+ResearchTaskQueueR967.TABLE));
            tx(b,()->{
                b.execSQL("UPDATE "+VERSION+" SET state='FAILED' WHERE candidate_id='c'");
                assertEquals("",capacity(b,"free",false));
                assertEquals("WAIT_ROLLING_ORIGINAL_SEAT",capacity(b,"free",true));
                assertEquals("ROLLING_STORAGE_CAPACITY",writeWaitReasonR343(b,64L<<20,false,0));
                assertTrue(queueHasCapacityR343(b));
                b.execSQL("WITH RECURSIVE seq(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM seq WHERE n<"
                        +(ResearchTaskQueueR967.MAX_ACTIVE-1)+") INSERT INTO "+ResearchTaskQueueR967.TABLE+"(kind,status) SELECT 'OTHER','READY' FROM seq");
                assertFalse(queueHasCapacityR343(b));
                String[] lost="x".equals(value(b,"SELECT candidate FROM "+TABLE+" WHERE state='WAIT'"))?x:y;
                Job waiting=offer(b,lost,1500);
                assertFalse(permit(b,lost,waiting,false,1500,"WAIT_ROLLING_QUEUE_CAPACITY"));
                assertEquals("WAIT_ROLLING_QUEUE_CAPACITY",value(b,"SELECT reason FROM "+TABLE+" WHERE state='WAIT'"));
                assertEquals("4",value(b,"SELECT count(*) FROM "+VERSION));
            });
        }finally{pool.shutdownNow();SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void oldestMissingSourceCannotHideLaterEventOrLoseItsTurn()throws Exception{
        File f=file();
        try{
            try(SQLiteDatabase db=open(f)){
                setup(db);
                tx(db,()->{
                    task(db,1,false);task(db,2,false);task(db,3,true);RollingFixtureR24.save(db,row(2));
                    assertFalse(RollingScanR24.advance(db,10));
                    assertEquals("WAIT_ORIGINAL",value(db,"SELECT reason FROM "+RollingScanR24.GAP+" WHERE attempts=1"));
                    assertTrue(RollingScanR24.advance(db,11));
                    assertEquals("2",value(db,"SELECT count(*) FROM "+EVENT));
                });
            }
            try(SQLiteDatabase db=open(f)){
                tx(db,()->{
                    RollingFixtureR24.save(db,row(1));assertTrue(RollingScanR24.advance(db,2000));
                    assertFalse(RollingScanR24.advance(db,2001));
                    assertEquals("3",value(db,"SELECT count(*) FROM "+EVENT));
                    assertEquals("2",value(db,"SELECT count(*) FROM "+RollingScanR24.GAP+" WHERE state='ACK'"));
                    assertEquals(issue(1),value(db,"SELECT first_observed FROM "+RollingScanR24.SCAN));
                    task(db,4,false);Models.Draw bad=row(4);int a=bad.numbers[0];bad.numbers[0]=bad.numbers[1];bad.numbers[1]=a;
                    RollingFixtureR24.save(db,bad);assertFalse(RollingScanR24.advance(db,3000));
                    assertEquals("ORIGINAL_HASH_DRIFT",value(db,"SELECT reason FROM "+RollingScanR24.GAP+" WHERE state='WAIT'"));
                    assertEquals("3",value(db,"SELECT count(*) FROM "+EVENT));
                });
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void pendingSourcesShareOneRetainedCopyUntilBothFinish()throws Exception{
        File f=file();
        try(SQLiteDatabase db=open(f)){
            setup(db);String[] a=identity(db,"a"),b=identity(db,"b");
            tx(db,()->{
                task(db,1,true);RollingFixtureR24.save(db,row(0));RollingFixtureR24.save(db,row(1));
                assertNotNull(offer(db,a,100));assertNotNull(offer(db,b,100));
                RollingFixtureR24.evict(db,issue(0));
                assertEquals(0,RollingFixtureR24.release(db));
                assertNotNull(DrawDependencyInputCP12.verifiedDrawR24(db,issue(0)));
                DrawDependencyInputCP12.verifyRangeR24(db,issue(0),issue(1));
                assertEquals("1",value(db,"SELECT count(*) FROM "+DrawDependencyInputCP12.TABLE));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL(
                        "UPDATE "+DrawDependencyInputCP12.TABLE+" SET fetch_time=fetch_time+1"));
                db.execSQL("UPDATE "+TABLE+" SET state='FAILED',output_hash=?,closed_at=5 WHERE candidate='a'",new Object[]{sha("a")});
                assertEquals(0,RollingFixtureR24.release(db));
                db.execSQL("UPDATE "+TABLE+" SET state='FAILED',output_hash=?,closed_at=6 WHERE candidate='b'",new Object[]{sha("b")});
                assertEquals(1,RollingFixtureR24.release(db));
                assertNull(DrawDependencyInputCP12.verifiedDrawR24(db,issue(0)));
            });
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
