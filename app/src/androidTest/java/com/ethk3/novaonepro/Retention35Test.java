package com.ethk3.novaonepro;

import java.io.File;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class Retention35Test {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    static long integer(SQLiteDatabase db,String sql,String...args){
        try(var c=db.rawQuery(sql,args)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    @Test public void archiveRetainsExactPinnedBodyAcrossRollbackAndRestart()throws Exception{
        File path=temp.newFile("retention.db");
        String first="202601010001", next=first;
        int added=0;
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path,null)){
            db.execSQL("CREATE TABLE draws(_id INTEGER PRIMARY KEY,issue TEXT UNIQUE,open_time INTEGER,fetch_time INTEGER,"
                    +"source_line TEXT,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,"
                    +"n8 INTEGER,n9 INTEGER,n10 INTEGER,dirty INTEGER,dirty_reason TEXT,first_seen_at INTEGER,"
                    +"draw_hash_version INTEGER,draw_hash_v2 TEXT,raw_json TEXT)");
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL("CREATE TABLE v57_research_input_pin_r967(task_id TEXT,source_table TEXT,source_issue TEXT)");
            db.execSQL("CREATE TABLE v57_research_task_r967(task_id TEXT PRIMARY KEY,status TEXT)");
            for(String role:new String[]{DbHelper.TABLE_R36_SETTLEMENT_TASK,DbHelper.TABLE_R35_SHADOW_OBSERVATION,
                    DbHelper.TABLE_TRADES,DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB})
                db.execSQL("CREATE TABLE "+role+"(target_issue TEXT PRIMARY KEY,status TEXT,pre_draw_frozen INTEGER,settled INTEGER)");
            db.beginTransaction();
            try {
                DrawDependencyInputCP12.schemaWithinMigration(db);
                RetentionRevisionSchemaCP12.installGrowthMeter(db,"draws");
                db.execSQL("INSERT INTO app_state VALUES('r979_retention_due_at','9000000000000',0)");
                db.execSQL("INSERT INTO v57_research_input_pin_r967 VALUES('b02','draws',?)",new Object[]{first});
                db.execSQL("INSERT INTO v57_research_task_r967 VALUES('b02','RUNNING')");
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            for(int group=0;group<21;group++){
                db.beginTransaction();
                try {
                    for(int index=0;index<250 && added<5016;index++){
                        if(added>=5000)assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next));
                        db.execSQL("INSERT INTO draws VALUES(NULL,?,1,2,'b02',1,2,3,4,5,6,7,8,9,10,0,'',3,2,?,'')",
                                new Object[]{next,V51ChecksumEngine.sha256(next)});
                        added++;
                        next=TargetIssueResolver.next(next).targetIssue;
                    }
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
            }
            db.beginTransaction();
            try{
                db.execSQL("CREATE TABLE r24_post_retry(no_target TEXT)");
                try{DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next);fail("malformed queue");}
                catch(android.database.sqlite.SQLiteException expected){assertNotNull(expected.getMessage());}
            }finally{db.endTransaction();}
            db.beginTransaction();
            try{
                com.ethk3.novaonepro.r952.PostQueueR24.install(db);
                com.ethk3.novaonepro.r952.PostQueueR24.register(db,first,V51ChecksumEngine.sha256(first),"input",33);
                db.execSQL("UPDATE r24_post_retry SET state='DONE' WHERE source='BRIDGE'");
                assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next));
                assertEquals(1,integer(db,"SELECT count(*) FROM r24_post_retry"));
                assertEquals(1,integer(db,"SELECT count(*) FROM r24_post_retry WHERE state='RETRY'"));
            }finally{db.endTransaction();}
            db.beginTransaction();
            try {
                assertFalse(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,first));
                assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next));
                assertEquals(4999,integer(db,"SELECT count(*) FROM draws"));
                // Leave this transaction unsuccessful to exercise a real post-eviction rollback.
            } finally { db.endTransaction(); }
        }
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                path.getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
            long retained=integer(db,"SELECT count(*) FROM draws");
            long preserved=integer(db,"SELECT count(*) FROM draw_dependency_input_cp12 WHERE issue=? AND length(input_hash)=64",first);
            assertEquals(5000,retained);
            assertEquals(1,preserved);
            assertEquals(0,integer(db,"SELECT count(*) FROM draws WHERE issue=?",first));
            long inserts=integer(db,"SELECT inserted_rows FROM r344_retention_growth WHERE source_table='draws'");
            long deletes=integer(db,"SELECT deleted_rows FROM r344_retention_growth WHERE source_table='draws'");
            assertEquals(0,integer(db,"SELECT CAST(state_value AS INTEGER) FROM app_state WHERE state_key='r979_retention_due_at'"));
            assertEquals(added,inserts);
            assertEquals(added-retained,deletes);
            System.out.println("SYNTHETIC hot="+retained+" archive="+preserved+" inserts="+inserts+" deleted="+deletes);
        }
    }
}
