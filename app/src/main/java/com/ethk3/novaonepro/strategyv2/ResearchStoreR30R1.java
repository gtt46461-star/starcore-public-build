package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** Typed facts are written by the original artifact transaction, never by a scheduler heartbeat. */
public final class ResearchStoreR30R1 {
    private ResearchStoreR30R1(){}
    // R344-017. The links are written only by a newly inserted production object in its original transaction.
    static final String WINDOW_R344 = "r344_research_task_window";
    static final String OBJECT_R344 = "r344_research_object";
    private static final String[] FUNNEL_DDL_R344 = {
        "CREATE TABLE "+WINDOW_R344+"(source_commit TEXT NOT NULL,owner TEXT NOT NULL,task TEXT NOT NULL,"
            +"attempt INTEGER NOT NULL,claimed INTEGER NOT NULL,prepared INTEGER NOT NULL,admitted INTEGER NOT NULL,"
            +"waits INTEGER NOT NULL,no_event INTEGER NOT NULL,control INTEGER NOT NULL,last_fence INTEGER NOT NULL,"
            +"PRIMARY KEY(source_commit,owner,task))",
        "CREATE TABLE "+OBJECT_R344+"(source_commit TEXT NOT NULL,owner TEXT NOT NULL,kind TEXT NOT NULL,object_id TEXT NOT NULL,"
            +"task TEXT NOT NULL,fence INTEGER NOT NULL,input_hash TEXT NOT NULL,commit_key TEXT NOT NULL,payload_hash TEXT NOT NULL,"
            +"content_hash TEXT NOT NULL,contract_hash TEXT NOT NULL,recorded_at INTEGER NOT NULL,"
            +"PRIMARY KEY(source_commit,owner,kind,object_id))",
        "CREATE INDEX r344_research_object_owner ON "+OBJECT_R344+"(source_commit,owner,recorded_at DESC)"
    };

    public static String[] funnelDefinitionsR344() { return FUNNEL_DDL_R344.clone(); }

    static final class PreparedObject {
        final String kind, id, hash, contract;
        private PreparedObject(String kind,String id,String hash,String contract) {
            this.kind=kind;this.id=id;this.hash=hash;this.contract=contract;
        }
        static PreparedObject from(String sql,Object[] args) {
            if(args==null || args.length==0 || !(args[0] instanceof String))return null;
            String id=(String)args[0];
            if(sql.startsWith("INSERT OR IGNORE INTO r30r1_analysis_run ") || sql.startsWith("INSERT OR IGNORE INTO r30r1_analysis_run(")) {
                if(args.length<12 || !com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26.equals(args[4])
                        || !("COMMITTED".equals(args[9]) || "INPUT_DATASET_PINNED".equals(args[9]))
                        || !(args[10] instanceof String) || !(args[8] instanceof String) || !validHashR344(id)
                        || !validHashR344((String)args[8]) || ((String)args[10]).isEmpty())return null;
                return new PreparedObject("RUN",id,StatsR27.sha256((String)args[10]),(String)args[8]);
            }
            return null;
        }
    }

    private static boolean validHashR344(String value) {
        return value!=null && value.matches("[a-f0-9]{64}") && !value.matches("0{64}");
    }

