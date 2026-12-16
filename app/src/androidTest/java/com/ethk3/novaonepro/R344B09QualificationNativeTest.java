package com.ethk3.novaonepro;

import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.EvidenceContractStoreR31;
import com.ethk3.novaonepro.strategyv2.FactoryCapabilityExperimentR31;
import com.ethk3.novaonepro.strategyv2.FactoryCapabilityStoreR31;
import com.ethk3.novaonepro.strategyv2.FactoryArchiveProbeR24;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.ResearchWriteQueueR27;
import com.ethk3.novaonepro.strategyv2.R341QualificationTestCases;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(AndroidJUnit4.class)
public final class R344B09QualificationNativeTest {
    private static final String REGISTRY="r31-risk-contract";

    @Test public void parallelPhysicalReservationUsesCurrentReportHeadroom() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        String scope = InstrumentationRegistry.getArguments().getString("r30Sandbox");
        assertTrue(scope != null && app.getApplicationInfo().dataDir.endsWith(
                "/r30-instrumentation/" + scope + "/" + app.getPackageName()));
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("case_id", "A-B10-01b");
        event.put("source_commit", BuildConfig.SOURCE_COMMIT_R26);
        event.put("runner", InstrumentationRegistry.getInstrumentation().getClass().getName());
        event.put("selected_class", getClass().getName());
        event.put("selected_method", "parallelPhysicalReservationUsesCurrentReportHeadroom");
        event.put("r30Sandbox", scope);
        event.put("r31qRealService", false);
        event.put("target_data_dir", app.getApplicationInfo().dataDir);
        event.put("package", ReleaseManifestR926.APPLICATION_ID);
        event.put("event", "CASE_ENTER");
        Log.i("STARCORE_R341", "R341_INSTRUMENTATION " + JsonR27.write(event));

        File root = Files.createTempDirectory(app.getCacheDir().toPath(), "r344-reservation-").toFile();
        File saved = new File(root, "files/job-a/partial");
        StorageBudgetR31.Config config = StorageBudgetR31.Config.production();
        StorageBudgetR31.Category category = StorageBudgetR31.Category.REPORT_WORKSPACE;
        long envelope = 1_000_000_000L;
        long oldHeadroom = 10 * StorageBudgetR31.MiB;
        long[] free = {config.freeFloor + oldHeadroom + envelope};
        StorageBudgetR31 budget = new StorageBudgetR31(root, config, ignored -> free[0]);
        try (StorageBudgetR31.Reservation ignored = budget.reserve("report-a", 1, category, "files/job-a", envelope, true)) {
            fail("The superseded 10 MiB fixture must not admit the first report");
        } catch (StorageBudgetR31.Rejected expected) {
            assertEquals("FREE_SPACE_RESERVE", expected.reason);
            assertEquals(config.metadataHeadroom, expected.admissionFactsB01.get("metadataHeadroomBytes"));
            event.put("oldFixtureRefusal", expected.reason);
        }

