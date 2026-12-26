package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.AtomicFile;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.ReportJobJournalCP12;
import com.ethk3.novaonepro.RuntimeFaultArchiveB01;
import com.ethk3.novaonepro.RuntimeFaultOriginalStoreR335;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Actual >200ms observations, persisted separately from the completed business transaction. */
public final class WriterHoldFaultsR31 {
    private WriterHoldFaultsR31() {}
    public static final int MAX_PENDING = 32;
    public static final int RESEARCH_BACKPRESSURE_AT = 24;
    private static final int DRAIN_ROWS = 4;
    private static final String OUTBOX_FORMAT = "R342_WRITER_FAULT_INFLIGHT_1";
    private static final long ENTRY_RESERVATION = 16 * 1024;
    private static final ArrayDeque<Event> PENDING = new ArrayDeque<>();
    private static final AtomicBoolean DRAINING = new AtomicBoolean();
    private static long observed, persisted, capacityLoss, drainFailures;
    private static long firstDroppedSequence, lastDroppedSequence, nextDrainElapsed;
    private static int consecutiveDrainFailures;
    private static String drainStatus = "IDLE";
    private static int durableInFlightRows;
    private static long claimedWallR35;
    private static int claimAttemptR35;
    private static Set<String> pinnedR35=Collections.emptySet();
    private static boolean diskClaimR35;
    private static boolean recoveredDifferentProcess;
    private static String durableInFlightHash, lastBatchReceipt, lastBatchPayload;
    private static int lastBatchRows;
    private static int admitting;
    private static long lastDrainWallR33,lastDrainMsR33;
    private static String lastFailure = "", lastOutcome = "NOT_RUN";
    private static long drainAttemptsR343, lastControlTickWallR343, phaseStartedNsR343;
    private static int attemptedRowsR343, readBackRowsR343;
    private static String drainPhaseR343 = "NOT_RUN", failurePhaseR343 = "", failureCategoryR343 = "";
    private static final LinkedHashMap<String,Long> phaseMsR343 = new LinkedHashMap<>();

    private static synchronized void beginDrainAttemptR343() {
        drainAttemptsR343++;
        attemptedRowsR343 = 0;
        readBackRowsR343 = 0;
        failurePhaseR343 = "";
        failureCategoryR343 = "";
        phaseMsR343.clear();
        drainPhaseR343 = "READ_OUTBOX";
        phaseStartedNsR343 = System.nanoTime();
    }

    private static synchronized void phaseR343(String next) {
        long now = System.nanoTime();
        if (phaseStartedNsR343 != 0L) {
            long elapsed = Math.max(0L, (now - phaseStartedNsR343) / 1_000_000L);
            Long previous = phaseMsR343.get(drainPhaseR343);
            phaseMsR343.put(drainPhaseR343, (previous == null ? 0L : previous) + elapsed);
        }
        drainPhaseR343 = next;
        phaseStartedNsR343 = now;
    }
    private static final String COLUMNS = "event_id,task_id,owner_epoch,fence,operation,phase,category,root_fingerprint,minute_bucket,cause_chain_json,stack,stack_hash,last_cause_chain_json,last_stack,last_stack_hash,commit_outcome,boot_id,first_wall_ms,last_wall_ms,first_elapsed_ms,last_elapsed_ms,occurrences,byte_count";

    private static final class Event {
        final String id, payload, task, owner, operation, outcome, boot, details, processSession;
        final Long fence;
        final long wall, elapsed, bytes;
        final MemoryBudgetR31.Lease memory;
        // Only an independently decoded .evt carries bytes. Never serialized,
        // retained on the pending queue, or reused across attempts.
        final byte[] decodedSpool;
        Event(String operation, boolean critical, long wait, long hold, boolean failed,
              DatabaseCoordinator.CommitOutcome outcome, long sequence, MemoryBudgetR31.Lease memory) {
            RuntimeCoordinatorR26.Claim claim = RuntimeCoordinatorR26.currentClaimR30();
            this.memory = memory;decodedSpool=null;
            this.operation = RuntimeFaultEvidenceR31.clean(operation, 128);
            task = claim == null ? "database-writer" : RuntimeFaultEvidenceR31.clean(claim.task, 128);
            owner = claim == null ? WriterHoldLedgerR30.PROCESS_SESSION : RuntimeFaultEvidenceR31.clean(claim.owner, 128);
            fence = claim == null ? null : claim.fence;
            this.outcome = outcome == null ? "UNKNOWN" : outcome.name();
            boot = RuntimeFaultEvidenceR31.clean(IssueTimelineWriterR30.bootId(), 128);
            processSession = WriterHoldLedgerR30.PROCESS_SESSION;
            wall = System.currentTimeMillis(); elapsed = android.os.SystemClock.elapsedRealtime();
            id = HashingSU1.fields("R31_WRITER_HOLD_OBSERVATION_V1", processSession,
                    Long.toString(sequence), task, owner, String.valueOf(fence), this.operation, Long.toString(elapsed));
            Map<String,Object> facts = new LinkedHashMap<>();
            facts.put("observation", "ACTUAL_WRITER_UNLOCKED_HOLD_OVER_200MS");
            facts.put("operation", this.operation); facts.put("critical", critical);
            facts.put("writerWaitMs", Math.max(0, wait)); facts.put("writerHoldMs", hold);
            facts.put("bodyReportedFailure", failed); facts.put("commitOutcome", this.outcome);
            facts.put("commitOutcomeSource", "DATABASE_COORDINATOR_ATTEMPT_STATE");
            facts.put("outcomeCapturedAt", "AFTER_UNLOCK_BEFORE_DIAGNOSTIC_CALLBACK");
            facts.put("sourceCommit", BuildConfig.SOURCE_COMMIT_R26);
            facts.put("rootCause", "UNKNOWN_NOT_INFERRED_FROM_DURATION");
            facts.put("beginSqlEndBreakdown", "NOT_MEASURED");
            facts.put("gcOrSchedulingAttribution", "NOT_MEASURED");
            facts.put("stackAvailability", "NOT_CAPTURED_NO_BUSINESS_THROWABLE");
            facts.put("captureSite", "DatabaseCoordinator.recordUnlockedWriterR30");
            facts.put("card", "R31-B02-C02");
            facts.put("next", "Inspect the operation SQL, writer timing and device resource evidence; do not repeat a committed business body.");
            details = JsonR27.write(facts);
            payload = HashingSU1.fields(id, details, this.outcome, boot, Long.toString(wall), Long.toString(elapsed));
            bytes = 2048L + 2L * details.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if (bytes > ENTRY_RESERVATION / 2) throw new IllegalStateException("R31_WRITER_HOLD_FAULT_ENVELOPE");
        }

        Event(Map<?, ?> row, String session) throws IOException {
            this(row,session,null);
        }
        Event(Map<?, ?> row, String session,byte[] spool) throws IOException {
            memory = null;decodedSpool=spool;
            processSession = session;
            id = (String) row.get("id");
            task = (String) row.get("task");
            owner = (String) row.get("owner");
            operation = (String) row.get("operation");
            outcome = (String) row.get("outcome");
            boot = (String) row.get("boot");
            details = (String) row.get("details");
            fence = row.get("fence") == null ? null : ((Number) row.get("fence")).longValue();
            wall = ((Number) row.get("wall")).longValue();
            elapsed = ((Number) row.get("elapsed")).longValue();
            bytes = 2048L + 2L * details.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            payload = HashingSU1.fields(id, details, outcome, boot, Long.toString(wall), Long.toString(elapsed));
            if (!ID_R24.matcher(id).matches() || bytes > ENTRY_RESERVATION / 2 || wall <= 0 || elapsed < 0
                    || !payload.equals(row.get("payload"))) throw new IOException("R342_FAULT_OUTBOX_EVENT_IDENTITY");
        }

