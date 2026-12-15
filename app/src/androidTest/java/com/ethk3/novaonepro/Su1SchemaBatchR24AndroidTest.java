package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU1;
import org.junit.Test;
import static org.junit.Assert.*;

public class Su1SchemaBatchR24AndroidTest {
    private static SQLiteDatabase database(){
        SQLiteDatabase db=SQLiteDatabase.create(null);
        db.setForeignKeyConstraintsEnabled(true);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,open_time INTEGER,"
                +"n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
        db.execSQL("CREATE VIEW "+DrawDependencyInputCP12.SOURCE+" AS SELECT * FROM draws");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R36_SETTLEMENT_TASK+
                "(target_issue TEXT PRIMARY KEY,status TEXT,settlement_hash TEXT,completed_at INTEGER)");
        return db;
    }
    private static void ready(SQLiteDatabase db){
        int steps=0;
        while(!StrategySchemaSU1.ready(db)){
            assertTrue("MIGRATION_BOUNDS",steps++<1000);
            StrategySchemaSU1.advance(db);
        }
    }
    private static int version(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("PRAGMA schema_version",null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }

    @Test public void rollbackCannotAuthenticateAReusedSchemaVersion(){
        try(SQLiteDatabase db=database()){
            ready(db);
            int transientVersion;
            db.beginTransaction();
            try{
                db.execSQL("CREATE TABLE unrelated_rollback(id INTEGER)");
                assertTrue(StrategySchemaSU1.ready(db));
                transientVersion=version(db);
            }finally{db.endTransaction();}
            assertEquals(transientVersion-1,version(db));
            db.execSQL("DROP TRIGGER su1_live_shadow_settle");
            assertEquals(transientVersion,version(db));
            assertFalse(StrategySchemaSU1.ready(db));
        }
    }

    @Test public void definitionMismatchAndMissingJournalGuardDoNotPassAFullRoster(){
        try(SQLiteDatabase db=database()){
            assertFalse(StrategySchemaSU1.ready(db));
            ready(db);
            db.execSQL("DROP INDEX su1_snapshot_issue");
            db.execSQL("CREATE INDEX su1_snapshot_issue ON su1_snapshot(captured_at,target_issue)");
            assertFalse(StrategySchemaSU1.ready(db));
            db.execSQL("DROP INDEX su1_snapshot_issue");
            db.execSQL("CREATE INDEX su1_snapshot_issue ON su1_snapshot(target_issue,captured_at)");
            assertTrue(StrategySchemaSU1.ready(db));
            db.execSQL("DROP TRIGGER su1_migration_v2_no_update");
            assertFalse(StrategySchemaSU1.ready(db));
        }
    }
}
