package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

/** Original unversioned S0 table on an isolated path, prior to any service owner. */
public final class BaselineInstall35Test {
    private static final String TABLE=BaselineShadowR34.TABLE;
    private static String one(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery(sql,null)){
            assertTrue(sql,c.moveToFirst());
            String s=c.getString(0);
            assertFalse(sql,c.moveToNext());
            return s;
        }
    }
    private static void legacy(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(game_code TEXT NOT NULL,target_issue TEXT NOT NULL,"
            +"base_issue TEXT NOT NULL,role TEXT NOT NULL CHECK(role='S0_BASELINE'),position INTEGER NOT NULL CHECK(position=1),"
            +"mask INTEGER NOT NULL,input_hash TEXT NOT NULL,numerical_abi TEXT NOT NULL,source_commit TEXT NOT NULL,deadline_wall INTEGER NOT NULL,deadline_elapsed INTEGER NOT NULL,"
            +"frozen_wall INTEGER NOT NULL,frozen_elapsed INTEGER NOT NULL,boot_id TEXT NOT NULL,returned_wall INTEGER,returned_elapsed INTEGER,"
            +"label_hash TEXT,settled_wall INTEGER,hit INTEGER CHECK(hit IN (0,1)),state TEXT NOT NULL,"
            +"PRIMARY KEY(game_code,target_issue))");
        db.execSQL("INSERT INTO "+TABLE+"(game_code,target_issue,base_issue,role,position,mask,"
                +"input_hash,numerical_abi,source_commit,deadline_wall,deadline_elapsed,frozen_wall,frozen_elapsed,"
                +"boot_id,state) VALUES(?,'202612280333','202612280332','S0_BASELINE',1,14,'seed','abi','build',9,9,7,7,'boot','FROZEN')",new Object[]{DatabaseCoordinator.GAME_CODE});
    }
    private static void unchanged(SQLiteDatabase db){
        assertEquals("seed:14:FROZEN",one(db,"SELECT input_hash||':'||mask||':'||state FROM "+TABLE));
        assertEquals("0",one(db,"SELECT count(*) FROM "+TABLE+" WHERE label_hash IS NOT NULL OR hit IS NOT NULL"));
    }
    private static String triggers(SQLiteDatabase db){
        return one(db,"SELECT count(*) FROM main.sqlite_master WHERE tbl_name='"+TABLE+"' AND type='trigger'");
    }
    private static void receipt(SQLiteDatabase db){
        assertEquals("COMPLETED:DONE",one(db,"SELECT status||':'||cursor FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL
                +" WHERE domain='R35_BASELINE_S0' AND revision=1 AND step_id='R35_BASELINE_S0_V1'"));
        unchanged(db);
        assertEquals("2",triggers(db));
    }
    private static void refuse(SQLiteDatabase db){
        try{
            BaselineShadowR34.schema(db);
            fail("untrusted S0 accepted");
        }catch(IllegalStateException rejected){
            assertTrue(rejected.getMessage(),rejected.getMessage().contains("R35_"));
        }
        unchanged(db);
    }
    @Test public void nonemptyLegacyTableIsProtectedBeforeServiceStartup()throws Exception{
        File file=File.createTempFile("baseline-r35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                legacy(db);
                BaselineShadowR34.schema(db);
                receipt(db);
                String version=one(db,"PRAGMA main.schema_version");
                BaselineShadowR34.schema(db);
                assertEquals(version,one(db,"PRAGMA main.schema_version"));
                db.beginTransaction();
                try{
                    db.execSQL("DROP TRIGGER r34_s0_frozen_immutable");
                    refuse(db);
                    assertEquals("1",triggers(db));
                }finally{db.endTransaction();}
                receipt(db);
                try{db.execSQL("UPDATE "+TABLE+" SET mask=16");fail();}
                catch(android.database.sqlite.SQLiteException expected){
                    assertTrue(expected.getMessage(),expected.getMessage().contains("R34_S0_ORIGINAL_IMMUTABLE"));
                }
            }
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                receipt(db);
                assertEquals("ok",one(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void wrongOriginalTriggerSurvivesRejectionWithoutBeingTrusted(){
        try(var db=SQLiteDatabase.create(null)){
            legacy(db);
            String wrong="CREATE TRIGGER r34_s0_frozen_immutable BEFORE UPDATE OF mask ON "+TABLE+" BEGIN SELECT 1; END";
            db.execSQL(wrong);
            refuse(db);
            BaselineShadowR34.prepare(db);
            db.beginTransaction();
            try {
                Models.Draw d=new Models.Draw();
                d.issue="202612280333";
                d.sourceLine=AppConfig.API_LINE_PRIMARY;
                d.openTime=com.ethk3.novaonepro.research.slowstage.StageClock.due(d.issue);
                d.fetchTime=d.openTime+100L;
                for(int i=0;i<10;i++)d.numbers[i]=i+1;
                BaselineShadowR34.settleWithin(db,d,d.fetchTime+100L);
                unchanged(db);
            }finally{db.endTransaction();}
            assertEquals(wrong,one(db,"SELECT sql FROM sqlite_master WHERE name='r34_s0_frozen_immutable'"));
            assertEquals("1",triggers(db));
        }
    }
    @Test public void interruptedAdoptionRollsBackBothTriggersAndJournal(){
        try(var db=SQLiteDatabase.create(null)){
            legacy(db);
            String version=one(db,"PRAGMA main.schema_version");
            db.beginTransaction();
            try{
                BaselineShadowR34.schema(db);
                receipt(db);
            }finally{db.endTransaction();}
            unchanged(db);
            assertEquals(version,one(db,"PRAGMA main.schema_version"));
            assertEquals("0",triggers(db));
            BaselineShadowR34.schema(db);
            receipt(db);
        }
    }
}
