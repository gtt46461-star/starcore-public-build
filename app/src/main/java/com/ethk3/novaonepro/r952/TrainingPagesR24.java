package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.DatabaseCoordinator.CommitIdentityR31;
import com.ethk3.novaonepro.DatabaseCoordinator.CommitOutcome;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import com.ethk3.novaonepro.TimeSourceR811;
import com.ethk3.novaonepro.V51ChecksumEngine;
import com.ethk3.novaonepro.strategyv2.SchemaR27;

/**
 * Reconcile the exact page which preceded a new lease. An intent is durable
 * before END can be ambiguous. Only the original CP12 writer can emit an
 * application record. Its independent R31 receipt is read on a fresh connection.
 */
public final class TrainingPagesR24 {
    private TrainingPagesR24() {}
    static final String ABI="CP12_TRAIN_PAGE_1";
    static final String FEATURES="CP12_TRAIN_FEATURE_PAGE",NUMERICAL="CP12_TRAIN_COMMIT";
    static final String PAGE="r24_training_page",APPLIED="r24_training_applied";
    private static final String TASK=ResearchTaskQueueR967.TABLE;
    static final String OPEN="state IN ('PENDING','HOLD','QUARANTINE')";
    private static final String LEGACY="R24_HOLD_NO_ORIGINAL_PAGE";
    enum Receipt { MATCH, MISSING, OTHER }
    enum Resolution { ACK_ONLY, HOLD, QUARANTINE, RESUME_PINNED_ONCE }

    static Resolution classify(String declared,CommitOutcome observed,Receipt actual){
        if(actual==Receipt.OTHER)return Resolution.QUARANTINE;
        if(observed==CommitOutcome.UNKNOWN)return Resolution.HOLD;
        if(observed==CommitOutcome.COMMITTED||observed==CommitOutcome.COMMITTED_DIAGNOSTIC_FAILED)
            return actual==Receipt.MATCH?Resolution.ACK_ONLY:Resolution.HOLD;
        if(actual!=Receipt.MISSING||observed!=CommitOutcome.ROLLED_BACK)return Resolution.QUARANTINE;
        if("COMMITTED".equals(declared)||"COMMITTED_DIAGNOSTIC_FAILED".equals(declared))return Resolution.QUARANTINE;
        if("NOT_SUBMITTED".equals(declared)||"UNKNOWN".equals(declared)||"ROLLED_BACK".equals(declared))
            return Resolution.RESUME_PINNED_ONCE;
        return Resolution.HOLD;
    }

