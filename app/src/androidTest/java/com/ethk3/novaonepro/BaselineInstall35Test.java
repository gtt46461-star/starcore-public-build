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
    private static Models.Draw issued(int slot){
        Models.Draw d=new Models.Draw();
        d.issue=String.valueOf(202612280000L+slot);
        d.sourceLine=AppConfig.API_LINE_PRIMARY;
        d.openTime=com.ethk3.novaonepro.research.slowstage.StageClock.due(d.issue);
        d.fetchTime=d.openTime+100L;
        for(int i=0;i<10;i++)d.numbers[i]=i+1;
        return d;
    }
    private static void label(SQLiteDatabase db,Models.Draw draw){
        db.beginTransaction();
        try{
            BaselineShadowR34.settleWithin(db,draw,draw.fetchTime+100L);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    @Test public void absentHistoricalTicketsDoNotChangeAnyControlAfterLaterMigrations()throws Exception{
        File file=File.createTempFile("s0-no-ticket",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                legacy(db);
                BaselineShadowR34.schema(db);
                db.execSQL("CREATE TABLE later_migration(x)");
                Models.Draw[] archive=new Models.Draw[240];
                for(int i=0;i<archive.length;i++)archive[i]=issued(i+1);
                long t=System.nanoTime();
                for(int i=0;i<archive.length;i+=8){
                    db.beginTransaction();
                    try{
                        for(int k=0;k<8;k++)BaselineShadowR34.settleWithin(db,archive[i+k],archive[i+k].fetchTime+100L);
                        db.setTransactionSuccessful();
                    }finally{db.endTransaction();}
                }
                System.out.println("S0_HISTORICAL_WITHOUT_TICKET rows=240 us="+(System.nanoTime()-t)/1000L);
                unchanged(db);
                assertThrows(IllegalStateException.class,()->BaselineShadowR34.settleWithin(db,archive[0],archive[0].fetchTime));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("UPDATE "+TABLE+" SET returned_wall=8,returned_elapsed=8");
                var d=issued(333);
                label(db,d);
                assertEquals("SETTLED:1:"+DrawHashR36.sha256V2(d),
                        one(db,"SELECT state||':'||hit||':'||label_hash FROM "+TABLE));
                label(db,d);
                assertEquals("1",one(db,"SELECT count(*) FROM "+TABLE+" WHERE state='SETTLED' AND hit=1"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void missingOrMalformedReturnCannotBecomeABaselineHit(){
        for(String stamps:new String[]{"NULL,NULL","8,NULL","NULL,8","0,8","8,0","6,8","8,6","9,8","8,9","8,7.5"}){
            try(var db=SQLiteDatabase.create(null)){
                legacy(db);
                BaselineShadowR34.schema(db);
                String[] v=stamps.split(",");
                db.execSQL("UPDATE "+TABLE+" SET returned_wall="+v[0]+",returned_elapsed="+v[1]);
                Models.Draw d=issued(333);
                label(db,d);
                assertEquals(stamps,"UNVERIFIED_PIT:1:"+DrawHashR36.sha256V2(d),
                        one(db,"SELECT state||':'||(hit IS NULL)||':'||label_hash FROM "+TABLE));
                assertEquals("seed:14",one(db,"SELECT input_hash||':'||mask FROM "+TABLE));
            }
        }
    }
    @Test public void missingOrDamagedOptionalTableDoesNotBlockHistoryAndNeverAdoptsAReplacement(){
        try(var db=SQLiteDatabase.create(null)){
            var d=issued(333);
            label(db,d);
            assertEquals("0",one(db,"SELECT count(*) FROM sqlite_master WHERE name='"+TABLE+"'"));
            db.execSQL("CREATE TABLE "+TABLE+"(target_issue)");
            label(db,d);
            assertEquals("0",one(db,"SELECT count(*) FROM "+TABLE));
            assertEquals("1",one(db,"SELECT count(*) FROM sqlite_master WHERE tbl_name='"+TABLE+"'"));
        }
    }
    @Test public void changedGuardNeverReceivesALabelEvenWhenTemporaryTablesClaimNoTicket(){
        try(var db=SQLiteDatabase.create(null)){
            legacy(db);
            BaselineShadowR34.schema(db);
            db.execSQL("UPDATE "+TABLE+" SET returned_wall=8,returned_elapsed=8");
            db.execSQL("CREATE TEMP TABLE "+TABLE+"(game_code,target_issue,state)");
            db.beginTransaction();
            try{
                db.execSQL("DROP TRIGGER r34_s0_label_immutable");
                var d=issued(333);
                BaselineShadowR34.settleWithin(db,d,d.fetchTime+100);
                assertEquals("FROZEN",one(db,"SELECT state FROM main."+TABLE));
            }finally{db.endTransaction();}
            label(db,issued(333));
            assertEquals("SETTLED",one(db,"SELECT state FROM main."+TABLE));
            assertEquals("0",one(db,"SELECT count(*) FROM temp."+TABLE));
        }
    }
    @Test public void invalidLegacyMaskPreservesTruthWithoutInventingAnAction(){
        for(String mask:new String[]{"7","6","30","2054","14.75","-1"}){
            try(var db=SQLiteDatabase.create(null)){
                legacy(db);
                db.execSQL("UPDATE "+TABLE+" SET mask="+mask+",returned_wall=8,returned_elapsed=8");
                BaselineShadowR34.schema(db);
                var d=issued(333);
                label(db,d);
                assertEquals(mask,"UNVERIFIED_PIT:1:"+DrawHashR36.sha256V2(d),
                        one(db,"SELECT state||':'||(hit IS NULL)||':'||label_hash FROM "+TABLE));
            }
        }
    }
    @Test public void labelReturnCannotSubstituteForAnUnknownOrFutureFirstObservation(){
        for(long arrival:new long[]{0,8,101}){
            try(var db=SQLiteDatabase.create(null)){
                legacy(db);BaselineShadowR34.schema(db);
                db.execSQL("UPDATE "+TABLE+" SET returned_wall=8,returned_elapsed=8");
                var draw=issued(333);
                draw.fetchTime=arrival;
                db.beginTransaction();
                try{
                    BaselineShadowR34.settleWithin(db,draw,100);
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                assertEquals("arrival="+arrival,"UNVERIFIED_PIT:1:"+DrawHashR36.sha256V2(draw),
                        one(db,"SELECT state||':'||(hit IS NULL)||':'||label_hash FROM "+TABLE));
            }
        }
    }
}
