package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * A handoff from a committed main settlement. The task and its two R24
 * obligations remain the authority. A crash between the original commit and
 * this measurement does not grant a fast return or erase an obligation.
 */
final class SettlementReceiptR35 {
    static final String TABLE="r35_settlement_return";
    private static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("SETTLEMENT", new String[]{
        "CREATE TABLE "+TABLE+"(target TEXT NOT NULL,revision TEXT NOT NULL,draw_hash TEXT NOT NULL,"
        +"input_hash TEXT NOT NULL,status TEXT NOT NULL,planned INTEGER NOT NULL,opened INTEGER NOT NULL,"
        +"first_seen INTEGER NOT NULL,http_received INTEGER NOT NULL,body_at INTEGER NOT NULL,"
        +"started INTEGER NOT NULL,returned INTEGER NOT NULL,mono_ms INTEGER NOT NULL,observed INTEGER NOT NULL,"
        +"kind TEXT NOT NULL CHECK(kind IN('RETURN_OBSERVED','RETURN_UNOBSERVED','CLOCK_UNTRUSTED')),"
        +"PRIMARY KEY(target,revision),CHECK(length(revision)=64 AND length(draw_hash)=64 AND length(input_hash)=64),"
        +"CHECK(kind!='RETURN_OBSERVED' OR (started<=body_at AND body_at<=returned AND returned<=observed AND mono_ms>=0))) WITHOUT ROWID",
        "CREATE INDEX r35_settlement_observed ON "+TABLE+"(observed,target)"},
        AdditiveDomainR35.appendOnly(TABLE,"target=NEW.target AND revision=NEW.revision"));

    final SettlementTruthR35 truth;
    final String status,revision;
    final long body,first;
    private SettlementReceiptR35(SettlementTruthR35 truth,String status,String revision,long body,long first){
        this.truth=truth;this.status=status;this.revision=revision;this.body=body;this.first=first;
    }
    private static void need(boolean test,String message){
        if(!test)throw new IllegalStateException("R35_SETTLEMENT_"+message);
    }

    static SettlementReceiptR35 read(SQLiteDatabase db,String target,long now){
        String status,hash,revision;
        long completed;
        try(Cursor c=db.rawQuery("SELECT status,draw_issue,draw_hash,settlement_hash,completed_at FROM main."+TASK+
                " WHERE target_issue=?",new String[]{target})){
            if(!c.moveToFirst())return null;
            status=c.getString(0);
            if(!SettlementTaskStoreR36.COMPLETED.equals(status)
                    &&!SettlementTaskStoreR36.NO_PREDRAW_CANONICAL_TERMINAL.equals(status))return null;
            hash=c.getString(2);revision=c.getString(3);completed=c.getLong(4);
            need(target.equals(c.getString(1))&&revision!=null&&revision.matches("[a-f0-9]{64}")
                    &&c.getType(4)==Cursor.FIELD_TYPE_INTEGER&&completed>0&&!c.moveToNext(),"TERMINAL");
        }
        if(!RuntimeEventLedgerR926.hasOriginalReceipt(db,
                RuntimeEventHooksR926.settlementEventR35(target,revision,status,hash)))return null;
        SettlementTruthR35 truth=SettlementTruthR35.read(db,target);
        need(truth.hash.equals(hash),"HASH");
        need(FrozenFeedbackProofR335.observedLabelTime(truth.draw.openTime,truth.first,completed)
                &&completed<=now,"TIME");
        long first=VisibleHistoryR35.received(db,truth,now);
        need(first<=completed,"VISIBILITY");
        return new SettlementReceiptR35(truth,status,revision,completed,first);
    }
    private boolean matches(SettlementReceiptR35 other){
        return other!=null&&status.equals(other.status)&&revision.equals(other.revision)&&body==other.body
                &&truth.hash.equals(other.truth.hash)&&truth.input.equals(other.truth.input)&&first==other.first;
    }
    static String record(SQLiteDatabase db,SettlementReceiptR35 expected,DurableReturnTimingR334 timing,
                         long observed,long drift){
        DOMAIN.require(db);
        String target=expected.truth.draw.issue;
        need(expected.matches(read(db,target,observed)),"REVISED");
        try(Cursor c=db.rawQuery("SELECT input_hash,draw_hash,status,body_at,kind FROM "+TABLE+
                " WHERE target=? AND revision=?",new String[]{target,expected.revision})){
            if(c.moveToFirst()){
                need(expected.truth.input.equals(c.getString(0))&&expected.truth.hash.equals(c.getString(1))
                        &&expected.status.equals(c.getString(2))&&expected.body==c.getLong(3),"REPLAY");
                return c.getString(4);
            }
        }
        long start=timing==null?0:timing.startedWallMs,end=timing==null?0:timing.returnedWallMs,
                elapsed=timing==null?-1:timing.elapsedMs;
        String state=timing==null?"RETURN_UNOBSERVED":
                (start>0&&start<=expected.body&&expected.body<=end&&end<=observed&&elapsed>=0
                &&LiveWindowR35.stable(end-start-elapsed)&&LiveWindowR35.stable(drift))?
                "RETURN_OBSERVED":"CLOCK_UNTRUSTED";
        db.execSQL("INSERT INTO main."+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{target,expected.revision,expected.truth.hash,expected.truth.input,expected.status,
                StageClock.due(target),expected.truth.draw.openTime,expected.truth.first,expected.first,expected.body,
                start,end,elapsed,observed,state});
        return state;
    }

