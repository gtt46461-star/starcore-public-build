package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.DatabaseCoordinator.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TrainingReceiptReaderR24AndroidTest {
    static final String OP="CP12_TRAIN_FEATURE_PAGE";
    static final CommitIdentityR31 ID=new CommitIdentityR31("key","digest","t","e",7,"i",22,"v");
    static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r31_commit_receipt(commit_key TEXT PRIMARY KEY,payload_hash TEXT,operation TEXT,"
                +"task_id TEXT,owner_epoch TEXT,fence INTEGER,input_snapshot TEXT,chunk_seq INTEGER,operator_version TEXT)");
    }
    static void insert(SQLiteDatabase db){
        db.execSQL("INSERT INTO r31_commit_receipt VALUES('key','digest',?,'t','e',7,'i',22,'v')",new Object[]{OP});
    }
    @Test public void newSnapshotsSeeOnlyDurableWritesAndRevalidateIdentity()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        File f=File.createTempFile("dev-ack",".db",ctx.getCacheDir());
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);
                TrainingReceiptReaderR24 r=new TrainingReceiptReaderR24()){
            assertTrue(db.enableWriteAheadLogging());schema(db);
            assertEquals(CommitOutcome.ROLLED_BACK,r.read(f,OP,ID));
            db.beginTransactionNonExclusive();
            try{insert(db);assertEquals(CommitOutcome.ROLLED_BACK,r.read(f,OP,ID));}
            finally{db.endTransaction();}
            assertEquals(CommitOutcome.ROLLED_BACK,r.read(f,OP,ID));
            db.beginTransactionNonExclusive();
            try{insert(db);db.setTransactionSuccessful();}finally{db.endTransaction();}
            assertEquals(CommitOutcome.COMMITTED,r.read(f,OP,ID));
            db.execSQL("UPDATE r31_commit_receipt SET fence=8");
            try{r.read(f,OP,ID);fail("stale fence");}
            catch(IllegalStateException expected){assertEquals("R31_INTEGRITY_CONFLICT_COMMIT_PAYLOAD",expected.getMessage());}
            db.execSQL("DELETE FROM r31_commit_receipt");
            assertEquals(CommitOutcome.ROLLED_BACK,r.read(f,OP,ID));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void replacedFileIsNeverReadThroughPriorConnection()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        File f=File.createTempFile("dev-file",".db",ctx.getCacheDir());
        File parked=new File(f.getPath()+".old");
        try(TrainingReceiptReaderR24 r=new TrainingReceiptReaderR24()){
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                db.disableWriteAheadLogging();schema(db);insert(db);
            }
            assertEquals(CommitOutcome.COMMITTED,r.read(f,OP,ID));
            assertTrue(f.renameTo(parked));
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){schema(db);}
            assertEquals(CommitOutcome.ROLLED_BACK,r.read(f,OP,ID));
            r.close();assertTrue(SQLiteDatabase.deleteDatabase(f));
            assertEquals(CommitOutcome.UNKNOWN,r.read(f,OP,ID));
        }finally{SQLiteDatabase.deleteDatabase(f);SQLiteDatabase.deleteDatabase(parked);}
    }
}
