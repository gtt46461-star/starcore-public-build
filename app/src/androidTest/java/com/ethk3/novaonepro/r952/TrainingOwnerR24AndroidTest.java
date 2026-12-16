package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Independent recovery exercise on a copy of one interrupted engineering
 * scenario. No clock adjustment. Per-turn CP11 time budgets stay unchanged.
 * These results never discharge the original two wall-clock tests. */
@RunWith(AndroidJUnit4.class)
public final class TrainingOwnerR24AndroidTest {
    private static final String Q=ResearchTaskQueueR967.TABLE;
    static String read(SQLiteDatabase db,String sql,String...args){
        try(Cursor c=db.rawQuery(sql,args)){if(!c.moveToFirst())return "";return c.getString(0);}
    }
    @Test public void resumeFixedRegistrationAndReadFrozenArtifact(){exercise(false,850);}
    @Test public void resumeLinearRegistrationAndReadFrozenArtifact(){exercise(true,1700);}
    // Separate slow-machine functional controls. Do not use these to
    // claim the two ordinary budgets above, Android latency or a real win.
    @Test public void slowMachineFixedFunctionalControl(){exercise(false,8000);}
    @Test public void slowMachineLinearFunctionalControl(){exercise(true,8000);}
    /** The source is a disposable copy of a prior successful, closed
     * engineering run. Do not create, replace or inject the learner here. */
    @Test public void reopenLearnedAndExerciseOriginalShadowCycle() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            org.junit.Assume.assumeTrue(app.getPackageName().endsWith(".inspection")
                    &&app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
            DbStore store=R343TrainingNativeTest.open(app);
            try{
                SQLiteDatabase db=store.readable();
                org.junit.Assume.assumeTrue("1050".equals(read(db,"SELECT count(*) FROM draws"))
                        &&AtomCatalogImportCP12.completeCP12(db));
                HistoryContinuationR24AndroidTest.verify(db,1050,1050);
                String learner;
                try(Cursor row=db.rawQuery("SELECT f.candidate,f.model,f.receipt,u.frozen,f.gradient_steps,f.selected_steps,"
                        +"f.validation_n,f.weights_changed,a.model_payload,g.future_n,g.may_create_real,u.applied_issue"
                        +" FROM "+ModernFamilyFactoryCP12.CREATION+" c JOIN r952_candidate g ON g.candidate_id=c.candidate_id"
                        +" JOIN r24_fit_evidence f ON f.candidate=g.candidate_id AND f.kind='SOFTMAX_LINEAR' AND f.role='DEVELOPMENT'"
                        +" JOIN r952_artifact a ON a.candidate_id=g.candidate_id AND a.artifact_hash=f.artifact AND a.payload_hash=f.model"
                        +" JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash AND d.receipt_hash=f.receipt"
                        +" JOIN r24_fit_use u ON u.artifact=f.artifact AND u.model=f.model JOIN "+ResearchEvaluationRunR967.EVAL
                        +" e ON e.candidate_id=u.frozen AND e.source_artifact=f.artifact AND e.model_hash=u.model"
                        +" WHERE c.family='LINEAR' AND c.state='REGISTERED'",null)){
                    checks.require(row.moveToFirst(),"Original completed LINEAR is required before shadow work");
                    learner=row.getString(0);
                    checks.equal(row.getString(1),CandidateCompilerR952.Model.parse(row.getString(8)).hash(),"Model readback");
                    checks.require(row.getLong(4)>0&&row.getLong(5)>0&&row.getInt(7)==1,"Nonzero gradient and selected updates");
                    checks.equal(120,row.getInt(6),"Validation remains isolated");
                    checks.require(row.getInt(9)==0&&row.getInt(10)==0&&row.isNull(11),"No previous authority or predraw");
                    checks.record("learner",learner);
                    checks.record("modelHash",row.getString(1));
                    checks.record("developmentReceipt",row.getString(2));
                    checks.record("developmentEvaluation",row.getString(3));
                    checks.require(!row.moveToNext(),"Isolated candidate");
                }
                checks.equal("2",read(db,"SELECT count(DISTINCT kind) FROM "+Q+" WHERE candidate_id=? AND status='COMPLETED'"
                        +" AND kind IN('TRAIN_CANDIDATE','FREEZE_CANDIDATE')",learner),"Original owner completed both tasks");
                checks.equal("0",read(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER),"Clean engineering scope");
                R343TrainingNativeTest.verifyRollingAfterOwnedSettlement(store,learner,checks);
                checks.record("rollingFirstUse",ShadowCycleAndroidTest.consumeRollingR24(store,learner));
                checks.equal("0",read(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER),"No real settlement");
                R343TrainingNativeTest.database(checks,store.readable(),store.getLatestDrawIssue());
            }finally{store.close();}
        });
    }
    private static void exercise(boolean linear,int budget){
        Log.i("R24_OWNER_TEST","control="+(budget==8000)+" linear="+linear+" sliceMs="+budget);
        Context app=ApplicationProvider.getApplicationContext();
        org.junit.Assume.assumeTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        DbStore store=R343TrainingNativeTest.open(app);
        String candidate;
        try{
            SQLiteDatabase db=store.readable();
            int n=linear?1050:520;
            org.junit.Assume.assumeTrue(Integer.toString(n).equals(read(db,"SELECT count(*) FROM draws"))
                    &&AtomCatalogImportCP12.completeCP12(db));
            HistoryContinuationR24AndroidTest.verify(db,n,n);
            assertEquals("0",read(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER));
            String family=linear?"LINEAR":"FREQUENCY";
            candidate=read(db,"SELECT candidate_id FROM "+Q+" WHERE kind='TRAIN_CANDIDATE' AND candidate_id LIKE 'CP12-FAMILY-%'");
            if(candidate.isEmpty()){
                assertEquals("0",read(db,"SELECT count(*) FROM "+ResearchEvaluationRunR967.EVAL));
                assertEquals("0",read(db,"SELECT count(*) FROM r952_artifact"));
                if(linear){
                    for(int page=0;page<4;page++){
                        R344B05CheckpointNativeTest.drainWriter(store);
                        SettlementTaskStoreR36.terminalizeAuditedNoPredrawBacklog(store,500);
                    }
                    assertEquals("0",read(db,"SELECT count(*) FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+
                            " WHERE status<>'NO_PREDRAW_CANONICAL_TERMINAL'"));
                }
                R344B05CheckpointNativeTest.drainWriter(store);
                assertEquals("FAMILY_YIELD_TIME_BUDGET",ModernFamilyFactoryCP12.maintain(store,System.nanoTime()-1L));
                String task="";
                for(int turn=0;turn<6&&!task.matches("[0-9a-f]{64}");turn++){
                    // Same isolated slot selection as the original linear test.
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_TEST_LINEAR_SLOT",w->{
                        w.execSQL("UPDATE "+ModernFamilyFactoryCP12.WHEEL+" SET next_family=? WHERE singleton=1",
                                new Object[]{CandidateAstR952.Family.valueOf(family).ordinal()});return null;});
                    task=ModernFamilyFactoryCP12.maintain(store,System.nanoTime()+12_000_000_000L);
                    Log.i("R24_OWNER_TEST",family+" turn="+turn+" result="+task);
                    if(!task.matches("[0-9a-f]{64}"))SystemClock.sleep(5100);
                }
                assertTrue(task,task.matches("[0-9a-f]{64}"));
                candidate=read(db,"SELECT candidate_id FROM "+Q+" WHERE kind='TRAIN_CANDIDATE' AND task_id=?",task);
            }
            assertFalse(candidate.isEmpty());
            assertEquals(family,read(db,"SELECT family FROM "+ModernFamilyFactoryCP12.CREATION+
                    " WHERE candidate_id=? AND state='REGISTERED'",candidate));
            long end=SystemClock.elapsedRealtime()+1_500_000L;
            String last="";
            for(int i=0;SystemClock.elapsedRealtime()<end;i++){
                R344B05CheckpointNativeTest.drainWriter(store);
                ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(budget);
                try{ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,System.nanoTime()+budget*1_000_000L);}
                catch(ResearchWorkBudgetR927.Yield expected){}
                catch(DatabaseCoordinator.WriteRejectedR31 e){if(!ModernSeedFactoryCP12.retryableTurnR24(e))throw e;}
                finally{ResearchWorkBudgetR927.leave(scope);}
                last=read(db,"SELECT group_concat(kind||'|'||status||'|'||cursor||'|'||last_error) FROM "+Q+
                        " WHERE candidate_id=? AND kind IN('TRAIN_CANDIDATE','FREEZE_CANDIDATE')",candidate);
                assertNotNull(last);
                if(i%10==0){
                    Log.i("R24_OWNER_TEST","turn="+i+" "+last);
                    Log.i("R24_REVIEW_TEST","turn="+i+" "+FeatureProofR24.statistics());
                }
                assertFalse(last,last.contains("FAILED_TERMINAL"));
                if(last.contains("FREEZE_CANDIDATE|COMPLETED"))break;
                SystemClock.sleep(260);
            }
            assertTrue(last,last.contains("TRAIN_CANDIDATE|COMPLETED")&&last.contains("FREEZE_CANDIDATE|COMPLETED"));
        }finally{store.close();}
        DbStore reopened=R343TrainingNativeTest.open(app);
        try{
            SQLiteDatabase db=reopened.readable();
            try(Cursor c=db.rawQuery("SELECT a.model_payload,a.payload_hash,d.receipt_json,f.kind,f.gradient_steps,"
                    +"f.validation_n,f.weights_changed,f.selected_steps,g.future_n,g.may_create_real,u.applied_issue"
                    +" FROM r952_candidate g JOIN r952_artifact a ON a.candidate_id=g.candidate_id"
                    +" JOIN research_development_receipt_v2 d ON d.artifact_hash=a.artifact_hash"
                    +" JOIN r24_fit_evidence f ON f.artifact=a.artifact_hash AND f.receipt=d.receipt_hash AND f.model=a.payload_hash"
                    +" JOIN r24_fit_use u ON u.artifact=f.artifact AND u.model=f.model JOIN "+ResearchEvaluationRunR967.EVAL+
                    " e ON e.candidate_id=u.frozen AND e.source_artifact=f.artifact AND e.model_hash=u.model"
                    +" WHERE f.candidate=? AND f.role='DEVELOPMENT'",new String[]{candidate})){
                assertTrue(c.moveToFirst());
                assertEquals(c.getString(1),CandidateCompilerR952.Model.parse(c.getString(0)).hash());
                assertEquals(linear?"SOFTMAX_LINEAR":"FIXED_GRAPH",c.getString(3));assertEquals(120,c.getInt(5));
                assertEquals(linear,c.getLong(4)>0);assertEquals(linear,c.getLong(7)>0);
                assertEquals(linear,c.getInt(6)==1);assertEquals(0,c.getInt(8));assertEquals(0,c.getInt(9));
                assertTrue(c.isNull(10));
                if("com.starcore.research.r13.inspection".equals(app.getPackageName())){
                    ResearchBootstrapR24AndroidTest.requireOfflineInspection();
                    Log.i("R24_OWNER_TEST","reopened="+c.getString(3)+" hash="+c.getString(1)
                            +" gradient="+c.getInt(4)+" validation="+c.getInt(5)
                            +" changed="+c.getInt(6)+" selected="+c.getInt(7)
                            +" future="+c.getInt(8)+" formal="+c.getInt(9));
                }
                assertFalse(c.moveToNext());
            }
            assertEquals("0",read(db,"SELECT count(*) FROM "+DbHelper.TABLE_REAL_TRADE_LEDGER));
        }finally{reopened.close();}
    }
}