        boolean sameOriginal(Event other){
            // payload alone does not bind the task, owner, fence or operation.
            return processSession.equals(other.processSession)&&outboxRow().equals(other.outboxRow());
        }
        Map<String, Object> outboxRow() {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", id); row.put("task", task); row.put("owner", owner);
            row.put("operation", operation); row.put("outcome", outcome); row.put("boot", boot);
            row.put("details", details); row.put("fence", fence); row.put("wall", wall);
            row.put("elapsed", elapsed); row.put("payload", payload);
            return row;
        }

        Object[] row() {
            String stack = "NOT_CAPTURED_NO_BUSINESS_THROWABLE", stackHash = StatsR27.sha256(stack);
            return new Object[] {id, task, owner, fence, operation, "WRITER_UNLOCKED", "WRITER_HOLD", id,
                    Math.floorDiv(wall, 60000L), details, stack, stackHash, details, stack, stackHash,
                    outcome, boot, wall, wall, elapsed, elapsed, 1, bytes};
        }
    }

    /** Called after unlocking. No SQL, executor, nested transaction or task-fault-budget update. */
    public static void observe(String operation, boolean critical, long wait, long hold,
                                            boolean failed, DatabaseCoordinator.CommitOutcome outcome) {
        if (hold <= 200 || "R31_WRITER_HOLD_FAULT".equals(operation)
                || RuntimeFaultOriginalStoreR335.OVERFLOW_OPERATION.equals(operation)) return;
        final long sequence;
        synchronized (WriterHoldFaultsR31.class) {
            sequence = ++observed;
            if (PENDING.size() + admitting >= MAX_PENDING) { recordDrop(sequence); lastFailure = "QUEUE_CAPACITY_LOSS"; return; }
            admitting++;
        }
        MemoryBudgetR31.Lease memory = null;
        boolean retained = false;
        try {
            MemoryBudgetR31.Admission admission = MemoryBudgetR31.processBudget().tryAcquire(
                    "writer-hold-fault-pending", MemoryBudgetR31.Kind.QUEUED, ENTRY_RESERVATION, () -> false);
            if (!admission.acquired()) {
                synchronized (WriterHoldFaultsR31.class) { lastFailure = "MEMORY_ADMISSION_LOSS:" + admission.reason; }
                return;
            }
            memory = admission.lease;
            Event event = new Event(operation, critical, wait, hold, failed, outcome, sequence, memory);
            synchronized (WriterHoldFaultsR31.class) { PENDING.addLast(event); }
            retained = true;
        } finally {
            synchronized (WriterHoldFaultsR31.class) { admitting--; if (!retained) recordDrop(sequence); }
            if (!retained && memory != null) memory.close();
        }
    }

    /** A failed business diagnostic never changes the outcome of the transaction that produced it. */
    public static void observe(android.content.Context app, String operation, boolean critical,
            long wait, long hold, boolean failed, DatabaseCoordinator.CommitOutcome outcome) {
        receiveR24(null,app,operation,critical,wait,hold,failed,outcome);
    }

    // One local queue per cooperative research call (at most one receipt
    // per bounded lock attempt). Capture clock, claim, outcome and order at
    // unlock. No shared executor, no handoff across threads or change of owner.
    public static final class AfterUnlockR24 {
        private final ArrayDeque<Runnable> writes=new ArrayDeque<>();
        public void capture(android.content.Context app,String operation,boolean critical,long wait,long hold,
                            boolean failed,DatabaseCoordinator.CommitOutcome outcome){
            receiveR24(this,app,operation,critical,wait,hold,failed,outcome);
        }
        void enqueue(Runnable persist){writes.addLast(persist);}
        public boolean pending(){return !writes.isEmpty();}
        public void flush(){
            if(writes.isEmpty())return;
            // The coordinator has already given back the lane, lock and
            // non-yieldable section. Cancellation must still attempt the
            // original write before this writer returns its commit outcome.
            try{CooperativeContinuationR26.poll();}
            finally{while(!writes.isEmpty())writes.removeFirst().run();}
        }
    }

    private static int spoolingR24;
    private static void receiveR24(AfterUnlockR24 after,android.content.Context app,String operation,
            boolean critical,long wait,long hold,boolean failed,DatabaseCoordinator.CommitOutcome outcome){
        if (hold <= 200 || "R31_WRITER_HOLD_FAULT".equals(operation)
                || RuntimeFaultOriginalStoreR335.OVERFLOW_OPERATION.equals(operation)) return;
        long sequence;
        synchronized (WriterHoldFaultsR31.class) { sequence = ++observed; }
        final Event event;
        try { event=new Event(operation, critical, wait, hold, failed, outcome, sequence, null); }
        catch(RuntimeException bad){unavailableR24(app,sequence,bad);return;}
        Runnable write=()->{
            try {DurableSpool.append(app,event);}
            catch(IOException | RuntimeException failure){unavailableR24(app,sequence,failure);}
            finally{if(after!=null)synchronized(WriterHoldFaultsR31.class){spoolingR24--;}}
        };
        if(after==null)write.run();
        else{
            after.enqueue(write);
            synchronized(WriterHoldFaultsR31.class){spoolingR24++;}
        }
    }

    private static void unavailableR24(android.content.Context app,long sequence,Exception failure){
        Error fatal = FailureDispositionR31.processFatalCause(failure);
        if (fatal != null) throw fatal;
        synchronized (WriterHoldFaultsR31.class) {
            recordDrop(sequence);
            lastFailure = "WRITER_SPOOL_UNAVAILABLE:" + RuntimeFaultEvidenceR31.clean(failure.getMessage(), 160);
        }
        DurableSpool.recordLoss(app, sequence);
    }

    /** The business writer has been released before these bounded, independent file operations. */
    private static final java.util.regex.Pattern SESSION_R24=java.util.regex.Pattern.compile("[a-f0-9-]{36}");
    private static final java.util.regex.Pattern ID_R24=java.util.regex.Pattern.compile("[a-f0-9]{64}");
    // Retain the exact V1 bytes. A formatter used to reparse the
    // pattern and locale on every append and readback under the file lock.
    static String eventFileNameR24(long wall,String id){
        if(wall<=0||id==null||!ID_R24.matcher(id).matches())throw new IllegalArgumentException("WRITER_SPOOL_NAME");
        String stamp=Long.toString(wall);
        return "0000000000000000000".substring(stamp.length())+stamp+"-"+id+".evt";
    }
    interface ReopenR24<T>{T read(File file)throws IOException;}
    static <T> String selectSessionPageR24(File[] files,List<T> batch,int maximum,
                                          ReopenR24<T> reader,java.util.function.Function<T,String> session){
        if(!batch.isEmpty()||maximum<1||maximum>DRAIN_ROWS)throw new IllegalArgumentException("WRITER_SPOOL_WINDOW");
        java.util.Arrays.sort(files,java.util.Comparator.comparing(File::getName));
        return collectPageR24(java.util.Arrays.asList(files).iterator(),batch,maximum,reader,session);
    }

