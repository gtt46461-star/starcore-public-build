package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;

/** Optional observer of original natural R27 freezes. It never predicts, opens
 * HOLDOUT again, changes a champion, registers a shadow or authorizes REAL. */
public final class ImprovementStoreR31 {
    private ImprovementStoreR31() {}
    public static final String VERSION="R31_PROSPECTIVE_PAIRED_IMPROVEMENT_1";
    public static final long MAX_BYTES=32L<<20;
    public static final int WINDOW=SplitR27.BLOCK;
    public static final String[] DDL;
    static {
        List<String> sql=new ArrayList<>();
        sql.add("CREATE TABLE IF NOT EXISTS r31_improvement_quota(singleton INTEGER PRIMARY KEY CHECK(singleton=1),used_bytes INTEGER NOT NULL CHECK(used_bytes>=0 AND used_bytes<=33554432),source_revision INTEGER NOT NULL DEFAULT 0 CHECK(source_revision>=0))");
        sql.add("CREATE TABLE IF NOT EXISTS r31_improvement_registration(segment_key TEXT PRIMARY KEY,experiment_id TEXT NOT NULL UNIQUE,packet_key TEXT NOT NULL,parent_runtime_id TEXT NOT NULL,child_runtime_id TEXT NOT NULL,window_from INTEGER NOT NULL,window_to INTEGER NOT NULL,registered_at INTEGER NOT NULL,registration_json TEXT NOT NULL CHECK(length(CAST(registration_json AS BLOB))<=32768),registration_hash TEXT NOT NULL)");
        sql.add("CREATE TABLE IF NOT EXISTS r31_improvement_cost(policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,cpu_nanos INTEGER NOT NULL CHECK(cpu_nanos>=0),freeze_hash TEXT NOT NULL,measured_at INTEGER NOT NULL,PRIMARY KEY(policy_hash,target_ordinal))");
        sql.add("CREATE TABLE IF NOT EXISTS r31_improvement_claim(segment_key TEXT PRIMARY KEY,claim_json TEXT NOT NULL CHECK(length(CAST(claim_json AS BLOB))<=262144),claim_hash TEXT NOT NULL,evidence_hash TEXT NOT NULL,source_revision INTEGER NOT NULL,frozen_revision INTEGER NOT NULL,recorded_at INTEGER NOT NULL)");
        sql.add("CREATE INDEX IF NOT EXISTS idx_r31_improvement_window ON r31_improvement_registration(window_to,segment_key)");
        ImprovementDebtR24.definitions(sql);
        for(String table:new String[]{"r31_improvement_registration","r31_improvement_cost","r31_improvement_claim",ImprovementDebtR24.LATE}){
            String charge=table.endsWith("registration")?"length(CAST(NEW.registration_json AS BLOB))+1024":table.endsWith("claim")?"length(CAST(NEW.claim_json AS BLOB))+512":"512";
            sql.add("CREATE TRIGGER IF NOT EXISTS "+table+"_no_update BEFORE UPDATE ON "+table+" BEGIN SELECT RAISE(ABORT,'R31_IMPROVEMENT_ORIGINAL_IMMUTABLE'); END");
            sql.add("CREATE TRIGGER IF NOT EXISTS "+table+"_no_delete BEFORE DELETE ON "+table+" BEGIN SELECT RAISE(ABORT,'R31_IMPROVEMENT_ORIGINAL_IMMUTABLE'); END");
            String key=table.endsWith("cost")?"policy_hash=NEW.policy_hash AND target_ordinal=NEW.target_ordinal":"segment_key=NEW.segment_key";
            sql.add("CREATE TRIGGER IF NOT EXISTS "+table+"_no_replace BEFORE INSERT ON "+table+" WHEN EXISTS(SELECT 1 FROM "+table+" WHERE "+key+") BEGIN SELECT RAISE(IGNORE); END");
            sql.add("CREATE TRIGGER IF NOT EXISTS "+table+"_admit BEFORE INSERT ON "+table+" BEGIN SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM r31_improvement_quota WHERE singleton=1 AND used_bytes+"+charge+"<=33554432) THEN RAISE(ABORT,'R31_IMPROVEMENT_RESOURCE_WAIT') END; END");
            sql.add("CREATE TRIGGER IF NOT EXISTS "+table+"_account AFTER INSERT ON "+table+" BEGIN UPDATE r31_improvement_quota SET used_bytes=used_bytes+"+charge+",source_revision=source_revision+1 WHERE singleton=1; END");
        }
        sql.add("CREATE TABLE IF NOT EXISTS r31_improvement_operator_attempt(attempt_id TEXT PRIMARY KEY,work_id TEXT NOT NULL,slice_start INTEGER NOT NULL,operation TEXT NOT NULL,owner TEXT NOT NULL,worker_id INTEGER NOT NULL,parent_hash TEXT NOT NULL,child_hash TEXT NOT NULL,dataset_hash TEXT NOT NULL,source_commit TEXT NOT NULL,source_revision INTEGER NOT NULL,input_hash TEXT NOT NULL,role TEXT NOT NULL CHECK(role='SELECT'),cpu_ns INTEGER,wall_ns INTEGER,attempt_state TEXT NOT NULL)");
        sql.add("CREATE TABLE IF NOT EXISTS r31_improvement_operator_slice(work_id TEXT NOT NULL,slice_start INTEGER NOT NULL,attempt_id TEXT NOT NULL UNIQUE,PRIMARY KEY(work_id,slice_start),FOREIGN KEY(attempt_id) REFERENCES r31_improvement_operator_attempt(attempt_id))");
        sql.add("CREATE INDEX IF NOT EXISTS idx_r31_improvement_operator_object ON r31_improvement_operator_attempt(parent_hash,child_hash,dataset_hash,source_commit,source_revision,operation,input_hash)");
        DDL=sql.toArray(new String[0]);
    }
    /** Named worker attempt. The paired replay checkpoint transaction alone can commit its slice. */
    public static final class OperatorAttempt {
        private final String attempt = UUID.randomUUID().toString();
        private final String work, operation, owner, child;
        private final int start;
        private final long thread;
        private final ResearchContractR30R1 contract;
        private long cpuStart, wallStart;

        public OperatorAttempt(ResearchContractR30R1 contract,String child,String operation,String owner,int start) {
            if(contract.role!=ResearchContractR30R1.Role.SELECT || start<0 || owner.isEmpty())
                throw new IllegalArgumentException("OPERATOR_COST_SCOPE");
            this.contract=contract;
            this.child=ResearchContractR30R1.sha(child);
            this.operation=PairedReplayRunnerR30R1.Protocol.valueOf(operation).name();
            this.owner=owner;
            this.start=start;
            thread=Thread.currentThread().getId();
            work=StatsR27.sha256(JsonR27.write(Arrays.asList(contract.inputHash,contract.sourceCommit,
                    contract.datasetHash,contract.sourceRevision,contract.policyHash,child,contract.abi,operation)));
        }

        String attemptIdR24(){return attempt;}

        public void open(ResearchWriteQueueR27.Batch batch) {
            batch.add("INSERT OR IGNORE INTO r31_improvement_operator_attempt VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    attempt,work,start,operation,owner,thread,contract.policyHash,child,contract.datasetHash,
                    contract.sourceCommit,contract.sourceRevision,contract.inputHash,"SELECT",null,null,"STARTED");
        }

        public void startClock() {
            if(thread!=Thread.currentThread().getId()) throw new IllegalStateException("OPERATOR_COST_THREAD");
            wallStart=android.os.SystemClock.elapsedRealtimeNanos();
            cpuStart=android.os.Debug.threadCpuTimeNanos();
        }

