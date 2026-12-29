package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.SystemClock;
import com.ethk3.novaonepro.LiveResearchDiagnosisOrchestrator.StageArtifact;
import com.ethk3.novaonepro.LiveResearchDiagnosisOrchestrator.Status;
import java.io.File;
import org.junit.Test;

import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.CanonicalReplay35Test.JOB;
import static com.ethk3.novaonepro.HistoryContract35Test.TARGET;
import static org.junit.Assert.*;

/** Only the isolated inspection lane is writable. Both readers use the same unmodified
 * production collector and a separate read-only handle for the report. */
public final class ActionReportReceipt35AndroidTest {
    private static final String ACTION=V51Repository.ACTION_SPACE;
    private static final String NUMBER=V51Repository.NUMBER;

    @Test public void bothReadersRejectChangedRowsEvenWithAllTwelveHundredActions() throws Exception {
        DbStore store=DeferredFlow35AndroidTest.store("reportreceipt");
        try {
            var db=store.readable();
            var original=SurfaceReplay35Test.original(false);
            byte[] body=DeferredEvidenceSnapshotR36.encode(original);
            String digest=DeferredEvidenceSnapshotR36.sha256(body);
            var writer=store.coordinatorR36();
            writer.runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                    DatabaseCoordinator.WriteClass.MIGRATION,"R35_REPORT_SURFACE_FIXTURE"),w->{
                Batch34SchemaR930.ensure(w);
                CanonicalReplay35Test.enqueue(w,original.header(),body,digest);
                return true;
            });
            long deadline=SystemClock.elapsedRealtime()+600000L;
            while (!"COMPLETED".equals(DeferredEvidenceWriterR36.statusForTarget(store,TARGET))) {
                var result=DeferredEvidenceWriterR36.writeOne(store,TARGET,"report-readback");
                if (!result.success) {
                    assertEquals("YIELD_WRITER_DRAIN",result.status);
                    SystemClock.sleep(100);
                }
                assertTrue(SystemClock.elapsedRealtime()<deadline);
            }
            expect(store, Status.PASS, "VERIFIED_100_1200_FULL");
            RealtimePressureGateR811.beginSettlement();
            try {
                expect(store, Status.RETEST_REQUIRED, "LIVE_RETRY");
            } finally {
                RealtimePressureGateR811.endSettlement();
            }
            change(store,"UPDATE "+ACTION+" SET hit_label=1 WHERE rank_no=1111");
            expect(store, Status.PASS, "VERIFIED_100_1200_FULL");
            change(store,"UPDATE "+JOB+" SET status='PENDING'");
            expect(store,Status.RETEST_REQUIRED,"NOT_REPLAYED");
            change(store,"UPDATE "+JOB+" SET status='COMPLETED', next_action_ordinal=1199");
            expect(store,Status.FAIL,"FULL_RECEIPT");
            change(store,"UPDATE "+JOB+" SET next_action_ordinal=1200");
            change(store,"UPDATE "+JOB+" SET snapshot_blob=zeroblob(96)");
            expect(store,Status.FAIL,"ORIGINAL");
            change(store,"UPDATE "+JOB+" SET snapshot_blob=?",body);
            double probability=scalar(db,"SELECT number_p FROM "+NUMBER+" WHERE position=10 AND number=9");
            change(store,"UPDATE "+NUMBER+" SET number_p=number_p+0.1 WHERE position=10 AND number=9");
            expect(store,Status.FAIL,"NUMBER_98");
            change(store,"UPDATE "+NUMBER+" SET number_p=? WHERE position=10 AND number=9",probability);
            double score=scalar(db,"SELECT rank_score FROM "+ACTION+" WHERE rank_no=1199");
            change(store,"UPDATE "+ACTION+" SET rank_score=rank_score+0.375 WHERE rank_no=1199");
            expect(store,Status.FAIL,"ACTION");
            change(store,"UPDATE "+ACTION+" SET rank_score=? WHERE rank_no=1199",score);
            expect(store,Status.PASS,"VERIFIED_100_1200_FULL");
            assertEquals(digest,DeferredEvidenceSnapshotR36.sha256(DeferredFlow35AndroidTest.readBody(db)));
            assertEquals("0",text(db,"SELECT count(*) FROM trades"));
            assertEquals("1",text(db,"SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+
                    " WHERE event_type='FULL' AND stage='FULL_EVIDENCE_COMPLETED'"));
        } finally {
            store.close();
        }
    }

    private static void change(DbStore store,String sql,Object... values){
        store.coordinatorR36().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION,"R35_REPORT_SURFACE_MUTATION"),db->{
            db.execSQL(sql,values);
            assertEquals("1",text(db,"SELECT changes()"));
            return true;
        });
    }

    private static double scalar(SQLiteDatabase db,String sql){
        try(var c=db.rawQuery(sql,null)){
            assertTrue(c.moveToFirst());
            return c.getDouble(0);
        }
    }

    private static void expect(DbStore store,Status status,String reason)throws Exception{
        var db=store.readable();
        assertEquals("1200",text(db,"SELECT count(*) FROM "+ACTION));
        assertEquals("100",text(db,"SELECT count(*) FROM "+NUMBER));
        var service=new LiveResearchDiagnosisOrchestrator();
        Class<?> type=Class.forName(LiveResearchDiagnosisOrchestrator.class.getName()+"$DiagnosisContext");
        var ctor=type.getDeclaredConstructor(long.class,String.class,ModelEffectivenessAnalyzerR35.Analysis.class,
                RuntimeHealthLedgerR36.BusinessTruth.class);
        ctor.setAccessible(true);
        var ctx=ctor.newInstance(1798188426620L,TARGET,null,null);
        var live=service.getClass().getDeclaredMethod("collectActionSpace",DbStore.class,type);
        live.setAccessible(true);
        var a=(StageArtifact)live.invoke(service,store,ctx);
        File source=new File(db.getPath());
        try(var read=SQLiteDatabase.openDatabase(source.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                var report=new ReportReadContextCP4(read,"isolated",ReportArchiveCP4.hash(source),1798188426620L,
                        new ReportReadContextCP4.RuntimeObservationCP4("{}"),
                        new ReportReadContextCP4.SourceManifestCP4("{}"),new CancellationSignal(),3L<<20)){
            var method=service.getClass().getDeclaredMethod("collectActionSpaceSnapshotCP4",
                    ReportReadContextCP4.class,ReportReadContextCP4.class,type);
            method.setAccessible(true);
            var b=(StageArtifact)method.invoke(service,report,report,ctx);
            System.out.println("R35_ACTION_REPORT live="+a.status+" pinned="+b.status+" detail="+b.detail);
            assertEquals(a.detail,status,a.status);
            assertEquals(b.detail,status,b.status);
            assertTrue(a.detail,a.detail.contains(reason));
            assertTrue(b.detail,b.detail.contains(reason));
        }
    }
}
