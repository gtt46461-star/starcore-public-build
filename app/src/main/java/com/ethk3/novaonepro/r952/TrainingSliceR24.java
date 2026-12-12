package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ResearchWorkBudgetR927;
import com.ethk3.novaonepro.RealtimePressureGateR811;
import com.ethk3.novaonepro.SettlementExecutionGateR819;

/** Measurements belong to the existing six owners. An attempted visit, slot
 * reservation, claim and independently verified business output are four different
 * things. An interrupted observation remains incomplete and cannot issue credit. */
public final class TrainingSliceR24 {
    private TrainingSliceR24(){}
    static final String TABLE="r24_training_slice";
    private static final ThreadLocal<Visit> ACTIVE=new ThreadLocal<>();
    public static void install(SQLiteDatabase db){
        com.ethk3.novaonepro.PreparedTurnsR24.install(db);
        FeatureProofR24.install(db);
        com.ethk3.novaonepro.LegacyHandoffR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(slot TEXT PRIMARY KEY,attempts INTEGER NOT NULL,"
            +"admitted INTEGER NOT NULL,finished INTEGER NOT NULL,claims INTEGER NOT NULL,waits INTEGER NOT NULL,"
            +"commits INTEGER NOT NULL,elapsed_ns INTEGER NOT NULL,remaining_ms INTEGER NOT NULL,minimum_ms INTEGER NOT NULL,"
            +"after_claim_ms INTEGER,ready_after INTEGER,oldest_ready_ms INTEGER,task TEXT,generation INTEGER,"
            +"pre_cursor TEXT,post_cursor TEXT,phase TEXT NOT NULL,reason TEXT,last_cost_ns INTEGER,observed_at INTEGER NOT NULL,"
            +"last_output TEXT,output_issue TEXT,output_at INTEGER,unmeasured INTEGER NOT NULL)");
    }
    static int minimum(int index){
        if(index<0||index>=6)throw new IllegalArgumentException("R24_TRAINING_SLOT_INDEX");
        return index==0?125:250;
    }
    static int next(int index,long remaining){return remaining<minimum(index)?index:(index+1)%6;}
    static final class Visit {
        final long end,start;
        String slot,task,input,issue,before,after,output,reason;
        long generation,turn,admissions;
        Long afterClaim;
        boolean legacy,recovery;
        Visit(long deadline){end=deadline;start=System.nanoTime();}
        long remaining(){
            return Math.max(0,Math.min((end-System.nanoTime())/1_000_000L,ResearchWorkBudgetR927.remainingMs()));
        }
    }
    static Visit start(long end){
        Visit visit=new Visit(end);
        if(ACTIVE.get()!=null)throw new IllegalStateException("R24_NESTED_TRAINING_OWNER");
        ACTIVE.set(visit);return visit;
    }
    static boolean admission(SQLiteDatabase db,Visit v,String slot,long remaining,int min,long now,boolean first){
        boolean defer=remaining>=min&&!first&&"FREEZE_CANDIDATE".equals(slot)
                &&ResearchTaskQueueR967.freezeHeadInterruptedR24(db,now);
        boolean allowed=remaining>=min&&!defer;
        v.slot=slot;
        db.execSQL("INSERT OR IGNORE INTO "+TABLE+"(slot,attempts,admitted,finished,claims,waits,commits,elapsed_ns,"
                +"remaining_ms,minimum_ms,phase,observed_at,unmeasured) VALUES(?,0,0,0,0,0,0,0,0,0,'NEW',?,0)",
                new Object[]{slot,now});
        db.execSQL("UPDATE "+TABLE+" SET attempts=attempts+1,admitted=admitted+?,remaining_ms=?,minimum_ms=?,"
                +"unmeasured=unmeasured+CASE WHEN phase='ADMITTED' THEN 1 ELSE 0 END,"
                +"phase=?,reason=?,observed_at=?,task=NULL,generation=NULL,after_claim_ms=NULL,"
                +"ready_after=NULL,oldest_ready_ms=NULL,pre_cursor=NULL,post_cursor=NULL,last_cost_ns=NULL WHERE slot=?",
                new Object[]{allowed?1:0,remaining,min,allowed?"ADMITTED":"YIELD_BEFORE_CLAIM",
                        allowed?null:defer?"FRESH_TURN_AFTER_FREEZE_PREEMPTION":"INSUFFICIENT_SLOT_BUDGET",now,slot});
        if(allowed)try(Cursor c=db.rawQuery("SELECT attempts,admitted FROM "+TABLE+" WHERE slot=?",new String[]{slot})){
            if(!c.moveToFirst())throw new IllegalStateException("R24_SLOT_ADMISSION_LOST");
            v.turn=c.getLong(0);v.admissions=c.getLong(1);
        }
        return allowed;
    }
    static boolean continuationTurn(){
        Visit v=ACTIVE.get();return v!=null&&v.admissions>0&&(v.admissions&1L)==0;
    }
    static void claimed(ResearchTaskQueueR967.Lease lease){
        Visit v=ACTIVE.get();
        if(v==null||lease==null)return;
        if(!lease.kind.equals(v.slot)&&!(OnlineStreamR24.TRAIN.equals(lease.kind)&&RollingLearnerR343.KIND.equals(v.slot))
                &&!(OnlineStreamR24.FREEZE.equals(lease.kind)&&RollingFrozenPublisherR343.KIND.equals(v.slot)))return;
        v.task=lease.id;v.issue=lease.issue;v.generation=lease.generation;
        v.before=lease.cursor;v.input=lease.inputHash;v.afterClaim=v.remaining();
    }
    static void legacy(ResearchOutboxR952.Event e){
        Visit v=ACTIVE.get();if(v==null||e==null)return;
        v.legacy=true;v.task=e.deliveryHash;v.generation=e.attempt;v.afterClaim=v.remaining();
    }
    static void recovery(String original){
        Visit v=ACTIVE.get();if(v==null)return;
        v.recovery=true;v.task=original;v.afterClaim=v.remaining();
    }
    static String pauseAfterClaim(){
        Visit v=ACTIVE.get();
        return v==null?null:pause(v.remaining(),RealtimePressureGateR811.hasActiveCriticalWork(),
                SettlementExecutionGateR819.isActive(),Thread.currentThread().isInterrupted());
    }
    static String pause(long remaining,boolean critical,boolean settlement,boolean interrupted){
        if(interrupted)return "TRAIN_WORKER_INTERRUPTED";
        if(settlement)return "SETTLEMENT_PRIORITY";
        if(critical)return "REALTIME_PRIORITY";
        return remaining>0?null:"TRAIN_SLICE_EXHAUSTED";
    }
    static String preemption(RuntimeException cause){
        if(cause instanceof com.ethk3.novaonepro.RuntimeResourceAuditR927.BudgetExceeded)
            return "TRAIN_RESOURCE_DEADLINE";
        if("E02A_RESEARCH_YIELD:MONOTONIC_SLICE_EXHAUSTED".equals(cause.getMessage()))return "TRAIN_SLICE_EXHAUSTED";
        if(Thread.currentThread().isInterrupted())return "TRAIN_WORKER_INTERRUPTED";
        return "E02A_RESEARCH_YIELD:REALTIME_PREEMPTED".equals(cause.getMessage())?"REALTIME_PRIORITY":"TRAIN_OWNER_YIELDED";
    }
    static String taskOutput(String state,String receipt,String before,String after,String page){
        if("COMPLETED".equals(state)&&receipt!=null&&!receipt.isEmpty())return receipt;
        if(("YIELDED".equals(state)||"WAIT_INPUT".equals(state)||"COMPLETED".equals(state))
                &&before!=null&&after!=null&&!before.equals(after)&&page!=null&&!page.isEmpty())return page;
        return null;
    }
    static String read(SQLiteDatabase db,Visit v,boolean worked){
        if(v.task==null)return worked?"PLAN_OR_MAINTENANCE_ONLY":"NO_CLAIM";
        if(v.legacy){
            try(Cursor c=db.rawQuery("SELECT state,attempt_count,last_error,target_issue FROM r952_research_outbox WHERE delivery_hash=?",
                    new String[]{v.task})){
                if(!c.moveToFirst()||c.getLong(1)!=v.generation)return "SUPERSEDED";
                v.issue=c.getString(3);v.reason=c.getString(2);
                if("COMPLETED".equals(c.getString(0)))v.output=v.task;
                return c.getString(0);
            }
        }
        if(v.recovery){
            try(Cursor c=db.rawQuery("SELECT r.successor_task_id,t.target_issue FROM "+TrainingRecoveryR343.TABLE+
                    " r JOIN "+ResearchTaskQueueR967.TABLE+" t ON t.task_id=r.successor_task_id AND "
                    +"t.stream_seq=r.protocol_hash AND t.input_hash=r.input_hash AND t.candidate_id=r.candidate_id WHERE r.failed_task_id=?",
                    new String[]{v.task})){
                if(!c.moveToFirst())return "RECOVERY_PENDING";
                v.issue=c.getString(1);v.output=c.getString(0);return "SUCCESSOR_ONLY";
            }
        }
        try(Cursor c=db.rawQuery("SELECT t.status,t.cursor,t.result_hash,t.last_error,a.output_hash FROM "
                +ResearchTaskQueueR967.TABLE+" t LEFT JOIN r24_training_page p ON p.task_id=t.task_id AND p.fence=t.generation"
                +" LEFT JOIN r24_training_applied a ON a.page_key=p.page_key AND a.payload_hash=p.payload_hash"
                +" AND a.output_hash=p.output_hash AND a.post_cursor=t.cursor AND a.task_id=t.task_id"
                +" WHERE t.task_id=? AND t.generation=? AND t.input_hash=?",
                new String[]{v.task,""+v.generation,v.input})){
            if(!c.moveToFirst())return "SUPERSEDED";
            v.after=c.getString(1);v.reason=c.getString(3);
            String page=RollingFrozenPublisherR343.KIND.equals(v.slot)?
                RollingReviewR24.readback(db,v.task,v.generation,v.input,v.after):c.getString(4);
            v.output=taskOutput(c.getString(0),c.getString(2),v.before,v.after,page);
            return c.getString(0);
        }
    }
    static void finish(DbStore store,Visit v,boolean worked){
        ACTIVE.remove();
        if(v.turn==0||v.slot==null)return;
        long elapsed=System.nanoTime()-v.start;
        // No deadline extension or read under critical pressure for bookkeeping.
        // The previous admission stays explicitly incomplete under preemption.
        if(v.remaining()<=0||RealtimePressureGateR811.hasActiveCriticalWork()||SettlementExecutionGateR819.isActive())return;
        try{
            SQLiteDatabase reader=store.readable();
            String phase=read(reader,v,worked);
            long now=System.currentTimeMillis();
            long[] q="INFRASTRUCTURE_RECOVERY".equals(v.slot)?null:
                    "LEGACY_OUTBOX".equals(v.slot)?ResearchOutboxR952.pendingR24(reader,now):
                    ResearchTaskQueueR967.readyR24(reader,v.slot,now);
            if(v.remaining()<=0)return;
            store.coordinatorForResearchR952().runAtomicWrite("CP12_TRAIN_SUBSLOT",db->{
                ResearchWorkBudgetR927.checkpoint();
                record(db,v,phase,q,elapsed,now);
                return true;
            },false);
        }catch(ResearchWorkBudgetR927.Yield preempted){
            // Only this optional observation lost admission. Do not mask the
            // owner's result/exception in finally or finish an unmeasured turn.
        }catch(android.database.sqlite.SQLiteException|com.ethk3.novaonepro.DatabaseCoordinator.WriteRejectedR31 ignored){
            // Failed measurement is not an algorithm error. No ACK or queue mutation.
        }
    }
    static void record(SQLiteDatabase db,Visit v,String phase,long[] q,long elapsed,long now){
        boolean wait="WAIT_INPUT".equals(phase)||"YIELDED".equals(phase)||"RETRYABLE_FAILED".equals(phase)
            ||"RECOVERY_PENDING".equals(phase);
        db.execSQL("UPDATE "+TABLE+" SET finished=finished+1,claims=claims+?,waits=waits+?,"
            +"commits=commits+?,elapsed_ns=elapsed_ns+?,after_claim_ms=?,ready_after=?,oldest_ready_ms=?,"
            +"task=?,generation=?,pre_cursor=?,post_cursor=?,phase=?,reason=?,last_cost_ns=?,observed_at=?,"
            +"last_output=coalesce(?,last_output),output_issue=coalesce(?,output_issue),output_at=coalesce(?,output_at)"
            +" WHERE slot=? AND attempts=? AND phase='ADMITTED'",
            new Object[]{v.task==null||v.recovery?0:1,wait?1:0,v.output==null?0:1,elapsed,v.afterClaim,
                q==null?null:q[0],q==null||q[0]==0?null:q[1],v.task,v.task==null||v.recovery?null:v.generation,
                v.before,v.after,phase,v.reason,elapsed,now,v.output,v.output==null?null:v.issue,
                v.output==null?null:now,v.slot,v.turn});
    }
}