        public void finish(ResearchWriteQueueR27.Batch batch,boolean computed) {
            long cpu=android.os.Debug.threadCpuTimeNanos(),wall=android.os.SystemClock.elapsedRealtimeNanos();
            if(thread!=Thread.currentThread().getId() || wallStart==0) throw new IllegalStateException("OPERATOR_COST_THREAD");
            Long measured=cpuStart>=0 && cpu>=cpuStart ? cpu-cpuStart : null;
            batch.add("UPDATE r31_improvement_operator_attempt SET cpu_ns=?,wall_ns=?,attempt_state=? WHERE attempt_id=? AND attempt_state='STARTED'",
                    measured,wall-wallStart,computed?"COMPUTED":"FAILED",attempt);
            wallStart=0;
        }

        public void commitWithCheckpoint(ResearchWriteQueueR27.Batch checkpoint) {
            checkpoint.add("INSERT OR IGNORE INTO r31_improvement_operator_slice SELECT work_id,slice_start,attempt_id FROM r31_improvement_operator_attempt WHERE attempt_id=? AND attempt_state='COMPUTED'",attempt);
        }
    }

    static boolean operatorCostsReady(SQLiteDatabase db) {
        return SchemaR27.tableExists(db,"r31_improvement_operator_attempt")
                && SchemaR27.tableExists(db,"r31_improvement_operator_slice");
    }

    public static void readOperatorCost(SQLiteDatabase db,Map<String,Object> row,String parent,String child,
                                        String dataset,long revision,String input) {
        row.put("perObjectCpuNs",null);
        row.put("costScope","RETRAIN_REMOVED_PAIRED_WORKER_SLICES");
        row.put("costReason","NO_MATCHING_COMMITTED_SLICE");
        if(child==null || !operatorCostsReady(db))return;
        List<String> args=new ArrayList<>(Arrays.asList(parent,child,dataset,BuildConfig.SOURCE_COMMIT_R26,Long.toString(revision)));
        String filter=" WHERE a.parent_hash=? AND a.child_hash=? AND a.dataset_hash=? AND a.source_commit=? AND a.source_revision=? AND a.role='SELECT' AND a.operation='RETRAIN_REMOVED'";
        if(input!=null){filter+=" AND a.input_hash=?";args.add(input);}
        String sql="SELECT s.attempt_id IS NOT NULL,count(*),count(a.cpu_ns),sum(a.cpu_ns),sum(a.wall_ns) "
                +"FROM r31_improvement_operator_attempt a LEFT JOIN r31_improvement_operator_slice s ON a.attempt_id=s.attempt_id "
                +filter+" GROUP BY s.attempt_id IS NOT NULL";
        try(Cursor c=db.rawQuery(sql,args.toArray(new String[0]))) {
            while(c.moveToNext()) {
                boolean committed=c.getInt(0)!=0;
                String prefix=committed?"committed":"uncommitted";
                long count=c.getLong(1),measured=c.getLong(2);
                row.put(prefix+"Attempts",count);
                row.put(prefix+"CpuUnknown",count-measured);
                row.put(prefix+"MeasuredCpuNs",c.isNull(3)?null:c.getLong(3));
                row.put(prefix+"MeasuredWallNs",c.isNull(4)?null:c.getLong(4));
                if(committed && measured==count) {
                    row.put("perObjectCpuNs",c.getLong(3));
                    row.put("costReason","MEASURED_COMMITTED_SLICES");
                }
            }
        }
    }

