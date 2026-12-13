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

    public static ResearchWriteQueueR27.Batch preparedR24(StoreR27.EvolutionSink sink,SQLiteDatabase db){
        return sink.preparedRowsR24(db);
    }
    public static void completedR24(EvolutionLoopR27 loop,StoreR27.EvolutionSink sink,SQLiteDatabase db){
        loop.commitActualTrainingR24(sink.batch,db);
    }
    // A false return is a yielded or rolled back attempt. Keep the exact
    // immutable inputs while servicing the existing health queue between attempts.
    public static boolean writeR24(DbStore store,ResearchWriteQueueR27 queue,String kind,ResearchWriteQueueR27.Batch batch){
        long stop=System.nanoTime()+30_000_000_000L;
        do{
            R344B05CheckpointNativeTest.drainWriter(store);
            if(queue.submit(kind,batch,Thread.currentThread()::isInterrupted))return true;
            if(Thread.currentThread().isInterrupted())return false;
        }while(System.nanoTime()<stop);
        return false;
    }
    public static void seedExpertComparisons(DbStore store,SQLiteDatabase db,EvalContextR27 eval,long revision,
            ResearchWriteQueueR27 queue,Field173NativeEvidence.Checks checks)throws Exception {
        PolicyAstR27.Node freq=PolicyAstR27.leaf("freq",1,32);
        PolicySpecR27 parent=expertPolicy(PolicyAstR27.op("sub",freq,freq));
        int generation=7;
        StoreR27.EvolutionSink records=new StoreR27.EvolutionSink(RuntimeR27.LOOP,eval.data.issues[0]);
        records.policy(parent,"ENGINEERING_REPLAY_INPUT","bounded SELECT comparison",0,eval.data.datasetHash);
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.births=1;cfg.minPerFamily=0;cfg.expertShare=0;cfg.i00PerGeneration=0;
        try(FeatureCacheR27 cache=new FeatureCacheR27(eval.data);EvolutionLoopR27 fixture=new EvolutionLoopR27(
                cfg,cache,records,System::currentTimeMillis)){
            fixture.generation=generation;fixture.step();fixture.step();
            Map<String,String> tickets=new LinkedHashMap<>();
            for(String expert:new String[]{"E03","E04"}){
                PolicySpecR27 child=parent.withAst(expert.equals("E03")?freq:PolicyAstR27.op("neg",freq),
                        IdeaFamilyR27.meta("EXPERT:"+expert,"EXPERT_PROPOSAL",generation,344037,"controlled",parent.policyHash()));
                ExpertProposalsR27.Proposal offer=new ExpertProposalsR27.Proposal(expert,"KNOWN_FREQUENCY",
                        "held-out comparison",child.ast.toString(),"frequency","no supported loss interval",child);
                String ticket=ExpertTraceR24.issue(offer,eval.data.datasetHash,generation,tickets.size(),0,null);
                records.expert(offer,generation);tickets.put(child.policyHash(),ticket);
                fixture.addPendingForTest(child);
            }
            checks.require(writeR24(store,queue,"B08_ORIGINAL_EXPERT_INPUTS",records.batch),"expert input persisted using existing owners");
            checks.require(ResearchObservatoryR30R1.points(ResearchObservatoryR30R1.stored("R09",eval,db,null)).isEmpty(),
                    "unadmitted prescriptions cannot influence expert weights");
            StoreR27.EvolutionSink gate=new StoreR27.EvolutionSink(RuntimeR27.LOOP,eval.data.issues[0]);
            fixture.setSink(gate);fixture.revalidateResearchAdmissions(db);fixture.step();
            for(Map.Entry<String,String> item:tickets.entrySet()){
                String outcome=fixture.pendingState(item.getKey());
                checks.equal("BORN",outcome,"original gate");
                ExpertTraceR24.gate(gate.batch,item.getValue(),eval.data.datasetHash,generation,item.getKey(),outcome,
                        "controlled SELECT comparison",System.currentTimeMillis());
            }
            fixture.commitResearchAdmissions(gate.batch,System.currentTimeMillis());
            checks.require(writeR24(store,queue,"EVOLUTION_STEP",gate.preparedRowsR24(db)),"actual expert births");
        }
        Map<String,Object> frame=ResearchObservatoryR30R1.stored("R09",eval,db,null);
        Map<String,Object> direction=new LinkedHashMap<>();
        for(Object value:ResearchObservatoryR30R1.points(frame)){
            Map<?,?> point=(Map<?,?>)value;
            checks.require(Boolean.TRUE.equals(point.get("gateVerifiedR24")),"current original gate proof required");
            direction.put((String)point.get("expert"),point);
        }
        checks.equal(2,direction.size(),"paired SELECT read both original expert inputs");
        checks.require(((Number)((Map<?,?>)direction.get("E03")).get("lower")).doubleValue()>0
                &&((Number)((Map<?,?>)direction.get("E04")).get("upper")).doubleValue()<0,"measured improvements have opposite directions");
        checks.record("expertComparisons",direction);
        String measure=ResearchMeasureKindR31.EXPERT_EXECUTABLE_CREDIT.name();
        checks.require(writeR24(store,queue,"RESEARCH_OBSERVATORY",ResearchObservatoryR30R1.product(
                "R09",measure,eval,revision,frame,0,System.currentTimeMillis())),"expert projection committed with original measure");
    }

    private static PolicySpecR27 expertPolicy(PolicyAstR27.Node node){
        return new PolicySpecR27(node,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                IdeaFamilyR27.meta("I09","ENGINEERING_VARIANT",0,344037,"known-input research comparison"));
    }

    public static void verifyElectedMatrix(DbStore store,Field173NativeEvidence.Checks checks)throws Exception {
        final int training=3400, startMeta=1500, validation=2800, population=8;
        long until=android.os.SystemClock.elapsedRealtime()+180000L;
        while(!StrategySchemaSU1.ready(store.readable())){
            com.ethk3.novaonepro.ResearchSchemaCoordinatorR926.StepResult step=
                com.ethk3.novaonepro.ResearchSchemaCoordinatorR926.ensureStrategyStorageOneStep(store.coordinatorForResearchR952());
            if(step.cause!=null && !ResearchWriteQueueR27.writerBusy(step.cause))throw new IllegalStateException(step.detail,step.cause);
            if(android.os.SystemClock.elapsedRealtime()>until)throw new AssertionError("SU1 source clock migration: "+step.detail);
        }
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(com.ethk3.novaonepro.DatabaseCoordinator.WriteContext.of(
                com.ethk3.novaonepro.DatabaseCoordinator.WriteClass.MIGRATION,"B08_F15_SCHEMA"),w->{
            StrategySchemaSU2.ensure(w);
            return 0;
        });
        long first=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1("202610240001");
        ReplayDatasetR27 random=ReplayDatasetR27.synthetic(training+400,344038,new int[0]);
        int[][] supply=new int[random.size()][];
        for(int i=0;i<random.size();i++){
            supply[i]=random.draws[i].clone();
            // Declared engineering signal, with the real calibration warmup and action threshold.
            if(i%5!=0)for(int j=0;j<10;j++)if(supply[i][j]==1){
                supply[i][j]=supply[i][0];supply[i][0]=1;break;
            }
        }
        List<Models.Draw> canonical=new ArrayList<>();
        long past=System.currentTimeMillis()-60000L*(training+1);
        for(int t=0;t<training;t++)canonical.add(matrixDraw(supply[t],first+t,past+t*60000L));
        checks.equal(training,R344B05CheckpointNativeTest.saveHistory(store,canonical),"canonical training window");
        FoundryCampaignR26.Snapshot snap=FoundryCampaignR26.capture(store);
        checks.require(snap!=null && snap.draws.length==training,"original frozen campaign snapshot");
        byte[] bytes=snap.encode();
        String source=LiveStateR26.hash(bytes), campaign="B08-"+source.substring(0,20), owner="B08-SU2-owner";
        String abi=com.ethk3.novaonepro.ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256;
        ModelReplaySU2.Library library=new ModelReplaySU2.Library(snap.draws,12L<<20,source,snap.through,null);
        ModelEvolutionSU2.State state=new ModelEvolutionSU2.State();
        checks.equal(null,MatrixSnapshotSU2.completedF15(true,state,library,snap.through),"no F15 has no snapshot");
        ModelGenomeSU2 seed=new ModelGenomeSU2(java.util.Collections.singletonList(ModelEvolutionSU2.defaultAtomNet()),
                "STATIC",false,"MASS",.15,.2,true);
        state.population.add(new ModelEvolutionSU2.Ranked(seed,"bounded engineering starting population","",""));
        ModelEvolutionSU2 evolution=new ModelEvolutionSU2(library,344038,startMeta,2500,250,true);
        evolution.campaign(state,new ModelEvolutionSU2.Eras(startMeta,validation,validation,training),1,population,1);
        checks.equal(population,state.population.size(),"original campaign evaluated the registered population");
        LegacyGenerationR26.bind(state,library,new HashMap<>());
        CommitteeSU2 committee=state.committees.get("F15");
        checks.require(committee!=null,"original campaign elected the F15 committee");
        checks.equal(null,MatrixSnapshotSU2.completedF15(false,state,library,snap.through),"unfinished campaign rejected");
        MatrixSnapshotSU2.Data matrix=MatrixSnapshotSU2.completedF15(true,state,library,snap.through);
        org.json.JSONObject explanation=new org.json.JSONObject(matrix.json).getJSONObject("atomic_explanation");
        checks.require(explanation.has("r2") && Double.isFinite(explanation.getDouble("r2")),
                "the full calibration window supplies the original numerical explanation");
        String genome=committee.key(), publication=campaign+"-matrix";
        long now=System.currentTimeMillis();
        SQLiteDatabase db=store.readable();
        RuntimeCoordinatorR26.Claim claim=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
            RuntimeCoordinatorR26.controlContextR31("B08_SU2_BOUNDED_CAMPAIGN"),w->{
                w.execSQL("INSERT INTO r26_legacy_campaign(campaign_id,snapshot_hash,snapshot,source_through,source_first,numerical_abi,updated_at) VALUES(?,?,?,?,?,?,?)",
                        new Object[]{campaign,source,bytes,snap.through,first,abi,now});
                w.execSQL("INSERT INTO su2_campaign(campaign_id,through_sequence,dev_start,dev_end,val_start,val_end,generations,population,status,started_at) VALUES(?,?,?,?,?,?,1,?,'RUNNING',?)",
                        new Object[]{campaign,snap.through,startMeta,validation,validation,training,population,now});
                w.execSQL("INSERT OR IGNORE INTO r26_session(session_id,user_enabled,boot_id,state,heartbeat,actual_progress) VALUES(?,1,?,'RUNNING',?,0)",
                        new Object[]{owner,IssueTimelineWriterR30.bootId(),now});
                w.execSQL("INSERT OR IGNORE INTO r26_task(task_id,lane,mechanism,status) VALUES('legacy-generation','P2','REPLAY','READY')");
                return RuntimeCoordinatorR26.claimWithinR31(w,"legacy-generation",owner,"R26",null);
            });
        checks.require(claim!=null,"durable bounded campaign writer claim");
        try(ModelPublicationR31.Plan plan=new ModelPublicationR31.Plan(publication,"LEGACY",source,
                EventFrameBuilderSU1.generation(db),ModelPublicationR31.evolutionVersion(db),now)){
            ModelStoreSU2.prepareCommitteeR31(plan,committee,"F15",campaign,snap.through,state.committeeJudge);
            ModelStoreSU2.prepareEvolutionR31(plan,campaign,state,null);
            MatrixStoreSU2.prepareR31(plan,genome,snap.through,matrix);
            plan.put("LEGACY_META","1",campaign,0,1L,state.population.size(),state.effectiveGenerations,abi);
            ModelPublicationR31.stageAndPublish(store,claim,plan);
        }
        checks.equal(1L,android.database.DatabaseUtils.longForQuery(db,
                "SELECT count(*) FROM su2_matrix_snapshot s JOIN su2_model_genome g ON g.genome_key=s.genome_key "
                +"JOIN r26_legacy_campaign c ON c.campaign_id=g.born_campaign JOIN r31_model_publication p ON p.source_hash=c.snapshot_hash "
                +"WHERE c.status='DONE' AND p.status='PUBLISHED' AND p.publication_id=? AND s.available_at IS NULL AND g.tier='F15'",
                new String[]{publication}),"exact published F15 initially lacks post-commit observation");
        MatrixStoreSU2.markAvailable(store,genome,snap.through,System.currentTimeMillis());
        ModelLiveSU2.Hub hub=new ModelLiveSU2.Hub();
        CommitteeLiveSU2 live=new CommitteeLiveSU2(committee,hub,startMeta,2500,250);
        for(int[] draw:snap.draws){live.decide();live.settle(draw);hub.update(draw);}
        long acted=-1; String pending=null,settled=null;
        List<Models.Draw> forward=new ArrayList<>();
        for(int t=training;t<supply.length;t++){
            ModelLiveSU2.Decision action=live.decide();
            long sequence=first+t, freeze=System.currentTimeMillis(), open=freeze+2;
            if(action.act) {
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B08_SU2_FROZEN_ACTION",w->{
                    ModelStoreSU2.insertDecision(w,genome,sequence,action,freeze,open);
                    ModelStoreSU2.insertDecision(w,state.committees.get("F30").key(),sequence,action,freeze,open);
                    return 0;
                });
            }
            android.os.SystemClock.sleep(3);
            forward.add(matrixDraw(supply[t],sequence,open));
            live.settle(supply[t]);hub.update(supply[t]);
            if(action.act){
                checks.equal(forward.size(),R344B05CheckpointNativeTest.saveHistory(store,forward),"canonical post-freeze inputs");
                String target=com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(sequence+1);
                for(int i=0;i<10;i++){pending=MatrixStoreSU2.maintain(store,target);if(!pending.startsWith("SU2_MATRIX_GRADED"))break;}
                checks.equal("SU2_MATRIX_WAITING_SETTLEMENT",pending,"frozen action awaits its original settlement");
                checks.equal(sequence-1,android.database.DatabaseUtils.longForQuery(db,
                        "SELECT graded_through FROM su2_matrix_snapshot WHERE genome_key=?",new String[]{genome}),"pending original blocks cursor");
                int[] original=supply[t];
                int graded=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("B08_SU2_SETTLE_ORIGINAL",
                        w->ModelStoreSU2.settle(w,sequence,original,System.currentTimeMillis()));
                checks.equal(2,graded,"settled both distinct genome inputs");
                settled=MatrixStoreSU2.maintain(store,target);
                checks.equal("SU2_MATRIX_GRADED:1",settled,"only published matching genome consumed");
                checks.equal("SU2_MATRIX_UP_TO_DATE",MatrixStoreSU2.maintain(store,target),"duplicate maintenance");
                acted=sequence;break;
            }
        }
        checks.require(acted>snap.through,"committee issued a forward action in the bounded window");
        checks.equal(1L,android.database.DatabaseUtils.longForQuery(db,
                "SELECT consumed_actions FROM su2_matrix_snapshot WHERE genome_key=? AND checkpoint_sequence=?",
                new String[]{genome,Long.toString(snap.through)}),"one actual original action");
        MatrixFreezeR24.Snapshot originalMatrix=MatrixFreezeR24.load(db,genome,snap.through);
        checks.require(originalMatrix!=null,"F15 source and publication reopen");
        Map<String,Object> verifiedAction=MatrixFreezeR24.readActions(db,originalMatrix);
        checks.equal(1,verifiedAction.get("checkedActions"),"independent proof of one frozen F15 consumption");
        checks.equal(true,verifiedAction.get("scanComplete"),"original F15 consumption checked");
        checks.record("supportR24",verifiedAction);
        checks.record("source",source);checks.record("genome",genome);checks.record("publication",publication);
        checks.record("through",snap.through);checks.record("action",acted);checks.record("beforeSettlement",pending);
        long evaluated=android.database.DatabaseUtils.longForQuery(db,
                "SELECT evaluated FROM su2_campaign WHERE campaign_id=? AND population=? AND status='DONE'",
                new String[]{campaign,Integer.toString(population)});
        checks.equal((long)population,evaluated,"published election evaluated its complete registered population");
        checks.record("evaluatedPopulation",evaluated);
        checks.record("afterSettlement",settled);checks.record("consumed",1);
        checks.record("matrixSha256",StatsR27.sha256(matrix.json));
        checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",source,"bounded original campaign, committee, publication and settled action");
    }

    private static Models.Draw matrixDraw(int[] values,long ordinal,long open){
        Models.Draw draw=new Models.Draw();
        draw.issue=com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
        draw.openTime=open;draw.fetchTime=open+1;System.arraycopy(values,0,draw.numbers,0,10);
        return draw;
    }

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
