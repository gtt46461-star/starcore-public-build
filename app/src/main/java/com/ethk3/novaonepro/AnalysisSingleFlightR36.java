package com.ethk3.novaonepro;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Process-wide R3.6 analysis owner. It owns only in-memory execution state; durable request truth
 * belongs to AnalysisRequestStoreR36.
 */
public final class AnalysisSingleFlightR36 {
    private static final AnalysisSingleFlightR36 INSTANCE = new AnalysisSingleFlightR36();
    private static final AtomicLong EXECUTION_SEQUENCE = new AtomicLong(0L);
    private final Object lock = new Object();
    private Lease owner;
    private Request latestPending;
    private int active;
    private int maximum;
    public enum PhaseR31 { PREPARE, INFER, COMMIT, PUBLISHED }
    /** Same-owner cooperative budgets. Repeated pulses and wall-clock changes cannot extend a phase. */
    public static final class PhaseBudgetR31 {
        private final java.util.function.LongSupplier clock;private final long fixedDeadline;
        private PhaseR31 phase;private long entered,deadline,selectionMono;private boolean committed;
        private final java.util.List<java.util.Map<String,Object>> spans=new java.util.ArrayList<>();
        public PhaseBudgetR31(long fixedDeadline,java.util.function.LongSupplier clock){if(clock==null)throw new IllegalArgumentException("R31_PHASE_CLOCK_REQUIRED");this.clock=clock;this.fixedDeadline=fixedDeadline>0?fixedDeadline:Long.MAX_VALUE;}
        public synchronized void begin(PhaseR31 next,long allowanceMs){
            if(committed)return;if(next==null||allowanceMs<=0)throw new IllegalArgumentException("R31_PHASE_BUDGET_REQUIRED");
            if(phase==next)return;if(phase!=null&&next.ordinal()<phase.ordinal())throw new IllegalStateException("R31_ANALYSIS_PHASE_REGRESSION");
            long now=clock.getAsLong();closeSpan(now);phase=next;entered=now;if(next==PhaseR31.INFER)selectionMono=now;deadline=Math.min(fixedDeadline,now+allowanceMs);
        }
        private void closeSpan(long now){if(phase==null)return;java.util.Map<String,Object> row=new java.util.LinkedHashMap<>();row.put("phase",phase.name());row.put("startedMonoMs",entered);row.put("endedMonoMs",now);row.put("deadlineMonoMs",deadline);row.put("overBudget",now>deadline);if(spans.size()<4)spans.add(java.util.Collections.unmodifiableMap(row));}
        public synchronized String exceeded(){if(committed)return "";long now=clock.getAsLong();if(now>=fixedDeadline)return "FIXED_PREDRAW_DEADLINE";return phase!=null&&now>deadline?"PHASE_BUDGET_"+phase.name():"";}
        public synchronized void published(){if(committed)return;closeSpan(clock.getAsLong());committed=true;phase=PhaseR31.PUBLISHED;}
        public synchronized java.util.Map<String,Object> snapshot(){java.util.Map<String,Object> row=new java.util.LinkedHashMap<>();row.put("phase",phase==null?"NOT_STARTED":phase.name());row.put("fixedDeadlineMonoMs",fixedDeadline);row.put("phaseDeadlineMonoMs",phase==null?null:deadline);row.put("committed",committed);row.put("spans",java.util.Collections.unmodifiableList(new java.util.ArrayList<>(spans)));row.put("sourceChoice","FULL_REGISTERED_RUNTIME");row.put("selectionMonoMs",selectionMono==0?null:selectionMono);row.put("fastFallback","UNSUPPORTED_UNTIL_PREREGISTERED_QUALIFIED_IMPLEMENTATION");return java.util.Collections.unmodifiableMap(row);}
    }

    private AnalysisSingleFlightR36() {}

    public static AnalysisSingleFlightR36 shared() {
        return INSTANCE;
    }

