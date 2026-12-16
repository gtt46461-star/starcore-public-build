package com.ethk3.novaonepro;

import android.database.Cursor;
import com.ethk3.novaonepro.r952.ResearchMigrationRegistryR952;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.TransactionSchemaCacheR941.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TaskSchemaR24AndroidTest {
    private static final String INDEX="idx_r967_task_ready";
    private static int ensure(SQLiteDatabase db){return ResearchTaskQueueR967.ensureTaskObjectsR24(db);}
    private static int scalar(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }

    @Test public void unrelatedDdlDoesNotReissueTwentyQueueDefinitionsAndRollbackCannotPublish(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            Scope init=enter(db);
            try{
                db.beginTransaction();
                try{
                    assertEquals(20,ensure(db));
                    assertEquals(0,ensure(db));
                }finally{db.endTransaction();}
            }finally{leave(init);}
            assertEquals(0,scalar(db,"SELECT count(*) FROM sqlite_master WHERE name='"+INDEX+"'"));
            Scope first=enter(db);
            try{
                db.beginTransaction();
                try{
                    assertEquals(20,ensure(db));
                    ResearchTaskQueueR967.enqueue(db,"MAINTENANCE","lane:5","202612160480","1","input","authority");
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                afterCommit(first);
            }finally{leave(first);}
            Scope change=enter(db);
            try{
                db.beginTransaction();
                try{
                    assertEquals(0,ensure(db));
                    assertTrue(change.verified.isEmpty());
                    for(int step=0;step<12;step++){
                        db.execSQL("CREATE TABLE unrelated_"+step+"(key TEXT)");
                        int prior=scalar(db,"PRAGMA schema_version");
                        assertEquals(0,ensure(db));
                        assertEquals(prior,scalar(db,"PRAGMA schema_version"));
                    }
                    db.execSQL("DROP INDEX "+INDEX);
                    assertEquals(1,ensure(db));
                    db.execSQL("DROP TRIGGER r967_task_identity");
                    assertEquals(1,ensure(db));
                    assertThrows(SQLiteException.class,()->db.execSQL(
                            "UPDATE "+ResearchTaskQueueR967.TABLE+" SET authority_ref='wrong'"));
                    assertEquals(1,scalar(db,"SELECT count(*) FROM "+ResearchTaskQueueR967.TABLE+
                            " WHERE authority_ref='authority'"));
                    db.execSQL("DROP TABLE "+LeaseClockR24.TABLE);
                    assertEquals(1,ensure(db));
                    db.execSQL("DROP TRIGGER r343_training_recovery_no_delete");
                    assertEquals(1,ensure(db));
                    assertEquals(0,ensure(db));
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                afterCommit(change);
            }finally{leave(change);}
            db.beginTransaction();
            try{
                assertEquals(0,ensure(db));
                // A fresh read with no published scope must take the same path.
                db.execSQL("CREATE TABLE "+DbHelper.TABLE_APP_STATE+"(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
                ResearchLearningContinuityR912.ensureDesired(db,"202612160480",false,false,false);
                assertEquals(1,scalar(db,"SELECT COUNT(*) FROM "+ResearchTaskQueueR967.TABLE+
                        " WHERE candidate_id='lane:5' AND authority_ref='authority'"));
            }finally{db.endTransaction();}
        }
    }

    @Test public void sameNameWrongBodyMustStopBeforeRepairOrClaim(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                assertEquals(20,ensure(db));
                db.execSQL("DROP INDEX "+INDEX);
                db.execSQL("DROP TRIGGER r967_task_identity");
                db.execSQL("CREATE TRIGGER r967_task_identity BEFORE UPDATE ON "+ResearchTaskQueueR967.TABLE+
                        " BEGIN SELECT 1; END");
                IllegalStateException ex=assertThrows(IllegalStateException.class,()->ResearchTaskQueueR967.schema(db));
                assertEquals("R24_TASK_DDL_CONFLICT:r967_task_identity",ex.getMessage());
                assertEquals(0,scalar(db,"SELECT count(*) FROM sqlite_master WHERE name='"+INDEX+"'"));
                assertEquals(0,scalar(db,"SELECT count(*) FROM "+ResearchTaskQueueR967.TABLE));
            }finally{db.endTransaction();}
        }
    }

    @Test public void exactMigratedGuardsSurviveButRemovalOfAnArchiveCheckIsRejected(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                assertEquals(20,ensure(db));
                db.execSQL("DROP TRIGGER r967_task_active_delete");
                db.execSQL(ResearchMigrationRegistryR952.permittedTaskDeleteR24());
                assertEquals(0,ensure(db));
                db.execSQL("DROP TRIGGER r967_input_pin_active_delete");
                String guard=ResearchMigrationRegistryR952.permittedPinDeleteR24();
                db.execSQL(guard);
                assertEquals(0,ensure(db));
                db.execSQL("DROP INDEX "+INDEX);
                assertEquals(1,ensure(db));
                assertEquals(0,ensure(db));
                db.execSQL("DROP TRIGGER r967_input_pin_active_delete");
                String broken=guard.replace("AND b.archive_hash=a.archive_hash", "AND 1=1");
                assertNotEquals(broken,guard);
                db.execSQL(broken);
                IllegalStateException e=assertThrows(IllegalStateException.class,()->ensure(db));
                assertEquals("R24_TASK_DDL_CONFLICT:r967_input_pin_active_delete",e.getMessage());
            }finally{db.endTransaction();}
        }
    }

    @Test public void incompletePinTableNeverBecomesAnAuthenticatedQueue(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE v57_research_input_pin_r967(task_id,source_table,source_issue)");
            db.execSQL("INSERT INTO v57_research_input_pin_r967 VALUES('held','draws','202610240012')");
            db.beginTransaction();
            try{
                IllegalStateException ex=assertThrows(IllegalStateException.class,()->ResearchTaskQueueR967.schema(db));
                assertEquals("R24_TASK_DDL_CONFLICT:"+ResearchTaskQueueR967.PIN,ex.getMessage());
                assertEquals(1,scalar(db,"SELECT count(*) FROM "+ResearchTaskQueueR967.PIN+" WHERE task_id='held'"));
                assertEquals(0,scalar(db,"SELECT count(*) FROM sqlite_master WHERE name='"+ResearchTaskQueueR967.TABLE+"'"));
            }finally{db.endTransaction();}
        }
    }
}
