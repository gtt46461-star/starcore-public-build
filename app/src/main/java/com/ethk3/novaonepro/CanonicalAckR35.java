package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;

/** Receipt of the sole canonical commit. The original record, trade and outcome
 * remain authoritative for settlement even if nobody observed END in time. */
final class CanonicalAckR35 {
    static final String INTENT="r35_canonical_intent",ACK="r35_canonical_ack";
    static final String DURABLE="DURABLE",LATE="LATE_ACK",LOST="RETURN_UNOBSERVED",
            UNKNOWN="ACK_UNKNOWN",LEGACY="LEGACY",INVALID="READBACK_CONFLICT",SKEW="CLOCK_UNTRUSTED";
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("CANONICAL_ACK",new String[]{
        "CREATE TABLE "+INTENT+"(target TEXT PRIMARY KEY,canonical TEXT NOT NULL,snapshot TEXT NOT NULL,"
        +"authorization TEXT NOT NULL,decision TEXT NOT NULL,bundle TEXT NOT NULL,tx_key TEXT NOT NULL,"
        +"tx_hash TEXT NOT NULL,request_mono INTEGER NOT NULL,stop_mono INTEGER NOT NULL,entered INTEGER NOT NULL,"
        +"body_at INTEGER NOT NULL,body_mono INTEGER NOT NULL,boot TEXT NOT NULL,"
        +"CHECK(body_mono<stop_mono AND entered<=body_at)) WITHOUT ROWID",
        "CREATE TABLE "+ACK+"(target TEXT PRIMARY KEY REFERENCES "+INTENT+"(target),canonical TEXT NOT NULL,"
        +"status TEXT NOT NULL CHECK(status IN ('DURABLE','LATE_ACK','RETURN_UNOBSERVED','READBACK_CONFLICT','CLOCK_UNTRUSTED')),"
        +"end_wall INTEGER NOT NULL,end_mono INTEGER NOT NULL,returned INTEGER NOT NULL,returned_mono INTEGER NOT NULL,"
        +"read_at INTEGER NOT NULL,read_mono INTEGER NOT NULL,boot TEXT NOT NULL,request_ms INTEGER NOT NULL,"
        +"CHECK(status!='DURABLE' OR (end_wall>0 AND end_wall<=returned AND returned<=read_at "
        +"AND end_mono>0 AND end_mono<=returned_mono AND returned_mono<=read_mono))) WITHOUT ROWID"},
        AdditiveDomainR35.appendOnly(INTENT,"target=NEW.target"),AdditiveDomainR35.appendOnly(ACK,"target=NEW.target"));

