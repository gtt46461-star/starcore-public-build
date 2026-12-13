package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.strategyv2.FamilyReviewR24.*;

/** Boundary and crash recovery assertions. No qualification evidence. */
@RunWith(AndroidJUnit4.class)
public final class FamilyReviewR24AndroidTest {
    private static final String ABI="SYNTHETIC_NUMERIC_ABI";
    static final String C="fixture",S=PolicyIdentityR26.sha256("snapshot");
    static String scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    static void tx(SQLiteDatabase db,Runnable fn){
        db.beginTransaction();try{fn.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static class Case {
        final ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();
        final FoundryCampaignR26.Snapshot s=new FoundryCampaignR26.Snapshot();
        final ModelGenomeSU2 g;
        final byte[] prior;
        final int n=20;
        Case(String family)throws Exception{
            long ordinal=TargetIssueResolver.sequenceOrdinalSU1("202608201439");
            s.ordinal=new long[n+2];s.issues=new long[n+2];s.draws=new int[n+2][10];
            for(int i=0;i<n+2;i++){
                s.ordinal[i]=ordinal+i;s.issues[i]=Long.parseLong(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal+i));
                for(int p=0;p<10;p++)s.draws[i][p]=(i+p)%10+1;
            }
            g=FamilyRegistryR26.genome(family).bindBirth(S,ordinal+n+1);
            hub.model(g.members.get(0));
            for(int i=0;i<n;i++){hub.predict();hub.update(s.draws[i]);}
            prior=FamilyContrastR24.bytes(hub.models.values().iterator().next());
            hub.predict();
        }
        Sample freeze()throws Exception{return capture(g,hub,s,n,n,prior);}
        void offerOn(SQLiteDatabase db,Sample a,String checkpoint){offer(db,a,C,S,g.key(),ABI,checkpoint,s.draws[n],1000);}
        void receipt(SQLiteDatabase db,String checkpoint,int through){
            db.execSQL("INSERT INTO r26_checkpoint_receipt VALUES(?,?,?,?,'EXPOSED_HISTORY')",
                    new Object[]{checkpoint,C,g.key(),through});
        }
    }
    static File file()throws IOException{
        android.content.Context context=ApplicationProvider.getApplicationContext();
        return File.createTempFile("r24-control-",".db",context.getCacheDir());
    }
    static void init(SQLiteDatabase db){
        install(db);
        db.execSQL("CREATE TABLE r26_checkpoint_receipt(checkpoint_hash TEXT PRIMARY KEY,snapshot_hash TEXT NOT NULL,"
                +"policy_hash TEXT NOT NULL,through_sample INTEGER NOT NULL,scope TEXT NOT NULL)");
    }
    @Test public void consumedOnlyWithCoveringCheckpointAndMatchesAfterRestart()throws Exception{
        File f=file();
        try{
            Case x=new Case("F04");Sample a=x.freeze();
            assertNotNull(a.state);assertEquals("WITHOUT_SHORT_LAYER",a.arm);
            assertNull(capture(x.g,x.hub,x.s,x.n+1,x.n,x.prior));
            assertNull(capture(x.g,x.hub,x.s,x.n,x.n+1,x.prior));
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                init(db);
                assertThrows(IllegalArgumentException.class,()->tx(db,()->x.offerOn(db,a,"MISSING")));
                x.receipt(db,"BEFORE",x.n);
                assertThrows(IllegalArgumentException.class,()->tx(db,()->x.offerOn(db,a,"BEFORE")));
                db.beginTransaction();
                try{x.receipt(db,"A",x.n+1);x.offerOn(db,a,"A");assertNotNull(next(db));}finally{db.endTransaction();}
                assertNull(next(db));
                tx(db,()->{x.receipt(db,"A",x.n+1);x.offerOn(db,a,"A");});
                assertThrows(RuntimeException.class,()->tx(db,()->x.offerOn(db,a,"A")));
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+TABLE+" SET truth='0987654321'"));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                install(db);Job j=next(db);
                long required=memoryBytes(j.family,j.raw.length);
                assertNull(pick(db,required-1));assertEquals(j.id,pick(db,required).id);
                assertThrows(IllegalArgumentException.class,()->j.evaluate(ABI+"2"));
                byte original=j.raw[0];j.raw[0]^=1;
                assertThrows(IllegalArgumentException.class,()->j.evaluate(ABI));j.raw[0]=original;
                Measured m=j.evaluate(ABI);
                db.beginTransaction();
                try{assertTrue(complete(db,j,m,"",1200));}finally{db.endTransaction();}
                assertEquals("0",scalar(db,"SELECT count(*) FROM "+RESULT));
                Job again=next(db);Measured retry=again.evaluate(ABI);
                Measured switched=new Measured("another job",m.pair,m.pair.control,decode(j.truth));
                assertThrows(IllegalArgumentException.class,()->tx(db,()->complete(db,again,switched,"",1220)));
                assertEquals(m.payload,retry.payload);
                tx(db,()->assertTrue(complete(db,again,retry,"",1250)));
                tx(db,()->assertFalse(complete(db,j,m,"",1300)));
                assertNull(next(db));
                assertEquals("1",scalar(db,"SELECT count(*) FROM "+TABLE+" t JOIN "+RESULT+
                        " USING(id) WHERE status='MEASURED' AND raw_state IS NULL"));
                assertEquals(PolicyIdentityR26.sha256(j.id+'|'+m.payload),scalar(db,"SELECT proof FROM "+RESULT));
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+RESULT+" SET full_hit=1"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void servicePressurePrecedesRefusalAndBacklogReopensWithoutExtraCapacity()throws Exception{
        File f=file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            init(db);Case x=new Case("F04");Sample a=x.freeze();
            assertTrue(a.state.length<MAX_PAYLOAD/INFLIGHT);
            for(int i=0;i<=INFLIGHT;i++){
                FamilyReviewR24.Queue q=new FamilyReviewR24.Queue(db);
                assertEquals(i,q.count);assertEquals((long)i*a.state.length,q.bytes);
                assertEquals(i>=INFLIGHT/4,q.serviceFirst());
                assertEquals(i<INFLIGHT,q.fits(a.state.length));
                assertFalse(q.fits((int)(MAX_PAYLOAD-q.bytes)+1));
                String key="C"+i;
                tx(db,()->{
                    db.execSQL("INSERT INTO r26_checkpoint_receipt VALUES(?,?,?,?,'EXPOSED_HISTORY')",
                            new Object[]{key,key,x.g.key(),x.n+1});
                    offer(db,a,key,S,x.g.key(),ABI,key,x.s.draws[x.n],1000);
                });
            }
            assertEquals("1",scalar(db,"SELECT count(*) FROM "+TABLE+" WHERE status='WAIT_RESOURCE'"
                    +" AND raw_state IS NULL AND why='CAPTURE_QUEUE_FULL_REPLAY_REQUIRED'"));
            for(int i=0;i<INFLIGHT;i++){
                Job j=next(db);Measured measured=j.evaluate(ABI);
                tx(db,()->assertTrue(complete(db,j,measured,"",1150)));
            }
            assertNull(next(db));assertFalse(new FamilyReviewR24.Queue(db).serviceFirst());
            assertEquals(""+INFLIGHT,scalar(db,"SELECT count(*) FROM "+RESULT));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void laterOutcomesCannotChangePlanAndGapCannotMasqueradeAsConsecutive()throws Exception{
        File f=file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            init(db);Case x=new Case("F20");Sample a=x.freeze();
            int[] label=x.s.draws[x.n].clone();
            Arrays.fill(x.s.draws[x.n],0);Arrays.fill(x.s.draws[x.n+1],0);
            Sample b=x.freeze();
            assertEquals(a.inputHash,b.inputHash);assertEquals(a.baseline,b.baseline);
            assertEquals(a.modelHash,b.modelHash);assertEquals(a.arm,b.arm);
            x.s.draws[x.n]=label;x.s.ordinal[x.n-1]--;
            Sample gap=x.freeze();
            assertEquals("GAP_BEFORE_TARGET",gap.reason);assertNull(gap.state);
            tx(db,()->{x.receipt(db,"gap",x.n+1);x.offerOn(db,gap,"gap");});
            assertNull(next(db));
            assertEquals("UNAVAILABLE",scalar(db,"SELECT status FROM "+TABLE));
            assertEquals("0",scalar(db,"SELECT count(*) FROM "+RESULT));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