    // An inventory is deliberately scoped to this one admission. Keep only the file names
    // until a record is actually examined. A new process may append at any time, so the
    // length after retirement still comes from a fresh scan under the original file lock.
    static String[] eventNamesR24(File directory) throws IOException {
        String[] names=directory.list((dir,name)->name.endsWith(".evt"));
        if(names==null)throw new IOException("WRITER_SPOOL_DIRECTORY_READ");
        if(names.length>DurableSpool.MAX_FILES)throw new IOException("WRITER_SPOOL_UNEXPECTED_COUNT");
        return names;
    }
    static <T> String selectNamesR24(File directory,String[] names,List<T> batch,int maximum,
                                     ReopenR24<T> reader,java.util.function.Function<T,String> session){
        if(!batch.isEmpty()||maximum<1||maximum>DRAIN_ROWS)throw new IllegalArgumentException("WRITER_SPOOL_WINDOW");
        // Heapify once, then construct File objects only for the shortest ordered prefix
        // required by this session. In particular, never call File.getName() in a comparator
        // for every pair in a directory of 2,048 records.
        java.util.PriorityQueue<String> pending=new java.util.PriorityQueue<>(java.util.Arrays.asList(names));
        return collectPageR24(new java.util.Iterator<File>(){
            public boolean hasNext(){return !pending.isEmpty();}
            public File next(){return new File(directory,pending.remove());}
        },batch,maximum,reader,session);
    }
    private static <T> String collectPageR24(java.util.Iterator<File> files,List<T> batch,int maximum,
                                              ReopenR24<T> reader,java.util.function.Function<T,String> session){
        String damaged="";
        while(files.hasNext()){
            File file=files.next();
            T event;
            try{event=reader.read(file);}
            catch(IOException bad){
                damaged=file.getName()+":"+bad.getMessage();
                continue;
            }
            // Each Health receipt belongs to one process. Leave the first
            // event from the next process on disk to lead the following page.
            if(!batch.isEmpty()&&!session.apply(batch.get(0)).equals(session.apply(event)))break;
            batch.add(event);
            if(batch.size()==maximum)break;
        }
        return damaged;
    }

    // Check every byte of the new envelope while still under the spool lock.
    // Page recovery and preexisting files still require the independent V1 decoder.
    static void verifyWrittenR24(java.io.InputStream in, byte[] wire) throws IOException {
        if (wire.length == 0 || wire.length > DurableSpool.MAX_EVENT_BYTES)
            throw new IOException("WRITER_SPOOL_EVENT_BOUND");
        byte[] actual = new byte[wire.length];
        int offset = 0;
        while (offset < actual.length) {
            int read = in.read(actual, offset, actual.length - offset);
            if (read <= 0) throw new IOException("WRITER_SPOOL_READBACK");
            offset += read;
        }
        if (in.read() != -1 || !java.util.Arrays.equals(actual, wire))
            throw new IOException("WRITER_SPOOL_READBACK");
    }

    private static final class DurableSpool {
        static final int MAX_FILES = 2048;
        static final int MAX_EVENT_BYTES = 8192;
        private static final int LOSS_BLOCK = 16384;
        static volatile int pending;
        static volatile long oldestWall;

        static void inventory(String[] files) {
            String first=null;
            for(String name:files)
                if(name.length()==88 && name.charAt(19)=='-' && (first==null || name.compareTo(first)<0))first=name;
            long wall=0;
            if(first!=null)try {wall=Long.parseLong(first.substring(0,19));}
            catch(NumberFormatException invalid){spoolReadFailure="WRITER_SPOOL_INVALID_TIMESTAMP";}
            oldestWall=wall;
            pending=files.length;
        }
        static volatile long durableLoss;
        static volatile String lossState = "NOT_READ";
        static volatile String lossIntervals = "[]";
        static volatile String spoolReadFailure = "";

        static File root(android.content.Context app) {
            return new File(app.getNoBackupFilesDir(), "r344-writer-fault-spool");
        }
        static String name(Event event) {
            return eventFileNameR24(event.wall,event.id);
        }
        static Event reopen(File file) throws IOException {
            try {
                String text=ReportJobJournalCP12.readAtomic(file,MAX_EVENT_BYTES);
                Map<?,?> envelope=(Map<?,?>)JsonR27.parse(text);
                String session = (String) envelope.get("session");
                if (session == null || !SESSION_R24.matcher(session).matches()) throw new IOException("WRITER_SPOOL_SESSION");
                String body = (String) envelope.get("body");
                if (!HashingSU1.fields(session, body).equals(envelope.get("sha256"))) throw new IOException("WRITER_SPOOL_HASH");
                byte[] wire=text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(wire.length==0||wire.length>MAX_EVENT_BYTES)throw new IOException("WRITER_SPOOL_EVENT_BOUND");
                Event event = new Event((Map<?,?>) JsonR27.parse(body), session,wire);
                if (!file.getName().equals(name(event))) throw new IOException("WRITER_SPOOL_NAME");
                return event;
            } catch (RuntimeException malformed) { throw new IOException("WRITER_SPOOL_FORMAT", malformed); }
        }
        static synchronized void append(android.content.Context app, Event event) throws IOException {
            File dir = root(app);
            if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("WRITER_SPOOL_DIRECTORY");
            try (java.io.RandomAccessFile gate = new java.io.RandomAccessFile(new File(dir, "writer.lock"), "rw");
                 java.nio.channels.FileLock ignored = gate.getChannel().lock()) {
                File file = new File(dir, name(event));
                String[] names=eventNamesR24(dir);
                inventory(names);
                int count=names.length;
                if (!file.exists()) {
                    if (count >= MAX_FILES || new android.os.StatFs(dir.getPath()).getAvailableBytes() < 4L * 1024 * 1024)
                        throw new IOException("WRITER_SPOOL_BUDGET");
                    String body = JsonR27.write(event.outboxRow());
                    Map<String,Object> envelope = new LinkedHashMap<>();
                    envelope.put("session", event.processSession);
                    envelope.put("body", body);
                    envelope.put("sha256", HashingSU1.fields(event.processSession, body));
                    String wire = JsonR27.write(envelope);
                    byte[] encoded = wire.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    if (encoded.length > MAX_EVENT_BYTES) throw new IOException("WRITER_SPOOL_EVENT_BOUND");
                    if (!SESSION_R24.matcher(event.processSession).matches()) throw new IOException("WRITER_SPOOL_SESSION");
                    ReportJobJournalCP12.writeAtomic(file, wire);
                    try (java.io.InputStream readback = new android.util.AtomicFile(file).openRead()) {
                        verifyWrittenR24(readback, encoded);
                    }
                    count++;
                } else if (!reopen(file).sameOriginal(event)) throw new IOException("WRITER_SPOOL_READBACK");
                if(oldestWall==0 || event.wall<oldestWall)oldestWall=event.wall;
                pending = count;
            }
        }

        static synchronized void page(android.content.Context app, List<Event> batch, int maximum) throws IOException {
            File dir = root(app);
            if (!dir.exists()) { inventory(new String[0]); return; }
            String[] files=eventNamesR24(dir);
            inventory(files);
            spoolReadFailure=selectNamesR24(dir,files,batch,maximum,DurableSpool::reopen,e->e.processSession);
        }

