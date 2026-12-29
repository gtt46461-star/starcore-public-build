package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Research batch boundary. A batch's CAS, outputs and cursor are ONE transaction, including batches over 500
 * statements. Callers must prepare bounded slices before submitting; splitting a logical batch inside this queue
 * exposed partial model state and let a retry apply non-idempotent increments twice. R29-005's independent database
 * cutover is still pending: this correctness fix deliberately retains the existing writer and its pressure guard. */
public final class ResearchWriteQueueR27 {
    public static final int MAX_ROWS = 500; public static final long MAX_CHUNK_MS = 20, MAX_WAIT_MS = 200, DEADLINE_GUARD_MS = 5000;
    private final DbStore store; private volatile long nextDeadline;
    interface AtomicWriter { void write(String operation, Batch batch); }
    private final AtomicWriter writer;
    private final java.util.function.BooleanSupplier critical;
    private static final ThreadLocal<java.util.function.BooleanSupplier> SUBMIT_CANCELLED_R31=new ThreadLocal<>();
    private long hourStart, submits, longWaits, maxWait, requeues;

    public ResearchWriteQueueR27(DbStore store) {
        this.store = store; this.critical = ResearchWriteQueueR27::p0Writing;
        this.writer = (operation, batch) -> store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R27_"+operation), db -> { execute(db, batch, operation); return 0; });
    }
    // Same production submit path with a transactional test sink, without an Android process/DbStore.
    ResearchWriteQueueR27(AtomicWriter writer, java.util.function.BooleanSupplier critical) {
        this.store = null; this.writer = writer; this.critical = critical;
    }

    /** One prepared statement and its bind arguments. */
    public static final class Op {
        final String sql; final Object[] args;
        public Op(String sql,Object... args) {
            if(sql==null||sql.trim().isEmpty())throw new IllegalArgumentException("R31_SQL_REQUIRED");
            this.sql=sql;this.args=copyArgsR31(args);
        }
    }
    /** A batch built in memory; optional callback runs first inside the same transaction (fence checks, CAS). */
    public static final class Batch {
        int grantRowsR35; // bounded work in the original transaction callbacks
        public final List<Op> ops = new ArrayList<>(); public DatabaseCoordinator.WriteCallable<Integer> before, after;
        public Batch add(String sql, Object... args) { ops.add(new Op(sql, args)); return this; }
        public boolean isEmpty() { return ops.isEmpty() && before == null && after == null; }
        /** Compose preconditions; a later helper must not overwrite the original fence. */
        public Batch guardBefore(DatabaseCoordinator.WriteCallable<Integer> guard) {
            if(guard==null)throw new IllegalArgumentException("R30_BATCH_GUARD_REQUIRED");
            final DatabaseCoordinator.WriteCallable<Integer> prior=before;
            before=db->{if(prior!=null){Integer r=prior.call(db);if(r==null||r<0)return -1;}Integer result=guard.call(db);return result==null?-1:result;};return this;
        }
        public Batch guardAfter(DatabaseCoordinator.WriteCallable<Integer> guard) {
            if(guard==null)throw new IllegalArgumentException("R30_BATCH_GUARD_REQUIRED");
            final DatabaseCoordinator.WriteCallable<Integer> prior=after;
            after=db->{if(prior!=null){Integer r=prior.call(db);if(r==null||r<0)return -1;}Integer result=guard.call(db);return result==null?-1:result;};return this;
        }
        /** Recompute an existing receipt from its SQL and typed binds without registering a new
         * preparation, reserving a chunk or touching any execution counter on the current claim. */
        String receiptPayloadR35(String operation,String task,String input,long sequence,String version){
            return hashR31(operation,task,input,sequence,version,ops,before!=null,after!=null,false);
        }
        /** Snapshot once, before yielding. Guards must capture immutable owner-prepared inputs. */
        public ImmutableBatch prepareR31(String operation,String commitKey,String taskId,String ownerEpoch,
                long fence,String inputSnapshot,long chunkSeq,String operatorVersion) {
            return new ImmutableBatch(operation,commitKey,taskId,ownerEpoch,fence,inputSnapshot,chunkSeq,operatorVersion,this,false);
        }
        // Evolution may freeze a large logical envelope ahead of staging. No
        // writer, task queue lock or cursor is held here. Other callers keep
        // atomic preparation (including callers inside an existing write).
        ImmutableBatch prepareEvolutionR24(String operation,String commitKey,String taskId,String ownerEpoch,
                long fence,String inputSnapshot,long chunkSeq,String operatorVersion){
            return new ImmutableBatch(operation,commitKey,taskId,ownerEpoch,fence,inputSnapshot,chunkSeq,operatorVersion,this,true);
        }
    }

