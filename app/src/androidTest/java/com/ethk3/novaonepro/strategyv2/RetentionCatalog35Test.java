package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteCursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Compare the production catalog preparation with the original independent per-table reads. */
public final class RetentionCatalog35Test {
    private static final String SOURCE="r26_incumbent_frozen";
    private static final String FENCE="CREATE TABLE r34_database_identity(singleton INTEGER PRIMARY KEY,database_id TEXT NOT NULL)";
    private static void populate(SQLiteDatabase db){
        db.execSQL(FENCE);
        db.execSQL("INSERT INTO r34_database_identity VALUES (1,'catalog-35')");
        for(String table:SchemaUnitPlanR34.PROTECTED_TABLES_095){
            String[] all=RetentionDefinitionsR34.DEFINITIONS.get(table);
            if(all.length>0)db.execSQL(all[0]);
        }
    }
    private static SchemaUnitPlanR34.Plan original(SQLiteDatabase db){
        Map<String,SchemaUnitPlanR34.Definition> details=new LinkedHashMap<>();
        for(String table:SchemaUnitPlanR34.PROTECTED_TABLES_095){
            String ddl;
            try(Cursor c=db.rawQuery("SELECT sql FROM main.sqlite_master WHERE type='table' AND name=?",new String[]{table})){
                ddl=c.moveToFirst()?c.getString(0):null;
            }
            details.put(table,new SchemaUnitPlanR34.Definition(RetentionDefinitionsR34.approved(table,ddl),
                    ResearchRetentionStoreR30.protectionDefinitionR34(db,table),ResearchRetentionStoreR30.exists(db,table)));
        }
        return new SchemaUnitPlanR34.Plan("catalog-35","R34_RETENTION",1,"R34_RETENTION_DEFINITIONS_1",details);
    }
    private static SchemaUnitPlanR34.Plan current(SQLiteDatabase db)throws Exception{
        var entry=RetentionMigrationR34.class.getDeclaredMethod("plan",SQLiteDatabase.class);
        entry.setAccessible(true);
        try{return (SchemaUnitPlanR34.Plan)entry.invoke(null,db);}
        catch(InvocationTargetException e){
            if(e.getCause() instanceof RuntimeException)throw (RuntimeException)e.getCause();
            throw e;
        }
    }
    @Test public void exactOwnerPlanSurvivesReopenAndRealCatalogChangesWithoutOneProbePerSource()throws Exception{
        File f=File.createTempFile("catalog35-",".db");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){populate(db);}
        List<String> sql=new ArrayList<>();
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),(owner,driver,table,q)->{
                sql.add(q.toString());return new SQLiteCursor(driver,table,q);
            },SQLiteDatabase.OPEN_READWRITE)){
            var slow=original(db);int ordinary=sql.size();
            sql.clear();
            long start=System.nanoTime();
            var initial=current(db);
            long nanos=System.nanoTime()-start;
            int count=sql.size();
            assertEquals(slow.planHash,initial.planHash);
            System.out.println("R35_CATALOG sources="+initial.units.size()+" separate="+ordinary+" actual="+count+
                    " nanos="+nanos+" hash="+initial.planHash);
            db.execSQL("CREATE TABLE unrelated_to_retention(value TEXT)");
            assertEquals(initial.planHash,current(db).planHash);
            String name=KeepArchiveRetirementR31.guardName(SOURCE);
            db.execSQL("CREATE TRIGGER "+name+" BEFORE DELETE ON "+SOURCE+" BEGIN SELECT 1; END");
            var changed=original(db);
            assertNotEquals(initial.planHash,changed.planHash);
            assertEquals(changed.planHash,current(db).planHash);
            db.execSQL("DROP TRIGGER "+name);
            db.execSQL("DROP TABLE "+SOURCE);
            assertNotEquals(initial.planHash,current(db).planHash);
            assertEquals(original(db).planHash,current(db).planHash);
            db.execSQL("CREATE TABLE "+SOURCE+"(id INTEGER PRIMARY KEY,unexpected TEXT)");
            try{current(db);fail("unapproved definition");}
            catch(IllegalStateException mismatch){assertTrue(mismatch.getMessage(),mismatch.getMessage().contains(SOURCE));}
            if(android.os.Build.VERSION.SDK_INT>=28)
                assertTrue("catalog calls "+count+" vs "+ordinary,count*2<ordinary);
        }
        try(SQLiteDatabase reopened=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            try{current(reopened);fail("mutated definition survived reopening");}
            catch(IllegalStateException mismatch){assertTrue(mismatch.getMessage().contains(SOURCE));}
        }
    }
}
