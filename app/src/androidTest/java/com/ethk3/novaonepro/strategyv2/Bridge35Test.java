package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.SchemaDomainCoordinatorR926;
import com.ethk3.novaonepro.r952.ResultOriginR24;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import static org.junit.Assert.*;
import org.junit.Test;

public final class Bridge35Test {
    static String read(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getString(0);}
    }
    @Test public void bridgePreservesWaitFutureAndDoesNotRewriteOnColdOpen() throws Exception {
        File file=File.createTempFile("r35-legacy", ".db");
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("PRAGMA user_version=36");
                db.execSQL("CREATE TABLE research_action_v2(action_id TEXT PRIMARY KEY,child_id TEXT,state TEXT)");
                db.execSQL("INSERT INTO research_action_v2 VALUES('old01','a','WAIT_FUTURE'),('old02','b','WAIT_FUTURE')");
                db.execSQL(TypedFrontierR24.definitionsR35()[0]);
                assertFalse(TypedFrontierR24.installed(db));
                db.beginTransaction();
                try{SchemaDomainCoordinatorR926.ensureTypedBridgeR35(db);assertTrue(TypedFrontierR24.installed(db));}
                finally{db.endTransaction();}
                assertFalse(TypedFrontierR24.installed(db));
                assertEquals("0",read(db,"SELECT count(*) FROM sqlite_master WHERE name='r24_result_origin_rejection'"));
                SchemaDomainCoordinatorR926.ensureTypedBridgeR35(db);
                assertEquals("old01",ResultOriginR24.next(db,"",20));
                db.execSQL("INSERT INTO r24_result_origin_rejection VALUES('old01','raw','damaged',20,70,1)");
            }
            for(int cold=0;cold<2;cold++)try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                String before=read(db,"SELECT total_changes()");
                SchemaDomainCoordinatorR926.ensureTypedBridgeR35(db);
                assertEquals(before,read(db,"SELECT total_changes()"));
                assertEquals("36",read(db,"PRAGMA user_version"));
                assertEquals("2",read(db,"SELECT count(*) FROM research_action_v2 WHERE state='WAIT_FUTURE'"));
                assertEquals("old02",ResultOriginR24.next(db,"",60));
                assertEquals("old01",ResultOriginR24.next(db,"old02",70));
                assertEquals("MATCH",SchemaDomainCoordinatorR926.matchReason(db,SchemaDomainCoordinatorR926.typedContractR35()));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                SchemaDomainCoordinatorR926.verifyTypedBridgeR35(db);
                System.out.println("SYNTHETIC bridge WAIT_FUTURE=2 user_version=36 reopen=2 manifest="
                    +SchemaDomainCoordinatorR926.fingerprint(db,SchemaDomainCoordinatorR926.typedContractR35()));
            }
        }finally{assertTrue(SQLiteDatabase.deleteDatabase(file));}
    }
    @Test public void missingAllAndPreviouslyCorrectBothVerify(){
        for(boolean original:new boolean[]{false,true})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            if(original){TypedFrontierR24.install(db);ResultOriginR24.install(db);}
            SchemaDomainCoordinatorR926.ensureTypedBridgeR35(db);
            assertTrue(TypedFrontierR24.installed(db));
            assertTrue(SchemaDomainCoordinatorR926.originReadyR35(db));
        }
    }
    @Test public void rejectWrongColumnsTriggerAndSealWithoutRepair(){
        for(String damage:new String[]{"column","body","attachment","stamp","journal","temp","missing","index"})
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            if(damage.equals("column"))db.execSQL("CREATE TABLE r24_typed_scan(scope TEXT PRIMARY KEY)");
            else {
                SchemaDomainCoordinatorR926.ensureTypedBridgeR35(db);
                switch(damage){
                    case "body":
                        db.execSQL("DROP TRIGGER r24_typed_keep");
                        db.execSQL("CREATE TRIGGER r24_typed_keep BEFORE DELETE ON r24_typed_edge BEGIN SELECT 1; END");break;
                    case "attachment":db.execSQL("CREATE TRIGGER x BEFORE DELETE ON r24_typed_edge BEGIN SELECT 1; END");break;
                    case "stamp":db.execSQL("UPDATE v57_schema_domain_r926 SET fingerprint='other'");break;
                    case "journal":db.execSQL("UPDATE v57_schema_migration_journal_r926 SET after_hash='other'");break;
                    case "temp":db.execSQL("CREATE TEMP TABLE r24_typed_edge(x)");break;
                    case "missing":db.execSQL("DROP TABLE r24_typed_repeat");break;
                    case "index":db.execSQL("DROP INDEX r24_typed_due");break;
                }
            }
            String before=read(db,"PRAGMA schema_version");
            assertThrows(IllegalStateException.class,()->SchemaDomainCoordinatorR926.ensureTypedBridgeR35(db));
            assertEquals(before,read(db,"PRAGMA schema_version"));
            assertFalse(TypedFrontierR24.installed(db));
            if(damage.equals("column"))assertEquals("1",read(db,"SELECT count(*) FROM sqlite_master WHERE name LIKE 'r24_%'"));
        }
    }
}