    static void recordOwnedArtifactR344(SQLiteDatabase db,PreparedObject object,
            com.ethk3.novaonepro.DatabaseCoordinator.CommitIdentityR31 identity,RuntimeCoordinatorR26.Claim claim) {
        if(object==null || identity==null || claim==null || !identity.taskId.equals(claim.task) || !identity.ownerEpoch.equals(claim.owner)
                || identity.fence!=claim.fence || !validHashR344(identity.inputSnapshot) || !validHashR344(identity.commitKey))return;
        if(!SchemaR27.tableExists(db,OBJECT_R344))return;
        RuntimeCoordinatorR26.requireFence(db,claim);
        db.execSQL("INSERT OR IGNORE INTO "+OBJECT_R344+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,claim.owner,object.kind,object.id,claim.task,claim.fence,
                        identity.inputSnapshot,identity.commitKey,identity.payloadHash,object.hash,object.contract,System.currentTimeMillis()});
        if("RUN".equals(object.kind))GrantProducerR24.product(db,claim,object.id,identity.commitKey);
    }

    static void observeWorkR344(SQLiteDatabase db,String task,String owner,RuntimeCoordinatorR26.Claim claim,String reason,
                                boolean wait,boolean control,long prepared,long admitted) {
        if(!SchemaR27.tableExists(db,WINDOW_R344))return;
        String source=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
        db.execSQL("INSERT OR IGNORE INTO "+WINDOW_R344+" VALUES(?,?,?,0,0,0,0,0,0,0,0)",new Object[]{source,owner,task});
        long fence=claim==null?0:claim.fence;
        boolean noEvent=reason!=null && (reason.equals("NO_NEW_EVENT") || reason.startsWith("NO_NEW_EVENT:") || reason.startsWith("NO_NEW_EVENT("));
        db.execSQL("UPDATE "+WINDOW_R344+" SET attempt=attempt+1,claimed=claimed+CASE WHEN ?>last_fence THEN 1 ELSE 0 END,"
                +"prepared=prepared+?,admitted=admitted+?,waits=waits+?,no_event=no_event+?,control=control+?,last_fence=max(last_fence,?)"
                +" WHERE source_commit=? AND owner=? AND task=?",
                new Object[]{fence,prepared,admitted,wait&&!noEvent?1:0,noEvent?1:0,control?1:0,fence,source,owner,task});
    }

    private static Map<String,Object> emptyWorkR344() {
        Map<String,Object> row=new LinkedHashMap<>();
        for(String key:new String[]{"attempt","claim","prepared","admitted","wait","noNewEvent","control","artifactCommitted","consumed","unverified"})row.put(key,0L);
        row.put("artifactWindowLimit",32);
        row.put("sourceCommit",com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26);
        return row;
    }

    /** Bounded snapshot of actual immutable objects and matching commit/consumer receipts. No old rows are backfilled. */
    public static Map<String,Map<String,Object>> ownedWorkR344(SQLiteDatabase db,String owner) {
        Map<String,Map<String,Object>> result=new LinkedHashMap<>();
        if(!SchemaR27.tableExists(db,WINDOW_R344) || !SchemaR27.tableExists(db,OBJECT_R344))return result;
        String[] scope={com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,owner};
        String[] fields={"attempt","claim","prepared","admitted","wait","noNewEvent","control"};
        try(Cursor c=db.rawQuery("SELECT task,attempt,claimed,prepared,admitted,waits,no_event,control FROM "+WINDOW_R344
                +" WHERE source_commit=? AND owner=? ORDER BY task LIMIT 128",scope)) {
            while(c.moveToNext()){
                Map<String,Object> row=emptyWorkR344();
                for(int i=0;i<fields.length;i++)row.put(fields[i],c.getLong(i+1));
                result.put(c.getString(0),row);
            }
        }
        if (SchemaR27.tableExists(db,"r31_runtime_fault")) {
            String faults="SELECT f.task_id,f.root_fingerprint,f.category FROM r31_runtime_fault f JOIN "+WINDOW_R344
                    +" w ON w.task=f.task_id AND w.owner=f.owner_epoch AND w.last_fence=f.fence"
                    +" WHERE w.source_commit=? AND w.owner=? ORDER BY f.last_wall_ms DESC LIMIT 32";
            try(Cursor c=db.rawQuery(faults,scope)) {
                while(c.moveToNext()) {
                    Map<String,Object> row=result.get(c.getString(0));
                    if(row!=null && !row.containsKey("currentFaultFingerprint")){
                        row.put("currentFaultFingerprint",c.getString(1));
                        row.put("currentFaultCategory",c.getString(2));
                    }
                }
            }
        }
        String links="SELECT a.task,a.object_id,a.content_hash,a.contract_hash,a.commit_key,a.input_hash,a.fence,a.recorded_at,"
                +"r.status,r.contract_hash,r.through_ordinal,CASE WHEN length(CAST(r.summary_json AS BLOB))<=524288 THEN r.summary_json END,"
                +"t.payload_hash,r.dataset_hash,r.source_revision,r.policy_hash FROM "+OBJECT_R344+" a LEFT JOIN r30r1_analysis_run r ON r.run_id=a.object_id AND r.source_commit=a.source_commit"
                +" LEFT JOIN r31_commit_receipt t ON t.commit_key=a.commit_key AND t.payload_hash=a.payload_hash AND t.input_snapshot=a.input_hash"
                +" AND t.task_id=a.task AND t.owner_epoch=a.owner AND t.fence=a.fence WHERE a.source_commit=? AND a.owner=? AND a.kind='RUN'"
                +" ORDER BY a.recorded_at DESC,a.object_id LIMIT 33";
        if(!ready(db)||!SchemaR27.tableExists(db,"r31_commit_receipt")){
            for(Map<String,Object> row:result.values())row.put("artifactsUnavailable",true);
            return result;
        }
        try(Cursor c=db.rawQuery(links,scope)){
            int seen=0;
            while(c.moveToNext()){
                if(++seen>32){for(Map<String,Object> row:result.values())row.put("olderObjectsOutsideWindow",true);break;}
                String task=c.getString(0),run=c.getString(1);
                Map<String,Object> row=result.computeIfAbsent(task,k->emptyWorkR344());
                String body=c.getString(11);
                if(c.isNull(12)||body==null||!c.getString(3).equals(c.getString(9))
                        ||!("COMMITTED".equals(c.getString(8))||"INPUT_DATASET_PINNED".equals(c.getString(8)))
                        ||!c.getString(2).equals(StatsR27.sha256(body))
                        ||!reopenProducerR344(db,run,c.getString(8),c.getString(13),c.getLong(14),c.getString(15),c.getString(3),body)) {
                    row.put("unverified",(long)row.get("unverified")+1);continue;
                }
                row.put("artifactCommitted",(long)row.get("artifactCommitted")+1);
                if(!row.containsKey("lastArtifactHash")){
                    row.put("lastArtifactHash",c.getString(2));row.put("runId",run);row.put("commitKey",c.getString(4));
                    row.put("inputSnapshot",c.getString(5));row.put("fence",c.getLong(6));row.put("recordedAt",c.getLong(7));
                    row.put("throughOrdinal",c.getLong(10));
                }
                String receipt=verifiedConsumerR344(db,scope,run);
                if(receipt!=null){row.put("consumed",(long)row.get("consumed")+1);row.put("consumerReceiptHash",receipt);}
            }
        }
        return result;
    }

    /** Reopen a producer-specific original. Matching hashes of an empty placeholder do not prove work. */
    private static boolean reopenProducerR344(SQLiteDatabase db,String run,String status,String dataset,long revision,
            String policy,String contract,String body) {
        if (!validHashR344(dataset) || !validHashR344(policy) || !validHashR344(contract)) return false;
        try {
            if (ResearchInputPinR30R1.STATUS.equals(status)) {
                if (!run.equals(ResearchInputPinR30R1.id(dataset,revision)) || !contract.equals(StatsR27.sha256(body))) return false;
                if (!PinSnapshotProofR31.known(db,run,contract)) {
                    ResearchInputPinR30R1.Pin pin=ResearchInputPinR30R1.load(db,dataset);
                    if (pin==null || pin.revision!=revision || pin.data.size()==0 || !dataset.equals(pin.data.datasetHash)) return false;
                }
                return ResearchInputPinR30R1.runValid(db,run);
            }
            if (!currentSource(com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,body)) return false;
            try(Cursor measure=db.rawQuery("SELECT 1 FROM r30r1_research_measure WHERE run_id=? AND kind<>'RESEARCH_SOURCE_CONSUMPTION'"
                    +" AND length(measure_key)>0 AND length(kind)>0 AND length(payload_json)>2 LIMIT 1",new String[]{run})) {
                return measure.moveToFirst();
            }
        } catch (IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException | ClassCastException invalid) {
            // A damaged per-run original is unknown. Continue reading the other committed runs.
            return false;
        }
    }

    private static String verifiedConsumerR344(SQLiteDatabase db,String[] scope,String run) {
        String sql="SELECT c.proposal_id,c.child_policy_hash,c.source_generation,c.consumer_version,c.receipt_hash,"
                +"CASE WHEN length(CAST(m.payload_json AS BLOB))<=524288 THEN m.payload_json END"
                +" FROM "+OBJECT_R344+" a JOIN r30r1_consume c ON c.proposal_id=a.object_id AND c.receipt_hash=a.content_hash"
                +" JOIN r30r1_proposal p ON p.proposal_id=c.proposal_id AND p.state='CONSUMED'"
                +" JOIN r30r1_research_measure m ON m.run_id=? AND m.measure_key='CONSUMED_BY:'||c.proposal_id"
                +" AND m.kind='RESEARCH_SOURCE_CONSUMPTION' AND m.parent_hash=c.child_policy_hash AND m.block_id='ORIGINAL_BIRTH_GATE_RECEIPT'"
                +" JOIN r31_commit_receipt t ON t.commit_key=a.commit_key AND t.payload_hash=a.payload_hash AND t.input_snapshot=a.input_hash"
                +" AND t.owner_epoch=a.owner AND t.task_id=a.task AND t.fence=a.fence"
                +" WHERE a.source_commit=? AND a.owner=? AND a.kind='CONSUME' ORDER BY a.recorded_at DESC LIMIT 1";
        try(Cursor c=db.rawQuery(sql,new String[]{run,scope[0],scope[1]})){
            if(!c.moveToFirst())return null;
            String expected=ResearchContractR30R1.hash(c.getString(0)+"|"+c.getString(1)+"|"+c.getLong(2)+"|"+c.getString(3));
            if (!expected.equals(c.getString(4))) return null;
            if (c.isNull(5)) return null;
            Object decoded;
            try {
                decoded=JsonR27.parse(c.getString(5));
            } catch (IllegalArgumentException | IndexOutOfBoundsException | ClassCastException invalid) {
                return null;
            }
            if (!(decoded instanceof Map)) return null;
            Map<?,?> link=(Map<?,?>)decoded;
            return expected.equals(link.get("receiptHash")) && c.getString(0).equals(link.get("proposalId"))
                    && c.getString(1).equals(link.get("childPolicyHash")) && c.getString(3).equals(link.get("consumer"))
                    && Long.valueOf(c.getLong(2)).equals(link.get("generation"))?expected:null;
        }
    }

    public static final class Facts {
        public final long cursor,latest; public final Long pending,oldest,completed; public final String identity;
        public Facts(long cursor,long latest,Long pending,Long oldest,Long completed,String identity){
            if(cursor<0||latest<cursor||pending!=null&&pending<0||identity==null||identity.isEmpty())throw new IllegalArgumentException("INVALID_TYPED_COMMIT_FACTS");
            if(pending!=null&&pending==0&&oldest!=null)throw new IllegalArgumentException("EMPTY_PENDING_HAS_OLDEST");
            this.cursor=cursor;this.latest=latest;this.pending=pending;this.oldest=oldest;this.completed=completed;this.identity=identity;
        }
    }
    public static boolean ready(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('r30r1_analysis_run','r30r1_research_measure','r30r1_proposal','r30r1_consume','r30r1_chart_cache','r30r1_task_progress')",null)){return c.moveToFirst()&&c.getLong(0)==6;}}
    public static void appendOwnedProgress(ResearchWriteQueueR27.Batch batch,long calendar,Facts facts){RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.currentClaimR30();if(claim!=null)appendProgress(batch,claim.task,claim.owner,claim.fence,calendar,facts);}
    public static void appendProgress(ResearchWriteQueueR27.Batch batch,String task,String session,long fence,long calendar,Facts facts){
        // Progress first, then the original final source/deadline guard; both are in the same transaction.
        final com.ethk3.novaonepro.DatabaseCoordinator.WriteCallable<Integer> original=batch.after;
        batch.after=db->{commitProgress(db,task,session,fence,calendar<0?calendar(db):calendar,facts);return original==null?0:original.call(db);};
    }
    public static void commitProgress(SQLiteDatabase db,String task,String session,long fence,long calendar,Facts facts){
        if(!db.inTransaction())throw new IllegalStateException("TYPED_PROGRESS_REQUIRES_ARTIFACT_TRANSACTION");
        ResearchTaskRegistryR30R1.Entry entry=ResearchTaskRegistryR30R1.require(task);
        long now=System.currentTimeMillis();
        try(Cursor c=db.rawQuery("SELECT artifact_identity FROM r30r1_task_progress WHERE task_id=?",new String[]{task})){if(c.moveToFirst()&&facts.identity.equals(c.getString(0)))return;}
        db.execSQL("INSERT OR REPLACE INTO r30r1_task_progress(task_id,owner_version,work_unit,work_cursor,known_latest,pending,oldest_pending_ordinal,last_commit_clock_ordinal,completed_input_ordinal,fence,session_id,updated_at,artifact_identity) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{task,ResearchTaskRegistryR30R1.VERSION,entry.unit.name(),facts.cursor,facts.latest,facts.pending,facts.oldest,calendar<0?null:calendar,facts.completed,fence,session,now,facts.identity});
        if(task.startsWith("r27-"))db.execSQL("UPDATE r26_task SET cursor=?,last_progress=?,steps=steps+1,first_progress_at=CASE WHEN first_progress_at=0 THEN ? ELSE first_progress_at END WHERE task_id=? AND owner=? AND fence=?",new Object[]{facts.cursor,now,now,task,session,fence});
    }
    /** Exact owner adapters. Missing adapters stay UNKNOWN, instead of treating a receipt as a product. */
    public static void afterOwnedArtifact(SQLiteDatabase db,String operation,RuntimeCoordinatorR26.Claim claim){
        if(claim==null||!ResearchTaskRegistryR30R1.ENTRIES.containsKey(claim.task)||operation.contains("TASK_RECEIPT")||operation.contains("THREAD_CPU")||operation.contains("CLAIM")||operation.contains("WRITE_WAIT"))return;
        String task=claim.task;String query=null;
        if(task.equals("r27-live")&&operation.equals("R27_LIVE_SETTLE"))query="SELECT min(through_ordinal),group_concat(policy_hash||':'||through_ordinal,'|') FROM (SELECT policy_hash,through_ordinal FROM r27_live_shadow WHERE status IN ('ACTIVE','ACTIVE_REPAIR1','OBSERVE','OBSERVE_REPAIR1') ORDER BY policy_hash)";
        else if(task.equals("r27-atoms")&&operation.equals("R27_ATOM_SCORES"))query="SELECT r.work_cursor,r.manifest_hash FROM r31_atom_result_run r JOIN r31_atom_result_active a ON a.run_id=r.run_id WHERE a.kind='SCORES' AND r.state='PUBLISHED'";
        else if(task.equals("r27-abi")&&(operation.equals("R27_SEMANTIC_ABI")||operation.equals("R27_LEGACY_ABI_CONTINUITY")))query="SELECT count(*),group_concat(policy_hash||':'||fingerprint,'|') FROM (SELECT policy_hash,fingerprint FROM r27_semantic_fingerprint ORDER BY policy_hash,build)";
        else if(task.equals("r27-calibration")&&operation.equals("R27_CALIBRATION"))query="SELECT count(*),group_concat(policy_hash||':'||state||':'||updated_at,'|') FROM (SELECT policy_hash,state,updated_at FROM r27_calibration ORDER BY policy_hash)";
        // LegacyPolicyExportR27 binds progress to newly classified genomes in the same
        // transaction. References and lineage have no policy_hash and are not policy work.
        else if(task.equals("r27-legacy-export")&&operation.startsWith("R27_LEGACY"))return;

        else if(task.equals("r27-evolution")&&operation.startsWith("R27_EVOLUTION_STEP_"))query="SELECT generation*10+step,dataset_hash||'|'||rng_state||'|'||generation||'|'||step FROM r27_evolution_cursor WHERE loop='"+RuntimeR27.LOOP+"'";
        else if(task.equals("r27-replay-dataset")&&operation.equals("R27_REPLAY_DATASET"))query="SELECT to_issue,dataset_hash FROM r27_replay_dataset ORDER BY to_issue DESC LIMIT 1";
        else if(task.equals("live-model-training")&&operation.equals("R26_LIVE_LEARN_COMMIT"))query="SELECT min(through_ordinal),group_concat(policy_hash||':'||checkpoint_hash,'|') FROM (SELECT policy_hash,through_ordinal,checkpoint_hash FROM r26_live_model WHERE status='ACTIVE' ORDER BY policy_hash)";
        else if(task.equals("legacy-replay"))query="SELECT through_ordinal,checkpoint_hash FROM r26_legacy_runtime WHERE singleton=1";
        else if(task.startsWith("expert-"))query="SELECT coalesce(sum(cursor),0),group_concat(state_hash,'|') FROM (SELECT cursor,state_hash FROM r26_expert_experiment WHERE expert_id='"+task.substring(7)+"' ORDER BY experiment_id)";
        else if(task.equals("retention")&&operation.startsWith("R26_RETENTION_PHASE_")){if(!ready(db))return;RetentionR26.Checkpoint cp=RetentionR26.checkpoint(db);long cursor=cp.workCursor;commitProgress(db,task,claim.owner,claim.fence,calendar(db),new Facts(cursor,cursor,null,null,null,HashingSU1.text(cp.original)));return;}
        
        // Never rescan sqlite_master inside a write that has no progress adapter.
        // The original schema check still fences every adapter before any of its reads.
        if(query==null||!ready(db))return;
        try(Cursor c=db.rawQuery(query,null)){
            if(!c.moveToFirst()||c.isNull(0)||c.isNull(1)||c.getLong(0)<0)return;long cursor=c.getLong(0),at=calendar(db);Long completed=null,pending=null,oldest=null;
            if(task.equals("r27-replay-dataset")){cursor=com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(c.getString(0));completed=cursor;pending=at<0?null:RefreshClockR24.pending(cursor,at);}
            else if(task.equals("live-model-training")||task.equals("legacy-replay")||task.equals("r27-live")){completed=cursor;pending=at<0?null:Math.max(0,at-cursor);if(pending!=null&&pending>0)oldest=cursor+1;}
            else if(task.equals("r27-atomnet")){AtomNetSessionR30 state=AtomNetStoreR30.restore(db);if(state==null)return;cursor=state.pretrainSamples+state.trainer.onlineSteps;completed=state.ready()?state.trainedThroughOrdinal():null;pending=null;}
            if(task.equals("r27-evolution"))pending=1L;
            long latest=(task.equals("live-model-training")||task.equals("legacy-replay")||task.equals("r27-live")||task.equals("r27-replay-dataset"))&&at>=0?Math.max(cursor,at):cursor;
            commitProgress(db,task,claim.owner,claim.fence,at,new Facts(cursor,latest,pending,oldest,completed,HashingSU1.text(c.getString(1))));
        }
    }
    static long calendar(SQLiteDatabase db){String issue=RuntimeR27.latestIssue(db);return issue==null?-1:com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(issue);}
    static Map<String,Object> componentSummaryR24(ResearchContractR30R1 c,ResearchGainR30R1.Estimate e,
            String path,String measuredCounterfactualHash){
        Map<String,Object> summary=new LinkedHashMap<>();
        summary.put("sourceContract",PairedReplayRunnerR30R1.contractJson(c));
        summary.put("loss",e.loss.name());
        summary.put("counterfactualHash",measuredCounterfactualHash);
        summary.put("componentPath",path);
        summary.put("status",e.status);
        summary.put("observedCalendarIssues",(long)e.observedCalendarIssues);
        summary.put("evaluatedIssues",(long)e.evaluatedIssues);
        summary.put("completeBlocks",(long)e.completeBlocks);
        summary.put("incompleteBlocks",(long)e.incompleteBlocks);
        summary.put("incompleteFullBlocks",(long)e.incompleteFullBlocks);
        summary.put("excludedTailIssues",(long)e.excludedTailIssues);
        summary.put("missingIssues",(long)e.missingIssues);
        summary.put("mean",e.meanBlockGain);
        summary.put("lower95",e.lower95);
        summary.put("upper95",e.upper95);
        return summary;
    }
    public static ResearchWriteQueueR27.Batch paired(ResearchContractR30R1 c,ResearchGainR30R1.Estimate e,
            ResearchAdviceR30R1 advice,String measuredCounterfactualJson,String measuredCounterfactualHash,long now){
        if(!advice.evidenceKey.equals(c.key("PAIRED_COMPONENT_ADVICE_V1|"+e.analysisContractHash)))throw new IllegalStateException("ANALYSIS_RECEIPT_IDENTITY");
        PolicySpecR27 without=PolicySpecR27.parse(measuredCounterfactualJson);
        if(!without.policyHash().equals(ResearchContractR30R1.sha(measuredCounterfactualHash)))throw new IllegalStateException("ANALYSIS_CANDIDATE_HASH");
        String run=c.key("PAIRED_COMPONENT_ANALYSIS_V1|"+e.analysisContractHash+'|'+advice.componentPath);Map<String,Object> summary=componentSummaryR24(c,e,advice.componentPath,measuredCounterfactualHash);
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(db->{if(!SchemaR27.liveSourceTriggersValid(db))throw new IllegalStateException("RESEARCH_SOURCE_TRIGGER_CONFLICT");ResearchInputPinR30R1.require(db,c.datasetHash,c.sourceRevision);return 0;});
        b.add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",run,c.datasetHash,c.policyHash,c.role.name(),c.sourceCommit,c.sourceRevision,c.fromOrdinal,c.throughOrdinal,e.analysisContractHash,"COMMITTED",JsonR27.write(summary),now);
        b.add("INSERT OR IGNORE INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",run,advice.componentPath,"ATOM_PAIRED_GAIN",c.policyHash,"REGISTERED_CALENDAR_BLOCKS",c.fromOrdinal,c.throughOrdinal,e.evaluatedIssues,e.meanBlockGain,e.lower95,e.upper95,JsonR27.write(summary));
        if(advice.action==ResearchAdviceR30R1.Action.PRUNE_COMPONENT){Map<String,Object> p=new LinkedHashMap<>();p.put("componentPath",advice.componentPath);p.put("candidate",measuredCounterfactualJson);p.put("candidateHash",measuredCounterfactualHash);p.put("evidenceKey",advice.evidenceKey);p.put("analysisContractHash",e.analysisContractHash);
            String payload=JsonR27.write(p);b.add("INSERT OR IGNORE INTO r30r1_proposal VALUES(?,?,?,?,?,?,?,?,?)",advice.proposalId,run,c.policyHash,advice.action.name(),payload,ResearchContractR30R1.hash(payload),"READY",advice.reason,now);}
        if(e.supported()&&e.upper95<0){Map<String,Object> failure=new LinkedHashMap<>(summary);failure.put("mechanismHash",ResearchContractR30R1.hash(c.policyHash+'|'+advice.componentPath));failure.put("inputHash",c.inputHash);failure.put("sourceAbi",c.abi);failure.put("role",c.role.name());failure.put("budgetVersion","R30_REPAIR_RESEARCH_BUDGET1");failure.put("retestAllowedForNewInputs",true);failure.put("familyPermanentlyDisabled",false);b.add("INSERT OR IGNORE INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",run,"FAILURE_MEMORY:"+advice.componentPath,"FAILURE_MEMORY",c.policyHash,"REGISTERED_CALENDAR_BLOCKS",c.fromOrdinal,c.throughOrdinal,e.evaluatedIssues,e.meanBlockGain,e.lower95,e.upper95,JsonR27.write(failure));}
        Map<String,Object> frame=new LinkedHashMap<>(summary);frame.put("viewId","R06");frame.put("runId",run);frame.put("role",c.role.name());frame.put("parentHash",c.policyHash);frame.put("componentPath",advice.componentPath);frame.put("proposalId",advice.proposalId);frame.put("advice",advice.action.name());frame.put("reason",advice.reason);frame.put("researchOnly",true);
        String payload=JsonR27.write(frame),hash=ResearchContractR30R1.hash(payload);
        b.add("INSERT OR IGNORE INTO r30r1_chart_cache VALUES(?,?,?,?,?,?)","R06",hash,run,payload,hash,now);return b;
    }
    public static ResearchWriteQueueR27.Batch paired(PairedReplayRunnerR30R1 runner,long now){
        if(!runner.complete())throw new IllegalStateException("INCOMPLETE_STUDY_CANNOT_PUBLISH");
        if(runner.protocol!=PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED)throw new IllegalArgumentException("R06_MASK_RESEARCH_ONLY");
        ResearchGainR30R1 g=runner.gain();ResearchGainR30R1.Estimate e=g.estimate();ResearchAdviceR30R1 advice=runner.advice();ResearchContractR30R1 c=runner.contract;
        ResearchWriteQueueR27.Batch b=paired(c,e,advice,runner.without.fullJson(),runner.without.policyHash(),now);
        String run=c.key("PAIRED_COMPONENT_ANALYSIS_V1|"+e.analysisContractHash+'|'+advice.componentPath);
        Map<String,Object> details=new LinkedHashMap<>();details.put("runId",run);details.put("protocol",runner.protocol.name());details.put("loss",runner.lossR31().name());details.put("checkpoint",runner.snapshot());details.put("blocks",g.blocks());details.put("sourceContract",PairedReplayRunnerR30R1.contractJson(c));details.put("mean",e.meanBlockGain);details.put("lower95",e.lower95);details.put("upper95",e.upper95);details.put("status",e.status);details.put("counterfactualHash",runner.without.policyHash());details.put("componentPath",runner.path);details.put("parent",runner.parent.fullJson());details.put("supported",e.supported());details.put("missingIssues",e.missingIssues);details.put("completeBlocks",e.completeBlocks);details.put("excludedTailIssues",e.excludedTailIssues);details.put("evaluatedIssues",e.evaluatedIssues);
        b.add("UPDATE r30r1_analysis_run SET summary_json=? WHERE run_id=?",JsonR27.write(details),run);
        b.add("UPDATE r30r1_research_measure SET payload_json=? WHERE run_id=? AND measure_key=?",JsonR27.write(details),run,runner.path);
        PruneLinkR24.append(b,c,run,details,e.analysisContractHash);
        int count=g.blocks().size();if(count>0&&count<=64){List<String> cols=new ArrayList<>();double[][] values=new double[1][count];long[][] support=new long[1][count];for(int i=0;i<count;i++){Map<String,Object> block=g.blocks().get(i);cols.add("block:"+block.get("fromOrdinal"));Object mean=block.get("meanGain");if(mean instanceof Number){values[0][i]=((Number)mean).doubleValue();support[0][i]=((Number)block.get("presentIssues")).longValue();}}
            MatrixTensorR30R1.Tensor tensor=new MatrixTensorR30R1.Tensor("COUNTERFACTUAL",c.role.name(),c.datasetHash,c.policyHash,runnerIssue(c.throughOrdinal),runnerIssue(c.throughOrdinal+1),c.sourceRevision,Collections.singletonList(runner.path),cols,values,support,details);MatrixTensorR30R1.append(b,tensor,now);
            Map<String,Object> receipt=new LinkedHashMap<>();receipt.put("status","PRODUCED");receipt.put("matrixId","R930:COUNTERFACTUAL");receipt.put("matrixHash",tensor.hash);receipt.put("runId",run);receipt.put("role",c.role.name());receipt.put("sourceRevision",c.sourceRevision);receipt.put("exactMeasuredChildHash",runner.without.policyHash());receipt.put("qualityEffective",null);
            b.add("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,?,?,?)",MatrixResearchR30R1.PANEL,"COUNTERFACTUAL",JsonR27.write(receipt),now);
        }return b;
    }
    static String runnerIssue(long ordinal){return com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);}

    public static boolean currentSource(String sourceCommit,String summaryJson){if(!com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26.equals(sourceCommit))return false;Object parsed=JsonR27.parse(summaryJson);if(!(parsed instanceof Map))return false;Object contract=((Map<?,?>)parsed).get("sourceContract");return contract instanceof Map&&FrozenConfirmationR30.currentSemantics().equals(((Map<?,?>)contract).get("abi"));}
    static boolean stale(Throwable failure){for(Throwable t=failure;t!=null&&t.getCause()!=t;t=t.getCause())if(t instanceof StaleResearch)return true;return false;}
    public static final class StaleResearch extends IllegalStateException {StaleResearch(){super("RESEARCH_CONSUME_STALE");}}
    public static final class Ready {public final String proposal;public final PolicySpecR27 child;final String arm;
        Ready(String proposal,PolicySpecR27 child){this(proposal,child,null);}
        Ready(String proposal,PolicySpecR27 child,String arm){this.proposal=proposal;this.child=child;this.arm=arm;}}
    public static List<Ready> ready(SQLiteDatabase db,EvalContextR27 ctx,int generation,int limit){
        return ready(db,ctx,generation,limit,null);
    }
    static List<Ready> ready(SQLiteDatabase db,EvalContextR27 ctx,int generation,int limit,ResearchWriteQueueR27.Batch audit){
        List<Ready> out=new ArrayList<>();
        long revision=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        int wanted=Math.min(4,Math.max(0,limit));
        if(wanted==0)return out;
        String sql="SELECT p.proposal_id,p.payload_json,p.payload_hash,r.summary_json,p.run_id FROM r30r1_proposal p "+
                "JOIN r30r1_analysis_run r ON r.run_id=p.run_id WHERE p.state='READY' AND p.kind='PRUNE_COMPONENT' "+
                "AND EXISTS(SELECT 1 FROM r30r1_research_measure x WHERE x.run_id=p.run_id AND x.kind='COMPONENT_VIEW_LINK' "+
                "AND x.measure_key='R06' AND x.block_id='RETRAIN_REMOVED') AND r.role='SELECT' AND r.status='COMMITTED' "+
                "AND r.dataset_hash=? AND r.source_revision=? AND r.source_commit=? AND r.through_ordinal<? "+
                "AND length(CAST(p.payload_json AS BLOB))<=262144 AND length(CAST(r.summary_json AS BLOB))<=1048576 "+
                "ORDER BY p.created_at,p.proposal_id LIMIT 12";
        long decision=Math.addExact(ctx.data.ordinals[ctx.data.size()-1],1L);
        try(Cursor c=db.rawQuery(sql,new String[]{ctx.data.datasetHash,Long.toString(revision),
                com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,Long.toString(decision)})){
            while(out.size()<wanted&&c.moveToNext()){
                CooperativeContinuationR26.poll();
                try{
                    String proposal=c.getString(0),payload=c.getString(1),original=c.getString(3),run=c.getString(4);
                    PruneLinkR24.check(StatsR27.sha256(payload).equals(c.getString(2)),"PROPOSAL_PAYLOAD_HASH");
                    Map<String,Object> p=PruneLinkR24.decode(payload),summary=PruneLinkR24.decode(original);
                    PruneLinkR24.check(run.equals(summary.get("runId"))&&PruneLinkR24.PROTOCOL.equals(summary.get("protocol")),"RUN");
                    ResearchContractR30R1 source=PairedReplayRunnerR30R1.contractParse(PruneLinkR24.map(summary.get("sourceContract")));
                    long now=System.currentTimeMillis();
                    if(!FrozenConfirmationR30.currentSemantics().equals(source.abi)||source.availableAt>now)continue;
                    PruneLinkR24.check(source.role==ResearchContractR30R1.Role.SELECT&&source.throughOrdinal<decision&&
                            ctx.data.datasetHash.equals(source.datasetHash)&&source.sourceRevision==revision,"INPUT");
                    source.requireAdvice(decision,now);
                    PolicySpecR27 parent=PolicySpecR27.parse(PruneLinkR24.text(summary,"parent"));
                    PolicySpecR27 child=PolicySpecR27.parse(PruneLinkR24.text(p,"candidate"));
                    String path=PruneLinkR24.text(p,"componentPath");
                    PruneLinkR24.check(source.policyHash.equals(parent.policyHash())&&child.policyHash().equals(p.get("candidateHash"))&&
                            child.policyHash().equals(DirectedResearchPolicyR30R1.counterfactualR31(parent,path,generation).policyHash()),
                            "UNMEASURED_COUNTERFACTUAL_SUBSTITUTION");
                    String arm=PruneLinkR24.prepare(db,ctx,proposal,p,original,summary,generation,now);
                    out.add(new Ready(proposal,child.withMeta(new PolicySpecR27.Meta(child.meta==null?"I09":child.meta.idea,
                            "MEASURED_PRUNE",Collections.singletonList(parent.policyHash()),generation,0,"PROPOSAL:"+proposal)),arm));
                }catch(IllegalArgumentException|IndexOutOfBoundsException|ClassCastException invalid){
                    // Only an invalid object is quarantined. Capacity, cancellation, SQLite and stale-input faults propagate.
                    if(audit!=null)audit.add("UPDATE r30r1_proposal SET state='REJECTED',reason=? WHERE proposal_id=? "+
                                    "AND run_id=? AND payload_hash=? AND state='READY' AND kind='PRUNE_COMPONENT'",
                            "R06_INVALID_ORIGINAL:"+invalid.getClass().getSimpleName(),c.getString(0),c.getString(4),c.getString(2));
                }
            }
        }
        return out;
    }
    /** Invoke on the SAME batch that writes the child policy, pending generation and evolution cursor. */
    public static void consume(ResearchWriteQueueR27.Batch batch,String proposal,String child,int generation,String consumer,long now){
        consume(batch,proposal,child,generation,consumer,now,null);
    }
    static void consume(ResearchWriteQueueR27.Batch batch,String proposal,String child,int generation,String consumer,long now,String arm){
        ResearchContractR30R1.sha(proposal);ResearchContractR30R1.sha(child);
        FirstBirthR24 witness=new FirstBirthR24(proposal,child,generation);
        batch.guardBefore(db->{try(Cursor c=db.rawQuery("SELECT p.state,p.payload_json,p.payload_hash,r.role,r.source_revision,r.source_commit,r.summary_json,r.dataset_hash FROM r30r1_proposal p JOIN r30r1_analysis_run r ON r.run_id=p.run_id WHERE p.proposal_id=?",new String[]{proposal})){if(!c.moveToFirst()||!"READY".equals(c.getString(0))||ResearchInputPinR30R1.revision(db,c.getString(7))!=c.getLong(4))throw new StaleResearch();if(!com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26.equals(c.getString(5)))throw new StaleResearch();Object sourceSummary=JsonR27.parse(c.getString(6));if(!(sourceSummary instanceof Map)||!(((Map<?,?>)sourceSummary).get("sourceContract") instanceof Map)||!FrozenConfirmationR30.currentSemantics().equals(((Map<?,?>)((Map<?,?>)sourceSummary).get("sourceContract")).get("abi")))throw new StaleResearch();if(!"SELECT".equals(c.getString(3))||!StatsR27.sha256(c.getString(1)).equals(c.getString(2)))return -1;Object p=JsonR27.parse(c.getString(1));
            if(!(p instanceof Map)||!child.equals(((Map<?,?>)p).get("candidateHash")))return -1;
            witness.probe(db,(Map<?,?>)p);
            return 0;}});
        String receipt=ResearchContractR30R1.hash(proposal+'|'+child+'|'+generation+'|'+consumer);
        PreparedObject consumed=new PreparedObject("CONSUME",proposal,receipt,receipt);
        batch.add("INSERT INTO r30r1_consume VALUES(?,?,?,?,?,?)",proposal,child,generation,consumer,receipt,now);
        batch.add("UPDATE r30r1_proposal SET state='CONSUMED' WHERE proposal_id=? AND state='READY'",proposal);
        final com.ethk3.novaonepro.DatabaseCoordinator.WriteCallable<Integer> original=batch.after;
        batch.after=db->{try(Cursor c=db.rawQuery("SELECT spec_json,state FROM r27_policy WHERE policy_hash=?",new String[]{child})){if(!c.moveToFirst()||!"BORN".equals(c.getString(1))||!PolicySpecR27.parse(c.getString(0)).policyHash().equals(child))throw new IllegalStateException("RESEARCH_CONSUMPTION_REQUIRES_ACTUAL_BORN_CHILD");}
            String singleProducer=null,dataset=null;
            try(Cursor source=db.rawQuery("SELECT run_id,payload_json FROM r30r1_proposal WHERE proposal_id=?",new String[]{proposal})){if(!source.moveToFirst())throw new StaleResearch();Map<?,?> payload=(Map<?,?>)JsonR27.parse(source.getString(1));java.util.Set<String> runs=new java.util.LinkedHashSet<>();runs.add(source.getString(0));if(payload.get("sourceRuns") instanceof java.util.List)for(Object run:(java.util.List<?>)payload.get("sourceRuns"))runs.add(ResearchContractR30R1.sha(String.valueOf(run)));if(runs.size()>4)throw new IllegalStateException("RESEARCH_SOURCE_REFERENCE_BUDGET");for(String run:runs){try(Cursor proof=db.rawQuery("SELECT dataset_hash,role,source_revision,source_commit,summary_json,from_ordinal,through_ordinal FROM r30r1_analysis_run WHERE run_id=? AND status='COMMITTED'",new String[]{run})){if(!proof.moveToFirst()||!"SELECT".equals(proof.getString(1))||!currentSource(proof.getString(3),proof.getString(4)))throw new StaleResearch();ResearchInputPinR30R1.require(db,proof.getString(0),proof.getLong(2));Map<String,Object> link=new LinkedHashMap<>();link.put("proposalId",proposal);link.put("childPolicyHash",child);link.put("consumer",consumer);link.put("generation",generation);link.put("receiptHash",receipt);link.put("scope","ACTUAL_ORIGINAL_BORN_CHILD_SAME_TRANSACTION_NOT_QUALITY_PROOF");
                witness.attach(db,run,receipt,link);
                Map<?,?> action=PruneLinkR24.action(db,run,proposal,child,generation,payload,proof.getString(4),arm,link);
                ResearchConsumptionStoreR31.completeWithin(db,run,proposal,child,generation,consumer,action,proof.getString(4),link);db.execSQL("INSERT OR IGNORE INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{run,"CONSUMED_BY:"+proposal,"RESEARCH_SOURCE_CONSUMPTION",child,"ORIGINAL_BIRTH_GATE_RECEIPT",proof.getLong(5),proof.getLong(6),0,null,null,null,JsonR27.write(link)});
                MatrixUseR24.verifyPersistentLink(db,run,proposal,child,link);
                CapabilityMeterR24.matrixBirth(db,run,proposal,child,link);
                if(runs.size()==1){singleProducer=run;}
                dataset=proof.getString(0);
            }}}
            // Grouped evolution writes project staged rows. The original callback still knows the exact child
            // and proposal after its BORN, source, and per-run consumption checks have succeeded.
            recordOwnedArtifactR344(db,consumed,com.ethk3.novaonepro.DatabaseCoordinator.activeCommitIdentityR344(),
                    RuntimeCoordinatorR26.currentClaimR30());
            Integer result=original==null?0:original.call(db);
            if(result!=null&&result>=0)GrantProducerR24.bind(db,proposal,child,generation,dataset,
                    RuntimeCoordinatorR26.currentClaimR30(),singleProducer);
            return result;};
    }
}
