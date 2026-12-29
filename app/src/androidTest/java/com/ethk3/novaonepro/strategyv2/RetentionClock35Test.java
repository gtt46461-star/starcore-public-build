package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteCursor;
import android.os.SystemClock;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.SchemaDomainCoordinatorR926;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.OwnerRecoveryR24AndroidTest.*;
import static org.junit.Assert.*;

/** Disposable files. Observe SQL on the write connection, not the preparation reader. */
public final class RetentionClock35Test {
    private static final String TABLE="r26_incumbent_frozen";
    private static final String INSERT="INSERT INTO "+TABLE+" VALUES(5,4,'new',1,'b',1,2,zeroblob(400),'insert')";
    private static final String UNIT="R34_RETENTION_UNIT";
    private static final String COUNT="SELECT count(*) FROM r34_schema_unit_receipt";

    private static SQLiteDatabase reader(File db){
        return SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY);
    }
    @Test public void unrelatedFetchCannotForceSourceHashingInsideTheDeadline()throws Exception{
        unrelated(false);
    }
    @Test public void unrelatedWalCommitDoesNotRehashUnderTheWriter()throws Exception{
        unrelated(true);
    }
    private static void unrelated(boolean wal)throws Exception{
        File file=File.createTempFile("unrelated-",".db");
        List<String> sql=new ArrayList<>();
        boolean[] watching={false};
        SQLiteDatabase.CursorFactory recorder=(db,driver,table,query)->{
            if(watching[0])sql.add(query.toString());
            return new SQLiteCursor(driver,table,query);
        };
        String expected;
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,recorder)){
            if(wal)assertTrue(db.enableWriteAheadLogging());
            seed(db);db.execSQL("DELETE FROM "+TABLE);
            expected=SchemaDomainCoordinatorR926.retentionOriginalRootR34(db,TABLE);
            try(SQLiteDatabase read=reader(file)){
                RetentionMigrationR34.Writer writer=(ctx,job)->{
                    if(!UNIT.equals(ctx.operation)){atomic(db,job);return;}
                    long left=ctx.deadlineMonoMs-SystemClock.elapsedRealtime();
                    assertTrue(left>0&&left<=250);
                    db.execSQL("INSERT INTO unrelated VALUES(2)");
                    watching[0]=true;
                    try{atomic(db,job);}finally{watching[0]=false;}
                };
                var session=new RetentionMigrationR34.Session(read,writer,"busy-scan");
                assertFalse(session.step());
                assertEquals(1,number(read,COUNT));
                assertEquals(1,number(read,"SELECT next_index FROM r34_schema_unit_run"));
                assertEquals(1,number(read,"SELECT count(*) FROM unrelated"));
                int hashReads=0;
                for(String stmt:sql)if(stmt.contains(" FROM main."+TABLE+" ORDER BY "))hashReads++;
                System.out.println("R35_RETAIN_COUNT writerSql="+sql.size()+" originalScans="+hashReads+" "+session.unitTimingR344());
                assertTrue("no writer observations",sql.size()>1);
                assertEquals("original scan under writer",0,hashReads);
            }
        }
        try(SQLiteDatabase read=reader(file)){
            try(var row=read.rawQuery("SELECT original_root FROM r34_schema_unit_receipt WHERE unit_index=0",null)){
                assertTrue(row.moveToFirst());assertEquals(expected,row.getString(0));assertFalse(row.moveToNext());
            }
            assertEquals(0,number(read,"SELECT count(*) FROM "+TABLE));
        }
    }

    @Test public void emptySourceMustStillBeEmptyInsideTheWriteTransaction()throws Exception{
        inserted(false);
    }
    @Test public void uncommittedWalInsertBreaksAnEmptySourceProof()throws Exception{
        inserted(true);
    }
    private static void inserted(boolean wal)throws Exception{
        File file=File.createTempFile("inside-",".db");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            if(wal)assertTrue(db.enableWriteAheadLogging());
            seed(db);db.execSQL("DELETE FROM "+TABLE);
            try(SQLiteDatabase read=reader(file)){
                RetentionMigrationR34.Writer writer=(ctx,job)->atomic(db,w->{
                    if(UNIT.equals(ctx.operation))w.execSQL(INSERT);
                    job.run(w);
                });
                var session=new RetentionMigrationR34.Session(read,writer,"same-transaction");
                DatabaseCoordinator.SchemaPendingR31 pending=assertThrows(DatabaseCoordinator.SchemaPendingR31.class,session::step);
                assertTrue(pending.toString().contains("WAIT_PREPARED_PROOF"));
                assertEquals(0,number(read,COUNT));
                assertEquals(0,number(read,"SELECT next_index FROM r34_schema_unit_run"));
                assertEquals(0,number(read,"SELECT count(*) FROM "+TABLE));
                assertEquals(0,number(read,"SELECT count(*) FROM sqlite_master WHERE name='r30_keep_"+TABLE+"'"));
            }
        }
    }
    private static class Rollback extends RuntimeException {}

    private static void finish(SQLiteDatabase read,SQLiteDatabase writer,String owner)throws Exception{
        RetentionMigrationR34.Writer w=(ctx,job)->atomic(writer,job);
        RetentionMigrationR34.Session session=new RetentionMigrationR34.Session(read,w,owner);
        for(int i=0;i<200;i++){
            if(session.step())return;
        }
        fail("migration stalled");
    }

    private static String only(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery(sql,null)){
            assertTrue(c.moveToFirst());String v=c.getString(0);assertFalse(c.moveToNext());return v;
        }
    }

    @Test public void preserveAllUnitReceiptsAcrossRollbackReopenAndRevalidation()throws Exception{
        File file=File.createTempFile("ownership-",".db");
        int units=SchemaUnitPlanR34.PROTECTED_TABLES_095.size();
        assertEquals(58,units);
        String first,source;
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            assertTrue(db.enableWriteAheadLogging());
            atomic(db,w->{RuntimeSchemaR26.ensure(w);SchemaR27.ensure(w);});
            db.execSQL(INSERT);
            source=SchemaDomainCoordinatorR926.retentionOriginalRootR34(db,TABLE);
            try(SQLiteDatabase read=reader(file)){
                int[] n={0};
                var session=new RetentionMigrationR34.Session(read,(ctx,job)->atomic(db,w->{
                    job.run(w);if(UNIT.equals(ctx.operation)&&++n[0]==2)throw new Rollback();
                }),"first");
                assertFalse(session.step());
                first=only(read,"SELECT payload_hash FROM r34_schema_unit_receipt");
                assertThrows(Rollback.class,session::step);
                assertEquals(1,number(read,COUNT));
                assertEquals(1,number(read,"SELECT next_index FROM r34_schema_unit_run"));
            }
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            assertTrue(db.enableWriteAheadLogging());
            try(SQLiteDatabase read=reader(file)){
                finish(read,db,"second");
                assertEquals(2L*units,number(read,COUNT));
                assertEquals(units,number(read,"SELECT count(DISTINCT source_table) FROM r34_schema_unit_receipt WHERE phase='VERIFY'"));
                assertEquals("DONE",only(read,"SELECT phase FROM r34_schema_unit_run"));
                String plan=only(read,"SELECT plan_hash FROM r34_schema_unit_run");
                atomic(db,w->RetentionMigrationR34.sealRuntimeBase(w,plan));
                assertTrue(RetentionMigrationR34.runtimeBaseCurrent(read));
                db.execSQL("CREATE TABLE later_research(key TEXT PRIMARY KEY)");
                assertFalse(RetentionMigrationR34.runtimeBaseCurrent(read));
                finish(read,db,"third");
                assertEquals(3L*units,number(read,COUNT));
                assertEquals(units,number(read,COUNT+" WHERE phase='INSTALL'"));
                assertEquals(first,only(read,"SELECT payload_hash FROM r34_schema_unit_receipt WHERE phase='INSTALL' AND unit_index=0"));
                assertEquals(source,SchemaDomainCoordinatorR926.retentionOriginalRootR34(read,TABLE));
                assertEquals(3,number(read,COUNT+" WHERE unit_index=0 AND original_root='"+source+"'"));
                atomic(db,w->RetentionMigrationR34.sealRuntimeBase(w,plan));
                assertTrue(RetentionMigrationR34.runtimeBaseCurrent(read));
                assertEquals("ok",only(read,"PRAGMA integrity_check"));
            }
        }
    }
}