    static void within(SQLiteDatabase db,DatabaseCoordinator.TransactionContext tx,String canonical,
            String snapshot,String authorization,String action,String bundle,long requestMono,long stop,
            long entered,long body,long elapsed){
        DOMAIN.require(db);
        if(!"R36_CANONICAL".equals(tx.operation)||!tx.valid()||db.isReadOnly()
                ||!canonical.matches("[0-9a-f]{64}")||!snapshot.matches("[0-9a-f]{64}"))
            throw new IllegalStateException("R35_ACK_WRONG_OWNER");
        db.execSQL("INSERT INTO main."+INTENT+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                tx.targetIssue,canonical,snapshot,authorization,action,bundle,tx.idempotencyKey,
                tx.transactionHash,requestMono,stop,entered,body,elapsed,IssueTimelineWriterR30.bootId()});
    }

    static final class Observed {
        final long endWall,endMono,returned,returnedMono,readAt,readMono,drift;
        final String boot;
        Observed(long endWall,long endMono,long returned,long returnedMono,long readAt,long readMono,long drift,String boot){
            this.endWall=endWall;this.endMono=endMono;this.returned=returned;this.returnedMono=returnedMono;
            this.readAt=readAt;this.readMono=readMono;this.drift=drift;this.boot=boot;
        }
        static Observed now(long wall,long elapsed,long returned,long mono){
            return new Observed(wall,elapsed,returned,mono,TimeSourceR811.wallNowMs(),TimeSourceR811.monoNowMs(),
                    TimeSourceR811.detectSkew().deltaMs,IssueTimelineWriterR30.bootId());
        }
        String classify(long start,long body,long bodyMono,long deadline,long stop,String original){
            if(endWall==0||endMono==0||returned==0||returnedMono==0)return LOST;
            if(!original.equals(boot)||!LiveWindowR35.stable(drift)
                    ||start>body||body>endWall||endWall>returned||returned>readAt
                    ||bodyMono>endMono||endMono>returnedMono||returnedMono>readMono
                    ||!LiveWindowR35.stable((deadline-endWall)-(stop-endMono))
                    ||!LiveWindowR35.stable((deadline-returned)-(stop-returnedMono))
                    ||!LiveWindowR35.stable((deadline-readAt)-(stop-readMono)))return SKEW;
            return readAt>deadline||readMono>stop?LATE:DURABLE;
        }
    }

    static String state(SQLiteDatabase db,String target,String canonical){
        // Unsealed pre-upgrade observations keep their existing reader and authorization checks.
        try(Cursor c=db.rawQuery("SELECT b.target,i.target,i.canonical,a.canonical,a.status FROM (SELECT ? AS target) q "
                +"LEFT JOIN main."+AnalysisSealR35.TABLE+" b ON b.target=q.target "
                +"LEFT JOIN main."+INTENT+" i ON i.target=q.target LEFT JOIN main."+ACK+" a ON a.target=q.target",
                new String[]{target})){
            if(!c.moveToFirst())return UNKNOWN;
            if(c.isNull(0)&&c.isNull(1)&&c.isNull(3))return LEGACY;
            if(c.isNull(0)||c.isNull(1)||c.isNull(3))return UNKNOWN;
            return canonical.equals(c.getString(2))&&canonical.equals(c.getString(3))?c.getString(4):INVALID;
        }
    }
    static boolean usable(String code){return DURABLE.equals(code)||LEGACY.equals(code);}

    // Recovery additionally proves that the original base, request generation,
    // authorization, snapshot and committed transaction still agree. Missing END
    // never acquires an invented timestamp, even after an exact readback.
    static String record(SQLiteDatabase db,String target,String canonical,Observed t,boolean fullMatch){
        DOMAIN.require(db);
        String prior=state(db,target,canonical);
        if(!UNKNOWN.equals(prior))return prior;
        String status;
        long elapsed=-1;
        try(Cursor c=db.rawQuery("SELECT b.request_at,i.body_at,i.body_mono,b.deadline,i.stop_mono,i.boot,i.request_mono,"
                +"b.boot=i.boot AND b.base=o.base_issue AND o.history_hash=b.history_hash AND "
                +"r.generation=b.generation AND r.request_hash=b.request_hash AND r.history_hash=b.history_hash AND "
                +"r.status='CANONICAL_COMMITTED' AND r.canonical_hash=i.canonical AND o.record_hash=i.canonical "
                +"AND o.pre_draw_frozen=1 AND o.decision_action=i.decision AND o.authorization_hash=i.authorization "
                +"AND o.bundle_hash=i.bundle AND o.snapshot_hash=i.snapshot AND o.request_at=b.request_at "
                +"AND x.status='COMMITTED' AND x.transaction_hash=i.tx_hash AND x.operation='R36_CANONICAL' "
                +"AND x.game_code=o.game_code AND x.target_issue=i.target "
                +"FROM main."+INTENT+" i LEFT JOIN main."+AnalysisSealR35.TABLE+" b ON b.target=i.target "
                +"LEFT JOIN main."+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=i.target "
                +"LEFT JOIN main."+DbHelper.TABLE_R36_ANALYSIS_REQUEST+" r ON r.target_issue=i.target "
                +"LEFT JOIN main."+DbHelper.TABLE_B03_TRANSACTION_AUDIT+" x ON x.idempotency_key=i.tx_key "
                +"WHERE i.target=? AND i.canonical=?",new String[]{target,canonical})){
            if(!c.moveToFirst())throw new IllegalStateException("R35_ACK_NO_INTENT");
            status=!fullMatch||c.getInt(7)!=1?INVALID:
                    t.classify(c.getLong(0),c.getLong(1),c.getLong(2),c.getLong(3),c.getLong(4),c.getString(5));
            if(c.getLong(6)>0&&t.readMono>=c.getLong(6)&&t.boot.equals(c.getString(5)))
                elapsed=t.readMono-c.getLong(6);
            if(c.moveToNext())throw new IllegalStateException("R35_ACK_DUPLICATE");
        }
        db.execSQL("INSERT INTO main."+ACK+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{target,canonical,status,
                t.endWall,t.endMono,t.returned,t.returnedMono,t.readAt,t.readMono,t.boot,elapsed});
        return status;
    }

    static V51Repository.CanonicalCommitResult confirm(DbStore store,AnalysisSingleFlightR36.Request request,
            V51RuntimeResult result,DeferredEvidenceSnapshotR36.Header snapshot,String encodedHash,String hash,
            DatabaseCoordinator.TransactionResult<?> outcome,long returned,long returnedMono){
        SQLiteDatabase db=store.readable();
        if(db.inTransaction())throw new IllegalStateException("R35_ACK_REQUIRES_COMMITTED_READ");
        boolean replay=outcome==null||outcome.replay||outcome.value==null;
        boolean matches=V51Repository.canonicalBundleMatchesR341(db,request,result,snapshot,encodedHash,hash);
        Observed t=Observed.now(replay?0:outcome.endWallR35,replay?0:outcome.endMonoR35,
                replay?0:returned,replay?0:returnedMono);
        String status=state(db,request.targetIssue,hash);
        if(UNKNOWN.equals(status)){
            String written=store.coordinatorR36().runAtomicWriteOrThrowF01("R36_CANONICAL_ACK_R35",
                    w->record(w,request.targetIssue,hash,t,matches));
            status=state(store.readable(),request.targetIssue,hash);
            if(!written.equals(status))throw new IllegalStateException("R35_ACK_NOT_DURABLE");
        }
        if(!matches||INVALID.equals(status)||UNKNOWN.equals(status))
            throw new IllegalStateException("R35_ACK_INCONSISTENT");
        long at=t.readAt,elapsed=Math.max(0,at-request.requestAt);
        if(!LEGACY.equals(status)){
            try(Cursor c=db.rawQuery("SELECT read_at,request_ms FROM main."+ACK+" WHERE target=? AND canonical=?",
                    new String[]{request.targetIssue,hash})){
                if(!c.moveToFirst())throw new IllegalStateException("R35_ACK_MISSING");
                at=c.getLong(0);if(c.getLong(1)>=0)elapsed=c.getLong(1);
                else elapsed=Math.max(0,at-request.requestAt);
            }
        }
        return new V51Repository.CanonicalCommitResult(true,replay,request.targetIssue,hash,
                encodedHash,snapshot.bundleHash,at,elapsed,status);
    }

    static void recover(DbStore store){
        // Only run off the live analysis lane after expiry. Do not race an owner
        // still performing its durable readback.
        long due=TimeSourceR811.wallNowMs()-5000L;
        String target,hash;
        try(Cursor c=store.readable().rawQuery("SELECT i.target,i.canonical FROM main."+INTENT+" i "
                +"LEFT JOIN main."+ACK+" a USING(target) WHERE a.target IS NULL AND i.target<=? ORDER BY i.target LIMIT 1",
                new String[]{com.ethk3.novaonepro.research.slowstage.StageClock.targetAt(due-5000L)})){
            if(!c.moveToFirst())return;
            target=c.getString(0);hash=c.getString(1);
        }
        store.coordinatorR36().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.RESEARCH_DATA,"R35_ACK_RECOVER").withWorkload(1,1024,4,0,true),
                db->record(db,target,hash,Observed.now(0,0,0,0),true));
    }
}