        private static void compareFile(File file,byte[] witness)throws IOException{
            try(java.io.InputStream in=new AtomicFile(file).openRead()){
                verifyWrittenR24(in,witness);
            }
        }
        static synchronized Map<String,byte[]> verified(android.content.Context app,List<Event> batch)throws IOException{
            // At most DRAIN_ROWS * MAX_EVENT_BYTES for this attempt. A new
            // attempt always starts with the independent V1 decoder again.
            Map<String,byte[]> checked=new LinkedHashMap<>();
            File dir=root(app);
            for(Event event:batch){
                File file=new File(dir,name(event));
                byte[] witness=event.decodedSpool;
                if(witness!=null)compareFile(file,witness);
                else{
                    if(!file.exists())continue;
                    Event disk=reopen(file);
                    if(!disk.sameOriginal(event))throw new IOException("WRITER_SPOOL_RECEIPT_PAYLOAD");
                    witness=disk.decodedSpool;
                }
                if(checked.put(event.id,witness)!=null)throw new IOException("WRITER_SPOOL_DUPLICATE");
            }
            return checked;
        }

        static synchronized void retire(android.content.Context app,List<Event> batch,
                                        Map<String,byte[]> verified)throws IOException{
            if(verified.isEmpty())return;
            File dir=root(app);
            try(java.io.RandomAccessFile gate=new java.io.RandomAccessFile(new File(dir,"writer.lock"),"rw");
                java.nio.channels.FileLock ignored=gate.getChannel().lock()){
                // Re-read every byte under the writer lock before removing
                // the first event. A changed final event protects the page.
                List<File> ready=new ArrayList<>(DRAIN_ROWS);
                for(Event event:batch){
                    byte[] wire=verified.get(event.id);
                    if(wire==null)continue;
                    File file=new File(dir,name(event));
                    compareFile(file,wire);
                    ready.add(file);
                }
                if(ready.size()!=verified.size())throw new IOException("WRITER_SPOOL_PAGE_CHANGED");
                for(File file:ready)if(!file.delete())throw new IOException("WRITER_SPOOL_RETIRE");
                inventory(eventNamesR24(dir));
            }
        }

        // Alternating fixed slots permit an in-place loss receipt when new staging files cannot be allocated.
        // A torn slot has no authority over its intact predecessor.
        static synchronized void loss(android.content.Context app, long sequence) throws Exception {
            File receipt = new File(app.getNoBackupFilesDir(), "r344-writer-fault-loss.bin");
            try (java.io.RandomAccessFile file = new java.io.RandomAccessFile(receipt,"rw");
                 java.nio.channels.FileLock ignored = file.getChannel().lock()) {
                if (file.length() == 0) { file.write(new byte[2 * LOSS_BLOCK]); file.getFD().sync(); }
                if (file.length() != 2 * LOSS_BLOCK) throw new IOException("WRITER_LOSS_LENGTH");
                org.json.JSONObject prior = null;
                boolean occupied = false;
                for (int slot = 0; slot < 2; slot++) {
                    file.seek((long)slot * LOSS_BLOCK);
                    int length = file.readInt();
                    if (length == 0) continue;
                    occupied = true;
                    if (length < 1 || length > LOSS_BLOCK - 68) continue;
                    byte[] expected = new byte[64], data = new byte[length];
                    file.readFully(expected); file.readFully(data);
                    String wire = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                    if (!StatsR27.sha256(wire).equals(new String(expected, java.nio.charset.StandardCharsets.US_ASCII))) continue;
                    org.json.JSONObject value = new org.json.JSONObject(wire);
                    if (prior == null || prior.getLong("revision") < value.getLong("revision")) prior = value;
                }
                if (prior == null && occupied) throw new IOException("WRITER_LOSS_RECEIPT_UNREADABLE");
                if (prior == null) prior = new org.json.JSONObject().put("revision",0L).put("count",0L)
                        .put("olderIntervals",0L).put("ranges",new org.json.JSONArray());
                org.json.JSONArray ranges = prior.getJSONArray("ranges");
                if (sequence > 0) {
                    String session = WriterHoldLedgerR30.PROCESS_SESSION;
                    org.json.JSONObject last = ranges.optJSONObject(ranges.length()-1);
                    if (last != null && session.equals(last.getString("session")) && last.getLong("last")+1 == sequence) {
                        last.put("last", sequence);
                    } else {
                        if (ranges.length() == 64) {
                            Object first = ranges.remove(0);
                            prior.put("olderIntervals",prior.getLong("olderIntervals")+1)
                                 .put("olderDigest",HashingSU1.fields(prior.optString("olderDigest"),first.toString()));
                        }
                        ranges.put(new org.json.JSONObject().put("session",session).put("first",sequence).put("last",sequence));
                    }
                    long revision = prior.getLong("revision")+1;
                    prior.put("revision",revision).put("count",prior.getLong("count")+1);
                    String wire = prior.toString();
                    byte[] data = wire.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    if (data.length > LOSS_BLOCK-68) throw new IOException("WRITER_LOSS_SLOT_BOUND");
                    file.seek((revision & 1L)*LOSS_BLOCK);
                    file.writeInt(data.length);
                    file.write(StatsR27.sha256(wire).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                    file.write(data); file.getFD().sync();
                }
                durableLoss = prior.getLong("count");
                lossIntervals = ranges.toString();
                lossState = prior.getLong("olderIntervals") == 0 ? "EXACT_RETAINED_RANGES" : "OLDER_RANGES_HASH_SUMMARIZED";
            }
        }
        static void recordLoss(android.content.Context app,long sequence) {
            try { loss(app,sequence); }
            catch (Exception failure) { lossState = "INCOMPLETE_UNWRITABLE_LOSS_RECEIPT"; }
        }
    }

    public static void restoreSpool(android.content.Context app) {
        DurableSpool.recordLoss(app, 0);
        try {
            File directory = DurableSpool.root(app);
            synchronized (DurableSpool.class) {
                DurableSpool.inventory(directory.exists()?eventNamesR24(directory):new String[0]);
            }
        }
        catch (IOException failure) { DurableSpool.lossState = "INCOMPLETE_SPOOL_DIRECTORY"; }
    }

    private static void recordDrop(long sequence) {
        if (capacityLoss++ == 0) firstDroppedSequence = sequence;
        firstDroppedSequence = Math.min(firstDroppedSequence, sequence);
        lastDroppedSequence = Math.max(lastDroppedSequence, sequence);
    }

    private static final java.util.Map<SQLiteDatabase,String> VERIFIED_SCHEMA =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static long schemaCookie(SQLiteDatabase db) {
        try(Cursor row=db.rawQuery("PRAGMA main.schema_version",null)){
            if(!row.moveToFirst())throw new IllegalStateException("R35_FAULT_SCHEMA_UNREADABLE");
            return row.getLong(0);
        }
    }