    public static final class ImmutableBatch {
        public final String operation,commitKey,payloadHash;
        public final DatabaseCoordinator.CommitIdentityR31 identityR31;
        public final int opCount;
        public final long bindBytes;
        public final boolean overInitialBudget,containsDdl;
        private final List<Op> ops;
        private final Map<Integer,ResearchStoreR30R1.PreparedObject> researchObjects = new java.util.HashMap<>();
        private final DatabaseCoordinator.WriteCallable<Integer> before,after;
        private ImmutableBatch(String operation,String key,String task,String owner,long fence,String input,long seq,String version,Batch batch,boolean mayYield) {
            if(operation==null||operation.isEmpty()||batch==null)throw new IllegalArgumentException("R31_PREPARED_BATCH_REQUIRED");
            this.operation=operation;commitKey=key;
            List<Op> copy=new ArrayList<>();long bytes=0;boolean ddl=false;
            for(Op op:batch.ops){
                if(mayYield&&(copy.size()&15)==0)CooperativeContinuationR26.poll();
                Op frozen=new Op(op.sql,op.args);copy.add(frozen);bytes+=bindBytesR31(frozen.args);ddl|=ddlR31(frozen.sql);}
            for(int i=0;i<copy.size();i++){
                if(mayYield&&(i&15)==0)CooperativeContinuationR26.poll();
                Op op=copy.get(i);
                ResearchStoreR30R1.PreparedObject object=ResearchStoreR30R1.PreparedObject.from(op.sql,op.args);
                if(object!=null)researchObjects.put(i,object);
            }
            ops=java.util.Collections.unmodifiableList(copy);before=batch.before;after=batch.after;opCount=copy.size();bindBytes=bytes;containsDdl=ddl;
            long cap=Math.min(262144L,Runtime.getRuntime().maxMemory()/512L);overInitialBudget=opCount>64||bindBytes>cap;
            payloadHash=hashR31(operation,task,input,seq,version,ops,before!=null,after!=null,mayYield);
            identityR31=new DatabaseCoordinator.CommitIdentityR31(key,payloadHash,task,owner,fence,input,seq,version);
            RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.currentClaimR30();
            if (claim!=null && claim.task.equals(task) && claim.owner.equals(owner) && claim.fence==fence
                    && key!=null && key.matches("[0-9a-f]{64}") && input!=null && input.matches("[0-9a-f]{64}"))
                claim.preparedR344.incrementAndGet();
        }
        public boolean isEmpty(){return ops.isEmpty()&&before==null&&after==null;}
        /** Copies on export as well: callers cannot mutate the published bind arrays. */
        public List<Op> operationsR31(){List<Op> copy=new ArrayList<>();for(Op op:ops)copy.add(new Op(op.sql,op.args));return java.util.Collections.unmodifiableList(copy);}
    }
    private static Object[] copyArgsR31(Object[] source) {
        if(source==null)return null;Object[] copy=source.clone();
        for(int i=0;i<copy.length;i++) {
            Object value=copy[i];if(value instanceof byte[])copy[i]=((byte[])value).clone();
            else if(value!=null&&!(value instanceof String||value instanceof Long||value instanceof Integer||value instanceof Short||value instanceof Byte||value instanceof Double||value instanceof Float||value instanceof Boolean))
                throw new IllegalArgumentException("R31_MUTABLE_BIND_ARGUMENT:"+value.getClass().getName());
        }
        return copy;
    }
    static long bindBytesR31(Object[] args) {
        long size=0;if(args!=null)for(Object arg:args){if(arg instanceof byte[])size+=((byte[])arg).length;else if(arg instanceof String)size+=((String)arg).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;else size+=8;}
        return size;
    }
    private static final java.util.regex.Pattern DDL_HEADER_R24=java.util.regex.Pattern.compile(
            "(?s)^(CREATE|ALTER|DROP|VACUUM|REINDEX|ATTACH|DETACH)\\b.*");
    private static boolean ddlR31(String sql) {
        // Prepared DML dominates staging. Do not uppercase its column names or payload expressions.
        if(sql.startsWith("INSERT ")||sql.startsWith("UPDATE ")||sql.startsWith("DELETE ")||sql.startsWith("REPLACE "))return false;
        String canonical=sql.trim().toUpperCase(java.util.Locale.ROOT);
        return DDL_HEADER_R24.matcher(canonical).matches()||canonical.startsWith("PRAGMA ");
    }
    private static String hashR31(String operation,String task,String input,long sequence,String version,List<Op> ops,boolean before,boolean after,boolean mayYield) {
        try {
            java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
            java.io.DataOutputStream out=new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.security.DigestOutputStream(new java.io.OutputStream(){
                @Override public void write(int value){}
                @Override public void write(byte[] bytes,int offset,int length){}
            },digest),8192));
            writeTextR31(out,"R31_IMMUTABLE_BATCH_V1");writeTextR31(out,operation);writeTextR31(out,task);writeTextR31(out,input);out.writeLong(sequence);writeTextR31(out,version);out.writeBoolean(before);out.writeBoolean(after);out.writeInt(ops.size());
            int index=0;
            for(Op op:ops){
                if(mayYield&&(index++&15)==0)CooperativeContinuationR26.poll();
                writeTextR31(out,op.sql);out.writeInt(op.args==null?-1:op.args.length);if(op.args!=null)for(Object arg:op.args){
                if(arg==null)out.writeByte(0);else if(arg instanceof byte[]){out.writeByte(1);byte[] data=(byte[])arg;out.writeInt(data.length);out.write(data);}
                else {out.writeByte(2);writeTextR31(out,arg.getClass().getName());writeTextR31(out,String.valueOf(arg));}
            }}
            out.close();return RecoverySourceR24.hex(digest.digest());
        }catch(java.io.IOException|java.security.NoSuchAlgorithmException unavailable){throw new IllegalStateException("R31_BATCH_HASH_FAILED",unavailable);}
    }
    private static void writeTextR31(java.io.DataOutputStream out,String value)throws java.io.IOException {
        byte[] bytes=value.getBytes(java.nio.charset.StandardCharsets.UTF_8);out.writeInt(bytes.length);out.write(bytes);
    }

    private static final java.util.Map<String,long[]> BATCH_INVENTORY_R31=new java.util.LinkedHashMap<>();
    private static synchronized void inventoryR31(String operation,int count,long bytes,boolean over,boolean legacy,boolean ddl) {
        String key=operation.length()>100?operation.substring(0,100):operation;
        if(!BATCH_INVENTORY_R31.containsKey(key)&&BATCH_INVENTORY_R31.size()>=256)key="__OTHER__";
        long[] row=BATCH_INVENTORY_R31.get(key);if(row==null){row=new long[6];BATCH_INVENTORY_R31.put(key,row);}
        row[0]++;row[1]=Math.max(row[1],count);row[2]=Math.max(row[2],bytes);if(over)row[3]++;if(legacy)row[4]++;if(ddl)row[5]++;
    }
    public static synchronized java.util.Map<String,Object> batchInventoryR31() {
        java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();
        for(java.util.Map.Entry<String,long[]> entry:BATCH_INVENTORY_R31.entrySet()){long[] row=entry.getValue();java.util.Map<String,Object> item=new java.util.LinkedHashMap<>();item.put("attempts",row[0]);item.put("maxOps",row[1]);item.put("maxBindBytes",row[2]);item.put("overInitialBudget",row[3]);item.put("legacyWithoutDurableIdentity",row[4]);item.put("runtimeDdlAttempts",row[5]);out.put(entry.getKey(),java.util.Collections.unmodifiableMap(item));}
        return java.util.Collections.unmodifiableMap(out);
    }

    public void setNextDeadline(long wallMs) { nextDeadline = wallMs; }
    public long nextDeadline() { return nextDeadline; }
    public boolean freezeWindow(long now) { long d = nextDeadline; return d > 0 && now < d && d - now < DEADLINE_GUARD_MS; }
    public static boolean p0Writing() { return SettlementExecutionGateR819.isActive() || RealtimePressureGateR811.hasActiveCriticalWork(); }

    /** Blocks the calling research thread for at most 200 ms per attempt; returns false if it had to re-queue
     * (the caller keeps the batch and retries on its next slice). */
    public boolean submit(String operation, Batch batch, java.util.function.BooleanSupplier cancelled) { return submit(operation, batch, cancelled, false); }

    /** @param freezeWrite the R27 live freeze itself: exempt from the deadline guard (it is the work the guard protects),
     *                     still yields to P0 settlement for at most 200 ms. */
    public boolean submit(String operation, Batch batch, java.util.function.BooleanSupplier cancelled, boolean freezeWrite) {
        if(batch==null||cancelled==null)throw new IllegalArgumentException("R31_BATCH_REQUIRED");
        if(batch.isEmpty())return true;
        // Compatibility sinks keep their original object contract. Production snapshots before the first wait.
        Batch frozen=batch;
        if(store!=null){frozen=new Batch();for(Op op:batch.ops)frozen.ops.add(new Op(op.sql,op.args));frozen.before=batch.before;frozen.after=batch.after;}
        final Batch prepared=frozen;long bytes=0;boolean ddl=false;for(Op op:prepared.ops){bytes+=bindBytesR31(op.args);ddl|=ddlR31(op.sql);}
        inventoryR31(operation,prepared.ops.size(),bytes,prepared.ops.size()>64||bytes>Math.min(262144L,Runtime.getRuntime().maxMemory()/512L),true,ddl);
        return submitAttemptR31(cancelled,freezeWrite,false,()->writer.write(operation,prepared));
    }
    public boolean submit(String operation,ImmutableBatch batch,java.util.function.BooleanSupplier cancelled) {
        return submit(operation,batch,cancelled,false);
    }
    public boolean submit(String operation,ImmutableBatch batch,java.util.function.BooleanSupplier cancelled,boolean freezeWrite) {
        return submit(operation,batch,cancelled,freezeWrite,null);
    }

    boolean submit(String operation,ImmutableBatch batch,java.util.function.BooleanSupplier cancelled,
                   boolean freezeWrite,DatabaseCoordinator.ReplayDatasetPhaseR344 phase) {
        if(batch==null||cancelled==null||!batch.operation.equals(operation))throw new IllegalArgumentException("R31_BATCH_OPERATION_MISMATCH");
        if(batch.isEmpty())return true;
        inventoryR31(operation,batch.opCount,batch.bindBytes,batch.overInitialBudget,false,batch.containsDdl);
        if(batch.containsDdl)throw new DatabaseCoordinator.WriteRejectedR31("DEPENDENCY","R27_"+operation,"SCHEMA_PENDING",DatabaseCoordinator.CommitOutcome.ROLLED_BACK,new IllegalStateException("R31_RUNTIME_DDL_REQUIRES_MIGRATION_OWNER"));
        if(store==null)throw new IllegalStateException("R31_DURABLE_BATCH_REQUIRES_DATABASE");
        if(phase!=null && (freezeWrite || !phase.operation.equals(operation)))
            throw new IllegalArgumentException("DATASET_SERVICE_PREPARED_PHASE_MISMATCH");
        // Inventory and snapshot work may have consumed this compute
        // slice. Stop only before taking a turn, starting a writer
        // deadline or entering a critical section. The existing writer
        // limits and exactly-once receipt still cover the entire attempt.
        if(!freezeWrite&&CooperativeContinuationR26.installed())CooperativeContinuationR26.poll();
        long attemptStarted=System.nanoTime();
        try (DatabaseCoordinator.ReplayDatasetTurnR344 turn=phase==null?null:
                DatabaseCoordinator.prepareReplayDatasetR344(phase,batch.identityR31)) {
            return submitAttemptR31(cancelled,freezeWrite,"HISTORY_IMPORT_R31".equals(operation),turn,()->{
                DatabaseCoordinator.WriteClass kind=freezeWrite?DatabaseCoordinator.WriteClass.LIVE_FREEZE:DatabaseCoordinator.WriteClass.RESEARCH_DATA;
                DatabaseCoordinator.WriteContext context=DatabaseCoordinator.WriteContext.of(kind,"R27_"+operation)
                        .withWorkload(batch.opCount,batch.bindBytes,batch.opCount,0,false);
                if(turn!=null)context=context.withPreparedReplayR344(turn);
                store.coordinatorForResearchR952().runIdempotentAtomicWriteR31(context,batch.identityR31,db->{
                    if(turn!=null){
                        RuntimeCoordinatorR26.Claim claim=RuntimeCoordinatorR26.currentClaimR30();
                        if(claim==null || !claim.task.equals(batch.identityR31.taskId)
                                || !claim.owner.equals(batch.identityR31.ownerEpoch) || claim.fence!=batch.identityR31.fence)
                            throw new ResearchStoreR30R1.StaleResearch();
                        RuntimeCoordinatorR26.requireFence(db,claim);
                    }
                    execute(db,batch,operation);
                    return 0;
                },0);
            });
        }catch(DatabaseCoordinator.WriteRejectedR31 rejected){
            if(phase!=null&&!freezeWrite&&ColdPinR24.prepare(rejected,cancelled)){
                stat((System.nanoTime()-attemptStarted)/1_000_000L,true);
                return false;
            }
            throw rejected;
        }
    }
    /** Bounded view scheduling metadata shares the existing deadline and cancellation gate. */
    void commitViewHints(ResearchPoolR27.Worker worker,RuntimeCoordinatorR26.Claim claim,
                         DatabaseCoordinator.WriteCallable<Integer> update) throws InterruptedException {
        for (;;) {
            if (worker.cancelled()) throw new InterruptedException("R27_CANCELLED");
            if (submitAttemptR31(worker::cancelled,false,false,()->
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                            RuntimeCoordinatorR26.controlContextR31("R27_VIEW_SCAN"),db->{
                                RuntimeCoordinatorR26.requireFence(db,claim);
                                return update.call(db);
                            }))) return;
            CooperativeContinuationR26.yieldPreparedWrite();
        }
    }
    private boolean submitAttemptR31(java.util.function.BooleanSupplier cancelled,boolean freezeWrite,
                                     boolean savedHistory,Runnable write) {
        return submitAttemptR31(cancelled,freezeWrite,savedHistory,null,write);
    }

    private boolean submitAttemptR31(java.util.function.BooleanSupplier cancelled,boolean freezeWrite,
                                     boolean savedHistory,DatabaseCoordinator.ReplayDatasetTurnR344 turn,Runnable write) {
        long start=System.nanoTime();
        while((critical.getAsBoolean() && !(savedHistory && !SettlementExecutionGateR819.isActive()
                && DatabaseCoordinator.researchDataDueR335()) && !(turn!=null && turn.due()))
                || (!freezeWrite&&freezeWindow(System.currentTimeMillis()))) {
            long waited=(System.nanoTime()-start)/1_000_000L;
            if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()){stat(waited,true);return false;}
            long remaining=MAX_WAIT_MS-waited;if(remaining<=0){stat(waited,true);return false;}
            try{Thread.sleep(Math.min(4L,remaining));}catch(InterruptedException interrupted){Thread.currentThread().interrupt();stat((System.nanoTime()-start)/1_000_000L,true);return false;}
        }
        long waited=(System.nanoTime()-start)/1_000_000L,remaining=MAX_WAIT_MS-waited;
        if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()||remaining<=0){stat(waited,true);return false;}
        try(DatabaseCoordinator.WriterDeadlineScopeCP3 deadline=store==null?null:DatabaseCoordinator.withWriterDeadlineCP3(TimeSourceR811.monoNowMs()+remaining)) {
            java.util.function.BooleanSupplier previous=SUBMIT_CANCELLED_R31.get();SUBMIT_CANCELLED_R31.set(cancelled);
            try{write.run();}finally{if(previous==null)SUBMIT_CANCELLED_R31.remove();else SUBMIT_CANCELLED_R31.set(previous);}
        }catch(IllegalStateException failure){
            // A prepared service turn must close before the potentially
            // cooperative decode. Its outer submit() handles that case.
            boolean warmed=turn==null&&!freezeWrite&&failure instanceof DatabaseCoordinator.WriteRejectedR31
                    &&ColdPinR24.prepare((DatabaseCoordinator.WriteRejectedR31)failure,cancelled);
            if(!warmed&&!writerBusy(failure))throw failure;
            stat((System.nanoTime()-start)/1_000_000L,true);
            return false;
        }
        // Successful transaction/hold time belongs to the coordinator ledger, not the gate-wait counter.
        stat(waited,false);return true;
    }

    /** In-memory counters from actual submit attempts; health flush keeps the existing durable hourly format. */
    public synchronized java.util.Map<String,Object> waitSnapshotR30(){
        java.util.Map<String,Object> out=new java.util.LinkedHashMap<>();out.put("hourStart",hourStart);out.put("submits",submits);out.put("rejectedOrRequeued",requeues);out.put("waitsAtLeast200ms",longWaits);out.put("maxObservedGateOrRejectedAttemptMs",maxWait);out.put("maxWaitAllowanceMs",MAX_WAIT_MS);return java.util.Collections.unmodifiableMap(out);
    }

    static void execute(SQLiteDatabase db, Batch batch, String operation) throws Exception {
        FirstBirthR24.execute(db,batch,operation);
    }
    static void executeLogicalR24(SQLiteDatabase db, Batch batch, String operation) throws Exception {
        if (!db.inTransaction()) throw new IllegalStateException("R29_BATCH_TRANSACTION_REQUIRED");
        checkCancelledR31();
        if (batch.before != null) require(batch.before.call(db), operation);
        CapabilityMeterR24.Research meter = execMeasuredR24(db,batch);
        // Any automatic task facts precede the original final deadline/source guard.
        meter.finish(db);
        ResearchStoreR30R1.afterOwnedArtifact(db,"R27_"+operation,RuntimeCoordinatorR26.currentClaimR30());
        if (batch.after != null) require(batch.after.call(db), operation);
        checkCancelledR31();
    }
    static void execute(SQLiteDatabase db,ImmutableBatch batch,String operation)throws Exception {
        if(!db.inTransaction())throw new IllegalStateException("R29_BATCH_TRANSACTION_REQUIRED");
        checkCancelledR31();
        if(batch.before!=null)require(batch.before.call(db),operation);
        RuntimeCoordinatorR26.Claim current=RuntimeCoordinatorR26.currentClaimR30();
        if(current!=null && current.task.equals(batch.identityR31.taskId) && current.fence==batch.identityR31.fence
                && current.owner.equals(batch.identityR31.ownerEpoch))current.admittedR344.incrementAndGet();
        List<ResearchStoreR30R1.PreparedObject> inserted=null;
        CapabilityMeterR24.Research meter=new CapabilityMeterR24.Research();
        for(int i=0;i<batch.ops.size();i++){
            Op op=batch.ops.get(i);
            meter.before(db,op);
            db.execSQL(op.sql,copyArgsR31(op.args));
            meter.changedRow(db,op);
            ResearchStoreR30R1.PreparedObject object=batch.researchObjects.get(i);
            if (object!=null && current!=null && android.database.DatabaseUtils.longForQuery(db,"SELECT changes()",null)==1) {
                if (inserted==null) inserted=new ArrayList<>();
                inserted.add(object);
            }
        }
        meter.finish(db);
        ResearchStoreR30R1.afterOwnedArtifact(db,"R27_"+operation,RuntimeCoordinatorR26.currentClaimR30());
        if(batch.after!=null)require(batch.after.call(db),operation);
        if (inserted!=null) for (ResearchStoreR30R1.PreparedObject object:inserted)
            ResearchStoreR30R1.recordOwnedArtifactR344(db,object,batch.identityR31,current);
        checkCancelledR31();
    }
    private static void checkCancelledR31()throws InterruptedException {
        java.util.function.BooleanSupplier cancelled=SUBMIT_CANCELLED_R31.get();
        if(Thread.currentThread().isInterrupted()||(cancelled!=null&&cancelled.getAsBoolean()))throw new InterruptedException("R27_CANCELLED");
    }
    private static void require(Integer ok, String operation) {
        if (ok != null && ok < 0) throw new IllegalStateException("R27_WRITE_PRECONDITION:" + operation);
    }

    /** Only retry a known rolled-back transaction or an unsubmitted lock wait. */
    static boolean writerBusy(Throwable failure) {
        if (failure instanceof DatabaseCoordinator.WriteRejectedR31) {
            DatabaseCoordinator.WriteRejectedR31 rejected = (DatabaseCoordinator.WriteRejectedR31) failure;
            if (rejected.commitOutcome != DatabaseCoordinator.CommitOutcome.ROLLED_BACK) return false;
            // Older persisted wrappers used DEPENDENCY; the current coordinator emits
            // RESOURCE_QUEUE for this exact, pre-transaction backlog admission hold.
            // Do not retry other resource failures, or an unproven commit outcome.
            if ("DEPENDENCY".equals(rejected.category) || "RESOURCE_QUEUE".equals(rejected.category)) {
                Throwable cause = rejected.getCause();
                return "ADMISSION".equals(rejected.phase) && cause != null
                        && "R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN".equals(cause.getMessage());
            }
        }
        String category = DatabaseCoordinator.failureCategoryR31(failure);
        return "LOCK_BUSY".equals(category) || "TEMP_TIMEOUT".equals(category);
    }

    private void stat(long waited,boolean requeued) {
        long[] prior=null;long hour=System.currentTimeMillis()/3_600_000L*3_600_000L;
        synchronized(this){
            if(hour!=hourStart){if(hourStart!=0)prior=new long[]{hourStart,submits,longWaits,maxWait,requeues};hourStart=hour;submits=longWaits=maxWait=requeues=0;}
            submits++;if(waited>=MAX_WAIT_MS)longWaits++;maxWait=Math.max(maxWait,waited);if(requeued)requeues++;
        }
        // No queue monitor is held across the sole writer or SQLite I/O.
        if(prior!=null)flushSnapshotR31(prior);
    }
    public void flush() {
        long[] snapshot;synchronized(this){snapshot=new long[]{hourStart,submits,longWaits,maxWait,requeues};}
        flushSnapshotR31(snapshot);
    }
    private void flushSnapshotR31(long[] snapshot) {
        if(snapshot[0]==0||store==null)return;
        try {
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.TELEMETRY,"R27_WRITE_WAIT"),db->{
                db.execSQL("INSERT OR IGNORE INTO r27_write_wait(hour_start) VALUES(?)",new Object[]{snapshot[0]});
                db.execSQL("UPDATE r27_write_wait SET submits=max(submits,?),waits_over_200ms=max(waits_over_200ms,?),max_wait_ms=max(max_wait_ms,?),requeues=max(requeues,?) WHERE hour_start=?",new Object[]{snapshot[1],snapshot[2],snapshot[3],snapshot[4],snapshot[0]});return 0;
            });
        }catch(RuntimeException failure){try{android.util.Log.w("STARCORE_R27","write-wait receipt deferred",failure);}catch(RuntimeException ignored){/* diagnostics do not change business commit */}}
    }

    private static CapabilityMeterR24.Research execMeasuredR24(SQLiteDatabase db,Batch b) {
        CapabilityMeterR24.Research meter=new CapabilityMeterR24.Research();
        for (Op op:b.ops) {
            meter.before(db,op);
            db.execSQL(op.sql,op.args);
            meter.changedRow(db,op);
        }
        return meter;
    }
    static void exec(SQLiteDatabase db, Batch b) { execMeasuredR24(db,b).finish(db); }
}
