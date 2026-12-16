package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;

public class JournalInventoryR24AndroidTest {
    private static int controls(SQLiteDatabase db){
        return StrategySchemaSU1.Inventory.read(db).ensure(db);
    }
    private static int rows(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM su1_migration_unit_v2",null)){
            assertTrue(c.moveToFirst());return c.getInt(0);
        }
    }
    @Test public void onlyMissingDefinitionsAreInstalledEvenAfterRollbackAndReentry(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{assertEquals(4,controls(db));assertEquals(0,controls(db));}
            finally{db.endTransaction();}
            assertEquals(4,controls(db));
            assertEquals(0,rows(db));
            for(int step=0;step<6;step++){
                db.execSQL("CREATE TABLE other_unit_"+step+"(id INTEGER PRIMARY KEY)");
                assertEquals(0,controls(db));
                assertFalse(StrategySchemaSU1.advance(db));
                assertEquals(step+1,rows(db));
            }
            db.execSQL("DROP TRIGGER su1_migration_v2_no_update");
            db.beginTransaction();
            try{assertEquals(1,controls(db));assertEquals(0,controls(db));}
            finally{db.endTransaction();}
            assertEquals(1,controls(db));
            assertEquals(0,controls(db));
            try{
                db.execSQL("UPDATE su1_migration_unit_v2 SET installed_at=100");
                fail("The journal must be immutable");
            }catch(android.database.sqlite.SQLiteException expected){
                assertTrue(expected.toString(),expected.toString().contains("SU1_MIGRATION_JOURNAL_IMMUTABLE"));
            }
            assertEquals(6,rows(db));
        }
    }

    @Test public void forgedTriggerStopsBeforeAnyNewUnitOrMissingControlIsInstalled(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            assertFalse(StrategySchemaSU1.advance(db));
            assertEquals(1,rows(db));
            db.execSQL("DROP TRIGGER su1_migration_v2_no_update");
            db.execSQL("DROP TRIGGER su1_migration_v2_no_replace");
            db.execSQL("CREATE TRIGGER su1_migration_v2_no_replace BEFORE INSERT ON su1_migration_unit_v2 BEGIN SELECT 1; END");
            try{
                StrategySchemaSU1.advance(db);
                fail("An altered migration guard must block this writer");
            }catch(IllegalStateException expected){
                assertEquals("SU1_JOURNAL_DEFINITION_MISMATCH",expected.getMessage());
            }
            assertEquals(1,rows(db));
            assertFalse(StrategySchemaSU1.ready(db));
            db.execSQL("DROP TRIGGER su1_migration_v2_no_replace");
            assertEquals(2,controls(db));
            assertFalse(StrategySchemaSU1.advance(db));
            assertEquals(2,rows(db));
        }
    }
}
