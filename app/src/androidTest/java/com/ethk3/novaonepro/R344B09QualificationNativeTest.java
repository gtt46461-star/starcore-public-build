package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.EvidenceContractStoreR31;
import com.ethk3.novaonepro.strategyv2.FactoryCapabilityStoreR31;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.ResearchWriteQueueR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class R344B09QualificationNativeTest {
    private static final String REGISTRY="r31-risk-contract";

    @Test public void incumbentCertifiedLaneCommitsAndSettlesItsTradeOnce() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            try (R30DecisionChainAndroidTest.Fixture fixture=new R30DecisionChainAndroidTest.Fixture()) {
                V51RuntimeOrchestrator.OutcomeR36 decision=
                        R30DecisionChainAndroidTest.originalOwnerAttempt(fixture,"B09_ISOLATED_INCUMBENT");
                checks.require(decision.runtime.success&&decision.commit.success,
                        "normal analysis owner commits the signed decision");
                checks.equal(V51Enums.DecisionAction.BET,decision.runtime.authorized.action,
                        "an incumbent SU2 exact proof reaches the original authorization");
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
                checks.record("predictionProof",proof);
                checks.record("authorization",authorization);
                checks.record("settlement",terminal.settlementHash);
                checks.record("terminalAt",terminal.completedAt);
                checks.record("duplicateDecision",replay.action.name());
                checks.database("ENGINEERING_INCUMBENT_SU2",fixture.target,fixture.deadline,
                        RuntimeObservationScopeR341.databaseIdentity(fixture.db));
            }
        });
    }

    @Test public void originalCalibrationAndSettlementFencesRejectCrossedIdentity() throws Exception {
        Field173NativeEvidence.run((app,checks) -> {
            R342QualificationTestCases.scheduledCalibrationFence(app);
            R342QualificationTestCases.settledIdentityFence(app);
            checks.record("scheduledPredrawFence","EARLY_VISIBLE_BASE_ACCEPTED_AND_LATE_OR_DIRTY_BASE_REJECTED");
            checks.record("terminalFence","WRONG_TRADE_WRONG_LABEL_AND_DUPLICATE_K3_REJECTED");
            checks.noDatabase("ENGINEERING_SYNTHETIC","temporary isolated in-memory clock and exact terminal original");
        });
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
                Field173NativeEvidence.prepareResearchSchema(store);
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
}