    public SubmitResult submit(Request request) {
        if (request == null || !request.valid())
            throw new IllegalArgumentException("R36_REQUEST_INVALID");
        if (request.deadlineMonoAt <= monotonicNowMs())
            throw new IllegalStateException("F01_TARGET_DEADLINE_EXPIRED");
        synchronized (lock) {
            if (owner == null) {
                owner = Lease.acquire(request);
                RealtimePressureGateR811.beginAnalysis();
                RealtimePressureGateR811.beginCrossProcess(owner.ownerId,owner.request.generation);
                active++;
                maximum = Math.max(maximum, active);
                if (active != 1) throw new IllegalStateException("R36_ACTIVE_NE_1");
                return SubmitResult.start(owner);
            }
            boolean replacesSameTarget = owner.targetIssue.equals(request.targetIssue)
                    && request.generation > owner.request.generation;
            if ((!owner.targetIssue.equals(request.targetIssue) || replacesSameTarget)
                    && (latestPending == null
                            || TargetIssueResolver.compare(
                                            request.targetIssue, latestPending.targetIssue)
                                    > 0
                            || (request.targetIssue.equals(latestPending.targetIssue)
                                && request.generation > latestPending.generation))) {
                latestPending = request;
            }
            boolean oldAlreadyOpened = TargetIssueResolver.compare(request.baseIssue, owner.targetIssue) >= 0;
            if (TargetIssueResolver.compare(request.targetIssue, owner.targetIssue) > 0
                    && (oldAlreadyOpened || owner.request.deadlineMonoAt <= monotonicNowMs())) {
                owner.token.requestCancelOnce("NEWER_TARGET:" + request.targetIssue);
            }
            return SubmitResult.queued(
                    owner.targetIssue, latestPending == null ? "" : latestPending.targetIssue);
        }
    }

    public Request releaseAndTakeNext(Lease lease) {
        synchronized (lock) {
            if (owner != lease) return null;
            RealtimePressureGateR811.endCrossProcess(lease.ownerId,lease.request.generation);
            owner = null;
            active = Math.max(0, active - 1);
            RealtimePressureGateR811.endAnalysis();
            Request next = latestPending;
            latestPending = null;
            return next;
        }
    }

    /** Cooperative cancellation only; it never creates a replacement owner. */
    public boolean cancelIfNoProgress(long elapsedClockInputMs) {
        final long nowMonoMs = normalizeElapsedClockInput(elapsedClockInputMs);
        synchronized (lock) {
            if (owner == null || owner.token.isCanonicalCommitted()) return false;
            long idle = Math.max(0L, nowMonoMs - owner.token.lastProgressAt());
            return idle >= AppConfig.R36_NO_PROGRESS_CANCEL_MS
                    && owner.token.requestCancelOnce("NO_PROGRESS_" + idle + "MS");
        }
    }

    public Lease currentLease() {
        synchronized (lock) {
            return owner;
        }
    }

    /**
     * Releases an execution owner only when its bound worker is proven dead (or the owning
     * HandlerThread is proven dead before binding). This is not timeout-based parallel rescue:
     * the old execution is physically incapable of continuing before the active count is lowered.
     */
    public ReapResult reapDeadWorker(long elapsedClockInputMs, boolean owningHandlerThreadDead) {
        final long nowMonoMs = normalizeElapsedClockInput(elapsedClockInputMs);
        synchronized (lock) {
            if (owner == null) return ReapResult.none("NO_OWNER");
            if (owner.token.isCanonicalCommitted())
                return ReapResult.none("CANONICAL_COMMITTED_AWAIT_FINALLY");
            Thread worker = owner.token.workerThread();
            boolean boundWorkerDead = worker != null && !worker.isAlive();
            boolean queuedOnDeadHandler =
                    worker == null
                            && owningHandlerThreadDead
                            && nowMonoMs - owner.acquiredMonoAt >= 1000L;
            if (!boundWorkerDead && !queuedOnDeadHandler)
                return ReapResult.none(worker == null ? "WORKER_NOT_BOUND" : "WORKER_ALIVE");
            Lease released = owner;
            RealtimePressureGateR811.endCrossProcess(released.ownerId,released.request.generation);
            released.token.requestCancelOnce(
                    boundWorkerDead ? "BOUND_WORKER_DIED" : "OWNING_HANDLER_DIED_BEFORE_BIND");
            owner = null;
            active = Math.max(0, active - 1);
            RealtimePressureGateR811.endAnalysis();
            Request next = latestPending;
            latestPending = null;
            return new ReapResult(true, "DEAD_WORKER_REAPED", released, next);
        }
    }

    public int activeCount() {
        synchronized (lock) {
            return active;
        }
    }

    public int maximumObserved() {
        synchronized (lock) {
            return maximum;
        }
    }

    public String pendingTarget() {
        synchronized (lock) {
            return latestPending == null ? "" : latestPending.targetIssue;
        }
    }

    /** Package-private deterministic reset used only by host tests. */
    void resetForTests() {
        synchronized (lock) {
            if (owner != null) RealtimePressureGateR811.endAnalysis();
            owner = null;
            latestPending = null;
            active = 0;
            maximum = 0;
        }
    }

