package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.IssueTimelineR30;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.net.URI;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Durable request/source-event ledger separating transport receipt from business acceptance.
 *
 * <p>E02B provenance is append-per-request. Late corrections create a new request row and never
 * rewrite a historical request's pre-draw availability. first_available_at is the earliest durable
 * accepted receipt for the same immutable issue+payload version, while received_at remains the exact
 * receipt of this request.</p>
 */
public final class FetchLedgerR925 {
    public static final String SOURCE_EVENT_LABEL_VERSION = "R926_SOURCE_EVENT_V2";
    private static final AtomicLong sequence = new AtomicLong();
    private static final AtomicBoolean interruptedReconciled = new AtomicBoolean(false);
    private static final long INTERRUPTED_AFTER_MS = 120000L;
    private static final String CLOCK_EPOCH = V51ChecksumEngine.sha256(
            "R926_CLOCK_EPOCH|" + RuntimeObservabilityR925.PROCESS_ID);
    public static volatile String lastWriteError = "";
    public static final int R31_TIMING_REVISION=2,R31_TIMING_MAX_ROWS=16384;
    static final int R341_TIMING_ARCHIVE_AT=12288;
    static final String R341_TIMING_TABLE="r31_fetch_timing";
    public static final String[] R31_TIMING_DDL={
        "CREATE TABLE IF NOT EXISTS r31_fetch_timing(request_id TEXT PRIMARY KEY,boot_id TEXT NOT NULL,payload_hash TEXT NOT NULL,request_wall_ms INTEGER,request_mono_ms INTEGER,headers_wall_ms INTEGER,headers_mono_ms INTEGER,first_byte_wall_ms INTEGER,first_byte_mono_ms INTEGER,body_complete_wall_ms INTEGER,body_complete_mono_ms INTEGER,parse_wall_ms INTEGER,parse_mono_ms INTEGER,validated_wall_ms INTEGER,validated_mono_ms INTEGER,finished_wall_ms INTEGER,finished_mono_ms INTEGER,issue TEXT NOT NULL,accepted INTEGER NOT NULL,body_truncated INTEGER NOT NULL,observation_contract TEXT NOT NULL)",
        "CREATE INDEX IF NOT EXISTS r31_fetch_timing_issue ON r31_fetch_timing(issue,request_mono_ms)",
        "CREATE INDEX IF NOT EXISTS r341_fetch_timing_finished ON r31_fetch_timing(finished_wall_ms)",
        "CREATE TRIGGER IF NOT EXISTS r341_fetch_trace_revision AFTER UPDATE ON r31_fetch_timing BEGIN DELETE FROM research_row_revision_v2 WHERE source_table='r31_fetch_timing' AND source_rowid=OLD.rowid; INSERT INTO research_row_revision_v2(source_table,source_rowid) VALUES('r31_fetch_timing',NEW.rowid); END",
        "CREATE TRIGGER IF NOT EXISTS r341_fetch_trace_revision_retire AFTER DELETE ON r31_fetch_timing BEGIN DELETE FROM research_row_revision_v2 WHERE source_table='r31_fetch_timing' AND source_rowid=OLD.rowid; END",
        "CREATE TRIGGER IF NOT EXISTS r341_fetch_trace_guard BEFORE DELETE ON r31_fetch_timing WHEN NOT EXISTS(SELECT 1 FROM research_retention_permit_v2 p JOIN research_evidence_archive_v2 a ON a.archive_id=p.archive_id JOIN research_evidence_archive_member_v2 m ON m.archive_id=p.archive_id AND m.source_table=p.source_table AND m.source_rowid=p.source_rowid AND m.row_hash=p.row_hash AND m.source_generation=p.source_generation WHERE p.source_table='r31_fetch_timing' AND p.source_rowid=OLD.rowid AND p.source_generation=COALESCE((SELECT generation FROM research_row_revision_v2 WHERE source_table='r31_fetch_timing' AND source_rowid=OLD.rowid),0) AND a.state IN('VERIFIED','REFERENCED','PRUNED')) BEGIN SELECT RAISE(ABORT,'R341_FETCH_TRACE_VERIFIED_ARCHIVE_REQUIRED'); END",
        "CREATE TRIGGER IF NOT EXISTS r341_fetch_trace_locator BEFORE DELETE ON r31_fetch_timing BEGIN INSERT OR IGNORE INTO research_evidence_locator_v2(source_table,source_key_hash,archive_id,row_hash,key_canonical,created_at) SELECT m.source_table,m.source_key_hash,m.archive_id,m.row_hash,m.key_canonical,p.created_at FROM research_retention_permit_v2 p JOIN research_evidence_archive_member_v2 m ON m.archive_id=p.archive_id AND m.source_table=p.source_table AND m.source_rowid=p.source_rowid WHERE p.source_table='r31_fetch_timing' AND p.source_rowid=OLD.rowid; END"
    };
    public static void ensureR31Timing(SQLiteDatabase db){if(!db.inTransaction())throw new IllegalStateException("R31_TIMING_MIGRATION_OWNER_REQUIRED");for(String sql:R31_TIMING_DDL)db.execSQL(sql);}
    private static final java.util.LinkedHashMap<String,TransportTraceR31> TRANSPORT_R31=new java.util.LinkedHashMap<>();
    private static final AtomicLong traceEvictionsR31=new AtomicLong(),traceDeferredR31=new AtomicLong(),traceAdmissionDropsR31=new AtomicLong();
    /** Mirrors only the synchronous latest-request owner, including failed primary and backup attempts. */
    static final class RoundHttpR344 implements AutoCloseable {
        private static final ThreadLocal<RoundHttpR344> OWNER=new ThreadLocal<>();
        private final RoundHttpR344 previous;
        private final java.util.List<java.util.Map<String,Object>> attempts=new java.util.ArrayList<>();
        private final java.util.Map<String,Object> round;
        private int omitted,rateLimited;
        private final FetchTimingBatchR24 timings;
        private java.util.Map<String,Object> current;
        RoundHttpR344(java.util.Map<String,Object> round){
            this(round, null);
        }
        RoundHttpR344(java.util.Map<String,Object> round, FetchTimingBatchR24 timings){
            this.timings=timings;
            this.round=round;previous=OWNER.get();OWNER.set(this);
        }
        private static void mark(String id, String key) {
            RoundHttpR344 owner = OWNER.get();
            if (owner != null && owner.current != null && id.equals(owner.current.get("requestId")))
                owner.current.putIfAbsent(key, TimeSourceR811.monoNowMs());
        }
        private static boolean defer(DatabaseCoordinator writer, TransportTraceR31 trace) {
            RoundHttpR344 owner = OWNER.get();
            return owner != null && owner.timings != null
                    && owner.timings.defer(trace.id, trace.payload, writer, () -> submitTraceR24(writer, trace));
        }
        static void record(String id,int httpCode,long completedMono,String hash){
            RoundHttpR344 owner=OWNER.get();
            if(owner==null)return;
            owner.current = null;
            if(httpCode==429)owner.rateLimited++;
            if(owner.attempts.size()>=16){owner.omitted++;return;}
            java.util.Map<String,Object> row=new java.util.LinkedHashMap<>();
            row.put("requestId",id);row.put("httpCode",httpCode);
            row.put("bodyCompleteMono",completedMono>0?completedMono:null);row.put("payloadSha256",hash);
            if (owner.timings != null) owner.timings.register(id, hash);
            owner.current = row;
            owner.attempts.add(java.util.Collections.unmodifiableMap(row));
        }
        @Override public void close(){
            if(OWNER.get()!=this)throw new IllegalStateException("R344_HTTP_ROUND_OWNER");
            if(previous==null)OWNER.remove();else OWNER.set(previous);
            round.put("httpAttempts",java.util.Collections.unmodifiableList(attempts));
            round.put("httpAttemptsOmitted",omitted);
            round.put("http429Count",rateLimited);
        }
    }

    private static final class TransportTraceR31 {
        final String id,boot,payload;final long[] clocks;final boolean truncated;String issue="";boolean accepted;
        TransportTraceR31(String id,ApiClient.RawHttpResult raw,String bodyHash){this.id=id;boot=raw.bootId;payload=bodyHash;truncated=raw.bodyTruncated;clocks=new long[]{raw.requestStartWallMs,raw.requestStartMonoMs,raw.headersWallMs,raw.headersMonoMs,raw.firstByteWallMs,raw.firstByteMonoMs,raw.bodyCompleteWallMs,raw.bodyCompleteMonoMs,0,0,0,0,raw.finishedWallMs,raw.finishedMonoMs};}
        TransportTraceR31(TransportTraceR31 row){id=row.id;boot=row.boot;payload=row.payload;clocks=row.clocks.clone();truncated=row.truncated;issue=row.issue;accepted=row.accepted;}
    }
    public static java.util.Map<String,Object> transportTimingSnapshotR31(){java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();synchronized(TRANSPORT_R31){out.put("pendingTraceCount",TRANSPORT_R31.size());}out.put("memoryTraceEvictions",traceEvictionsR31.get());out.put("requestReceiptEvictions",requestReceiptDropsR31.get());out.put("deferredOrRejectedWrites",traceDeferredR31.get());out.put("capacityAdmissionDrops",traceAdmissionDropsR31.get());out.put("maximumPersistedRows",R31_TIMING_MAX_ROWS);out.put("missingTimingIsUnknown",true);return java.util.Collections.unmodifiableMap(out);}
    private static void observeTransportR31(DbStore store,String id,ApiClient.RawHttpResult raw,String bodyHash){
        if(raw==null||safe(id).isEmpty())return;TransportTraceR31 trace=new TransportTraceR31(id,raw,bodyHash);
        TransportTraceR31 snapshot;
        synchronized (TRANSPORT_R31) {
            if (TRANSPORT_R31.containsKey(id)) return;
            snapshot = new TransportTraceR31(trace);
            TRANSPORT_R31.put(id, trace);
            while (TRANSPORT_R31.size() > 128) {
                TRANSPORT_R31.remove(TRANSPORT_R31.keySet().iterator().next());
                traceEvictionsR31.incrementAndGet();
            }
        }
        persistTraceR31(store, snapshot);
    }
    private static void observeStageR31(DbStore store,String id,String issue,boolean accepted,boolean parsed){
        observeStageAtR35(store,id,issue,accepted,parsed,TimeSourceR811.wallNowMs(),TimeSourceR811.monoNowMs());
    }
    private static void observeStageAtR35(DbStore store,String id,String issue,boolean accepted,
                                          boolean parsed,long wall,long mono){
        TransportTraceR31 snapshot;
        synchronized(TRANSPORT_R31){TransportTraceR31 row=TRANSPORT_R31.get(id);if(row==null)return;int offset=parsed?8:10;if(row.clocks[offset]==0){row.clocks[offset]=wall;row.clocks[offset+1]=mono;}if(row.issue.isEmpty()&&!safe(issue).isEmpty())row.issue=issue;row.accepted|=accepted;snapshot=new TransportTraceR31(row);}
        persistTraceR31(store,snapshot);
    }
    private static Long knownTimeR31(long value){return value>0?value:null;}
    private static void persistTraceR31(DbStore store,TransportTraceR31 trace){
        DatabaseCoordinator timingOwner=store==null?DatabaseCoordinator.peek():store.coordinatorR36();if(timingOwner==null)return;
        if (!RoundHttpR344.defer(timingOwner, trace)) submitTraceR24(timingOwner, trace);
    }
    private static void submitTraceR24(DatabaseCoordinator owner, TransportTraceR31 trace) {
        owner.fetchTimingsR35.offer(trace);
    }

