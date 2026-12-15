package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ImprovementLayoutR24AndroidTest {
    @Test public void precompiledDefinitionsStillReadEveryGuardAndQuota(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            assertFalse(ImprovementStoreR31.ready(db));
            for(String ddl:ImprovementStoreR31.DDL)db.execSQL(ddl);
            assertFalse(ImprovementStoreR31.ready(db));
            db.beginTransaction();
            try{
                ImprovementStoreR31.seedWithinMigrationR31(db);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertTrue(ImprovementStoreR31.ready(db));
            db.execSQL("CREATE TABLE r27_live_frozen(target_ordinal INTEGER,policy_hash TEXT,hit INTEGER,settled_at INTEGER)");
            assertFalse(ImprovementStoreR31.ready(db));
            String[] guards=ImprovementStoreR31.sourceGuardsR31(db);
            assertEquals(4,guards.length);
            assertEquals(ImprovementDebtR24.wakeTrigger(),guards[3]);
            for(String ddl:guards)db.execSQL(ddl);
            assertTrue(ImprovementStoreR31.ready(db));
            guards[0]="";
            assertFalse(ImprovementStoreR31.sourceGuardsR31(db)[0].isEmpty());
            for(String name:new String[]{"r31_improvement_frozen_insert","r31_improvement_frozen_update",
                    "r31_improvement_frozen_delete","r31_improvement_wake_r24"}){
                db.execSQL("DROP TRIGGER "+name);
                assertFalse(ImprovementStoreR31.ready(db));
                db.execSQL("CREATE TRIGGER "+name+" AFTER DELETE ON r27_live_frozen BEGIN SELECT 1; END");
                assertFalse(ImprovementStoreR31.ready(db));
                db.execSQL("DROP TRIGGER "+name);
                for(String ddl:ImprovementStoreR31.sourceGuardsR31(db))db.execSQL(ddl);
                assertTrue(ImprovementStoreR31.ready(db));
            }
            db.execSQL("DROP TABLE r31_improvement_quota");
            assertFalse(ImprovementStoreR31.ready(db));
        }
    }
}