    public static final class Request {
        public final String baseIssue, targetIssue, reason, requestHash, historyHash;
        public final long generation, requestAt, deadlineAt, requestMonoAt, deadlineMonoAt;

        private static final java.util.LinkedHashMap<String,Long> DEADLINE_MONO_F01 =
                new java.util.LinkedHashMap<String,Long>();
        static synchronized long freezeDeadlineMonoF01(String base,String target,long wall,long candidate) {
            String key=base+"|"+target+"|"+wall;
            Long previous=DEADLINE_MONO_F01.get(key);
            long fixed=previous==null?candidate:Math.min(previous.longValue(),candidate);
            DEADLINE_MONO_F01.put(key,fixed);
            while(DEADLINE_MONO_F01.size()>128)DEADLINE_MONO_F01.remove(DEADLINE_MONO_F01.keySet().iterator().next());
            return fixed;
        }
        private Request(Request original,String hash,long fixedWall) {
            baseIssue=original.baseIssue;targetIssue=original.targetIssue;generation=original.generation;
            requestAt=original.requestAt;deadlineAt=fixedWall;requestMonoAt=original.requestMonoAt;
            long candidate=fixedWall<=0L?0L:monotonicNowMs()+Math.max(0L,fixedWall-System.currentTimeMillis());
            deadlineMonoAt=fixedWall==original.deadlineAt?original.deadlineMonoAt:
                    freezeDeadlineMonoF01(baseIssue,targetIssue,fixedWall,Math.min(original.deadlineMonoAt,candidate));
            reason=original.reason;requestHash=original.requestHash;historyHash=safe(hash);
        }
        public Request withDeadlineAtF01(long fixedWall) {
            if(fixedWall<=0L)throw new IllegalArgumentException("F01_REQUEST_FIXED_DEADLINE_INVALID");
            if(fixedWall==deadlineAt)return this;
            return new Request(this,historyHash,fixedWall);
        }

        public Request(
                String base,
                String target,
                long generation,
                long requestAt,
                long deadlineAt,
                String reason,
                String requestHash,
                String historyHash) {
            baseIssue = safe(base);
            targetIssue = safe(target);
            this.generation = generation;
            this.requestAt = requestAt;
            this.deadlineAt = deadlineAt;
            long wallNow = System.currentTimeMillis();
            long monoNow = monotonicNowMs();
            long age = requestAt <= 0L ? 0L : Math.max(0L, wallNow - requestAt);
            requestMonoAt = Math.max(0L, monoNow - age);
            deadlineMonoAt = deadlineAt <= 0L ? 0L : freezeDeadlineMonoF01(baseIssue,targetIssue,deadlineAt,
                    monoNow + Math.max(0L, deadlineAt - wallNow));
            this.reason = safe(reason);
            this.requestHash = safe(requestHash);
            this.historyHash = safe(historyHash);
        }

        public boolean valid() {
            TargetIssueResolver.Resolution x = TargetIssueResolver.exact(baseIssue, targetIssue);
            return x.valid && generation > 0L && requestAt > 0L && requestHash.length() == 64;
        }

        public long earlyEndR35(){
            return LiveWindowR35.end(baseIssue,targetIssue,deadlineAt);
        }
        public long cutoffR35(){return Math.max(0L,earlyEndR35()-1000L);}
        public long earlyMonoR35(){
            long end=earlyEndR35();
            return end<=0L?0L:Math.max(0L,deadlineMonoAt-(deadlineAt-end));
        }
        public boolean eligibleR35(long wall,long mono,long reserve){
            long end=earlyEndR35(),stop=earlyMonoR35();
            return end>0&&stop>0&&wall>=requestAt&&wall>=Math.max(deadlineAt-60000L,
                    com.ethk3.novaonepro.research.slowstage.StageClock.due(baseIssue))
                    &&requestAt<end-1000L&&reserve>=0&&wall<=end-reserve&&mono<=stop-reserve
                    &&LiveWindowR35.stable((end-wall)-(stop-mono))&&LiveWindowR35.stable(TimeSourceR811.detectSkew().deltaMs);
        }

        public String attemptId() {
            return requestHash.substring(0, 24) + "-" + generation;
        }

        public Request withHistoryHash(String hash) {
            return new Request(this,safe(hash),deadlineAt);
        }
    }

    public static final class Lease {
        public final Request request;
        public final String baseIssue, targetIssue, ownerId;
        public final long acquiredAt, acquiredMonoAt;
        public final CancellationToken token;

