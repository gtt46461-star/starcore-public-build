package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.ArchiveStoreSU1;
import com.ethk3.novaonepro.strategyv2.SqlStatementsSU1;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ArchiveCapacity35Test {
    private static final String STEP="R35_SU1_BLOB_USAGE_V1", INDEX="r35_su1_blob_usage";
    private static final String TOTAL="SELECT coalesce(sum(byte_count),0) FROM su1_blob";
    private static final String LOCAL=TOTAL+" WHERE storage_state='LOCAL'";
    private static String plan(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery("EXPLAIN QUERY PLAN "+sql,null)){
            assertTrue(c.moveToFirst());
            String p=c.getString(3);
            assertFalse(c.moveToNext());
            return p;
        }
    }
    private static long number(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery(sql,null)){
            assertTrue(c.moveToFirst());
            long n=c.getLong(0);
            assertFalse(c.moveToNext());
            return n;
        }
    }
    private static void seed(SQLiteDatabase db){
        SchemaDomainCoordinatorR926.ensureInfrastructure(db);
        for(String ddl:SqlStatementsSU1.SQL)if(ddl.startsWith("CREATE TABLE IF NOT EXISTS su1_blob (")
                ||ddl.startsWith("CREATE TABLE IF NOT EXISTS su1_archive_receipt ("))db.execSQL(ddl);
        db.execSQL("WITH RECURSIVE x(i) AS (VALUES(1) UNION ALL SELECT i+1 FROM x WHERE i<4096) "
                +"INSERT INTO su1_blob SELECT printf('%064x',i),length(printf('%01024d',i)),'fixture','LOCAL',"
                +"printf('%01024d',i),NULL,1 FROM x");
    }
    private static void install(SQLiteDatabase db)throws Exception{
        var m=ResearchSchemaCoordinatorR926.class.getDeclaredMethod("installAdditiveStep",SQLiteDatabase.class,
                SchemaDomainCoordinatorR926.Contract.class,String.class,boolean.class);
        m.setAccessible(true);
        try{m.invoke(null,db,SchemaDomainCoordinatorR926.researchContract(),STEP,false);}
        catch(java.lang.reflect.InvocationTargetException wrapper){
            Throwable actual=wrapper.getCause();
            if(actual instanceof Exception)throw (Exception)actual;
            throw wrapper;
        }
    }
    private static void assertOriginal(SQLiteDatabase db){
        assertEquals(4096,number(db,"SELECT count(*) FROM su1_blob"));
        assertEquals(4194304,number(db,TOTAL));
        assertEquals(4194304,number(db,LOCAL));
        assertTrue(ArchiveStoreSU1.canCreate(db));
    }
    private static void check(SQLiteDatabase db){
        assertOriginal(db);
        for(String q:new String[]{TOTAL,LOCAL}){
            String p=plan(db,q);
            System.out.println("SYNTHETIC_SU1_BUDGET "+p+" bytes="+number(db,q));
            assertTrue(p,p.contains("COVERING INDEX "+INDEX));
        }
        assertEquals(1,number(db,"SELECT count(*) FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL+
                " WHERE step_id='"+STEP+"' AND status='COMPLETED' AND cursor='DONE'"));
    }
    @Test public void migratePreservesTotalsAndCoversBothLiveQueries()throws Exception{
        File f=File.createTempFile("r35-usage",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                seed(db);assertOriginal(db);
                System.out.println("SYNTHETIC_SU1_UNINDEXED "+plan(db,TOTAL)+" bytes="+number(db,TOTAL));
                assertFalse(plan(db,TOTAL).contains(INDEX));
                install(db);
                check(db);
            }
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                check(db);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void exactCapIncludesArchivedAndLocalAndPreservesRejection()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            db.setForeignKeyConstraintsEnabled(true);
            seed(db);
            install(db);
            // Synthetic logical byte counts exercise the accounting cut, not archive replay.
            db.execSQL("INSERT INTO su1_archive_receipt VALUES(printf('%064x',1),'fixture',"
                    +"printf('%064x',2),printf('%064x',3),1,1,'{}')");
            long before=number(db,LOCAL);
            db.execSQL("INSERT INTO su1_blob VALUES(printf('%064x',9999),?,'fixture','ARCHIVED',NULL,printf('%064x',1),2)",
                    new Object[]{ArchiveStoreSU1.TOTAL_LIMIT-before-1});
            assertEquals(before,number(db,LOCAL));
            assertEquals(ArchiveStoreSU1.TOTAL_LIMIT-1,number(db,TOTAL));
            assertTrue(ArchiveStoreSU1.canCreate(db));
            db.beginTransaction();
            try{
                db.execSQL("INSERT INTO su1_blob VALUES(printf('%064x',10000),1,'fixture','LOCAL','q',NULL,3)");
                assertEquals(ArchiveStoreSU1.TOTAL_LIMIT,number(db,TOTAL));
                assertFalse(ArchiveStoreSU1.canCreate(db));
            }finally{db.endTransaction();}
            assertTrue(ArchiveStoreSU1.canCreate(db));
            assertEquals(ArchiveStoreSU1.TOTAL_LIMIT-1,number(db,TOTAL));
        }
    }

    @Test public void rejectWrongIndexAndRollbackWithoutRewritingData()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db);
            db.execSQL("CREATE INDEX "+INDEX+" ON su1_blob(created_at)");
            try{install(db);fail("wrong index became accepted");}
            catch(DatabaseCoordinator.SchemaPendingR31 expected){assertTrue(expected.getMessage().contains(STEP));}
            assertEquals(1,number(db,"SELECT count(*) FROM sqlite_master WHERE name='"+INDEX+"' AND sql LIKE '%created_at%'"));
            assertEquals(0,number(db,"SELECT count(*) FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL+" WHERE step_id='"+STEP+"' AND status='COMPLETED'"));
            assertOriginal(db);
        }
        try(var db=SQLiteDatabase.create(null)){
            seed(db);
            db.beginTransaction();
            try{install(db);check(db);}finally{db.endTransaction();}
            assertEquals(0,number(db,"SELECT count(*) FROM sqlite_master WHERE name='"+INDEX+"'"));
            assertOriginal(db);
            install(db);
            check(db);
        }
    }
    @Test public void diskFullCannotLeaveAnIndexOrACompletionReceipt()throws Exception{
        File f=File.createTempFile("r35-low-space",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                seed(db);
                long pages=number(db,"PRAGMA page_count"),size=number(db,"PRAGMA page_size");
                assertEquals(pages*size,db.setMaximumSize(pages*size));
                try{install(db);fail("expected SQLITE_FULL");}
                catch(android.database.sqlite.SQLiteFullException expected){
                    System.out.println("SYNTHETIC_SU1_DISK_FULL pages="+pages+" size="+size+" failure="+expected);
                }
            }
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,0)){
                assertOriginal(db);
                assertEquals(0,number(db,"SELECT count(*) FROM sqlite_master WHERE name='"+INDEX+"'"));
                assertEquals(0,number(db,"SELECT count(*) FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL+" WHERE step_id='"+STEP+"' AND status='COMPLETED'"));
                db.setMaximumSize(64L<<20);
                install(db);
                check(db);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void automaticRollbackRetainsThePrimaryFailureAndOldReceipt()throws Exception{
        File f=File.createTempFile("r35-auto-abort",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                seed(db);
                install(db);check(db);
                db.execSQL("CREATE TEMP TRIGGER abort_additive BEFORE UPDATE OF status ON "
                        +SchemaDomainCoordinatorR926.TABLE_JOURNAL
                        +" WHEN OLD.step_id='"+STEP+"' AND NEW.status='REPAIR_REQUIRED' "
                        +"BEGIN SELECT RAISE(ROLLBACK,'R35_AUTOMATIC_ROLLBACK'); END");
                try{install(db);fail("automatic rollback accepted");}
                catch(android.database.sqlite.SQLiteException expected){
                    assertTrue(expected.toString(),expected.getMessage().contains("R35_AUTOMATIC_ROLLBACK"));
                }
                assertFalse(db.inTransaction());
            }
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,0)){
                check(db);
                install(db);check(db);
                assertEquals(1,number(db,"SELECT count(*) FROM "+SchemaDomainCoordinatorR926.TABLE_JOURNAL
                        +" WHERE step_id='"+STEP+"' AND status='COMPLETED'"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
