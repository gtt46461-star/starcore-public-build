package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.DiagnosisStoreSU2;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU2;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class DiagnosticStartup35Test {
    private static int scalar(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery(sql,null)){
            assertTrue(c.moveToFirst());
            int n=c.getInt(0);
            assertFalse(c.moveToNext());
            return n;
        }
    }
    static void noSamples(SQLiteDatabase db)throws Exception{
        long version=db.getVersion();
        int initial=scalar(db,"PRAGMA main.schema_version");
        String[] read=DiagnosisStoreSU2.report(db);
        var export=new JSONObject(read[1]);
        System.out.println("SYNTHETIC_DIAGNOSIS db="+version+" result="+export.optString("status")
                +" stage="+export.optString("failureStage")+" cause="+export.optString("reason"));
        assertEquals("INSUFFICIENT",export.getString("status"));
        assertFalse(export.has("failureStage"));
        assertTrue(read[0].contains("su2_diag_snapshot"));
        assertEquals(0,scalar(db,"SELECT count(*) FROM su2_diag_snapshot"));
        assertEquals(0,scalar(db,"SELECT count(*) FROM su2_diag_state"));
        assertEquals(0,scalar(db,"SELECT count(*) FROM su2_diag_shadow"));
        assertEquals(initial,scalar(db,"PRAGMA main.schema_version"));
        assertEquals(version,db.getVersion());
    }
    @Test public void diagnosticSnapshotReadableAtStartAndAfterColdReopen()throws Exception{
        var work=new FutureTask<Void>(()->{
            DbStore store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            String p=store.readable().getPath();
            try{
                noSamples(store.readable());
                assertFalse(StrategySchemaSU2.ready(store.readable()));
            }finally{store.close();}
            try(var reader=SQLiteDatabase.openDatabase(p,null,SQLiteDatabase.OPEN_READONLY)){
                noSamples(reader);
                assertFalse(StrategySchemaSU2.ready(reader));
            }
            return null;
        });
        new Thread(work,"r35-diagnosis-before-research").start();
        work.get(240,TimeUnit.SECONDS);
    }
    private static void setup(SQLiteDatabase db){
        SchemaDomainCoordinatorR926.ensureInfrastructure(db);
        db.execSQL("CREATE TABLE draws(id INTEGER PRIMARY KEY,immutable TEXT NOT NULL)");
        db.execSQL("INSERT INTO draws VALUES(9,'legacy')");
    }

    private static void reject(SQLiteDatabase db){
        try{
            SchemaDomainCoordinatorR926.ensureDiagnosticStorageR35(db);
            fail("a conflicting legacy table must never be replaced");
        }catch(DatabaseCoordinator.SchemaPendingR31 expected){
            assertTrue(expected.getMessage().contains("R35_DIAGNOSTIC_STORAGE"));
        }
        assertEquals(1,scalar(db,"SELECT count(*) FROM draws WHERE id=9 AND immutable='legacy'"));
    }

    @Test public void incompleteOrArchivedHistoryCannotBeRecreated(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            for(String q:StrategySchemaSU2.DDL)if(q.startsWith("CREATE TABLE IF NOT EXISTS su2_diag_state("))db.execSQL(q);
            db.execSQL("INSERT INTO su2_diag_state VALUES(1,'original',2500,3)");
            reject(db);
            assertEquals(1,scalar(db,"SELECT count(*) FROM su2_diag_state WHERE ledger_text='original'"));
            assertEquals(0,scalar(db,"SELECT count(*) FROM sqlite_master WHERE name='su2_diag_snapshot'"));
        }
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            db.execSQL("CREATE TABLE r30_keep_su2_diag_snapshot(id INTEGER)");
            reject(db);
            assertEquals(0,scalar(db,"SELECT count(*) FROM sqlite_master WHERE name GLOB 'su2_diag_*'"));
        }
    }

    @Test public void rollbackJournalReopenAndAdoptWithoutChangingResearch(){
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            db.beginTransaction();
            try{
                SchemaDomainCoordinatorR926.ensureDiagnosticStorageR35(db);
                assertEquals(3,scalar(db,"SELECT count(*) FROM sqlite_master WHERE name GLOB 'su2_diag_*'"));
            }finally{db.endTransaction();}
            String journal="SELECT count(*) FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL
                    +" WHERE domain='R35_DIAGNOSTIC_STORAGE' AND status='COMPLETED' AND cursor='DONE'";
            assertEquals(0,scalar(db,journal));
            assertEquals(0,scalar(db,"SELECT count(*) FROM sqlite_master WHERE name GLOB 'su2_diag_*'"));
            SchemaDomainCoordinatorR926.ensureDiagnosticStorageR35(db);
            assertEquals(1,scalar(db,journal));
            db.execSQL("INSERT INTO su2_diag_state VALUES(1,'original',2500,3)");
            db.execSQL("INSERT INTO su2_diag_snapshot VALUES(2500,'original',3)");
            db.execSQL("INSERT INTO su2_diag_shadow VALUES('k','shadow','base',2500,'ACTIVE')");
            db.beginTransaction();
            try{StrategySchemaSU2.ensure(db);db.setTransactionSuccessful();}
            finally{db.endTransaction();}
            assertTrue(StrategySchemaSU2.ready(db));
            SchemaDomainCoordinatorR926.ensureDiagnosticStorageR35(db);
            assertEquals(1,scalar(db,"SELECT count(*) FROM su2_diag_state WHERE ledger_text='original'"));
            assertEquals(1,scalar(db,"SELECT count(*) FROM su2_diag_snapshot WHERE snapshot='original'"));
            assertEquals(1,scalar(db,"SELECT count(*) FROM su2_diag_shadow WHERE issue_key='k'"));
            assertEquals(1,scalar(db,journal));
            assertEquals(1,scalar(db,"SELECT count(*) FROM draws WHERE id=9 AND immutable='legacy'"));
        }
    }
}