    /** Compile only the expected DDL and address list once. Definitions,
     * archive ownership and quota are read again on every call. */
    private static final class ExpectedSchema {
        final Map<String,String> expected=new LinkedHashMap<>();
        final String query;
        static final String[] GUARDS=guards();
        static final ExpectedSchema CORE=new ExpectedSchema(false),FROZEN=new ExpectedSchema(true);
        ExpectedSchema(boolean frozen){
            List<String> required=new ArrayList<>(Arrays.asList(DDL));
            if(frozen)Collections.addAll(required,GUARDS);
            List<String> names=new ArrayList<>();
            for(String sql:required){
                String token=" IF NOT EXISTS ";int start=sql.indexOf(token);
                int from=start+token.length(),end=from;
                while(end<sql.length()&&sql.charAt(end)!=' '&&sql.charAt(end)!='(')end++;
                String key=sql.substring(from,end);
                if(start<0||!key.matches("[A-Za-z0-9_]+")||expected.put(key,sql.substring(0,start)+" "+sql.substring(from))!=null)
                    throw new IllegalArgumentException("IMPROVEMENT_INVALID_SCHEMA_NAME");
                names.add("'"+key+"'");
            }
            query="SELECT name,sql FROM sqlite_master WHERE name IN ("+String.join(",",names)+")";
        }
    }
    private static boolean frozenInstalled(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='r27_live_frozen'",null)){
            return c.moveToFirst();
        }
    }
    public static boolean ready(SQLiteDatabase db){
        boolean yield=CooperativeContinuationR26.installed()&&!db.inTransaction();
        if(yield)CooperativeContinuationR26.poll();
        ExpectedSchema layout=frozenInstalled(db)?ExpectedSchema.FROZEN:ExpectedSchema.CORE;
        Set<String> names=new HashSet<>();
        if(yield)CooperativeContinuationR26.poll();
        try(Cursor c=db.rawQuery(layout.query,null)){
            while(c.moveToNext()){
                String key=c.getString(0),sql=layout.expected.get(key);
                if(sql==null||!names.add(key)||!sql.equals(c.getString(1)))return false;
            }
        }
        if(names.size()!=layout.expected.size())return false;
        try(Cursor c=db.rawQuery("SELECT used_bytes FROM r31_improvement_quota WHERE singleton=1",null)){
            return c.moveToFirst()&&c.getLong(0)>=0&&c.getLong(0)<=MAX_BYTES;
        }
    }
    public static String[] sourceGuardsR31(SQLiteDatabase db){
        return frozenInstalled(db)?ExpectedSchema.GUARDS.clone():new String[0];
    }
    private static String[] guards(){
        List<String> guards=new ArrayList<>();for(String op:new String[]{"INSERT","UPDATE","DELETE"}){
            String condition="UPDATE".equals(op)?registeredOriginal("OLD")+" OR "+registeredOriginal("NEW"):registeredOriginal("DELETE".equals(op)?"OLD":"NEW");
            guards.add("CREATE TRIGGER IF NOT EXISTS r31_improvement_frozen_"+op.toLowerCase(Locale.ROOT)+" AFTER "+op+" ON r27_live_frozen WHEN ("+condition+") BEGIN UPDATE r31_improvement_quota SET source_revision=source_revision+1 WHERE singleton=1; END");
        }
        guards.add(ImprovementDebtR24.wakeTrigger());
        return guards.toArray(new String[0]);
    }
    private static String registeredOriginal(String row){return "EXISTS(SELECT 1 FROM r31_improvement_registration r WHERE r.segment_key='R31_NATURAL_CALENDAR_BLOCK:'||CAST("+row+".target_ordinal/720 AS INTEGER) AND (r.parent_runtime_id="+row+".policy_hash OR r.child_runtime_id="+row+".policy_hash))";}
    static long frozenRevision(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT source_revision FROM r31_improvement_quota WHERE singleton=1",null)){return c.moveToFirst()?c.getLong(0):-1;}}
    /** MIGRATION owner only; an old nonempty store cannot acquire a zero debt. */
    public static void seedWithinMigrationR31(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("R31_IMPROVEMENT_MIGRATION_REQUIRED");
        try(Cursor c=db.rawQuery("SELECT 1 FROM r31_improvement_quota WHERE singleton=1",null)){if(c.moveToFirst())return;}
        for(String table:new String[]{"r31_improvement_registration","r31_improvement_cost","r31_improvement_claim",ImprovementDebtR24.WAIT,ImprovementDebtR24.LATE})try(Cursor c=db.rawQuery("SELECT 1 FROM "+table+" LIMIT 1",null)){if(c.moveToFirst())throw new IllegalStateException("R31_IMPROVEMENT_QUOTA_DEBT_UNKNOWN");}
        db.execSQL("INSERT INTO r31_improvement_quota VALUES(1,0,0)");
    }
    static boolean space(SQLiteDatabase db,long bytes){try(Cursor c=db.rawQuery("SELECT used_bytes FROM r31_improvement_quota WHERE singleton=1",null)){return c.moveToFirst()&&bytes>=0&&c.getLong(0)<=MAX_BYTES-bytes;}}
    private static Map<String,Object> map(){return new LinkedHashMap<>();}
    @SuppressWarnings("unchecked") private static Map<String,Object> parse(String s){return (Map<String,Object>)JsonR27.parse(s);}
    private static long number(Map<?,?> m,String k){Object v=m.get(k);if(!(v instanceof Number))throw new IllegalStateException("R31_IMPROVEMENT_NUMBER:"+k);return ((Number)v).longValue();}
    private static String segment(long ordinal){return "R31_NATURAL_CALENDAR_BLOCK:"+Math.floorDiv(ordinal,(long)WINDOW);}
    static Map<String,Object> selection(EvolutionLoopR27 loop){
        Map<String,Object> m=map();m.put("protocol",VERSION);m.put("selectionOwner","EvolutionLoopR27 original TRAIN/SELECT, no CONFIRM optimizer input");m.put("sourceCommit",loop.sourceCommit);m.put("semanticAbi",FrozenConfirmationR30.currentSemantics());m.put("datasetHash",loop.context().data.datasetHash);m.put("split",loop.context().split.describe());m.put("generation",loop.generation);
        PairedEnrollmentR24.cuts(m,loop.context().data,loop.context().split);
        EvolutionLoopR27.Config c=loop.cfg;m.put("seed",c.seed);m.put("births",c.births);m.put("populationCap",c.populationCap);m.put("creationCostUnits",c.creationCostUnits);m.put("creationSliceUnits",c.creationSliceUnits);m.put("mutationShare",c.mutationShare);m.put("crossoverShare",c.crossoverShare);m.put("fusionShare",c.fusionShare);m.put("expertShare",c.expertShare);m.put("nullShare",c.nullShare);m.put("selectionStateSha256",StatsR27.sha256(loop.snapshot()));return m;
    }
    /** Keep the existing historical CONFIRM result. It cannot prove a natural
     * predraw timestamp or grant a new prospective improvement declaration. */
    static Map<String,Object> outerReceipt(FrozenConfirmationR30.Task task,EvalContextR27 ctx,ReplayEvaluatorR27.Trace child,ReplayEvaluatorR27.Trace parent){
        Map<String,Object> m=map();m.put("version",VERSION);m.put("status","PROVISIONAL");m.put("evidenceRole","INDEPENDENT_HISTORICAL_CONFIRM_NOT_PROSPECTIVE");m.put("reason",parent==null?"NO_PARENT_FOR_PAIRED_COMPARISON":"HISTORICAL_REPLAY_HAS_NO_NATURAL_PREOUTCOME_FREEZE_OR_ACTUAL_PAIR_CPU_COST");m.put("taskKey",task.key);m.put("packetSha256",StatsR27.sha256(task.json()));m.put("parentHash",task.previous==null?null:task.previous.policyHash);m.put("childHash",task.champion.policyHash);m.put("datasetHash",task.datasetHash);m.put("selectionProcessHash",task.selectionProcessR31==null?null:StatsR27.sha256(JsonR27.write(task.selectionProcessR31)));m.put("windowFrom",ctx.data.ordinals[task.from]);m.put("windowTo",ctx.data.ordinals[task.to-1]);m.put("expectedCalendarOpportunities",ctx.data.ordinals[task.to-1]-ctx.data.ordinals[task.from]+1);m.put("observedDatasetRows",task.to-task.from);m.put("childTraceSha256",StatsR27.sha256(FrozenConfirmationStoreR30.encode(task,child)));m.put("parentTraceSha256",parent==null?null:StatsR27.sha256(FrozenConfirmationStoreR30.encode(task,parent)));m.put("traceOriginals","r30_confirm_trace keyed by experiment_id,dataset_hash,block_id; packet original r30_frozen_confirm; outcomes original r30_confirm_dataset");m.put("packetCreatedAt",task.frozenAt);m.put("predictionFrozenAt",null);m.put("actualCostCpuNanos",null);m.put("championReplacedByThisReceipt",false);m.put("formalAuthorityChanged",false);
        if(parent!=null)m.put("pairedSelectCompatibleDescription",VerifiedImprovementR31.developmentReceipt(task.previous.policyHash,task.champion.policyHash,parent,child,task.from,task.to));return Collections.unmodifiableMap(m);
    }
    /** Add to the original frozen packet transaction. Missing optional schema,
     * quota, unknown old selection binding or no parent never stalls CONFIRM. */
    public static void appendRegistration(ResearchWriteQueueR27.Batch batch,FrozenConfirmationR30.Task task){
        appendRegistration(batch,task,null);
    }
    static void appendRegistration(ResearchWriteQueueR27.Batch batch,FrozenConfirmationR30.Task task,
            ModelSurfaceProviderR30.FrozenModelRef model){
        batch.guardAfter(db->{registerWithin(db,task,System.currentTimeMillis(),model);return 0;});
    }
    static void registerWithin(SQLiteDatabase db,FrozenConfirmationR30.Task task,long at){
        registerWithin(db,task,at,null);
    }
    static void registerWithin(SQLiteDatabase db,FrozenConfirmationR30.Task task,long at,
            ModelSurfaceProviderR30.FrozenModelRef model){
        if(!db.inTransaction())throw new IllegalStateException("R31_IMPROVEMENT_REGISTRATION_WRITER_REQUIRED");
        String reason=task.previous==null?"NO_PREVIOUS_CHAMPION":
                task.selectionProcessR31==null?"NO_SELECTION_BINDING":
                !ready(db)?"SCHEMA_OR_QUOTA_UNAVAILABLE":
                task.previous.policyHash.equals(task.champion.policyHash)?"IDENTICAL_POLICY":
                PairedEnrollmentR24.needsModel(task)&&model==null?
                        "DYNAMIC_MODEL_NOT_FROZEN":null;
        if(reason!=null){ChampionPairR24.refused(db,task.key,reason,at);return;}
        String issue;long open;int[] numbers=new int[10];
        try(Cursor c=db.rawQuery("SELECT issue,open_time,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null)){if(!c.moveToFirst()||c.isNull(1)||c.getLong(1)<=0){
            ChampionPairR24.refused(db,task.key,"SOURCE_HEAD_UNAVAILABLE",at);return;
        }
        issue=c.getString(0);open=c.getLong(1);for(int i=0;i<10;i++)numbers[i]=c.getInt(i+2);}
        Models.Draw head=new Models.Draw();head.issue=issue;head.openTime=open;head.numbers=numbers;
        if(open>at||!TargetIssueResolver.isValid(issue)||!head.isValid()){
            ChampionPairR24.refused(db,task.key,"INVALID_SOURCE_HEAD",at);return;
        }
        long first=TargetIssueResolver.firstFutureOrdinalSU1(head,at),block=Math.floorDiv(first,(long)WINDOW)+1,from=Math.multiplyExact(block,(long)WINDOW),to=from+WINDOW-1;
        Map<String,Object> m=map();m.put("version",VERSION);m.put("sourceCommit",task.sourceCommit);m.put("semanticAbi",task.researchSemanticHash);m.put("taskKey",task.key);m.put("packetSha256",StatsR27.sha256(task.json()));m.put("selectionProcess",task.selectionProcessR31);m.put("selectionProcessHash",StatsR27.sha256(JsonR27.write(task.selectionProcessR31)));m.put("parentPolicy",task.previous.spec().fullJson());m.put("parentTau",task.previous.temperature);m.put("childPolicy",task.champion.spec().fullJson());m.put("childTau",task.champion.temperature);m.put("parentHash",task.previous.policyHash);m.put("childHash",task.champion.policyHash);m.put("parentRuntimeId",pairId(segment(from),"P",task.previous.policyHash));m.put("childRuntimeId",pairId(segment(from),"C",task.champion.policyHash));m.put("windowFrom",from);m.put("windowTo",to);m.put("registeredAt",at);m.put("sourceHead",issue);m.put("sourceRevision",SchemaR27.liveSourceRevision(db));m.put("role","NATURAL_FUTURE_OBSERVER_ONLY");m.put("errorBudget",.05);m.put("costRule","ACTUAL_CALLING_THREAD_CPU_NANOS; CHILD_TOTAL_LE_PARENT_TOTAL; NO_UTILITY_PRICE_INFERRED");m.put("opportunityRule","ALL_720_CALENDAR_ORDINALS; UNKNOWN_ROWS_NEVER_ZERO");m.put("noNewShadowOrRealPermission",true);
        long headOrdinal=TargetIssueResolver.sequenceOrdinalSU1(issue);
        reason=PairedEnrollmentR24.reason(task,at,headOrdinal,from);
        if(reason!=null){ChampionPairR24.refused(db,task.key,reason,at);return;}
        m.put("comparison",PairedEnrollmentR24.CONTRACT);m.put("packetAt",task.frozenAt);m.put("headOrdinal",headOrdinal);
        m.put("stoppingRule","ONE_FIXED_720_BLOCK_NO_EARLY_LOOK");
        m.put("abstention","BOTH_DECLARED_BEFORE_DRAW_NON_ACTION_UTILITY_ZERO");
        m.put("parentNeedsPublication",task.previous.spec().ast.modelPositions!=0);
        m.put("childNeedsPublication",task.champion.spec().ast.modelPositions!=0);
        if(PairedEnrollmentR24.needsModel(task)){
            String proof=PairedEnrollmentR24.modelProof(db,model,task.frozenAt,headOrdinal);
            if(proof==null){ChampionPairR24.refused(db,task.key,"DYNAMIC_MODEL_NOT_FROZEN",at);return;}
            m.put("modelProof",proof);m.put("learningProtocol",model.learningProtocol);
            m.put("weightsHash",model.weightsHash);m.put("modelHash",model.modelHash);
            m.put("modelThrough",model.trainedThroughOrdinal);m.put("modelAvailableAt",model.availableAt);
        }
        if(!currentRegistration(m)||number(m,"sourceRevision")<0){
            ChampionPairR24.refused(db,task.key,"SOURCE_OR_REGISTRATION_VERSION_UNKNOWN",at);return;
        }
        String json=JsonR27.write(m);int size=json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        if(size>32768||!space(db,size+1024)){
            ChampionPairR24.refused(db,task.key,size>32768?"REGISTRATION_SIZE":"WAIT_QUOTA",at);return;
        }
        String key=segment(from),experiment=StatsR27.sha256(VERSION+"|"+key+"|"+StatsR27.sha256(json));
        db.execSQL("INSERT OR IGNORE INTO r31_improvement_registration VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{key,experiment,task.key,m.get("parentRuntimeId"),m.get("childRuntimeId"),from,to,at,json,StatsR27.sha256(json)});
        if(ChampionPairR24.registration(db,task.key,key,json,StatsR27.sha256(json),at))
            PairedEnrollmentR24.attach(db,m,model);
    }
    public static final String PAIR_STATUS="OBSERVE_PAIR_R31",PAIR_RETIRED="OBSERVE_PAIR_R31_RETIRED";
    static String pairId(String segment,String arm,String policy){return StatsR27.sha256(VERSION+"|"+segment+"|"+arm+"|"+policy);}
    /** Reserve from the existing24 exploration slots, after its original
     * protected confirmation queue. No qualification/alpha slot is acquired. */
    public static int reservedObserverSlots(SQLiteDatabase db){
        if(!ready(db))return 0;String latest=RuntimeR27.latestIssue(db);if(latest==null)return 0;long head=TargetIssueResolver.sequenceOrdinalSU1(latest);
        return wantedRegistration(db,head)==null?0:2;
    }
    private static String wantedRegistration(SQLiteDatabase db,long head){
        try(Cursor c=db.rawQuery("SELECT r.registration_json,r.registration_hash,r.segment_key,r.parent_runtime_id,"
                +"r.child_runtime_id,r.window_from,r.window_to FROM r31_improvement_registration r WHERE window_to>?"
                +" AND NOT EXISTS(SELECT 1 FROM r31_improvement_claim c WHERE c.segment_key=r.segment_key)"
                +" ORDER BY window_from,segment_key LIMIT 1",new String[]{Long.toString(head)})){
            if(!c.moveToFirst()||!StatsR27.sha256(c.getString(0)).equals(c.getString(1)))return null;
            Map<String,Object> entry=parse(c.getString(0));
            long from=c.getLong(5),to=c.getLong(6);
            if(!currentRegistration(entry)||!PairedEnrollmentR24.valid(db,entry)||!segment(from).equals(c.getString(2))||Math.floorMod(from,WINDOW)!=0
                    ||to-from!=WINDOW-1||number(entry,"windowFrom")!=from||number(entry,"windowTo")!=to
                    ||!c.getString(3).equals(entry.get("parentRuntimeId"))
                    ||!c.getString(4).equals(entry.get("childRuntimeId")))return null;
            return c.getString(0);
        }
    }
    private static boolean currentRegistration(Map<String,Object> r){return VERSION.equals(r.get("version"))&&BuildConfig.SOURCE_COMMIT_R26.equals(r.get("sourceCommit"))&&FrozenConfirmationR30.currentSemantics().equals(r.get("semanticAbi"));}
    static int occupiedObserverSlots(SQLiteDatabase db,String parent,String child){
        String sql="SELECT count(*) FROM r27_live_shadow s WHERE s.policy_hash NOT IN (?,?) AND (s.status IN ('OBSERVE','OBSERVE_REPAIR1','OBSERVE_LINEAGE_R24',?) OR (s.status IN ('ACTIVE','ACTIVE_REPAIR1','OBSERVE','OBSERVE_RETIRED','OBSERVE_REPAIR1','OBSERVE_REPAIR1_RETIRED') AND EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash=s.policy_hash AND e.global_index>0 AND e.state NOT IN ('"+SequentialQualificationR27.QUALIFIED+"','"+SequentialQualificationR27.NOT_BETTER+"'))))";
        try(Cursor c=db.rawQuery(sql,new String[]{parent,child,PAIR_STATUS})){return c.moveToFirst()?c.getInt(0):RuntimeR27.OBSERVE_CAP;}
    }
    static boolean routePair(SQLiteDatabase read,Writer writer){
        String latest=RuntimeR27.latestIssue(read);if(latest==null)return false;long head=TargetIssueResolver.sequenceOrdinalSU1(latest);
        final String json=wantedRegistration(read,head);
        final Map<String,Object> reg=json==null?null:parse(json);
        final String parent=reg==null?"":(String)reg.get("parentRuntimeId"),child=reg==null?"":(String)reg.get("childRuntimeId");
        boolean retire=false;try(Cursor c=read.rawQuery("SELECT 1 FROM r27_live_shadow WHERE status=? AND policy_hash NOT IN (?,?) LIMIT 1",new String[]{PAIR_STATUS,parent,child})){retire=c.moveToFirst();}
        int present=0;try(Cursor c=read.rawQuery("SELECT count(*) FROM r27_live_shadow WHERE status=? AND policy_hash IN (?,?)",new String[]{PAIR_STATUS,parent,child})){if(c.moveToFirst())present=c.getInt(0);}
        if(!retire&&(reg==null||present==2))return false;
        int occupied=occupiedObserverSlots(read,parent,child);
        // The original observer publication first retires exploration to make
        // room. Never evict a qualification queue or expand the original cap.
        final boolean activate=reg!=null&&occupied+2<=RuntimeR27.OBSERVE_CAP;
        if(!retire&&!activate)return false;ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(db->{
            if(!ready(db)||!latest.equals(RuntimeR27.latestIssue(db))||
                    !Objects.equals(json,wantedRegistration(db,head)))return -1;
            return activate&&occupiedObserverSlots(db,parent,child)+2>RuntimeR27.OBSERVE_CAP?-1:0;
        });
        b.add("UPDATE r27_live_shadow SET status=?,reason='PAIRED_SEGMENT_ENDED_OR_INACTIVE',updated_at=? WHERE status=? AND policy_hash NOT IN (?,?)",PAIR_RETIRED,System.currentTimeMillis(),PAIR_STATUS,parent,child);
        if(activate)for(String arm:new String[]{"parent","child"}){
            String id=(String)reg.get(arm+"RuntimeId"),policy=(String)reg.get(arm+"Policy");double tau=((Number)reg.get(arm+"Tau")).doubleValue();String base=(String)reg.get(arm+"Hash");PolicySpecR27 spec=PolicySpecR27.parse(policy);if(!spec.policyHash().equals(base)||!Double.isFinite(tau)||tau<=0)throw new IllegalStateException("R31_IMPROVEMENT_OBSERVER_BINDING");
            b.add("INSERT OR IGNORE INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at,through_ordinal,base_policy,semantic_abi) VALUES(?,?,?,?,0,?,'PROSPECTIVE_PAIRED_OBSERVER_NO_ALPHA',?,?,-1,?,?)",id,policy,tau,StoreR27.pack(new double[10]),PAIR_STATUS,System.currentTimeMillis(),System.currentTimeMillis(),base,reg.get("semanticAbi"));
        }
        // INSERT OR IGNORE cannot turn a colliding policy id into a subscription.
        b.guardAfter(db->{
            if(activate){
                long target=number(reg,"windowFrom");
                List<LiveShadowsR27.Shadow> arms=LiveShadowsR27.shadows(db,LiveShadowsR27.PAIR_STATES);
                return StatsR27.sha256(json).equals(pairSnapshot(db,arms,target))?0:-1;
            }
            try(Cursor c=db.rawQuery("SELECT 1 FROM r27_live_shadow WHERE status=? AND policy_hash NOT IN (?,?) LIMIT 1",
                    new String[]{PAIR_STATUS,parent,child})){return c.moveToFirst()?-1:0;}
        });
        writer.commit("PAIRED_OBSERVER_SUBSCRIPTION",b);return true;
    }
    /** Used by the original freeze's observer lane. Outside the immutable
     * registered future window a pair consumes no numerical work or rows. */
    public static boolean permitsPairFreeze(SQLiteDatabase db,String id,long target){
        if(!ready(db))return false;try(Cursor c=db.rawQuery("SELECT registration_json,registration_hash FROM r31_improvement_registration WHERE segment_key=? AND window_from<=? AND window_to>=? AND (parent_runtime_id=? OR child_runtime_id=?)",new String[]{segment(target),Long.toString(target),Long.toString(target),id,id})){return c.moveToFirst()&&registrationIsBound(db,c.getString(0),c.getString(1));}
    }
    // Both observers must reopen the same sealed calendar and any registered model publication.
    static final String PAIR_ARMS_SQL="SELECT r.registration_json,r.registration_hash,r.parent_runtime_id,r.child_runtime_id FROM r31_improvement_registration r "
            +"WHERE r.segment_key=? AND r.window_from<=? AND r.window_to>=? AND NOT EXISTS(SELECT 1 FROM r31_improvement_claim c WHERE c.segment_key=r.segment_key)";
    static String pairSnapshot(SQLiteDatabase db,List<LiveShadowsR27.Shadow> rows,long target){
        if(rows.size()!=2||rows.get(0).id.equals(rows.get(1).id)||!ready(db))return null;
        String ordinal=Long.toString(target),key=segment(target);
        try(Cursor c=db.rawQuery(PAIR_ARMS_SQL,new String[]{key,ordinal,ordinal})){
            if(!c.moveToFirst())return null;
            String text=c.getString(0),hash=c.getString(1);
            if(!StatsR27.sha256(text).equals(hash))return null;
            Map<String,Object> r=parse(text);
            if(!currentRegistration(r)||!PairedEnrollmentR24.valid(db,r)||number(r,"windowFrom")>target||number(r,"windowTo")<target
                    ||number(r,"windowFrom")!=Math.floorDiv(target,(long)WINDOW)*WINDOW
                    ||number(r,"windowTo")-number(r,"windowFrom")!=WINDOW-1
                    ||r.get("parentHash").equals(r.get("childHash")))return null;
            for(LiveShadowsR27.Shadow row:rows){
                if(!PAIR_STATUS.equals(row.status)
                        ||!r.get("semanticAbi").equals(row.semanticAbi))return null;
                boolean parent=row.id.equals(c.getString(2));
                if(!parent&&!row.id.equals(c.getString(3)))return null;
                String arm=parent?"parent":"child",base=row.spec.policyHash();
                if((row.spec.ast.modelPositions!=0)!=PairedEnrollmentR24.dynamic(r,arm)
                        ||!row.id.equals(r.get(arm+"RuntimeId"))||!row.id.equals(pairId(key,parent?"P":"C",base))
                        ||!base.equals(r.get(arm+"Hash"))||!row.spec.fullJson().equals(r.get(arm+"Policy"))
                        ||!Double.isFinite(row.tau)||row.tau<=0||Double.compare(row.tau,((Number)r.get(arm+"Tau")).doubleValue())!=0)return null;
            }
            return hash;
        }
    }
    static final String PAIR_ACTIVE_SQL="SELECT r.registration_json FROM r27_live_shadow s JOIN r31_improvement_registration r "
            +"ON (s.policy_hash=r.parent_runtime_id OR s.policy_hash=r.child_runtime_id) WHERE r.segment_key=? AND r.registration_hash=? "
            +"AND s.policy_hash=? AND s.status=? AND s.global_index=0 AND s.spec_json=? AND s.temperature=? AND s.semantic_abi=? "
            +"AND NOT EXISTS(SELECT 1 FROM r27_live_frozen f WHERE f.policy_hash=s.policy_hash AND f.target_ordinal=?) "
            +"AND NOT EXISTS(SELECT 1 FROM r31_improvement_claim c WHERE c.segment_key=r.segment_key)";
    static boolean registrationIsBound(SQLiteDatabase db,String json,String hash){
        if(json==null||!StatsR27.sha256(json).equals(hash))return false;
        Map<String,Object> reg=parse(json);
        return currentRegistration(reg)&&PairedEnrollmentR24.valid(db,reg);
    }
    static void guardArm(ResearchWriteQueueR27.Batch b,LiveShadowsR27.Shadow row,String hash,long target){
        final String[] args={segment(target),hash,row.id,PAIR_STATUS,row.spec.fullJson(),Double.toString(row.tau),row.semanticAbi,Long.toString(target)};
        b.guardBefore(db->{try(Cursor c=db.rawQuery(PAIR_ACTIVE_SQL,args)){
            if(!c.moveToFirst()||!registrationIsBound(db,c.getString(0),hash))return -1;
            return 0;
        }});
        final String[] original={row.id,Long.toString(target),TargetIssueResolver.fromSequenceOrdinalSU1(target)};
        b.guardAfter(db->{
            try(Cursor c=db.rawQuery("SELECT position FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?"
                    +" AND target_issue=? AND status IN('FROZEN','ABSTAIN_SET_SUPPORT') AND hit=-1 AND settled_at=0"
                    +" AND length(probabilities)=80 AND frozen_at>0 AND deadline_at-frozen_at>=5000",original)){
                return c.moveToFirst()&&BoardOriginalR24.matches(db,row.spec,row.id,target,c.getInt(0))?0:-1;
            }
        });
    }
    /** Optional same-freeze writer cost observer. The before guard proves this
     * transaction created the original; missing schema never rejects a freeze. */
    public static void appendFreezeCost(SQLiteDatabase read,ResearchWriteQueueR27.Batch batch,String policy,long target,long cpuNanos){
        if(cpuNanos<=0||!ready(read))return;final String key=segment(target);
        try(Cursor c=read.rawQuery("SELECT 1 FROM r31_improvement_registration WHERE segment_key=? AND window_from<=? AND window_to>=? AND (parent_runtime_id=? OR child_runtime_id=?)",new String[]{key,Long.toString(target),Long.toString(target),policy,policy})){if(!c.moveToFirst())return;}
        final boolean[] absent={false};
        batch.guardBefore(db->{if(!ready(db))return 0;try(Cursor c=db.rawQuery("SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",new String[]{policy,Long.toString(target)})){absent[0]=!c.moveToFirst();}return 0;});
        batch.guardAfter(db->{
            if(!absent[0]||!ready(db)||!space(db,512))return 0;
            String hash=freezeHash(db,policy,target);if(hash==null)return 0;
            long now=System.currentTimeMillis();
            db.execSQL("INSERT OR IGNORE INTO r31_improvement_cost VALUES(?,?,?,?,?)",
                    new Object[]{policy,target,cpuNanos,hash,now});
            try(Cursor c=db.rawQuery("SELECT changes(),cpu_nanos,freeze_hash,measured_at FROM r31_improvement_cost"
                    +" WHERE policy_hash=? AND target_ordinal=?",new String[]{policy,Long.toString(target)})){
                return c.moveToFirst()&&c.getInt(0)==1&&c.getLong(1)==cpuNanos&&hash.equals(c.getString(2))
                        &&c.getLong(3)==now?0:-1;
            }
        });
    }
    private static final String FREEZE_COLUMNS="target_issue,position,probabilities,n1,n2,n3,act,status,frozen_at,deadline_at";
    static String freezeHash(SQLiteDatabase db,String policy,long target){try(Cursor c=db.rawQuery("SELECT "+FREEZE_COLUMNS+" FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=? AND length(probabilities)=80",new String[]{policy,Long.toString(target)})){if(!c.moveToFirst())return null;return freezeHash(c,0,policy,target);}}
    private static String freezeHash(Cursor c,int off,String policy,long target){if(c.isNull(off+2))return null;List<Object> row=new ArrayList<>();row.add(policy);row.add(target);for(int i=0;i<10;i++)row.add(c.isNull(off+i)?null:i==2?StatsR27.sha256(c.getBlob(off+i)):c.getString(off+i));return StatsR27.sha256(JsonR27.write(row));}
    static final class Prepared {final String segment,registration,claim,evidence;final long revision,frozenRevision;Prepared(String s,String r,String c,String e,long v,long f){segment=s;registration=r;claim=c;evidence=e;revision=v;frozenRevision=f;}}
    /** Called after the old CONFIRM work, once per original worker slice. At most
     * one720-row read and one immutable claim commit; no numerical work in writer. */
    public static boolean advance(SQLiteDatabase read,Writer writer){
        if(!ready(read))return false;
        if(routePair(read,writer))return true;
        if(advanceDueR24(read,writer))return true;
        return LineageObserverR24.advance(read,writer);
    }

    static boolean advanceDueR24(SQLiteDatabase read,Writer writer){
        String latest=RuntimeR27.latestIssue(read);
        if(latest==null)return false;
        long head=TargetIssueResolver.sequenceOrdinalSU1(latest);
        ImprovementDebtR24.Work w=ImprovementDebtR24.next(read,head,System.currentTimeMillis());
        if(w==null)return false;
        MemoryBudgetR31.Admission admitted=MemoryBudgetR31.processBudget().tryAcquire(
                "prospective-improvement-prepare",MemoryBudgetR31.Kind.RESEARCH,8L<<20,
                ()->Thread.currentThread().isInterrupted());
        if(!admitted.acquired())return false;
        try(MemoryBudgetR31.Lease memory=admitted.lease){
            Prepared p=prepare(read,w.key,w.json,w.registration);
            return p!=null&&ImprovementDebtR24.append(read,w,p,writer,System.currentTimeMillis());
        }
    }
    public interface Writer {void commit(String operation,ResearchWriteQueueR27.Batch batch);}
    private static String columns(String alias){StringBuilder s=new StringBuilder();for(String column:FREEZE_COLUMNS.split(",")){if(s.length()>0)s.append(',');if(column.equals("probabilities"))s.append("CASE WHEN length(").append(alias).append(".probabilities)=80 THEN ").append(alias).append(".probabilities END");else s.append(alias).append('.').append(column);}return s.toString();}
    static Prepared prepare(SQLiteDatabase db,String key,String json,String hash){return prepareAt(db,key,json,hash,System.currentTimeMillis());}
    // Explicit synthetic-clock adapter for native protocol fixtures; production uses prepare().
    static Prepared prepareAt(SQLiteDatabase db,String key,String json,String hash,long asOf){
        if(!StatsR27.sha256(json).equals(hash))throw new IllegalStateException("R31_IMPROVEMENT_REGISTRATION_HASH");Map<String,Object> reg=parse(json);long from=number(reg,"windowFrom"),to=number(reg,"windowTo"),registered=number(reg,"registeredAt");if(to-from+1!=WINDOW||!segment(from).equals(key)||Math.floorMod(from,(long)WINDOW)!=0)throw new IllegalStateException("R31_IMPROVEMENT_WINDOW");
        String parent=(String)reg.get("parentRuntimeId"),child=(String)reg.get("childRuntimeId");long revision=SchemaR27.liveSourceRevision(db),frozenRevision=frozenRevision(db);if(revision<0||frozenRevision<0)return null;
        long observedFence=ChampionPairR24.fence(db);
        boolean validEnrollment=currentRegistration(reg)&&PairedEnrollmentR24.valid(db,reg);
        var parentProgram=validEnrollment?PolicySpecR27.parse((String)reg.get("parentPolicy")):null;
        var childProgram=validEnrollment?PolicySpecR27.parse((String)reg.get("childPolicy")):null;
        long parentHits=0,childHits=0,parentActs=0,childActs=0;
        LiveInputR24 scope=new LiveInputR24(db);
        List<String> requested=new ArrayList<>();
        StringBuilder values=new StringBuilder();for(long n=from;n<=to;n++){
            requested.add(TargetIssueResolver.fromSequenceOrdinalSU1(n));
            if(values.length()>0)values.append(',');values.append('(').append(n).append(",'" ).append(TargetIssueResolver.fromSequenceOrdinalSU1(n)).append("')");}
        String sql="WITH opportunity(n,issue) AS (VALUES "+values+") SELECT o.n,o.issue,"+columns("p")+",p.hit,p.settled_at,"+columns("c")+",c.hit,c.settled_at,d.open_time,d.first_seen_at,d.dirty,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,pc.cpu_nanos,pc.freeze_hash,cc.cpu_nanos,cc.freeze_hash FROM opportunity o LEFT JOIN r27_live_frozen p ON p.policy_hash=? AND p.target_ordinal=o.n LEFT JOIN r27_live_frozen c ON c.policy_hash=? AND c.target_ordinal=o.n LEFT JOIN draws d ON d.issue=o.issue LEFT JOIN r31_improvement_cost pc ON pc.policy_hash=? AND pc.target_ordinal=o.n LEFT JOIN r31_improvement_cost cc ON cc.policy_hash=? AND cc.target_ordinal=o.n ORDER BY o.n";
        List<VerifiedImprovementR31.Opportunity> series=new ArrayList<>();List<Object> originals=new ArrayList<>();
        StringBuilder freezes=new StringBuilder(hash);
        Map<String,Long> missing=new LinkedHashMap<>();long pcpu=0,ccpu=0;boolean costKnown=true;
        var authenticated=scope.page(db,requested);
        Map<Long,FreezeReturnR24.Fact> pProof=new LinkedHashMap<>(),cProof=new LinkedHashMap<>();
        if(scope.retained){
            for(var f:FreezeReturnR24.range(db,parent,from,to))pProof.put(f.f.ordinal,f);
            for(var f:FreezeReturnR24.range(db,child,from,to))cProof.put(f.f.ordinal,f);
        }
        try(Cursor c=db.rawQuery(scope.query(sql),new String[]{parent,child,parent,child})){
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();long n=c.getLong(0);String issue=c.getString(1);String reason=null;
                String ph=c.isNull(2)?null:freezeHash(c,2,parent,n),ch=c.isNull(14)?null:freezeHash(c,14,child,n);List<Object> original=new ArrayList<>();original.add(n);original.add(ph);original.add(ch);for(int col:new int[]{12,13,24,25})original.add(c.isNull(col)?null:c.getString(col));for(int col=26;col<43;col++)original.add(c.isNull(col)?null:c.getString(col));originals.add(original);
                freezes.append('|').append(n).append(':').append(ph).append(':').append(ch)
                        .append(':').append(c.getString(40)).append(':').append(c.getString(42));
                if(!validEnrollment)reason="UNVERIFIED_PAIR_REGISTRATION";
                else if(c.isNull(26)||c.isNull(27)||c.isNull(28)||c.getLong(26)<=0||c.getLong(27)<=0||c.getInt(28)!=0)reason="DRAW_TIME_OR_ORIGINAL_UNKNOWN";
                else if(c.getLong(27)<c.getLong(26))reason="RESULT_KNOWN_BEFORE_OPEN";
                else if(c.getLong(26)>asOf||c.getLong(27)>asOf)reason="OUTCOME_CLOCK_AFTER_OBSERVATION";
                else if(!validDraw(c)||scope.retained&&!sameInputR24(c,authenticated.get(issue)))reason="INVALID_DRAW_ORIGINAL";
                else if(ph==null||ch==null)reason="MISSING_DUAL_ARM_ORIGINAL";
                else if(scope.retained&&(!verifiedArmR24(c,2,pProof.get(n),authenticated.get(issue))
                        ||!verifiedArmR24(c,14,cProof.get(n),authenticated.get(issue))))reason="FUTURE_RETURN_OR_LABEL_UNPROVEN";
                else if(!issue.equals(c.getString(2))||!issue.equals(c.getString(14)))reason="TARGET_IDENTITY_MISMATCH";
                else if(!BoardOriginalR24.matches(db,parentProgram,parent,n,c.getInt(3))||
                        !BoardOriginalR24.matches(db,childProgram,child,n,c.getInt(15))||
                        !validArm(c,2,registered,Math.min(c.getLong(26),c.getLong(27)),parentProgram,scope.retained)
                        ||!validArm(c,14,registered,Math.min(c.getLong(26),c.getLong(27)),childProgram,scope.retained))reason="NOT_REGISTERED_PREOUTCOME_OR_INVALID_ORIGINAL";
                else if(c.isNull(12)||c.isNull(24)||c.isNull(13)||c.isNull(25)||c.getInt(12)<0||c.getInt(24)<0)reason="ORIGINAL_NOT_SETTLED";
                else reason=ChampionPairR24.observationTime(c.getLong(26),c.getLong(27),c.getLong(13),c.getLong(25),asOf);
                if(reason!=null){missing.put(reason,missing.getOrDefault(reason,0L)+1);continue;}
                int pp=c.getInt(3),cp=c.getInt(15);int py=c.getInt(28+pp),cy=c.getInt(28+cp);boolean pa=c.getInt(8)==1,ca=c.getInt(20)==1;boolean pHit=hit(c,5,py),cHit=hit(c,17,cy);
                if(c.getInt(12)!=(pHit?1:0)||c.getInt(24)!=(cHit?1:0)){missing.put("SETTLEMENT_ORIGINAL_CONFLICT",missing.getOrDefault("SETTLEMENT_ORIGINAL_CONFLICT",0L)+1);continue;}
                double[] pv=StoreR27.unpack(c.getBlob(4)),cv=StoreR27.unpack(c.getBlob(16));double pm=pa?pv[c.getInt(5)-1]+pv[c.getInt(6)-1]+pv[c.getInt(7)-1]:0,
                        cm=ca?cv[c.getInt(17)-1]+cv[c.getInt(18)-1]+cv[c.getInt(19)-1]:0;
                if(pa){parentActs++;if(pHit)parentHits++;}
                if(ca){childActs++;if(cHit)childHits++;}
                series.add(new VerifiedImprovementR31.Opportunity(n,Math.max(c.getLong(10),c.getLong(22)),Math.min(c.getLong(26),c.getLong(27)),pa,pHit,pm,ca,cHit,cm));
                if(c.isNull(39)||c.isNull(41)||c.getLong(39)<=0||c.getLong(41)<=0||!ph.equals(c.getString(40))||!ch.equals(c.getString(42))){costKnown=false;continue;}
                pcpu=Math.addExact(pcpu,c.getLong(39));ccpu=Math.addExact(ccpu,c.getLong(41));
            }
        }
        if(SchemaR27.liveSourceRevision(db)!=revision||frozenRevision(db)!=frozenRevision||ChampionPairR24.fence(db)!=observedFence)return null;String evidence=StatsR27.sha256(JsonR27.write(originals));long cost=costKnown?Math.addExact(pcpu,ccpu):0;
        boolean costDominance=costKnown&&ccpu<=pcpu&&cost>0;
        VerifiedImprovementR31.Evidence e=new VerifiedImprovementR31.Evidence(StatsR27.sha256(hash+"|"+key),(String)reg.get("parentHash"),(String)reg.get("childHash"),from,to,key,(String)reg.get("selectionProcessHash"),evidence,evidence,.05,cost,costDominance?0:Double.NaN,series);
        VerifiedImprovementR31.Claim claim=VerifiedImprovementR31.record(new VerifiedImprovementR31.Ledger(),e,VerifiedImprovementR31.z(.05));Map<String,Object> out=new LinkedHashMap<>(claim.trace());
        if(!missing.isEmpty()||!costKnown||!costDominance){out.put("status","PROVISIONAL");List<Object> reasons=new ArrayList<>(claim.reasons);if(!missing.isEmpty())reasons.add("INCOMPLETE_OR_INVALID_ORIGINAL_OPPORTUNITIES");if(!costKnown)reasons.add("MISSING_MEASURED_PAIR_CPU_COST");if(costKnown&&!costDominance)reasons.add("CHILD_CPU_COST_NONINFERIORITY_NOT_ESTABLISHED");out.put("reasons",reasons);}
        // Numeric status describes only the incumbent/challenger comparison. Previous != genetic parent.
        out.put("comparisonScope",ChampionPairR24.SCOPE);
        out.put("parentActions",parentActs);out.put("parentHitsOnPairedTargets",parentHits);
        out.put("childActions",childActs);out.put("childHitsOnPairedTargets",childHits);
        out.put("dualFreezeHashR24",StatsR27.sha256(freezes.toString()));
        out.put("sourceFenceR24",observedFence);out.put("asOfR24",asOf);
        if(validEnrollment&&!PairedEnrollmentR24.valid(db,reg))return null;
        if(observedFence<0||!validEnrollment){
            out.put("status","PROVISIONAL");
            out.put("identityProblem",observedFence<0?"MISSING_SOURCE_JOURNAL":"OLD_REGISTRATION_VERSION");
        }
        out.put("genealogicalImprovementVerified",false);
        out.put("eligibleForQ06",false);
        out.put("version",VERSION);out.put("role","NATURAL_FUTURE_OBSERVER_ONLY_NOT_REAL_AUTHORITY");out.put("registrationHash",hash);out.put("parentRuntimeId",parent);out.put("childRuntimeId",child);out.put("expectedCalendarOpportunities",WINDOW);out.put("validPairedOpportunities",series.size());out.put("unknownOrInvalidByReason",missing);out.put("originalsHash",evidence);out.put("originalLocator","r27_live_frozen parent+child policy_hash,target_ordinal; draws.issue; r31_improvement_cost; immutable registration packet");out.put("parentCpuNanos",costKnown?pcpu:null);out.put("childCpuNanos",costKnown?ccpu:null);out.put("cpuCostScope","ACTUAL_CALLING_THREAD_ONLY_NOT_PROCESS_OR_NATIVE_TOTAL");out.put("costRule",reg.get("costRule"));out.put("championReplacedByThisClaim",false);out.put("formalAuthorityChanged",false);String encoded=JsonR27.write(out);if(encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>262144)throw new IllegalStateException("R31_IMPROVEMENT_CLAIM_BOUND");return new Prepared(key,hash,encoded,evidence,revision,frozenRevision);
    }
    private static boolean verifiedArmR24(Cursor c,int off,FreezeReturnR24.Fact arm,
            com.ethk3.novaonepro.DrawDependencyInputCP12.OriginalR24 input){
        if(arm==null||!arm.same(input))return false;
        var f=arm.f;
        return f.issue.equals(c.getString(off))&&f.pos==c.getLong(off+1)&&java.util.Arrays.equals(f.raw,c.getBlob(off+2))
                &&f.a==c.getInt(off+3)&&f.b==c.getInt(off+4)&&f.c==c.getInt(off+5)&&f.act==c.getInt(off+6)
                &&arm.status.equals(c.getString(off+7))&&f.freeze==c.getLong(off+8)&&f.deadline==c.getLong(off+9)
                &&f.hit==c.getLong(off+10)&&f.settled==c.getLong(off+11);
    }
    private static boolean sameInputR24(Cursor c,com.ethk3.novaonepro.DrawDependencyInputCP12.OriginalR24 d){
        if(d==null||d.opened!=c.getLong(26)||d.seen!=c.getLong(27))return false;
        for(int i=1;i<=10;i++)if(d.at(i)!=c.getInt(28+i))return false;
        return true;
    }
    private static boolean validDraw(Cursor c){int bits=0;for(int col=29;col<=38;col++){int n=c.getInt(col);if(n<1||n>10||(bits&(1<<n))!=0)return false;bits|=1<<n;}return true;}
    private static boolean hit(Cursor c,int off,int actual){return actual==c.getInt(off)||actual==c.getInt(off+1)||actual==c.getInt(off+2);}
    static boolean validArm(Cursor c,int off,long registered,long observed,PolicySpecR27 program,boolean retained){
        for(int k=0;k<10;k++)if(c.isNull(off+k))return false;
        if(program==null||(program.position==0?!BoardProgramR24.contract(program):program.position!=c.getInt(off+1))||c.getInt(off+1)<1||c.getInt(off+1)>10||c.getType(off+2)!=Cursor.FIELD_TYPE_BLOB||c.getBlob(off+2).length!=80||c.getLong(off+8)<=registered||c.getLong(off+8)>=observed||c.getLong(off+9)-LiveShadowsR27.FREEZE_MARGIN_MS<c.getLong(off+8)||c.getInt(off+6)<0||c.getInt(off+6)>1)return false;
        int a=c.getInt(off+3),b=c.getInt(off+4),d=c.getInt(off+5);
        if("ABSTAIN_SET_SUPPORT".equals(c.getString(off+7)))return retained&&SetIntersectionPolicyR30.exact(program)
                &&c.getLong(off+6)==0&&a==0&&b==0&&d==0&&Arrays.equals(c.getBlob(off+2),new byte[80]);
        if(!"FROZEN".equals(c.getString(off+7))||retained&&program.rule==PolicySpecR27.Rule.ALWAYS&&c.getInt(off+6)==0)return false;
        if(a<1||a>10||b<1||b>10||d<1||d>10||a==b||a==d||b==d)return false;return ProbabilityOriginalR24.valid(c.getBlob(off+2),PitGuardR30.PROB_SUM_TOLERANCE);
    }
    /** Bounded SQL projection; reports never start/settle a comparison. */
    public static Map<String,Object> report(SQLiteDatabase db){Map<String,Object> out=map();out.put("version",VERSION);out.put("role","PROSPECTIVE_OBSERVER_NOT_CHAMPION_OR_REAL_AUTHORITY");out.put("championReplaced",false);ChampionPairR24.report(db,out);if(!ready(db)){out.put("state","UNKNOWN_SCHEMA_OR_QUOTA");out.put("registrations",null);out.put("claims",null);return out;}
        try(Cursor c=db.rawQuery("SELECT (SELECT count(*) FROM r31_improvement_registration),(SELECT count(*) FROM r31_improvement_claim),used_bytes FROM r31_improvement_quota WHERE singleton=1",null)){if(c.moveToFirst()){out.put("registrations",c.getLong(0));out.put("claims",c.getLong(1));out.put("accountedBytes",c.getLong(2));out.put("hardByteLimit",MAX_BYTES);out.put("state",c.getLong(2)>=MAX_BYTES-262656?"RESOURCE_WAIT":"RECORDED_OR_WAITING_NATURAL_FUTURE");}}
        List<Object> claims=new ArrayList<>();try(Cursor c=db.rawQuery("SELECT segment_key,CASE WHEN length(CAST(claim_json AS BLOB))<=262144 THEN claim_json END,claim_hash,evidence_hash,source_revision,frozen_revision,recorded_at FROM r31_improvement_claim ORDER BY recorded_at DESC,segment_key LIMIT 8",null)){while(c.moveToNext()){Map<String,Object> item=map();item.put("segment",c.getString(0));item.put("claimHash",c.getString(2));item.put("originalsHash",c.getString(3));item.put("sourceRevisionAtClaim",c.getLong(4));item.put("frozenRevisionAtClaim",c.getLong(5));item.put("recordedAt",c.getLong(6));if(c.isNull(1)||!StatsR27.sha256(c.getString(1)).equals(c.getString(2)))item.put("status","UNKNOWN_CLAIM_HASH");else{Map<String,Object> value=parse(c.getString(1));for(String key:new String[]{"status","reasons","parentHash","childHash","windowFrom","windowTo","expectedCalendarOpportunities","validPairedOpportunities","unknownOrInvalidByReason","parentActs","childActs","meanDifference","lowerBound","parentCpuNanos","childCpuNanos","originalLocator"})item.put(key,value.get(key));ChampionPairR24.project(db,item,value);item.put("validationScope","IMMUTABLE_RECORDED_CLAIM; SOURCE_EVENTS_CHECKED_IF_AVAILABLE; CURRENT_ORIGINALS_NOT_REHASHED_BY_REPORT");}claims.add(item);}}
        ImprovementDebtR24.report(db,out);
        out.put("lastClaims",claims);out.put("comparisonScope",ChampionPairR24.SCOPE);out.put("eligibleForQ06",false);out.put("naturalQuality","NOT_PROVEN_BY_REGISTRATION_OR_CLAIM_ALONE");return Collections.unmodifiableMap(out);}
}
