package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;

/**
 * Event-instance telemetry on the existing writer. V1 methods retain the historical per-issue API.
 * V2 DRAW identities bind the original HTTP request and exact draw hash; PREDICTION identities bind
 * the original attempt plus its base issue/hash. LIVE, BACKFILL and REPLAY never share a duration.
 * R925 captures the actual response monotonic instant before waiting for its receipt write.
 * No wall-clock difference is used to reconstruct a monotonic instant. An unavailable kernel boot
 * identity falls back to a process-only scope, so cross-process continuity remains UNKNOWN.
 * Stage DML runs in its existing owner transaction. Successful root-COMMIT return observations are
 * queued after the sole writer releases and persisted by the original diagnostics task. A missing
 * or unflushed observation remains UNKNOWN after process death, never a fabricated zero or PASS.
 */
public final class IssueTimelineWriterR30 {
    private IssueTimelineWriterR30() {}
    private static final String BOOT_ID = realBootOrConservativeProcessScope();
    private static final ThreadLocal<IssueTimelineR30.EventRole> REQUEST_ROLE=new ThreadLocal<>();
    private static final java.util.concurrent.ConcurrentHashMap<String,Committed> COMMITTED=new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicInteger COMMITTED_SIZE=new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicBoolean FLUSHING_COMMITTED=new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicLong OMITTED_COMMITTED=new java.util.concurrent.atomic.AtomicLong();
    private static final java.util.concurrent.atomic.AtomicLong DIAGNOSTIC_FAILURES=new java.util.concurrent.atomic.AtomicLong();
    private static volatile PreparedCommittedR31 preparedCommittedR31;
    private static volatile String committedFlushReasonR31="NOT_SAMPLED";
    private static volatile int committedPreparedOpsR31;
    private static volatile long committedPreparedBytesR31;
    private static volatile long drainScheduledR341;
    private static volatile long drainStartedR341;
    private static volatile long drainConfirmedR341;
    static final class Committed {final String event,clock;final IssueTimelineR30.Stage stage;final long wall,mono;Committed(String event,IssueTimelineR30.Stage stage,long wall,long mono,String clock){this.event=event;this.stage=stage;this.wall=wall;this.mono=mono;this.clock=clock;}}
    private static final class PreparedCommittedR31 {
        final java.util.List<Committed> observations;final HoldLedgerFlushR30.ChunkR31 chunk;
        PreparedCommittedR31(java.util.List<Committed> observations,java.util.List<HoldLedgerFlushR30.PreparedRowR31> rows) {
            this.observations=java.util.Collections.unmodifiableList(new java.util.ArrayList<>(observations));
            chunk=new HoldLedgerFlushR30.ChunkR31("timeline-commit-observations",HashingSU1.fields("ORIGINAL_COMMIT_CLOCKS",JsonR27.write(observationIdentitiesR31(observations))),0,rows);
        }
    }
    private static java.util.List<Object> observationIdentitiesR31(java.util.List<Committed> observations) {
        java.util.List<Object> keys=new java.util.ArrayList<>();for(Committed r:observations)keys.add(java.util.Arrays.asList(r.event,r.stage.name(),r.wall,r.mono,r.clock));return keys;
    }
    /** Called only after the caller observes a successful transaction return, after COMMIT and writer release. */
    public static void committed(String event,IssueTimelineR30.Stage stage){try{committedAt(event,stage,System.currentTimeMillis(),SystemClock.elapsedRealtime(),BOOT_ID);}catch(RuntimeException unavailable){diagnosticFailure(unavailable);}}
    public static void observeDrawCommitReturnR341(String issue, String fetchId, String drawHash, long wall, long elapsed) {
        if (issue == null || fetchId == null || drawHash == null || elapsed <= 0L || wall <= 0L) return;
        committedAt(eventId(issue, IssueTimelineR30.EventKind.DRAW, fetchId, drawHash),
                IssueTimelineR30.Stage.DRAW_COMMITTED, wall, elapsed, BOOT_ID);
    }
    public static void noteDrainScheduledR341() { drainScheduledR341 = SystemClock.elapsedRealtime(); }
    static void committedAt(String event,IssueTimelineR30.Stage stage,long wall,long mono,String clock){
        if(event==null||stage!=IssueTimelineR30.Stage.SETTLED&&stage!=IssueTimelineR30.Stage.NEXT_FROZEN
                &&stage!=IssueTimelineR30.Stage.DRAW_COMMITTED)return;
        try{String key=event+"|"+stage;if(COMMITTED.containsKey(key))return;if(COMMITTED_SIZE.incrementAndGet()>256){COMMITTED_SIZE.decrementAndGet();OMITTED_COMMITTED.incrementAndGet();return;}if(COMMITTED.putIfAbsent(key,new Committed(event,stage,wall,mono,clock))!=null)COMMITTED_SIZE.decrementAndGet();}catch(RuntimeException ignored){}
    }
    /** Historical transaction-local test API. The production flush below prepares outside the writer. */
    @Deprecated static void flushCommittedWithin(SQLiteDatabase db,java.util.List<Committed> receipts){
        for(Committed receipt:receipts){java.util.Map<String,Object> row=readEvent(db,receipt.event);if(row==null||row.get(durablePrefix(receipt)+"mono")!=null)continue;addDurableReceipt(row,receipt);saveEvent(db,row);}
    }
    public static void flushCommitted(com.ethk3.novaonepro.DbStore store){
        if(COMMITTED.isEmpty()||!FLUSHING_COMMITTED.compareAndSet(false,true))return;
        drainStartedR341 = SystemClock.elapsedRealtime();
        try {
            HoldLedgerFlushR30.requireReadyR31(store.readable(),false);
            if(preparedCommittedR31==null)preparedCommittedR31=prepareCommittedR31(store.readable());
            PreparedCommittedR31 prepared=preparedCommittedR31;if(prepared==null)return;
            committedPreparedOpsR31=prepared.chunk.ops+HoldLedgerFlushR30.PROTOCOL_OPS_R31;
            committedPreparedBytesR31=prepared.chunk.bytes+HoldLedgerFlushR30.protocolBindBytesR31();
            committedFlushReasonR31=HoldLedgerFlushR30.commitR31(store,"R30_TIMELINE_COMMIT_OBSERVATIONS",false,prepared.chunk).outcome.name();
            drainConfirmedR341 = SystemClock.elapsedRealtime();
            for(Committed receipt:prepared.observations)if(COMMITTED.remove(receipt.event+"|"+receipt.stage,receipt))COMMITTED_SIZE.decrementAndGet();
            preparedCommittedR31=null;
        }catch(RuntimeException unavailable) {
            HoldLedgerFlushR30.rethrowFatalR31(unavailable);
            // A changed source rolls the WHOLE prepared transaction back. Rebase on the next owner slice;
            // the original observation objects and their wall/mono/boot clocks remain untouched.
            if(unavailable instanceof com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31
                    &&((com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31)unavailable).commitOutcome==com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                    &&HoldLedgerFlushR30.preparedConflictR31(unavailable))preparedCommittedR31=null;
            committedFlushReasonR31=unavailable.getMessage();diagnosticFailure(unavailable);
        }finally{FLUSHING_COMMITTED.set(false);}
    }
    @SuppressWarnings("unchecked") private static PreparedCommittedR31 prepareCommittedR31(SQLiteDatabase ro) {
        java.util.List<Committed> candidates=new java.util.ArrayList<>(COMMITTED.values());
        candidates.sort((a,b)->{int order=Long.compare(a.mono,b.mono);return order!=0?order:(a.event+"|"+a.stage).compareTo(b.event+"|"+b.stage);});
        java.util.List<Committed> observations=new java.util.ArrayList<>();java.util.List<HoldLedgerFlushR30.PreparedRowR31> rows=new java.util.ArrayList<>();
        java.util.Set<String> preparedEvents=new java.util.HashSet<>();
        int ops=0;long bytes=0;boolean deferred=false;
        for(Committed receipt:candidates) {
            // Different stages can observe the same original event while a flush is in flight.
            // Publish/verify that row once per transaction; retain the other observation for the next slice.
            if(preparedEvents.contains(receipt.event))continue;
            String panel=null,original=null;
            // One read snapshot, no split-panel race. Oversized source text is not materialized on the heap.
            try(android.database.Cursor c=ro.rawQuery("SELECT panel_id,CASE WHEN length(CAST(payload_json AS BLOB))<=CAST(? AS INTEGER) THEN payload_json ELSE NULL END FROM r27_chart_cache WHERE key=? AND panel_id IN (?,?,?)",
                    new String[]{Long.toString(HoldLedgerFlushR30.bindCapR31()),receipt.event,IssueTimelineR30.EVENT_DRAW_PANEL,IssueTimelineR30.EVENT_PRED_PANEL,IssueTimelineR30.EVENT_RAW_PANEL})) {
                if(!c.moveToFirst()){committedFlushReasonR31="DEPENDENCY(ORIGINAL_EVENT_NOT_VISIBLE)";deferred=true;continue;}
                panel=c.getString(0);original=c.getString(1);
                if(c.moveToNext())throw new IllegalStateException("R30_TIMELINE_DUPLICATE_STORAGE_IDENTITY");
            }
            if(original==null){committedFlushReasonR31="R31_TELEMETRY_SINGLE_ROW_BUDGET_DEBT";deferred=true;continue;}
            Object parsed=JsonR27.parse(original);
            if(!(parsed instanceof java.util.Map))throw new IllegalStateException("R30_TIMELINE_PAYLOAD_UNREADABLE");
            java.util.Map<String,Object> row=new java.util.LinkedHashMap<>((java.util.Map<String,Object>)parsed);
            if(!receipt.event.equals(row.get("event_id"))||!"ISSUE_EVENT_R30_REPAIR_1".equals(row.get("version")))throw new IllegalStateException("R30_TIMELINE_EVENT_IDENTITY_UNREADABLE");
            String unique=" AND 1=(SELECT count(*) FROM r27_chart_cache WHERE key=? AND panel_id IN (?,?,?))";
            HoldLedgerFlushR30.PreparedRowR31 prepared;
            if(row.get(durablePrefix(receipt)+"mono")!=null) {
                // Preserve an earlier committed observation, even when this later receipt carries another clock.
                prepared=new HoldLedgerFlushR30.PreparedRowR31(null,new Object[0],"SELECT 1 FROM r27_chart_cache WHERE panel_id=? AND key=? AND payload_json=?"+unique,
                        new String[]{panel,receipt.event,original,receipt.event,IssueTimelineR30.EVENT_DRAW_PANEL,IssueTimelineR30.EVENT_PRED_PANEL,IssueTimelineR30.EVENT_RAW_PANEL});
            } else {
                addDurableReceipt(row, receipt);
                String payload=JsonR27.write(row);
                prepared=new HoldLedgerFlushR30.PreparedRowR31("UPDATE r27_chart_cache SET payload_json=? WHERE panel_id=? AND key=? AND payload_json=?"+unique,
                        new Object[]{payload,panel,receipt.event,original,receipt.event,IssueTimelineR30.EVENT_DRAW_PANEL,IssueTimelineR30.EVENT_PRED_PANEL,IssueTimelineR30.EVENT_RAW_PANEL},
                        "SELECT 1 WHERE changes()=1",new String[0]);
            }
            if(!HoldLedgerFlushR30.fitsR31(prepared.ops,prepared.bytes)){committedFlushReasonR31="R31_TELEMETRY_SINGLE_ROW_BUDGET_DEBT";deferred=true;continue;}
            if(!HoldLedgerFlushR30.fitsR31(ops+prepared.ops,bytes+prepared.bytes))break;
            rows.add(prepared);observations.add(receipt);preparedEvents.add(receipt.event);ops+=prepared.ops;bytes+=prepared.bytes;
        }
        if(rows.isEmpty()){if(!deferred)committedFlushReasonR31="NO_PENDING_ORIGINAL_EVENT";return null;}
        return new PreparedCommittedR31(observations,rows);
    }
    private static String durablePrefix(Committed receipt) {
        return receipt.stage == IssueTimelineR30.Stage.DRAW_COMMITTED ? "draw_durable_" : "durable_";
    }
    private static void addDurableReceipt(java.util.Map<String,Object> row, Committed receipt) {
        String prefix = durablePrefix(receipt);
        row.put(prefix + "wall", receipt.wall);
        row.put(prefix + "mono", receipt.mono);
        row.put(prefix + "boot", receipt.clock);
        row.put(prefix + "stage", receipt.stage.name());
        row.put(prefix.equals("durable_") ? "timing_boundary" : "draw_timing_boundary",
                "CALLER_OBSERVED_SUCCESS_AFTER_SQLITE_COMMIT");
    }
    public static java.util.Map<String,Object> commitObservationState(){
        java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();
        out.put("scope","CURRENT_PROCESS_PENDING_RECEIPTS; unflushed commit instants UNKNOWN after process death");
        out.put("pending",COMMITTED_SIZE.get());out.put("omittedDueToBound",OMITTED_COMMITTED.get());out.put("diagnosticFailures",DIAGNOSTIC_FAILURES.get());
        out.put("clockScope",BOOT_ID.startsWith("KERNEL_BOOT:")?"KERNEL_BOOT":"PROCESS_ONLY_CONSERVATIVE");out.put("flushReason",committedFlushReasonR31);
        out.put("lastPreparedOpsIncludingAllowance",committedPreparedOpsR31);out.put("lastPreparedBindBytesIncludingAllowance",committedPreparedBytesR31);out.put("bindCap",HoldLedgerFlushR30.bindCapR31());
        long oldest=Long.MAX_VALUE;for(Committed receipt:COMMITTED.values())oldest=Math.min(oldest,receipt.mono);
        out.put("oldestPendingAgeMs",oldest==Long.MAX_VALUE?null:Math.max(0L,SystemClock.elapsedRealtime()-oldest));
        out.put("lastDrainReservationElapsedMs",drainScheduledR341);out.put("lastDrainStartElapsedMs",drainStartedR341);
        out.put("lastDrainConfirmedElapsedMs",drainConfirmedR341);
        return out;
    }
    private static String realBootOrConservativeProcessScope(){
        try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.FileReader("/proc/sys/kernel/random/boot_id"))){String value=reader.readLine();if(value!=null&&value.matches("[0-9a-fA-F-]{36}"))return "KERNEL_BOOT:"+value.toLowerCase(java.util.Locale.ROOT);}
        catch(java.io.IOException|SecurityException unavailable){}
        return "PROCESS_ONLY:"+java.util.UUID.randomUUID();
    }
    public static final class RequestScope implements AutoCloseable {
        private final IssueTimelineR30.EventRole previous;private boolean closed;
        private RequestScope(IssueTimelineR30.EventRole requested){previous=REQUEST_ROLE.get();REQUEST_ROLE.set(previous==IssueTimelineR30.EventRole.LIVE?previous:requested);}
        @Override public void close(){if(closed)return;closed=true;if(previous==null)REQUEST_ROLE.remove();else REQUEST_ROLE.set(previous);}
    }
    public static RequestScope requestScope(IssueTimelineR30.EventRole role){return new RequestScope(java.util.Objects.requireNonNull(role));}
    public static IssueTimelineR30.EventRole requestRole(){IssueTimelineR30.EventRole role=REQUEST_ROLE.get();return role==null?IssueTimelineR30.EventRole.UNKNOWN:role;}

    public static String bootId() { return BOOT_ID; }
    public static String eventId(String issue,IssueTimelineR30.EventKind kind,String trace,String drawHash){return HashingSU1.text(kind+"|"+issue+"|"+trace+"|"+(drawHash==null?"":drawHash));}
    static void diagnosticFailure(RuntimeException failure){DIAGNOSTIC_FAILURES.incrementAndGet();android.util.Log.w("STARCORE_R30","event timeline unavailable: "+failure.getClass().getSimpleName());}
    @SuppressWarnings("unchecked") static java.util.Map<String,Object> readMetadata(SQLiteDatabase db,String panel,String key){
        try(android.database.Cursor c=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=?",new String[]{panel,key})){if(!c.moveToFirst())return null;Object parsed=JsonR27.parse(c.getString(0));if(!(parsed instanceof java.util.Map))throw new IllegalStateException("R30_TIMELINE_PAYLOAD_UNREADABLE");return new java.util.LinkedHashMap<>((java.util.Map<String,Object>)parsed);}
    }
    @SuppressWarnings("unchecked")
    static java.util.Map<String,Object> readEvent(SQLiteDatabase db,String id) {
        // All three locations in one SQLite snapshot. A duplicate across panels is never a winner.
        try (android.database.Cursor c=db.rawQuery("SELECT payload_json FROM r27_chart_cache"
                +" WHERE panel_id IN (?,?,?) AND key=?",new String[]{IssueTimelineR30.EVENT_DRAW_PANEL,
                IssueTimelineR30.EVENT_PRED_PANEL,IssueTimelineR30.EVENT_RAW_PANEL,id})) {
            if (!c.moveToFirst()) return null;
            Object parsed=JsonR27.parse(c.getString(0));
            if (!(parsed instanceof java.util.Map)) throw new IllegalStateException("R30_TIMELINE_PAYLOAD_UNREADABLE");
            java.util.Map<String,Object> row=(java.util.Map<String,Object>)parsed;
            if (!id.equals(row.get("event_id")) || !"ISSUE_EVENT_R30_REPAIR_1".equals(row.get("version")))
                throw new IllegalStateException("R30_TIMELINE_EVENT_IDENTITY_UNREADABLE");
            if (c.moveToNext()) throw new IllegalStateException("R30_TIMELINE_DUPLICATE_STORAGE_IDENTITY");
            return new java.util.LinkedHashMap<>(row);
        }
    }
    static void saveEvent(SQLiteDatabase db,java.util.Map<String,Object> row){
        String id=(String)row.get("event_id"),panel="PREDICTION".equals(row.get("event_kind"))?IssueTimelineR30.EVENT_PRED_PANEL:row.get("wall_draw_committed")!=null?IssueTimelineR30.EVENT_DRAW_PANEL:IssueTimelineR30.EVENT_RAW_PANEL;
        db.execSQL("DELETE FROM r27_chart_cache WHERE panel_id IN (?,?,?) AND key=? AND panel_id<>?",new Object[]{IssueTimelineR30.EVENT_RAW_PANEL,IssueTimelineR30.EVENT_DRAW_PANEL,IssueTimelineR30.EVENT_PRED_PANEL,id,panel});
        db.execSQL("INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES(?,?,?,?)",new Object[]{panel,id,JsonR27.write(row),row.get("event_started_wall")});
    }
    /** First-writer clocks are scoped to this immutable request/attempt; old physical timeline stays intact. */
    public static void markEventAt(SQLiteDatabase db,String issue,IssueTimelineR30.EventRole role,IssueTimelineR30.EventKind kind,String trace,String sourceIssue,String sourceDrawHash,String drawHash,IssueTimelineR30.Stage stage,long wall,long mono,String clockScope){
        writeEventR35(db,issue,role,kind,trace,sourceIssue,sourceDrawHash,drawHash,stage,wall,mono,clockScope,null);
    }

    private static final class FirstObservation {
        final long wall,mono;
        final String boot;
        FirstObservation(long wall,long mono,String boot) { this.wall=wall;this.mono=mono;this.boot=boot; }
    }

    /** A receipt and its stage are observations of the same request, within the same transaction.
     * Keep each original clock, and retry separately on a failed diagnostic savepoint. */
    public static void markReceivedDrawR35(SQLiteDatabase db,String issue,IssueTimelineR30.EventRole role,
                                          String trace,String hash,long receivedWall,Long receivedMono,String boot,
                                          IssueTimelineR30.Stage stage) {
        if (stage!=IssueTimelineR30.Stage.VALIDATED && stage!=IssueTimelineR30.Stage.DRAW_COMMITTED)
            throw new IllegalArgumentException("R35_DRAW_INGRESS_STAGE");
        FirstObservation first=receivedMono==null||boot==null||boot.isEmpty()
                ? null:new FirstObservation(receivedWall,receivedMono,boot);
        long wall=System.currentTimeMillis(), mono=SystemClock.elapsedRealtime();
        IssueTimelineR30.EventKind kind=IssueTimelineR30.EventKind.DRAW;
        writeEventR35(db,issue,role,kind,trace,null,null,hash,stage,wall,mono,BOOT_ID,first);
    }

    private static void putClockR35(java.util.Map<String,Object> row, IssueTimelineR30.Stage stage,
                                    long wall,long mono,String clockScope) {
        String column=stage.name().toLowerCase(java.util.Locale.ROOT);
        Object prior=row.get("wall_"+column);
        if (prior==null) {
            row.put("wall_"+column,wall);
            if (IssueTimelineR30.hasMono(stage)) {
                row.put("mono_"+column,mono);
                row.put("boot_"+column,clockScope);
            }
        } else if (((Number)prior).longValue()!=wall || (IssueTimelineR30.hasMono(stage)
                && (!java.util.Objects.equals(row.get("mono_"+column),mono)
                    || !java.util.Objects.equals(row.get("boot_"+column),clockScope)))) {
            row.put("duplicate_marks",((Number)row.get("duplicate_marks")).longValue()+1);
        }
    }

    private static void writeEventR35(SQLiteDatabase db,String issue,IssueTimelineR30.EventRole role,
            IssueTimelineR30.EventKind kind,String trace,String sourceIssue,String sourceDrawHash,String drawHash,
            IssueTimelineR30.Stage stage,long wall,long mono,String clockScope,FirstObservation first) {
        if (db==null || !db.inTransaction() || issue==null || trace==null || trace.isEmpty()
                || clockScope==null || clockScope.isEmpty()) return;
        boolean savepoint=false;
        try {
            // The parent transaction already pins this read. A missing cold-start
            // panel, a duplicate identity or malformed JSON has changed nothing to
            // roll back. Split retries are useful only after a write was attempted.
            String id=eventId(issue,kind,trace,drawHash);
            java.util.Map<String,Object> row=readEvent(db,id);
            db.execSQL("SAVEPOINT r30_event_observation");
            savepoint=true;
            if(row==null) {
                row=new java.util.LinkedHashMap<>();
                row.put("version","ISSUE_EVENT_R30_REPAIR_1");
                row.put("event_id",id);
                row.put("issue",issue);
                row.put("event_role",role.name());
                row.put("event_kind",kind.name());
                row.put("source_trace",trace);
                row.put("draw_hash",drawHash);
                row.put("boot_id",first==null?clockScope:first.boot);
                row.put("event_started_wall",first==null?wall:first.wall);
                row.put("duplicate_marks",0L);
                row.put("outcome","OPEN");
            }
            if(!issue.equals(row.get("issue")) || !role.name().equals(row.get("event_role"))
                    || !kind.name().equals(row.get("event_kind")) || !trace.equals(row.get("source_trace"))
                    || !java.util.Objects.equals(drawHash,row.get("draw_hash"))
                    || (sourceIssue!=null && row.get("source_issue")!=null && !sourceIssue.equals(row.get("source_issue")))
                    || (sourceDrawHash!=null && row.get("source_draw_hash")!=null && !sourceDrawHash.equals(row.get("source_draw_hash")))) {
                row.put("outcome","EVENT_IDENTITY_CONFLICT");
            } else {
                if(row.get("source_issue")==null && sourceIssue!=null) row.put("source_issue",sourceIssue);
                if(row.get("source_draw_hash")==null && sourceDrawHash!=null) row.put("source_draw_hash",sourceDrawHash);
                if(first!=null) putClockR35(row,IssueTimelineR30.Stage.FIRST_OBSERVED,first.wall,first.mono,first.boot);
                putClockR35(row,stage,wall,mono,clockScope);
                if(kind==IssueTimelineR30.EventKind.DRAW && stage==IssueTimelineR30.Stage.DRAW_COMMITTED) {
                    java.util.Map<String,Object> head=new java.util.LinkedHashMap<>();
                    for(String field:new String[]{"event_id","issue","event_role","source_trace","draw_hash"})
                        head.put(field,row.get(field));
                    db.execSQL("INSERT OR IGNORE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES(?,?,?,?)",
                            new Object[]{IssueTimelineR30.EVENT_HEAD_PANEL,issue+"|"+drawHash,JsonR27.write(head),wall});
                    row.put("canonical_draw_head",id.equals(readMetadata(db,IssueTimelineR30.EVENT_HEAD_PANEL,
                            issue+"|"+drawHash).get("event_id")));
                }
            }
            saveEvent(db,row);
            db.execSQL("RELEASE r30_event_observation");
        } catch(RuntimeException unavailable) {
            boolean rolledBack=false;
            if(savepoint) try {
                db.execSQL("ROLLBACK TO r30_event_observation");
                db.execSQL("RELEASE r30_event_observation");
                rolledBack=true;
            } catch(RuntimeException abortedOwner) { /* The transaction owner reports a failed rollback. */ }
            diagnosticFailure(unavailable);
            if (first!=null && rolledBack && db.inTransaction()) {
                // A trigger may refuse the second mark only. Preserve the first one in that case.
                markEventAt(db,issue,role,kind,trace,null,null,drawHash,IssueTimelineR30.Stage.FIRST_OBSERVED,
                        first.wall,first.mono,first.boot);
                markEventAt(db,issue,role,kind,trace,null,null,drawHash,stage,wall,mono,clockScope);
            }
        }
    }
    public static void markPredictionAt(SQLiteDatabase db,String target,String attempt,String baseIssue,IssueTimelineR30.Stage stage,long wall,long mono){
        try{String base=baseIssue,hash=null;java.util.Map<String,Object> existing=readEvent(db,eventId(target,IssueTimelineR30.EventKind.PREDICTION,attempt,null));if(existing!=null){if(base==null)base=(String)existing.get("source_issue");hash=(String)existing.get("source_draw_hash");}
            if(base!=null&&hash==null)try(android.database.Cursor c=db.rawQuery("SELECT draw_hash_v2 FROM draws WHERE issue=?",new String[]{base})){if(c.moveToFirst())hash=c.getString(0);}
            markEventAt(db,target,IssueTimelineR30.EventRole.LIVE,IssueTimelineR30.EventKind.PREDICTION,attempt,base,hash,null,stage,wall,mono,BOOT_ID);
        }catch(RuntimeException unavailable){diagnosticFailure(unavailable);}
    }
    public static void markPrediction(SQLiteDatabase db,String target,String attempt,String base,IssueTimelineR30.Stage stage){markPredictionAt(db,target,attempt,base,stage,System.currentTimeMillis(),SystemClock.elapsedRealtime());}
    public static String markSettled(SQLiteDatabase db,String issue){
        try{String hash=null;try(android.database.Cursor c=db.rawQuery("SELECT draw_hash_v2 FROM draws WHERE issue=?",new String[]{issue})){if(c.moveToFirst())hash=c.getString(0);}if(hash==null)return null;java.util.Map<String,Object> head=readMetadata(db,IssueTimelineR30.EVENT_HEAD_PANEL,issue+"|"+hash);if(head==null)return null;
            markEventAt(db,issue,IssueTimelineR30.EventRole.valueOf((String)head.get("event_role")),IssueTimelineR30.EventKind.DRAW,(String)head.get("source_trace"),null,null,hash,IssueTimelineR30.Stage.SETTLED,System.currentTimeMillis(),SystemClock.elapsedRealtime(),BOOT_ID);return(String)head.get("event_id");
        }catch(RuntimeException unavailable){diagnosticFailure(unavailable);return null;}
    }

    public static void mark(SQLiteDatabase db, String issue, IssueTimelineR30.Stage stage) {
        markAt(db, issue, stage, System.currentTimeMillis(), SystemClock.elapsedRealtime());
    }

    public static void markAt(SQLiteDatabase db, String issue, IssueTimelineR30.Stage stage, long wallMs, long monoMs) {
        if (db == null || issue == null || issue.isEmpty() || !db.inTransaction()) return;
        try {
            long now = System.currentTimeMillis();
            db.execSQL(IssueTimelineR30.SQL_ENSURE, new Object[] {issue, BOOT_ID, now});
            db.execSQL(IssueTimelineR30.sqlMark(stage), IssueTimelineR30.markArgs(stage, issue, wallMs, monoMs, BOOT_ID, now));
        } catch (android.database.sqlite.SQLiteException diagnosticOnly) {
            android.util.Log.w("STARCORE_R30", "timeline mark skipped " + stage, diagnosticOnly);
        }
    }

    public static void deadline(SQLiteDatabase db, String targetIssue, long deadlineWallMs) {
        markAt(db, targetIssue, IssueTimelineR30.Stage.NEXT_DEADLINE, deadlineWallMs, 0L);
    }
}
