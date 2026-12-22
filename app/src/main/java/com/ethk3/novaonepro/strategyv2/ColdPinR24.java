package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DatabaseCoordinator;
import java.lang.ref.WeakReference;
import java.util.function.BooleanSupplier;

/**
 * A cold writer cannot expand a deleted hot prefix in a transaction. Carry
 * just its identity through the typed rollback. No global flags, path based
 * trust or transfer from the reader, and no reference to an uncommitted row.
 */
final class ColdPinR24 extends Exception {
    private final transient WeakReference<SQLiteDatabase> owner;
    private final String run,contract;
    private final long schema;

    private ColdPinR24(SQLiteDatabase db,String run,String contract){
        super("PIN_DECODE_OUTSIDE_WRITER",null,false,false);
        owner=new WeakReference<>(db);
        this.run=run;this.contract=contract;
        schema=SchemaR27.liveSourceSchemaVersion(db);
    }
    static DatabaseCoordinator.SchemaPendingR31 pending(SQLiteDatabase db,String run,String contract){
        var e=new DatabaseCoordinator.SchemaPendingR31("RESEARCH_INPUT_PIN","PIN_ORIGINAL_RECOVERY_VERIFY");
        e.initCause(new ColdPinR24(db,run,contract));
        return e;
    }
    /** Called after the writer, deadline scope and prepared service turn
     * have all closed. A true result means RETRY_LATER for the identical
     * batch, never a successful publication or an in-place second attempt. */
    static boolean prepare(DatabaseCoordinator.WriteRejectedR31 rejection,BooleanSupplier cancelled){
        if(rejection.commitOutcome!=DatabaseCoordinator.CommitOutcome.ROLLED_BACK
                ||!"DEPENDENCY".equals(rejection.category)
                ||!(rejection.getCause() instanceof DatabaseCoordinator.SchemaPendingR31)
                ||!(rejection.getCause().getCause() instanceof ColdPinR24))return false;
        ColdPinR24 need=(ColdPinR24)rejection.getCause().getCause();
        SQLiteDatabase db=need.owner==null?null:need.owner.get();
        if(db==null||!db.isOpen()||db.inTransaction()||need.schema<0
                ||cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())return false;
        if(CooperativeContinuationR26.installed())CooperativeContinuationR26.poll();
        if(need.schema!=SchemaR27.liveSourceSchemaVersion(db))return false;
        ResearchInputPinR30R1.requireReady(db);
        if(!ResearchInputPinR30R1.verifyOriginalRecovery(db,need.run,need.contract)
                ||cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()
                ||need.schema!=SchemaR27.liveSourceSchemaVersion(db))return false;
        ResearchInputPinR30R1.requireRun(db,need.run);
        return PinSnapshotProofR31.protectWriter(db,need.run,need.contract);
    }
}
