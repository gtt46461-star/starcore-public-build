package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbStore;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class LegacyCache35Test {
    public static void prepare(SQLiteDatabase db){
        db.beginTransaction();
        try{
            RuntimeSchemaR26.ensure(db);
            SchemaR27.ensure(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public static void commit(SQLiteDatabase db)throws Exception{
        var original=ChartCacheR27.build(db,null);
        assertTrue(original.ops.size()>=16);
        publish(db,original);
    }
    private static void publish(SQLiteDatabase db,ResearchWriteQueueR27.Batch work)throws Exception{
        db.beginTransaction();
        try{
            ResearchWriteQueueR27.execute(db,work,"CHART_CACHE");
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private static void stale(SQLiteDatabase db,ResearchWriteQueueR27.Batch work,String expected){
        var rejected=assertThrows(IllegalStateException.class,()->publish(db,work));
        assertEquals("R27_WRITE_PRECONDITION:CHART_CACHE",rejected.getMessage());
        assertEquals(expected,DatabaseCoordinator.failureCategoryR31(rejected));
    }
    @Test public void chartBatchCannotBeRelabelledDuringPublication()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE draws(issue TEXT,dirty INTEGER,_id INTEGER,open_time INTEGER,first_seen_at INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
            prepare(db);
            db.execSQL("INSERT INTO draws(issue,dirty) VALUES('202611270001',0)");
            commit(db);
            var delayed=ChartCacheR27.build(db,null);
            var captured=new ChartCacheR27.Window(db);
            var prior=Collections.singletonMap("latestIssue","202611270001");
            captured.requireSnapshot(db,prior);
            for(Map<String,String> invalid:Arrays.asList(Collections.<String,String>emptyMap(),
                    Collections.singletonMap("latestIssue","202611270000"))){
                var failed=assertThrows(IllegalStateException.class,()->captured.requireSnapshot(db,invalid));
                assertTrue(FailureDispositionR31.classify(failed).consumesFaultBudget());
            }
            db.execSQL("INSERT INTO draws(issue,dirty) VALUES('202611270002',0)");
            var moved=assertThrows(IllegalStateException.class,()->captured.requireSnapshot(db,prior));
            var disposition=FailureDispositionR31.classify(moved);
            assertEquals("NOT_SUBMITTED",disposition.commitOutcome);
            assertEquals(FailureDispositionR31.Disposition.DEPENDENCY,disposition.disposition);
            commit(db);
            stale(db,delayed,"DEPENDENCY");
            try(var c=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE key='panel'",null)){
                assertEquals(14,c.getCount());
                while(c.moveToNext())assertEquals("202611270002",((Map<?,?>)JsonR27.parse(c.getString(0))).get("sourceIssue"));
            }
            var sameCalendar=ChartCacheR27.build(db,null);
            commit(db);
            stale(db,sameCalendar,"DEPENDENCY");
            var abort=ChartCacheR27.build(db,null);
            abort.guardAfter(writer->-1);
            var beforeRetry=ChartCacheR27.build(db,null);
            stale(db,abort,"BUG");
            publish(db,beforeRetry); // proves rollback of the snapshot, including its row id
            stale(db,beforeRetry,"DEPENDENCY");
        }
    }
    private static ResearchWriteQueueR27.ImmutableBatch freeze(ResearchWriteQueueR27.Batch batch){
        String key=StatsR27.sha256(UUID.randomUUID().toString());
        return batch.prepareR31("CHART_CACHE",key,"r27-chart-cache","synthetic-chart-race",1,
                StatsR27.sha256("synthetic:"+key),0,"CHART_TEST_R35");
    }
    private static void submit(DbStore store,ResearchWriteQueueR27.ImmutableBatch batch) {
        var context=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R27_CHART_CACHE")
                .withWorkload(batch.opCount,batch.bindBytes,batch.opCount,0,false);
        store.coordinatorForResearchR952().runIdempotentAtomicWriteR31(context,batch.identityR31,db->{
            ResearchWriteQueueR27.execute(db,batch,batch.operation);return 0;
        },0);
    }
    private static long count(SQLiteDatabase db,String sql){
        return android.database.DatabaseUtils.longForQuery(db,sql,null);
    }
    @Test public void replacedSnapshotWaitsForFreshInputWithoutSpendingTheFaultBudget()throws Exception{
        var app=new R26RuntimeDeviceTest.Sandbox(ApplicationProvider.getApplicationContext());
        DbStore store=new DbStore(app);
        String commits="SELECT count(*) FROM r31_commit_receipt WHERE task_id='r27-chart-cache'";
        String anchor="SELECT rowid FROM r27_chart_cache WHERE panel_id='r30-charts' AND key='snapshot'";
        try{
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                    DatabaseCoordinator.WriteClass.MIGRATION,"R31_TEST_SCHEMA"),db->{
                RuntimeSchemaR26.ensure(db);SchemaR27.ensure(db);return 0;
            });
            var db=store.readable();
            var delayed=freeze(ChartCacheR27.build(db,null));
            var won=freeze(ChartCacheR27.build(db,null));
            submit(store,won);
            long original=count(db,anchor);
            assertEquals(1,count(db,commits));
            var rejected=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,()->submit(store,delayed));
            assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,rejected.commitOutcome);
            assertEquals("R27_WRITE_PRECONDITION:CHART_CACHE",rejected.getCause().getMessage());
            assertEquals(original,count(db,anchor));assertEquals(1,count(db,commits));
            var decision=FailureDispositionR31.classify(rejected);
            System.out.println("R35_CHART_RACE "+rejected+" disposition="+decision.disposition+" receipts="+count(db,commits));
            assertEquals(FailureDispositionR31.Disposition.DEPENDENCY,decision.disposition);
            assertFalse(decision.consumesFaultBudget());
            assertFalse(ResearchWriteQueueR27.writerBusy(rejected));
            // A failing final guard is not a changed source, even when the operation and message match.
            var corrupt=ChartCacheR27.build(db,null);
            corrupt.guardAfter(writer->-1);
            var refused=assertThrows(DatabaseCoordinator.WriteRejectedR31.class,()->submit(store,freeze(corrupt)));
            assertEquals(DatabaseCoordinator.CommitOutcome.ROLLED_BACK,refused.commitOutcome);
            assertEquals("R27_WRITE_PRECONDITION:CHART_CACHE",refused.getCause().getMessage());
            assertTrue(FailureDispositionR31.classify(refused).consumesFaultBudget());
            assertEquals(original,count(db,anchor));assertEquals(1,count(db,commits));
            var rebuilt=freeze(ChartCacheR27.build(db,null));
            submit(store,rebuilt);
            long current=count(db,anchor);
            assertNotEquals(original,current);
            submit(store,rebuilt);
            assertEquals(current,count(db,anchor));assertEquals(2,count(db,commits));
            assertEquals(14,count(db,"SELECT count(*) FROM r27_chart_cache WHERE key='panel'"));
        }finally{store.close();R26RuntimeDeviceTest.remove(app.root);}
    }
}
