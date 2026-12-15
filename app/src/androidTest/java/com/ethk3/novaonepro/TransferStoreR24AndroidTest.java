package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.Random;
import org.junit.Test;
import org.junit.runner.RunWith;
import com.ethk3.novaonepro.r952.RuleStreamR24;
import com.ethk3.novaonepro.r952.TransferProposalR24;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.TransferStoreR24.*;
import static com.ethk3.novaonepro.PermutationTransferR24.*;

@RunWith(AndroidJUnit4.class)
public final class TransferStoreR24AndroidTest {
    static final String BASE="202610110321",TARGET="202610110322";
    static final long CLOCK=1730000000000L;
    static final long ORDINAL=TargetIssueResolver.sequenceOrdinalSU1(BASE);
    static SQLiteDatabase open(File f){return SQLiteDatabase.openOrCreateDatabase(f,null);}
    static void tx(SQLiteDatabase db,Runnable body){
        db.beginTransaction();
        try{body.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static int[][] permutations(int seed){
        int[][] rows=new int[WINDOW][10];Random r=new Random(seed);
        for(int[] row:rows)for(int i=0;i<10;i++){
            int j=r.nextInt(i+1);row[i]=row[j];row[j]=i+1;
        }
        return rows;
    }
    static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER)");
        db.execSQL("INSERT INTO draws VALUES(?,?,0)",new Object[]{BASE,CLOCK});
        db.execSQL("CREATE TABLE r31_source_event(event_seq INTEGER PRIMARY KEY,source_name TEXT,"+
                "operation TEXT,new_ordinal INTEGER)");
        ensure(db);RuleStreamR24.install(db);
    }
    static long n(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    // Synthetic disjoint selector probe. Explicitly not an owner journey.
    static String inject(SQLiteDatabase db){
        String pre=identity(fresh());
        for(int i=0;i<256;i++){
            double[][] x=features(permutations(i),2,new int[]{1,6,9},.35,1);
            var model=fresh().fit(x,4);
            double[][] y=features(permutations(i+1),2,new int[]{1,6,9},.35,1);
            String advice=model.preferred(y),key=identity(model);
            if(advice.isEmpty()||advice.equals("CONTRAST"))continue;
            String source=hash("DATA",encode(x)),input=hash("DATA",encode(y));
            db.execSQL("INSERT INTO "+IN+" VALUES(1,?,'t','f',?)",new Object[]{BASE,CLOCK});
            String seal=hash("STEP",1,BASE,0,"t","f","SU1",2,source,4,pre,key,CLOCK+1,"");
            db.execSQL("INSERT INTO "+STEP+" VALUES(1,?,0,'t','f','SU1',2,?,4,?,?,?,'',?)",
                    new Object[]{BASE,source,pre,key,CLOCK+1,seal});
            db.execSQL("UPDATE "+TIP+" SET step=1,model=?,parameters=?,through_ordinal=?",
                    new Object[]{key,model.bytes(),ORDINAL});
            var b=ByteBuffer.allocate(80);
            for(double value:model.probabilities(y))b.putDouble(value);
            String digest=hash("USE",1,BASE,TARGET,CLOCK+2,CLOCK+60000,input,key,b.array(),advice);
            db.execSQL("INSERT INTO "+READ+" VALUES(1,?,?,?,?,?,?,?, ?,?)",
                    new Object[]{BASE,TARGET,CLOCK+2,CLOCK+60000,input,key,b.array(),advice,digest});
            return key;
        }
        throw new AssertionError("No alternative proposed by the controlled probe");
    }

    @Test public void oneAttemptAcrossRollbackAndReopenActuallyChangesTheMechanism()throws Exception{
        android.content.Context app=ApplicationProvider.getApplicationContext();
        File file=File.createTempFile("transfer24-",".db",app.getCacheDir());
        try{
            String choice;
            try(SQLiteDatabase db=open(file)){
                tx(db,()->{schema(db);inject(db);});
                assertNotNull(TransferBranchR24.preferred(db,CLOCK+3));
                assertNull(TransferBranchR24.preferred(db,CLOCK+1));
                assertNotNull(TransferBranchR24.preferred(db,CLOCK+55000));
                assertNull(TransferBranchR24.preferred(db,CLOCK+55001));
                choice=TransferProposalR24.probe(db,CLOCK+3,true);
                assertEquals(0,n(db,USE));assertEquals(0,n(db,"r24_rule_candidate"));
            }
            try(SQLiteDatabase db=open(file)){
                assertEquals(choice,TransferProposalR24.probe(db,CLOCK+5,false));
                assertNull(TransferBranchR24.preferred(db,CLOCK+6));
                assertEquals(1,n(db,USE));assertEquals(1,n(db,"r24_rule_candidate"));
                assertEquals(1,new Head(db).weights.count);
                try(Cursor c=db.rawQuery("SELECT baseline,mechanism,program,outcome FROM "+USE,null)){
                    assertTrue(c.moveToFirst());assertNotEquals(c.getString(0),c.getString(1));
                    assertEquals(choice,c.getString(2));assertEquals("OPERATOR_READY",c.getString(3));
                    System.out.println("R24_TRANSFER_PROPOSAL "+c.getString(0)+" -> "+c.getString(1)+" program="+choice);
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void replacementOrCorrectionStopsAProposalAndInvalidatesItsWeights(){
        for(String op:new String[]{"UPDATE","INSERT"})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            tx(db,()->{schema(db);inject(db);});
            var read=new Head(db);var hint=TransferBranchR24.preferred(db,CLOCK+4);
            assertNotNull(hint);assertEquals(1,read.weights.count);
            tx(db,()->db.execSQL("INSERT INTO r31_source_event VALUES(1,'draws',?,?)",new Object[]{op,ORDINAL}));
            assertFalse(current(db,read));assertFalse(hint.current(db,CLOCK+6));
            assertEquals(0,new Head(db).weights.count);assertEquals(1,n(db,STEP));assertEquals(0,n(db,USE));
        }
    }
    @Test public void forwardAppendPreservesTheWeightsWhileAnUnmatchedCheckpointFailsClosed(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            tx(db,()->{schema(db);inject(db);});
            var read=new Head(db);
            tx(db,()->db.execSQL("INSERT INTO r31_source_event VALUES(1,'draws','INSERT',?)",new Object[]{ORDINAL+1}));
            assertFalse(current(db,read));assertEquals(read.key,new Head(db).key);
            var id=new Head(db);
            var wrong=fresh().fit(features(permutations(90),4,new int[]{1,3,10},.37,3),9);
            tx(db,()->db.execSQL("UPDATE "+TIP+" SET parameters=?",new Object[]{wrong.bytes()}));
            assertFalse(current(db,id));assertNull(TransferBranchR24.preferred(db,CLOCK+10));
            try{new Head(db);fail("swapped weights");}catch(IllegalArgumentException expected){
                assertTrue(expected.getMessage().contains("STATE_HASH"));
            }
            tx(db,()->db.execSQL("UPDATE "+TIP+" SET model=?",new Object[]{identity(wrong)}));
            try{new Head(db);fail("swapped model");}catch(IllegalArgumentException expected){
                assertTrue(expected.getMessage().contains("HEAD_LINK"));
            }
        }
    }
}
