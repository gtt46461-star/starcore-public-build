package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.CancellationSignal;
import java.util.function.Supplier;

/**
 * All queries composing one chart must see the same commit while the service
 * publishes checkpoints. The caller owns a fresh, read-only handle for this
 * worker alone and closes it on exit. No write lock or writer connection.
 */
final class FormulaReadR24 {
    private FormulaReadR24(){}
    static <T> T snapshot(SQLiteDatabase db,CancellationSignal stop,Supplier<T> source){
        stop.throwIfCanceled();
        if(!db.isReadOnly()||db.inTransaction())throw new IllegalStateException("ACCOUNT_SNAPSHOT_OWNER");
        boolean modern=Build.VERSION.SDK_INT>=35;
        // OPEN_READONLY without ENABLE_WRITE_AHEAD_LOGGING uses one connection,
        // even if the writer uses WAL. On older Android a top-level savepoint
        // starts a deferred transaction. BEGIN via execSQL would be exclusive.
        if(modern)db.beginTransactionReadOnly();
        else db.execSQL("SAVEPOINT r24_chart_view");
        try{
            stop.throwIfCanceled();
            T value=source.get();
            stop.throwIfCanceled();
            if(modern)db.setTransactionSuccessful();
            return value;
        }finally{
            if(modern)db.endTransaction();
            else db.execSQL("RELEASE SAVEPOINT r24_chart_view");
        }
    }
}
