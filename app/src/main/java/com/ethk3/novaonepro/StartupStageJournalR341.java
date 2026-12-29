package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.OwnerFramesR35;

import android.content.Context;
import android.system.Os;
import android.system.OsConstants;
import com.ethk3.novaonepro.strategyv2.FailureDispositionR31;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.RuntimeFaultEvidenceR31;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.CRC32;

/** Bounded, recoverable evidence for initialization, even when the application database cannot open. */
public final class StartupStageJournalR341 {
    private static final Object FILE_GUARD = new Object();
    private static final int MAX_FRAME = 2048;
    private static final int EMERGENCY_BYTES = 4096;
    static final int LIMIT = 256 * 1024 - EMERGENCY_BYTES;
    private static final int ORIGINAL_BUDGET = 2 * 1024 * 1024;
    static final long ARCHIVE_BUDGET = 8L * 1024 * 1024;
    private static final String ARCHIVE_DIRECTORY = "closed-frames";
    private static final String SCHEMA = "R341_STARTUP_FRAME_1";
    private static final String PROTECTED_CAPACITY = "R341_JOURNAL_PROTECTED_CAPACITY";

    static final class ProtectedCapacity extends IOException {
        ProtectedCapacity() { super(PROTECTED_CAPACITY); }
    }

    public enum Stage {
        SERVICE_INITIALIZE, CRITICAL_OPEN, OWNER_DISPATCH, OWNER_BEGIN, CHECKPOINT_PREPARE,
        CHECKPOINT_PRESERVE, RUNTIME_BASE, RETENTION_PLAN, RETENTION_UNIT,
        CHECKPOINT_POST_MIGRATION, UPGRADE_TRANSFORM, SESSION_REGISTER, OWNER_READY, CIRCUIT_PROBE
    }

    public enum Outcome {
        VERIFIED, COMMITTED, WAIT_RESOURCE, WAIT_DEPENDENCY, MISSING_SOURCE, INTERRUPTED, STOPPED, BUG, FATAL
    }

    public static final class Token {
        private final String owner;
        private final String attempt;
        private final Stage stage;
        private final String inputHash;
        private final String id = UUID.randomUUID().toString();
        public AppendResult beginReceipt;
        Token(String owner, String attempt, Stage stage, String inputHash) {
            this.owner = owner;
            this.attempt = attempt;
            this.stage = stage;
            this.inputHash = inputHash;
        }
    }

    public static final class AppendResult {
        public final boolean durable;
        public final long sequence;
        public final String reason;
        AppendResult(boolean durable, long sequence, String reason) {
            this.durable = durable;
            this.sequence = sequence;
            this.reason = reason;
        }
    }

    private static final class Readback {
        final List<Map<String, Object>> frames = new ArrayList<>();
        long validBytes;
        long sequence;
        boolean incompleteTail;
    }

    private final File data;
    private final File lock;
    private final File emergency;
    private final String journalOwner;
    private final RuntimeObservationScopeR341.Clock clock;
    private final RuntimeObservationScopeR341 identity;
    private volatile String error = "";
    private volatile String boundDatabaseR35;
    public void bindDatabaseR35(String db){
        if(db==null||!db.matches("[a-f0-9-]{36}"))return;
        synchronized(FILE_GUARD){
            if(boundDatabaseR35!=null&&!boundDatabaseR35.equals(db))throw new IllegalStateException("R35_STARTUP_DATABASE_CHANGED");
            boundDatabaseR35=db;
        }
    }
    private volatile long lastSequence;
    private volatile String circuitProbeStateR343 = "NOT_CHECKED";

    private StartupStageJournalR341(File directory, String owner,
            RuntimeObservationScopeR341.Clock clock, RuntimeObservationScopeR341 identity) {
        if (!owner.matches("[a-z0-9_-]{1,32}")) throw new IllegalArgumentException("R341_JOURNAL_OWNER");
        data = new File(directory, owner + ".frames");
        lock = new File(directory, owner + ".lock");
        emergency = new File(directory, owner + ".reserve");
        journalOwner = owner;
        this.clock = clock;
        this.identity = identity;
    }

