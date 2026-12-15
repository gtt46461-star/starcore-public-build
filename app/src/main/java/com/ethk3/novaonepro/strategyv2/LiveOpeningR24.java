package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import java.util.concurrent.atomic.AtomicReference;

/** A nudge for the registered live worker only. There is no new writer,
 * execution path, lease, score, model or certificate in this interface. */
public final class LiveOpeningR24 {
    public interface Listener { void returned(RuntimeCoordinatorR26.Claim lease); }

    // The last unpaid opportunity can increase the action count by at most one.
    // Do not hold up the front end for observers, controls, a stale prefix, or
    // a candidate too young even if the pending label is a win.
    public static boolean possible(SQLiteDatabase db,long target) {
        if(target<=CertificateGateR27.MIN_ACTS||DecisionClockR24.locked(db,target))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM r27_live_shadow s "+
                "JOIN r29_qual_calendar q ON q.experiment_id=s.policy_hash "+
                "JOIN r27_eprocess e ON e.policy_hash=s.policy_hash AND e.global_index=s.global_index "+
                "WHERE s.status IN ('ACTIVE','ACTIVE_REPAIR1') AND q.origin='REGISTERED_BEFORE_FUTURE' "+
                "AND q.first_ordinal>0 AND e.n=e.last_ordinal-q.first_ordinal+1 "+
                "AND e.state IN (?,?) AND e.last_ordinal BETWEEN ? AND ? "+
                "AND e.acts+?-e.last_ordinal>=CAST(? AS INTEGER) AND (e.last_ordinal=? OR EXISTS("+
                "SELECT 1 FROM r27_live_frozen f WHERE f.target_ordinal=? AND f.policy_hash=s.policy_hash AND f.act=1)) LIMIT 1",
                new String[]{SequentialQualificationR27.ACCUMULATING,SequentialQualificationR27.QUALIFIED,
                        String.valueOf(target-2),String.valueOf(target-1),String.valueOf(target-1),
                        String.valueOf(CertificateGateR27.MIN_ACTS),String.valueOf(target-1),String.valueOf(target-1)})){
            return c.moveToFirst();
        }
    }

    static final class Signal {
        final long target,until;
        final Listener listener;
        Signal(long target,long until,Listener listener){
            this.target=target;this.until=until;this.listener=listener;
        }
    }
    private final AtomicReference<Signal> slot=new AtomicReference<>();
    boolean attach(long target,long until,Listener listener){
        Signal prior=slot.get();
        if(prior!=null && prior.target>=target && prior.until>SystemClock.elapsedRealtime())return false;
        return slot.compareAndSet(prior,new Signal(target,until,listener));
    }
    void detach(Listener listener) {
        Signal s=slot.get();
        if(s!=null&&s.listener==listener)slot.compareAndSet(s,null);
    }
    void returned(long target) {
        Signal s=slot.get();
        if(s==null||s.target!=target||!slot.compareAndSet(s,null)||SystemClock.elapsedRealtime()>=s.until)return;
        RuntimeCoordinatorR26.Claim lease=RuntimeCoordinatorR26.currentClaimR30();
        if(lease!=null&&"r27-live".equals(lease.task))s.listener.returned(lease);
    }
}
