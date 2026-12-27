package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Additive persistence on the existing research writer. Preparing/serializing/replaying always happens before
 * submitting the short write batch. A reservation with no durable outcomes is never silently reopened. */
public final class FrozenConfirmationStoreR30 {
    private FrozenConfirmationStoreR30() {}
    public static final String[] DDL = {
        "CREATE TABLE IF NOT EXISTS r30_frozen_confirm(task_key TEXT PRIMARY KEY,policy_hash TEXT NOT NULL,dataset_hash TEXT NOT NULL,block_id INTEGER NOT NULL,generation INTEGER NOT NULL,packet_json TEXT NOT NULL,state TEXT NOT NULL DEFAULT 'PENDING',result_json TEXT,verified INTEGER NOT NULL DEFAULT 0,created_at INTEGER NOT NULL,completed_at INTEGER,registered_at INTEGER NOT NULL DEFAULT 0,registration_state TEXT NOT NULL DEFAULT 'PENDING',registration_experiment_id TEXT)",
        "CREATE INDEX IF NOT EXISTS r30_frozen_confirm_pending ON r30_frozen_confirm(verified,registered_at,created_at)",
        "CREATE TABLE IF NOT EXISTS r30_confirm_trace(experiment_id TEXT NOT NULL,policy_hash TEXT NOT NULL,dataset_hash TEXT NOT NULL,block_id INTEGER NOT NULL,temperature REAL NOT NULL,trace_json TEXT NOT NULL,trace_hash TEXT NOT NULL,recorded_at INTEGER NOT NULL,PRIMARY KEY(experiment_id,dataset_hash,block_id))",
        "CREATE TABLE IF NOT EXISTS r30_confirm_dataset(dataset_hash TEXT PRIMARY KEY,payload BLOB NOT NULL,payload_hash TEXT NOT NULL,recorded_at INTEGER NOT NULL)"
    };
    public interface Writer { void commit(String operation, ResearchWriteQueueR27.Batch batch); }

    static final class InvalidPacket extends IllegalStateException {
        final String key, original, digest;
        InvalidPacket(String key,String original,String code) {
            super(code);
            this.key=key;this.original=original;this.digest=StatsR27.sha256(original);
        }
    }

    static final String PACKET_COLUMNS = "task_key,policy_hash,dataset_hash,block_id,generation,packet_json";

    static FrozenConfirmationR30.Task exactPacket(Cursor row) {
        String key=row.getString(0),original=row.getString(5);
        FrozenConfirmationR30.Task task;
        try { task=FrozenConfirmationR30.Task.parse(original); }
        catch (IllegalArgumentException|ClassCastException|NullPointerException malformed) {
            throw new InvalidPacket(key,original,"R341_CONFIRM_PACKET_UNPARSEABLE");
        }
        if (!key.equals(task.key)||!row.getString(1).equals(task.champion.policyHash)
                ||!row.getString(2).equals(task.datasetHash)||row.getLong(3)!=task.block||row.getInt(4)!=task.generation) {
            throw new InvalidPacket(key,original,"R341_CONFIRM_PACKET_IDENTITY_MISMATCH");
        }
        return task;
    }

    static ResearchWriteQueueR27.Batch quarantine(InvalidPacket invalid) {
        Map<String,Object> receipt=new LinkedHashMap<>();
        receipt.put("status","QUARANTINED_ORIGINAL_PACKET");receipt.put("taskKey",invalid.key);
        receipt.put("packetSha256",invalid.digest);receipt.put("reason",invalid.getMessage());
        receipt.put("verified",false);
        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
        batch.add("UPDATE r30_frozen_confirm SET state='QUARANTINED_ORIGINAL_PACKET',registration_state='QUARANTINED_ORIGINAL_PACKET',"
                +"result_json=coalesce(result_json,?),completed_at=coalesce(completed_at,?) "
                +"WHERE task_key=? AND packet_json=? AND state='PENDING'",JsonR27.write(receipt),
                System.currentTimeMillis(),invalid.key,invalid.original);
        return batch;
    }

