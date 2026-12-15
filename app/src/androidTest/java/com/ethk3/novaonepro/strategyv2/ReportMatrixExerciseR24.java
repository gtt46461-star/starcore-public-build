package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.provider.Settings;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static org.junit.Assert.*;

/** Offline test workload, only in the instrumentation APK. There are no draw, qualification
 * or action writes. Its two numerical tensors are independently rebuilt from the test seed. */
public final class ReportMatrixExerciseR24 {
    private ReportMatrixExerciseR24() {}
    private static final String[] KINDS={"NUMBER_POSITION_COMPATIBILITY","CROSS_POSITION_FLOW"};

    static ReplayDatasetR27 inputs() {
        long start=TargetIssueResolver.sequenceOrdinalSU1("202611220001");
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<1200;i++){
            String digest=StatsR27.sha256("REPORT_MATRIX_CONTROL_R24|"+i);
            List<Integer> order=new ArrayList<>();
            for(int k=0;k<10;k++) order.add(k);
            order.sort(Comparator.comparingInt(k->Integer.parseInt(digest.substring(4*k,4*k+4),16)));
            int[] numbers=new int[10];
            for(int k=0;k<10;k++) numbers[k]=1+order.get(k);
            long ordinal=start+i;
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal),ordinal,numbers));
        }
        ReplayDatasetR27 data=ReplayDatasetR27.of(rows);
        assertEquals(1200,data.size());
        assertEquals(0,data.rejectedRows);
        return data;
    }

    public static void beforeExport(Context app,DbStore store,long migrationDeadline)throws Exception{
        assertEquals("com.starcore.research.r13.inspection",app.getPackageName());
        assertEquals(1,Settings.Global.getInt(app.getContentResolver(),Settings.Global.AIRPLANE_MODE_ON,0));
        DatabaseCoordinator.WriteContext migration=DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION,"R26_RUNTIME_SCHEMA");
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration,db->{
            RuntimeSchemaR26.ensure(db);
            SchemaR27.ensure(db);
            return 0;
        });
        ReplayDatasetR27 data=inputs();
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            for(String kind:KINDS){
                MatrixResearchR30R1.OutcomeR31 result=MatrixResearchR30R1.produceOrdinary(
                        kind,ctx,Collections.emptyList(),24L,store.readable(),null);
                assertEquals(result.reason,MatrixResearchR30R1.StatusR31.PRODUCED,result.status);
                MatrixTensorR30R1.Tensor t=result.tensor;
                assertEquals("202611221200",t.throughIssue);
                assertEquals("202611221201",t.targetIssue);
                assertEquals(kind.equals(KINDS[0])?100:400,t.presentCells);
                long now=System.currentTimeMillis();
                // A duplicate retry must not count a second observation.
                for(int attempt=0;attempt<2;attempt++){
                    writeSnapshot(store,t,now,migrationDeadline);
                    read(store.readable(),t);
                }
            }
        }
    }

    private static final String PUT="R930_MATRIX_SNAPSHOT_PUT";

    static boolean backlog(DatabaseCoordinator.WriteRejectedR31 rejected,long elapsed,long deadline){
        Throwable cause=rejected.getCause();
        return elapsed>=0&&elapsed<deadline&&PUT.equals(rejected.operation)
                &&"RESOURCE_QUEUE".equals(rejected.category)&&"ADMISSION".equals(rejected.phase)
                &&rejected.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                &&cause instanceof IllegalStateException
                &&"R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN".equals(cause.getMessage());
    }

    // The provider test has no normal fetch loop. Give the existing durable fault drainer its
    // turn, with the same writer, priorities and migration deadline. Never replay a work body
    // that might have committed. The two intentional duplicate writes above are checked separately.
    private static void writeSnapshot(DbStore store,MatrixTensorR30R1.Tensor tensor,long now,long deadline)
            throws InterruptedException{
        int deferred=0;
        for(;;){
            if(android.os.SystemClock.elapsedRealtime()>=deadline)
                throw new AssertionError("R24_MATRIX_ADMISSION_DEADLINE "+tensor.kind+" "+deferred);
            ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
            MatrixTensorR30R1.append(batch,tensor,now);
            try{
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(PUT,db->{
                    ResearchWriteQueueR27.execute(db,batch,"R24_ISOLATED_MATRIX_DELIVERY");
                    return 1;
                });
                return;
            }catch(DatabaseCoordinator.WriteRejectedR31 rejected){
                if(!backlog(rejected,android.os.SystemClock.elapsedRealtime(),deadline))throw rejected;
                android.util.Log.i("R24MatrixAdmission",tensor.kind+" durable drain "+(++deferred));
                WriterHoldFaultsR31.drainControlSliceR32(store);
                long remaining=deadline-android.os.SystemClock.elapsedRealtime();
                if(remaining<=0)throw rejected;
                Thread.sleep(Math.min(500L,remaining));
            }
        }
    }

    private static void read(SQLiteDatabase db,MatrixTensorR30R1.Tensor t){
        try(Cursor c=db.rawQuery("SELECT s.payload_json,m.num,m.den,m.used,m.build_id"
                +" FROM research_matrix_snapshot_r930 s JOIN r344_capability_meter m"
                +" ON m.capability='MATRIX:R930:'||s.kind AND m.lane='M_TYPED'"
                +" WHERE s.matrix_hash=? AND s.kind=?",new String[]{t.hash,t.kind})){
            assertTrue(t.kind,c.moveToFirst());
            assertEquals(t.payload,c.getString(0));
            assertEquals(1,c.getLong(1));assertEquals(1,c.getLong(2));
            assertEquals(0,c.getLong(3));
            assertEquals(CapabilityMeterR24.BUILD,c.getString(4));
            assertFalse(c.moveToNext());
        }
    }
}
