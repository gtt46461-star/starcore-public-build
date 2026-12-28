package com.ethk3.novaonepro;

/** A page may be submitted once more only after a pre-callback admission refusal.
 * Never loop over committed history, bootstrap a suffix here, or infer rollback from message text. */
final class HistoryAdmissionR24 {
    private HistoryAdmissionR24() {}
    interface Writer {
        Integer enter(String operation, DatabaseCoordinator.WriteCallable<Integer> page);
    }
    interface Recovery {
        boolean drain();
    }

    /**
     * Only an idle background producer may take this pre-admission turn. Each slice
     * is a separate call through the existing Health writer. The caller grants no
     * page admission. The coordinator will check the actual queue again.
     */
    static void makeRoom(java.util.function.BooleanSupplier idle,
                         java.util.function.BooleanSupplier blocked,
                         java.util.function.IntSupplier drain,
                         java.util.function.LongSupplier monotonicMillis) {
        long start = monotonicMillis.getAsLong();
        // At most eight independently fenced, up-to-four-row slices. No sleeps,
        // no retry on an ambiguous outcome, no lock across the intervening checks.
        for (int slice = 0; slice < 8; ++slice) {
            if (Thread.currentThread().isInterrupted() || !blocked.getAsBoolean() || !idle.getAsBoolean()) return;
            long elapsed = monotonicMillis.getAsLong() - start;
            if (elapsed < 0 || elapsed >= 800L || drain.getAsInt() <= 0) return;
        }
    }

    static boolean pendingWriterDrain(String operation, DatabaseCoordinator.WriteRejectedR31 refusal) {
        Throwable cause=refusal.getCause();
        return operation.equals(refusal.operation) && "RESOURCE_QUEUE".equals(refusal.category)
                && "ADMISSION".equals(refusal.phase)
                && refusal.commitOutcome==DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                && cause!=null && cause.getClass()==IllegalStateException.class
                && "R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN".equals(cause.getMessage());
    }

    static Integer submit(String operation, DatabaseCoordinator.WriteCallable<Integer> page,
                          Writer writer, Recovery recovery) {
        if (!"R914_DRAW_HISTORY_BATCH".equals(operation)) return writer.enter(operation, page);
        final boolean[] entered = {false};
        try {
            return writer.enter(operation, db -> {
                entered[0] = true;
                return page.call(db);
            });
        } catch (DatabaseCoordinator.WriteRejectedR31 refusal) {
            if (entered[0] || !pendingWriterDrain(operation,refusal)) throw refusal;
            try {
                if (!recovery.drain()) throw refusal;
                return writer.enter(operation, page);
            } catch (RuntimeException failed) {
                if (failed != refusal) failed.addSuppressed(refusal);
                throw failed;
            }
        }
    }
}
