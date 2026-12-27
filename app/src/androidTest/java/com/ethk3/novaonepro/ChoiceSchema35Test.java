package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU1;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

/** A genuine nonempty SU1 roster on the candidate read path. */
public final class ChoiceSchema35Test {
    private static void migrate(SQLiteDatabase db){
        db.setForeignKeyConstraintsEnabled(true);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,open_time INTEGER,"
                +"n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
        db.execSQL("CREATE VIEW "+DrawDependencyInputCP12.SOURCE+" AS SELECT * FROM draws");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+
                "(target_issue TEXT PRIMARY KEY,status TEXT,settlement_hash TEXT,completed_at INTEGER)");
        db.execSQL("INSERT INTO draws(issue,dirty) VALUES('202612250527',0)");
        int n=0;
        // Each original migration step already owns its own writer.
        while(!StrategySchemaSU1.advance(db))assertTrue(++n<1000);
        assertTrue(StrategySchemaSU1.ready(db));
    }
    static void replace(SQLiteDatabase db,String value){
        db.execSQL("DROP TRIGGER su1_mainline_head_no_update");
        db.execSQL("CREATE TRIGGER su1_mainline_head_no_update BEFORE UPDATE ON su1_mainline_head_event\n"+
                "BEGIN   SELECT RAISE(ABORT,'"+value+"'); END");
    }
    @Test public void quotedTriggerContentCannotHideBehindWhitespace()throws Exception{
        File f=File.createTempFile("schema35q",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                migrate(db);
                replace(db,"SU1_ IMMUTABLE");
                assertFalse("changed quoted SQL became ready",StrategySchemaSU1.ready(db));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertFalse(StrategySchemaSU1.ready(db));
                replace(db,"SU1_IMMUTABLE");
                assertTrue(StrategySchemaSU1.ready(db));
                try(var c=db.rawQuery("SELECT count(*) FROM draws",null)){
                    assertTrue(c.moveToFirst());assertEquals(1,c.getInt(0));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void unrelatedMigrationsNeverBypassTheRoster(){
        try(var db=SQLiteDatabase.create(null)){
            migrate(db);
            long[] values=new long[8];
            for(int i=0;i<values.length;i++){
                db.execSQL("CREATE TABLE unrelated_"+i+"(id INTEGER)");
                long start=System.nanoTime();
                assertTrue(StrategySchemaSU1.ready(db));
                values[i]=System.nanoTime()-start;
            }
            System.out.println("R35_SCHEMA_REOPEN_NS "+java.util.Arrays.toString(values));
            db.execSQL("DROP INDEX su1_snapshot_issue");
            assertFalse(StrategySchemaSU1.ready(db));
        }
    }
}
