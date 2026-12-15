package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

/** A source admission is local to one prepared evolution payload and one worker lease.
 * Its page writes are invisible to the live reader. Publication is a new admission and
 * still executes the original cursor, pinned-input, guard and writer-fence checks. */
final class SubmissionSourceR24 {
    final long revision;
    final String latest;
    private final RuntimeCoordinatorR26.Claim claim;
    private final String payload;
    private final int step;
    private final boolean staging;

    private SubmissionSourceR24(SQLiteDatabase db, RuntimeCoordinatorR26.Claim claim,
                                 String payload, int step, boolean staging) {
        if (claim == null || !"r27-evolution".equals(claim.task) || claim.owner == null
                || payload == null || payload.length() != 64
                || step < 0 || step >= EvolutionLoopR27.STEPS.length)
            throw new IllegalArgumentException("R24_UNBOUND_EVOLUTION_INPUT");
        this.claim = claim;
        this.payload = payload;
        this.step = step;
        this.staging = staging;
        CooperativeContinuationR26.poll();
        // One SQLite statement observes one snapshot, including during a draw append.
        try (Cursor c = db.rawQuery("SELECT generation,(SELECT issue FROM draws WHERE dirty=0 "+
                "ORDER BY issue DESC LIMIT 1) FROM "+SchemaR27.LIVE_SOURCE_REVISION+" WHERE singleton=1",null)) {
            if (!c.moveToFirst() || c.isNull(0) || c.getLong(0) < 0)
                throw new IllegalStateException("R24_EVOLUTION_SOURCE_UNAVAILABLE");
            revision = c.getLong(0);
            latest = c.getString(1);
        }
        CooperativeContinuationR26.poll();
    }

    static SubmissionSourceR24 forGroup(SQLiteDatabase db, RuntimeCoordinatorR26.Claim claim,
                    EvolutionPublicationStoreR31.Prepared publication, int step) {
        return open(db,claim,publication.task,publication.owner,publication.fence,publication.id,step);
    }
    static SubmissionSourceR24 open(SQLiteDatabase db, RuntimeCoordinatorR26.Claim claim,
                    String task, String owner, long fence, String id, int step) {
        if (claim == null || !claim.task.equals(task) || claim.owner == null
                || !claim.owner.equals(owner) || claim.fence != fence)
            throw new IllegalStateException("R24_EVOLUTION_PAYLOAD_LEASE_MISMATCH");
        return new SubmissionSourceR24(db,claim,id,step,true);
    }
    SubmissionSourceR24 publication(SQLiteDatabase db, RuntimeCoordinatorR26.Claim current) {
        if (!staging || claim != current) throw new IllegalStateException("R24_EVOLUTION_LEASE_CHANGED");
        return new SubmissionSourceR24(db,current,payload,step,false);
    }
    void require(RuntimeCoordinatorR26.Claim current,String op,String input,int page) {
        if (current == claim && (staging
                ? page >= 0 && ("EVOLUTION_STAGING_"+step+"_"+page).equals(op)
                            && (payload+"|slice="+page).equals(input)
                : page == -1 && ("EVOLUTION_STEP_"+EvolutionLoopR27.STEPS[step]).equals(op)
                            && payload.equals(input))) return;
        throw new IllegalStateException("R24_EVOLUTION_SOURCE_MISMATCH");
    }
}
