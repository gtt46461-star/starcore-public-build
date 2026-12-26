package com.ethk3.novaonepro;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.lang.reflect.Method;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.DeferredEvidenceSnapshotR36.*;

public final class CanonicalReplay35Test {
    static final String JOB=DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB;
    static final String CANON=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    static final String HASH=V51ChecksumEngine.sha256("fixture");
    static final DatabaseCoordinator.TransactionContext OWNER=new DatabaseCoordinator.TransactionContext("R36_CANONICAL",TARGET,HASH);
    static void schema(SQLiteDatabase db){tx(db,()->{DbHelper.ensureR35Schema(db);DbHelper.ensureR36Schema(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+DbHelper.TABLE_OOS_ACTION_LOG+"(target_issue TEXT PRIMARY KEY)");
        db.execSQL("CREATE TABLE IF NOT EXISTS app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
        DbHelper.ensureR811CriticalSchema(db);});}
    static CanonicalObservationWriterR36.CanonicalRecord record(String action,int third){
        return new CanonicalObservationWriterR36.CanonicalRecord(BASE,TARGET,3,1,2,third,.31,.52,
                "HOLD",action,"NO","bundle","contract","auth",HASH,"attempt",HASH,HASH,HASH,
                P+3500,P+500,P+3620,P+60000);
    }
    @Test public void digestColumnsDoNotSubstituteForThePersistedDecision(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            tx(db,()->{
                db.execSQL("INSERT INTO "+CANON+"(target_issue,game_code,base_issue,position,n1,n2,n3,selected_hit_p,"
                        +"predictability,lane,decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,"
                        +"record_hash,created_at,analysis_attempt_id,history_hash,snapshot_hash,action_space_hash,request_at,commit_at,deadline_at)"
                        +" VALUES(?,'Binance1-PK10',?,3,1,2,3,.31,.52,'HOLD','HOLD','NO','bundle','contract','auth',?,?,'attempt',?,?,?,?,?,?)",
                        new Object[]{TARGET,BASE,HASH,P+3500,HASH,HASH,HASH,P+500,P+3620,P+60000});
                assertTrue(CanonicalObservationWriterR36.insertWithinTransaction(db,OWNER,record("HOLD",3)).replay);
                int wrong=0;
                for(var altered:new CanonicalObservationWriterR36.CanonicalRecord[]{record("SHADOW",3),record("HOLD",4)}){
                    try{if(CanonicalObservationWriterR36.insertWithinTransaction(db,OWNER,altered).replay)wrong++;}
                    catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("CONFLICT"));}
                }
                System.out.println("SYNTHETIC identical digest different decisions accepted="+wrong);
                assertEquals(0,wrong);
            });
            assertEquals("HOLD",text(db,"SELECT decision_action FROM "+CANON));
        }
    }
    static void enqueue(SQLiteDatabase db,Header h,byte[] body,String digest){
        try{
            Method m=V51Repository.class.getDeclaredMethod("insertDeferredJobR36",SQLiteDatabase.class,Header.class,
                    byte[].class,String.class,long.class);m.setAccessible(true);
            SurfaceReplay35Test.invoke(m,db,h,body,digest,P+3620);
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    @Test public void retryCannotResetAWorkerOrReplaceAnOriginalEvenInCompletedState()throws Exception{
        var s=SurfaceReplay35Test.original(false);
        byte[] bytes=encode(s);String digest=sha256(bytes);
        File file=File.createTempFile("same35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                schema(db);
                db.beginTransaction();
                try{enqueue(db,s.header(),bytes,digest);}finally{db.endTransaction();}
                assertEquals("0",text(db,"SELECT count(*) FROM "+JOB));
                tx(db,()->enqueue(db,s.header(),bytes,digest));
                db.execSQL("UPDATE "+JOB+" SET lease_owner='other',lease_until=100000,status='RUNNING',core_next_ordinal=76");
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                tx(db,()->enqueue(db,s.header(),bytes,digest));
                assertEquals("other",text(db,"SELECT lease_owner FROM "+JOB));
                assertEquals("76",text(db,"SELECT core_next_ordinal FROM "+JOB));
                byte[] altered=bytes.clone();altered[altered.length-13]^=1;
                db.execSQL("UPDATE "+JOB+" SET status='COMPLETED',snapshot_blob=?",new Object[]{altered});
                assertThrows(IllegalStateException.class,()->tx(db,()->enqueue(db,s.header(),bytes,digest)));
                assertEquals("1",text(db,"SELECT count(*) FROM "+JOB));
                assertThrows(IllegalStateException.class,()->tx(db,()->enqueue(db,s.header(),altered,sha256(altered))));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void twoConnectionsResumeTheIdenticalSnapshotAndRefuseCompetingAction()throws Exception{
        File file=File.createTempFile("deferred-race35",".db");
        ExecutorService pool=Executors.newFixedThreadPool(2);
        var s=SurfaceReplay35Test.original(false);var h=s.header();
        byte[] original=encode(s);String digest=sha256(original);
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){schema(db);}
            CountDownLatch ready=new CountDownLatch(2);
            Callable<String> job=()->{
                try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    ready.countDown();assertTrue(ready.await(15,TimeUnit.SECONDS));
                    tx(db,()->enqueue(db,h,original,digest));
                    return text(db,"SELECT snapshot_hash FROM "+JOB);
                }
            };
            var a=pool.submit(job);var b=pool.submit(job);
            assertEquals(digest,a.get(30,TimeUnit.SECONDS));assertEquals(digest,b.get(30,TimeUnit.SECONDS));
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("1",text(db,"SELECT count(*) FROM "+JOB));
                var opposite=SurfaceReplay35Test.original(true);
                byte[] changed=encode(opposite);
                assertNotEquals(digest,sha256(changed));
                assertThrows(IllegalStateException.class,()->tx(db,()->enqueue(db,opposite.header(),changed,sha256(changed))));
                assertEquals(digest,text(db,"SELECT snapshot_hash FROM "+JOB));
                assertEquals("0",text(db,"SELECT count(*) FROM "+CANON));
                System.out.println("SYNTHETIC two contenders exact=1 conflicting=0 originals=1 hash="+digest);
            }
        }finally{pool.shutdownNow();SQLiteDatabase.deleteDatabase(file);}
    }
}