    private static void requireReady(SQLiteDatabase db) {
        String database=com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(db);
        long cookie=schemaCookie(db);
        String stamp=database+"|"+cookie;
        if(stamp.equals(VERIFIED_SCHEMA.get(db)))return;
        DatabaseCoordinator.requireSchemaObjectsR31(db, "R31_WRITER_HOLD_FAULT",
                new String[][] {{"r31_runtime_fault", COLUMNS},
                        {"r31_commit_receipt", "commit_key,payload_hash,operation,task_id,owner_epoch,fence,input_snapshot,chunk_seq,operator_version,committed_at"}},
                new String[0][]);
        if(cookie!=schemaCookie(db))throw new IllegalStateException("R35_FAULT_SCHEMA_CHANGED");
        if(!"UNRESOLVED".equals(database))VERIFIED_SCHEMA.put(db,stamp);
    }

    private static boolean present(SQLiteDatabase db, Event event) {
        try (Cursor c = db.rawQuery("SELECT " + COLUMNS + " FROM r31_runtime_fault WHERE event_id=?", new String[] {event.id})) {
            if (!c.moveToFirst()) return false;
            Object[] expected = event.row();
            for (int column = 0; column < expected.length; column++) {
                Object wanted = expected[column];
                boolean equal = wanted == null ? c.isNull(column) : wanted instanceof Number
                        ? c.getType(column) == Cursor.FIELD_TYPE_INTEGER && c.getLong(column) == ((Number) wanted).longValue()
                        : c.getType(column) == Cursor.FIELD_TYPE_STRING && wanted.equals(c.getString(column));
                if (!equal) throw new IllegalStateException("R31_INTEGRITY_WRITER_HOLD_FAULT_IDENTITY:" + column);
            }
            return true;
        }
    }

    private static void requireQuota(SQLiteDatabase db, List<Event> newEvents) {
        if (newEvents.isEmpty()) return;
        long bytes = 0L;
        for (Event event : newEvents) bytes += event.bytes;
        try (Cursor c = db.rawQuery("SELECT count(*),coalesce(sum(byte_count),0) FROM r31_runtime_fault", null)) {
            if (!c.moveToFirst() || c.getLong(0) > ResearchPoolR27.MAX_FAULT_SAMPLES_R31 - newEvents.size()
                    || c.getLong(1) > ResearchPoolR27.MAX_FAULT_BYTES_R31 - bytes)
                throw new IllegalStateException("DEPENDENCY(WRITER_HOLD_FAULT_PROTECTED_CAPACITY_DEBT)");
        }
    }

    /** One bounded receipt per actual Health dispatch. Failed/ambiguous delivery retains its event and lease. */
    /** Use the existing controller and per-event fenced writer, never hold the queue across events. */
    public static void drainControlSliceR32(DbStore store) {
        drainBatchR33(store,DRAIN_ROWS);
    }

    /** Only a completed and independently read-back four-row control slice is progress. */
    public static int drainHistorySliceR24(DbStore store) {
        return drainBatchR33(store, DRAIN_ROWS);
    }

    public static boolean drainOne(DbStore store) { return drainBatchR33(store,1)>0; }

    /** Only the Android owner can enter from outside the package. The claim engine below
     * also runs against an isolated SQLite file in host recovery tests. */
    static class DrainStorage {
        final DbStore store;
        final android.content.Context app;
        DrainStorage(DbStore store,android.content.Context app){this.store=store;this.app=app;}
        long elapsed(){return android.os.SystemClock.elapsedRealtime();}
        SQLiteDatabase readable(){return store.readable();}
        DatabaseCoordinator.CommitOutcome resolve(DatabaseCoordinator.CommitIdentityR31 id,
                DatabaseCoordinator.ReceiptVerifierR35 check){
            return store.coordinatorForResearchR952().readFaultReceiptR35(id,check);
        }
        DatabaseCoordinator.CommitOutcome commit(DatabaseCoordinator.WriteContext context,
                DatabaseCoordinator.CommitIdentityR31 id, DatabaseCoordinator.WriteCallable<Integer> body,int replay) {
            return store.coordinatorForResearchR952().runIdempotentAtomicWriteR31(context,id,body,replay).outcome;
        }
    }

    private static int drainBatchR33(DbStore store,int maximum) {
        if(store==null || !RuntimeFaultOriginalStoreR335.mainProcess(store.contextForR26()))return 0;
        return drainClaimR35(new DrainStorage(store,store.contextForR26()),maximum);
    }

