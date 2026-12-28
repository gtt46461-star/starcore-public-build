package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.File;
import java.util.ArrayList;
import org.junit.Test;
import static org.junit.Assert.*;

/** The read side never owns a schema migration or promotes an old import to live history. */
public final class ImportCatalog35Test {
    private static final String ISSUE="202611240030", NEXT="202611240031";

    private static void legacy(SQLiteDatabase db){
        db.execSQL(HistoryImportR27.DDL);
        db.execSQL("INSERT INTO r27_history_import VALUES(?,?,'1,2,3,4,5,6,7,8,9,10',"
                +"'IMPORTED',NULL,'prior',501)",new Object[]{ISSUE,TargetIssueResolver.sequenceOrdinalSU1(ISSUE)});
    }
    private static void publishSchema(SQLiteDatabase db){
        db.beginTransaction();
        try{
            HistoryImportR27.ensureR31PublicationSchema(db);
            db.setTransactionSuccessful();
        }finally{ db.endTransaction(); }
    }
    private static int version(SQLiteDatabase db){
        try(var c=db.rawQuery("PRAGMA main.schema_version",null)){assertTrue(c.moveToFirst());return c.getInt(0);}
    }
    private static void original(SQLiteDatabase db){
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        HistoryImportR27.appendOlder(db,rows,NEXT,1);
        assertEquals(1,rows.size());
        assertEquals(ISSUE,rows.get(0).issue);
        assertEquals("IMPORT_LEGACY_TIME_UNKNOWN",rows.get(0).knowledgeScope);
        assertEquals(-1L,rows.get(0).knownAt);
    }
    private static void reject(SQLiteDatabase db){
        int userSchema=version(db);
        assertFalse(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db));
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        var failure=assertThrows(IllegalStateException.class,()->HistoryImportR27.appendOlder(db,rows,NEXT,1));
        assertEquals("HISTORY_IMPORT_PUBLICATION_SCHEMA_INVALID",failure.getMessage());
        assertTrue(rows.isEmpty());
        assertEquals(userSchema,version(db));
    }
    @Test public void emptyThenLegacyThenPublishedCanBeReadWithoutDdl() throws Exception {
        var file=File.createTempFile("r35-import-read",".db");
        try {
            int expected;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                int v=version(db);
                assertFalse(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db));
                var rows=new ArrayList<ReplayDatasetR27.Row>();
                HistoryImportR27.appendOlder(db,rows,NEXT,1);
                assertTrue(rows.isEmpty());
                assertEquals(v,version(db));
                legacy(db);
                assertFalse(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db));
                original(db);
                db.execSQL(HistoryImportR27.R31_PUBLICATION_DDL[0]);
                reject(db);
                publishSchema(db);
                expected=version(db);
                assertTrue(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db));
                original(db);
            }
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertTrue(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db));
                original(db);
                assertEquals(expected,version(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void contractOfMainDoesNotAuthorizeAnotherRelation(){
        for(String table:new String[]{"r27_history_import",HistoryImportR27.R31_ROW,HistoryImportR27.R31_RUN}){
            try(var db=SQLiteDatabase.create(null)){
                legacy(db);publishSchema(db);
                db.execSQL("CREATE TEMP TABLE "+table+" AS SELECT * FROM main."+table+" LIMIT 0");
                reject(db);
                db.execSQL("DROP TABLE temp."+table);
                assertTrue(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db));
                original(db);
            }
        }
    }
    @Test public void replacedLegacyViewAndIncompleteGuardCannotBecomeHistory(){
        try(var db=SQLiteDatabase.create(null)){
            legacy(db);
            db.execSQL("CREATE TABLE R31_HISTORY_IMPORT_RUN(job_id TEXT PRIMARY KEY)");
            reject(db);
        }
        try(var db=SQLiteDatabase.create(null)){
            legacy(db);publishSchema(db);
            db.execSQL("ALTER TABLE r27_history_import RENAME TO previous_import");
            db.execSQL("CREATE VIEW r27_history_import AS SELECT * FROM previous_import");
            reject(db);
        }
        try(var db=SQLiteDatabase.create(null)){
            legacy(db);publishSchema(db);
            db.execSQL("DROP TRIGGER r31_history_import_run_keep");
            db.execSQL("CREATE TRIGGER r31_history_import_run_keep BEFORE DELETE ON r31_history_import_run BEGIN SELECT 1; END");
            reject(db);
        }
    }
}
