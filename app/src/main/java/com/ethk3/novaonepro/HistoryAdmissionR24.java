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
            Throwable cause = refusal.getCause();
            if (entered[0] || !operation.equals(refusal.operation)
                    || !"RESOURCE_QUEUE".equals(refusal.category)
                    || !"ADMISSION".equals(refusal.phase)
                    || refusal.commitOutcome != DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                    || cause == null || cause.getClass() != IllegalStateException.class
                    || !"R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN".equals(cause.getMessage()))
                throw refusal;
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