    public static void install(SQLiteDatabase db){
        db.execSQL(SchemaR27.R31_WRITE_DDL[0]);
        db.execSQL(SchemaR27.R31_WRITE_DDL[1]);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PAGE+"(page_key TEXT PRIMARY KEY,task_id TEXT NOT NULL,"
            +"operation TEXT NOT NULL,owner_epoch TEXT NOT NULL,fence INTEGER NOT NULL,input_hash TEXT NOT NULL,"
            +"protocol TEXT NOT NULL,action_id TEXT NOT NULL,pre_cursor TEXT NOT NULL,post_cursor TEXT NOT NULL,"
            +"page_seq INTEGER NOT NULL,output_hash TEXT NOT NULL,payload_hash TEXT NOT NULL,"
            +"declaration TEXT NOT NULL DEFAULT 'UNKNOWN',state TEXT NOT NULL DEFAULT 'PENDING',"
            +"checks INTEGER NOT NULL DEFAULT 0,detail TEXT NOT NULL DEFAULT '',created_at INTEGER NOT NULL,"
            +"next_check INTEGER NOT NULL DEFAULT 0,resumed_by INTEGER NOT NULL DEFAULT 0,UNIQUE(task_id,fence))");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS r24_one_pending_page ON "+PAGE+"(task_id) WHERE "+OPEN);
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_page_due ON "+PAGE+"(state,next_check,task_id)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+APPLIED+"(page_key TEXT PRIMARY KEY,task_id TEXT NOT NULL,"
            +"payload_hash TEXT NOT NULL,output_hash TEXT NOT NULL,post_cursor TEXT NOT NULL,committed_at INTEGER NOT NULL)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_page_identity BEFORE UPDATE OF page_key,task_id,operation,owner_epoch,"
            +"fence,input_hash,protocol,action_id,pre_cursor,post_cursor,page_seq,output_hash,payload_hash,created_at ON "+PAGE
            +" BEGIN SELECT RAISE(ABORT,'R24_PAGE_IDENTITY'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_page_closed BEFORE UPDATE ON "+PAGE
            +" WHEN OLD.state IN ('ACK_ONLY','RESUME_PINNED_ONCE','QUARANTINE') BEGIN SELECT RAISE(ABORT,'R24_PAGE_CLOSED'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_page_unresolved BEFORE DELETE ON "+PAGE
            +" WHEN OLD."+OPEN+" BEGIN SELECT RAISE(ABORT,'R24_PAGE_UNRESOLVED'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_applied_immutable BEFORE UPDATE ON "+APPLIED
            +" BEGIN SELECT RAISE(ABORT,'R24_PAGE_APPLIED_IMMUTABLE'); END");
    }

    private static String hash(String...parts){
        StringBuilder b=new StringBuilder(ABI);
        for(String s:parts)b.append('|').append(s.length()).append(':').append(s);
        return V51ChecksumEngine.sha256(b.toString());
    }
    static final class Page {
        final String task,op,protocol,action,before,after,output,declared,state;
        final CommitIdentityR31 id;
        final long created;final int checks;
        Page(Lease lease,String operation,long seq,String cursor,String result){
            task=lease.id;op=operation;protocol=lease.sequence;action=lease.authorityRef;
            before=lease.cursor;after=cursor;output=result;declared="UNKNOWN";state="PENDING";
            created=System.currentTimeMillis();checks=0;
            id=identity(lease.owner,lease.generation,lease.inputHash,seq);
        }
        private CommitIdentityR31 identity(String owner,long fence,String input,long seq){
            String key=hash(task,op,owner,Long.toString(fence),input,protocol,action,before,Long.toString(seq));
            return new CommitIdentityR31(key,hash(key,after,output),task,owner,fence,input,seq,ABI);
        }
        Page(Cursor c){
            task=c.getString(1);op=c.getString(2);protocol=c.getString(6);action=c.getString(7);
            before=c.getString(8);after=c.getString(9);output=c.getString(11);declared=c.getString(13);
            state=c.getString(14);checks=c.getInt(15);created=c.getLong(16);
            id=identity(c.getString(3),c.getLong(4),c.getString(5),c.getLong(10));
            require(id.commitKey.equals(c.getString(0))&&id.payloadHash.equals(c.getString(12))
                    &&(FEATURES.equals(op)||NUMERICAL.equals(op)),"R24_PAGE_INTEGRITY");
        }
        boolean terminal(){return after.equals("COMPLETE");}
        void insert(SQLiteDatabase db,Lease lease){
            require(ResearchTaskQueueR967.owns(db,lease)&&task.equals(lease.id)
                    &&id.fence==lease.generation&&id.ownerEpoch.equals(lease.owner)&&before.equals(lease.cursor)
                    &&id.inputSnapshot.equals(lease.inputHash)&&protocol.equals(lease.sequence)&&action.equals(lease.authorityRef),
                    "R24_PAGE_STALE_PREPARE");
            db.execSQL("INSERT INTO "+PAGE+"(page_key,task_id,operation,owner_epoch,fence,input_hash,protocol,action_id,"
                    +"pre_cursor,post_cursor,page_seq,output_hash,payload_hash,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{id.commitKey,task,op,id.ownerEpoch,id.fence,id.inputSnapshot,protocol,action,before,after,
                            id.chunkSeq,output,id.payloadHash,created});
        }
        void applied(SQLiteDatabase db){
            require(db.inTransaction()&&original(db)==Receipt.MATCH,"R24_PAGE_WRITER_RESULT");
            db.execSQL("INSERT INTO "+APPLIED+"(page_key,task_id,payload_hash,output_hash,post_cursor,committed_at)"
                    +" VALUES(?,?,?,?,?,?)",new Object[]{id.commitKey,task,id.payloadHash,output,after,System.currentTimeMillis()});
            db.execSQL("UPDATE "+PAGE+" SET declaration='COMMITTED' WHERE page_key=? AND state='PENDING'",
                    new Object[]{id.commitKey});
            require(DevelopmentProductionCP12.changed(db)==1,"R24_PAGE_WRITER_CAS");
        }
        Receipt business(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT task_id,payload_hash,output_hash,post_cursor FROM "+APPLIED
                    +" WHERE page_key=?",new String[]{id.commitKey})){
                if(!c.moveToFirst())return Receipt.MISSING;
                if(!task.equals(c.getString(0))||!id.payloadHash.equals(c.getString(1))||!output.equals(c.getString(2))
                        ||!after.equals(c.getString(3))||c.moveToNext())return Receipt.OTHER;
            }
            return original(db);
        }
        Receipt verified(SQLiteDatabase db){
            Receipt record=business(db);
            return record==Receipt.MATCH&&!TrainingOutputR35.matches(db,this)?Receipt.OTHER:record;
        }
        // Never infer application from the declaration, from a later page, or from R31 alone.
        Receipt original(SQLiteDatabase db){
            String sql;
            if(FEATURES.equals(op))
                sql="SELECT prefix_hash FROM research_training_feature_cursor_cp12 WHERE task_id=? AND protocol_hash=? AND input_hash=? AND next_index=?";
            else if(!terminal())
                sql="SELECT payload_hash FROM research_task_checkpoint_v2 WHERE task_id=? AND input_hash=? AND lease_generation=?";
            else
                sql="SELECT a.artifact_hash FROM r952_artifact a JOIN research_development_receipt_v2 r"
                    +" ON r.artifact_hash=a.artifact_hash AND r.receipt_hash=a.development_receipt_hash"
                    +" JOIN "+TASK+" t ON t.result_hash=a.artifact_hash AND t.candidate_id=a.candidate_id"
                    +" WHERE t.task_id=? AND r.protocol_hash=? AND t.input_hash=? AND t.status='COMPLETED'";
            String[] args=FEATURES.equals(op)?new String[]{task,protocol,id.inputSnapshot,Long.toString(id.chunkSeq)}
                    :terminal()?new String[]{task,protocol,id.inputSnapshot}
                    :new String[]{task,id.inputSnapshot,Long.toString(id.fence)};
            try(Cursor c=db.rawQuery(sql,args)){
                if(!c.moveToFirst())return Receipt.MISSING;
                return output.equals(c.getString(0))&&!c.moveToNext()?Receipt.MATCH:Receipt.OTHER;
            }
        }
    }
    private static final String SELECT_PAGE="SELECT page_key,task_id,operation,owner_epoch,fence,input_hash,protocol,action_id,"
            +"pre_cursor,post_cursor,page_seq,output_hash,payload_hash,declaration,state,checks,created_at FROM "+PAGE;
    static Page pending(SQLiteDatabase db,String task){
        try(Cursor c=db.rawQuery(SELECT_PAGE+" WHERE task_id=? AND "+OPEN,new String[]{task})){
            if(!c.moveToFirst())return null;
            Page p=new Page(c);require(!c.moveToNext(),"R24_MULTIPLE_PENDING");return p;
        }
    }
    // The freeze slot can run before the independent recovery slot. A completed
    // queue task alone cannot publish an unconfirmed or isolated training result.
    public static void requireFreezeReady(SQLiteDatabase db,Lease freeze){
        if(!"FREEZE_CANDIDATE".equals(freeze.kind))throw new IllegalArgumentException("R35_WRONG_FREEZE_TASK");
        String sql=SELECT_PAGE+" page WHERE task_id IN (SELECT task_id FROM "+TASK
                +" WHERE kind='TRAIN_CANDIDATE' AND candidate_id=? AND stream_seq=? AND input_hash=?"
                +" AND status='COMPLETED' AND result_hash=?)"
                +" AND page.fence=(SELECT generation FROM "+TASK+" t WHERE t.task_id=page.task_id)";
        Page p;
        try(Cursor c=db.rawQuery(sql,new String[]{freeze.candidate,freeze.sequence,freeze.inputHash,freeze.authorityRef})){
            if(!c.moveToFirst()){
                // Only pre-page CP8 artifacts can take the original R958-only
                // verification path. Never manufacture a historical ACK.
                String missing="SELECT 1 FROM "+TrainingEvidenceR24.FIT+" WHERE artifact=? UNION ALL "
                        +"SELECT 1 FROM "+OnlineStreamR24.BASE+" WHERE artifact=? UNION ALL SELECT 1 FROM "+PAGE
                        +" WHERE task_id IN (SELECT task_id FROM "+TASK+" WHERE candidate_id=? AND stream_seq=?"
                        +" AND kind='TRAIN_CANDIDATE') LIMIT 1";
                try(Cursor old=db.rawQuery(missing,new String[]{freeze.authorityRef,freeze.authorityRef,freeze.candidate,freeze.sequence})){
                    if(old.moveToFirst())throw new DevelopmentProductionCP12.Wait("R35_TRAIN_OUTPUT_ISOLATED");
                }
                return;
            }
            p=new Page(c);
            if(c.moveToNext()||!p.terminal()||!NUMERICAL.equals(p.op)||!p.output.equals(freeze.authorityRef)
                    ||!p.protocol.equals(freeze.sequence)||!p.id.inputSnapshot.equals(freeze.inputHash)
                    ||"QUARANTINE".equals(p.state))
                throw new DevelopmentProductionCP12.Wait("R35_TRAIN_OUTPUT_ISOLATED");
        }
        if(!"ACK_ONLY".equals(p.state))throw new DevelopmentProductionCP12.Wait("R35_WAIT_TRAIN_ACK");
        if(p.verified(db)!=Receipt.MATCH||DatabaseCoordinator.readPageR24(db,p.op,p.id)!=CommitOutcome.COMMITTED)
            throw new DevelopmentProductionCP12.Wait("R35_TRAIN_OUTPUT_ISOLATED");
    }
    private static boolean oldAmbiguity(String reason){
        return "INFRA_COMMIT_RESOLUTION_REQUIRED".equals(reason)||"INFRA_COMMITTED_ACK_RECOVERY".equals(reason)
                ||LEGACY.equals(reason);
    }
    private static String owned(SQLiteDatabase db,Lease lease){
        if(TimeSourceR811.monoNowMs()<lease.monotonicUntil)
            try(Cursor c=db.rawQuery("SELECT last_error FROM "+TASK+" WHERE task_id=? AND kind='TRAIN_CANDIDATE'"
                +" AND status='RUNNING' AND generation=? AND lease_owner=? AND lease_until=? AND cursor=?"
                +" AND candidate_id=? AND stream_seq=? AND input_hash=? AND authority_ref=?",
                new String[]{lease.id,Long.toString(lease.generation),lease.owner,Long.toString(lease.leaseUntil),
                        lease.cursor,lease.candidate,lease.sequence,lease.inputHash,lease.authorityRef})){
                if(c.moveToFirst())return c.getString(0);
            }
        throw new DevelopmentProductionCP12.Wait("TRAIN_STALE_LEASE");
    }
    static void requirePermission(SQLiteDatabase db,Lease lease){
        if(oldAmbiguity(owned(db,lease))||pending(db,lease.id)!=null)
            throw new DevelopmentProductionCP12.Wait(LEGACY);
    }
    private static boolean recordLegacyHold(SQLiteDatabase db,Lease lease){
        require(ResearchTaskQueueR967.owns(db,lease)&&oldAmbiguity(owned(db,lease))
                &&pending(db,lease.id)==null&&ResearchTaskQueueR967.waitInputCP12(db,lease,LEGACY,60000),
                "R24_UNBOUND_WAIT_CAS");
        return false;
    }
    static boolean beforePrepare(DbStore store,Lease lease){
        SQLiteDatabase reader=store.readable();
        String previous=owned(reader,lease);
        Page p=pending(reader,lease.id);
        if(p==null){
            if(!oldAmbiguity(previous))return true;
            // A pre-upgrade WAIT_INPUT with no receipt identity cannot prove a rollback.
            return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_TRAIN_HOLD",
                    db->recordLegacyHold(db,lease));
        }
        return reconcile(store,p,lease);
    }
    // Completion closes the task in the owner's transaction. No new training
    // lease can be taken for that task. The existing recovery slot supplies ACK.
    static boolean ackCompleted(DbStore store,long endNs){
        if(System.nanoTime()+125_000_000L>=endNs)return false;
        SQLiteDatabase reader=store.readable();String task;
        try(Cursor c=reader.rawQuery("SELECT p.task_id FROM "+PAGE+" p JOIN "+TASK
                +" t ON t.task_id=p.task_id WHERE t.status='COMPLETED' AND p.state IN ('PENDING','HOLD')"
                +" AND p.next_check<=? ORDER BY p.next_check,p.task_id LIMIT 1",
                new String[]{Long.toString(System.currentTimeMillis())})){
            if(!c.moveToFirst())return false;task=c.getString(0);
        }
        Page p=pending(reader,task);if(p==null)return false;
        reconcile(store,p,null);return true;
    }
    private static boolean reconcile(DbStore store,Page p,Lease lease){
        DatabaseCoordinator writer=store.coordinatorForResearchR952();
        CommitOutcome observed;boolean collision=false;
        try{observed=writer.resolvePageR24(p.op,p.id);}
        catch(DatabaseCoordinator.WriteRejectedR31 fault){
            if(!"INTEGRITY".equals(fault.category))throw fault;
            observed=CommitOutcome.UNKNOWN;collision=true;
        }
        final CommitOutcome external=observed;
        final boolean conflict=collision;
        final Receipt read=p.verified(store.readable());
        return writer.runAtomicWriteOrThrowF01("R24_TRAIN_RECONCILE",db->
                decideVerified(db,p,lease,external,read,conflict,System.currentTimeMillis())==Resolution.RESUME_PINNED_ONCE);
    }
    static Resolution decideVerified(SQLiteDatabase db,Page p,Lease lease,CommitOutcome external,Receipt first,
                                     boolean collision,long now){
        require(db.inTransaction(),"R24_RESOLVE_TX");
        return decide(db,p,lease,external,first,collision||(first==Receipt.MATCH&&!TrainingOutputR35.matches(db,p)),now);
    }
    static Resolution decide(SQLiteDatabase db,Page p,Lease lease,CommitOutcome external,Receipt first,
                             boolean collision,long now){
        require(db.inTransaction(),"R24_RESOLVE_TX");
        Page current=pending(db,p.task);
        require(current!=null&&current.id.commitKey.equals(p.id.commitKey)&&current.id.payloadHash.equals(p.id.payloadHash)
                &&current.checks==p.checks&&current.declared.equals(p.declared),"R24_RECONCILE_STALE_PAGE");
        if(lease!=null){
            require(ResearchTaskQueueR967.owns(db,lease)&&lease.id.equals(p.task)&&lease.generation>p.id.fence,
                    "R24_RECONCILE_STALE_OWNER");
            collision|=!lease.sequence.equals(p.protocol)||!lease.inputHash.equals(p.id.inputSnapshot)
                    ||!lease.authorityRef.equals(p.action);
        }else{
            try(Cursor c=db.rawQuery("SELECT stream_seq,input_hash,authority_ref,result_hash FROM "+TASK
                    +" WHERE task_id=? AND status='COMPLETED'",new String[]{p.task})){
                require(c.moveToFirst(),"R24_TERMINAL_TASK_MISSING");
                collision|=!p.terminal()||!p.protocol.equals(c.getString(0))||!p.id.inputSnapshot.equals(c.getString(1))
                        ||!p.action.equals(c.getString(2))||!p.output.equals(c.getString(3));
            }
        }
        Receipt second=p.business(db);
        if(!collision&&external!=CommitOutcome.UNKNOWN){
            try{collision=DatabaseCoordinator.readPageR24(db,p.op,p.id)!=external;}
            catch(IllegalStateException integrity){
                if(!"R31_INTEGRITY_CONFLICT_COMMIT_PAYLOAD".equals(integrity.getMessage()))throw integrity;
                collision=true;
            }
        }
        Resolution result=classify(p.declared,external,second);
        if(first!=second||collision||"QUARANTINE".equals(current.state))result=Resolution.QUARANTINE;
        if(result==Resolution.ACK_ONLY&&lease!=null&&(p.terminal()||!lease.cursor.equals(p.after)))
            result=Resolution.QUARANTINE;
        if(result==Resolution.RESUME_PINNED_ONCE){
            // The R31 and business receipts are independently absent. A real
            // output or a moved cursor still rules out re-execution.
            if(lease==null||!lease.cursor.equals(p.before)||p.original(db)!=Receipt.MISSING)
                result=Resolution.QUARANTINE;
        }
        long delay=Math.min(60000L,1000L<<Math.min(6,p.checks));
        String reason="R24_"+result.name()+(result==Resolution.HOLD&&now-p.created>=300000?"_OVERDUE":"");
        String detail=p.declared+"|"+external+"|"+second+"|"+reason;
        if(!"QUARANTINE".equals(current.state)){
            db.execSQL("UPDATE "+PAGE+" SET state=?,checks=checks+1,next_check=?,detail=?,resumed_by=?"
                    +" WHERE page_key=? AND checks=? AND state IN ('PENDING','HOLD')",
                    new Object[]{result.name(),result==Resolution.HOLD?now+delay:0,detail,
                            result==Resolution.RESUME_PINNED_ONCE?lease.generation:0,p.id.commitKey,p.checks});
            require(DevelopmentProductionCP12.changed(db)==1,"R24_RESOLUTION_CAS");
        }
        if(lease!=null){
            switch(result){
                case RESUME_PINNED_ONCE:
                    db.execSQL("UPDATE "+TASK+" SET last_error=? WHERE task_id=? AND generation=? AND lease_owner=?"
                            +" AND status='RUNNING' AND cursor=?",new Object[]{reason,p.task,lease.generation,lease.owner,p.before});
                    require(DevelopmentProductionCP12.changed(db)==1,"R24_RESUME_CAS");break;
                case ACK_ONLY:
                    require(ResearchTaskQueueR967.yield(db,lease,p.after,reason,0),"R24_ACK_CAS");break;
                case HOLD:
                    require(ResearchTaskQueueR967.waitInputCP12(db,lease,reason,delay),"R24_HOLD_CAS");break;
                case QUARANTINE:
                    // Isolate the page, never reject the model for an accounting fault.
                    require(ResearchTaskQueueR967.waitInputCP12(db,lease,reason,60000),"R24_QUARANTINE_CAS");
                    db.execSQL("UPDATE "+TASK+" SET available_at=? WHERE task_id=? AND generation=? AND status='WAIT_INPUT'",
                            new Object[]{Long.MAX_VALUE,p.task,lease.generation});
                    require(DevelopmentProductionCP12.changed(db)==1,"R24_QUARANTINE_WATERMARK");break;
            }
        }
        return result;
    }

    static void commitFeatures(DbStore store,Lease lease,int next,String prefix,DatabaseCoordinator.WriteCallable<Boolean> body){
        commit(store,lease,new Page(lease,FEATURES,next,"FEATURES|"+next+'|'+prefix,prefix),body);
    }
    static void commitBatch(DbStore store,Lease lease,ResearchTrainingHookRegistryR952.DevelopmentBatchCP11 batch){
        String output=batch.complete?V51ChecksumEngine.sha256("CP8_DEV_ARTIFACT|"+lease.candidate+'|'+batch.protocolHash+'|'
                +batch.modelHash+'|'+batch.receiptHash):batch.newCheckpointHash;
        Page p=new Page(lease,NUMERICAL,batch.rowCursor,batch.complete?"COMPLETE":batch.queueCursor,output);
        commit(store,lease,p,db->{
            String result=ResearchDirectorR952.commitCandidateBatchCP11(db,lease,batch);
            return batch.complete?output.equals(result):"YIELDED".equals(result);
        });
    }
    private static void commit(DbStore store,Lease lease,Page p,DatabaseCoordinator.WriteCallable<Boolean> body){
        DatabaseCoordinator writer=store.coordinatorForResearchR952();
        writer.runAtomicWriteOrThrowF01("R24_TRAIN_INTENT",db->{p.insert(db,lease);return true;});
        try{
            DatabaseCoordinator.CommitResultR31<Boolean> done=writer.runIdempotentAtomicWriteR31(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.RESEARCH_DATA,p.op),p.id,db->{
                require(ResearchTaskQueueR967.owns(db,lease),"R24_STALE_PAGE_OWNER");
                require(Boolean.TRUE.equals(body.call(db)),"R24_MISSING_PAGE_OUTPUT");
                require(TrainingOutputR35.matches(db,p),"R35_TRAIN_OUTPUT_MISMATCH");
                p.applied(db);return Boolean.TRUE;
            },Boolean.TRUE);
            require(Boolean.TRUE.equals(done.value),"R24_PAGE_NOT_COMMITTED");
            if(done.replay&&p.verified(store.readable())!=Receipt.MATCH)
                throw new DevelopmentProductionCP12.Wait("INFRA_COMMITTED_ACK_RECOVERY");
        }catch(DatabaseCoordinator.WriteRejectedR31 failure){
            // A post-commit diagnostic is never allowed to overwrite an application record.
            if(failure.commitOutcome==CommitOutcome.ROLLED_BACK)try{
                writer.runAtomicWriteOrThrowF01("R24_TRAIN_DECLARATION",db->{
                    db.execSQL("UPDATE "+PAGE+" SET declaration='ROLLED_BACK' WHERE page_key=? AND state='PENDING'"
                            +" AND declaration='UNKNOWN'",new Object[]{p.id.commitKey});
                    return true;
                });
            }catch(RuntimeException unavailable){failure.addSuppressed(unavailable);}
            throw failure;
        }
    }
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
}