    static void confirm(DbStore store,String target,String hash,String revision,DurableReturnTimingR334 t){
        SQLiteDatabase db=store.readable();
        need(!db.inTransaction(),"READ_AFTER_COMMIT");
        var receipt=read(db,target,System.currentTimeMillis());
        if(receipt==null)return;
        need(receipt.truth.hash.equals(hash)&&receipt.revision.equals(revision),"STALE_RETURN");
        store.coordinatorR36().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.SETTLEMENT,"R35_SETTLEMENT_RETURN"),
                w->record(w,receipt,t,System.currentTimeMillis(),TimeSourceR811.detectSkew().deltaMs));
    }

    /** The read after commit is a safe upper bound when the process missed
     * the return. Never use the timestamp written inside the settlement as
     * a commit timestamp. */
    long durableAt(SQLiteDatabase db,long readAt){
        try(Cursor c=db.rawQuery("SELECT input_hash,draw_hash,status,body_at,kind,returned FROM "+TABLE+
                " WHERE target=? AND revision=?",new String[]{truth.draw.issue,revision})){
            if(!c.moveToFirst())return readAt;
            need(truth.input.equals(c.getString(0))&&truth.hash.equals(c.getString(1))
                    &&status.equals(c.getString(2))&&body==c.getLong(3),"RETURN_PROOF");
            need(!"CLOCK_UNTRUSTED".equals(c.getString(4)),"RETURN_CLOCK");
            if("RETURN_OBSERVED".equals(c.getString(4))){
                long returned=c.getLong(5);
                need(returned>=body&&returned<=readAt,"RETURN_TIME");
                return returned;
            }
            return readAt;
        }
    }
    static boolean deliver(SQLiteDatabase db,StageClock ledger,String issue,LongSupplier wall,Map<String,Object> report){
        String game=ShadowFrameR35.GAME;
        need(!db.inTransaction()&&ledger.owner().equals(RuntimeObservationScopeR341.databaseIdentity(db)),"RECEIVER");
        SettlementReceiptR35 original;
        try{
            original=read(db,issue,wall.getAsLong());
        }catch(SettlementTaskStoreR36.MissingSettlementInput problem){
            if(SettlementTruthR35.CONFLICT.equals(problem.getMessage()))
                ledger.isolate(game,issue,"RECEIPT_SOURCE","CONFIRMED","CONFLICT",problem.getMessage());
            report.put("receiptWait",problem.getMessage());return false;
        }
        if(original==null||original.first<=0L){
            report.put("receiptWait",original==null?"TASK_NOT_SETTLED":"HTTP_BINDING_UNAVAILABLE");return false;
        }
        var lane=ledger.selectedLane(game,issue);
        need(lane!=null,"MISSING_FRAME");
        var frame=ShadowFrameR35.read(ledger,game,issue,lane);
        ResearchSurfaceR35.replay(ledger,frame);
        long settled=original.durableAt(db,wall.getAsLong());
        long received=wall.getAsLong();
        var ack=ledger.receipt(game,issue,received,original.first,original.truth.result(),
                original.revision,original.truth.hash,settled);
        report.put("receiptAck",ack.state);report.put("receiptIssue",issue);
        report.put("receiptAt",received);report.put("visibleAt",original.first);report.put("settledBy",settled);
        need(ack.durable(),"RECEIPT_RETURN");
        return true;
    }
}