    public static StartupStageJournalR341 open(Context app, String owner) {
        return open(new File(app.getNoBackupFilesDir(), "r341-startup"), owner, RuntimeObservationScopeR341.SYSTEM,
                RuntimeObservationScopeR341.capture(app, null, null, RuntimeObservationScopeR341.SYSTEM));
    }

    public static StartupStageJournalR341 open(File directory, String owner,
            RuntimeObservationScopeR341.Clock clock, RuntimeObservationScopeR341 identity) {
        StartupStageJournalR341 journal = new StartupStageJournalR341(directory, owner, clock, identity);
        try {
            initializeDirectory(directory);
            synchronized (FILE_GUARD) {
                if (!journal.emergency.exists()) {
                    try (RandomAccessFile reserve = new RandomAccessFile(journal.emergency, "rw")) {
                        reserve.write(new byte[EMERGENCY_BYTES]);
                        reserve.getFD().sync();
                    }
                }
            }
        } catch (IOException unavailable) {
            journal.error = unavailable.getClass().getSimpleName();
        }
        return journal;
    }

    private static void initializeDirectory(File directory) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("R341_STARTUP_DIRECTORY_UNAVAILABLE");
        }
    }

    public Token begin(String owner, String attempt, Stage stage, String inputHash) {
        Token token = new Token(bounded(owner), bounded(attempt), stage,
                inputHash != null && inputHash.matches("[a-f0-9]{64}") ? inputHash : null);
        Map<String, Object> frame = base(token, "BEGIN");
        if (inputHash != null && inputHash.matches("[a-f0-9]{64}")) frame.put("inputHash", inputHash);
        token.beginReceipt = append(frame);
        return token;
    }

    public AppendResult end(Token token, Outcome outcome, String evidence, long retryAtMono) {
        Map<String, Object> frame = base(token, "END");
        frame.put("outcome", outcome.name());
        frame.put("evidenceRef", bounded(evidence));
        if (retryAtMono > 0) frame.put("nextRetryMono", retryAtMono);
        return append(frame);
    }

    public AppendResult recordUncaught(Token token, Throwable failure) {
        Map<String, Object> frame = base(token, "END");
        FailureDispositionR31.Decision decision = FailureDispositionR31.classify(failure);
        Outcome outcome = classify(failure, decision);
        frame.put("outcome", outcome.name());
        frame.put("failureType", bounded(failure.getClass().getName()));
        frame.put("failureCategory", decision.category);
        frame.put("commitOutcome", decision.commitOutcome);
        FailureDispositionR31.ClassifiedFailure origin = FailureDispositionR31.firstTypedR31(failure);
        if (origin != null) {
            frame.put("declaredFailureCategory", bounded(origin.failureCategory()));
            frame.put("operation", bounded(origin.operation()));
            frame.put("failurePhase", bounded(origin.phase()));
        }
        frame.put("code", code(failure));
        if ("PROCESS_FATAL".equals(decision.category)) {
            frame.put("failureOriginalState", "PROCESS_FATAL_FRAME_ONLY");
            return append(frame);
        }
        StackTraceElement[] stack = failure.getStackTrace();
        if (stack.length > 0) frame.put("stackTop", bounded(stack[0].getClassName() + "." + stack[0].getMethodName()));
        RuntimeFaultEvidenceR31 evidence = RuntimeFaultEvidenceR31.capture(failure, token.stage.name());
        frame.put("causeChainHash", evidence.fingerprint);
        List<?> chain = (List<?>) JsonR27.parse(evidence.causeChainJson);
        if (!chain.isEmpty()) {
            frame.put("rootType", bounded(String.valueOf(((Map<?,?>) chain.get(chain.size() - 1)).get("class"))));
        }
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("schema", "R342_STARTUP_FAILURE_ORIGINAL_1");
        original.put("category", decision.category);
        original.put("operation", evidence.operation);
        original.put("phase", evidence.phase);
        original.put("commitOutcome", decision.commitOutcome);
        original.put("boundedRedactedCauseChain", chain);
        original.put("boundedRedactedStack", evidence.stack);
        original.put("retention", "R31_BOUNDED_REDACTED_CAUSE_CAPTURE");
        String value = JsonR27.write(original);
        String digest = V51ChecksumEngine.sha256(value);
        String available = locked("ORIGINAL_IO_UNAVAILABLE", () -> persistFailureOriginal(digest, value));
        frame.put("failureOriginalState", available);
        if ("VERIFIED".equals(available)) frame.put("failureOriginalSha256", digest);
        return append(frame);
    }

    public static Outcome classify(Throwable failure) {
        return classify(failure, FailureDispositionR31.classify(failure));
    }

    private static Outcome classify(Throwable failure, FailureDispositionR31.Decision decision) {
        if (failure instanceof Error || "PROCESS_FATAL".equals(decision.category)
                || "DB_CORRUPT".equals(decision.category)) return Outcome.FATAL;
        FailureDispositionR31.ClassifiedFailure origin = FailureDispositionR31.firstTypedR31(failure);
        if ("DEPENDENCY".equals(decision.category) && origin != null
                && "STORAGE_ADMISSION".equals(origin.phase())) return Outcome.WAIT_RESOURCE;
        switch (decision.category) {
            case "CANCELLED": return Outcome.INTERRUPTED;
            case "MISSING_SOURCE": return Outcome.MISSING_SOURCE;
            case "LOCK_BUSY": case "TEMP_TIMEOUT": case "DISK_FULL":
            case "RESOURCE_MEMORY": case "RESOURCE_QUEUE": return Outcome.WAIT_RESOURCE;
            case "DEPENDENCY": case "STALE_OWNER": case "COMMIT_RESOLUTION_REQUIRED":
            case "COMMITTED_ACK_RECOVERY": return Outcome.WAIT_DEPENDENCY;
            default: return Outcome.BUG;
        }
    }

    private String persistFailureOriginal(String digest, String value) throws IOException {
        File root = new File(data.getParentFile(), "failure-originals");
        initializeDirectory(root);
        File original = new File(root, digest + ".json");
        if (!original.exists()) {
            File[] originals = root.listFiles();
            if (originals == null) throw new IOException("R342_STARTUP_ORIGINAL_LIST_UNAVAILABLE");
            long bytes = value.getBytes(StandardCharsets.UTF_8).length;
            for (File retained : originals) bytes = Math.addExact(bytes, retained.length());
            if (bytes > ORIGINAL_BUDGET) return "WAIT_RESOURCE_ORIGINAL_BUDGET_FULL";
            ReportJobJournalCP12.writeAtomic(original, value);
        }
        if (!digest.equals(V51ChecksumEngine.sha256(ReportJobJournalCP12.readAtomic(original, 65536)))) {
            throw new IOException("R342_STARTUP_ORIGINAL_HASH");
        }
        return "VERIFIED";
    }

    static File verifiedFailureOriginal(Context context, String hash) throws IOException {
        if (hash == null || !hash.matches("[0-9a-f]{64}")) throw new IOException("R342_STARTUP_ORIGINAL_IDENTITY");
        File original = new File(context.getNoBackupFilesDir(), "r341-startup/failure-originals/" + hash + ".json");
        String value = ReportJobJournalCP12.readAtomic(original, 65536);
        if (!hash.equals(V51ChecksumEngine.sha256(value))) throw new IOException("R342_STARTUP_ORIGINAL_HASH");
        return original;
    }

    private static String code(Throwable failure) {
        String raw = failure.getMessage();
        if (raw != null) {
            String token = raw.split("[^A-Z0-9_]", 2)[0];
            if (token.matches("[A-Z][A-Z0-9_]{1,79}")) return token;
        }
        return bounded(failure.getClass().getSimpleName());
    }

    /** Invoke from the same exclusive owner before its first begin in this process. */
    public int recoverOpenAttempts(String boot, String processEpoch) {
        return locked(-1, () -> {
            Readback current = read(data);
            int count = 0;
            for (Map<String, Object> pending : openTokens(current.frames).values()) {
                if (boot.equals(pending.get("bootId")) && processEpoch.equals(pending.get("processEpoch"))) continue;
                Map<String, Object> interrupted = new LinkedHashMap<>(pending);
                interrupted.put("record", "END");
                interrupted.put("outcome", Outcome.INTERRUPTED.name());
                interrupted.put("wallAt", clock.wall());
                interrupted.put("monoAt", clock.monotonic());
                interrupted.put("recoveryProcessEpoch", processEpoch);
                write(current, interrupted);
                count++;
            }
            return count;
        });
    }

    public Map<String, Object> snapshot() {
        OwnerFramesR35.readerBoundary();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schema", "R341_STARTUP_SNAPSHOT_1");
        try {
            synchronized (FILE_GUARD) {
                Readback previous = read(data);
                lastSequence = Math.max(lastSequence, previous.sequence);
                result.put("frames", previous.frames);
                result.put("partialTail", previous.incompleteTail);
                try{
                    result.put("capacityR35",StartupArchiveR35.capacity(archiveDirectoryR35(data.getParentFile())));
                }catch(IOException unavailable){result.put("capacityR35","UNKNOWN_"+unavailable.getClass().getSimpleName());}
                result.put("lastSequence", previous.sequence);
                result.put("openTokens", new ArrayList<>(openTokens(previous.frames).keySet()));
                try (RandomAccessFile reserve = new RandomAccessFile(emergency, "r")) {
                    int size = reserve.readInt();
                    if (size > 0 && size <= EMERGENCY_BYTES - 4) {
                        byte[] message = new byte[size];
                        reserve.readFully(message);
                        result.put("emergency", new String(message, StandardCharsets.UTF_8));
                    }
                } catch (IOException absent) {
                    result.put("emergencyState", "UNAVAILABLE");
                }
            }
        } catch (IOException unavailable) {
            result.put("readError", unavailable.getClass().getSimpleName());
            result.put("lastSequence", lastSequence);
        }
        result.put("state", error.isEmpty() && !result.containsKey("readError") && !result.containsKey("emergency")
                ? "AVAILABLE" : "OBSERVABILITY_DEGRADED");
        if (!error.isEmpty()) result.put("writeError", error);
        return result;
    }

    public static Map<String, Object> snapshot(Context app, String owner) {
        return new StartupStageJournalR341(new File(app.getNoBackupFilesDir(), "r341-startup"),
                owner, RuntimeObservationScopeR341.SYSTEM, null).snapshot();
    }

    public String export() { return JsonR27.write(snapshot()); }

    public boolean hasDeterministicFailureLimit() {
        return hasDeterministicFailureLimit(null);
    }

    public boolean hasDeterministicFailureLimit(String startDependency) {
        try { return hasDeterministicFailureLimit(read(data).frames, startDependency); }
        catch (IOException unavailable) { return false; }
    }

    private boolean hasDeterministicFailureLimit(List<Map<String,Object>> frames, String startDependency) {
        String last = null;
        int count = 0;
        for (int i = frames.size() - 1; i >= 0; i--) {
            Map<String,Object> frame = frames.get(i);
            if (!identity.sourceCommit.equals(frame.get("sourceCommit")) ||
                    !"OWNER_BEGIN".equals(frame.get("stage")) || !"END".equals(frame.get("record"))) continue;
            if (startDependency != null && !startDependency.equals(frame.get("inputHash"))) return false;
            if (!"BUG".equals(frame.get("outcome"))) return false;
            String fingerprint = (String) frame.get("causeChainHash");
            if (fingerprint == null || (last != null && !last.equals(fingerprint))) return false;
            last = fingerprint;
            if (++count == 3) return true;
        }
        return false;
    }

    /** A repeated startup bug remains visible, with one durable half-open attempt
     * every five minutes, at most three reservations for one source/dependency.
     * A changed source/dependency is still re-armed immediately.
     * Both BEGIN and END reserve the slot, so an interrupted probe cannot hot-loop. */
    public boolean reserveDeterministicProbeR343(String startDependency) {
        circuitProbeStateR343 = "UNAVAILABLE";
        if (startDependency == null || !startDependency.matches("[a-f0-9]{64}")) return false;
        // Check and reserve under the same process/file lock; do not nest begin()/end()
        // locks or allow two processes to observe the same unreserved probe slot.
        return locked(false, () -> {
            Readback current = read(data);
            if (!hasDeterministicFailureLimit(current.frames, startDependency)) {
                circuitProbeStateR343 = "DEPENDENCY_REARMED";
                return true;
            }
            Map<String, Object> probeRecord = latestProbe(current.frames, startDependency, null);
            for (File archive : archivedFrames(data.getParentFile(), journalOwner)) {
                probeRecord = latestProbe(readArchive(archive), startDependency, probeRecord);
            }
            Object count = probeRecord == null ? 0 : probeRecord.get("probeAttempt");
            int previousProbes = count instanceof Number ? ((Number) count).intValue()
                    : com.ethk3.novaonepro.strategyv2.StartupProbePolicyR343.MAX_PROBES_PER_DEPENDENCY;
            if (!com.ethk3.novaonepro.strategyv2.StartupProbePolicyR343.hasProbeBudget(previousProbes)) {
                circuitProbeStateR343 = "PROBE_LIMIT_REACHED_DEPENDENCY_CHANGE_REQUIRED";
                return false;
            }
            Map<String,Object> latest = probeRecord;
            for (int i = current.frames.size()-1; i >= 0; i--) {
                Map<String,Object> frame = current.frames.get(i);
                if (!identity.sourceCommit.equals(frame.get("sourceCommit"))
                        || !startDependency.equals(frame.get("inputHash"))) continue;
                boolean failure = "OWNER_BEGIN".equals(frame.get("stage"))
                        && "END".equals(frame.get("record")) && "BUG".equals(frame.get("outcome"));
                if (failure) {
                    if (latest == null || sequence(frame) > sequence(latest)) latest = frame;
                    break;
                }
            }
            String previousBoot = latest == null ? null : (String) latest.get("bootId");
            Object elapsed = latest == null ? null : latest.get("monoAt");
            long previousMono = elapsed instanceof Number ? ((Number) elapsed).longValue() : -1L;
            if (!com.ethk3.novaonepro.strategyv2.StartupProbePolicyR343.due(
                    identity.bootId, clock.monotonic(), previousBoot, previousMono)) {
                circuitProbeStateR343 = "COOLDOWN";
                return false;
            }
            Token probe = new Token("research-circuit", UUID.randomUUID().toString(),
                    Stage.CIRCUIT_PROBE, startDependency);
            Map<String,Object> begin = base(probe, "BEGIN");
            begin.put("probeAttempt", previousProbes + 1);
            try {
                write(current, begin);
                Map<String,Object> end = base(probe, "END");
                end.put("probeAttempt", previousProbes + 1);
                end.put("outcome", Outcome.VERIFIED.name());
                end.put("evidenceRef", "ONE_BOUNDED_STARTUP_RETRY_NOT_OWNER_READY_OR_QUALITY");
                write(current, end);
            } catch (ProtectedCapacity full) {
                circuitProbeStateR343 = "PROBE_JOURNAL_PROTECTED_CAPACITY";
                throw full;
            }
            circuitProbeStateR343 = "PROBE_RESERVED";
            return true;
        });
    }

    public String deterministicProbeStatusR343() { return circuitProbeStateR343; }

    private Map<String, Object> latestProbe(List<Map<String, Object>> frames, String dependency,
            Map<String, Object> latest) {
        for (int i = frames.size() - 1; i >= 0; i--) {
            Map<String, Object> frame = frames.get(i);
            if (latest != null && sequence(frame) <= sequence(latest)) break;
            if (identity.sourceCommit.equals(frame.get("sourceCommit"))
                    && dependency.equals(frame.get("inputHash")) && "CIRCUIT_PROBE".equals(frame.get("stage"))) {
                return frame;
            }
        }
        return latest;
    }

    private Map<String, Object> base(Token token, String record) {
        Map<String, Object> frame = new LinkedHashMap<>(identity.exportEnvelope());
        if(boundDatabaseR35!=null)frame.put("databaseIdentity",boundDatabaseR35);
        frame.put("schema", SCHEMA);
        frame.put("record", record);
        frame.put("token", token.id);
        frame.put("owner", token.owner);
        frame.put("attempt", token.attempt);
        frame.put("stage", token.stage.name());
        if (token.inputHash != null) frame.put("inputHash", token.inputHash);
        frame.put("wallAt", clock.wall());
        frame.put("monoAt", clock.monotonic());
        return frame;
    }

    private AppendResult append(Map<String, Object> frame) {
        return locked(new AppendResult(false, lastSequence, "OBSERVABILITY_DEGRADED"), () -> {
            Readback current = read(data);
            if ("END".equals(frame.get("record")) && !openTokens(current.frames).containsKey(frame.get("token"))) {
                return new AppendResult(false, current.sequence, "NO_OPEN_DURABLE_BEGIN");
            }
            write(current, frame);
            return new AppendResult(true, lastSequence, "DURABLE");
        });
    }

    private interface Operation<T> { T run() throws IOException; }

    private <T> T locked(T fallback, Operation<T> operation) {
        synchronized (FILE_GUARD) {
            try (RandomAccessFile file = new RandomAccessFile(lock, "rw"); FileLock guard = file.getChannel().lock()) {
                return operation.run();
            } catch (IOException unavailable) {
                error = unavailable instanceof ProtectedCapacity ? PROTECTED_CAPACITY
                        : unavailable.getClass().getSimpleName();
                try (RandomAccessFile reserve = new RandomAccessFile(emergency, "rw")) {
                    if (reserve.length() == EMERGENCY_BYTES) {
                        byte[] marker = ("OBSERVABILITY_DEGRADED|lastSequence=" + lastSequence + "|type=" + error)
                                .getBytes(StandardCharsets.UTF_8);
                        reserve.writeInt(marker.length);
                        reserve.write(marker);
                        reserve.getFD().sync();
                    }
                } catch (IOException ignored) {
                    // The in-memory error still tells the local observer about the unavailable reserve.
                }
                return fallback;
            }
        }
    }

    private String priorEmergencyR35(){
        if(!emergency.isFile())return null;
        try(RandomAccessFile file=new RandomAccessFile(emergency,"r")){
            int n=file.readInt();
            if(n<=0||n>256)return null;
            byte[] bytes=new byte[n];file.readFully(bytes);
            String text=new String(bytes,StandardCharsets.UTF_8);
            return text.matches("OBSERVABILITY_DEGRADED[|]lastSequence=[0-9]+[|]type=[a-zA-Z0-9_]+")?text:null;
        }catch(IOException unreadable){return null;}
    }
    private void write(Readback current, Map<String, Object> frame) throws IOException {
        // A previous emergency is historical evidence. Keep it inside the
        // next durable frame before freeing the emergency slot for reuse.
        String previous=priorEmergencyR35();
        if(previous!=null)frame.put("previousEmergencyR35",previous);
        long sequence = current.sequence + 1;
        frame.put("sequence", sequence);
        byte[] bytes = bytes(frame);
        if (current.validBytes + bytes.length + 8 > LIMIT) {
            rotate(current, frame);
        } else {
            try (RandomAccessFile file = new RandomAccessFile(data, "rw")) {
                if (current.incompleteTail) file.setLength(current.validBytes);
                file.seek(current.validBytes);
                writeFrame(file, bytes);
                file.getFD().sync();
            }
            current.validBytes += bytes.length + 8;
            current.incompleteTail = false;
            current.frames.add(frame);
        }
        current.sequence = lastSequence = sequence;
        if(previous!=null){
            try{
                Readback reopened=read(data);
                if(reopened.sequence==sequence&&previous.equals(reopened.frames.get(reopened.frames.size()-1).get("previousEmergencyR35"))
                        &&previous.equals(priorEmergencyR35())){
                    try(RandomAccessFile file=new RandomAccessFile(emergency,"rw")){
                        file.writeInt(0);file.getFD().sync();
                    }
                    error="";
                }
            }catch(IOException interrupted){error="R35_EMERGENCY_RELEASE_PENDING";}
        }
    }

    private void rotate(Readback current, Map<String, Object> next) throws IOException {
        Set<String> retainedTokens = new LinkedHashSet<>(openTokens(current.frames).keySet());
        Set<String> firstFaults = new LinkedHashSet<>();
        Map<String, Integer> tokenRecords = new HashMap<>();
        for (Map<String, Object> frame : current.frames) {
            String token = (String) frame.get("token");
            tokenRecords.merge(token, 1, Integer::sum);
            Object outcome = frame.get("outcome");
            if (("BUG".equals(outcome) || "FATAL".equals(outcome) || "MISSING_SOURCE".equals(outcome))
                    && firstFaults.add((String) frame.get("stage"))) retainedTokens.add(token);
        }
        // Keep the current circuit result hot. Older closed reservations can be
        // read from their verified segment if the same dependency returns.
        int ownerEnds = 0;
        for (int i = current.frames.size() - 1; i >= 0; i--) {
            Map<String,Object> frame = current.frames.get(i);
            String token = (String) frame.get("token");
            if (i >= current.frames.size() - 64 || tokenRecords.get(token) != 2) retainedTokens.add(token);
            if (!identity.sourceCommit.equals(frame.get("sourceCommit"))) continue;
            if (ownerEnds < 3 && "OWNER_BEGIN".equals(frame.get("stage")) && "END".equals(frame.get("record"))) {
                retainedTokens.add(token);
                ownerEnds++;
            }
        }
        List<Map<String, Object>> kept = new ArrayList<>();
        List<Map<String, Object>> closed = new ArrayList<>();
        long required = 0;
        for (Map<String, Object> item : current.frames) {
            if (retainedTokens.contains(item.get("token"))) {
                kept.add(item);
                required += bytes(item).length + 8;
            } else {
                closed.add(item);
            }
        }
        if (closed.isEmpty()) throw new ProtectedCapacity();
        File archive = seal(closed);
        next.put("closedSegmentSha256", archiveHash(archive));
        next.put("closedSegmentBytes", StartupArchiveR35.original(archive).length);
        next.put("closedSegmentFrames", closed.size());
        next.put("closedSegmentFirst", sequence(closed.get(0)));
        next.put("closedSegmentLast", sequence(closed.get(closed.size() - 1)));
        if (required + bytes(next).length + 8 > LIMIT) throw new ProtectedCapacity();
        File part = File.createTempFile("r341-rotation-", ".frames", data.getParentFile());
        try {
            try (RandomAccessFile file = new RandomAccessFile(part, "rw")) {
                for (Map<String, Object> item : kept) writeFrame(file, bytes(item));
                writeFrame(file, bytes(next));
                file.getFD().sync();
                required = file.length();
            }
            if (!part.renameTo(data)) throw new IOException("R341_JOURNAL_REPLACE");
            forceDirectory(data.getParentFile());
            current.frames.clear();
            current.frames.addAll(kept);
            current.frames.add(next);
            current.validBytes = required;
            current.incompleteTail = false;
        } finally {
            part.delete();
        }
    }

    private File seal(List<Map<String, Object>> closed) throws IOException {
        File directory = archiveDirectoryR35(data.getParentFile());
        initializeDirectory(directory);
        File part = File.createTempFile("r341-archive-", ".part", data.getParentFile());
        try {
            try (RandomAccessFile file = new RandomAccessFile(part, "rw")) {
                for (Map<String, Object> frame : closed) writeFrame(file, bytes(frame));
                file.getFD().sync();
            }
            String hash = StatsR27.sha256(StorageBudgetR31.readBounded(part, LIMIT));
            File target = new File(directory, journalOwner + "-" + hash + ".frames");
            target=StartupArchiveR35.publish(part,target);
            forceDirectory(directory);
            forceDirectory(data.getParentFile());
            if (readArchive(target).size() != closed.size()) throw new IOException("R341_JOURNAL_ARCHIVE_READBACK");
            return target;
        } finally {
            part.delete();
        }
    }

    // User zero can route /data/user/0 through /data/data on Android 10.
    // Resolve only that system alias, before creating or listing closed-frames.
    // Keep the archive's per-entry checks on canonical paths, including gzip.
    static File archiveDirectoryR35(File root, File userZero, File data) throws IOException {
        final File owner;
        try {
            owner = ReportJobJournalCP12.atomicTarget(root, userZero, data);
        } catch (IOException refused) {
            throw new IOException("R35_JOURNAL_LINK", refused);
        }
        File directory = new File(owner, ARCHIVE_DIRECTORY);
        if (!directory.equals(directory.getCanonicalFile())) throw new IOException("R35_JOURNAL_LINK");
        return directory;
    }

    private static File archiveDirectoryR35(File root) throws IOException {
        return archiveDirectoryR35(root, new File("/data/user/0"), new File("/data/data"));
    }

    static File[] archivedFrames(File root, String owner) throws IOException {
        if (!owner.matches("[a-z0-9_-]{1,32}")) throw new IOException("R341_JOURNAL_OWNER");
        File directory = archiveDirectoryR35(root);
        if (!directory.exists()) return new File[0];
        return StartupArchiveR35.segments(directory,owner);
    }

    static String archiveHash(File archive) {
        String name = archive.getName();
        return name.substring(name.length() - 71, name.length() - 7);
    }

    static List<Map<String, Object>> readArchive(File archive) throws IOException {
        return decodeClosedR35(StartupArchiveR35.original(archive));
    }

    static List<Map<String,Object>> decodeClosedR35(byte[] raw)throws IOException{
        Readback segment = decodeR35(raw);
        Set<Object> tokens = new LinkedHashSet<>();
        for (Map<String, Object> frame : segment.frames) {
            Object token = frame.get("token");
            boolean paired = "BEGIN".equals(frame.get("record")) ? tokens.add(token) : tokens.remove(token);
            if (!paired) throw new IOException("R341_JOURNAL_ARCHIVE_TOKEN");
        }
        if (segment.incompleteTail || !tokens.isEmpty()) {
            throw new IOException("R341_JOURNAL_ARCHIVE_INCOMPLETE");
        }
        return segment.frames;
    }

    private static long sequence(Map<String, Object> frame) {
        return ((Number) frame.get("sequence")).longValue();
    }

    static void forceDirectory(File directory) throws IOException {
        try {
            FileDescriptor parent = Os.open(directory.getPath(), OsConstants.O_RDONLY, 0);
            try { Os.fsync(parent); } finally { Os.close(parent); }
        } catch (android.system.ErrnoException unavailable) {
            throw new IOException("R341_JOURNAL_DIRECTORY_FORCE", unavailable);
        }
    }

    private static byte[] bytes(Map<String, Object> fields) throws IOException {
        byte[] bytes = JsonR27.write(fields).getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 1 || bytes.length > MAX_FRAME) throw new IOException("R341_FRAME_SIZE");
        return bytes;
    }

    private static void writeFrame(RandomAccessFile file, byte[] bytes) throws IOException {
        CRC32 crc = new CRC32();
        crc.update(bytes);
        file.writeInt(bytes.length);
        file.writeInt((int) crc.getValue());
        file.write(bytes);
    }

    private static Readback read(File path) throws IOException {
        if (!path.isFile()) return new Readback();
        if(path.length()>LIMIT+MAX_FRAME+8)throw new IOException("R341_JOURNAL_LIMIT");
        return decodeR35(StorageBudgetR31.readBounded(path,LIMIT+MAX_FRAME+8));
    }
    @SuppressWarnings("unchecked")
    private static Readback decodeR35(byte[] bytes)throws IOException{
        Readback result=new Readback();
        try(java.io.DataInputStream file=new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes))){
            while (file.available() > 0) {
                if (file.available() < 8) { result.incompleteTail = true; break; }
                int size = file.readInt();
                int checksum = file.readInt();
                if (size < 1 || size > MAX_FRAME) throw new IOException("R341_FRAME_SIZE");
                if (file.available() < size) { result.incompleteTail = true; break; }
                byte[] raw = new byte[size];
                file.readFully(raw);
                CRC32 crc = new CRC32();
                crc.update(raw);
                if ((int) crc.getValue() != checksum) throw new IOException("R341_FRAME_CRC");
                try {
                    Map<String, Object> entry = (Map<String, Object>) JsonR27.parse(new String(raw, StandardCharsets.UTF_8));
                    long seq = ((Number) entry.get("sequence")).longValue();
                    if (!SCHEMA.equals(entry.get("schema")) || seq <= result.sequence) {
                        throw new IOException("R341_FRAME_SEQUENCE");
                    }
                    result.frames.add(entry);
                    result.sequence = seq;
                    result.validBytes = bytes.length-file.available();
                } catch (RuntimeException malformed) {
                    throw new IOException("R341_FRAME_PAYLOAD", malformed);
                }
            }
        }
        return result;
    }

    private static Map<String, Map<String, Object>> openTokens(List<Map<String, Object>> frames) {
        Map<String, Map<String, Object>> open = new LinkedHashMap<>();
        for (Map<String, Object> frame : frames) {
            String token = (String) frame.get("token");
            if ("BEGIN".equals(frame.get("record"))) open.put(token, frame);
            else open.remove(token);
        }
        return open;
    }

    private static String bounded(String value) {
        if (value == null) return "";
        String clean = value.replaceAll("[^A-Za-z0-9_.,:@+/-]", "_");
        return clean.length() <= 96 ? clean : clean.substring(0, 96);
    }
}
