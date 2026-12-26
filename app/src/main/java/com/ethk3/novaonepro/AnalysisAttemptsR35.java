package com.ethk3.novaonepro;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.FailureDispositionR31;
import static com.ethk3.novaonepro.AnalysisRequestStoreR36.*;

/** Claim ordinals are audit information. A bounded model retry is spent only
 * on a fault, never by waiting for history, losing a lease or yielding a lock. */
final class AnalysisAttemptsR35 {
    static final String TABLE="r35_analysis_attempt";
    static final String HISTORY="WAIT_HISTORY";
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("ATTEMPT",
        new String[]{"CREATE TABLE "+TABLE+"(target TEXT NOT NULL,generation INTEGER NOT NULL,request_hash TEXT NOT NULL,"
            +"claim INTEGER NOT NULL CHECK(claim>0),owner TEXT NOT NULL,disposition TEXT NOT NULL,charged INTEGER NOT NULL "
            +"CHECK(charged IN (0,1)),first_at INTEGER NOT NULL,exited_at INTEGER NOT NULL,exit_mono INTEGER NOT NULL,"
            +"status TEXT NOT NULL,retry_at INTEGER NOT NULL,reason TEXT NOT NULL,depth INTEGER NOT NULL,gap TEXT NOT NULL,"
            +"CHECK(charged=(disposition='FAULT')),PRIMARY KEY(target,generation,request_hash,claim)) WITHOUT ROWID"},
        AdditiveDomainR35.appendOnly(TABLE,"target=NEW.target AND generation=NEW.generation AND request_hash=NEW.request_hash AND claim=NEW.claim"));

    static final class Waiting extends IllegalStateException{
        final int depth;
        final String gap;
        Waiting(String base,int depth){
            this(base,depth,missing(base,depth));
        }
        private Waiting(String base,int depth,String gap){
            super("R31_DEPENDENCY_HISTORY_BOOTSTRAP_PENDING|base="+base+"|contiguous="+depth+"|gap="+gap);
            this.depth=depth;this.gap=gap;
        }
        private static String missing(String base,int depth){
            if(depth<0||depth>=R36AnalysisHistoryPolicyR364.LIVE.minimum)throw new IllegalArgumentException("R35_WAIT_DEPTH");
            while(depth-->0)base=TargetIssueResolver.previous(base);
            return base;
        }
    }

    static String disposition(String error,Throwable cause){
        if(cause instanceof Waiting)return HISTORY;
        if(cause==null){
            if(error.contains("R31_DEPENDENCY_HISTORY_BOOTSTRAP_PENDING"))return HISTORY;
            if(error.startsWith("R817_OOM_RETRY_RELEASED")||error.startsWith("WORKER_THREAD_DIED_BEFORE_COMMIT"))
                return "RESOURCE_EXIT";
            cause=new IllegalStateException(error);
        }
        return FailureDispositionR31.classify(cause).disposition.name();
    }

