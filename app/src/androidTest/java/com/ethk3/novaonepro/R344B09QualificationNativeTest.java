package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.EvidenceContractStoreR31;
import com.ethk3.novaonepro.strategyv2.FactoryCapabilityStoreR31;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.ResearchWriteQueueR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class R344B09QualificationNativeTest {
    private static final String REGISTRY="r31-risk-contract";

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
