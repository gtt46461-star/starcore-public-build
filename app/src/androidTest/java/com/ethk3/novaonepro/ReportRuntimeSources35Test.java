package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

/** The registered historical extension alone does not own any of T01..T16. */
public final class ReportRuntimeSources35Test {
    private static void extension(SQLiteDatabase db){
        SchemaDomainCoordinatorR926.ensureInfrastructure(db);
        var domain=SchemaDomainCoordinatorR926.researchContract();
        db.execSQL("INSERT INTO "+SchemaDomainCoordinatorR926.TABLE_JOURNAL+
                "(domain,revision,step_id,status) VALUES(?,?,'R952_EXTENSION','COMPLETED')",
                new Object[]{domain.domain,domain.revision});
        for(String table:new String[]{"r952_research_outbox","r952_candidate","r952_candidate_funnel",
                "r952_learning_cursor","r952_artifact","research_historical_genome_archive_r967",
                "research_historical_genome_use_r967","research_exact_probability_f05"})
            db.execSQL("CREATE TABLE "+table+"(id TEXT PRIMARY KEY)");
        db.execSQL("INSERT INTO r952_artifact VALUES('KEEP_ORIGINAL')");
    }
    private static void original(SQLiteDatabase db){
        try(var c=db.rawQuery("SELECT id FROM r952_artifact",null)){
            assertTrue(c.moveToFirst());
            assertEquals("KEEP_ORIGINAL",c.getString(0));
            assertFalse(c.moveToNext());
        }
    }
    @Test public void extensionAloneCannotDeclareTheChartAndTableSourcesReady()throws Exception{
        File file=File.createTempFile("report-source35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertFalse(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                extension(db);
                assertFalse(ReportSchemaSourceProviderR335.sourcesCommitted(db));
                original(db);
            }
            try(var ro=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertFalse(ReportSchemaSourceProviderR335.sourcesCommitted(ro));
                original(ro);
                try(var c=ro.rawQuery("SELECT name FROM sqlite_master WHERE name='r30r1_analysis_run'",null)){
                    assertFalse(c.moveToFirst());
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
