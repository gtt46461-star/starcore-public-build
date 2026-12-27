package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** R27 live shadow pool: FUTURE evidence only (docs/01 1.4). Predictions for the next target are prepared right
 * after the previous draw and frozen with one small write before the deadline (R27-008); a freeze that cannot be
 * written before the deadline is recorded as DEADLINE_MISSED and never back-filled. Settled rows feed the e-process
 * (R27-040), certificates (R27-041) and the mainline choice (R27-042). Same-period negative controls (I00 champion,
 * shuffled-label champion) are frozen exactly like shadows. */
public final class LiveShadowsR27 {
    private LiveShadowsR27() {}
    static final String LIVE_STATES = "('ACTIVE','ACTIVE_REPAIR1','CONTROL_I00','CONTROL_NULL')";
    /** R27.4: observers are the current best evolved candidates frozen every period next to the shadows. They have no
     * e-process, global index or certificate, so they never spend α and never reach the mainline; they only make every
     * strategy's real per-period record visible (docs/01: FUTURE evidence is collected, qualification is unchanged). */
    static final String OBSERVE_STATES = "('OBSERVE','OBSERVE_REPAIR1')";

    static final String PAIR_STATES="('"+ImprovementStoreR31.PAIR_STATUS+"')";
    static long measuredPairCpu(long start,long end){return start>=0&&end>=start?end-start:-1;}

    /** Count the shadow and observer rosters that the pre-draw worker actually reads. */
    public static int scheduledPolicyCount(SQLiteDatabase db, android.os.CancellationSignal cancel) {
        String sql = "SELECT COUNT(*) FROM r27_live_shadow WHERE status IN " + LIVE_STATES
                + " OR status IN " + OBSERVE_STATES + " OR status IN " + PAIR_STATES;
        try (Cursor result = db.rawQuery(sql, null, cancel)) {
            result.moveToFirst();
            return result.getInt(0);
        }
    }

    /** R29 r29_policy_defaults.freeze_margin_ms: a FUTURE freeze must be committed at least 5 s before the draw. */
    public static final long FREEZE_MARGIN_MS = 5000;