    // The duplicate BEFORE INSERT watcher runs even for INSERT OR IGNORE.
    // Omit an existing key from the input relation before SQLite runs triggers.
    static final String DATASET_R24="INSERT OR IGNORE INTO r30_confirm_dataset(dataset_hash,payload,payload_hash,recorded_at) VALUES(?,?,?,?)";
    static final String TASK_R24="INSERT OR IGNORE INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,created_at) VALUES(?,?,?,?,?,?,?)";
    static final String NEW_DATASET_R24=firstSeal(DATASET_R24,"r30_confirm_dataset","dataset_hash");
    static final String NEW_TASK_R24=firstSeal(TASK_R24,"r30_frozen_confirm","task_key");

    private static String firstSeal(String values,String table,String key){
        int at=values.indexOf(" VALUES(");
        return values.substring(0,at)+" SELECT incoming.* FROM (SELECT ? AS seal_key"+
                values.substring(at+9,values.length()-1)+") AS incoming WHERE NOT EXISTS(SELECT 1 FROM "+
                table+" WHERE "+key+"=incoming.seal_key)";
    }

    public static void freeze(ResearchWriteQueueR27.Batch batch, FrozenConfirmationR30.Task task, ReplayDatasetR27 data) {
        freeze(batch,task,data,null);
    }
    static void freeze(ResearchWriteQueueR27.Batch batch,FrozenConfirmationR30.Task task,ReplayDatasetR27 data,
            ModelSurfaceProviderR30.FrozenModelRef model){
        if (task == null) return;
        if (!task.datasetHash.equals(data.datasetHash)) throw new IllegalArgumentException("R30_FROZEN_DATASET_MISMATCH");
        byte[] payload = datasetBytes(data);
        batch.add(NEW_DATASET_R24,data.datasetHash,payload,hexHash(payload),task.frozenAt);
        batch.add(NEW_TASK_R24,
                task.key,task.champion.policyHash,task.datasetHash,task.block,task.generation,task.json(),task.frozenAt);
        if(PairedEnrollmentR24.exactPacket(task,data))ImprovementStoreR31.appendRegistration(batch,task,model);
        else batch.guardAfter(db->{
            ChampionPairR24.refused(db,task.key,"PAIRED_PACKET_CUT_MISMATCH",System.currentTimeMillis());return 0;
        });
    }
    public static FrozenConfirmationR30.Task nextPending(SQLiteDatabase ro) {
        try (Cursor c = ro.rawQuery("SELECT "+PACKET_COLUMNS+" FROM r30_frozen_confirm WHERE state='PENDING' ORDER BY created_at,task_key LIMIT 1",null)) {
            return c.moveToFirst() ? exactPacket(c) : null;
        }
    }
    /** A process may restart after draws have advanced. Confirmation uses the exact committed snapshot. */
    public static EvalContextR27 context(SQLiteDatabase ro, FrozenConfirmationR30.Task task) {
        ReplayDatasetR27 data=originalDataset(ro,task);
        FeatureCacheR27 cache=new FeatureCacheR27(data);ModelSurfaceStoreR30.bindHistorical(ro,cache);
        return new EvalContextR27(cache,SplitR27.of(data,null),null);
    }