    /**
     * One bounded queue per database owner. The transport receipt remains
     * synchronous. These projections use only clocks captured on the original
     * HTTP attempt. A missing clock stays unknown across process loss.
     */
    static final class TimingDrainR35 implements Runnable {
        private final DatabaseCoordinator owner;
        private final java.util.concurrent.Executor executor;
        private final java.util.LinkedHashMap<String,TransportTraceR31> waiting=new java.util.LinkedHashMap<>();
        // A non-retaining identity separates databases even if several stores
        // or synthetic sandboxes share this process. Never reconstruct a body
        // or a request from a timing row.
        private final Object scope=new Object();
        private final java.util.LinkedHashMap<String,ResponseRetry> responses=new java.util.LinkedHashMap<>();
        private boolean queued;
        private long sequence;
        private long retriedSequence;
        TimingDrainR35(DatabaseCoordinator owner,java.util.concurrent.Executor executor){
            this.owner=owner;
            this.executor=executor;
        }
        private synchronized void offer(TransportTraceR31 trace) {
            TransportTraceR31 old=waiting.get(trace.id);
            if(old!=null) {
                if(!old.payload.equals(trace.payload) || !java.util.Objects.equals(old.boot,trace.boot)
                        || !old.issue.isEmpty() && !trace.issue.isEmpty() && !old.issue.equals(trace.issue)){
                    traceAdmissionDropsR31.incrementAndGet();
                    return;
                }
                // Different threads can submit the parse and validation snapshots
                // out of order. Preserve the first observations, even in memory.
                trace=new TransportTraceR31(trace);
                for(int i=0;i<trace.clocks.length;i++)if(old.clocks[i]>0L)trace.clocks[i]=old.clocks[i];
                if(trace.issue.isEmpty())trace.issue=old.issue;
                trace.accepted|=old.accepted;
            }
            waiting.put(trace.id,trace);
            if(waiting.size()>128) {
                waiting.remove(waiting.keySet().iterator().next());
                traceAdmissionDropsR31.incrementAndGet();
            }
            retry();
        }
        private void refused(String id,PendingResponseR31 response){
            PendingBeginR31 begin;
            synchronized(PENDING_BEGIN_R31){begin=PENDING_BEGIN_R31.get(id);}
            if(begin==null || begin.scope!=scope)return;
            ResponseRetry original=new ResponseRetry(begin,response);
            if(!original.pending())return;
            synchronized(this){
                responses.put(id,original);
                if(responses.size()>128){
                    responses.remove(responses.keySet().iterator().next());
                    requestReceiptDropsR31.incrementAndGet();
                }
                retry();
            }
        }
        private boolean retryOneResponse(){
            ResponseRetry original;
            synchronized(this){
                if(responses.isEmpty())return false;
                original=responses.values().iterator().next();
            }
            String id=original.begin.id;
            if(original.pending()){
                if(DatabaseCoordinator.startupOwnerBusyR24() || (AutoFetchService.hasLiveCalendarR35()
                        && DatabaseCoordinator.calendarReservedR35(TimeSourceR811.wallNowMs(),false,0L)))return false;
                try{
                    // Transport is an ingress write, not an insert authorized
                    // by telemetry. Yield the single writer between attempts.
                    var context=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.DRAW_INGEST,
                            "R925_FETCH_COMPLETE").withDeadlineMonoMs(TimeSourceR811.monoNowMs()+200L);
                    ResponseRetry.Result result=owner.runAtomicWriteOrThrowF01(context,original::repair);
                    if(result==ResponseRetry.Result.CONFLICT){
                        lastWriteError="COMPLETE:HTTP_RETRY_IDENTITY_CONFLICT:"+id;
                        traceAdmissionDropsR31.incrementAndGet();
                        synchronized(this){waiting.remove(id);}
                    }
                    if(result!=ResponseRetry.Result.GONE)original.acknowledge();
                }catch(RuntimeException refused){
                    Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(refused);
                    if(fatal!=null)throw fatal;
                    traceDeferredR31.incrementAndGet();
                }
            }
            synchronized(this){
                if(responses.get(id)!=original)return false;
                responses.remove(id);
                if(original.pending()){responses.put(id,original);return false;}
                return !responses.isEmpty();
            }
        }
        synchronized void retry(){
            if(waiting.isEmpty()&&responses.isEmpty())return;
            sequence++;
            schedule();
        }
        private void schedule(){
            if(queued)return;
            queued=true;
            try { executor.execute(this); }
            catch(java.util.concurrent.RejectedExecutionException full) {
                queued=false;
                traceDeferredR31.incrementAndGet();
            }
        }
        @Override public void run() {
            long start;
            synchronized(this){start=sequence;}
            java.util.HashSet<String> tried=new java.util.HashSet<>();
            boolean advanced=false;
            try {
                advanced=retryOneResponse();
                // Release the writer after each attempt. Never spin on a refusal.
                for(int i=0;i<4;i++){
                    final TransportTraceR31 trace;
                    synchronized(this){
                        if(waiting.isEmpty())break;
                        trace=waiting.values().iterator().next();
                        if(!tried.add(trace.id))break;
                    }
                    boolean complete=false;
                    try {
                        complete=owner.runAtomicWriteOrThrowF01("R31_FETCH_TIMING",db->persistTimingR35(db,trace));
                    } catch (RuntimeException rejected) {
                        Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(rejected);
                        if(fatal!=null)throw fatal;
                    }
                    if(!complete)traceDeferredR31.incrementAndGet();
                    synchronized(this){
                        if(waiting.get(trace.id)!=trace)continue;
                        waiting.remove(trace.id);
                        if(!complete)waiting.put(trace.id,trace);
                    }
                }
            } finally {
                synchronized(this){
                    queued=false;
                    // An arrival during the last SQL call must not miss its turn.
                    // At most one further queue turn for the last request, even
                    // if the service has already detached its control tick.
                    if((!waiting.isEmpty()||!responses.isEmpty()) && (advanced || sequence!=start || retriedSequence!=start)){
                        if(sequence==start)retriedSequence=start;
                        schedule();
                    }
                }
            }
        }
    }

    private static boolean persistTimingR35(SQLiteDatabase db,TransportTraceR31 trace) {
        // Unbatched history calls can race their ledger transaction. Only a
        // matching durable response can own these clocks. Never replace it.
        try(Cursor r=db.rawQuery("SELECT payload_hash FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+
                " WHERE request_id=?",new String[]{trace.id})){
            if(!r.moveToFirst() || !Batch2ContractCoreR926.isSha256(r.getString(0)))return false;
            if(!trace.payload.equals(r.getString(0))){
                traceAdmissionDropsR31.incrementAndGet();
                return true;
            }
        }
        boolean exists;
        try(Cursor r=db.rawQuery("SELECT payload_hash,boot_id,issue FROM r31_fetch_timing WHERE request_id=?",new String[]{trace.id})){
            exists=r.moveToFirst();
            if(exists && (!trace.payload.equals(r.getString(0)) || !java.util.Objects.equals(trace.boot,r.getString(1))
                    || !trace.issue.isEmpty() && !r.getString(2).isEmpty() && !trace.issue.equals(r.getString(2)))){
                traceAdmissionDropsR31.incrementAndGet();
                return true;
            }
        }
        if(!exists) {
            try(Cursor count=db.rawQuery("SELECT count(*) FROM r31_fetch_timing",null)){
                if(!count.moveToFirst())return false;
                long rows=count.getLong(0),now=System.currentTimeMillis();
                if(rows>=R341_TIMING_ARCHIVE_AT)
                    db.execSQL("UPDATE app_state SET state_value='0',updated_at=? WHERE state_key='r979_retention_due_at' AND state_value<>'0'",new Object[]{now});
                if(rows>=R31_TIMING_MAX_ROWS){
                    traceAdmissionDropsR31.incrementAndGet();
                    db.execSQL("INSERT OR IGNORE INTO app_state(state_key,state_value,updated_at) VALUES('r31_fetch_timing_dropped','0',?)",new Object[]{now});
                    db.execSQL("UPDATE app_state SET state_value=CAST(state_value AS INTEGER)+1,updated_at=? WHERE state_key='r31_fetch_timing_dropped'",new Object[]{now});
                    return true;
                }
            }
            Object[] args=new Object[21];
            args[0]=trace.id;
            args[1]=trace.boot;
            args[2]=trace.payload;
            for(int i=0;i<14;i++)args[i+3]=knownTimeR31(trace.clocks[i]);
            args[17]=trace.issue;
            args[18]=trace.accepted?1:0;
            args[19]=trace.truncated?1:0;
            args[20]="FIRST_SUCCESSFUL_INPUTSTREAM_READ; BODY_EOF_BEFORE_CLOSE; MONOTONIC_SAME_BOOT_ONLY; ZERO_IS_UNKNOWN";
            db.execSQL("INSERT INTO r31_fetch_timing VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",args);
        } else {
            db.execSQL("UPDATE r31_fetch_timing SET parse_wall_ms=coalesce(parse_wall_ms,?),parse_mono_ms=coalesce(parse_mono_ms,?),"
                    +"validated_wall_ms=coalesce(validated_wall_ms,?),validated_mono_ms=coalesce(validated_mono_ms,?),"
                    +"issue=CASE WHEN issue='' THEN ? ELSE issue END,accepted=max(accepted,?) WHERE request_id=? AND payload_hash=?",
                    new Object[]{knownTimeR31(trace.clocks[8]),knownTimeR31(trace.clocks[9]),knownTimeR31(trace.clocks[10]),
                            knownTimeR31(trace.clocks[11]),trace.issue,trace.accepted?1:0,trace.id,trace.payload});
        }
        try(Cursor r=db.rawQuery("SELECT boot_id,payload_hash,issue,accepted,body_truncated,request_wall_ms,request_mono_ms,"
                +"headers_wall_ms,headers_mono_ms,first_byte_wall_ms,first_byte_mono_ms,body_complete_wall_ms,body_complete_mono_ms,"
                +"parse_wall_ms,parse_mono_ms,validated_wall_ms,validated_mono_ms,finished_wall_ms,finished_mono_ms"
                +" FROM r31_fetch_timing WHERE request_id=?",new String[]{trace.id})){
            if(!r.moveToFirst() || !trace.payload.equals(r.getString(1)) || !java.util.Objects.equals(trace.boot,r.getString(0))
                    || !trace.issue.isEmpty() && !trace.issue.equals(r.getString(2)) || trace.accepted && r.getInt(3)!=1
                    || r.getInt(4)!=(trace.truncated?1:0))throw new IllegalStateException("R35_TIMING_RECEIPT_MISMATCH");
            for(int i=0;i<14;i++)if(trace.clocks[i]>0L && r.getLong(5+i)!=trace.clocks[i])
                throw new IllegalStateException("R35_TIMING_CLOCK_MISMATCH");
        }
        return true;
    }

    private FetchLedgerR925() {}

    static String endpoint(String raw) {
        try {
            URI u = new URI(raw == null ? "" : raw);
            String scheme = u.getScheme() == null ? "" : u.getScheme();
            String host = u.getHost() == null ? "" : u.getHost();
            return scheme + "://" + host + (u.getPort() < 0 ? "" : ":" + u.getPort())
                    + (u.getPath() == null ? "" : u.getPath());
        } catch (Exception invalid) {
            return "INVALID_ENDPOINT";
        }
    }

    static final int BEGIN_ATTEMPTS = 3; // Historical contract identifier; network admission no longer waits on these retries.
    private static final java.util.LinkedHashMap<String,PendingBeginR31> PENDING_BEGIN_R31=new java.util.LinkedHashMap<>();
    private static final java.util.LinkedHashMap<String,PendingResponseR31> PENDING_RESPONSE_R31=new java.util.LinkedHashMap<>();
    private static final AtomicLong requestReceiptDropsR31=new AtomicLong();
    private static final class PendingBeginR31 {
        final String id,verb,path,role;final long wall;
        final Object scope;
        PendingBeginR31(Object scope,String id,String verb,String path,String role,long wall){this.scope=scope;this.id=id;this.verb=verb;this.path=path;this.role=role;this.wall=wall;}
    }
    private static final class PendingResponseR31 {
        final String hash,status,boot,error;
        final long wall,mono;
        final int code;
        final Object[] binds;
        PendingResponseR31(String id,String hash,String status,String error,String boot,long wall,long mono,long elapsed,int code){
            this.hash=hash;this.status=status;this.code=code;
            this.wall=wall;this.mono=mono;this.boot=boot;this.error=error;
            this.binds=new Object[]{wall,wall,elapsed,code,hash,hash,status,error,CLOCK_EPOCH,SOURCE_EVENT_LABEL_VERSION,mono,boot,id};
        }
    }
    /** The first immutable observation is the only retry authority. No new
     * request, validation, first_available_at, draw or decision is synthesized. */
    private static final class ResponseRetry {
        final PendingBeginR31 begin;
        final PendingResponseR31 response;
        ResponseRetry(PendingBeginR31 begin,PendingResponseR31 response){this.begin=begin;this.response=response;}
        boolean pending(){
            synchronized(PENDING_BEGIN_R31){if(PENDING_BEGIN_R31.get(begin.id)!=begin)return false;}
            synchronized(PENDING_RESPONSE_R31){return PENDING_RESPONSE_R31.get(begin.id)==response;}
        }
        enum Result { GONE, DURABLE, CONFLICT }
        Result repair(SQLiteDatabase db){
            if(!pending())return Result.GONE;
            // A later owner may already have committed (or rejected) this ID.
            // Inspect before any mutation so a conflict cannot be "repaired".
            try(Cursor c=db.rawQuery("SELECT method,endpoint,request_at,request_role,payload_hash,"
                    +"response_hash FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?",
                    new String[]{begin.id})){
                if(c.moveToFirst() && (!begin.verb.equals(c.getString(0)) || !begin.path.equals(c.getString(1))
                        || begin.wall!=c.getLong(2) || !begin.role.equals(c.getString(3))
                        || !safe(c.getString(4)).isEmpty()&&!response.hash.equals(c.getString(4))
                        || !safe(c.getString(5)).isEmpty()&&!response.hash.equals(c.getString(5))))return Result.CONFLICT;
            }
            DurableHttpR344 row=ensureReceiptWithinR31(db,begin.id,false,begin,response);
            if(!response.hash.equals(row.responseHash) || !row.httpPresent || row.httpCode!=response.code
                    || response.wall!=row.receivedAt || row.receivedMono==null || response.mono!=row.receivedMono
                    || !response.boot.equals(row.boot) || !response.status.equals(row.status)
                    || !response.error.equals(row.error) || !CLOCK_EPOCH.equals(row.epoch)
                    || !SOURCE_EVENT_LABEL_VERSION.equals(row.label))
                throw new IllegalStateException("R35_HTTP_RETRY_RECEIPT_MISMATCH");
            return Result.DURABLE;
        }
        void acknowledge(){
            synchronized(PENDING_RESPONSE_R31){
                if(PENDING_RESPONSE_R31.get(begin.id)!=response)return;
                PENDING_RESPONSE_R31.remove(begin.id);
            }
            synchronized(PENDING_BEGIN_R31){
                if(PENDING_BEGIN_R31.get(begin.id)==begin)PENDING_BEGIN_R31.remove(begin.id);
            }
        }
    }
    public static String begin(final DbStore store,final String method,String url){
        if(store==null)return "";
        final String id=RuntimeObservabilityR925.PROCESS_ID+"-"+sequence.incrementAndGet();
        final PendingBeginR31 start=new PendingBeginR31(store.coordinatorR36().fetchTimingsR35.scope,id,safe(method).isEmpty()?"GET":safe(method),endpoint(url),com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30.requestRole().name(),TimeSourceR811.wallNowMs());
        synchronized(PENDING_BEGIN_R31){PENDING_BEGIN_R31.put(id,start);while(PENDING_BEGIN_R31.size()>128){PENDING_BEGIN_R31.remove(PENDING_BEGIN_R31.keySet().iterator().next());requestReceiptDropsR31.incrementAndGet();}}
        // The existing bounded writer may persist this attempt while HTTP proceeds. Canonical
        // draw binding still requires the exact durable request/payload before any draw commit.
        try{store.coordinatorR36().submitBackgroundWrite("R31_FETCH_BEGIN_ASYNC",db->insertBeginR31(db,start));}
        catch(RuntimeException unavailable){Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(unavailable);if(fatal!=null)throw fatal;traceDeferredR31.incrementAndGet();}
        return id;
    }
    private static void insertBeginR31(SQLiteDatabase db,PendingBeginR31 start){
        // If COMPLETE raced ahead of this asynchronous callback, even a BEFORE
        // INSERT trigger must not see a second attempt for the same request.
        db.execSQL("INSERT OR IGNORE INTO "+SchemaRevisionR925.TABLE_FETCH_LEDGER
                +"(request_id,method,endpoint,request_at,status,error_code,clock_epoch,label_version,request_role)"
                +" SELECT ?,?,?,?,?,?,?,?,? WHERE NOT EXISTS (SELECT 1 FROM "
                +SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?)",
                new Object[]{start.id,start.verb,start.path,start.wall,"REQUESTED","",CLOCK_EPOCH,
                        SOURCE_EVENT_LABEL_VERSION,start.role,start.id});
    }
    /** A single row image from the current transaction. Never cached across ingress stages. */
    private static final class DurableHttpR344 {
        final String hash, source, status, role, latestIssue, boot, responseHash, error;
        final String method, endpoint, provider, epoch, label;
        final long firstAvailable, requestAt, drawAt;
        final int httpCode;
        final boolean httpPresent;
        final long receivedAt;
        final Long receivedMono;

        private static long integer(Cursor row,int index) {
            return row.getType(index)==Cursor.FIELD_TYPE_INTEGER?row.getLong(index):Long.MIN_VALUE;
        }
        DurableHttpR344(Cursor row,boolean binding) {
            hash=row.getString(0);
            method=row.getString(1);
            endpoint=row.getString(2);
            requestAt=integer(row,3);
            long code=integer(row,5);
            httpPresent=code>=0L&&code<=999L;
            httpCode=httpPresent?(int)code:0;
            receivedAt=integer(row,6);
            role=row.getString(4);
            source=row.isNull(7)?"":row.getString(7);
            status=row.getString(8);
            latestIssue=row.getString(9);
            receivedMono=row.isNull(10)?null:integer(row,10);
            boot=row.getString(11);
            responseHash=binding?null:row.getString(12);
            firstAvailable=binding?0L:integer(row,13);
            error=binding?"":row.getString(14);
            provider=binding?null:row.getString(15);
            drawAt=binding?0L:integer(row,16);
            epoch=binding?null:row.getString(17);
            label=binding?null:row.getString(18);
        }
        boolean sameTransport(DurableHttpR344 other) {
            return requestAt==other.requestAt && receivedAt==other.receivedAt
                    && httpCode==other.httpCode && httpPresent==other.httpPresent
                    && hash.equals(other.hash) && hash.equals(other.responseHash)
                    && java.util.Objects.equals(method,other.method)
                    && java.util.Objects.equals(endpoint,other.endpoint)
                    && java.util.Objects.equals(role,other.role)
                    && java.util.Objects.equals(receivedMono,other.receivedMono)
                    && java.util.Objects.equals(boot,other.boot);
        }
    }
    private static DurableHttpR344 readReceiptR344(SQLiteDatabase db,String id,PendingBeginR31 start,
                                                   boolean binding) {
        String columns="SELECT payload_hash,method,endpoint,request_at,request_role,http_code,received_at";
        String from=" FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?";
        String required=columns+",source_line,status,latest_issue";
        String suffix=(binding?"":",response_hash,first_available_at,error_code,provider,draw_at,clock_epoch,label_version")+from;
        try {
            return readHttpRowR35(db,id,start,binding,required+",received_mono_ms,received_boot_id"+suffix);
        } catch (android.database.sqlite.SQLiteException unavailable) {
            // Pre-timeline stores can lack just the two optional monotonic fields. Never relax
            // the HTTP response, source or payload predicates, or invent a first observation.
            String error=safe(unavailable.getMessage());
            if (!error.startsWith("no such column: received_mono_ms")
                    && !error.startsWith("no such column: received_boot_id")) throw unavailable;
            return readHttpRowR35(db,id,start,binding,required+",NULL,NULL"+suffix);
        }
    }
    private static DurableHttpR344 readHttpRowR35(SQLiteDatabase db,String id,PendingBeginR31 start,
                                                 boolean binding,String select) {
        try(Cursor row=db.rawQuery(select,new String[]{id})){
            if(!row.moveToFirst()){
                if(start!=null)return null;
                throw new DatabaseCoordinator.SchemaPendingR31("R34_FETCH_BINDING","WAIT_DURABLE_BINDING:REQUEST_UNKNOWN");
            }
            if(start!=null && (!start.verb.equals(row.getString(1)) || !start.path.equals(row.getString(2))
                    || start.wall!=row.getLong(3) || !start.role.equals(row.getString(4))))
                throw new IllegalStateException("HTTP_REQUEST_IDENTITY_MISMATCH");
            return new DurableHttpR344(row,binding);
        }
    }
    private static DurableHttpR344 ensureReceiptWithinR31(SQLiteDatabase db,String id){
        return ensureReceiptWithinR31(db,id,false);
    }
    private static DurableHttpR344 ensureReceiptWithinR31(SQLiteDatabase db,String id,boolean binding){
        PendingBeginR31 start;PendingResponseR31 response;
        synchronized(PENDING_BEGIN_R31){start=PENDING_BEGIN_R31.get(id);}
        synchronized(PENDING_RESPONSE_R31){response=PENDING_RESPONSE_R31.get(id);}
        return ensureReceiptWithinR31(db,id,binding,start,response);
    }
    private static DurableHttpR344 ensureReceiptWithinR31(SQLiteDatabase db,String id,boolean binding,
                                                         PendingBeginR31 start,PendingResponseR31 response){
        DurableHttpR344 stored=readReceiptR344(db,id,start,binding);
        if(stored==null){
            // Only the retained original request can repair a missed asynchronous
            // BEGIN. Read its identity back in this same writer transaction.
            insertBeginR31(db,start);
            stored=readReceiptR344(db,id,start,binding);
            if(stored==null)throw new DatabaseCoordinator.SchemaPendingR31(
                    "R34_FETCH_BINDING","WAIT_DURABLE_BINDING:REQUEST_UNKNOWN");
        }
        // Validate a repeated response against the row which owns this request in the current transaction.
        if(response!=null)RawHttpIdentityR34.requireNoOverwrite(stored.hash,response.hash);
        if(response!=null && safe(stored.hash).isEmpty()){
            db.execSQL("UPDATE "+SchemaRevisionR925.TABLE_FETCH_LEDGER+" SET response_at=coalesce(response_at,?),received_at=CASE WHEN received_at>0 THEN received_at ELSE ? END,latency_ms=?,http_code=?,response_hash=?,payload_hash=?,status=?,error_code=?,clock_epoch=?,label_version=?,received_mono_ms=coalesce(received_mono_ms,?),received_boot_id=coalesce(received_boot_id,?) WHERE request_id=?",response.binds);
            stored=readReceiptR344(db,id,start,binding);
        }
        if(stored==null || stored.hash==null || !stored.hash.matches("[0-9a-f]{64}")
                || response!=null && !response.hash.equals(stored.hash))
            throw new DatabaseCoordinator.SchemaPendingR31("R34_FETCH_BINDING","WAIT_DURABLE_BINDING:RESPONSE_NOT_COMMITTED");
        return stored;
    }
    private static void receiptDurableR31(String id){synchronized(PENDING_BEGIN_R31){PENDING_BEGIN_R31.remove(id);}synchronized(PENDING_RESPONSE_R31){PENDING_RESPONSE_R31.remove(id);}}

    public static void complete(
            final DbStore store, final String id, final long elapsed, final ApiClient.RawHttpResult raw) {
        if (store == null || safe(id).length() == 0) return;
        final int httpCode = raw == null ? 0 : raw.httpCode;
        final boolean transportOk = raw != null && raw.ok;
        final String body = raw == null || raw.body == null ? "" : raw.body;
        final long receivedAt = raw!=null&&raw.bodyCompleteWallMs>0?raw.bodyCompleteWallMs:TimeSourceR811.wallNowMs();
        final long receivedMono=raw!=null&&raw.bodyCompleteMonoMs>0?raw.bodyCompleteMonoMs:android.os.SystemClock.elapsedRealtime();final String receivedBoot=com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30.bootId();
        final String payloadHash = RawHttpIdentityR34.payloadSha256(body);
        RoundHttpR344.record(id,httpCode,raw==null?0L:raw.bodyCompleteMonoMs,payloadHash);
        String rawReason = raw == null ? "TRANSPORT_NULL_RESULT" : safe(raw.errorMessage);
        if (rawReason.length() == 0) {
            rawReason = httpCode == 503 ? "HTTP_503" : "TRANSPORT_EXCEPTION";
        }
        final String transportReason = rawReason;
        final String status = transportOk
                ? "HTTP_OK_BODY_RECEIVED"
                : Batch2ContractCoreR926.classifyFetch(false, httpCode, false, transportReason);
        final String error = transportOk
                ? ""
                : status + (transportReason.length() == 0 ? "" : ":" + trim(transportReason, 160));
        PendingResponseR31 incoming=new PendingResponseR31(id,payloadHash,status,error,receivedBoot,receivedAt,receivedMono,Math.max(0,elapsed),httpCode);
        final PendingResponseR31 admitted;
        synchronized (PENDING_RESPONSE_R31) {
            PendingResponseR31 first = PENDING_RESPONSE_R31.get(id);
            if (first != null && (!first.hash.equals(payloadHash) || first.code != httpCode || !first.status.equals(status))) {
                lastWriteError = "COMPLETE:HTTP_PENDING_RESPONSE_IDENTITY_CONFLICT:" + id;
                return;
            }
            admitted=first==null?incoming:first;
            if (first == null) PENDING_RESPONSE_R31.put(id, admitted);
            while (PENDING_RESPONSE_R31.size() > 128) {
                PENDING_RESPONSE_R31.remove(PENDING_RESPONSE_R31.keySet().iterator().next());
                requestReceiptDropsR31.incrementAndGet();
            }
        }
        observeTransportR31(store,id,raw,payloadHash);
        try{
            RoundHttpR344.mark(id, "receiptSubmitMono");
            boolean saved=store.coordinatorR36().runAtomicWrite("R925_FETCH_COMPLETE",db->{
                RoundHttpR344.mark(id, "receiptEnterMono");
                ensureReceiptWithinR31(db,id);
                RoundHttpR344.mark(id, "receiptBodyEndMono");
            });
            RoundHttpR344.mark(id, "receiptReturnMono");
            if(saved){receiptDurableR31(id);lastWriteError="";return;}
            lastWriteError="COMPLETE:WRITE_REJECTED:"+rejectedR27(store,"COMPLETE");
        }catch(Throwable failure){
            Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(failure);
            if(fatal!=null)throw fatal;
            lastWriteError="COMPLETE:"+failure.getClass().getSimpleName();
        }
        discardConflictingResponseR344(store,id,admitted);
        store.coordinatorR36().fetchTimingsR35.refused(id,admitted);
    }

    private static void discardConflictingResponseR344(DbStore store,String id,PendingResponseR31 rejected){
        // A failed write can be retried. Only a different, durable original proves the pending body lost.
        try(Cursor row=store.readable().rawQuery("SELECT payload_hash FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER
                +" WHERE request_id=?",new String[]{id})){
            if(!row.moveToFirst())return;
            String original=row.getString(0);
            if(!Batch2ContractCoreR926.isSha256(original) || rejected.hash.equals(original))return;
            synchronized(PENDING_RESPONSE_R31){
                if(PENDING_RESPONSE_R31.get(id)!=rejected)return;
                PENDING_RESPONSE_R31.remove(id);
            }
            synchronized(TRANSPORT_R31){
                TransportTraceR31 trace=TRANSPORT_R31.get(id);
                if(trace!=null && trace.payload.equals(rejected.hash))TRANSPORT_R31.remove(id);
            }
            RoundHttpR344 owner = RoundHttpR344.OWNER.get();
            if (owner != null && owner.timings != null) {
                owner.timings.rejectOriginal(id, rejected.hash);
            }
        }catch(RuntimeException unavailable){
            Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(unavailable);
            if(fatal!=null)throw fatal;
            // Keep the pending original when the independent read does not establish a conflict.
        }
    }

    public static void payload(
            final DbStore store,
            final String id,
            final String source,
            final String issue,
            final boolean accepted,
            final String reason) {
        payload(store,id,source,issue,accepted,reason,null);
    }
    public static void payload(final DbStore store,final String id,final String source,final String issue,final boolean accepted,final String reason,final String observedDrawHash) {
        if (store == null || safe(id).length() == 0) return;
        final long validatedWall=TimeSourceR811.wallNowMs(),validatedMono=TimeSourceR811.monoNowMs();
        final String provider=safe(source),target=safe(issue),error=safe(reason);
        final boolean validTarget=TargetIssueResolver.isValid(target);
        final boolean originalIssueValid=validTarget && target.equals(issue);
        final String eventPrefix="game="+ReleaseManifestR926.GAME_CODE+"|issue="+target+"|provider="+provider
                +"|request_id="+safe(id)+"|payload_hash=";
        final String eventReason="|reason="+trim(reason,500);
        try {
            RoundHttpR344.mark(id, "payloadSubmitMono");
            boolean saved = store.coordinatorR36().runWrite(
                    "R925_FETCH_PAYLOAD",
                    new DatabaseCoordinator.WriteRunnable() {
                        @Override public void run(SQLiteDatabase db) {
                            RoundHttpR344.mark(id, "payloadEnterMono");
                            boolean owns = !db.inTransaction();
                            if (owns) db.beginTransaction();
                            try {
                            DurableHttpR344 receipt=ensureReceiptWithinR31(db,id);
                            String bodyHash=safe(receipt.hash);
                            if(!receipt.httpPresent||receipt.httpCode<200||receipt.httpCode>=300
                                    ||receipt.receivedAt<=0||!bodyHash.equals(receipt.responseHash))
                                throw new IllegalStateException("R35_HTTP_TRANSPORT_NOT_VERIFIED");
                            long receivedAt=receipt.receivedAt;
                            String status=accepted?"HTTP_PAYLOAD_ACCEPTED":
                                    Batch2ContractCoreR926.classifyFetch(true,receipt.httpCode,false,error);
                            if(!"HTTP_OK_BODY_RECEIVED".equals(receipt.status)){
                                // The first callback owns this request. A different issue,
                                // provider or outcome requires another original request.
                                if(!status.equals(receipt.status)||!provider.equals(receipt.source)
                                        ||!provider.equals(receipt.provider)
                                        ||!target.equals(receipt.latestIssue)
                                        ||!(accepted?"":error).equals(receipt.error)
                                        ||(accepted ? receipt.firstAvailable<=0 || receipt.firstAvailable>receivedAt
                                                    : receipt.firstAvailable!=0))
                                    throw new IllegalStateException("R35_HTTP_PAYLOAD_ALREADY_DECIDED");
                                if(owns)db.setTransactionSuccessful();
                                return;
                            }
                            long drawAt=validTarget?drawAt(db,target):0L;
                            long firstAvailableAt=accepted?(validTarget?firstAcceptedAvailability(db,target,bodyHash,receivedAt,receipt.role,provider)
                                    :Math.max(0L,receivedAt)):0L;

                            db.execSQL(
                                    "UPDATE " + SchemaRevisionR925.TABLE_FETCH_LEDGER
                                            + " SET source_line=?,provider=?,latest_issue=?,first_available_at=?,"
                                            + "received_at=?,draw_at=?,clock_epoch=?,label_version=?,status=?,error_code=?"
                                            + " WHERE request_id=?",
                                    new Object[] {provider, provider, target, firstAvailableAt,
                                            receivedAt, drawAt, CLOCK_EPOCH, SOURCE_EVENT_LABEL_VERSION, status,
                                            accepted ? "" : error, id});
                            // Even a successful UPDATE can be ignored or altered by a trigger.
                            // Publish only what another reader can recover after this write commits.
                            DurableHttpR344 applied=readReceiptR344(db,id,null,false);
                            if(!receipt.sameTransport(applied)||!provider.equals(applied.source)
                                    ||!provider.equals(applied.provider)||!target.equals(applied.latestIssue)
                                    ||firstAvailableAt!=applied.firstAvailable||drawAt!=applied.drawAt
                                    ||!CLOCK_EPOCH.equals(applied.epoch)||!SOURCE_EVENT_LABEL_VERSION.equals(applied.label)
                                    ||!status.equals(applied.status)||!(accepted?"":error).equals(applied.error))
                                throw new IllegalStateException("R35_HTTP_PAYLOAD_READBACK_MISMATCH");
                            if(originalIssueValid) appendIssueEventWithin(db, id, target, status, eventPrefix, eventReason,
                                    bodyHash, firstAvailableAt, receivedAt, drawAt);
                            // R30-B02-01 FIRST_OBSERVED: the issue is only known once this response is parsed, so the
                            // mark sits in this fetch-ledger callback (R925_FETCH_COMPLETE has the raw body only). Wall time
                            // is the first accepted availability; first writer wins on the timeline row.
                            if(accepted&&originalIssueValid&&observedDrawHash!=null)
                                observeOriginalDrawR35(db,id,issue,observedDrawHash,applied);
                            if (owns) db.setTransactionSuccessful();
                            } finally { if (owns) db.endTransaction(); }
                        }
                    });
            RoundHttpR344.mark(id, "payloadReturnMono");
            if(saved){
                receiptDurableR31(id);
                // Keep the validation clock, but never publish an accepted trace for
                // an invalid, rejected or rolled-back response update.
                observeStageAtR35(store,id,issue,accepted,false,validatedWall,validatedMono);
            }
            if (!saved) {
                lastWriteError = "PAYLOAD:WRITE_REJECTED:" + rejectedR27(store, "PAYLOAD");
                return;
            }

        } catch (Throwable failure) {
            lastWriteError = "PAYLOAD:" + failure.getClass().getSimpleName();
        }
    }

    public static int reconcileInterrupted(final DbStore store, final long olderThanMs) {
        if (store == null) return 0;
        final int[] changed = new int[] {0};
        final long cutoff = TimeSourceR811.wallNowMs() - Math.max(1000L, olderThanMs);
        try {
            boolean saved = store.coordinatorR36().runWrite(
                    "R925_FETCH_RECONCILE_INTERRUPTED",
                    new DatabaseCoordinator.WriteRunnable() {
                        @Override public void run(SQLiteDatabase db) {
                            android.content.ContentValues cv = new android.content.ContentValues();
                            cv.put("status", "PROCESS_INTERRUPTED");
                            cv.put("error_code", "PROCESS_DIED_BEFORE_RESPONSE_DURABLE");
                            changed[0] = db.update(
                                    SchemaRevisionR925.TABLE_FETCH_LEDGER, cv,
                                    "status='REQUESTED' AND request_at<?",
                                    new String[] {String.valueOf(cutoff)});
                        }
                    });
            if (!saved) lastWriteError = "RECONCILE:WRITE_REJECTED:" + rejectedR27(store, "RECONCILE");
        } catch (Throwable failure) {
            lastWriteError = "RECONCILE:" + failure.getClass().getSimpleName();
        }
        return changed[0];
    }

    /** R31-B03-C01#A2: the complete latency distribution of every retained fetch attempt (at most
     * R31_TIMING_MAX_ROWS), with its denominators and the worst 20 attempts with their outcome. Pure Java. */
    public static final class LatencyDistributionR31 {
        private LatencyDistributionR31() {}
        public static java.util.Map<String,Object> summarize(long[] latencyMs,String[] outcome){
            if(latencyMs==null||outcome==null||latencyMs.length!=outcome.length)throw new IllegalArgumentException("R31_FETCH_DISTRIBUTION_INPUT");
            int n=latencyMs.length;java.util.Map<String,Long> outcomes=new java.util.TreeMap<>();java.util.List<Integer> measured=new java.util.ArrayList<>();
            for(int i=0;i<n;i++){String o=outcome[i]==null||outcome[i].isEmpty()?"UNKNOWN":outcome[i];outcomes.merge(o.length()>64?o.substring(0,64):o,1L,Long::sum);if(latencyMs[i]>=0)measured.add(i);}
            measured.sort((a,b)->Long.compare(latencyMs[a],latencyMs[b]));
            java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();
            out.put("attempts",n);out.put("measured",measured.size());out.put("unmeasured",n-measured.size());out.put("outcomeCounts",outcomes);
            for(double q:new double[]{0.50,0.95,0.99}){String key="p"+(int)Math.round(q*100)+"Ms";
                if(measured.isEmpty())out.put(key,null);else{int rank=(int)Math.ceil(q*measured.size());out.put(key,latencyMs[measured.get(Math.max(0,rank-1))]);}}
            out.put("maxMs",measured.isEmpty()?null:latencyMs[measured.get(measured.size()-1)]);
            java.util.List<String> worst=new java.util.ArrayList<>();
            for(int i=measured.size()-1;i>=0&&worst.size()<20;i--){int at=measured.get(i);worst.add(latencyMs[at]+"ms|"+outcome[at]);}
            out.put("worst20",worst);
            out.put("denominator","ALL_RETAINED_ATTEMPTS_NOT_RECENT_WINDOW");
            return out;
        }
    }
    public static java.util.Map<String,Object> latencyDistributionR31(DbStore store){
        java.util.List<Long> latency=new java.util.ArrayList<>();java.util.List<String> outcome=new java.util.ArrayList<>();
        try(Cursor c=store.readable().rawQuery("SELECT latency_ms,status,error_code FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+" ORDER BY request_at DESC LIMIT "+R31_TIMING_MAX_ROWS,null)){
            while(c.moveToNext()){latency.add(c.isNull(0)?-1L:c.getLong(0));String status=c.isNull(1)?"UNKNOWN":c.getString(1),error=c.isNull(2)?"":c.getString(2);outcome.add(error.isEmpty()?status:status+":"+error);}
        }
        long[] values=new long[latency.size()];for(int i=0;i<values.length;i++)values[i]=latency.get(i);
        return LatencyDistributionR31.summarize(values,outcome.toArray(new String[0]));
    }

    private static String distributionTextR31(DbStore store){
        try{return String.valueOf(latencyDistributionR31(store));}
        catch(RuntimeException unavailable){return "UNKNOWN:"+unavailable.getClass().getSimpleName();}
    }
    public static String report(DbStore store, int limit) {
        reconcileInterruptedOnce(store);
        int capped = Math.max(1, Math.min(500, limit));
        String summary = RuntimeObservabilityR925.query(
                store,
                "SELECT status,COUNT(*) AS n,MAX(request_at) AS last_at FROM "
                        + SchemaRevisionR925.TABLE_FETCH_LEDGER
                        + " GROUP BY status ORDER BY n DESC,status",
                false);
        return "逐HTTP/SourceEvent账本｜传输/收到/业务接受/首次可用/开奖时间/时钟纪元分层；REQUESTED超时遗留会标记PROCESS_INTERRUPTED\n"
                + "写入异常=" + (lastWriteError.length() == 0 ? "无已知异常" : lastWriteError) + "\n"
                + "状态汇总\n" + summary
                + "全量延迟分布(分母=全部保留请求)=" + distributionTextR31(store) + "\n"
                + "最近请求\n"
                + RuntimeObservabilityR925.query(
                        store,
                        "SELECT request_id,method,endpoint,provider,request_at,received_at,first_available_at,"
                                + "draw_at,latency_ms,http_code,status,error_code,source_line,latest_issue,"
                                + "payload_hash,clock_epoch,label_version FROM "
                                + SchemaRevisionR925.TABLE_FETCH_LEDGER
                                + " ORDER BY request_at DESC LIMIT " + capped,
                        false);
    }

    // Shared by first-receipt lookup and the final B11 reader. SQLite numeric
    // affinity alone also admits fractional clocks and out-of-range status codes.
    static final String ACCEPTED_RECEIPT_R35 =
            " AND typeof(http_code)='integer' AND http_code BETWEEN 200 AND 299"
            + " AND typeof(received_at)='integer' AND received_at>0"
            + " AND typeof(first_available_at)='integer' AND first_available_at>0"
            + " AND first_available_at<=received_at AND typeof(draw_at)='integer' AND draw_at>=0"
            + " AND response_hash=payload_hash AND source_line=provider AND length(provider)>0"
            + " AND status IN ('HTTP_PAYLOAD_ACCEPTED','BUSINESS_ACCEPTED','ACCEPTED_DUPLICATE')";

    /**
     * Earliest availability is scoped to the payload, source and acquisition role.
     * Therefore a later correction with a different payload hash starts a new availability epoch
     * and can never inherit the earlier version's pre-draw timestamp. Legal duplicate receipts of
     * the exact same payload keep the original first availability.
     */
    private static long firstAcceptedAvailability(
            SQLiteDatabase db, String issue, String immutablePayloadHash, long currentReceivedAt,
            String role, String provider) {
        String target = safe(issue);
        String payload = safe(immutablePayloadHash);
        if (!Batch2ContractCoreR926.isSha256(payload))
            return Math.max(0L, currentReceivedAt);
        Cursor c = null;
        try {
            c = db.rawQuery(
                    "SELECT MIN(received_at) FROM " + SchemaRevisionR925.TABLE_FETCH_LEDGER
                            + " WHERE latest_issue=? AND payload_hash=? AND request_role=? AND provider=?"
                            + " AND first_available_at=received_at" + ACCEPTED_RECEIPT_R35,
                    new String[] {target, payload, safe(role), safe(provider)});
            if (c.moveToFirst() && !c.isNull(0) && c.getLong(0) > 0L)
                return Math.min(c.getLong(0), Math.max(0L, currentReceivedAt));
        } finally {
            if (c != null) c.close();
        }
        return Math.max(0L, currentReceivedAt);
    }

    private static long drawAt(SQLiteDatabase db, String issue) {
        String target = safe(issue);
        Cursor c = null;
        try {
            c = db.rawQuery(
                    "SELECT COALESCE(open_time,0) FROM " + DbHelper.TABLE_DRAWS
                            + " WHERE issue=? LIMIT 1",
                    new String[] {target});
            if (!c.moveToFirst()) return 0L;
            return ProviderFreshnessGateR3611.normalizeEpochMs(c.getLong(0));
        } finally {
            if (c != null) c.close();
        }
    }

    private static void reconcileInterruptedOnce(DbStore store) {
        if (store != null && interruptedReconciled.compareAndSet(false, true))
            reconcileInterrupted(store, INTERRUPTED_AFTER_MS);
    }

    private static void appendIssueEventWithin(
            SQLiteDatabase db, String requestId, String issue, String status, String eventPrefix, String eventReason,
            String payloadHash, long firstAvailableAt, long receivedAt, long drawAt) {
        String payload = eventPrefix + safe(payloadHash)
                + "|first_available_at=" + firstAvailableAt
                + "|received_at=" + receivedAt
                + "|draw_at=" + drawAt
                + "|clock_epoch=" + CLOCK_EPOCH
                + "|label_version=" + SOURCE_EVENT_LABEL_VERSION
                + "|status=" + safe(status)
                + eventReason;
        exactAppendR82(
                db,
                RuntimeEventLedgerR926.Event.of(
                        issue, "", "", "FETCH", safe(status),
                        RuntimeEventLedgerR926.RANK_ACCEPTED,
                        payload, "FetchLedgerR925",
                        "FETCH|" + safe(issue) + '|' + safe(requestId) + '|' + safe(status)));
    }

    private static final java.util.Map<Models.ApiResult,RawBindingR82> RAW_R82=
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Models.ApiResult,RawBindingR82>());
    private static final java.util.Map<Models.Draw,DrawBindingR82> DRAW_R82=
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Models.Draw,DrawBindingR82>());
    private static final class RawBindingR82 {
        final String request,payload;RawBindingR82(String r,String p){request=r;payload=p;}
    }
    private static final class DrawBindingR82 {
        final String request,payload,rawHash,fingerprint,source,issue,drawHash;final long drawAt,observedAt;
        final boolean restored;
        DrawBindingR82(String request,String payload,Models.Draw d,String rawHash,boolean restored){
            this.request=safe(request);this.payload=safe(payload);this.rawHash=rawHash;
            source=safe(d.sourceLine);issue=safe(d.issue);drawAt=d.openTime;observedAt=d.fetchTime;
            drawHash=DrawHashR36.sha256V2(d);fingerprint=drawFingerprintR82(d,rawHash);this.restored=restored;
        }
    }
    /** Only the exact successful raw transport object supplies its request identity. */
    static void bindRawResultR82(Models.ApiResult raw,String request) {
        if (raw == null || safe(request).isEmpty()) return;
        String hash = RawHttpIdentityR34.payloadSha256(raw.rawJson);
        synchronized (RAW_R82) {
            RawBindingR82 first = RAW_R82.get(raw);
            if (first == null) RAW_R82.put(raw, new RawBindingR82(request, hash));
            else if (!first.request.equals(request) || !first.payload.equals(hash))
                throw new IllegalStateException("HTTP_RAW_REQUEST_IDENTITY_CONFLICT");
        }
    }
    /** No SQL and no lookup by issue: bind the actual objects returned by ApiParser. */
    static void bindParsedResultR82(Models.ApiResult raw,Models.ApiResult parsed) {
        RawBindingR82 b=RAW_R82.get(raw);if(b==null||parsed==null)return;
        if(!b.payload.equals(RawHttpIdentityR34.payloadSha256(raw.rawJson)))throw new IllegalStateException("HTTP_RAW_BINDING_MUTATED");
        java.util.Set<Models.Draw> seen=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Models.Draw,Boolean>());
        if(parsed.latestDraw!=null)seen.add(parsed.latestDraw);
        if(parsed.history!=null)seen.addAll(parsed.history);if(parsed.draws!=null)seen.addAll(parsed.draws);
        java.util.Map<Models.Draw, DrawBindingR82> prepared = new java.util.IdentityHashMap<>();
        for (Models.Draw draw : seen) if (draw != null && draw.isValid())
            prepared.put(draw, new DrawBindingR82(b.request,b.payload,draw,V51ChecksumEngine.sha256(safe(draw.rawJson)),false));
        synchronized (DRAW_R82) {
            for (java.util.Map.Entry<Models.Draw, DrawBindingR82> item : prepared.entrySet()) {
                DrawBindingR82 first = DRAW_R82.get(item.getKey());
                DrawBindingR82 next = item.getValue();
                if (first != null && (!first.request.equals(next.request) || !first.payload.equals(next.payload)
                        || !first.fingerprint.equals(next.fingerprint)))
                    throw new IllegalStateException("HTTP_PARSED_DRAW_IDENTITY_CONFLICT");
            }
            prepared.forEach((draw, binding) -> DRAW_R82.putIfAbsent(draw, binding));
        }
        observeStageR31(null,b.request,parsed.latestDraw==null?"":parsed.latestDraw.issue,false,true);
    }
    public static boolean hasDrawBindingR82(Models.Draw draw){return draw!=null&&DRAW_R82.containsKey(draw);}

    static void copyBoundRoundClocks(Models.Draw draw, java.util.Map<String,Object> clocks) {
        DrawBindingR82 binding = DRAW_R82.get(draw);
        if (binding == null) return;
        clocks.put("requestId", binding.request);
        synchronized (TRANSPORT_R31) {
            TransportTraceR31 trace = TRANSPORT_R31.get(binding.request);
            if (trace == null || !trace.payload.equals(binding.payload)) return;
            if (trace.clocks[7] > 0) clocks.put("httpBodyCompleteMono", trace.clocks[7]);
            if (trace.clocks[9] > 0) clocks.put("decodedMono", trace.clocks[9]);
        }
    }

    static void observeDrawCommitReturnR341(Models.Draw draw, long wall, long elapsed) {
        DrawBindingR82 binding = DRAW_R82.get(draw);
        if (binding == null) return;
        com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30.observeDrawCommitReturnR341(
                binding.issue, binding.request, binding.drawHash, wall, elapsed);
    }
    public static String canonicalBindingSummaryR82(Models.Draw draw) {
        DrawBindingR82 b=DRAW_R82.get(draw);
        return b==null?"http_request_scope=LEGACY_UNKNOWN|request_id=LEGACY_UNKNOWN|http_payload_sha256=LEGACY_UNKNOWN":
                "http_request_scope=EXACT_REQUEST_BOUND_R82|request_id="+b.request+"|http_payload_sha256="+b.payload+"|draw_fingerprint="+b.fingerprint;
    }
    static String drawFingerprintR82(Models.Draw d,String rawHash) {
        return V51ChecksumEngine.sha256("REQUEST_DRAW_R82|"+safe(d.issue)+"|"+DrawHashR36.sha256V2(d)+"|"+safe(d.sourceLine)+"|"+d.openTime+"|"+d.fetchTime+"|"+rawHash);
    }
    private static DrawBindingR82 checkedBindingR82(SQLiteDatabase db,Models.Draw draw,IssueTimelineR30.Stage stage) {
        if(db==null||!db.inTransaction())throw new IllegalStateException("HTTP_CANONICAL_BINDING_TRANSACTION_REQUIRED");
        DrawBindingR82 b=unalteredBindingR35(draw);
        if(b==null)return null;
        // R34: COMPLETE/PAYLOAD can yield to a busy writer. The exact in-memory transport
        // receipt is persisted here inside the SAME transaction as the canonical draw.
        // No request is reconstructed from an issue, and no clock/hash is manufactured.
        DurableHttpR344 receipt=ensureReceiptWithinR31(db,b.request,true);
        requireAcceptedR35(b,receipt);
        timelineDrawR30(db,b,receipt,stage);
        return b;
    }
    private static DrawBindingR82 unalteredBindingR35(Models.Draw draw) {
        DrawBindingR82 b=DRAW_R82.get(draw);if(b==null)return null;
        String rawHash=V51ChecksumEngine.sha256(safe(draw.rawJson));
        if(!b.fingerprint.equals(drawFingerprintR82(draw,b.rawHash))||(!b.rawHash.equals(rawHash)&&!(b.restored&&safe(draw.rawJson).isEmpty())))
            throw new IllegalStateException("HTTP_DRAW_BINDING_MUTATED");
        if(b.request.isEmpty()||!b.payload.matches("[0-9a-f]{64}"))throw new IllegalStateException("HTTP_REQUEST_RECEIPT_NOT_DURABLE");
        return b;
    }

    private static void requireAcceptedR35(DrawBindingR82 b,DurableHttpR344 receipt) {
        if(!b.payload.equals(receipt.hash))throw new IllegalStateException("HTTP_REQUEST_PAYLOAD_IDENTITY_MISMATCH");
        if((!receipt.source.isEmpty()&&!receipt.source.equals(b.source))||!receipt.httpPresent
                ||receipt.httpCode<200||receipt.httpCode>=300||receipt.receivedAt<=0
                ||!("HTTP_PAYLOAD_ACCEPTED".equals(receipt.status)||"HTTP_OK_BODY_RECEIVED".equals(receipt.status)
                ||"BUSINESS_ACCEPTED".equals(receipt.status)||"ACCEPTED_DUPLICATE".equals(receipt.status)))
            throw new IllegalStateException("HTTP_REQUEST_NOT_ACCEPTED_SOURCE_RECEIPT");
    }

    // Use the authenticated post-update row, including the original (possibly absent) clock.
    private static void observeOriginalDrawR35(SQLiteDatabase db,String request,String issue,String hash,
                                               DurableHttpR344 receipt) {
        try {
            if (receipt.receivedMono==null || receipt.boot==null) return;
            IssueTimelineWriterR30.markEventAt(db,issue,roleForIssueR35(receipt,issue),IssueTimelineR30.EventKind.DRAW,
                    request,null,null,hash,IssueTimelineR30.Stage.FIRST_OBSERVED,receipt.receivedAt,
                    receipt.receivedMono,receipt.boot);
        } catch (RuntimeException unavailable) {
            android.util.Log.w("STARCORE_R30","original request clock unavailable: "+unavailable.getClass().getSimpleName());
        }
    }
    private static IssueTimelineR30.EventRole roleForIssueR35(DurableHttpR344 receipt,String issue) {
        if (!issue.equals(receipt.latestIssue)) return IssueTimelineR30.EventRole.BACKFILL;
        try { return IssueTimelineR30.EventRole.valueOf(receipt.role); }
        catch(RuntimeException unknown) { return IssueTimelineR30.EventRole.UNKNOWN; }
    }
    /** Reuse only the row just authenticated, including null boot/monotonic observations. */
    private static void timelineDrawR30(SQLiteDatabase db,DrawBindingR82 binding,DurableHttpR344 receipt,
                                        IssueTimelineR30.Stage stage) {
        try {
            IssueTimelineR30.EventRole role=roleForIssueR35(receipt,binding.issue);
            IssueTimelineWriterR30.markReceivedDrawR35(db,binding.issue,role,binding.request,binding.drawHash,
                    receipt.receivedAt,receipt.receivedMono,receipt.boot,stage);
        } catch(RuntimeException unavailable) {
            android.util.Log.w("STARCORE_R30","original request clock unavailable: "+unavailable.getClass().getSimpleName());
        }
    }
    private static String bindingJsonR82(DrawBindingR82 b,long row)throws org.json.JSONException {
        org.json.JSONObject o=new org.json.JSONObject();o.put("version","HTTP_CANONICAL_BINDING_R82_1");o.put("request_id",b.request);
        o.put("http_payload_sha256",b.payload);o.put("draw_raw_sha256",b.rawHash);o.put("draw_hash",b.drawHash);
        o.put("draw_fingerprint",b.fingerprint);o.put("issue",b.issue);o.put("source",b.source);o.put("draw_at",b.drawAt);o.put("draw_observed_at",b.observedAt);
        if(row>0)o.put("draw_rowid",row);return o.toString();
    }
    private static void exactAppendR82(SQLiteDatabase db,RuntimeEventLedgerR926.Event e) {
        RuntimeEventLedgerR926.appendWithinTransaction(db,e);
        if(!RuntimeEventLedgerR926.hasOriginalReceipt(db,e))
            throw new IllegalStateException("HTTP_BINDING_EVENT_IDEMPOTENCY_CONFLICT");
    }
    private static RuntimeEventLedgerR926.Event parsedReceiptR35(DrawBindingR82 b)
            throws org.json.JSONException {
        return RuntimeEventLedgerR926.Event.of(b.issue,b.fingerprint,b.request,"FETCH_BINDING_R82","PARSED_DRAW",RuntimeEventLedgerR926.RANK_REQUESTED,
                bindingJsonR82(b,0),"ApiClient.ApiParser","HTTP_DRAW_BOUND_R82|"+b.request+"|"+b.fingerprint);
    }

    private static RuntimeEventLedgerR926.Event canonicalReceiptR35(DrawBindingR82 b,long row)
            throws org.json.JSONException {
        return RuntimeEventLedgerR926.Event.of(b.issue,b.fingerprint,b.request,"FETCH_CANONICAL_BINDING_R82","DRAW_COMMIT_LINKED",RuntimeEventLedgerR926.RANK_ACCEPTED,
                bindingJsonR82(b,row),"DbStore.saveDraw/HistoryBatch","CANONICAL_REQUEST_LINK_R82|"+b.request+"|"+b.fingerprint);
    }

    /** Persisted even when a current draw is deferred by retention; rolled back with its owner TX. */
    public static void observeDrawWithinR82(SQLiteDatabase db,Models.Draw draw) {
        // R30-B02-01 VALIDATED: called first inside DbStore's R914_DRAW_SAVE_ATOMIC (and history batch) transaction,
        // after the draw passed normalization/validation and before its first INSERT. DbStore stays byte-identical
        // (main-chain red line, R27QualityTest.h15MainlineRedLines).
        DrawBindingR82 b=checkedBindingR82(db,draw,IssueTimelineR30.Stage.VALIDATED);if(b==null)return;
        try{exactAppendR82(db,parsedReceiptR35(b));}
        catch(org.json.JSONException invalid){throw new IllegalStateException("HTTP_BINDING_JSON",invalid);}
    }
    private static long canonicalRowId(SQLiteDatabase db,DrawBindingR82 b,Models.Draw draw){
        // This is a fresh read after INSERT, including all ten ordered values.
        // Older formats and mismatches still run the detailed compatibility
        // check below and keep its distinct conflict and missing-row errors.
        String sql="SELECT COALESCE((SELECT CASE WHEN draw_hash_v2=? COLLATE BINARY"
                +" AND draw_hash_version=CAST(? AS INTEGER)"
                +" AND n1=CAST(? AS INTEGER) AND n2=CAST(? AS INTEGER)"
                +" AND n3=CAST(? AS INTEGER) AND n4=CAST(? AS INTEGER)"
                +" AND n5=CAST(? AS INTEGER) AND n6=CAST(? AS INTEGER)"
                +" AND n7=CAST(? AS INTEGER) AND n8=CAST(? AS INTEGER)"
                +" AND n9=CAST(? AS INTEGER) AND n10=CAST(? AS INTEGER)"
                +" THEN rowid ELSE 0 END FROM draws WHERE issue=? LIMIT 1),0)";
        String[] args=new String[13];
        args[0]=DrawHashR36.sha256V2(draw);
        args[1]=Integer.toString(DrawHashR36.CURRENT_VERSION);
        for(int i=0;i<10;i++)args[i+2]=Integer.toString(draw.numbers[i]);
        args[12]=b.issue;
        long exact=android.database.DatabaseUtils.longForQuery(db,sql,args);
        if(exact>0)return exact;
        long row=0;try(Cursor c=db.rawQuery("SELECT rowid,draw_hash_v2,draw_hash_version,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws WHERE issue=?",new String[]{b.issue})){
            if(!c.moveToFirst()||!DrawHashR36.matchesPersisted(c.getString(1),c.getInt(2),draw))throw new IllegalStateException("HTTP_CANONICAL_DRAW_NOT_DURABLE");row=c.getLong(0);
            for(int i=0;i<10;i++)if(c.getInt(i+3)!=draw.numbers[i])throw new IllegalStateException("HTTP_CANONICAL_NUMBERS_CONFLICT");
        }
        return row;
    }

    /** Same transaction as draws/settlement enqueue and canonical acceptance event. */
    public static void canonicalDrawWithinR82(SQLiteDatabase db,Models.Draw draw) {
        // R30-B02-01 DRAW_COMMITTED: same transaction, called after the draw row is written (DbStore skips this call when
        // the draw is blocked/deferred); the commit follows the settlement enqueue and acceptance event in that body.
        DrawBindingR82 b=checkedBindingR82(db,draw,IssueTimelineR30.Stage.DRAW_COMMITTED);if(b==null)return;
        long row=canonicalRowId(db,b,draw);
        try{exactAppendR82(db,canonicalReceiptR35(b,row));}
        catch(org.json.JSONException invalid){throw new IllegalStateException("HTTP_CANONICAL_JSON",invalid);}
    }
    /**
     * A prior poll can have the same numbers even after this transaction rolled back.
     * Require both original R82 events, the HTTP source and the settlement handoff in
     * one SQLite statement. Never call ensureReceiptWithinR31 or fill a missing clock
     * during recovery. The rowid lookup supplies a hint for the original binding JSON.
     */
    static boolean committedPollR35(SQLiteDatabase db,Models.Draw draw) {
        if(db==null || db.inTransaction() || draw==null || draw.dirty!=0 || !draw.isValid())return false;
        DrawBindingR82 b=unalteredBindingR35(draw);
        if(b==null || b.restored)return false;
        long row=android.database.DatabaseUtils.longForQuery(db,
                "SELECT COALESCE((SELECT rowid FROM main.draws WHERE issue=?),0)",new String[]{b.issue});
        if(row<=0)return false;
        java.util.List<String> args=new java.util.ArrayList<>();
        java.util.Collections.addAll(args,Long.toString(row),b.issue,Long.toString(b.drawAt),b.drawHash,
                RuntimeSchemaR26.feedbackIdR35(b.issue),
                Long.toString(TargetIssueResolver.sequenceOrdinalSU1(b.issue)),
                b.drawHash,RuntimeSchemaR26.feedbackPayloadR35(draw),b.request);
        try {
            java.util.Collections.addAll(args,RuntimeEventLedgerR926.originalArgsR35(parsedReceiptR35(b)));
            java.util.Collections.addAll(args,RuntimeEventLedgerR926.originalArgsR35(canonicalReceiptR35(b,row)));
        } catch(org.json.JSONException invalid) {
            throw new IllegalStateException("HTTP_COMMIT_READBACK_BINDING_JSON",invalid);
        }
        String sql="SELECT h.payload_hash,h.method,h.endpoint,h.request_at,h.request_role,h.http_code,"
                +"h.received_at,h.source_line,h.status,h.latest_issue,NULL,NULL,"
                +"d.draw_hash_v2,d.draw_hash_version,t.draw_hash,"
                +"d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10"
                +" FROM main."+SchemaRevisionR925.TABLE_FETCH_LEDGER+" h"
                +" JOIN main.draws d ON d.rowid=? AND d.issue=? AND d.dirty=0 AND d.open_time=?"
                +" JOIN main."+DbHelper.TABLE_R811_DRAW_CANONICAL+" c ON c.target_issue=d.issue"
                +" AND c.status='CONFIRMED_CANONICAL_DRAW' AND c.canonical_draw_hash=?"
                +" JOIN main."+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=d.issue AND t.draw_issue=d.issue"
                +" JOIN main.r26_feedback f ON f.event_id=? AND f.issue_ordinal=? AND f.source_hash=? AND f.payload=?"
                +" WHERE h.request_id=? COLLATE BINARY AND ("+RuntimeEventLedgerR926.ORIGINAL_RECEIPT_R35+")=1"
                +" AND ("+RuntimeEventLedgerR926.ORIGINAL_RECEIPT_R35+")=1";
        try(Cursor r=db.rawQuery(sql,args.toArray(new String[0]))){
            if(!r.moveToFirst())return false;
            requireAcceptedR35(b,new DurableHttpR344(r,true));
            if(!DrawHashR36.matchesPersisted(r.getString(12),r.getInt(13),draw)
                    || r.isNull(14) || !SettlementTaskStoreR36.matchesTaskHash(r.getString(14),draw))return false;
            for(int i=0;i<10;i++)
                if(r.getType(15+i)!=Cursor.FIELD_TYPE_INTEGER || r.getLong(15+i)!=draw.numbers[i])return false;
            return !r.moveToNext();
        }
    }

    /** Restore only the exact immutable source tuple, never just a matching issue. */
    static void restoreDeferredDrawR82(SQLiteDatabase db,Models.Draw draw,String rawHash,String originalDrawHash) {
        if(!originalDrawHash.equals(DrawHashR36.sha256V2(draw)))throw new IllegalStateException("HTTP_DEFERRED_DRAW_HASH_MISMATCH");
        String fingerprint=drawFingerprintR82(draw,rawHash);
        try(Cursor c=db.rawQuery("SELECT attempt_id,payload_text FROM "+RuntimeEventLedgerR926.TABLE_EVENT+" WHERE target_issue=? AND epoch_id=? AND event_type='FETCH_BINDING_R82' AND stage='PARSED_DRAW' ORDER BY seq LIMIT 1",new String[]{draw.issue,fingerprint})){
            if(!c.moveToFirst())return; // Old rows stay explicitly unbound; no synthetic request is invented.
            org.json.JSONObject o=new org.json.JSONObject(c.getString(1));String request=c.getString(0);
            if(!"HTTP_CANONICAL_BINDING_R82_1".equals(o.getString("version"))||!safe(draw.issue).equals(o.getString("issue"))||draw.openTime!=o.getLong("draw_at")||draw.fetchTime!=o.getLong("draw_observed_at")||!request.equals(o.getString("request_id"))||!fingerprint.equals(o.getString("draw_fingerprint"))||!rawHash.equals(o.getString("draw_raw_sha256"))||!originalDrawHash.equals(o.getString("draw_hash"))||!safe(draw.sourceLine).equals(o.getString("source")))throw new IllegalStateException("HTTP_DEFERRED_BINDING_IDENTITY");
            DRAW_R82.put(draw,new DrawBindingR82(request,o.getString("http_payload_sha256"),draw,rawHash,true));
        }catch(org.json.JSONException invalid){throw new IllegalStateException("HTTP_DEFERRED_BINDING_JSON",invalid);}
    }

    private static String trim(String s, int max) {
        String x = safe(s);
        return x.length() <= max ? x : x.substring(0, max);
    }

    private static String safe(String s) { return s == null ? "" : s.trim(); }