    static void addOriginalR24(ResearchWriteQueueR27.Batch b,Shadow s,long target,String targetIssue,long deadline,
            boolean ok,double[] p,int n1,int n2,int n3,int act,String status,ForecastWindowR24.Capture windows){
        addOriginalR24(b,s,target,targetIssue,deadline,ok,p,n1,n2,n3,act,status,windows,null,null,-1,-1);
    }
    static void addOriginalR24(ResearchWriteQueueR27.Batch b,Shadow s,long target,String targetIssue,long deadline,
            boolean ok,double[] p,int n1,int n2,int n3,int act,String status,ForecastWindowR24.Capture windows,
            BoardFieldR24.Frame board,String source,long revision,long schema){
        boolean dynamic=BoardProgramR24.root(s.spec);
        if((board!=null)!=(ok&&dynamic)||dynamic&&(!BoardProgramR24.contract(s.spec)||s.tau!=1||windows!=null)||
                !dynamic&&s.spec.position==0||!ok&&act!=0)throw new IllegalArgumentException("FREEZE_FIELD_DOMAIN");
        int site=board==null?s.spec.position:board.selected;
        byte[] original=ok?ProbabilityOriginalR24.encode(p):new byte[ProbabilityOriginalR24.BYTES];
        b.add("INSERT OR IGNORE INTO r27_live_frozen(policy_hash,target_ordinal,target_issue,position,probabilities,n1,n2,n3,act,status,frozen_at,deadline_at) VALUES(?,?,?,?,?,?,?,?,?,?,CAST(strftime('%s','now') AS INTEGER)*1000+CAST(substr(strftime('%f','now'),4,3) AS INTEGER),?)",
                s.id, target, targetIssue, site,
                original,n1,n2,n3,act,status,deadline);
        if(board!=null)BoardOriginalR24.append(b,board,s.id,s.spec.policyHash(),target,targetIssue,site,
                original,n1,n2,n3,act,deadline,source,revision,schema);
        if(ok&&windows!=null)ForecastWindowR24.append(b,windows,s.id,s.spec.policyHash(),target,
                targetIssue,site,original,n1,n2,n3,act,deadline);
    }
    static final class Shadow { String id, status,semanticAbi; PolicySpecR27 spec; double tau; }
    static List<Shadow> shadows(SQLiteDatabase db, String statuses) {
        List<Shadow> out = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT policy_hash,spec_json,temperature,status,semantic_abi FROM r27_live_shadow WHERE status IN " + statuses + " ORDER BY global_index", null)) {
            while (c.moveToNext()) { Shadow s = new Shadow(); s.id = c.getString(0); s.spec = PolicySpecR27.parse(c.getString(1)); s.tau = c.getDouble(2); s.status = c.getString(3);s.semanticAbi=c.getString(4);out.add(s); }
        }
        return out;
    }

    // ---------------------------------------------------------------- settle
    /** R29-010: records outcomes only. Settleable rows (a clean draw exists) are paged separately from rows still
     * waiting for their draw, so an early missing draw never fills the LIMIT; a missing draw is PENDING_DRAW
     * (r29_pending_draw, retried every pass) and the row stays settleable when the backfill brings it. Rows the R27
     * loop had written as hit=-2 are settled again from their original freeze. The e-process is fed exclusively by
     * QualificationInboxR29 in contiguous order (docs/12 §3). */
    static final String SETTLEMENT_COLUMNS_R31="f.policy_hash,f.target_ordinal,f.target_issue,f.position,f.n1,f.n2,f.n3,f.act,f.status,"
            +"(SELECT CASE f.position WHEN 1 THEN d.n1 WHEN 2 THEN d.n2 WHEN 3 THEN d.n3 WHEN 4 THEN d.n4 WHEN 5 THEN d.n5 WHEN 6 THEN d.n6 WHEN 7 THEN d.n7 WHEN 8 THEN d.n8 WHEN 9 THEN d.n9 WHEN 10 THEN d.n10 END FROM draws d WHERE d.issue=f.target_issue AND d.dirty=0 LIMIT 1) AS actual,f.hit";
    static final String SETTLEABLE="SELECT * FROM (SELECT "+SETTLEMENT_COLUMNS_R31
            +" FROM r27_live_frozen f WHERE f.hit IN(-1,-2) AND f.target_ordinal<=?) WHERE actual IS NOT NULL ORDER BY target_ordinal,policy_hash LIMIT 640";
    static final int SETTLE_CHUNK_R30 = 12;

    static long settle(RuntimeR27 rt, ResearchPoolR27.Worker w, long latestOrd) throws Exception {
        QualificationInboxR29.Commit commit=(operation,batch)->{RuntimeR27.submit(w,operation,batch,false,QualificationInboxR29.preparedInputR31(batch));return true;};
        QualificationInboxR29.reconcilePendingDrawsR31(w.ro,commit,latestOrd);
        long settled=0;long[] planned=new long[1];
        for(ResearchWriteQueueR27.Batch chunk:settleOutcomeChunksR31(w.ro,latestOrd,planned,SETTLE_CHUNK_R30)) {
            CooperativeContinuationR26.poll();
            try {commit.commit("LIVE_SETTLE",chunk);}
            catch(IllegalStateException changed){if(!QualificationInboxR29.precondition(changed))throw changed;break;}
            for(ResearchWriteQueueR27.Op op:chunk.ops)if(op.sql.startsWith("UPDATE r27_live_frozen"))settled++;
        }return settled;
    }

    /** Legacy test adapter only: preserve every prepared guard when combining pages.
     * Production submits the bounded pages separately through settle(). */
    static ResearchWriteQueueR27.Batch settleBatch(SQLiteDatabase ro, long latestOrd, long[] settled) {
        ResearchWriteQueueR27.Batch all = new ResearchWriteQueueR27.Batch();
        for(ResearchWriteQueueR27.Batch chunk:settleChunks(ro,latestOrd,settled,Integer.MAX_VALUE)) {
            if(chunk.before!=null)all.guardBefore(chunk.before);
            all.ops.addAll(chunk.ops);
        }
        return all;
    }

    static List<ResearchWriteQueueR27.Batch> settleChunks(SQLiteDatabase ro, long latestOrd, long[] settled, int perChunk) {
        List<ResearchWriteQueueR27.Batch> out=new ArrayList<>(QualificationInboxR29.pendingDrawChunksR31(ro,latestOrd));
        out.addAll(settleOutcomeChunksR31(ro,latestOrd,settled,perChunk));return out;
    }
    static List<ResearchWriteQueueR27.Batch> settleOutcomeChunksR31(SQLiteDatabase ro,long latestOrd,long[] settled,int perChunk) {
        QualificationInboxR29.requireSchemaR31(ro);
        if(perChunk<1)throw new IllegalArgumentException("R31_SETTLEMENT_CHUNK_REQUIRED");
        perChunk=Math.min(perChunk,SETTLE_CHUNK_R30);
        List<Object[]> rows = new ArrayList<>();
        LiveInputR24 scope=new LiveInputR24(ro);
        try (Cursor c = ro.rawQuery(scope.settleQuery(SETTLEABLE), new String[] {String.valueOf(latestOrd)})) {
            while (c.moveToNext()) rows.add(new Object[] {c.getString(0), c.getLong(1), c.getString(2), c.getInt(3), c.getInt(4), c.getInt(5), c.getInt(6), c.getInt(7), c.getString(8), c.getInt(9),c.getInt(10),null,null,null});
        }
        long now=System.currentTimeMillis();
        scope.matches(ro,rows,false,now);
        List<ResearchWriteQueueR27.Batch> out = new ArrayList<>();
        ResearchWriteQueueR27.Batch b =new ResearchWriteQueueR27.Batch();
        java.util.TreeSet<Long> ords = new java.util.TreeSet<>();
        List<Object[]> inputs=new ArrayList<>();
        int inChunk = 0;
        boolean timed=!rows.isEmpty()&&RankedResultR24.hasTimes(ro);
        boolean pit=timed&&RankedResultR24.has(ro,"r30_pit_violation");
        boolean journal=timed&&RankedResultR24.has(ro,"r31_source_event");
        for (Object[] r : rows) {
            CooperativeContinuationR26.poll();
            String id = (String) r[0]; long ord = (Long) r[1]; int actual = (Integer) r[9];
            if (actual < 1||scope.retained&&r[11]==null) continue; // malformed draw value: never invent an outcome
            boolean frozen = "FROZEN".equals(r[8]);
            boolean hit = frozen && (actual == (Integer) r[4] || actual == (Integer) r[5] || actual == (Integer) r[6]);
            FreezeReturnR24.Verdict proof=(FreezeReturnR24.Verdict)r[12];
            if(proof!=null)proof.append(b,(FreezeReturnR24.Fact)r[13]);
            if(proof==null||"VALID".equals(proof.reason)){
                if(proof!=null&&proof.hit!=(hit?1:0))throw new IllegalStateException("R24_LIVE_LABEL_MISMATCH");
                b.add("UPDATE r27_live_frozen SET hit=?,settled_at=? WHERE policy_hash=? AND target_ordinal=? AND hit=? AND target_issue=? AND position=? AND n1=? AND n2=? AND n3=? AND act=? AND status=?",hit?1:0,now,id,ord,r[10],r[2],r[3],r[4],r[5],r[6],r[7],r[8]);
                if(timed&&frozen)RankedResultR24.append(ro,b,id,ord,hit?1:0,now,pit,journal,scope);
                settled[0]++;
            }
            ords.add(ord);
            inputs.add(r.clone());
            // Reserve 32 protocol statements, one guard, and at most three
            // statements for another target (outcome, receipt, opportunity).
            if(++inChunk>=perChunk||b.ops.size()+ords.size()>=26){closeSettleChunk(b,ords,inputs,scope);out.add(b);b=new ResearchWriteQueueR27.Batch();ords=new java.util.TreeSet<>();inputs=new ArrayList<>();inChunk=0;}
        }
        if(inChunk>0){closeSettleChunk(b,ords,inputs,scope);out.add(b);}
        return out;
    }

    private static void closeSettleChunk(ResearchWriteQueueR27.Batch b,java.util.Set<Long> ords,List<Object[]> inputs,LiveInputR24 scope) {
        final List<Object[]> expected=java.util.Collections.unmodifiableList(new ArrayList<>(inputs));
        StringBuilder where=new StringBuilder();List<String> arguments=new ArrayList<>();
        for(Object[] row:expected){if(where.length()>0)where.append(" OR ");where.append("(f.policy_hash=? AND f.target_ordinal=?)");arguments.add((String)row[0]);arguments.add(String.valueOf(row[1]));}
        final String sourceSql="SELECT "+SETTLEMENT_COLUMNS_R31+" FROM r27_live_frozen f WHERE "+where+" ORDER BY f.target_ordinal,f.policy_hash";
        final String[] sourceArgs=arguments.toArray(new String[0]);
        b.guardBefore(db->{int index=0;try(Cursor c=db.rawQuery(scope.query(sourceSql),sourceArgs)){
            while(c.moveToNext()) {
                if(index>=expected.size())return -1;Object[] row=expected.get(index++);
                if(!row[0].equals(c.getString(0))||((Long)row[1]).longValue()!=c.getLong(1)||!row[2].equals(c.getString(2))||!row[8].equals(c.getString(8)))return -1;
                for(int column:new int[]{3,4,5,6,7,9,10})if(c.isNull(column)||((Integer)row[column]).intValue()!=c.getInt(column))return -1;
            }
        }return index==expected.size()&&scope.matches(db,expected,true,0)?0:-1;});
        for(Long o:ords)OpportunityR24.project(b,o);
        QualificationInboxR29.requireBudgetR31(b,scope.retained?3:1,QualificationInboxR29.bindBytesR31((Object[])sourceArgs)+expected.size()*150L);
    }

    /** R29-035: contiguous qualification consumption after settlement (single owner of e-process updates). */
    static long qualify(RuntimeR27 rt, final ResearchPoolR27.Worker w, long latestOrd) throws Exception {
        QualificationInboxR29.Pass p=QualificationInboxR29.consume(w.ro,(op,batch)->{RuntimeR27.submit(w,op,batch,false,QualificationInboxR29.preparedInputR31(batch));return true;},LIVE_STATES,latestOrd);
        long pages=PairedSupportR27.advance(w.ro,(op,b)->{
            RuntimeR27.submit(w,op,b,false,QualificationInboxR29.preparedInputR31(b));return true;
        },latestOrd);
        return p.consumed+p.rebuilt+pages;
    }

    // ---------------------------------------------------------------- R30-B03-01 PIT violations
    static final String PIT_DDL_R30 = "CREATE TABLE IF NOT EXISTS r30_pit_violation(policy_hash TEXT,target_ordinal INTEGER,code TEXT,source TEXT,recorded_at INTEGER,PRIMARY KEY(policy_hash,target_ordinal,code))";
    private static void requirePitSchemaR31(SQLiteDatabase db) {
        try(Cursor columns=db.rawQuery("SELECT policy_hash,target_ordinal,code,source,recorded_at FROM r30_pit_violation LIMIT 0",null)) {
            if(columns.getColumnCount()!=5)throw new IllegalStateException("SCHEMA_PENDING:R30_PIT_COLUMNS");
        } catch(RuntimeException missing) {
            throw new IllegalStateException("DEPENDENCY(SCHEMA_PENDING:R30_PIT)",missing);
        }
    }
    static void pitViolationsR30(ResearchWriteQueueR27.Batch b, String policy, long target, List<String> codes, String source) {
        b.guardBefore(db->{requirePitSchemaR31(db);return 0;});
        for (String code : codes) b.add("INSERT OR IGNORE INTO r30_pit_violation(policy_hash,target_ordinal,code,source,recorded_at) VALUES(?,?,?,?,?)", policy, target, code, source, System.currentTimeMillis());
    }
    /** Replay samples rejected by the guard are recorded with the next research freeze batch (bounded per batch). */
    static void drainReplayPitViolationsR30(ResearchWriteQueueR27.Batch b) {
        Object[] v; int n = 0; boolean guarded = false;
        while (n++ < 256 && (v = ReplayEvaluatorR27.PIT_VIOLATIONS_R30.poll()) != null) {
            if (!guarded) { b.guardBefore(db->{requirePitSchemaR31(db);return 0;}); guarded = true; }
            b.add("INSERT OR IGNORE INTO r30_pit_violation(policy_hash,target_ordinal,code,source,recorded_at) VALUES(?,?,?,?,?)", v[0], v[1], v[2], v[3], System.currentTimeMillis());
        }
    }

    // ---------------------------------------------------------------- freeze
    static long freeze(RuntimeR27 rt, ResearchPoolR27.Worker w, String latestIssue, long latestOrd, long deadline) throws Exception {
        return freeze(rt, w, latestIssue, latestOrd, deadline, LIVE_STATES, true);
    }
    static long freeze(RuntimeR27 rt, ResearchPoolR27.Worker w, String latestIssue, long latestOrd, long deadline, String statuses, boolean opportunity) throws Exception {
        long target = latestOrd + 1; String targetIssue = TargetIssueResolver.fromSequenceOrdinalSU1(target);
        List<Shadow> all = shadows(w.ro, statuses), todo = new ArrayList<>();
        final boolean lineage=LineageObserverR24.STATES.equals(statuses);
        final boolean pair=PAIR_STATES.equals(statuses)||lineage;
        if(pair&&(opportunity||!lineage&&all.size()!=2))return 0;
        for(Shadow shadow:all){
            if(opportunity)try(Cursor window=w.ro.rawQuery("SELECT first_ordinal FROM r29_qual_calendar WHERE experiment_id=?",new String[]{shadow.id})){
                if(!window.moveToFirst()||target<window.getLong(0))continue;
            }
            try(Cursor existing=w.ro.rawQuery("SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",
                    new String[]{shadow.id,Long.toString(target)})){
                if(!existing.moveToFirst())todo.add(shadow);
            }
        }
        if (todo.isEmpty()) return 0;
        if(!opportunity&&OBSERVE_STATES.equals(statuses)&&todo.size()>1&&
                System.currentTimeMillis()<deadline-FREEZE_MARGIN_MS){
            var pages=new ObserverPagesR24(todo,target);
            try{
                RuntimeR27.submit(w,ObserverPagesR24.RESERVE,
                        pages.roster(latestIssue,deadline,System.currentTimeMillis()),true);
            }catch(IllegalStateException changed){
                if(!ObserverPagesR24.rolledBackRoster(changed))throw changed;
                if(System.currentTimeMillis()<deadline-FREEZE_MARGIN_MS||
                        !sameDrawHead(w.ro,latestIssue,deadline)||!pages.samePending(w.ro))return 0;
                // The clock expired before the first schedule write.
                // Use the normal explicit missed-deadline path below.
                return freezePage(rt,w,latestIssue,latestOrd,deadline,false,false,false,todo,null);
            }
            long written=0;
            for(int at=0;at<pages.order.size();){
                CooperativeContinuationR26.poll();
                if(w.cancelled())throw new InterruptedException("R27_CANCELLED");
                var page=pages.page(at,System.currentTimeMillis(),deadline);
                written+=freezePage(rt,w,latestIssue,latestOrd,deadline,false,false,false,page,pages);
                at+=page.size();
            }
            return written;
        }
        return freezePage(rt,w,latestIssue,latestOrd,deadline,opportunity,pair,lineage,todo,null);
    }

    private static long freezePage(RuntimeR27 rt,ResearchPoolR27.Worker w,String latestIssue,long latestOrd,
                                   long deadline,boolean opportunity,boolean pair,boolean lineage,
                                   List<Shadow> todo,ObserverPagesR24 pages)throws Exception{
        long target=latestOrd+1;String targetIssue=TargetIssueResolver.fromSequenceOrdinalSU1(target);
        final String pairHash=pair&&!lineage?ImprovementStoreR31.pairSnapshot(w.ro,todo,target):null;
        final var group=lineage?LineageObserverR24.snapshot(w.ro,todo,target):null;
        if(lineage?group==null:pair&&pairHash==null)return 0;
        final Map<String,Long> pairCost=pair?new LinkedHashMap<>():null;
        long now = System.currentTimeMillis();
        ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch(); int frozen = 0, acted = 0;
        if (now < deadline - FREEZE_MARGIN_MS) {
            final long sourceRevision=SchemaR27.liveSourceRevision(w.ro);
            final long sourceSchema=SchemaR27.liveSourceSchemaVersion(w.ro);
            if (sourceRevision<0 || sourceSchema<0 || !SchemaR27.liveSourceTriggersValid(w.ro)) {
                recordSourceWait(w,todo,target,"SOURCE_REVISION_UNAVAILABLE"); return 0;
            }
            final MainlineChoiceStoreR31.Choice typedChoice=opportunity&&!pair&&MainlineChoiceStoreR31.ready(w.ro)?MainlineChoiceStoreR31.current(w.ro):null;
            final boolean[] typedWasAbsent={false};
            FeatureCacheR27 cache;
            if(pages!=null&&pages.frame!=null){
                if(!pages.sameFrame(rt.liveCache,sourceRevision,sourceSchema)){
                    recordSourceWait(w,todo,target,"SOURCE_CHANGED_BETWEEN_OBSERVER_PAGES");return 0;
                }
                cache=pages.frame;
            }else{
                cache=rt.liveCacheWithPlaceholder(w,latestOrd,sourceRevision,sourceSchema);
                if(pages!=null){pages.frame=cache;pages.revision=sourceRevision;pages.schema=sourceSchema;}
            }
            if (cache == null) { recordSourceWait(w,todo,target,"SOURCE_HEAD_CHANGED_OR_INVALID"); return 0; }
            if (sourceRevision!=SchemaR27.liveSourceRevision(w.ro) || sourceSchema!=SchemaR27.liveSourceSchemaVersion(w.ro)) {
                recordSourceWait(w,todo,target,"SOURCE_CHANGED_DURING_PREPARATION"); return 0;
            }
            ModelSurfaceStoreR30.Prepared historical=null;
            Map<String,ModelSurfaceStoreR30.Prepared> modelCache=new LinkedHashMap<>();
            if(pair)for(Shadow s:todo)if(s.spec.ast.modelPositions!=0){
                historical=ModelSurfaceStoreR30.archived(w.ro,cache.data);break;
            }
            for (Shadow s : todo) {
                long startCpu=pair?android.os.Debug.threadCpuTimeNanos():-1;
                ModelSurfaceStoreR30.Prepared modelPrepared=null;
                if(s.spec.ast.modelPositions!=0){
                    if(historical==null)historical=ModelSurfaceStoreR30.archived(w.ro,cache.data);
                    RuntimeR27.AtomPublicationR30 atom=rt.atomPublicationR30;
                    boolean controlled="CONTROL_I00".equals(s.status)||"CONTROL_NULL".equals(s.status);
                    boolean fixed=pair||opportunity&&(!controlled||ControlRegistryR24.registered(w.ro,s.id));
                    ModelSurfaceProviderR30.FrozenModelRef ref;
                    try{ref=fixed?FutureModelRegistrationR34.read(w.ro,s.id):atom==null?null:atom.model;}
                    catch(ModelSurfaceProviderR30.Blocked invalid){
                        if(!pair)throw invalid;
                        recordSourceWait(w,todo,target,"PAIRED_PUBLICATION_CORRUPT");return 0;
                    }
                    if(pair&&ref==null){
                        recordSourceWait(w,todo,target,"PAIRED_PUBLICATION_MISSING");return 0;
                    }
                    String key=(fixed?"FIXED|":"OBSERVE|")+(ref==null?"MISSING":ref.modelHash);
                    modelPrepared=pair?null:modelCache.get(key);
                    if(modelPrepared==null){
                        modelPrepared=ModelSurfaceStoreR30.prepareLive(historical,cache,deadline,ref,fixed);
                        if(!pair)modelCache.put(key,modelPrepared);
                    }else modelPrepared.bind(cache);
                }
                // Paired CPU comparisons must include both full costs.
                var windows=ForecastWindowR24.tracked(s.spec.ast)?new ForecastWindowR24.Capture():null;
                var board=BoardProgramR24.root(s.spec)?new BoardFieldR24.Frame[1]:null;
                double[] out = ReplayEvaluatorR27.predictNext(s.spec,cache,s.tau,pair?null:rt.warmMatrices,windows,board);
                if(opportunity&&!pair&&OpportunityR24.LIVE.equals(OpportunityR24.role(s.status)))
                    rt.warmMatrices.serving(s.spec);
                if(pair)pairCost.put(s.id,measuredPairCpu(startCpu,android.os.Debug.threadCpuTimeNanos()));
                boolean ok = Double.isFinite(out[0]);
                if(ok&&board!=null&&BoardNeuralR24.member(s.spec.ast)&&
                        (board[0]==null||!BoardPublicationR24.aligned(cache,modelPrepared,target,
                                board[0].index,board[0].modelVersion))){
                    recordSourceWait(w,todo,target,"TEN_POSITIONS_REQUIRE_ONE_PUBLICATION");return 0;
                }
                double[] p = new double[10]; if (ok) System.arraycopy(out, 0, p, 0, 10);
                int n1 = ok ? (int) out[10] + 1 : 0, n2 = ok ? (int) out[11] + 1 : 0, n3 = ok ? (int) out[12] + 1 : 0, act = ok && out[13] == 1 ? 1 : 0;
                if (ok) { // R30-B03-01: a freeze that fails the PIT guard is not written; the violation is.
                    PitGuardR30.Freeze f = new PitGuardR30.Freeze();
                    long prepared = System.currentTimeMillis();
                    f.targetOrdinal = target; f.trainedThroughOrdinal = latestOrd; f.featureThroughOrdinal = latestOrd; f.position = board==null?s.spec.position:(int)out[14];
                    f.k3 = new int[] {n1, n2, n3}; f.probabilities = p; f.modelAvailableAt = now; f.featureAvailableAt = now;
                    f.preparedAt = prepared; f.frozenAt = prepared; f.deadlineAt = deadline;
                    List<String> violations = PitGuardR30.check(f);
                    if (!violations.isEmpty()) { pitViolationsR30(b, s.id, target, violations, "LIVE");ModelSurfaceStoreR30.calls(b,s.id,s.spec,target,cache,modelPrepared,false,"POLICY_PIT:"+String.join(",",violations));continue; }
                }
                String status=ok?"FROZEN":"SKIPPED_GAP";
                if(!ok&&SetIntersectionPolicyR30.exact(s.spec)){
                    Object support=SetIntersectionPolicyR30.support(s.spec,cache,cache.data.size()-1).get("status");
                    if("ABSTAIN_INTERSECTION_LT3".equals(support)||"ABSTAIN_CONDITION".equals(support))status="ABSTAIN_SET_SUPPORT";
                }
                addOriginalR24(b,s,target,targetIssue,deadline,ok,p,n1,n2,n3,act,status,windows,
                        board==null?null:board[0],cache.data.datasetHash,sourceRevision,sourceSchema);
                ModelSurfaceStoreR30.calls(b,s.id,s.spec,target,cache,modelPrepared,ok,"POLICY_PREDICTION_UNAVAILABLE");
                if (ok||"ABSTAIN_SET_SUPPORT".equals(status)) frozen++;
                acted += act;
            }
            // R30-B02-04: predictions above are computed on this worker thread; the batch carries only INSERTs and the
            // deadline checks, so the writer transaction stays a short freeze write.
            if(!pair)drainReplayPitViolationsR30(b);
            if(pair&&frozen!=(lineage?group.e.arms:2)){
                recordSourceWait(w,todo,target,lineage?"LINEAGE_REQUIRES_ALL_FROZEN_ARMS":"PAIR_REQUIRES_TWO_VALID_FROZEN_ARMS");
                return 0;
            }
            final long dl = deadline;
            b.guardBefore(db -> {
                if (sourceRevision!=SchemaR27.liveSourceRevision(db) || sourceSchema!=SchemaR27.liveSourceSchemaVersion(db)
                        || !sameDrawHead(db, latestIssue, dl)) throw new IllegalStateException("R30_FREEZE_SOURCE_CHANGED");
                if(pages!=null)ObserverPagesR24.requireCurrent(db,todo,target);
                return System.currentTimeMillis() < dl - FREEZE_MARGIN_MS ? 0 : -1;
            });
            // Preserve the queued publication guards. Assigning after directly
            // here would discard the checks for ignored or conflicting inserts.
            b.guardAfter(b.before);
            if(typedChoice!=null&&!typedChoice.fallback())b.guardBefore(db->{
                try(Cursor current=db.rawQuery("SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",new String[]{typedChoice.policyHash,String.valueOf(target)})){typedWasAbsent[0]=!current.moveToFirst();}return 0;
            });
            if(typedChoice!=null&&!typedChoice.fallback())b.guardAfter(db->{
                // Only this transaction's fresh original freeze may gain a typed
                // proof. A legacy/shadow row is never retroactively certified.
                if(typedWasAbsent[0])MainlineFreezeProofR31.publishWithinFreeze(db,target,typedChoice.choiceId,sourceRevision,sourceSchema);return 0;
            });
            OpportunityR24.register(b,todo,target,targetIssue,System.currentTimeMillis());
            if(pair){
                // Install cost callbacks after the surface checks. Replay the source/deadline
                // guard after the cost writes as well. Never re-run the absent-original guard there.
                final com.ethk3.novaonepro.DatabaseCoordinator.WriteCallable<Integer> sourceGuard=b.before;
                if(lineage)LineageObserverR24.guard(group,todo,target,pairCost,b);
                else for(Shadow s:todo){
                    ImprovementStoreR31.guardArm(b,s,pairHash,target);
                    ImprovementStoreR31.appendFreezeCost(w.ro,b,s.id,target,pairCost.get(s.id));
                }
                b.guardAfter(sourceGuard);
            }
            FreezeReturnR24.Attempt attempt=FreezeReturnR24.attach(b,todo,target);
            try {
                RuntimeR27.submit(w,lineage?"OBSERVE_LINEAGE_FREEZE":pair?"OBSERVE_PAIR_FREEZE":opportunity ? "LIVE_FREEZE" : "OBSERVE_FREEZE",b,!pair);
            }
            catch (IllegalStateException late) {
                if (causedBy(late, "R30_FREEZE_SOURCE_CHANGED")) {
                    recordSourceWait(w,todo,target,"SOURCE_CHANGED_BEFORE_COMMIT"); return 0;
                }
                if (!causedBy(late, "R27_WRITE_PRECONDITION")) throw late;
                attempt=null; // rolled back. There is no successful return to acknowledge.
            }
            if(attempt!=null){
                // Capture the edge immediately. The acknowledgement itself may be
                // delayed. A crash here leaves an unproven original, never a retry stamp.
                FreezeReturnR24.Edge edge=FreezeReturnR24.Edge.now();
                for(ResearchWriteQueueR27.Batch ack:attempt.returned(edge))
                    RuntimeR27.submit(w,"LIVE_FREEZE_RETURN",ack,!pair,QualificationInboxR29.preparedInputR31(ack));
                return todo.size();
            }
            b = new ResearchWriteQueueR27.Batch();
        }
        if(pair)return 0; // No backfill. A missing pair is an unknown calendar row.
        // Deadline missed: recorded, counted in the opportunity denominator, never back-filled.
        for (Shadow s : todo) b.add("INSERT OR IGNORE INTO r27_live_frozen(policy_hash,target_ordinal,target_issue,position,probabilities,n1,n2,n3,act,status,frozen_at,deadline_at) VALUES(?,?,?,?,?,0,0,0,0,'DEADLINE_MISSED',?,?)",
                s.id, target, targetIssue, s.spec.position, StoreR27.pack(new double[10]), System.currentTimeMillis(), deadline);
        OpportunityR24.register(b,todo,target,targetIssue,System.currentTimeMillis());
        RuntimeR27.submit(w,"LIVE_DEADLINE_MISSED",b,true);
        return todo.size();
    }

    /** A rejected attempt remains a retryable, explicit gap; it never creates a post-result forecast. */
    private static void recordSourceWait(ResearchPoolR27.Worker w,List<Shadow> pending,long target,String reason) throws Exception {
        ResearchWriteQueueR27.Batch wait=new ResearchWriteQueueR27.Batch();
        wait.guardBefore(db->{requirePitSchemaR31(db);return 0;});
        long now=System.currentTimeMillis();
        for (Shadow s:pending) {wait.add("INSERT OR IGNORE INTO r30_pit_violation(policy_hash,target_ordinal,code,source,recorded_at) VALUES(?,?,?,?,?)",s.id,target,reason,"LIVE_WAIT",now);ModelSurfaceStoreR30.calls(wait,s.id,s.spec,target,null,null,false,reason);}
        OpportunityR24.register(wait,pending,target,TargetIssueResolver.fromSequenceOrdinalSU1(target),now);
        RuntimeR27.submit(w,"LIVE_SOURCE_WAIT",wait);
    }

    /** The sole writer verifies the original draw and scheduled clock immediately before publication. */
    // Read only the canonical committed prefix, never the next draw or
    // imports. This optional comparison must leave time for the existing
    // freeze. It runs outside the writer, once for the entire field.
    static StateMatchR24 matchStructure(SQLiteDatabase ro,java.util.function.BooleanSupplier cancelled,
                                        long latest,long deadline,long revision,long schema){
        long asOf=System.currentTimeMillis(),start=System.nanoTime();
        java.util.function.BooleanSupplier stop=()->cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()
                ||System.currentTimeMillis()>=deadline-2*FREEZE_MARGIN_MS
                ||System.nanoTime()-start>=1_500_000_000L;
        if(revision<0||schema<0||stop.getAsBoolean()||!SchemaR27.liveSourceTriggersValid(ro)||
                !ResearchSourceJournalR31.readySchemaR31(ro)||revision!=SchemaR27.liveSourceRevision(ro)||
                schema!=SchemaR27.liveSourceSchemaVersion(ro)||
                !sameDrawHead(ro,TargetIssueResolver.fromSequenceOrdinalSU1(latest),deadline))return null;
        var permit=MemoryBudgetR31.processBudget().tryAcquire("settled-pattern-match",
                MemoryBudgetR31.Kind.FEATURE_CACHE,8L<<20,stop);
        if(!permit.acquired())return null;
        try{
            var data=StoreR27.loadDatasetThrough(ro,RuntimeR27.DATASET_ROWS,
                    TargetIssueResolver.fromSequenceOrdinalSU1(latest));
            if(stop.getAsBoolean()||revision!=SchemaR27.liveSourceRevision(ro)||
                    schema!=SchemaR27.liveSourceSchemaVersion(ro))return null;
            return StateMatchR24.create(data,latest,asOf,revision,stop);
        }finally{permit.lease.close();}
    }

    static boolean sameDrawHead(SQLiteDatabase db,String issue,long deadline) {
        try (Cursor c=db.rawQuery("SELECT issue,open_time FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null)) {
            if (!c.moveToFirst()) return false;
            long open=c.getLong(1);
            return issue.equals(c.getString(0)) && open>0 && open<=Long.MAX_VALUE-60_000L && open+60_000L==deadline;
        }
    }
    private static boolean causedBy(Throwable failure,String marker) {
        for (Throwable t=failure;t!=null;t=t.getCause()) {
            if (String.valueOf(t.getMessage()).contains(marker)) return true;
            if (t.getCause()==t) break;
        }
        return false;
    }

    // ---------------------------------------------------------------- certificates and mainline choice
    private static final String ELIGIBLE_STATES_R24="('ACTIVE','ACTIVE_REPAIR1')";
    static boolean emptyFieldR24(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM r27_live_shadow WHERE status IN "+ELIGIBLE_STATES_R24+" LIMIT 1",null)){
            return !c.moveToFirst();
        }
    }

    static String projectionR24(StablePoolR24.Decision decision,String nearest,long count,Long distinct,long at){
        Map<String,Object> saved=new LinkedHashMap<>();
        saved.put("qualified",count);saved.put("choice",decision.choice==null?MainlineChoiceStoreR31.FALLBACK:decision.choice);
        saved.put("nearest",nearest);saved.put("at",at);saved.put(StablePoolR24.KEY,decision.record);
        saved.put("distinctExecutablePolicyTexts",distinct);
        saved.put("qualifiedScope","COMMITTED_ACTIVE_V1_EXPERIMENTS_NOT_FAMILIES_OR_REAL");
        return JsonR27.write(saved);
    }

    // With zero certificate subjects, repeated worker polls used to rewrite the
    // same fallback until the next draw. Never apply this to an active field.
    // A cache projection can suppress redundant bookkeeping only when the typed
    // owner already holds the identical empty decision. It cannot issue a choice.
    static boolean emptyAlreadyReportedR24(SQLiteDatabase db,long target,long revision,String contract){
        if(target<=0||revision<0||!MainlineChoiceStoreR31.ready(db)||
                !"TYPED_READ".equals(MainlineChoiceStoreR31.authorityMode(db)))return false;
        var c=MainlineChoiceStoreR31.current(db);
        if(c==null||!"FALLBACK".equals(c.status)||!c.fallback()||!c.experimentId.isEmpty()||
                !c.certificateDigest.isEmpty()||!c.modelStateHash.isEmpty()||c.sourceRevision!=revision||
                c.effectiveFromOrdinal!=target||!contract.equals(c.gateContract)||
                !MainlineChoiceStoreR31.choiceId("","",target,c.selectionFence).equals(c.choiceId))return false;
        long at;String previous;
        try(Cursor q=db.rawQuery("SELECT updated_at,CASE WHEN length(payload_json)<=16384 THEN payload_json END "+
                "FROM r27_chart_cache WHERE panel_id='mainline' AND key='choice'",null)){
            if(!q.moveToFirst()||q.isNull(1))return false;
            at=q.getLong(0);previous=q.getString(1);
        }
        if(at<=0||!emptyFieldR24(db))return false;
        var empty=new StablePoolR24(target-1,null).decide(java.util.Collections.emptyList());
        return projectionR24(empty,"",0,0L,at).equals(previous);
    }

    static long certify(RuntimeR27 rt, ResearchPoolR27.Worker w,long latestOrd,long deadline) throws Exception {
        final long target=latestOrd+1;
        if(DecisionClockR24.locked(w.ro,target))return 0;
        boolean due=false;
        List<CertificateGateR27.Evidence> active = new ArrayList<>(); List<Object[]> nearest = new ArrayList<>();
        ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch(); long now = System.currentTimeMillis();final long sourceRevision=SchemaR27.liveSourceRevision(w.ro);
        RuntimeCoordinatorR26.Claim certifierR31=RuntimeCoordinatorR26.currentClaimR30();final long selectionFenceR31=certifierR31==null?0:certifierR31.fence;
        Map<String,String> executableByExperiment=new LinkedHashMap<>();
        final var pool=new StablePoolR24(latestOrd,null);
        final String gateContract=CertificateGateR27.GATE_VERSION+"|"+CertificateGateR27.contract().get("contractHash");
        List<Shadow> subjects=shadows(w.ro,ELIGIBLE_STATES_R24);
        if(subjects.isEmpty()){
            if(emptyAlreadyReportedR24(w.ro,target,sourceRevision,gateContract))return 0;
            b.guardBefore(db->emptyFieldR24(db)?0:-1);
        }
        for(Shadow s:subjects) {
            SequentialQualificationR27.State st = StoreR27.readEprocess(w.ro, s.id); if (st == null) continue;
            final Map<String,Object> qualificationBinding=MainlineFreezeProofR31.qualificationBinding(w.ro,s.id);
            final Map<String,Object> calibrationBinding=MainlineFreezeProofR31.calibrationBinding(w.ro,s.id);
            CertificateGateR27.Evidence e = new CertificateGateR27.Evidence(); e.policyHash = s.id; e.sequentialState = st.state; e.acts = st.acts; e.hits = st.hits; e.logE = st.logUp;
            e.abiEquivalent = s.semanticAbi!=null&&!s.semanticAbi.isEmpty()&&s.semanticAbi.equals(rt.semanticAbi(s.spec)); e.ece = "BOUND".equals(calibrationBinding.get("state"))?((Number)calibrationBinding.get("ece")).doubleValue():ece(w.ro,s.id); e.calibrationQuality = CertificateGateR27.calibrationQuality(e.ece);
            var support=PairedSupportR27.read(w.ro,s.id,latestOrd);
            if(support.scope!=null){
                var controls=support.scope.pair;
                e.abiEquivalent&=controls.random.abi.equals(rt.semanticAbi(controls.random.spec))
                        &&controls.shuffled.abi.equals(rt.semanticAbi(controls.shuffled.spec));
            }
            double[] blocks=support.blocks();
            e.worstBlock=blocks[0];e.maxLosingStreak=(int)blocks[1];
            e.pairedLcbVsI00=support.lcb(support.scope==null?null:support.scope.pair.random.id);
            e.pairedLcbVsNull=support.lcb(support.scope==null?null:support.scope.pair.shuffled.id);
            CertificateGateR27.Verdict v = CertificateGateR27.evaluate(e);
            GateV2R29.Evidence v2=QualityFoldR24.report(w.ro,s.id,latestOrd,support,st);
            due|=v2.registeredOrdinal>0&&v2.registeredOrdinal<=target;
            v2.pairedLcbVsI00=e.pairedLcbVsI00;v2.pairedLcbVsNull=e.pairedLcbVsNull;
            // R29-035: an isolated result conflict blocks the certificate until it is resolved (never overwritten).
            List<String> failing = new ArrayList<>(v.failing); boolean issued = v.active;
            Map<String,Object> future=CertificateGateR27.futureSummary(v2.opportunities,st.acts,st.hits);
            if(!Boolean.TRUE.equals(future.get("coveragePass"))){issued=false;failing.add("FUTURE_COVERAGE_BELOW_15_PERCENT");}
            if(!Boolean.TRUE.equals(future.get("expectedPayoffPositive"))){issued=false;failing.add("FUTURE_PAYOFF_NOT_POSITIVE");}
            String prefixProblem=CertificateGateR27.futurePrefixProblem(qualificationBinding,e,latestOrd,st.lastOrdinal,future);
            if(prefixProblem!=null){issued=false;failing.add(prefixProblem);}
            if(support.reason!=null){issued=false;failing.add("WAIT_PAIRED_ORIGINALS_"+support.reason);}
            RuntimeR27.AtomPublicationR30 modelPublication=rt.atomPublicationR30;
            final Map<String,Object> modelBinding=MainlineModelBindingR31.capture(w.ro,s.id,s.spec,s.tau,s.semanticAbi,modelPublication==null?null:modelPublication.model);
            if(!"BOUND".equals(modelBinding.get("state"))){issued=false;failing.add("MODEL_PUBLICATION_RECEIPT_REQUIRED");}
            if(!"BOUND".equals(calibrationBinding.get("state"))){issued=false;failing.add("CALIBRATION_BINDING_REQUIRED");}
            boolean sourceRevoked=CertificateRevocationR30.blockedPolicy(w.ro,"R27",s.id);
            if(sourceRevoked){issued=false;failing.add("SOURCE_REVISION_REQUIRES_NEW_FUTURE_BINDING");}
            boolean prefixBlocked=QualificationInboxR29.blockedForCertificate(w.ro,s.id);
            if(prefixBlocked){issued=false;failing.add("QUALIFICATION_GAP_OR_CONFLICT");}
            if(!"BOUND".equals(qualificationBinding.get("state"))){issued=false;failing.add("QUALIFICATION_ORIGINALS_BINDING_REQUIRED");}
            // Matching operator names alone do not establish a current build
            // replay. Never publish an ACTIVE row that the original reader
            // would have to reject for a missing or changed golden result.
            String semantics=rt.operatorAbiHash==null?null:SemanticReceiptR24.read(w.ro,s.id,rt.operatorAbiHash,now);
            if(semantics==null){issued=false;failing.add("WAIT_CURRENT_GOLDEN_FINGERPRINT");}
            var lineage=LineageDecisionR24.evaluate(w.ro,support.scope,latestOrd,now);
            var quality=QualityDecisionR24.review(s.id,support,calibrationBinding,lineage);
            if(!quality.veto.isEmpty()){issued=false;failing.addAll(quality.veto);}
            if(!FormulaMechanismR24.applicationInput(s.spec)){
                issued=false;failing.add(FormulaMechanismR24.DESCRIPTOR_ONLY);
            }
            Map<String, Object> g = new LinkedHashMap<>(v.gates); g.put("gateVersion",CertificateGateR27.GATE_VERSION);
            if(semantics!=null)g.put(SemanticReceiptR24.KEY,semantics);
            g.put(QualityDecisionR24.KEY,quality.document);
            if(support.record!=null)g.put(PairedSupportR27.KEY,support.record);
            if(lineage.binding!=null)g.put(LineageReviewR24.KEY,lineage.binding);
            Object clock=DecisionClockR24.record(v2.registeredOrdinal,latestOrd,st.lastOrdinal,st.n);
            g.put(DecisionClockR24.KEY,clock);
            if(!DecisionClockR24.exact(clock,target,qualificationBinding)){
                issued=false;failing.add("WAIT_PAID_DECISION_CLOCK");
            }
            String first=issued?DecisionClockR24.firstProblem(w.ro,s.id,target,deadline,now):null;
            if(first!=null){issued=false;failing.add(first);}
            g.put("failing",new ArrayList<Object>(failing));
            if(issued){
                b.guardBefore(db->DecisionClockR24.firstProblem(db,s.id,target,deadline,System.currentTimeMillis())==null?0:-1);
                b.guardBefore(db->SemanticReceiptR24.matches(db,s.id,semantics,now)?0:-1);
                executableByExperiment.put(s.id,s.spec.policyHash());
                b.guardBefore(db->QualityDecisionR24.current(db,s.id,g,calibrationBinding,v2.registeredOrdinal,
                        latestOrd,e,System.currentTimeMillis())?0:-1);
            }
            g.put("modelStateBindingR31",modelBinding);g.put("registeredFutureR34",future);
            g.put("gateEvidenceR31",MainlineFreezeProofR31.gateEvidence(e));g.put("calibrationBindingR31",calibrationBinding);
            g.put("qualificationBindingR31",qualificationBinding);
            g.put("assetQualityR341",AssetQualityVerdictR341.evaluate(v,v2,st,prefixBlocked,issued));
            g.put("authority",CertificateGateR27.GATE_VERSION);g.put("semanticAbi",s.semanticAbi);g.put("throughOrdinal",latestOrd);g.put("qualificationPrefix",st.lastOrdinal);g.put("canonicalPrefixInputHash",v2.inputHash);g.put("sourceRevision",sourceRevision);g.put("thresholdContractHash",CertificateGateR27.contract().get("contractHash"));
            String digest=StatsR27.sha256(JsonR27.write(g));g.put("inputHash",digest);g.put("evaluatedAt",now);
            final long expectedN=st.n,expectedLast=st.lastOrdinal;final String experiment=s.id;
            b.guardBefore(db->{try(Cursor current=db.rawQuery("SELECT n,last_ordinal FROM r27_eprocess WHERE policy_hash=?",new String[]{experiment})){return current.moveToFirst()&&current.getLong(0)==expectedN&&current.getLong(1)==expectedLast?0:-1;}});
            if("BOUND".equals(modelBinding.get("state")))b.guardBefore(db->MainlineModelBindingR31.stillCommitted(db,modelBinding)?0:-1);
            if("BOUND".equals(calibrationBinding.get("state")))b.guardBefore(db->MainlineFreezeProofR31.calibrationStillCommitted(db,calibrationBinding)?0:-1);
            if("BOUND".equals(qualificationBinding.get("state")))b.guardBefore(db->MainlineFreezeProofR31.qualificationStillCommitted(db,qualificationBinding)?0:-1);
            String status=sourceRevoked?"REVOKED":issued?"ACTIVE":"NOT_ISSUED";
            recordCertificateR24(b,s.id,status,JsonR27.write(g),digest,now,
                    MainlineFreezeProofR31.originalModel(modelBinding,(String)modelBinding.get("bindingSha256")));
            // R29-036: R29_GATE_V2 evaluated beside the unchanged R27 gate and recorded separately (report only).
            GateV2R29.record(b, v2, GateV2R29.evaluate(v2));
            if (issued){
                pool.remember(StablePoolR24.Entry.certified(e,support,latestOrd,digest,s.spec.policyHash()));
                active.add(e);
            } else nearest.add(new Object[] {s.id, failing.size(), failing, st.progress()});
        }
        final boolean decide=due;
        final long sourceSchema=active.size()>1?SchemaR27.liveSourceSchemaVersion(w.ro):-1;
        final var context=active.size()>1?matchStructure(w.ro,w::cancelled,latestOrd,deadline,sourceRevision,sourceSchema):null;
        if(context!=null)b.guardBefore(db->sourceSchema==SchemaR27.liveSourceSchemaVersion(db)&&
                ResearchSourceJournalR31.readySchemaR31(db)&&SchemaR27.liveSourceTriggersValid(db)&&context.revision==SchemaR27.liveSourceRevision(db)?0:-1);
        nearest.sort((x, y) -> (Integer) x[1] != (Integer) y[1] ? (Integer) x[1] - (Integer) y[1] : Double.compare((Double) y[3], (Double) x[3]));
        StringBuilder near = new StringBuilder();
        for (int i = 0; i < Math.min(3, nearest.size()); i++) near.append(i == 0 ? "" : "；").append(((String) nearest.get(i)[0]).substring(0, 10)).append(" 差：").append(nearest.get(i)[2]);
        final String nearestText=near.toString();
        // Source correction can commit after the read-side evaluation. Decide the cached count/choice from
        // certificates that actually survived this same write transaction with their exact reviewed proofs.
        b.after=db->{
            long committedAt=System.currentTimeMillis();List<CertificateGateR27.Evidence> committed=new ArrayList<>();
            boolean typed=MainlineChoiceStoreR31.ready(db);
            if(typed)MainlineChoiceStoreR31.reconcileRevocationR31(db,sourceRevision,committedAt);
            for(CertificateGateR27.Evidence e:active)try(Cursor c=db.rawQuery("SELECT evidence_digest FROM r27_certificate WHERE policy_hash=? AND status='ACTIVE' AND gate_version=? AND issued_at<=? AND expires_at>?",new String[]{e.policyHash,CertificateGateR27.GATE_VERSION,String.valueOf(committedAt),String.valueOf(committedAt)})){
                if(c.moveToFirst()&&pool.matches(e,c.getString(0))&&!CertificateRevocationR30.blockedPolicy(db,"R27",e.policyHash))committed.add(e);
            }
            String prior=committed.isEmpty()?null:StablePoolR24.previousSelection(db,latestOrd,sourceRevision,committedAt);
            var decision=pool.decide(committed,prior,committed.size()>1?context:null);
            String actual=decision.choice;
            java.util.Set<String> distinct=new java.util.HashSet<>();
            for(CertificateGateR27.Evidence e:committed)distinct.add(executableByExperiment.get(e.policyHash));
            String saved=projectionR24(decision,nearestText,committed.size(),
                    distinct.contains(null)?null:Long.valueOf(distinct.size()),committedAt);
            db.execSQL("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('mainline','choice',?,?)",
                    new Object[]{saved,committedAt});
            // R31-B10-C01: the same transaction is the only writer of the typed authority; a failure rolls both back.
            if(typed){
                String digest="",modelState="";
                if(actual!=null)try(Cursor c=db.rawQuery("SELECT evidence_digest,gates_json FROM r27_certificate WHERE policy_hash=?",new String[]{actual})){if(c.moveToFirst()){
                    digest=c.getString(0);Object raw=((Map<?,?>)JsonR27.parse(c.getString(1))).get("modelStateBindingR31");
                    if(!(raw instanceof Map)||!MainlineModelBindingR31.stillCommitted(db,(Map<String,Object>)raw))throw new IllegalStateException("R31_MAINLINE_MODEL_RECEIPT_CHANGED");
                    modelState=String.valueOf(((Map<?,?>)raw).get("bindingSha256"));
                }}
                var original=MainlineChoiceStoreR31.appendChoice(db,actual,actual,gateContract,digest,modelState,sourceRevision,latestOrd+1,selectionFenceR31,committedAt);
                // The existing certificate owner performs the migration only after
                // this same atomic dual write compares equal. Fallback stays legal.
                if(decide){
                    if(actual!=null&&(!actual.equals(original.policyHash)||!digest.equals(original.certificateDigest)
                            ||!modelState.equals(original.modelStateHash)||sourceRevision!=original.sourceRevision
                            ||DecisionClockR24.firstProblem(db,actual,target,deadline,System.currentTimeMillis())!=null))
                        throw new IllegalStateException("R27_WRITE_PRECONDITION");
                    DecisionClockR24.seal(db,target,original,committedAt,actual==null?"NO_CURRENT_CERTIFICATE":"SELECTED");
                }
                if(!"TYPED_READ".equals(MainlineChoiceStoreR31.authorityMode(db)))MainlineChoiceStoreR31.switchToTypedRead(db,committedAt);
            }
            return 0;
        };
        b.guardBefore(db->sourceRevision>=0&&sourceRevision==SchemaR27.liveSourceRevision(db)
                &&!DecisionClockR24.locked(db,target)&&sameDrawHead(db,TargetIssueResolver.fromSequenceOrdinalSU1(latestOrd),deadline)?0:-1);
        try{RuntimeR27.submit(w,"LIVE_CERTIFY",b);}catch(IllegalStateException changed){if(!QualificationInboxR29.precondition(changed))throw changed;}
        return 0; // bookkeeping only; progress is reported by settle/freeze
    }

    static String controlId(SQLiteDatabase db,String status){return ControlRegistryR24.single(db,status);}

    static double ece(SQLiteDatabase db, String id) { try (Cursor c = db.rawQuery("SELECT ece FROM r27_calibration WHERE policy_hash=? AND state='FITTED'", new String[] {id})) { return c.moveToFirst() && !c.isNull(0) ? c.getDouble(0) : Double.NaN; } }

    /** {worst 720-ordinal block hit rate (blocks with ≥ 20 acts), longest losing streak in the latest 720 ordinals}. */
    static double[] blocks(SQLiteDatabase db, String id) {
        String head=RuntimeR27.latestIssue(db);
        return head==null?new double[]{Double.NaN,-1}:PairedSupportR27.read(db,id,
                com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(head)).blocks();
    }

    /** Diagnostic reader of the same closed and bound comparison as V1. */
    static double paired(SQLiteDatabase db,String a,String b){
        String head=RuntimeR27.latestIssue(db);
        if(head==null||b==null)return Double.NaN;
        return PairedSupportR27.read(db,a,com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(head)).lcb(b);
    }

    // ---------------------------------------------------------------- semantic ABI for shadows (R27-011)
    static long semanticCheck(RuntimeR27 rt, ResearchPoolR27.Worker w) throws Exception {
        String build = BuildConfig.SOURCE_COMMIT_R26; long units = 0;
        for (Shadow s : shadows(w.ro, LIVE_STATES)) {
            boolean have; try (Cursor c = w.ro.rawQuery("SELECT 1 FROM r27_semantic_fingerprint WHERE policy_hash=? AND build=?", new String[] {s.id, build})) { have = c.moveToFirst(); }
            if (have) continue;
            SemanticAbiR27.Fingerprint now = SemanticAbiR27.fingerprint(s.spec, s.tau, rt.goldenCache);
            String priorDigest = null; byte[] priorRows = null; String priorBuild = null;
            try (Cursor c = w.ro.rawQuery("SELECT fingerprint,rows_blob,build FROM r27_semantic_fingerprint WHERE policy_hash=? ORDER BY computed_at DESC LIMIT 1", new String[] {s.id})) { if (c.moveToFirst()) { priorDigest = c.getString(0); priorRows = c.getBlob(1); priorBuild = c.getString(2); } }
            ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch(); long t = System.currentTimeMillis();
            b.add("INSERT OR IGNORE INTO r27_semantic_fingerprint(policy_hash,build,fingerprint,operator_abi,rows_blob,computed_at) VALUES(?,?,?,?,?,?)", s.id, build, now.digest, rt.operatorAbiHash == null ? "" : rt.operatorAbiHash, now.rowsBlob(), t);
            if (priorDigest != null) {
                SemanticAbiR27.Result r = SemanticAbiR27.compare(SemanticAbiR27.Fingerprint.fromBlob(priorDigest, priorRows, rt.golden.issues), now);
                b.add("INSERT OR IGNORE INTO r27_abi_continuity(policy_hash,old_build,new_build,result,first_diff_issue,first_diff_field,checked_at) VALUES(?,?,?,?,?,?,?)", s.id, priorBuild, build, r.result, r.firstDiffIssue, r.firstDiffField, t);
                if (SemanticAbiR27.CHANGED.equals(r.result)) {
                    // ABI_REBIRTH: old evidence frozen (status), child inherits spec/temperature, FUTURE restarts with a new index.
                    final String child = StatsR27.sha256(s.id + "|ABI_REBIRTH|" + build); final Shadow sh = s;
                    b.add("UPDATE r27_live_shadow SET status='ABI_CHANGED_EVIDENCE_FROZEN',reason=?,updated_at=? WHERE policy_hash=?", "first diff " + r.firstDiffIssue + " " + r.firstDiffField, t, s.id);
                    b.add("INSERT OR IGNORE INTO r27_lineage(child_hash,parent_hash,role,operator,generation,created_at,origin) VALUES(?,?,'ABI_REBIRTH','ABI_REBIRTH',-1,?,'R27_LIVE')", child, s.id, t);
                    b.guardBefore(db -> { StoreR27.insertShadow(db, sh.spec, sh.tau, "ABI_REBIRTH from " + sh.id, rt.semanticAbi(sh.spec), child, sh.spec.policyHash());
                        if (!RepairCompatibilityR30R1.active(sh.status)) db.execSQL("UPDATE r27_live_shadow SET status=? WHERE policy_hash=?", new Object[] {sh.status, child}); return 0; });
                }
            }
            RuntimeR27.submit(w, "SEMANTIC_ABI", b); units++;
        }
        return units;
    }

    // ---------------------------------------------------------------- calibration (R27-037/038)
    /** Keep all due rows in the exclusion ledger. Only the immutable live label
     * of this prediction can be a validation row, including after hot eviction. */
    static void futureCalibrationR24(SQLiteDatabase db,String policy,int position,List<CalibrationRowsR27.Row> rows){
        readValidationR24(db,policy,position,ClosedSegmentR24.read(db,policy),rows,false);
    }
    /** The chart may show paid and unpaid forecasts. A calibrator is published
     * only from the ordered intersection with the contiguous receipt prefix. */
    static String readValidationR24(SQLiteDatabase db,String policy,int position,ClosedSegmentR24 paid,
            List<CalibrationRowsR27.Row> rows,boolean publication){
        return readWindowR24(db,policy,position,paid,rows,publication,
                paid==null?0:Math.max(paid.first,paid.through-4999),paid==null?0:paid.through);
    }
    static String readWindowR24(SQLiteDatabase db,String policy,int position,ClosedSegmentR24 paid,
            List<CalibrationRowsR27.Row> rows,boolean publication,long from,long through){
        String sql=ClosedSegmentR24.ROWS+" WHERE f.policy_hash=?";
        String[] args={policy};
        long expected=0;
        if(publication){
            if(paid==null||paid.n<=0||!paid.contains(from)||!paid.contains(through)||
                    through<from||through-from>=5000)return null;
            expected=through-from+1;
            sql+=" AND f.target_ordinal BETWEEN ? AND ?";
            args=new String[]{policy,String.valueOf(from),String.valueOf(through)};
        }
        sql+=" ORDER BY f.target_ordinal DESC LIMIT 5000";
        StringBuilder refs=new StringBuilder("R24_PAID_VALIDATION_1");
        long count=0;
        LiveInputR24 scope=publication?new LiveInputR24(db):null;
        String registered=position==0?new BoardOriginalR24.Owners(db).base(policy):null;
        List<FreezeReturnR24.Fact> page=new ArrayList<>();
        try(Cursor c=db.rawQuery(sql,args)){
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();
                var fact=new FreezeReturnR24.Fact(c);
                var f=fact.f;
                boolean matched=LiveInputR24.exact(f.issue,f.ordinal)&&(position==0?
                        registered.length()==64&&BoardOriginalR24.checked(db,policy,f.ordinal,f.pos,registered):position==f.pos);
                boolean verified=matched&&paid!=null&&paid.matches(fact,c);
                if(publication&&(!verified||f.ordinal!=through-count))return null;
                boolean legal=verified&&f.frozen;
                double score=Double.NaN;
                if(legal){
                    double[] p=ProbabilityOriginalR24.decode(f.raw,null,PitGuardR30.PROB_SUM_TOLERANCE);
                    score=p[f.a-1]+p[f.b-1]+p[f.c-1];
                }
                if(publication){
                    page.add(fact);
                    if(page.size()==32&&!currentValidationR24(db,scope,page))return null;
                    refs.append('|').append(f.ordinal).append(':').append(fact.proof).append(':').append(fact.verdict.seal)
                            .append(':').append(c.getString(39)).append(':').append(c.getString(44)).append(':').append(c.getLong(45));
                }
                rows.add(new CalibrationRowsR27.Row(f.issue,"FUTURE",legal?fact.end.wall:0,
                        legal?fact.verdict.opened:0,score,legal?f.hit:-1,f.pos,legal,matched,f.ordinal,f.act==1));
                count++;
            }
        }
        if(!page.isEmpty()&&!currentValidationR24(db,scope,page))return null;
        return count==expected?StatsR27.sha256(refs.toString()):null;
    }
    private static boolean currentValidationR24(SQLiteDatabase db,LiveInputR24 scope,List<FreezeReturnR24.Fact> page){
        CooperativeContinuationR26.poll();
        List<String> issues=new ArrayList<>();
        for(var x:page)issues.add(x.f.issue);
        var rows=scope.page(db,issues);
        for(var x:page)if(!x.same(rows.get(x.f.issue)))return false;
        page.clear();
        return true;
    }
    static ResearchPoolR27.Outcome calibrate(RuntimeR27 rt, ResearchPoolR27.Worker w) throws Exception {
        if(rt.calibrationIndexR30==0){
            var issue=RuntimeR27.latestIssue(w.ro);
            long head=issue==null?-1:calibrationOrdinalR30(issue);
            rt.calibrationRunStampR24=CalibrationCarryR24.watermark(w.ro);
            if(rt.calibrationHeadR24==head&&rt.calibrationRunStampR24.equals(rt.calibrationStampR24)
                    &&System.currentTimeMillis()-rt.lastCalibrationR24<10*60_000L)
                return ResearchPoolR27.Outcome.idle("NO_NEW_EVENT",0,0);
            rt.calibrationRunHeadR24=head;
        }
        EvolutionLoopR27 evo = rt.evo; if (evo == null) return ResearchPoolR27.Outcome.idle("DEPENDENCY(r27-evolution)", 0, -1);
        EvalContextR27 ctx = evo.context(); ResearchWriteQueueR27.Batch b = new ResearchWriteQueueR27.Batch(); long n = 0;
        List<Shadow> calibrationPolicies=shadows(w.ro,"('ACTIVE','ACTIVE_REPAIR1')");
        int calibrationAt=Math.min(rt.calibrationIndexR30,Math.max(0,calibrationPolicies.size()-1));
        List<Shadow> calibrationSlice=calibrationPolicies.isEmpty()?java.util.Collections.emptyList():calibrationPolicies.subList(calibrationAt,calibrationAt+1);
        for (Shadow s : calibrationSlice) {
            // Refresh the small paid suffix first. Only this background
            // calibration owner can reconstruct a displaced historical base.
            var paid=ClosedSegmentR24.read(w.ro,s.id);
            if(paid!=null&&paid.n>0&&paid.through==rt.calibrationRunHeadR24&&
                    !CalibrationCarryR24.alreadyReviewed(w.ro,s.id)){
                if(!"PUBLISHED".equals(CalibrationVersionR24.append(w.ro,b,s,null))){
                    b=new ResearchWriteQueueR27.Batch();
                    CalibrationVersionR24.append(w.ro,b,s,ctx);
                }
                n++;
            }
        }
        if (n > 0) RuntimeR27.submit(w, "CALIBRATION", b);
        // One policy per slice. A failed write leaves the round cursor unchanged.
        if(calibrationPolicies.isEmpty()||calibrationAt+1>=calibrationPolicies.size()){rt.calibrationIndexR30=0;
            rt.calibrationHeadR24=rt.calibrationRunHeadR24;
            rt.calibrationStampR24=rt.calibrationRunStampR24;
            rt.lastCalibrationR24=System.currentTimeMillis();}
        else rt.calibrationIndexR30=calibrationAt+1;
        return n > 0 ? ResearchPoolR27.Outcome.progress(n,rt.lastCalibrationR24/1000):ResearchPoolR27.Outcome.idle("NO_NEW_EVENT:no new paid prefix",0,0);
    }
    static long calibrationOrdinalR30(String issue){try{return TargetIssueResolver.sequenceOrdinalSU1(issue);}catch(RuntimeException invalid){return Long.MIN_VALUE;}}
    static Object f(double d) { return Double.isFinite(d) ? (Object) d : null; }

    static void recordCertificateR24(ResearchWriteQueueR27.Batch b,String id,String status,String gateText,
                                     String digest,long now,String model){
        // An unchanged, unexpired certificate keeps its original issuance
        // and expiry. Repeated scheduling must neither extend authority nor
        // turn an earlier freeze into a post-certificate prediction.
        b.add("INSERT OR REPLACE INTO r27_certificate(policy_hash,status,gates_json,evidence_digest,issued_at,expires_at,gate_version) SELECT ?,?,?,?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM r27_certificate WHERE policy_hash=? AND status='ACTIVE' AND ?='ACTIVE' AND evidence_digest=? AND gate_version=? AND issued_at<=? AND expires_at>?)",id,status,gateText,digest,now,now+CertificateGateR27.VALID_MS,CertificateGateR27.GATE_VERSION,id,status,digest,CertificateGateR27.GATE_VERSION,now,now);
        if("ACTIVE".equals(status)) CertificateOriginR24.r27(b,id,digest,now,now+CertificateGateR27.VALID_MS,
                model,gateText,CertificateGateR27.GATE_VERSION);
    }
}