        free[0] = config.freeFloor + config.metadataHeadroom + envelope;
        try (StorageBudgetR31.Reservation first = budget.reserve("report-a", 1, category, "files/job-a", envelope, true)) {
            assertEquals(envelope, first.maximumGrowthBytes());
            first.beforeChunk(8192);
            File partialDirectory = saved.getParentFile();
            assertTrue(partialDirectory.isDirectory() || partialDirectory.mkdirs());
            try (FileOutputStream output = new FileOutputStream(saved)) {
                output.write(new byte[8192]);
                output.getFD().sync();
            }
            first.reconcile();
            try (StorageBudgetR31.Reservation ignored = budget.reserve("report-b", 2, category, "files/job-b", envelope, true)) {
                fail("The first report's reserved growth cannot be promised to the second report");
            } catch (StorageBudgetR31.Rejected expected) {
                assertEquals("FREE_SPACE_RESERVE", expected.reason);
                assertTrue(((Number) expected.admissionFactsB01.get("outstandingBytes")).longValue() > 0);
                event.put("parallelRefusal", expected.reason);
            }
            assertEquals(8192, saved.length());
            assertEquals(0, budget.recoverReservations());
        }
        try (StorageBudgetR31.Reservation second = budget.reserve("report-b", 2, category, "files/job-b", envelope, true)) {
            assertEquals(envelope, second.maximumGrowthBytes());
            assertEquals(8192, Files.readAllBytes(saved.toPath()).length);
        }
        event.put("productionMetadataBytes", config.metadataHeadroom);
        event.put("previousFixtureMetadataBytes", oldHeadroom);
        event.put("requestedBytes", envelope);
        event.put("preservedBytes", saved.length());
        event.put("event", "CASE_ASSERTIONS_COMPLETE");
        Log.i("STARCORE_R341", "R341_INSTRUMENTATION " + JsonR27.write(event));
    }

    @Test public void incumbentCertifiedLaneCommitsAndSettlesItsTradeOnce() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            try (R30DecisionChainAndroidTest.Fixture fixture=new R30DecisionChainAndroidTest.Fixture()) {
                V51RuntimeOrchestrator.OutcomeR36 decision=
                        R30DecisionChainAndroidTest.originalOwnerAttempt(fixture,"B09_ISOLATED_INCUMBENT");
                checks.require(decision.runtime.success&&decision.commit.success,
                        "normal analysis owner commits the signed decision");
                checks.equal(V51Enums.DecisionAction.BET,decision.runtime.authorized.action,
                        "an incumbent SU2 exact proof reaches the original authorization "+R30DecisionChainAndroidTest.authorityTraceR24(decision.runtime));
                checks.equal(V51Enums.Lane.CONTROLLED_PROBE,decision.runtime.contract.policy.lane,
                        "authorized lane");
                String[] target={fixture.target};
                long trade;
                String proof,authorization;
                try(Cursor row=fixture.db.rawQuery(
                        "SELECT t._id,e.proof_hash,e.authorization_hash,t.settled,t.n1,t.n2,t.n3"
                        +" FROM trades t JOIN r974_exact_real_receipt e"
                        +" ON t.target_issue=e.target_issue AND t._id=e.trade_id"
                        +" JOIN research_exact_probability_f05 p ON p.trade_id=e.trade_id"
                        +" AND p.target_issue=e.target_issue AND p.proof_hash=e.proof_hash"
                        +" AND p.authorization_hash=e.authorization_hash"
                        +" WHERE t.target_issue=? AND t.stat_scope='REAL_TRADE'",target)) {
                    checks.require(row.moveToFirst(),"exact prediction and probability receipts join the real-type trade");
                    trade=row.getLong(0);
                    proof=row.getString(1);
                    authorization=row.getString(2);
                    checks.require(V51AuthorizationCore.isBetEnvelope(authorization)
                                    &&V51AuthorizationCore.authorizationTime(authorization)<fixture.deadline,
                            "persisted predraw authorization preserves the original signed envelope");
                    checks.equal(0,row.getInt(3),"predraw trade is open");
                    checks.require(DecisionGateEngine.b12K3(row.getInt(4),row.getInt(5),row.getInt(6)),
                            "normal gate selected a legal distinct K3");
                    checks.require(!row.moveToNext(),"only one exact decision for the target");
                }
                V51Models.AuthorizedDecision replay=new DecisionGateEngine().decideV51B12(
                        fixture.store,decision.runtime.contract);
                checks.require(replay.action!=V51Enums.DecisionAction.BET,"an already committed target cannot bet twice");
                long delay=Math.max(0,fixture.deadline-System.currentTimeMillis()+10L);
                checks.require(delay<=65_000L,"fixture uses the existing one-period opening deadline");
                SystemClock.sleep(delay);
                Models.Draw draw=new Models.Draw();
                draw.issue=fixture.target;
                draw.openTime=System.currentTimeMillis();
                draw.fetchTime=draw.openTime+1;
                for(int i=0;i<draw.numbers.length;i++)draw.numbers[i]=i+1;
                checks.equal(1,fixture.store.saveDraws(List.of(draw)),"exact canonical target draw was persisted");
                SettlementEngine engine=new SettlementEngine();
                engine.settleFastByLatestDraw(fixture.store,draw);
                SettlementTaskStoreR36.Terminal terminal=SettlementTaskStoreR36.terminal(fixture.store,fixture.target);
                checks.require(terminal!=null&&terminal.settlementHash.matches("[0-9a-f]{64}"),
                        "original settlement owner issued a durable terminal receipt");
                engine.settleFastByLatestDraw(fixture.store,draw);
                SettlementTaskStoreR36.Terminal duplicate=SettlementTaskStoreR36.terminal(fixture.store,fixture.target);
                checks.equal(terminal.settlementHash,duplicate.settlementHash,"duplicate draw preserves settlement identity");
                checks.equal(terminal.completedAt,duplicate.completedAt,"duplicate draw leaves the original terminal time");
                try(SQLiteDatabase reopened=SQLiteDatabase.openDatabase(fixture.db.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                    Cursor row=reopened.rawQuery("SELECT _id,settled,actual_number,result,position,n1,n2,n3,pnl"
                            +" FROM trades WHERE target_issue=? AND stat_scope='REAL_TRADE'",target)) {
                    checks.require(row.moveToFirst(),"reopened durable trade");
                    checks.equal(trade,row.getLong(0),"settled the exact predraw trade");
                    checks.equal(1,row.getInt(1),"trade reached terminal state");
                    int actual=draw.getNumberAtPosition(row.getInt(4));
                    boolean hit=actual==row.getInt(5)||actual==row.getInt(6)||actual==row.getInt(7);
                    checks.equal(actual,row.getInt(2),"canonical draw label");
                    checks.equal(hit?AppConfig.RESULT_WIN:AppConfig.RESULT_MISS,row.getString(3),"exact settlement result");
                    checks.equal(hit?AppConfig.WIN_PNL_K3:AppConfig.MISS_PNL_K3,row.getDouble(8),"exact settlement payout");
                    checks.require(!row.moveToNext(),"a duplicate draw did not create a second trade");
                    checks.equal(1L,DatabaseUtils.longForQuery(reopened,
                            "SELECT count(*) FROM r974_exact_real_receipt WHERE target_issue=?",target),"exact receipt denominator");
                    checks.record("settledResult",hit?AppConfig.RESULT_WIN:AppConfig.RESULT_MISS);
                }
                checks.record("tradeId",trade);
                checks.record("target",fixture.target);
                checks.record("predictionProof",proof);
                checks.record("authorization",authorization);
                checks.record("settlement",terminal.settlementHash);
                checks.record("terminalAt",terminal.completedAt);
                checks.record("duplicateDecision",replay.action.name());
                checks.record("processId",android.os.Process.myPid());
                File restartFile=app.getDatabasePath(AppConfig.DB_NAME);
                checks.require(!restartFile.exists(),"restart sandbox has no pre-existing database");
                if(!restartFile.getParentFile().isDirectory()&&!restartFile.getParentFile().mkdirs())
                    throw new IllegalStateException("Could not create restart sandbox database directory");
                fixture.db.execSQL("VACUUM INTO ?",new Object[]{restartFile.getPath()});
                checks.require(restartFile.isFile()&&restartFile.length()>0,"frozen SQLite checkpoint for restart");
                checks.database("ENGINEERING_INCUMBENT_SU2",fixture.target,fixture.deadline,
                        RuntimeObservationScopeR341.databaseIdentity(fixture.db));
            }
        });
    }

    @Test public void incumbentSettlementSurvivesRealProcessRestart() throws Exception {
        Field173NativeEvidence.run((app,checks) -> {
            File original=app.getDatabasePath(AppConfig.DB_NAME);
            checks.require(original.isFile()&&original.length()>0,"previous invocation wrote the fixture database");
            DbStore store=new DbStore(app);
            try {
                String target;
                long trade;
                try(Cursor row=store.readable().rawQuery("SELECT target_issue,trade_id FROM r974_exact_real_receipt",null)){
                    checks.require(row.moveToFirst(),"durable exact trade receipt");
                    target=row.getString(0);
                    trade=row.getLong(1);
                    checks.require(!row.moveToNext(),"one exact fixture trade");
                }
                SettlementTaskStoreR36.Terminal before=SettlementTaskStoreR36.terminal(store,target);
                Models.Draw draw=store.getDrawByIssue(target);
                checks.require(before!=null&&draw!=null&&draw.isValid(),"both terminal and canonical draw survive reopening");
                new SettlementEngine().settleFastByLatestDraw(store,draw);
                SettlementTaskStoreR36.Terminal after=SettlementTaskStoreR36.terminal(store,target);
                checks.equal(before.settlementHash,after.settlementHash,"process restart replay preserves settlement hash");
                checks.equal(before.completedAt,after.completedAt,"process restart replay preserves original time");
                checks.equal(1L,DatabaseUtils.longForQuery(store.readable(),"SELECT count(*) FROM trades"
                        +" WHERE _id=? AND target_issue=? AND settled=1",new String[]{String.valueOf(trade),target}),
                        "restart finds exactly the same terminal trade");
                checks.record("target",target);
                checks.record("tradeId",trade);
                checks.record("settlement",after.settlementHash);
                checks.record("terminalAt",after.completedAt);
                checks.record("processId",android.os.Process.myPid());
                checks.databaseWithoutTarget("ENGINEERING_INCUMBENT_SU2",RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                        "read-only identity of the reopened real-type engineering trade");
            } finally {
                store.close();
            }
        });
    }

    @Test public void originalCalibrationAndSettlementFencesRejectCrossedIdentity() throws Exception {
        Field173NativeEvidence.run((app,checks) -> {
            checks.equal(61_000L,R342QualificationTestCases.scheduledCalibrationFence(app),
                    "read back the original accepted predraw deadline");
            checks.require(R342QualificationTestCases.settledIdentityFence(app),
                    "read back the matched canonical terminal identity");
            checks.record("scheduledPredrawFence","EARLY_VISIBLE_BASE_ACCEPTED_AND_LATE_OR_DIRTY_BASE_REJECTED");
            checks.record("terminalFence","WRONG_TRADE_WRONG_LABEL_AND_DUPLICATE_K3_REJECTED");
            checks.noDatabase("ENGINEERING_SYNTHETIC","temporary isolated in-memory clock and exact terminal original");
        });
    }

    @Test public void originalR27CalendarAndModernPublisherRejectMissingEvidence() throws Exception {
        Field173NativeEvidence.run((app,checks) -> {
            R341QualificationTestCases.orderedCalendar(app);
            R341QualificationTestCases.lateAndMissingCannotBecomeHold(app);
            R341QualificationTestCases.zeroActsAreUnobserved(app);
            R341QualificationTestCases.mathematicalAndActualIssuanceAreDifferent(app);
            R341QualificationTestCases.invalidOrMissingGatesDoNotIssue(app);
            checks.record("r27Calendar", "MISSING_LATE_AND_CONFLICTING_OPPORTUNITIES_DO_NOT_COUNT");
            checks.record("r27Issuance", "MATHEMATICAL_PASS_WITHOUT_ORIGINALS_IS_INELIGIBLE");
            DbStore store = new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                String missing=StatsR27.sha256("ENGINEERING_B09_MISSING_CP4_LIFETIME");
                String policy=ResearchGatePlanR967.installed().hash;
                String numeric=CalibrationRuntimeIdentityF04.numericHash();
                org.json.JSONObject shortPrefix=new org.json.JSONObject()
                        .put("revision","CP4_CERTIFICATE_METRICS_V1").put("policy_hash",policy)
                        .put("evidence_hash",missing).put("identity_hash",missing).put("lifetime_id",missing)
                        .put("integrity",true).put("future_n",241).put("paired_n",241)
                        .put("independent_windows",2).put("hit_rate",.60).put("wilson_lower",.53)
                        .put("coverage",1).put("brier",.12).put("ece",.02).put("baseline_brier",.29)
                        .put("max_loss_streak",4).put("residual_drawdown",2).put("min_fixed_window_rate",.55)
                        .put("rolling_20_rate",.5).put("rolling_50_rate",.55).put("rolling_100_rate",.57)
                        .put("rolling_300_rate",0).put("alpha",.01).put("log_e",7).put("anytime_p",.001);
                CertificateBundleServiceR929.Evaluation tooShort=CertificateBundleServiceR929.evaluateCp4(
                        shortPrefix,List.of());
                checks.equal("CP4_GATE_NOT_MET|FUTURE_N",tooShort.reason,"raw CAL size cannot satisfy formal support");
                checks.equal(0d,tooShort.weightCap,"no authority from the 241-row sized fixture");
                checks.record("shortFormalPrefix",tooShort.reason);
                List<CertificateBundleServiceR929.GateObservation> proposed=List.of(
                        new CertificateBundleServiceR929.GateObservation("CP4_LIFETIME",1,1,true,
                                "CP4_FROZEN_LIFETIME",missing,"isolated negative fixture"),
                        new CertificateBundleServiceR929.GateObservation("CP4_IDENTITY",1,1,true,
                                "CP4_FROZEN_IDENTITY",missing,"isolated negative fixture"),
                        new CertificateBundleServiceR929.GateObservation("CP4_POLICY",1,1,true,
                                "CP4_CERTIFICATE_METRICS_V1",policy,"isolated negative fixture"),
                        new CertificateBundleServiceR929.GateObservation("F04_NUMERIC_SCOPE",1,1,true,
                                CalibrationRuntimeIdentityF04.REVISION,numeric,"isolated negative fixture"));
                CertificateBundleServiceR929.Certificate request=new CertificateBundleServiceR929.Certificate(
                        FixedWindowCertificatePublisherR932.candidateKey("algorithm:R958-F-B09","I00",missing),
                        CertificateBundleServiceR929.Level.L6_CONTROLLED_INFLUENCE,
                        CertificateBundleServiceR929.CertificateState.ACTIVE,
                        missing,missing,missing,missing,policy,missing,missing,missing,missing,numeric,
                        "202611180001","202611180120",System.currentTimeMillis(),.05,proposed,
                        "ENGINEERING_MISSING_LIFETIME_NEGATIVE");
                checks.require(CertificateBundleServiceR929.validatedInfluenceCap(proposed)==0,
                        "individual presented markers cannot grant authority");
                String rejection=store.coordinatorR36().runAtomicWriteOrThrowF01("B09_ORIGINAL_PUBLISHER_NEGATIVE",db -> {
                    ResearchPlatformStoreR929.createSchema(db);
                    ResearchGatePlanR967.schemaCp4(db);
                    try {
                        ResearchPlatformStoreR929.putCertificate(db,request,missing);
                        throw new AssertionError("R929 accepted an unregistered lifetime");
                    } catch (IllegalStateException denied) {
                        checks.equal("CP4_LIFETIME_IDENTITY_MISSING",denied.getMessage(),
                                "original publisher refused missing lifetime identity");
                        return denied.getMessage();
                    }
                });
                SQLiteDatabase reopened=store.readable();
                long active=DatabaseUtils.longForQuery(reopened,
                        "SELECT count(*) FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE+" WHERE state='ACTIVE'",null);
                checks.equal(0L,active,"no unauthorized certificate persisted");
                checks.record("publisherReason",rejection);
                checks.record("activeCertificates",active);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(reopened),
                        "R27 contract and modern issuer negatives kept in separate scopes");
            } finally {
                store.close();
            }
        });
    }

    @Test public void registersAllCurrentSourceFactoryOriginalsAndRefusesSubstitutions() throws Exception {
        Field173NativeEvidence.run((app,checks) -> {
            String name=InstrumentationRegistry.getArguments().getString("r344FactoryOriginal");
            checks.require(name!=null&&name.matches("r344-b09-factory-[a-f0-9]{32}\\.zip"),"bounded archive name");
            File external=app.getExternalFilesDir(null);
            checks.require(external!=null,"fixture external directory is mounted");
            File original=new File(external,name);
            checks.require(original.isFile(),"signed-device fixture input is present");
            DbStore store=new DbStore(app);
            try(ZipFile archive=new ZipFile(original)) {
                prepareRegistrySchema(store);
                SQLiteDatabase db=store.readable();
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                ResearchWriteQueueR27.Batch register=new ResearchWriteQueueR27.Batch();
                checks.equal(null,EvidenceContractStoreR31.beforeFactory(db,register,BuildConfig.SOURCE_COMMIT_R26,
                        System.currentTimeMillis()),"production owner must preregister before consuming trials");
                checks.require(queue.submit("B09_FACTORY_ORIGINAL_REGISTRATION",register,()->false),"exact preregistration");
                Map<String,Object> summary=object(readZip(archive,"summary.json"));
                checks.equal(BuildConfig.SOURCE_COMMIT_R26,summary.get("sourceCommit"),"same application source");
                checks.equal(FactoryCapabilityExperimentR31.protocolHash(),summary.get("protocolHash"),"registered protocol");
                List<?> all=(List<?>)summary.get("trialResults");
                checks.equal(120,all.size(),"complete original six-arm set");
                int failures=0;
                for(int i=0;i<all.size();i++){
                    Map<?,?> indexed=(Map<?,?>)all.get(i);
                    String member="trials/" + indexed.get("arm") + "-" + indexed.get("seed") + ".json";
                    String body=readZip(archive,member);
                    Map<String,Object> artifact=object(body);
                    Map<String,Object> compact=new LinkedHashMap<>(artifact);
                    Object ledger=compact.remove("candidateLedger");
                    checks.equal(indexed,compact,"trial matches factory summary");
                    checks.equal(compact.get("candidateLedgerSha256"),StatsR27.sha256(JsonR27.write(ledger)),
                            "full original candidate search ledger is present");
                    long at=System.currentTimeMillis();
                    ResearchWriteQueueR27.Batch record=new ResearchWriteQueueR27.Batch();
                    EvidenceContractStoreR31.Registration registration=EvidenceContractStoreR31.beforeFactory(
                            db,record,BuildConfig.SOURCE_COMMIT_R26,at);
                    checks.require(registration!=null,"reopened registration");
                    String encoded=FactoryArchiveProbeR24.stage(db,record,registration,artifact,at);
                    if("FAILED".equals(artifact.get("status")))failures++;
                    Map<String,Object> prefix=new LinkedHashMap<>(summary);
                    prefix.put("completedTrials",i+1);
                    prefix.put("failedTrials",failures);
                    if(i+1<all.size())prefix.put("status",failures==0?"RUNNING_INCOMPLETE":"FAULTED");
                    EvidenceContractStoreR31.afterFactory(db,record,registration,prefix,artifact,encoded,at);
                    checks.require(queue.submit("B09_FACTORY_ORIGINAL_TRIAL",record,()->false),"committed exact trial " + member);
                    checks.equal(StatsR27.sha256(body),StatsR27.sha256(FactoryArchiveProbeR24.reopen(db,registration,artifact)),
                            "same full published input, staged chunks, candidate ledger and registry after commit " + member);
                    if(i==0) {
                        rejectFactoryTrial(db,registration,prefix,artifact,encoded,at,"sourceCommit",
                                StatsR27.sha256("wrong engineering source").substring(0,40),
                                "R31_CONTRACT_TRIAL_IDENTITY",checks);
                        rejectFactoryTrial(db,registration,prefix,artifact,encoded,at,"candidateLedgerSha256",
                                StatsR27.sha256("wrong engineering search ledger"),
                                "R31_CONTRACT_TRIAL_LEDGER_HASH",checks);
                    }
                }
                Map<String,Object> reopened=EvidenceContractStoreR31.report(db);
                checks.equal(120L,((Number)reopened.get("completedOriginalTrials")).longValue(),"persisted original trial count");
                checks.equal(summary.get("meetsRegisteredExperiment"),reopened.get("validationPassed"),
                        "Android registry derives the same registered test verdict");
                checks.equal(false,reopened.get("realPermission"),"the experiment cannot authorize REAL");
                for(String bound:List.of("signalPowerLower95","falseAlarmUpper95"))
                    checks.require(Math.abs(((Number)reopened.get(bound)).doubleValue()-((Number)summary.get(bound)).doubleValue())<1e-12,
                            "recomputed exact bound " + bound);
                checks.record("registry",reopened);
                checks.record("factorySummarySha256",StatsR27.sha256(readZip(archive,"summary.json")));
                checks.record("rejected",List.of("R31_CONTRACT_TRIAL_IDENTITY","R31_CONTRACT_TRIAL_LEDGER_HASH"));
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(db),
                        "host originals from the installed source and original Android registry writer");
            } finally {
                store.close();
            }
        });
    }

    private static void rejectFactoryTrial(SQLiteDatabase db,EvidenceContractStoreR31.Registration registration,
                                           Map<String,Object> summary,Map<String,Object> original,String encoded,long at,
                                           String key,String replacement,String reason,Field173NativeEvidence.Checks checks) {
        Map<String,Object> changed=new LinkedHashMap<>(original);
        changed.put(key,replacement);
        try {
            EvidenceContractStoreR31.afterFactory(db,new ResearchWriteQueueR27.Batch(),registration,summary,changed,encoded,at);
            throw new AssertionError("registry accepted a substituted " + key);
        } catch(IllegalArgumentException denied) {
            checks.equal(reason,denied.getMessage(),"actual original validation of substituted " + key);
        }
    }

    private static String readZip(ZipFile archive,String name) throws Exception {
        ZipEntry item=archive.getEntry(name);
        if(item==null||item.getSize()<1||item.getSize()>(8L<<20))
            throw new IllegalStateException("Original archive member exceeds the production bound: " + name);
        try(InputStream in=archive.getInputStream(item)){
            byte[] result=new byte[(int)item.getSize()];
            int offset=0;
            while(offset<result.length){
                int count=in.read(result,offset,result.length-offset);
                if(count<1)throw new IllegalStateException("Original archive size mismatch: " + name);
                offset+=count;
            }
            if(in.read()!=-1)throw new IllegalStateException("Original archive member exceeds its size: " + name);
            return new String(result,StandardCharsets.UTF_8);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String,Object> object(String json) {
        return (Map<String,Object>)JsonR27.parse(json);
    }

    @Test public void registryReadbackKeepsFailureReasonsAndNeverGrantsReal() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            Map<String, Object> rejected = new LinkedHashMap<>();
            try (SQLiteDatabase empty = SQLiteDatabase.create(null)) {
                rejected.put("schema", rejected(EvidenceContractStoreR31.report(empty),
                        "REGISTRY_SCHEMA_PENDING", checks));
            }
            SQLiteDatabase closed=SQLiteDatabase.create(null);
            closed.close();
            rejected.put("fatalRead", rejected(EvidenceContractStoreR31.report(closed),
                    "REGISTRY_READ_FATAL", checks));
            DbStore store=new DbStore(app);
            try {
                prepareRegistrySchema(store);
                SQLiteDatabase db=store.readable();
                ResearchWriteQueueR27 queue=new ResearchWriteQueueR27(store);
                ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                FactoryCapabilityStoreR31.advanceIsolated(db,batch,BuildConfig.SOURCE_COMMIT_R26,
                        System.currentTimeMillis(),false);
                checks.require(queue.submit("B09_ORIGINAL_FACTORY_REGISTRATION",batch,()->false),
                        "production preregistration was committed");
                Map<String,Object> valid=EvidenceContractStoreR31.report(db);
                checks.equal("OBSERVE_ONLY",valid.get("state"),"registration is available before running");
                checks.equal(false,valid.get("realPermission"),"the registry cannot authorize a trade");
                checks.equal(null,valid.get("validationPassed"),"a first registration has no power assessment");
                String binding=(String)valid.get("binding");
                String original;
                try (Cursor cursor=db.rawQuery(
                        "SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=?",
                        new String[]{REGISTRY,binding})) {
                    checks.require(cursor.moveToFirst(),"actual persisted registration");
                    original=cursor.getString(0);
                }
                checks.equal(StatsR27.sha256(original),valid.get("registrationSha256"),
                        "projection reopens the registered bytes");
                checks.record("registered",valid);

                rejected.put("budget",rejected(EvidenceContractStoreR31.report(db,null,0),
                        "REGISTRY_READ_BUDGET_EXHAUSTED",checks));
                CancellationSignal signal=new CancellationSignal();
                signal.cancel();
                try {
                    EvidenceContractStoreR31.report(db,signal,5000);
                    throw new AssertionError("cancelled report unexpectedly returned");
                } catch(CancellationException expected) {
                    Map<?,?> cancelled=(Map<?,?>)JsonR27.parse(expected.getMessage());
                    checks.equal("REGISTRY_CANCELLED",cancelled.get("reasonCode"),"outer report sees cancellation");
                    checks.require(expected.getCause() instanceof android.os.OperationCanceledException,
                            "original cancellation cause");
                    rejected.put("cancelled",cancelled);
                }
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B09_REGISTRY_FIXTURE_ERRORS",w -> {
                    w.execSQL("UPDATE r27_chart_cache SET payload_json=? WHERE panel_id=? AND key=?",
                            new Object[]{original.replace(BuildConfig.SOURCE_COMMIT_R26, "foreign-source"),REGISTRY,binding});
                    rejected.put("identity",rejected(EvidenceContractStoreR31.report(w),
                            "REGISTRY_IDENTITY_MISMATCH",checks));
                    w.execSQL("UPDATE r27_chart_cache SET payload_json=? WHERE panel_id=? AND key=?",
                            new Object[]{"[]",REGISTRY,binding});
                    rejected.put("record",rejected(EvidenceContractStoreR31.report(w),
                            "REGISTRY_RECORD_CORRUPT",checks));
                    w.execSQL("DELETE FROM r27_chart_cache WHERE panel_id=? AND key=?",new Object[]{REGISTRY,binding});
                    rejected.put("missing",rejected(EvidenceContractStoreR31.report(w),
                            "REGISTRY_RECORD_MISSING",checks));
                    w.execSQL("INSERT INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES(?,?,?,?)",
                            new Object[]{REGISTRY,binding,original,System.currentTimeMillis()});
                    String statePanel="r31-risk-contract-state";
                    String pointer;
                    try(Cursor state=w.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key='CURRENT'",
                            new String[]{statePanel})){
                        checks.require(state.moveToFirst(),"persisted registry pointer");
                        pointer=state.getString(0);
                    }
                    @SuppressWarnings("unchecked")
                    Map<String,Object> changed=(Map<String,Object>)JsonR27.parse(pointer);
                    changed.put("recordSha256",StatsR27.sha256("BAD_ENGINEERING_POINTER"));
                    w.execSQL("UPDATE r27_chart_cache SET payload_json=? WHERE panel_id=? AND key='CURRENT'",
                            new Object[]{JsonR27.write(changed),statePanel});
                    rejected.put("pointerHash",rejected(EvidenceContractStoreR31.report(w),
                            "REGISTRY_RECORD_HASH_MISMATCH",checks));
                    w.execSQL("UPDATE r27_chart_cache SET payload_json=? WHERE panel_id=? AND key='CURRENT'",
                            new Object[]{pointer,statePanel});
                    return 0;
                });
                checks.equal(valid.get("registrationSha256"),EvidenceContractStoreR31.report(db).get("registrationSha256"),
                        "the independent errors did not alter the recovered registration");
                checks.record("rejected",rejected);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(db),
                        "original risk registration on an isolated database");
            } finally {
                store.close();
            }
        });
    }

    private static void prepareRegistrySchema(DbStore store) {
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"B09_REGISTRY_SCHEMA"),
                db -> {
                    RuntimeSchemaR26.ensure(db);
                    SchemaR27.ensure(db);
                    return 0;
                });
    }

    private static Map<?,?> rejected(Map<String,Object> report,String expected,Field173NativeEvidence.Checks checks) {
        checks.equal("UNKNOWN_REGISTRY_UNAVAILABLE_OR_CORRUPT",report.get("state"),"unverifiable result stays unknown");
        checks.equal(expected,report.get("reasonCode"),"typed reason from the report reader");
        checks.equal(null,report.get("validationPassed"),"no validation result invented");
        checks.equal(false,report.get("realPermission"),"fail closed");
        Map<?,?> diagnostic=(Map<?,?>)report.get("diagnostic");
        checks.equal(expected,diagnostic.get("reasonCode"),"diagnostic matches disposition");
        checks.require(String.valueOf(diagnostic.get("exceptionFingerprint")).matches("[0-9a-f]{64}"),
                "original exception fingerprint retained");
        return diagnostic;
    }

    // The original incumbent tests above require a release-authorized identity.
    // These two check a different property under the isolated application ID.
    private static void requireShadowScopeR24(Context app,Field173NativeEvidence.Checks checks)throws Exception{
        checks.equal("com.starcore.research.r13.inspection",BuildConfig.APPLICATION_ID,"inspection package");
        checks.equal(BuildConfig.APPLICATION_ID,app.getPackageName(),"running app");
        checks.require(!V51CandidateRealGateR915.releaseBoundary(),"release authority remains closed");
        String sandbox=InstrumentationRegistry.getArguments().getString("r30Sandbox","");
        checks.require(sandbox.matches("R24-[a-f0-9]{32}")
                &&app.getDatabasePath(AppConfig.DB_NAME).getCanonicalPath().contains(
                    "/r30-instrumentation/"+sandbox+"/"+BuildConfig.APPLICATION_ID+"/databases/"),
                "isolated engineering database");
    }

    @Test public void captureInspectionShadowAtOriginalSettlementForRestart()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            requireShadowScopeR24(app,checks);
            long network=ApiClient.connectionAttemptsR24();
            File saved=app.getDatabasePath(AppConfig.DB_NAME).getCanonicalFile();
            checks.require(!saved.exists(),"fresh scope has no previous result");
            try(var fixture=new R30DecisionChainAndroidTest.Fixture()){
                var result=R30DecisionChainAndroidTest.originalOwnerAttempt(fixture,"INSPECTION_SHADOW_RESTART_R24");
                checks.require(result.runtime.success&&result.commit!=null&&result.commit.success,
                        "the normal decision committed");
                checks.equal(V51Enums.DecisionAction.SHADOW,result.runtime.authorized.action,
                        R30DecisionChainAndroidTest.authorityTraceR24(result.runtime));
                var audit=result.runtime.opportunityAuditR922;
                checks.require(audit!=null&&!audit.gateEligible,"traceable denial");
                checks.equal("RELEASE_BOUNDARY",audit.gateCode,"blocked by isolated package identity");
                checks.require(result.runtime.contract.certifiedPrediction!=null,"a synthetic proof was presented");
                checks.record("gate",audit.gateCode);
                long delay=fixture.deadline-System.currentTimeMillis();
                checks.require(delay>0&&delay<=60_000L,"original one-period predraw budget");
                SystemClock.sleep(delay);
                Models.Draw opened=OriginalGateR24AndroidTest.outcome(fixture.target,fixture.deadline);
                checks.equal(1,fixture.store.saveDraws(java.util.Collections.singletonList(opened)),
                        "the original owner persisted the next synthetic draw");
                new SettlementEngine().settleFastByLatestDraw(fixture.store,opened);
                verifyInspectionShadowR24(fixture.store,checks,fixture.target);
                File parent=saved.getParentFile();
                checks.require(parent.isDirectory()||parent.mkdirs(),"isolated directory");
                fixture.db.execSQL("VACUUM INTO ?",new Object[]{saved.getPath()});
                checks.require(saved.isFile()&&saved.length()>0,"the frozen database was persisted");
            }
            checks.equal(network,ApiClient.connectionAttemptsR24(),"offline");
        });
    }

    @Test public void reopenInspectionShadowAfterProcessRestartAndRetrySameIssue()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            requireShadowScopeR24(app,checks);
            long network=ApiClient.connectionAttemptsR24();
            File original=app.getDatabasePath(AppConfig.DB_NAME);
            checks.require(original.isFile()&&original.length()>0,"requires first process database");
            DbStore store=new DbStore(app);
            try{
                String target;
                try(Cursor c=store.readable().rawQuery("SELECT target_issue FROM "
                        +DbHelper.TABLE_R35_SHADOW_OBSERVATION+" WHERE pre_draw_frozen=1",null)){
                    checks.require(c.moveToFirst(),"recover prior prediction");target=c.getString(0);
                    checks.require(!c.moveToNext(),"one prior prediction");
                }
                verifyInspectionShadowR24(store,checks,target);
            }finally{store.close();}
            checks.equal(network,ApiClient.connectionAttemptsR24(),"offline replay");
        });
    }

    private static void verifyInspectionShadowR24(DbStore store,Field173NativeEvidence.Checks checks,
                                                   String target)throws Exception{
        SQLiteDatabase db=store.readable();
        var terminal=SettlementTaskStoreR36.terminal(store,target);
        Models.Draw draw=store.getDrawByIssue(target);
        checks.require(terminal!=null&&draw!=null&&draw.isValid(),"terminal and original draw");
        checks.equal("COMPLETED",terminal.status,"completed shadow settlement");
        checks.require(terminal.settlementHash!=null&&terminal.settlementHash.matches("[0-9a-f]{64}")
                &&terminal.completedAt>=draw.openTime,"settlement identity and clock");
        var engine=new SettlementEngine();
        engine.settleFastByLatestDraw(store,draw);
        var retry=SettlementTaskStoreR36.terminal(store,target);
        checks.require(retry!=null,"terminal after repeat");
        checks.equal(terminal.status,retry.status,"unchanged terminal outcome");
        checks.equal(terminal.settlementHash,retry.settlementHash,"unchanged settlement");
        checks.equal(terminal.completedAt,retry.completedAt,"unchanged terminal time");
        for(String table:java.util.List.of("trades",ExactOriginR24.TABLE,ExposureResultR24.TABLE,
                "r974_exact_real_receipt"))
            checks.equal(0L,DatabaseUtils.longForQuery(db,"SELECT count(*) FROM "+table,null),
                    "no formal output "+table);
        long deadline;
        try(Cursor c=db.rawQuery("SELECT s.record_hash,s.history_hash,s.decision_action,s.commit_at,"
                +"s.deadline_at,s.settled_at,s.actual_number,s.position,s.n1,s.n2,s.n3 FROM "
                +DbHelper.TABLE_R35_SHADOW_OBSERVATION+" s JOIN v57_analysis_request_r36 r"
                +" ON s.target_issue=r.target_issue AND s.base_issue=r.base_issue AND s.history_hash=r.history_hash"
                +" AND s.record_hash=r.canonical_hash AND s.deadline_at=r.deadline_at AND s.commit_at=r.finished_at"
                +" WHERE s.target_issue=? AND s.pre_draw_frozen=1 AND r.status='CANONICAL_COMMITTED'",new String[]{target})){
            checks.require(c.moveToFirst(),"matching committed prediction");
            checks.equal("SHADOW",c.getString(2),"shadow role only");deadline=c.getLong(4);
            checks.require(c.getLong(3)>0&&c.getLong(3)<deadline&&deadline==draw.openTime
                    &&c.getLong(5)>=draw.openTime,"prediction and settlement clocks");
            int position=c.getInt(7);
            checks.require(position>=1&&position<=10&&DecisionGateEngine.b12K3(c.getInt(8),c.getInt(9),c.getInt(10)),
                    "a single legal K3 at a single position");
            checks.equal(draw.numbers[position-1],c.getInt(6),"exact observed number");
            checks.record("prediction",c.getString(0));checks.record("history",c.getString(1));
            checks.record("position",position);checks.record("actual",c.getInt(6));
            checks.record("k3",java.util.Arrays.asList(c.getInt(8),c.getInt(9),c.getInt(10)));
            checks.record("settledAt",c.getLong(5));
            checks.require(!c.moveToNext(),"one linked prediction");
        }
        checks.record("target",target);checks.record("settlement",terminal.settlementHash);
        checks.record("terminalAt",terminal.completedAt);checks.record("formalRows",0);
        checks.record("processId",android.os.Process.myPid());
        checks.database("ENGINEERING_SHADOW_RESTART",target,deadline,RuntimeObservationScopeR341.databaseIdentity(db));
    }

}