public static String reportSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, com.ethk3.novaonepro.ReportReadContextCP4 store, int limit) {
        /* Snapshot diagnosis never reconciles live fetch rows. */
        int capped = Math.max(1, Math.min(500, limit));
        String summary = RuntimeObservabilityR925.querySnapshotCP4(report, 
                store,
                "SELECT status,COUNT(*) AS n,MAX(request_at) AS last_at FROM "
                        + SchemaRevisionR925.TABLE_FETCH_LEDGER
                        + " GROUP BY status ORDER BY n DESC,status",
                false);
        return "逐HTTP/SourceEvent账本｜传输/收到/业务接受/首次可用/开奖时间/时钟纪元分层；REQUESTED超时遗留会标记PROCESS_INTERRUPTED\n"
                + "写入异常=" + (report.observationString("fetchWriteError")) + "\n"
                + "状态汇总\n" + summary
                + "最近请求\n"
                + RuntimeObservabilityR925.querySnapshotCP4(report, 
                        store,
                        "SELECT request_id,method,endpoint,provider,request_at,received_at,first_available_at,"
                                + "draw_at,latency_ms,http_code,status,error_code,source_line,latest_issue,"
                                + "payload_hash,clock_epoch,label_version FROM "
                                + SchemaRevisionR925.TABLE_FETCH_LEDGER
                                + " ORDER BY request_at DESC LIMIT " + capped,
                        false);
    }

