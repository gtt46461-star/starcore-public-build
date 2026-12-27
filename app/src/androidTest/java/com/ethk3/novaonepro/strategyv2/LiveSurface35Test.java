package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomBoard35Test.*;
import static com.ethk3.novaonepro.strategyv2.AtomStep35Test.transaction;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.count;
import static com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30.*;

public final class LiveSurface35Test {
    private static ModelSurfaceStoreR30.Prepared prepared(FrozenModelRef ref){
        var p=new ModelSurfaceStoreR30.Prepared();
        p.models.put(ref.modelHash,ref);
        for(int k=1;k<=10;k++)p.rows.put(key(30,k),predict(input(k),ref));
        return p;
    }
    private static ResearchWriteQueueR27.Batch original(FrozenModelRef ref){
        var b=new ResearchWriteQueueR27.Batch();
        prepared(ref).preserve(b,30,ORDINAL);
        b.add("INSERT OR IGNORE INTO consumer VALUES(?)",ref.modelHash);
        return b;
    }
    @Test public void oneIgnoredPositionRollsBackConsumerAcrossColdRecovery()throws Exception{
        for(int k:new int[]{1,9,10}){
            File f=File.createTempFile("surface35",".sqlite");
            var ref=model();
            try{
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    schema(db,ref);
                    db.execSQL("CREATE TABLE consumer(id TEXT PRIMARY KEY)");
                    db.execSQL("CREATE TRIGGER omit BEFORE INSERT ON r30_model_surface WHEN NEW.position="+k+
                            " BEGIN SELECT RAISE(IGNORE); END");
                    assertFalse("ignored position "+k+" committed",transaction(db,original(ref)));
                }
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    assertEquals("0",count(db,"r30_model_surface"));
                    assertEquals("0",count(db,"consumer"));
                    db.execSQL("DROP TRIGGER omit");
                    assertTrue(transaction(db,original(ref)));
                }
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    assertTrue(transaction(db,original(ref)));
                    assertEquals("10",count(db,"r30_model_surface"));
                    assertEquals("1",count(db,"consumer"));
                    var consumer=new AtomBoardR35(db,ref,ORDINAL,HISTORY);
                    for(int pos=1;pos<=10;pos++)consumer.predict(input(pos));
                    assertEquals(0,consumer.check(db));
                    db.execSQL("UPDATE r30_model_surface SET probabilities=zeroblob(80) WHERE position="+k);
                    assertFalse(transaction(db,original(ref)));
                    assertEquals(-1,consumer.check(db));
                }
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
    @Test public void missingPredictionCannotBeWrittenAsASmallerModel(){
        var p=prepared(model());
        p.rows.remove(key(30,9));
        var b=new ResearchWriteQueueR27.Batch();
        assertThrows(Blocked.class,()->p.preserve(b,30,ORDINAL));
        assertTrue(b.ops.isEmpty());
    }
}