    @SuppressWarnings("unchecked") static ReplayDatasetR27 originalDataset(SQLiteDatabase ro, FrozenConfirmationR30.Task task) {
        try (Cursor c = ro.rawQuery("SELECT payload,payload_hash FROM r30_confirm_dataset WHERE dataset_hash=?",new String[]{task.datasetHash})) {
            if (!c.moveToFirst()) throw new IllegalStateException("R30_CONFIRM_DATASET_MISSING");
            byte[] payload = c.getBlob(0);
            if (!hexHash(payload).equals(c.getString(1))) throw new IllegalStateException("R30_CONFIRM_DATASET_CORRUPT");
            try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(payload)); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] chunk = new byte[8192]; int n; while ((n=zip.read(chunk)) >= 0) out.write(chunk,0,n);
                byte[] original=out.toByteArray();ReplayDatasetR27 data;
                if(original.length>=4&&java.nio.ByteBuffer.wrap(original).getInt()==ReplayDatasetR27.ORIGINAL_MAGIC_R31)data=ReplayDatasetR27.originalBytesR31(original);
                else{
                    List<Object> raw=(List<Object>)JsonR27.parse(new String(original,StandardCharsets.UTF_8));List<ReplayDatasetR27.Row> rows=new ArrayList<>();
                    for(Object value:raw){List<Object> r=(List<Object>)value;int[] draw=new int[10];for(int p=0;p<10;p++)draw[p]=(int)JsonR27.num(r.get(p+2));rows.add(new ReplayDatasetR27.Row((String)r.get(0),((Number)r.get(1)).longValue(),draw));}
                    data=ReplayDatasetR27.of(rows);
                }
                if (!data.datasetHash.equals(task.datasetHash)) throw new IllegalStateException("R30_CONFIRM_DATASET_CONTENT_MISMATCH");
                return data;
            } catch (java.io.IOException e) { throw new IllegalStateException("R30_CONFIRM_DATASET_CORRUPT",e); }
        }
    }
    static byte[] datasetBytes(ReplayDatasetR27 data) {
        List<Object> rows = new ArrayList<>();
        for(int t=0;t<data.size();t++) { List<Object> row=new ArrayList<>();row.add(data.issues[t]);row.add(data.ordinals[t]);for(int n:data.draws[t])row.add((long)n);rows.add(row); }
        try (ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            try (GZIPOutputStream zip=new GZIPOutputStream(out)) { zip.write(data.legacyIdentityR31?JsonR27.write(rows).getBytes(StandardCharsets.UTF_8):data.originalBytesR31()); }
            return out.toByteArray();
        } catch(java.io.IOException e) { throw new IllegalStateException("R30_CONFIRM_DATASET_ENCODE",e); }
    }
    static String hexHash(byte[] bytes) {
        try { byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes);StringBuilder b=new StringBuilder();for(byte v:hash)b.append(String.format(java.util.Locale.ROOT,"%02x",v&255));return b.toString(); }
        catch(java.security.NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    /** The first committed packet wins; a later generation cannot substitute controls or a new readout. */
    public static FrozenConfirmationR30.Task task(SQLiteDatabase ro, String key) {
        try (Cursor c = ro.rawQuery("SELECT "+PACKET_COLUMNS+" FROM r30_frozen_confirm WHERE task_key=?",new String[]{key})) {
            if (!c.moveToFirst()) throw new IllegalStateException("R30_CONFIRM_PACKET_NOT_COMMITTED");
            return exactPacket(c);
        }
    }
    public static FrozenConfirmationR30.Result result(SQLiteDatabase ro, String key) {
        try (Cursor c = ro.rawQuery("SELECT result_json FROM r30_frozen_confirm WHERE task_key=? AND state='DONE'",new String[]{key})) {
            return c.moveToFirst() && !c.isNull(0) ? FrozenConfirmationR30.Result.parse(c.getString(0)) : null;
        }
    }
    public static FrozenConfirmationR30.Evidence evidence(SQLiteDatabase ro, Writer writer) {
        return new FrozenConfirmationR30.Evidence() {
            public ReplayEvaluatorR27.Trace load(FrozenConfirmationR30.Task task, FrozenConfirmationR30.Policy policy) {
                try (Cursor c = ro.rawQuery("SELECT policy_hash,temperature,trace_json,trace_hash,recorded_at FROM r30_confirm_trace WHERE experiment_id=? AND dataset_hash=? AND block_id=?",
                        new String[]{policy.experimentId,task.datasetHash,Long.toString(task.block)})) {
                    if (!c.moveToFirst()) return null;
                    if(!ConfirmReadStoreR30.committed(ro,task,policy,c.getLong(4)))
                        throw new IllegalStateException("R30_CONFIRM_TRACE_CORRUPT");
                    String text = c.getString(2);
                    if (!policy.policyHash.equals(c.getString(0)) || Double.doubleToLongBits(policy.temperature) != Double.doubleToLongBits(c.getDouble(1)) || !StatsR27.sha256(text).equals(c.getString(3)))
                        throw new IllegalStateException("R30_CONFIRM_TRACE_CORRUPT");
                    return decode(text);
                }
            }
            public void save(FrozenConfirmationR30.Task task, FrozenConfirmationR30.Policy policy, ReplayEvaluatorR27.Trace trace) {
                String text = encode(task,trace); // materialize and hash outside the database transaction
                ResearchWriteQueueR27.Batch batch = new ResearchWriteQueueR27.Batch();
                long recorded=System.currentTimeMillis();
                batch.guardBefore(db -> {
                    if(!ConfirmReadStoreR30.committed(db,task,policy,recorded))
                        throw new IllegalStateException("R30_CONFIRM_TRACE_WITHOUT_COMMITTED_RESERVATION");
                    return 0;
                });
                batch.add("INSERT INTO r30_confirm_trace(experiment_id,policy_hash,dataset_hash,block_id,temperature,trace_json,trace_hash,recorded_at) VALUES(?,?,?,?,?,?,?,?)",
                        policy.experimentId,policy.policyHash,task.datasetHash,task.block,policy.temperature,text,StatsR27.sha256(text),recorded);
                if (!policy.control) {
                    StoreR27.EvolutionSink sink = new StoreR27.EvolutionSink(RuntimeR27.LOOP,"");
                    sink.score(policy.policyHash,task.datasetHash,ReplayScoreR27.of(SplitR27.HOLDOUT,trace,task.from,task.to));
                    batch.ops.addAll(sink.batch.ops); // the same score persistence contract, no alternate scoring path
                }
                writer.commit("CONFIRM_TRACE",batch);
            }
        };
    }
    public static void complete(ResearchWriteQueueR27.Batch batch, FrozenConfirmationR30.Task task, FrozenConfirmationR30.Result result) {
        if(!task.key.equals(result.report.get("taskKey"))||!task.datasetHash.equals(result.report.get("datasetHash"))||!(result.report.get("holdoutBlock") instanceof Number)||((Number)result.report.get("holdoutBlock")).longValue()!=task.block||result.verified&&!"COMPLETED".equals(result.report.get("status")))throw new IllegalArgumentException("R30_CONFIRM_RESULT_IDENTITY");
        final String immutablePacket=task.json(),immutableResult=result.json();
        batch.guardBefore(db->{try(Cursor c=db.rawQuery("SELECT packet_json,state,result_json FROM r30_frozen_confirm WHERE task_key=?",new String[]{task.key})){if(!c.moveToFirst()||!immutablePacket.equals(c.getString(0)))return -1;if("DONE".equals(c.getString(1)))return immutableResult.equals(c.getString(2))?0:-1;return "PENDING".equals(c.getString(1))?0:-1;}});
        batch.add("UPDATE r30_frozen_confirm SET state='DONE',result_json=?,verified=?,completed_at=? WHERE task_key=? AND state='PENDING'",
                result.json(),result.verified ? 1 : 0,System.currentTimeMillis(),task.key);
        if (result.verified) {
            batch.add(StoreR27.R26_EVOLUTION_VERIFIED,"R27:" + RuntimeR27.LOOP + ":BORN:" + task.champion.policyHash);
            batch.add(StoreR27.R26_EVOLUTION_VERIFIED+" AND behavior_novel=1","R27:" + RuntimeR27.LOOP + ":" + task.champion.policyHash);
            if (task.previous != null && !task.previous.policyHash.equals(task.champion.policyHash)) batch.add(
                    "INSERT OR IGNORE INTO r27_lineage(child_hash,parent_hash,role,operator,generation,created_at,origin) VALUES(?,?,'CHAMPION_VERIFIED','SUCCESSION',?,?,?)",
                    task.champion.policyHash,task.previous.policyHash,task.generation,System.currentTimeMillis(),RuntimeR27.LOOP);
        }
    }
    public static FrozenConfirmationR30.Task nextRegistration(SQLiteDatabase ro) {
        return ConfirmationQueueR24.next(ro,System.currentTimeMillis(),"");
    }
    public static ResearchWriteQueueR27.Batch register(FrozenConfirmationR30.Task task,String abi,int cap){
        return register(task,abi,cap,null);
    }
    public static ResearchWriteQueueR27.Batch register(FrozenConfirmationR30.Task task,String abi,int cap,
            ModelSurfaceProviderR30.FrozenModelRef publishedModel) {
        return register(task,abi,cap,publishedModel,null);
    }
    static ResearchWriteQueueR27.Batch register(FrozenConfirmationR30.Task task,String abi,int cap,
            ModelSurfaceProviderR30.FrozenModelRef publishedModel,ControlRegistryR24.Plan controls) {
        PolicySpecR27 spec = task.champion.spec(); String reason = "INDEPENDENT_CONFIRMATION:" + task.key;
        ResearchWriteQueueR27.Batch batch = new ResearchWriteQueueR27.Batch();
        batch.guardBefore(db -> {
            if(!FrozenConfirmationR30.currentSemantics().equals(task.researchSemanticHash))return -1;
            long registered;String expectedModel;
            try(Cursor saved=db.rawQuery("SELECT packet_json,state,verified,result_json,registered_at,dependency_version,"
                    +"registration_state,waiting_packet_hash,policy_hash,dataset_hash,block_id,generation FROM r30_frozen_confirm WHERE task_key=?",new String[]{task.key})){
                if(!saved.moveToFirst()||!task.json().equals(saved.getString(0))||!"DONE".equals(saved.getString(1))||saved.getLong(2)!=1)return -1;
                Map<String,Object> result=MetricEvaluatorR29.map(JsonR27.parse(saved.getString(3)));if(!Boolean.TRUE.equals(result.get("verified"))||!"COMPLETED".equals(result.get("status"))||!task.key.equals(result.get("taskKey")))return -1;
                registered=saved.getLong(4);expectedModel=saved.getString(5);
                if(registered==0&&(!"PENDING".equals(saved.getString(6))
                        ||(!saved.getString(7).isEmpty()&&!StatsR27.sha256(task.json()).equals(saved.getString(7)))
                        ||!task.champion.policyHash.equals(saved.getString(8))||!task.datasetHash.equals(saved.getString(9))
                        ||task.block!=saved.getLong(10)||task.generation!=saved.getInt(11)))return -1;
            }
            if(registered>0)return RegistrationProofR24.reopen(db,task,abi)==null?-1:0;
            if(!RuntimeR27.registrationSourceReady(db))throw new IllegalStateException("R24_CONFIRM_WAIT_CLOCK");
            var originalModel=LineageDecisionR24.pinned(db,task,publishedModel);
            if(!expectedModel.isEmpty()&&!expectedModel.equals(ConfirmationQueueR24.dependency(originalModel)))
                throw new IllegalStateException("R34_CONFIRM_WAIT_IMMUTABLE_PUBLICATION");
            String experiment=spec.policyHash();
            SuccessorR24 previous=SuccessorR24.previous(db,experiment,Long.MAX_VALUE);
            if(previous!=null){
                if(!previous.same(task,abi)){
                    RegistrationProofR24.decline(db,task.key,"BLOCKED_EXPERIMENT_CHANGED");return 0;
                }
                if(!LateSegmentR24.closed(previous.status)){
                    RegistrationProofR24.decline(db,task.key,RepairCompatibilityR30R1.active(previous.status)
                            ?"COVERED_BY_ACTIVE_EXPERIMENT":"BLOCKED_RETIRED_EXPERIMENT");
                    return 0;
                }
                if(task.frozenAt<=previous.at){
                    RegistrationProofR24.decline(db,task.key,"BLOCKED_BEFORE_SEALED_SEGMENT");return 0;
                }
                if(previous.proof(db,task)==null){
                    RegistrationProofR24.decline(db,task.key,"BLOCKED_SEAL_OR_HOLDOUT_UNPROVEN");return 0;
                }
                experiment=SuccessorR24.child(task);
            }
            if(RegistrationProofR24.occupied(db,experiment)){
                RegistrationProofR24.decline(db,task.key,"BLOCKED_PREVIOUS_EXPOSURE");return 0;
            }
            try(Cursor c=db.rawQuery("SELECT count(*) FROM r27_live_shadow WHERE status IN ('ACTIVE','ACTIVE_REPAIR1')",null)){
                if(c.moveToFirst()&&c.getLong(0)>=cap)throw new IllegalStateException("R30_CONFIRM_WAIT_SLOT");
            }
            long now=System.currentTimeMillis();String head=RuntimeR27.latestIssue(db);long open=RuntimeR27.latestOpen(db);
            long first=StoreR27.registrationOrdinalR24(head,open,now);
            ControlRegistryR24.Pair pair=ControlOriginR24.requested(task)?
                    ControlRegistryR24.enroll(db,task,controls,head,first,now,originalModel):null;
            if(spec.ast.modelPositions!=0&&!FutureModelRegistrationR34.register(db,experiment,originalModel,now))
                throw new IllegalStateException("R34_CONFIRM_WAIT_IMMUTABLE_PUBLICATION");
            StoreR27.insertShadow(db,spec,task.champion.temperature,reason,abi,experiment,spec.policyHash(),()->now);
            String original=RegistrationProofR24.verify(db,task,abi,experiment,head,open,now,true);
            if(original==null)throw new IllegalStateException("R24_REGISTRATION_ORIGINAL_REQUIRED");
            if(pair!=null)pair.bind(db,experiment,task.key,first,now,original);
            db.execSQL("UPDATE r30_frozen_confirm SET registered_at=?,registration_state='REGISTERED',"
                    +"registration_experiment_id=?,registration_after=0 WHERE task_key=? AND registered_at=0 AND registration_state='PENDING'",
                    new Object[]{now,experiment,task.key});
            try(Cursor changed=db.rawQuery("SELECT changes()",null)){
                if(!changed.moveToFirst()||changed.getInt(0)!=1)throw new IllegalStateException("R24_CONFIRM_REGISTRATION_CAS");
            }
            if(RegistrationProofR24.reopen(db,task,abi)==null||
                    pair!=null&&ControlRegistryR24.scope(db,experiment)==null)
                throw new IllegalStateException("R24_REGISTRATION_READBACK_FAILED");
            return 0;
        });
        return batch;
    }

    /** Enrich only the persisted report. The evolving loop receives no confirmation score/verdict. */
    @SuppressWarnings("unchecked") public static void generationReport(ResearchWriteQueueR27.Batch batch, SQLiteDatabase ro, int generation, FrozenConfirmationR30.Task task, FrozenConfirmationR30.Result result) {
        Map<String,Object> record;
        try (Cursor c = ro.rawQuery("SELECT detail_json FROM r27_generation WHERE loop=? AND generation=? AND dataset_hash=?",new String[]{RuntimeR27.LOOP,Integer.toString(generation),task.datasetHash})) {
            if (!c.moveToFirst()) return; // the immutable result remains authoritative even if its old report is absent
            record = new LinkedHashMap<>((Map<String,Object>)JsonR27.parse(c.getString(0)));
        }
        Map<String,Object> holdout = new LinkedHashMap<>(result.report);
        if (task.generation != generation) {
            holdout.put("originalVerified",result.verified); holdout.put("verified",false);
            holdout.put("sourceGeneration",(long)task.generation); holdout.put("reason","PREVIOUSLY_CONFIRMED_IMMUTABLE_EVIDENCE");
        }
        record.put("holdout",holdout);
        record.put("pairedImprovementR31",result.report.get("pairedImprovementR31"));
        record.put("live",count(ro,"SELECT count(*) FROM r27_live_shadow WHERE status IN ('ACTIVE','ACTIVE_REPAIR1')"));
        Map<String,Object> counters = new LinkedHashMap<>((Map<String,Object>)record.get("counters"));
        String countSql = result.verified ? "SELECT count(*) FROM r30_frozen_confirm WHERE verified=1 OR task_key=?" : "SELECT count(*) FROM r30_frozen_confirm WHERE verified=1";
        try (Cursor c = ro.rawQuery(countSql,result.verified ? new String[]{task.key} : null)) {
            if (c.moveToFirst()) counters.put("verifiedImprovements",c.getLong(0));
        }
        try (Cursor c = ro.rawQuery("SELECT count(*) FROM r27_eprocess WHERE state=?",new String[]{SequentialQualificationR27.QUALIFIED})) {
            if (c.moveToFirst()) counters.put("prospectiveQualified",c.getLong(0));
        }
        record.put("counters",counters);
        batch.add("UPDATE r27_generation SET champion_holdout_hr=?,prev_champion_holdout_hr=?,null_champion_holdout_hr=?,i00_champion_holdout_hr=?,paired_lcb=?,verified=?,detail_json=? WHERE loop=? AND generation=? AND dataset_hash=?",
                StoreR27.EvolutionSink.holdHr(holdout,"championHoldout"),StoreR27.EvolutionSink.holdHr(holdout,"previousHoldout"),StoreR27.EvolutionSink.holdHr(holdout,"nullHoldout"),StoreR27.EvolutionSink.holdHr(holdout,"i00Holdout"),
                holdout.get("pairedLcbVsPrevious"),Boolean.TRUE.equals(holdout.get("verified")) ? 1 : 0,JsonR27.write(record),RuntimeR27.LOOP,generation,task.datasetHash);
    }
    static long count(SQLiteDatabase ro, String sql) { try (Cursor c = ro.rawQuery(sql,null)) { return c.moveToFirst() ? c.getLong(0) : 0; } }

    static String encode(FrozenConfirmationR30.Task task, ReplayEvaluatorR27.Trace trace) {
        Map<String,Object> m = new LinkedHashMap<>(); m.put("n",(long)trace.u.length); m.put("from",(long)task.from); m.put("to",(long)task.to);
        m.put("position",(long)trace.position); m.put("temperature",trace.temperature); List<Object> rows = new ArrayList<>();
        for (int t = task.from; t < task.to; t++) rows.add(Arrays.asList(trace.skipped[t],trace.act[t],(long)trace.hit[t],trace.pHit[t],trace.pActual[t],trace.u[t],
                (long)trace.k3[t*3],(long)trace.k3[t*3+1],(long)trace.k3[t*3+2]));
        if(trace.position==0){
            List<Integer> selected=new ArrayList<>();
            for(int t=task.from;t<task.to;t++)selected.add(trace.skipped[t]?0:trace.at(t));
            m.put("positionsR24",selected);
        }
        if(trace.foldStartR35>=0){
            FoldStudyR35.require(trace.foldLockR35!=null,"UNLOCKED_TRACE");
            m.put("foldLockR35",trace.foldLockR35);
            m.put("foldRowsR35",FoldStudyR35.encode(trace,task.from));
        }
        m.put("rows",rows); return JsonR27.write(m);
    }
    private static ReplayEvaluatorR27.Trace decode(String text) { return decode(text,-1); }
    @SuppressWarnings("unchecked") static ReplayEvaluatorR27.Trace decode(String text,int expectedRows) {
        Map<String,Object> m = (Map<String,Object>)JsonR27.parse(text);
        if(expectedRows>=0&&(JsonR27.num(m.get("n"))!=expectedRows||JsonR27.num(m.get("from"))<0
                ||JsonR27.num(m.get("to"))>expectedRows))throw new IllegalArgumentException("R11_TRACE_SIZE");
        ReplayEvaluatorR27.Trace trace = new ReplayEvaluatorR27.Trace((int)JsonR27.num(m.get("n")),(int)JsonR27.num(m.get("from")),(int)JsonR27.num(m.get("to")),(int)JsonR27.num(m.get("position")),JsonR27.num(m.get("temperature")));
        if(m.containsKey("foldRowsR35")||m.containsKey("foldLockR35")){
            trace.foldLockR35=(String)m.get("foldLockR35");
            FoldStudyR35.require(trace.foldLockR35!=null&&trace.foldLockR35.matches("[0-9a-f]{64}"),"LOCK");
            FoldStudyR35.restore(trace,(String)m.get("foldRowsR35"));
        }
        List<Object> rows = (List<Object>)m.get("rows");
        List<?> positions=(List<?>)m.get("positionsR24");
        if(trace.position==0?(positions==null||positions.size()!=rows.size()):positions!=null)
            throw new IllegalStateException("R24_CONFIRM_POSITION_COUNT");
        if (rows.size() != trace.to - trace.from) throw new IllegalStateException("R30_CONFIRM_TRACE_ROWS");
        for (int t = trace.from; t < trace.to; t++) {
            List<Object> r = (List<Object>)rows.get(t-trace.from); trace.skipped[t] = Boolean.TRUE.equals(r.get(0)); trace.act[t] = Boolean.TRUE.equals(r.get(1));
            if(trace.position==0){
                Object p=positions.get(t-trace.from);
                if(!(p instanceof Long)||((Long)p)<0||((Long)p)>10||(((Long)p)==0)!=trace.skipped[t])
                    throw new IllegalStateException("R24_CONFIRM_POSITION");
                if(!trace.skipped[t])trace.bind(t,Math.toIntExact((Long)p));
            }
            trace.hit[t] = (byte)JsonR27.num(r.get(2)); trace.pHit[t] = JsonR27.num(r.get(3)); trace.pActual[t] = JsonR27.num(r.get(4)); trace.u[t] = JsonR27.num(r.get(5));
            for (int k = 0; k < 3; k++) trace.k3[t*3+k] = (int)JsonR27.num(r.get(6+k));
        }
        return trace;
    }
}