    static int drainClaimR35(DrainStorage io,int maximum) {
        if(maximum<1 || maximum>DRAIN_ROWS)throw new IllegalArgumentException("R35_DRAIN_WINDOW");
        if(!DRAINING.compareAndSet(false,true))return 0;
        final DbStore store=io.store;
        final long started=io.elapsed();
        boolean attempted = false;
        synchronized (WriterHoldFaultsR31.class) { lastControlTickWallR343 = System.currentTimeMillis(); }
        try {
            final File outbox = new File(io.app.getNoBackupFilesDir(), "r342-writer-fault-inflight.json");
            synchronized(WriterHoldFaultsR31.class){
                if(started<nextDrainElapsed)return 0;
            }
            attempted = true;
            beginDrainAttemptR343();
            final List<Event> batch = readInFlight(outbox);
            final boolean retry = !batch.isEmpty();
            phaseR343("SELECT_QUEUE");
            if (!retry) synchronized (WriterHoldFaultsR31.class) {
                for (Event event : PENDING) {
                    batch.add(event);
                    if (batch.size() == maximum) break;
                }
            }
            final boolean fromSpool = !retry && batch.isEmpty();
            if (fromSpool) DurableSpool.page(io.app, batch, maximum);
            if (batch.isEmpty()) {
                synchronized (WriterHoldFaultsR31.class) {
                    if (!"COMMITTED_READ_BACK".equals(drainStatus)) drainStatus = "IDLE";
                }
                phaseR343("NO_PENDING");
                return 0;
            }
            phaseR343("BOUND_BIND_BYTES");
            long bindBytes=4096;
            for(Event event:batch)bindBytes+=HoldLedgerFlushR30.bindBytesR31(event.row());
            long bindLimit=Math.min(HoldLedgerFlushR30.bindCapR31(),com.ethk3.novaonepro.WriteBudgetR341.MAX_BIND_BYTES);
            while(!retry&&bindBytes>bindLimit&&batch.size()>1){
                Event removed=batch.remove(batch.size()-1);bindBytes-=HoldLedgerFlushR30.bindBytesR31(removed.row());
            }
            if(bindBytes>bindLimit)throw new IllegalStateException("DEPENDENCY(WRITER_HOLD_FAULT_BIND_CAPACITY)");
            synchronized (WriterHoldFaultsR31.class) { attemptedRowsR343 = batch.size(); }
            phaseR343("WRITE_OUTBOX");
            // Preserve every V1 business field. The attempt counter survives death
            // independently of process statistics, and never changes the commit key.
            boolean disk=retry ? diskClaimR35 : fromSpool;
            writeInFlight(outbox,batch,disk,retry?Math.addExact(claimAttemptR35,1):1);
            phaseR343("VERIFY_SCHEMA");
            synchronized (WriterHoldFaultsR31.class) { drainStatus = "VERIFY_SCHEMA"; }
            SQLiteDatabase read=io.readable();
            if(read.inTransaction())throw new IllegalStateException("R31_WRITER_HOLD_FAULT_DRAIN_REQUIRES_SEPARATE_TRANSACTION");
            try{
                requireReady(read);
            }catch(DatabaseCoordinator.SchemaPendingR31 pending){
                phaseR343("WAIT_STARTUP_SCHEMA");
                if(store==null || !RuntimeCoordinatorR26.recoverDrainSchemaR24(store))throw pending;
                requireReady(io.readable());
                // Keep the same durable outbox, yielding before the receipt tx.
                synchronized(WriterHoldFaultsR31.class){drainStatus="SCHEMA_VERIFIED_RETRY_BATCH";}
                return 0;
            }

            StringBuilder identities = new StringBuilder(), payloads = new StringBuilder();
            for(Event event:batch){identities.append(event.id);payloads.append(event.payload);}
            String batchId=StatsR27.sha256(identities.toString()),batchPayload=StatsR27.sha256(payloads.toString());
            DatabaseCoordinator.CommitIdentityR31 identity=new DatabaseCoordinator.CommitIdentityR31(
                "R33_WRITER_HOLD_BATCH:"+batchId,batchPayload,"writer-hold-fault-evidence",batch.get(0).processSession,
                0,batchId,0,"R33_WRITER_HOLD_BATCH_V1");
            DatabaseCoordinator.WriteContext context=DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.RESEARCH_CONTROL,"R31_WRITER_HOLD_FAULT")
                .withWorkload(batch.size(),bindBytes,3*batch.size()+4,0,true);
            synchronized (WriterHoldFaultsR31.class) {
                drainStatus = "RESOLVE_RECEIPT";
            }
            phaseR343("RESOLVE_RECEIPT");
            // A process may die after retiring a legacy claim but before freeing
            // its .evt file. Resolve even apparently new pages before entering SQL.
            DatabaseCoordinator.CommitOutcome outcome = io.resolve(identity,null);
            if (outcome == DatabaseCoordinator.CommitOutcome.UNKNOWN)
                throw new IllegalStateException("DEPENDENCY(WRITER_HOLD_FAULT_COMMIT_UNKNOWN)");
            if (outcome == DatabaseCoordinator.CommitOutcome.ROLLED_BACK) {
                phaseR343("WRITE_RECEIPT");
                Set<String> sealed = new HashSet<>();
                if (retry || fromSpool) for (Event event : batch)
                    if (!present(read, event) && matchesColdOriginal(io.app, read, event)) sealed.add(event.id);
                try {
                    outcome = commitBatch(io, context, identity, batch, sealed);
                } catch (DatabaseCoordinator.WriteRejectedR31 blocked) {
                    if (blocked.commitOutcome != DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                            || !RuntimeFaultArchiveB01.isProtectedDebt(blocked)
                            || !RuntimeFaultOriginalStoreR335.ready(read)) throw blocked;
                    RuntimeFaultArchiveB01.request(store, "r31_runtime_fault", blocked.getMessage());
                    phaseR343("SEAL_HOT_QUOTA_OVERFLOW");
                    for (Event event : batch) {
                        if (sealed.contains(event.id) || present(read, event)) continue;
                        RuntimeFaultOriginalStoreR335.sealWriterOverflow(store, event.row());
                        if (!matchesColdOriginal(io.app, read, event))
                            throw new IOException("R335_FAULT_OVERFLOW_EVENT_READBACK");
                        sealed.add(event.id);
                    }
                    phaseR343("WRITE_RECEIPT");
                    outcome = commitBatch(io, context, identity, batch, sealed);
                }
            }
            if(outcome!=DatabaseCoordinator.CommitOutcome.COMMITTED&&outcome!=DatabaseCoordinator.CommitOutcome.COMMITTED_DIAGNOSTIC_FAILED)
                throw new IllegalStateException("DEPENDENCY(WRITER_HOLD_FAULT_COMMIT_UNKNOWN)");
            phaseR343("READ_BACK_EVENTS");
            final String database=com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(read);
            DatabaseCoordinator.CommitOutcome observed=io.resolve(identity,independent->{
                if(independent==read || !independent.isReadOnly() || independent.inTransaction()
                        || !database.equals(com.ethk3.novaonepro.RuntimeObservationScopeR341.databaseIdentity(independent)))
                    throw new IllegalStateException("R35_FAULT_INDEPENDENT_READER_REQUIRED");
                requireReady(independent);
                for (Event event:batch) {
                    try {
                        if(!present(independent,event) && !matchesColdOriginal(io.app,independent,event))
                            throw new IllegalStateException("R31_INTEGRITY_WRITER_HOLD_FAULT_RECEIPT_WITHOUT_EVENT");
                    }catch(IOException missing){
                        throw new IllegalStateException("R35_FAULT_COLD_READBACK",missing);
                    }
                    synchronized(WriterHoldFaultsR31.class){readBackRowsR343++;}
                }
            });
            if(observed!=DatabaseCoordinator.CommitOutcome.COMMITTED || readBackRowsR343!=batch.size())
                throw new IllegalStateException("DEPENDENCY(WRITER_HOLD_FAULT_COMMIT_UNKNOWN)");
            Map<String,byte[]> spooled = DurableSpool.verified(io.app, batch);
            phaseR343("VALIDATE_QUEUE");
            if (WriterHoldLedgerR30.PROCESS_SESSION.equals(batch.get(0).processSession)) {
                synchronized (WriterHoldFaultsR31.class) {
                    java.util.Iterator<Event> head = PENDING.iterator();
                    for (Event event : batch) {
                        if (disk || spooled.containsKey(event.id)) continue;
                        if (!head.hasNext() || !head.next().id.equals(event.id)) {
                            throw new IllegalStateException("R31_WRITER_HOLD_FAULT_QUEUE_IDENTITY");
                        }
                    }
                }
            }
            // Leave the full original batch in flight throughout retirement. A crash
            // part-way through deletion reopens the same receipt and the surviving files.
            phaseR343("RETIRE_VERIFIED_SPOOL");
            DurableSpool.retire(io.app,batch,spooled);
            phaseR343("RETIRE_OUTBOX");
            new AtomicFile(outbox).delete();
            if (outbox.exists() || new File(outbox.getPath()+".bak").exists()) {
                throw new IOException("R342_FAULT_OUTBOX_RETIRE_FAILED");
            }
            List<Event> released = new ArrayList<>();
            synchronized(WriterHoldFaultsR31.class){
                for (int i = 0; i < batch.size(); i++)
                    if (!disk && !spooled.containsKey(batch.get(i).id) && WriterHoldLedgerR30.PROCESS_SESSION.equals(batch.get(i).processSession))
                        released.add(PENDING.removeFirst());
                persisted += batch.size();
                lastOutcome=outcome.name();lastFailure="";
                drainStatus="COMMITTED_READ_BACK";nextDrainElapsed=0;consecutiveDrainFailures=0;
                durableInFlightRows = 0; recoveredDifferentProcess = false; durableInFlightHash = null;
                pinnedR35=Collections.emptySet();claimedWallR35=0;
                lastBatchReceipt = identity.commitKey; lastBatchPayload = identity.payloadHash; lastBatchRows = batch.size();
            }
            phaseR343("RELEASE_MEMORY");
            for(Event event:released)event.memory.close();
            phaseR343("COMPLETED");
            return batch.size();
        }catch(RuntimeException|IOException unavailable){
            Error fatal=FailureDispositionR31.processFatalCause(unavailable);if(fatal!=null)throw fatal;
            String detail=RuntimeFaultEvidenceR31.clean(unavailable.getClass().getName()+":"+unavailable.getMessage(),512);
            boolean protectedDebt = RuntimeFaultArchiveB01.isProtectedDebt(unavailable);
            synchronized(WriterHoldFaultsR31.class){
                drainFailures++;lastFailure=detail;
                failurePhaseR343 = drainPhaseR343;
                failureCategoryR343 = FailureDispositionR31.classify(unavailable).category;
                drainStatus = retryStatus(unavailable, protectedDebt);
                long delay = 250L << Math.min(3, consecutiveDrainFailures++);
                long jitter = java.util.concurrent.ThreadLocalRandom.current().nextLong(101L);
                nextDrainElapsed = io.elapsed() + Math.min(5000L, delay + jitter);
            }
            if (protectedDebt)
                RuntimeFaultArchiveB01.request(store,"r31_runtime_fault",detail);
            return 0;
        }finally{
            synchronized(WriterHoldFaultsR31.class){
                if (attempted) {
                    phaseR343(drainPhaseR343);
                    phaseStartedNsR343 = 0L;
                    lastDrainWallR33=System.currentTimeMillis();
                    lastDrainMsR33=io.elapsed()-started;
                }
            }
            DRAINING.set(false);
        }
    }