        private Lease(Request request) {
            this.request = request;
            baseIssue = request.baseIssue;
            targetIssue = request.targetIssue;
            acquiredAt = System.currentTimeMillis();
            acquiredMonoAt = monotonicNowMs();
            long sequence = EXECUTION_SEQUENCE.incrementAndGet();
            ownerId =
                    V51ChecksumEngine.sha256(
                                    "R366_EXECUTION_LEASE|"
                                            + request.attemptId()
                                            + '|'
                                            + acquiredAt
                                            + '|'
                                            + acquiredMonoAt
                                            + '|'
                                            + sequence
                                            + '|'
                                            + Thread.currentThread().getId())
                            .substring(0, 32);
            long executionEnd=request.earlyMonoR35();
            token = new CancellationToken(targetIssue, acquiredMonoAt,executionEnd>0?executionEnd:request.deadlineMonoAt);
            token.pressureOwnerCP4=ownerId;token.pressureGenerationCP4=request.generation;
        }

        static Lease acquire(Request request) {
            return new Lease(request);
        }

        public void bindCurrentThread() {
            token.bindWorker(Thread.currentThread());
        }
    }

    public static final class ReapResult {
        public final boolean reaped;
        public final String status;
        public final Lease released;
        public final Request next;

        ReapResult(boolean reaped, String status, Lease released, Request next) {
            this.reaped = reaped;
            this.status = safe(status);
            this.released = released;
            this.next = next;
        }

        static ReapResult none(String status) {
            return new ReapResult(false, status, null, null);
        }
    }

    public static final class SubmitResult {
        public final boolean startNow, queued;
        public final Lease lease;
        public final String ownerTarget, pendingTarget;

        private SubmitResult(
                boolean start, boolean queued, Lease lease, String owner, String pending) {
            startNow = start;
            this.queued = queued;
            this.lease = lease;
            ownerTarget = safe(owner);
            pendingTarget = safe(pending);
        }

        static SubmitResult start(Lease lease) {
            return new SubmitResult(true, false, lease, lease.targetIssue, "");
        }

        static SubmitResult queued(String owner, String pending) {
            return new SubmitResult(false, true, null, owner, pending);
        }
    }

    public static final class CancellationToken {
        private final String targetIssue;
        private boolean cancelRequested, canonicalCommitted;
        private boolean finalizing;
        private String cancelReason = "", stage = "ACQUIRED";
        private long lastProgressMonoAt, lastDurablePulseWallAt;
        private final long durableDeadlineMonoR35;
        private long lastDurableMonoR35, pulseIntervalR35;
        private Thread workerThread;
        private String pressureOwnerCP4="";
        private long pressureGenerationCP4;
        private final PhaseBudgetR31 phaseBudgetR31;

        CancellationToken(String target, long now) {
            this(target,now,Long.MAX_VALUE);
        }
        CancellationToken(String target,long now,long deadline) {
            targetIssue = safe(target);
            lastProgressMonoAt = now;
            durableDeadlineMonoR35 = deadline;
            schedulePulseR35(System.currentTimeMillis(), now, Long.MAX_VALUE);
            phaseBudgetR31=new PhaseBudgetR31(deadline,AnalysisSingleFlightR36::monotonicNowMs);
        }
        public synchronized void beginPhaseR31(PhaseR31 phase,long allowanceMs){checkPhaseR31();phaseBudgetR31.begin(phase,allowanceMs);checkPhaseR31();if(cancelRequested&&!canonicalCommitted)throw new CancelledBeforeCommitException(targetIssue,stage,cancelReason);}
        public synchronized java.util.Map<String,Object> phaseSnapshotR31(){return phaseBudgetR31.snapshot();}
        private void checkPhaseR31(){String exceeded=phaseBudgetR31.exceeded();if(!canonicalCommitted&&!exceeded.isEmpty())requestCancelOnce("R31_"+exceeded);}

        public synchronized void pulse(String value) {
            if (canonicalCommitted) return;
            stage = safe(value);
            lastProgressMonoAt = monotonicNowMs();
        }

        synchronized void bindWorker(Thread worker) {
            if (worker == null) throw new IllegalArgumentException("R368_WORKER_NULL");
            if (workerThread != null && workerThread != worker && workerThread.isAlive())
                throw new IllegalStateException("R368_WORKER_REBIND_FORBIDDEN");
            workerThread = worker;
            stage = "WORKER_BOUND";
            lastProgressMonoAt = monotonicNowMs();
        }

        synchronized Thread workerThread() {
            return workerThread;
        }

