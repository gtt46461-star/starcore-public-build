package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.LeaseClockR24;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class RenewalR24AndroidTest {
    static final String TASK=ResearchTaskQueueR967.TABLE,KIND="TRAIN_CANDIDATE";
    static void setup(SQLiteDatabase db){
        tx(db,()->{
            ResearchTaskQueueR967.schema(db);TrainingRecoveryR343.schema(db);
            db.execSQL("CREATE TABLE r952_research_outbox(delivery_hash TEXT PRIMARY KEY,target_issue,candidate_id,"
                    +"settlement_hash,label_hash,model_input_hash,event_type,state,attempt_count,lease_until,last_error,"
                    +"created_at,updated_at,lease_owner TEXT NOT NULL DEFAULT '')");
            db.execSQL("CREATE TABLE r952_recovery_journal(delivery_hash,attempt,state,error_code,event_hash PRIMARY KEY,created_at)");
        });
    }
    static String create(SQLiteDatabase db){
        return ResearchTaskQueueR967.enqueue(db,KIND,"learner",issue(0),"S",sha("in"),"A");
    }
    static Lease acquire(SQLiteDatabase db){
        return ResearchTaskQueueR967.claim(db,KIND,System.currentTimeMillis());
    }
    @Test public void foreignOwnerClockJumpAndRecoveryGeneration()throws Exception{
        File file=file();
        try(SQLiteDatabase one=open(file);SQLiteDatabase two=open(file)){
            setup(one);Lease[] first={null};
            tx(one,()->{create(one);first[0]=acquire(one);assertNotNull(first[0]);});
            tx(two,()->{
                LeaseClockR24.recover(two,false,"foreign",Long.MAX_VALUE/2,45000L);
                assertEquals("RUNNING",value(two,"SELECT status FROM "+TASK));
                assertNull(acquire(two));
                assertEquals("1",value(two,"SELECT generation FROM "+TASK));
            });
            tx(one,()->assertTrue(ResearchTaskQueueR967.owns(one,first[0])));
            tx(two,()->{
                // Move the test deadline in the isolated clock row, no device clock change.
                two.execSQL("UPDATE r24_lease_clock SET mono_until=1");
                LeaseClockR24.recover(two,false,"foreign",1,45000L);
                assertEquals("YIELDED",value(two,"SELECT status FROM "+TASK));
                Lease second=acquire(two);assertNotNull(second);assertEquals(first[0].generation+1,second.generation);
                assertFalse(ResearchTaskQueueR967.owns(two,first[0]));
                assertFalse(ResearchTaskQueueR967.yield(two,first[0],"stale","obsolete",0));
                assertFalse(ResearchTaskQueueR967.deferRolledBack(two,first[0],"obsolete",20));
                assertThrows(IllegalStateException.class,()->ResearchTaskQueueR967.complete(two,first[0],sha("stale")));
                assertTrue(ResearchTaskQueueR967.owns(two,second));
                ResearchTaskQueueR967.complete(two,second,sha("fresh"));
            });
            assertEquals(sha("fresh"),value(one,"SELECT result_hash FROM "+TASK));
            assertEquals("0",value(one,"SELECT count(*) FROM r24_lease_clock"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void durableOutboxUsesTheSameClockFence(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db);
            tx(db,()->{
                String d=ResearchOutboxR952.enqueue(db,issue(1),"learner",sha("settled"),sha("label"),sha("in"));
                ResearchOutboxR952.Event first=ResearchOutboxR952.claim(db,System.currentTimeMillis());
                assertEquals(d,first.deliveryHash);
                LeaseClockR24.recover(db,true,"other",Long.MAX_VALUE/2,45000L);
                assertTrue(ResearchOutboxR952.owns(db,first));assertNull(ResearchOutboxR952.claim(db,1));
                db.execSQL("UPDATE r24_lease_clock SET mono_until=1");
                LeaseClockR24.recover(db,true,"other",1,45000L);
                ResearchOutboxR952.Event fresh=ResearchOutboxR952.claim(db,System.currentTimeMillis());
                assertNotNull(fresh);assertEquals(2,fresh.attempt);
                assertFalse(ResearchOutboxR952.release(db,first,"STALE",0));
                assertFalse(ResearchOutboxR952.owns(db,first));
                assertTrue(ResearchOutboxR952.release(db,fresh,"BUSY",1));
                assertEquals("0",value(db,"SELECT count(*) FROM r24_lease_clock"));
            });
        }
    }
    @Test public void rollbackAndSameNaturalKeyInDifferentDatabasesAreIsolated(){
        try(SQLiteDatabase a=SQLiteDatabase.create(null);SQLiteDatabase b=SQLiteDatabase.create(null)){
            setup(a);setup(b);Lease[] current={null};Lease[] stale={null};
            tx(a,()->{create(a);current[0]=acquire(a);});
            tx(b,()->assertEquals(current[0].id,create(b)));
            b.beginTransaction();
            try{stale[0]=acquire(b);assertNotNull(stale[0]);}finally{b.endTransaction();}
            tx(b,()->{
                assertFalse(ResearchTaskQueueR967.owns(b,current[0]));
                Lease next=acquire(b);assertNotNull(next);
                assertFalse(ResearchTaskQueueR967.owns(b,stale[0]));
                assertFalse(ResearchTaskQueueR967.yield(b,stale[0],"","STALE",0));
                ResearchTaskQueueR967.complete(b,next,sha("b"));
            });
            tx(a,()->{assertTrue(ResearchTaskQueueR967.owns(a,current[0]));
                ResearchTaskQueueR967.complete(a,current[0],sha("a"));});
            assertEquals(sha("a"),value(a,"SELECT result_hash FROM "+TASK));
            assertEquals(sha("b"),value(b,"SELECT result_hash FROM "+TASK));
        }
    }
}