    private static DatabaseCoordinator.CommitOutcome commitBatch(DrainStorage io,
            DatabaseCoordinator.WriteContext context, DatabaseCoordinator.CommitIdentityR31 identity,
            List<Event> batch, Set<String> sealed) {
        return io.commit(context.withDeadlineMonoMs(io.elapsed()+150L), identity, db -> {
            List<Event> newEvents = new ArrayList<>(batch.size());
            for (Event event : batch) if (!sealed.contains(event.id) && !present(db, event)) newEvents.add(event);
            requireQuota(db, newEvents);
            for (Event event : newEvents) {
                db.execSQL("INSERT OR IGNORE INTO r31_runtime_fault(" + COLUMNS
                        + ") VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", event.row());
                if (!present(db, event)) throw new IllegalStateException("R31_INTEGRITY_WRITER_HOLD_FAULT_MISSING");
            }
            return batch.size();
        }, batch.size());
    }

    private static String retryStatus(Throwable error, boolean protectedDebt) {
        if (protectedDebt) return "BLOCKED_STORAGE";
        if (error instanceof IOException) return "WAIT_OUTBOX_IO";
        if (error instanceof DatabaseCoordinator.WriteRejectedR31 &&
                ((DatabaseCoordinator.WriteRejectedR31) error).commitOutcome == DatabaseCoordinator.CommitOutcome.UNKNOWN)
            return "COMMIT_UNKNOWN_REQUIRES_RECEIPT";
        String category = FailureDispositionR31.classify(error).category;
        if ("DISK_FULL".equals(category)) return "BLOCKED_STORAGE";
        if ("LOCK_BUSY".equals(category) || "TEMP_TIMEOUT".equals(category)) return "WAIT_LOCK";
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof DatabaseCoordinator.SchemaPendingR31) return "MIGRATION_REQUIRED";
            String message = String.valueOf(cause.getMessage());
            if (message.contains("BIND_CAPACITY")) return "BLOCKED_STORAGE";
            if (message.contains("COMMIT_UNKNOWN")) return "COMMIT_UNKNOWN_REQUIRES_RECEIPT";
        }
        return category;
    }

    private static boolean matchesColdOriginal(android.content.Context app, SQLiteDatabase db, Event event) throws IOException {
        Map<String, Object> original = RuntimeFaultOriginalStoreR335.readHotCold(
                db, app.getFilesDir(), event.id);
        if (original == null) return false;
        Object[] expected = event.row();
        String[] columns = COLUMNS.split(",");
        for (int i = 0; i < columns.length; i++) {
            Object actual = original.get(columns[i]), value = expected[i];
            if (value instanceof Number) {
                if (!(actual instanceof Number) || ((Number) value).longValue() != ((Number) actual).longValue()) throw new IOException("R35_COLD_FAULT_CONFLICT:"+event.id);
            } else if (!java.util.Objects.equals(value, actual)) throw new IOException("R35_COLD_FAULT_CONFLICT:"+event.id);
        }
        return true;
    }

    private static List<Event> readInFlight(File outbox) throws IOException {
        List<Event> batch = new ArrayList<>();
        String raw;
        try {
            raw = ReportJobJournalCP12.readAtomic(outbox, (int) com.ethk3.novaonepro.WriteBudgetR341.MAX_BIND_BYTES);
        } catch (FileNotFoundException missing) {
            if (outbox.exists() || new File(outbox.getPath()+".bak").exists()) throw missing;
            return batch;
        }
        try {
            Map<?, ?> envelope = (Map<?, ?>) JsonR27.parse(raw);
            String wire = (String) envelope.get("body");
            String digest = StatsR27.sha256(wire);
            if (!OUTBOX_FORMAT.equals(envelope.get("format")) || !digest.equals(envelope.get("sha256"))) {
                throw new IOException("R342_FAULT_OUTBOX_HASH");
            }
            Map<?, ?> body = (Map<?, ?>) JsonR27.parse(wire);
            String session = (String) body.get("session");
            List<?> rows = (List<?>) body.get("rows");
            if (session == null || !SESSION_R24.matcher(session).matches() || rows.isEmpty() || rows.size() > DRAIN_ROWS) {
                throw new IOException("R342_FAULT_OUTBOX_BATCH_BOUND");
            }
            java.util.Set<String> distinct = new java.util.HashSet<>();
            for (Object row : rows) {
                Event event = new Event((Map<?, ?>) row, session);
                if (!distinct.add(event.id)) throw new IOException("R342_FAULT_OUTBOX_EVENT_REPEATED");
                batch.add(event);
            }
            int attempt=0;
            boolean disk=false;
            if(body.containsKey("attempt") || body.containsKey("disk")) {
                if(!(body.get("attempt") instanceof Long) || !(body.get("disk") instanceof Boolean))
                    throw new IOException("R35_FAULT_CLAIM_INVALID");
                attempt=Math.toIntExact((Long)body.get("attempt"));
                if(attempt<=0)throw new IOException("R35_FAULT_CLAIM_ATTEMPT");
                disk=(Boolean)body.get("disk");
            }
            synchronized (WriterHoldFaultsR31.class) {
                claimAttemptR35=attempt;diskClaimR35=disk;
                pinnedR35=distinct;claimedWallR35=batch.get(0).wall;
                durableInFlightHash = digest;
                durableInFlightRows = batch.size();
                recoveredDifferentProcess = !WriterHoldLedgerR30.PROCESS_SESSION.equals(session);
            }
            return batch;
        } catch (RuntimeException malformed) {
            throw new IOException("R342_FAULT_OUTBOX_FORMAT", malformed);
        }
    }

    private static void writeInFlight(File outbox, List<Event> batch,boolean disk,int attempt) throws IOException {
        List<Object> rows = new ArrayList<>();
        for (Event event : batch) rows.add(event.outboxRow());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("session", batch.get(0).processSession);
        body.put("rows", rows);
        body.put("disk",disk);
        body.put("attempt",attempt);
        String data = JsonR27.write(body);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("format", OUTBOX_FORMAT);
        envelope.put("body", data);
        envelope.put("sha256", StatsR27.sha256(data));
        ReportJobJournalCP12.writeAtomic(outbox, JsonR27.write(envelope));
        List<Event> saved = readInFlight(outbox);
        if (saved.size() != batch.size() || diskClaimR35!=disk || claimAttemptR35!=attempt)
            throw new IOException("R342_FAULT_OUTBOX_READBACK");
        for (int i = 0; i < saved.size(); i++) {
            if (!saved.get(i).sameOriginal(batch.get(i))) throw new IOException("R342_FAULT_OUTBOX_PAYLOAD");
        }
    }

    // Single primary process. A committed event stays pinned through the live read-back.
    public static synchronized boolean retainsHotOriginalR33(String eventId) {
        if(eventId==null || pinnedR35.contains(eventId))return true;
        for(Event event:PENDING)if(eventId.equals(event.id))return true;
        return false;
    }

    public static synchronized Map<String,Object> snapshot() {
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("faultArchiveRequestGeneration",com.ethk3.novaonepro.RuntimeFaultArchiveB01.requestedGeneration());
        com.ethk3.novaonepro.RuntimeFaultArchiveB01.View archive=com.ethk3.novaonepro.RuntimeFaultArchiveB01.observation();
        out.put("faultArchiveLastDetail",com.ethk3.novaonepro.RuntimeFaultOriginalStoreR335.processDetail());
        out.put("checkpointRecoveryR335",CheckpointRecoveryR335.processObservation());
        out.put("faultArchiveState",archive.state.name());out.put("faultArchiveObservedElapsedMs",archive.observedAtElapsedMs);
        out.put("faultArchiveNextElapsedMs",archive.nextAttemptElapsedMs);out.put("faultArchiveRetiredThisPage",archive.retiredThisPage);
        out.put("faultArchiveSignalAck",archive.acknowledged);
        out.put("observerPid",android.os.Process.myPid());
        out.put("observerProcessSession",WriterHoldLedgerR30.PROCESS_SESSION);
        out.put("observationWallMs",System.currentTimeMillis());
        out.put("lastDrainWallMs",lastDrainWallR33);out.put("lastDrainMs",lastDrainMsR33);
        out.put("lastControlTickWallMs", lastControlTickWallR343);
        out.put("drainAttempts", drainAttemptsR343);
        out.put("drainActive", DRAINING.get());
        out.put("drainPhase", drainPhaseR343);
        out.put("drainPhaseDurationsMs", new LinkedHashMap<>(phaseMsR343));
        out.put("activePhaseElapsedMs", phaseStartedNsR343 == 0L ? null
                : Math.max(0L, (System.nanoTime()-phaseStartedNsR343)/1_000_000L));
        out.put("lastDrainFailurePhase", failurePhaseR343);
        out.put("lastDrainFailureCategory", failureCategoryR343);
        out.put("attemptedRows", attemptedRowsR343);
        out.put("readBackRows", readBackRowsR343);
        out.put("maximumDrainRows", DRAIN_ROWS);
        out.put("drainTimingContract", "ATTEMPT_ONLY; COOLDOWN_TICKS_DO_NOT_REFRESH_LAST_DRAIN; NO_HARD_REALTIME_CLAIM");
        long oldest=DurableSpool.oldestWall;
        if(!PENDING.isEmpty() && (oldest==0 || PENDING.peekFirst().wall<oldest))oldest=PENDING.peekFirst().wall;
        if(claimedWallR35>0 && (oldest==0 || claimedWallR35<oldest))oldest=claimedWallR35;
        out.put("oldestPendingWallMs",oldest==0?null:oldest);
        out.put("oldestPendingAgeMs",oldest==0?0L:Math.max(0L,System.currentTimeMillis()-oldest));
        out.put("claimAttemptR35",claimAttemptR35);
        out.put("drainStatus",drainStatus); out.put("nextDrainElapsedMs",nextDrainElapsed);
        out.put("droppedFirstSequence",firstDroppedSequence); out.put("droppedLastSequence",lastDroppedSequence);
        out.put("observedOver200ms", observed); out.put("pending", PENDING.size()); out.put("pendingMemory", PENDING.size());
        out.put("spoolWriteInProgress",spoolingR24);
        out.put("totalPendingOriginals",PENDING.size()+DurableSpool.pending+spoolingR24);
        out.put("spoolReadFailure", DurableSpool.spoolReadFailure);
        out.put("spooledOriginals", DurableSpool.pending); out.put("maxSpooledOriginals", DurableSpool.MAX_FILES);
        out.put("spoolLossCount", DurableSpool.durableLoss); out.put("spoolLossRanges", DurableSpool.lossIntervals);
        out.put("spoolLossReceipt", DurableSpool.lossState); out.put("persistedFaultReceipts", persisted);
        out.put("capacityLoss", capacityLoss); out.put("drainFailures", drainFailures); out.put("lastDrainFailure", lastFailure);
        out.put("lastDrainCommitOutcome", lastOutcome); out.put("maxPending", MAX_PENDING);
        out.put("durableInFlightRows", durableInFlightRows);
        out.put("durableInFlightHash", durableInFlightHash);
        out.put("recoveredDifferentProcess", recoveredDifferentProcess);
        out.put("lastBatchReceiptKey", lastBatchReceipt);
        out.put("lastBatchPayloadSha256", lastBatchPayload);
        out.put("lastBatchRows", lastBatchRows);
        out.put("admitting", admitting);
        out.put("researchBackpressureAt", RESEARCH_BACKPRESSURE_AT);
        out.put("researchDeferred", deferResearch());
        out.put("researchResumeCondition", "pending+admitting < 24 after actual durable drain; Critical and telemetry remain admitted");
        out.put("declaredQueueBytes", PENDING.size() * ENTRY_RESERVATION);
        out.put("state", capacityLoss > 0 || DurableSpool.durableLoss > 0 || DurableSpool.lossState.startsWith("INCOMPLETE") ? "INCOMPLETE_CAPACITY_LOSS" : PENDING.isEmpty() && DurableSpool.pending == 0 ? "NO_PENDING_OBSERVATION" : "PENDING_DURABLE_FAULT_RECEIPTS");
        out.put("heapReleaseClaim", false); out.put("processDeathBeforeDrain", "PRODUCTION_SPOOL_AND_INFLIGHT_RECOVERABLE; LEGACY_UNSTAGED_MEMORY_UNKNOWN");
        out.put("timingAttribution", "UNKNOWN_UNLESS_SEPARATELY_MEASURED");
        return Collections.unmodifiableMap(out);
    }

    /** Reserve queue room for Critical/telemetry while an independent Health drain catches up. */
    public static synchronized boolean hasWorkR35(){
        return !PENDING.isEmpty() || DurableSpool.pending>0 || durableInFlightRows>0;
    }
    public static synchronized long nextSliceDelayR35(long elapsed){
        return Math.max(deferResearch()?75L:300L,Math.min(5000L,nextDrainElapsed-elapsed));
    }
    public static synchronized boolean historyDrainDueR24(){
        // Leave one ordinary four-row control slice of headroom for a burst
        // of historical writes. The existing admission limit stays intact.
        return PENDING.size()+admitting+spoolingR24+DurableSpool.pending>=RESEARCH_BACKPRESSURE_AT-DRAIN_ROWS;
    }
    public static synchronized boolean deferResearch() {
        return PENDING.size() + admitting + spoolingR24 + DurableSpool.pending >= RESEARCH_BACKPRESSURE_AT;
    }
}