        public synchronized boolean requestCancelOnce(String reason) {
            if (canonicalCommitted || cancelRequested) return false;
            String normalized = safe(reason);
            if (finalizing && normalized.startsWith("NEWER_TARGET:")) return false;
            cancelRequested = true;
            cancelReason = normalized;
            return true;
        }

        /** Linearization point: only a later supersede is deferred, never a hard failure. */
        public synchronized void enterFinalization() {
            if (canonicalCommitted) return;
            checkPhaseR31();phaseBudgetR31.begin(PhaseR31.COMMIT,1000L);checkPhaseR31();
            if (cancelRequested) {
                throw new CancelledBeforeCommitException(targetIssue, stage, cancelReason);
            }
            finalizing = true;
            stage = "PREDRAW_FINALIZING";
            lastProgressMonoAt = monotonicNowMs();
        }

        public synchronized boolean isFinalizing() {
            return finalizing && !canonicalCommitted;
        }

        public synchronized void checkpoint(String value) {
            checkPhaseR31();
            RealtimePressureGateR811.renewCrossProcess(pressureOwnerCP4,pressureGenerationCP4);
            if (!canonicalCommitted) RuntimeResourceAuditR927.checkpoint(value);
            pulse(value);
            if (cancelRequested && !canonicalCommitted) {
                throw new CancelledBeforeCommitException(targetIssue, stage, cancelReason);
            }
        }

        public synchronized void markCanonicalCommitted() {
            phaseBudgetR31.published();
            canonicalCommitted = true;
            cancelRequested = false;
            stage = "CANONICAL_COMMITTED";
            lastProgressMonoAt = monotonicNowMs();
        }

        public synchronized boolean isCanonicalCommitted() {
            return canonicalCommitted;
        }

        public synchronized long lastProgressAt() {
            return lastProgressMonoAt;
        }

        // A 10-second timer alone never fires in the 5-second live window.
        // Aim for the midpoint of this particular grant. The store separately
        // fences expiry and takeover on the writer, including the forced pulse.
        private void schedulePulseR35(long wall,long mono,long grantedUntil) {
            lastDurablePulseWallAt=wall;
            lastDurableMonoR35=mono;
            long end=R36AnalysisLeasePolicyR365.leaseUntil(mono,durableDeadlineMonoR35);
            long left=Math.min(Math.max(0L,end-mono),Math.max(0L,grantedUntil-wall));
            pulseIntervalR35=Math.min(10000L,left/2L);
        }

        synchronized void recordDurableClaimR35(long wall,long grantedUntil) {
            schedulePulseR35(wall,monotonicNowMs(),grantedUntil);
        }

        public synchronized boolean claimDurablePulse(long now, boolean force) {
            long mono=monotonicNowMs();
            if (!force && now>=lastDurablePulseWallAt && mono>=lastDurableMonoR35
                    && now-lastDurablePulseWallAt<pulseIntervalR35 && mono-lastDurableMonoR35<pulseIntervalR35)
                return false;
            schedulePulseR35(now,mono,Long.MAX_VALUE);
            return true;
        }

        public synchronized String stage() {
            return stage;
        }

        public synchronized String cancelReason() {
            return cancelReason;
        }

        public synchronized boolean supersededByNewerTarget() {
            return cancelReason.startsWith("NEWER_TARGET:");
        }
    }

    public static final class CancelledBeforeCommitException extends RuntimeException {
        CancelledBeforeCommitException(String target, String stage, String reason) {
            super(
                    "R36_CANCELLED_BEFORE_COMMIT|target="
                            + safe(target)
                            + "|stage="
                            + safe(stage)
                            + "|reason="
                            + safe(reason));
        }
    }

    /**
     * Compatibility bridge for retained callers that historically passed wall-clock epoch millis.
     * New elapsed decisions are always made in the monotonic clock domain; small synthetic values
     * remain accepted so deterministic host harnesses can advance time without sleeping.
     */
    private static long normalizeElapsedClockInput(long candidateMs) {
        if (candidateMs <= 0L) return monotonicNowMs();
        // Epoch millis is currently ~1e12 while elapsed-realtime milliseconds are far smaller.
        // Treat values beyond ten years as wall-clock input and never subtract them from mono state.
        if (candidateMs > 315360000000L) return monotonicNowMs();
        return candidateMs;
    }

    /** Host-safe and Android-safe monotonic elapsed clock; never use it as persisted epoch time. */
    private static long monotonicNowMs() {
        return Math.max(0L, TimeSourceR811.monoNowMs());
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
