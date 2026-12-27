package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.nio.file.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Host-only, disposable copies of the non-empty database produced by an
 * actual 414 install. Never open the supplied file for writing. */
public final class ReportRuntimeUpgrade35 {
    private static String rows(SQLiteDatabase db,String query){
        var all=new StringBuilder();
        try(var c=db.rawQuery(query,null)){
            while(c.moveToNext()){
                for(int j=0;j<c.getColumnCount();j++){
                    String value=c.getString(j);
                    if(value==null)all.append("-1:");
                    else all.append(value.length()).append(':').append(value);
                }
                all.append('\n');
            }
        }
        return all.toString();
    }
    private static String originals(SQLiteDatabase db){
        String draws=rows(db,"SELECT issue,open_time,draw_hash_v2 FROM draws ORDER BY issue");
        String units=rows(db,"SELECT unit,sql_hash FROM su1_migration_unit_v2 ORDER BY unit");
        assertFalse(draws.isEmpty());assertFalse(units.isEmpty());
        return draws+units;
    }
    private static void install(SQLiteDatabase db,boolean commit){
        db.beginTransaction();
        try{
            ReportRuntimeSourcesR35.install(db);
            assertTrue(ReportSchemaSourceProviderR335.sourcesCommitted(db));
            if(commit)db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    @Test public void reopenCommittedProjectionAndRejectBrokenColumnEvenWithBothJournals()throws Exception{
        Path source=Paths.get(System.getProperty("r35.fixture"));
        assertTrue(Files.isRegularFile(source));
        Path file=Files.createTempFile("r35-report-clone-",".db");
        try{
            Files.copy(source,file,StandardCopyOption.REPLACE_EXISTING);
            String before,schema;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file.toFile(),null)){
                assertFalse(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                before=originals(db);
                assertThrows(IllegalStateException.class,()->ReportRuntimeSourcesR35.install(db));
                String start=rows(db,"SELECT name,sql FROM sqlite_master ORDER BY name");
                install(db,false);
                assertFalse(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                assertEquals(start,rows(db,"SELECT name,sql FROM sqlite_master ORDER BY name"));
                assertEquals(before,originals(db));
                install(db,true);
                assertEquals(before,originals(db));
                schema=rows(db,"SELECT name,sql FROM sqlite_master ORDER BY name");
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file.toFile(),null)){
                assertTrue(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                install(db,true);
                assertEquals(schema,rows(db,"SELECT name,sql FROM sqlite_master ORDER BY name"));
                assertEquals(before,originals(db));
                db.beginTransaction();
                try{
                    db.execSQL("ALTER TABLE r30_frozen_confirm RENAME COLUMN registration_experiment_id TO earlier_experiment");
                    assertFalse(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                    ReportRuntimeSourcesR35.install(db);
                    assertTrue(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                }finally{db.endTransaction();}
                assertEquals(schema,rows(db,"SELECT name,sql FROM sqlite_master ORDER BY name"));
                db.beginTransaction();
                try{
                    db.execSQL("ALTER TABLE r30r1_chart_cache RENAME COLUMN payload_hash TO lost_hash");
                    assertThrows(android.database.sqlite.SQLiteException.class,
                            ()->ReportSchemaSourceProviderR335.sourcesCommitted(db));
                }finally{db.endTransaction();}
                assertTrue(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                assertEquals("2:ok\n",rows(db,"PRAGMA integrity_check"));
                assertEquals("",rows(db,"PRAGMA foreign_key_check"));
            }
            try(var db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                assertTrue(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                assertEquals(before,originals(db));
            }
            System.out.println("R35_REPORT_RUNTIME rollback+restart+idempotent+projection+originals ok");
        }finally{
            assertTrue(SQLiteDatabase.deleteDatabase(file.toFile()));
        }
    }
}
