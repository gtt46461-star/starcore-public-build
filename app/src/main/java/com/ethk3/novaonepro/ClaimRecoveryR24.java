package com.ethk3.novaonepro;

/** Pure scheduling decision AFTER independent durable readback. Never grants a lease. */
public final class ClaimRecoveryR24 {
    private ClaimRecoveryR24(){}
    public static boolean permitted(long elapsed,long remaining) {
        return elapsed>=0 && elapsed<=5000 && remaining>=5000;
    }
    static boolean timely(long wall,long mono,long deadline,long endMono,long reserve) {
        if(wall<=0||mono<=0||reserve<0||reserve>5000||deadline<wall||endMono<mono)return false;
        long w=deadline-wall,m=endMono-mono;
        return Math.abs(w-m)<=1000 && permitted(60000-w,w) && permitted(60000-m,m)
                && Math.min(w,m)>=55000+reserve;
    }
    /** Diagnostic only. A refusal has no recovery or authorization semantics.
     * Apply the existing predicate once to the same two clock samples. */
    static String freezeRefusalR24(long wall,long mono,long deadline,long endMono) {
        if(timely(wall,mono,deadline,endMono,0))return null;
        if(wall<=0||mono<=0||deadline<=0||endMono<=0)return "PIT_CLOCK_UNAVAILABLE";
        if(deadline<wall||endMono<mono)return "PIT_DEADLINE";
        long wallLeft=deadline-wall,monoLeft=endMono-mono;
        if(Math.abs(wallLeft-monoLeft)>1000)return "PIT_CLOCK_DISAGREEMENT";
        if(wallLeft>60000||monoLeft>60000)return "PIT_BEFORE_OPEN";
        if(wallLeft<5000||monoLeft<5000)return "PIT_CUTOFF_RESERVE";
        return "PIT_OPEN_WINDOW_EXHAUSTED";
    }
    public enum Next { READ_EXISTING, STOP_DRAWN, STOP_STALE, WAIT_OWNER, HOLD_RECONCILE,
        REJECT_FAILURE, END_BUDGET, RETRY_ORIGINAL_ONCE }
    public static Next plan(DatabaseCoordinator.TransactionResult<?> attempt,
            R36AnalysisLeasePolicyR365.Decision reread, boolean timeTrusted, long nowWall,
            long nowMono, long deadlineWall, long deadlineMono, long reserveMs, int retries) {
        if (reread==null) return Next.HOLD_RECONCILE;
        switch(reread) {
            case CANONICAL_ALREADY: return Next.READ_EXISTING;
            case TARGET_ALREADY_DRAWN: return Next.STOP_DRAWN;
            case STALE_REQUEST: case TERMINAL: return Next.STOP_STALE;
            case DEFER_ACTIVE_OWNER: case NOT_DUE: return Next.WAIT_OWNER;
            case CLAIM_AVAILABLE: break;
            default: return Next.HOLD_RECONCILE;
        }
        if (attempt==null || attempt.success || attempt.replay ||
                !(attempt.failureCause instanceof DatabaseCoordinator.WriteRejectedR31))
            return Next.HOLD_RECONCILE;
        DatabaseCoordinator.WriteRejectedR31 cause=(DatabaseCoordinator.WriteRejectedR31)attempt.failureCause;
        if (!"R366_ANALYSIS_CLAIM".equals(cause.operation)
                || cause.commitOutcome!=DatabaseCoordinator.CommitOutcome.ROLLED_BACK)
            return Next.HOLD_RECONCILE;
        if (!"WAIT".equals(cause.phase) || !"TEMP_TIMEOUT".equals(cause.category)
                || !(cause.getCause() instanceof IllegalStateException)
                || !"CP3_DB_BUSY_DEADLINE".equals(cause.getCause().getMessage())
                || cause.getCause().getCause()!=null || cause.getSuppressed().length!=0
                || cause.getCause().getSuppressed().length!=0)
            return Next.REJECT_FAILURE;
        if(!timeTrusted||Thread.currentThread().isInterrupted()||retries!=0||reserveMs<=0
                ||nowMono<=0||nowWall<=0||deadlineWall<=nowWall||deadlineMono<=nowMono
                ||deadlineWall-nowWall<=5000L||deadlineMono-nowMono<=5000L
                ||deadlineWall-nowWall-5000L<=reserveMs||deadlineMono-nowMono-5000L<=reserveMs)
            return Next.END_BUDGET;
        return Next.RETRY_ORIGINAL_ONCE;
    }
}