public static String reportWriteErrorObservationCP12(){return lastWriteError;}

    // R27-048: WRITE_REJECTED is split by cause (busy deadline / duplicate-or-conflict / maintenance / other) and
    // counted; the R27 health task persists the counts into r27_fetch_reject for the report FETCH chapter.
    private static final java.util.concurrent.ConcurrentHashMap<String, long[]> REJECTS_R27 = new java.util.concurrent.ConcurrentHashMap<>();
    private static String rejectedR27(DbStore store, String phase) {
        String error = "";
        try { error = store.coordinatorR36().snapshotB03().lastError; } catch (RuntimeException ignored) { }
        String cause = error.contains("CP3_DB_BUSY_DEADLINE") || error.contains("locked") || error.contains("BUSY") ? "BUSY_DEADLINE"
                : error.contains("UNIQUE") || error.contains("constraint") || error.contains("CONFLICT") ? "DUPLICATE_OR_CONFLICT"
                : error.contains("MAINTENANCE") ? "MAINTENANCE" : error.isEmpty() ? "UNKNOWN_NO_COORDINATOR_ERROR" : "OTHER";
        String key = phase + ":" + cause;
        long[] c = REJECTS_R27.computeIfAbsent(key, k -> new long[2]);
        synchronized (c) { c[0]++; c[1] = System.currentTimeMillis(); }
        return cause;
    }
    /** Snapshot of the counts since process start: reason → {count, lastAt}. */
    public static java.util.Map<String, long[]> rejectCountsR27() {
        java.util.Map<String, long[]> out = new java.util.TreeMap<>();
        for (java.util.Map.Entry<String, long[]> e : REJECTS_R27.entrySet()) synchronized (e.getValue()) { out.put(e.getKey(), e.getValue().clone()); }
        return out;
    }
}