    static int faults(SQLiteDatabase db,AnalysisSingleFlightR36.Request r){
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM main."+TABLE+" WHERE target=? AND generation=? AND request_hash=? AND charged=1",
                new String[]{r.targetIssue,Long.toString(r.generation),r.requestHash})){
            if(!c.moveToFirst())throw new IllegalStateException("R35_BUDGET_UNREADABLE");
            return c.getInt(0);
        }
    }

    static TransitionResult exit(SQLiteDatabase db,AnalysisSingleFlightR36.Request r,String owner,long now,
            String error,Throwable cause,boolean terminal,boolean failed){
        if(!db.inTransaction())throw new IllegalStateException("R35_ATTEMPT_TX_REQUIRED");
        DOMAIN.require(db);
        String scope="target_issue=? AND generation=? AND request_hash=? AND status=? AND lease_owner=?";
        String[] args={r.targetIssue,Long.toString(r.generation),r.requestHash,RUNNING,owner};
        long claim,started;
        boolean first;
        try(Cursor c=db.rawQuery("SELECT base_issue,request_at,deadline_at,attempts,started_at,first_error_code FROM "
                +DbHelper.TABLE_R36_ANALYSIS_REQUEST+" WHERE "+scope,args)){
            if(!c.moveToFirst()||!r.baseIssue.equals(c.getString(0))||r.requestAt!=c.getLong(1)||r.deadlineAt!=c.getLong(2))
                return TransitionResult.lost("LEASE_FENCE_LOST");
            claim=c.getLong(3);started=c.getLong(4);
            first=c.getString(5)==null||c.getString(5).isEmpty();
        }
        String kind=terminal?(failed?"TERMINAL":"EXPIRED"):disposition(error,cause);
        boolean charge="FAULT".equals(kind);
        int n=charge?faults(db,r)+1:0;
        long until=HISTORY.equals(kind)?Math.min(r.deadlineAt-1000L,
                com.ethk3.novaonepro.research.slowstage.StageClock.due(r.baseIssue)+4000L):r.deadlineAt;
        String next=failed||n>=AppConfig.R36_ANALYSIS_MAX_ATTEMPTS?FAILED_TERMINAL:
                terminal||now>=until?EXPIRED:RETRY_WAIT;
        long retry=RETRY_WAIT.equals(next)?Math.min(until,now+(charge?
                R36AnalysisLeasePolicyR365.retryDelayMs(n):HISTORY.equals(kind)?250L:500L)):0L;
        Waiting wait=cause instanceof Waiting?(Waiting)cause:null;
        db.execSQL("INSERT INTO main."+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                r.targetIssue,r.generation,r.requestHash,claim,owner,kind,charge?1:0,started,now,
                TimeSourceR811.monoNowMs(),next,retry,error,wait==null?-1:wait.depth,wait==null?"":wait.gap});
        ContentValues cv=new ContentValues();
        cv.put("status",next);cv.put("finished_at",RETRY_WAIT.equals(next)?0L:now);
        cv.put("lease_owner","");cv.put("lease_until",0L);cv.put("next_attempt_at",retry);
        cv.put("last_stage",RETRY_WAIT.equals(next)&&HISTORY.equals(kind)?HISTORY:next);
        cv.put("error_code",error);
        if(first)cv.put("first_error_code",error);
        cv.put("repair_version",R36AnalysisLeasePolicyR365.REPAIR_VERSION);
        cv.put("last_transition_at",now);
        if(db.update(DbHelper.TABLE_R36_ANALYSIS_REQUEST,cv,scope,args)!=1)
            throw new IllegalStateException("R35_TRANSITION_FENCE_LOST");
        return TransitionResult.ok(next,retry);
    }

    // This is only a wake-up. The actual suffix, time and model are checked
    // again under the original durable claim. No new generation is issued.
    static boolean wake(SQLiteDatabase db,AnalysisSingleFlightR36.Request r,long now){
        if(!db.inTransaction())throw new IllegalStateException("R35_WAKE_TX_REQUIRED");
        if(now<r.requestAt||now>=Math.min(r.deadlineAt-1000L,
                com.ethk3.novaonepro.research.slowstage.StageClock.due(r.baseIssue)+4000L))return false;
        ContentValues cv=new ContentValues();
        cv.put("next_attempt_at",now);cv.put("last_transition_at",now);cv.put("last_stage","CHECK_HISTORY");
        return db.update(DbHelper.TABLE_R36_ANALYSIS_REQUEST,cv,
                "target_issue=? AND generation=? AND request_hash=? AND status=? AND lease_owner='' AND history_hash=''"
                +" AND last_stage=? AND base_issue=? AND deadline_at=? AND next_attempt_at>?",
                new String[]{r.targetIssue,Long.toString(r.generation),r.requestHash,RETRY_WAIT,HISTORY,
                        r.baseIssue,Long.toString(r.deadlineAt),Long.toString(now)})==1;
    }
}
