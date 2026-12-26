package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

/** A real rollback-journal reader holds up COMMIT after the transaction callback. */
public final class CommitElapsed35Test {
    @Test public void endTransactionCountsEvenWhenCallbackHasAlreadyFinished() throws Exception {
        File f=File.createTempFile("ack35",".db");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);
            SQLiteDatabase other=SQLiteDatabase.openOrCreateDatabase(f,null)){
            db.execSQL("CREATE TABLE b03_transaction_audit(idempotency_key TEXT PRIMARY KEY,operation,game_code,target_issue,transaction_hash,status,error_detail,created_at)");
            db.execSQL("CREATE TABLE fixture35(k TEXT PRIMARY KEY)");
            other.execSQL("BEGIN");
            try(var c=other.rawQuery("SELECT count(*) FROM fixture35",null)){assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0));}
            CountDownLatch done=new CountDownLatch(1);
            var reader=new Thread(()->{
                try{if(!done.await(3,TimeUnit.SECONDS))throw new AssertionError("no body");Thread.sleep(230);}
                catch(InterruptedException e){throw new AssertionError(e);}
                finally{other.execSQL("COMMIT");}
            });
            var run=DatabaseCoordinator.class.getDeclaredMethod("runExistingR36Transaction",SQLiteDatabase.class,
                    DatabaseCoordinator.TransactionContext.class,DatabaseCoordinator.TransactionCallable.class,Object.class);
            run.setAccessible(true);
            String issue="202612260013",key=V51ChecksumEngine.sha256("fixture35");
            DatabaseCoordinator.TransactionContext tx=new DatabaseCoordinator.TransactionContext("R36_CANONICAL",issue,key);
            DatabaseCoordinator.TransactionCallable<Boolean> body=(writer,transaction)->{
                writer.execSQL("INSERT INTO fixture35 VALUES(?)",new Object[]{issue});done.countDown();return true;};
            reader.start();
            long start=System.nanoTime();
            var out=(DatabaseCoordinator.TransactionResult<?>)run.invoke(null,db,tx,body,null);
            long wall=(System.nanoTime()-start)/1000000L;
            reader.join();
            assertTrue(out.code,out.success);
            try(var c=other.rawQuery("SELECT k FROM fixture35",null)){assertTrue(c.moveToFirst());assertEquals(issue,c.getString(0));}
            System.out.println("SYNTHETIC R36 actualMs="+wall+" txElapsedMs="+out.elapsedMs);
            assertTrue(wall>=220);
            assertTrue("omitted endTransaction",out.elapsedMs>=220);
            var replay=(DatabaseCoordinator.TransactionResult<?>)run.invoke(null,db,tx,body,null);
            assertTrue(replay.success&&replay.replay);
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
