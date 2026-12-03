package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.R344B05CheckpointNativeTest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class R344ConfirmationProjectionTest {
    private static final String PARENT = StatsR27.sha256("R11 parent");
    private static final String CHILD = StatsR27.sha256("R11 child");

    /** Enter the existing pre-draw freeze owner on an isolated, device-written history. */
    public static void verifyModelFreezes(DbStore store, FeatureCacheR27 archive,
            ModelSurfaceProviderR30.FrozenModelRef ref, Field173NativeEvidence.Checks checks) throws Exception {
        ReplayDatasetR27 data=archive.data;
        long target=data.ordinals[data.size()-1]+1;
        Map<Integer,PolicySpecR27> specs=new LinkedHashMap<>();
        IdeaI08NeuralRepresentationR27 family=new IdeaI08NeuralRepresentationR27();
        try(EvalContextR27 eval=new EvalContextR27(archive,SplitR27.of(data,null),null)){
            IdeaFamilyR27.Context ctx=new IdeaFamilyR27.Context();
            ctx.evaluation=eval;
            StatsR27.SplitMix rng=new StatsR27.SplitMix(344036);
            for(int i=0;i<4000 && specs.size()<10;i++){
                PolicySpecR27 spec=family.generate(rng,ctx);
                if(spec.ast.modelPositions==(1<<(spec.position-1)) && "zscore".equals(spec.ast.op))
                    specs.putIfAbsent(spec.position,spec);
            }
        }
        checks.equal(10,specs.size(),"I08 generated a policy using every available position");
        SQLiteDatabase db=store.readable();
        String owner="B08-I08-PIT-owner", task="r27-live";
        List<Models.Draw> history=new ArrayList<>();
        long anchor=System.currentTimeMillis()-60000L*data.size();
        for(int i=0;i<data.size();i++){
            Models.Draw draw=new Models.Draw();
            draw.issue=data.issues[i];draw.openTime=anchor+i*60000L;draw.fetchTime=draw.openTime+1;
            System.arraycopy(data.draws[i],0,draw.numbers,0,10);
            history.add(draw);
        }
        checks.equal(history.size()-1,R344B05CheckpointNativeTest.saveHistory(store,history.subList(0,history.size()-1)),
                "canonical engineering history");
        RuntimeCoordinatorR26.Claim claim=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
            RuntimeCoordinatorR26.controlContextR31("B08_MODEL_FREEZE_LEASE"),w->{
                w.execSQL("INSERT OR IGNORE INTO r26_session(session_id,user_enabled,boot_id,state,heartbeat,actual_progress) VALUES(?,1,?,'RUNNING',?,0)",
                        new Object[]{owner,IssueTimelineWriterR30.bootId(),System.currentTimeMillis()});
                w.execSQL("INSERT OR IGNORE INTO r26_task(task_id,lane,mechanism,status) VALUES(?,'P2','REPLAY','READY')",new Object[]{task});
                for(PolicySpecR27 spec:specs.values()){
                    long now=System.currentTimeMillis();
                    if(!FutureModelRegistrationR34.register(w,spec.policyHash(),ref,now))
                        throw new IllegalStateException("B08_MISSING_PREREGISTERED_MODEL");
                    w.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"
                            +" VALUES(?,?,?,?,?,'OBSERVE','ISOLATED_ENGINEERING_INPUT',?,?)",
                            new Object[]{spec.policyHash(),spec.fullJson(),spec.temperature,StoreR27.pack(new double[10]),spec.position,now,now});
                    w.execSQL("INSERT INTO r29_qual_calendar VALUES(?,?,?,'ENGINEERING_SYNTHETIC')",
                            new Object[]{spec.policyHash(),target,now});
                }
                return RuntimeCoordinatorR26.claimWithinR31(w,task,owner,"R27",null);
            });
        checks.require(claim!=null,"original writer granted the freeze lease");
        Models.Draw head=history.get(history.size()-1);
        head.openTime=System.currentTimeMillis()-1000;head.fetchTime=head.openTime+1;
        checks.equal(1,R344B05CheckpointNativeTest.saveHistory(store,java.util.Collections.singletonList(head)),"canonical pre-draw head");
        try(RuntimeR27 runtime=new RuntimeR27(store,owner)){
            ResearchPoolR27.Worker worker=runtime.pool().new Worker(db,owner);
            RuntimeCoordinatorR26.bindBackgroundClaim(claim);
            try{
                checks.equal(10L,LiveShadowsR27.freeze(runtime,worker,head.issue,target-1,head.openTime+60000,"('OBSERVE')",true),
                        "original freeze processed ten preregistered observers");
                checks.equal(0L,LiveShadowsR27.freeze(runtime,worker,head.issue,target-1,head.openTime+60000,"('OBSERVE')",true),
                        "same original freeze is idempotent");
            }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        }
        Map<String,Object> frozen=new LinkedHashMap<>();
        String sql="SELECT c.position,c.policy_hash,c.probability_hash,s.trained_through_ordinal,f.frozen_at,f.deadline_at "
                +"FROM r30_model_call c JOIN r30_model_surface s ON s.model_hash=c.model_hash AND s.position=c.position "
                +"AND s.target_ordinal=c.target_ordinal AND s.probability_hash=c.probability_hash "
                +"JOIN r27_live_frozen f ON f.policy_hash=c.policy_hash AND f.target_ordinal=c.target_ordinal AND f.frozen_at=c.frozen_at "
                +"JOIN r34_r27_future_model m ON m.experiment_id=f.policy_hash AND m.model_hash=s.model_hash "
                +"WHERE c.target_ordinal=? AND c.model_hash=? AND c.status='MATCHED' AND f.status='FROZEN'";
        try(Cursor cur=db.rawQuery(sql,new String[]{Long.toString(target),ref.modelHash})){
            while(cur.moveToNext()){
                int pos=cur.getInt(0);
                checks.equal(specs.get(pos).policyHash(),cur.getString(1),"original I08 policy "+pos);
                checks.equal(ref.trainedThroughOrdinal,cur.getLong(3),"frozen model training watermark "+pos);
                checks.require(cur.getLong(4)<cur.getLong(5),"original freeze before deadline");
                checks.require(frozen.put(Integer.toString(pos),Map.of("policy",cur.getString(1),"probabilityHash",cur.getString(2),
                        "target",target,"frozenAt",cur.getLong(4),"deadline",cur.getLong(5),"modelHash",ref.modelHash))==null,
                        "one original for position "+pos);
            }
        }
        checks.equal(10,frozen.size(),"ten exact original model calls joined to frozen actions");
        checks.record("frozenCalls",frozen);
    }

    @Test public void plotsOriginalGainsAndKeepsVerificationSeparate() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            ReplayDatasetR27 data = ReplayDatasetR27.synthetic(1800, 8411L, new int[0]);
            try (SQLiteDatabase db = SQLiteDatabase.create(null);
                 EvalContextR27 eval = new EvalContextR27(new FeatureCacheR27(data), SplitR27.of(data, null), null)) {
                for (String ddl : FrozenConfirmationStoreR30.DDL) db.execSQL(ddl);
                String positive = paired("positive", data.datasetHash, CHILD, true, .09, .04, null);
                String negative = paired("negative", data.datasetHash, CHILD, false, -.06, -.12, -.02);
                String uncertain = paired("cross-zero", data.datasetHash, CHILD, false, .02, -.03, .07);
                insert(db, data.datasetHash, "positive", true, positive);
                insert(db, data.datasetHash, "negative", false, negative);
                insert(db, data.datasetHash, "cross-zero", false, uncertain);
                insert(db, data.datasetHash, "wrong-child", true,
                        paired("wrong-child", data.datasetHash, PARENT, true, .7, .6, .8));
                insert(db, data.datasetHash, "legacy", true, JsonR27.write(Map.of("taskKey", "legacy",
                        "datasetHash", data.datasetHash, "status", "COMPLETED", "pairedLcbVsPrevious", .31)));
                insert(db, data.datasetHash, "malformed", false, "{");

                Map<String, Object> frame = ResearchObservatoryR30R1.stored("R11", eval, db, null);
                Map<String, Map<?, ?>> points = new HashMap<>();
                for (Object value : ResearchObservatoryR30R1.points(frame)) {
                    Map<?, ?> row = (Map<?, ?>) value;
                    points.put((String) row.get("label"), row);
                }
                checks.equal("CONFIRM", frame.get("role"), "original read-only role");
                checks.equal(true, frame.get("formalReadOnly"), "formal display has no training consumer");
                checks.equal(6, points.size(), "invalid and legacy originals remain represented");
                checks.equal(.09, points.get("positive").get("value"), "positive source mean");
                checks.equal(.04, points.get("positive").get("lower"), "one-sided bound");
                checks.equal(null, points.get("positive").get("upper"), "missing upper bound stays unknown");
                checks.equal(-.06, points.get("negative").get("value"), "negative source mean");
                checks.equal(false, points.get("negative").get("verified"), "verified is an independent field");
                checks.equal(-.03, points.get("cross-zero").get("lower"), "cross-zero original lower bound");
                checks.equal(.07, points.get("cross-zero").get("upper"), "cross-zero original upper bound");
                checks.equal(PARENT, points.get("cross-zero").get("parentHash"), "exact paired parent");
                for (String key : List.of("wrong-child", "legacy", "malformed")) {
                    checks.equal(null, points.get(key).get("value"), key + " never becomes a numerical point");
                }
                checks.equal("UNKNOWN_RESULT_FORMAT", points.get("malformed").get("pairStatus"), "input damage is visible");
                checks.equal(StatsR27.sha256(uncertain), points.get("cross-zero").get("resultSha256"), "exact result digest");
                checks.require(String.valueOf(points.get("cross-zero").get("details")).contains("experiment-cross-zero"),
                        "existing panel details show the exact experiment reference");
                try (Cursor original = db.rawQuery("SELECT result_json FROM r30_frozen_confirm WHERE task_key='cross-zero'", null)) {
                    checks.require(original.moveToFirst(), "original preserved by projection");
                    checks.equal(uncertain, original.getString(0), "display left source bytes unchanged");
                }
                checks.database("ENGINEERING_SYNTHETIC", "202611250521", 100, data.datasetHash);
                checks.record("pairedResultHashes", List.of(StatsR27.sha256(positive), StatsR27.sha256(negative),
                        StatsR27.sha256(uncertain)));
                checks.record("formalRole", frame.get("role"));
                checks.record("points", points);
            }
        });
    }

    private static String paired(String task, String dataset, String child, boolean verified,
                                 double mean, double lower, Double upper) {
        Map<String, Object> measured = new LinkedHashMap<>(Map.of("metric", VerifiedImprovementR31.METRIC,
                "status", "PROVISIONAL", "parentHash", PARENT, "childHash", child,
                "meanDifference", mean, "lowerBound", lower, "opportunities", 64L));
        if (upper != null) measured.put("upperBound", upper);
        Map<String, Object> source = Map.of("evidenceRole", "INDEPENDENT_HISTORICAL_CONFIRM_NOT_PROSPECTIVE",
                "taskKey", task, "parentHash", PARENT, "childHash", child, "datasetHash", dataset,
                "windowFrom", 100L, "windowTo", 163L, "pairedSelectCompatibleDescription", measured);
        return JsonR27.write(Map.of("taskKey", task, "datasetHash", dataset, "status", "COMPLETED",
                "verified", verified, "pairedLcbVsPrevious", .31, "pairedImprovementR31", source));
    }

    private static void insert(SQLiteDatabase db, String dataset, String task, boolean verified, String result) {
        db.execSQL("INSERT INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,"
                        + "state,result_json,verified,created_at,completed_at,registration_experiment_id)"
                        + " VALUES(?,?,?,1,1,'{}','DONE',?,?,100,200,?)",
                new Object[]{task, CHILD, dataset, result, verified ? 1 : 0, "experiment-" + task});
    }
}
