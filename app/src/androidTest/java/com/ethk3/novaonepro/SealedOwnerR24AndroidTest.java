package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.R30DecisionChainAndroidTest.*;

/** Accelerated, isolated synthetic calendar for the original SU1 writer.
 * Evidence of executable paths only. It cannot contribute to a live statistic. */
public final class SealedOwnerR24AndroidTest implements AutoCloseable {
    final Sandbox app=new Sandbox(InstrumentationRegistry.getInstrumentation().getTargetContext());
    final DbStore store=new DbStore(app);
    final SQLiteDatabase db=store.readable();
    final SealedRoundsR24 rounds;
    final SettlementEngine engine=new SettlementEngine();
    final long begin=System.currentTimeMillis();
    int completed;
    public SealedOwnerR24AndroidTest(){this(false);}
    public SealedOwnerR24AndroidTest(boolean full){
        if(full){
            long until=System.nanoTime()+2_400_000_000_000L;
            while(!ResearchSchemaCoordinatorR926.ensureToReady(store.coordinatorForResearchR952(),8))
                assertTrue(ResearchSchemaCoordinatorR926.summary(),System.nanoTime()<until);
        }
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_SEALED_SCHEMA",w->{
            RuntimeSchemaR26.ensure(w);R31FixtureSchemaOwners.installSu1WithinWriterR31(w);
            StrategySchemaSU2.ensure(w);SchemaR27.ensure(w);R30OriginalReceiptFixture.schema(w);return 0;
        });
        OriginalDecisionFixtureR24.drainAfterSchema(store);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_R24_REVIEW_CLOSED",w->{
            assertFalse(MainlineHeadSU1.selectForReview(w,System.currentTimeMillis()));
            return 0;
        });
        rounds=new SealedRoundsR24(store);
    }
    @Override public void close(){store.close();remove(app.root);}
    // Retry only a proven rollback before SQL, preserving the original
    // opening, input, candidate and outcome for this exact laboratory row.
    private void sameTurn(String op,long until,Runnable action){
        for(int attempt=1;;attempt++){
            try{action.run();return;}
            catch(DatabaseCoordinator.WriteRejectedR31 failure){
                if(!op.equals(failure.operation)||failure.commitOutcome!=DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                        ||Thread.currentThread().isInterrupted()||attempt>=4||System.currentTimeMillis()>=until)
                    throw failure;
                if(HistoryAdmissionR24.pendingWriterDrain(op,failure)){
                    // A settlement burst may fill the queue after the pre-turn check.
                    // This isolated historical producer has no service Looper. Retry
                    // its unchanged row only after an independently read-back drain.
                    if(!("SYNTHETIC_SU1_POSTOPEN".equals(op)||"SYNTHETIC_SU1_PREOPEN".equals(op))
                            || !store.recoverHistoryAdmissionR24()
                            || Thread.currentThread().isInterrupted() || System.currentTimeMillis()>=until)
                        throw failure;
                }else if(!"TEMP_TIMEOUT".equals(failure.category)
                        ||!("WAIT".equals(failure.phase)||"BEFORE_SQL".equals(failure.phase)))throw failure;
                System.out.println("R35_SEALED_RETRY "+rounds.next()+" "+op+" "+attempt+" "+failure.getMessage());
            }
        }
    }
    private void maintenance(String op,Runnable action){
        sameTurn(op,System.currentTimeMillis()+5000L,action);
    }
    void one(int turn,boolean confirm)throws Exception{
        for(int i=0;i<8&&WriterHoldFaultsR31.historyDrainDueR24();i++)
            WriterHoldFaultsR31.drainControlSliceR32(store);
        assertFalse(WriterHoldFaultsR31.deferResearch());
        String base=rounds.base(),target=TargetIssueResolver.next(base).targetIssue;
        String attempt=HashingSU1.text("LAB_ONLY_NO_BET_"+target);
        long at=System.currentTimeMillis();
        // Only this history generator compresses time. The 650 ms stress run
        // correctly failed at 202611031133 (a late freeze of 34 ms). Declare
        // a separate two-second calendar before any work for this observation.
        // No deadline moves during a turn, including retries. The actual
        // isolated decision still has a 60,000 ms interval and original limits.
        long open=at+2000;
        if(turn>=0)sameTurn("SYNTHETIC_SU1_PREOPEN",open,()->rounds.freeze(open,confirm));
        // Original owner; only a NO_BET on the controlled accelerated clocks.
        String hist=HashingSU1.fields("LAB",base,attempt);
        var commit=store.coordinatorR36().runCanonicalTransactionR36(target,attempt,open,(w,tx)->{
            long now=System.currentTimeMillis();
            var row=new CanonicalObservationWriterR36.CanonicalRecord(base,target,1,1,2,3,.3,0,
                    "SHADOW","NO_BET","MODEL_NOT_PROVEN",hist,hist,hist,
                    HashingSU1.fields(hist,attempt,"OBSERVATION"),attempt,hist,hist,hist,at,at,now,open);
            return CanonicalObservationWriterR36.insertWithinTransaction(w,tx,row).success;
        },false);
        assertTrue(target+" "+commit.code,commit.success&&commit.value);
        long wait;
        while((wait=open-System.currentTimeMillis())>0)Thread.sleep(wait);
        Models.Draw draw=rounds.generateAfterOpening(open,turn);
        assertEquals(target,draw.issue);
        assertEquals(1,store.saveDraws(Collections.singletonList(draw)));
        var report=engine.settleAfterDrawSaved(store,draw);
        var paid=SettlementTaskStoreR36.terminal(store,target);
        assertNotNull(report.detail,paid);
        assertEquals(report.detail+" "+paid.error,"COMPLETED",paid.status);
        sameTurn("SYNTHETIC_SU1_POSTOPEN",open+5000L,()->rounds.accept(draw,paid,confirm,turn>=0));
        if(++completed<=4||completed%128==0)System.out.println("R24_SYNTHETIC_SU1 "+
                completed+" "+target+" "+(System.currentTimeMillis()-begin)+" ms db="+
                count(db,"PRAGMA page_count")+" pages");
    }
    public void trial(int n)throws Exception{
        while(rounds.next()<rounds.first())one(-1,false);
        for(int i=0;i<n;i++)one(i,false);
        assertEquals(n,count(db,"SELECT count(*) FROM su1_live_shadow WHERE hit IS NOT NULL"));
        assertEquals(0,count(db,"SELECT count(*) FROM trades"));
        System.out.println("R24_SYNTHETIC_SU1_TRIAL "+n+" REAL=0");
    }

    private void seal()throws Exception{
        long first=rounds.first();
        while(rounds.next()<first)one(-1,false);
        assertEquals(first,rounds.next());
        for(int i=0;i<1440;i++){
            if(i==1439){
                maintenance("SU1_OPEN_PRESELECTED_SEALED",()->SealedPlannerSU1.maintain(store));
                assertEquals("0",rounds.text("SELECT count(*) FROM su1_sealed_result s JOIN su1_sealed_plan p "+
                        "ON p.campaign_id=s.plan_campaign WHERE p.strategy_id=?",rounds.candidate));
            }
            one(i,false);
        }
        maintenance("SU1_OPEN_PRESELECTED_SEALED",()->SealedPlannerSU1.maintain(store));
        assertEquals("PASS_SCREEN",rounds.text("SELECT eligibility FROM su1_sealed_result s JOIN su1_sealed_plan p "+
                "ON p.campaign_id=s.plan_campaign WHERE p.strategy_id=?",rounds.candidate));
        assertEquals(0,count(db,"SELECT count(*) FROM trades"));
        maintenance("SU1_OPEN_PRESELECTED_SEALED",()->SealedPlannerSU1.maintain(store));
        assertEquals("1",rounds.text("SELECT count(*) FROM su1_sealed_result s JOIN su1_sealed_plan p "+
                "ON p.campaign_id=s.plan_campaign WHERE p.strategy_id=?",rounds.candidate));
        System.out.println("R24_SYNTHETIC_SCREEN originalRows=1440 trades=0");
    }
    public void screen()throws Exception{
        String original=rounds.candidate;
        seal();
        maintenance("SU1_FIXED_CALIBRATION",()->CalibrationPipelineSU1.maintain(store));
        assertEquals(1,count(db,"SELECT count(*) FROM su1_calibration_attempt"));
        rounds.candidate=rounds.text("SELECT calibrated_strategy FROM su1_calibration_attempt WHERE source_strategy=?",original);
        assertNotEquals(original,rounds.candidate);
        assertEquals(0,count(db,"SELECT count(*) FROM su1_evidence_look"));
        assertEquals(0,count(db,"SELECT count(*) FROM su1_certificate"));
        assertEquals(0,count(db,"SELECT count(*) FROM su1_eval_cohort"));
        assertEquals("FROZEN",rounds.text("SELECT calibration_state FROM su1_strategy_version WHERE strategy_id=?",rounds.candidate));
        maintenance("SU1_FIXED_CALIBRATION",()->CalibrationPipelineSU1.maintain(store));
        assertEquals(1,count(db,"SELECT count(*) FROM su1_calibration_attempt"));
        System.out.println("R24_SYNTHETIC_CALIBRATION freshVersion=true inherited=0");
    }
    public void paired()throws Exception{
        screen();
        seal();
        assertEquals(4,count(db,"SELECT count(*) FROM su1_eval_cohort"));
        assertEquals(1,count(db,"SELECT count(*) FROM su1_eval_cohort WHERE claim_kind='PARENT_CHILD'"));
        long first=TargetIssueResolver.sequenceOrdinalSU1(rounds.text("SELECT DISTINCT first_issue FROM su1_eval_cohort"));
        while(rounds.next()<first)one(-1,false);
        assertEquals(first,rounds.next());
        for(int i=0;i<4096;i++){
            if(i==4095){
                maintenance("SU1_PAIRED_LOOK",()->EvidenceQualitySU1.maintain(store));
                assertEquals(0,count(db,"SELECT count(*) FROM su1_evidence_look"));
            }
            one(i,true);
        }
        maintenance("SU1_PAIRED_LOOK",()->EvidenceQualitySU1.maintain(store));
        assertEquals(2,count(db,"SELECT count(*) FROM su1_evidence_look WHERE result_state='PASS'"));
        assertEquals(1,count(db,"SELECT count(*) FROM su1_evidence_look e JOIN su1_eval_cohort c "+
                "ON c.cohort_id=e.cohort_id WHERE c.claim_kind='PARENT_CHILD' AND e.result_state='PASS' "+
                "AND e.paired_n=4096 AND e.planned_opportunities=4096 AND e.lower_bound>0"));
        assertEquals(2,count(db,"SELECT count(*) FROM su1_evidence_look WHERE result_state='FAIL'"));
        assertEquals(0,count(db,"SELECT count(*) FROM trades"));
        System.out.println("R24_SYNTHETIC_PAIRED controls=2 planned=4096 qualified=1 NO_FUTURE_CLAIM");
        System.out.println("R24_SYNTHETIC_SU1_PARENT original=4096 baseline=4096 comparisons=2");
        maintenance("SU1_CERTIFICATE_ISSUE",()->CertificateSU1.maintain(store));
        assertEquals(1,count(db,"SELECT count(*) FROM su1_certificate"));
        maintenance("SU1_MAINLINE_HEAD_ADVANCE",()->MainlineHeadSU1.maintain(store));
        String cert=rounds.text("SELECT certificate_id FROM su1_certificate");
        assertNotNull(CertificateSU1.read(db,cert,System.currentTimeMillis(),false));
        assertNull(CertificateSU1.read(db,cert,System.currentTimeMillis(),true));
        System.out.println("R24_SYNTHETIC_CERTIFICATE_SU1 userOff=true trades=0");
    }

    /** The authority check has its own new draw and the full one-minute period.
     * No compressed calibration interval can be reported as the decision. */
    public static void exercise(DbStore store)throws Exception{
        var db=store.readable();
        var head=MainlineHeadSU1.read(db);
        String cert=head.certificate;
        assertNotNull(cert);
        OriginalDecisionFixtureR24.drainAfterSchema(store);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SYNTHETIC_USER_SU1_MODE",w->{
            assertTrue(MainlineHeadSU1.selectForReview(w,System.currentTimeMillis()));
            return 0;
        });
        String previous=store.getState(BuildIdentity.STATE_STATUS,"");
        String identity=BuildIdentity.verifyAndPersist(store.contextForR26(),store);
        System.out.println("R24_LAB_BUILD prior="+previous+" current="+identity);
        assertTrue(identity,BuildIdentity.isBetCompatible(identity));
        var route=RealConsentR24.Route.SU1;
        assertFalse(RealConsentR24.read(db).enabled(route));
        assertNotNull(CertificateSU1.read(db,cert,System.currentTimeMillis(),true));
        // A SU1 review is certificate-bound. Reading the page grants no
        // consent. The commit below re-resolves that exact choice inside
        // the writer after the live base, with the original schedule check.
        long reviewAt=System.currentTimeMillis();
        var review=OriginalDecisionFixtureR24.reviewed(store,route,cert);
        System.out.println("R35_SEALED_REVIEW ms="+(System.currentTimeMillis()-reviewAt));
        assertFalse(RealConsentR24.read(db).enabled(route));
        var d=ClockedHistoryR35.segment(store,29287230153L);
        String base=d.issue,target=TargetIssueResolver.next(base).targetIssue;
        long cutoff=TargetIssueResolver.predrawDeadlineWallR20261008(d);
        assertFalse(RealConsentR24.read(db).enabled(route));
        review.run();
        long consentAt=System.currentTimeMillis();
        assertTrue(RealConsentR24.read(db).enabled(route));
        var schedule=ExposureReportR24.schedule(db,System.currentTimeMillis(),null);
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(target);
        assertEquals(ordinal,schedule.first);
        assertEquals(cert,schedule.active(ordinal).certificate);
        assertEquals(d.openTime+DeploymentR24.MINUTE,cutoff);
        System.out.println("R35_SEALED_HANDOFF consentAt="+(consentAt-d.openTime)+
                " submitAt="+(System.currentTimeMillis()-d.openTime));
        var result=R342QualificationTestCases.runOriginalAnalysis(store,new Field173NativeEvidence.Checks(),
                base,target,cutoff,"SYNTHETIC_SEALED_R24");
        long observed=System.currentTimeMillis();
        System.out.println("R24_SYNTHETIC_SU1_DECISION "+result.runtime.authorized.action+" "+
                result.runtime.authorized.rejectCode+" "+(observed-d.openTime));
        assertEquals(V51Enums.DecisionAction.BET,result.runtime.authorized.action);
        assertEquals(cert,result.runtime.contract.certifiedPrediction.certificate);
        assertEquals(V51Enums.RejectCode.DUPLICATE_TRADE,
                new DecisionGateEngine().decideV51B12(store,result.runtime.contract).rejectCode);
        R342QualificationTestCases.waitForOpeningR24(cutoff);
        var actual=OriginalGateR24AndroidTest.outcome(target,cutoff);
        assertEquals(DeploymentR24.MINUTE,actual.openTime-d.openTime);
        OriginalGateR24AndroidTest.settleLive(store,target,actual,route);
        TransferJourneyR24.reach(store,result,observed,actual,route);
        OriginalDecisionFixtureR24.off(store);
        assertFalse(RealConsentR24.read(db).enabled(route));
    }
    public void exerciseOwner()throws Exception{exercise(store);}}
