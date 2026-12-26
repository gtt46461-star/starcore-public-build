package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.util.*;
import static com.ethk3.novaonepro.r952.OnlineStateR24.*;
import static com.ethk3.novaonepro.r952.OnlineStreamR24.*;
import static com.ethk3.novaonepro.r952.RollingLearnerR343.EVENT;

/** One exact issue at a time. Joining the durable calendar avoids O(candidates)
 * appends in the settlement writer. No advancement to max(issue). */
final class OnlineTrainR24 {
    private OnlineTrainR24(){}
    private static final String PENDING=" FROM "+HEAD+" h JOIN "+BASE+" b ON b.stream=h.stream JOIN "
            +DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=h.next_issue LEFT JOIN "+EVENT+
            " e ON e.target_issue=h.next_issue WHERE h.state='ACTIVE' AND ((e.target_issue IS NOT NULL AND t.status='COMPLETED')"
            +" OR t.status='NO_PREDRAW_CANONICAL_TERMINAL') AND NOT EXISTS(SELECT 1 FROM "+ResearchTaskQueueR967.TABLE+
            " q WHERE q.kind='"+TRAIN+"' AND q.candidate_id=b.candidate AND q.target_issue=h.next_issue AND q.stream_seq=h.stream)";
    static boolean due(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1"+PENDING+" LIMIT 1",null)){return c.moveToFirst();}
    }
    static String plan(SQLiteDatabase db){
        require(db.inTransaction(),"PLAN_TX");
        try(Cursor c=db.rawQuery("SELECT b.candidate,h.stream,h.next_issue,h.version,t.settlement_hash"
                +PENDING+" ORDER BY h.next_issue,h.stream LIMIT 1",null)){
            if(!c.moveToFirst())return "";
            String candidate=c.getString(0),stream=c.getString(1),issue=c.getString(2),version=c.getString(3),settlement=c.getString(4);
            require(settlement!=null&&settlement.matches("[a-f0-9]{64}"),"SETTLEMENT_FORMAT");
            String id=ResearchTaskQueueR967.enqueue(db,TRAIN,candidate,issue,stream,settlement,version);
            ResearchTaskQueueR967.pin(db,id,DbHelper.TABLE_DRAWS,issue);
            ResearchTaskQueueR967.pin(db,id,FrozenCandidateAdapterR958.PREDRAW,issue);
            return id;
        }
    }
    static final class Source {
        final String stream,issue,candidate,version,frozen,ast,event,settlement,frameHash;
        final String features,probabilities,observed,input,record;
        final int mask,actual;
        final long generation,captured,deadline;
        final List<String> bindings;
        Source(SQLiteDatabase db,Lease task){
            stream=task.sequence;issue=task.issue;candidate=task.candidate;version=task.authorityRef;
            require(TRAIN.equals(task.kind)&&TargetIssueResolver.isValid(issue),"TASK");
            int position;String drawHash;long completed;
            bindings=new ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT h.version,h.generation,h.frozen_id,b.ast,b.position,t.settlement_hash,"
                    +"t.completed_at,t.draw_hash,t.status,e.receipt_hash,e.completed_at,e.draw_hash,e.settlement_hash,"
                    +"t.draw_issue,parent.structural_hash,parent.state,h.first_issue,b.validation_last"
                    +" FROM "+HEAD+" h JOIN "+BASE+" b ON b.stream=h.stream JOIN r952_candidate parent ON parent.candidate_id=b.candidate"
                    +" JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=h.next_issue"
                    +" LEFT JOIN "+EVENT+" e ON e.target_issue=h.next_issue WHERE h.stream=? AND b.candidate=?"
                    +" AND h.state='ACTIVE' AND h.next_issue=?",new String[]{stream,candidate,issue})){
                require(c.moveToFirst()&&version.equals(c.getString(0)),"PREDECESSOR");
                generation=c.getLong(1);frozen=c.getString(2);ast=c.getString(3);position=c.getInt(4);
                settlement=c.getString(5);completed=c.getLong(6);drawHash=c.getString(7);
                require(task.inputHash.equals(settlement)&&completed>0&&ast.equals(c.getString(14))
                        &&issue.compareTo(c.getString(16))>=0&&issue.compareTo(c.getString(17))>0,"SOURCE_IDENTITY");
                require(!Arrays.asList("QUARANTINED","RESOURCE_RETIRED","QUALITY_PRUNED").contains(c.getString(15)),"PARENT_RETIRED");
                if("NO_PREDRAW_CANONICAL_TERMINAL".equals(c.getString(8))){
                    require(c.isNull(9),"TERMINAL_COLLISION");
                    event=hash("TERMINAL",issue,settlement,completed);
                }else{
                    event=c.getString(9);
                    require("COMPLETED".equals(c.getString(8))&&issue.equals(c.getString(13))&&completed==c.getLong(10)
                            &&drawHash!=null&&drawHash.equals(c.getString(11))&&settlement.equals(c.getString(12))
                            &&V51ChecksumEngine.sha256("R343_SETTLED_LEARNING_SOURCE|"+issue+'|'+drawHash+'|'+settlement+'|'+completed)
                            .equals(event),"SETTLEMENT_RECEIPT");
                }
                bind(c);
            }
            try(Cursor c=db.rawQuery("SELECT i.version,i.features,i.probabilities,i.mask,i.input_hash,i.record_hash,"
                    +"i.captured,i.deadline,i.frame_hash,r.record_hash,r.input_hash,r.captured_at,r.position,r.proof_error "
                    +"FROM "+INPUT+" i LEFT JOIN "+FrozenCandidateAdapterR958.PREDRAW+" r ON r.candidate_id=?"
                    +" AND r.target_issue=i.target WHERE i.stream=? AND i.target=?",new String[]{frozen,stream,issue})){
                if(!c.moveToFirst()){
                    frameHash=features=probabilities=observed=input=record="";mask=0;actual=0;captured=deadline=0;
                    return;
                }
                observed=c.getString(0);features=c.getString(1);probabilities=c.getString(2);mask=c.getInt(3);
                input=c.getString(4);record=c.getString(5);captured=c.getLong(6);deadline=c.getLong(7);frameHash=c.getString(8);
                require(record.equals(c.getString(9))&&input.equals(c.getString(10))&&captured==c.getLong(11)
                        &&position==c.getInt(12)&&"".equals(c.getString(13))&&captured>0&&captured<deadline,"PREDRAW_AUTHORITY");
                require("COMPLETED".equals(bindings.get(8)),"TERMINAL_WITH_FRAME");
                bind(c);
            }
            // Only an independently confirmed business draw supplies a label.
            // Neither the hit flag nor the formal or evaluation label is an input.
            try(Cursor c=db.rawQuery("SELECT d.dirty,d.open_time,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,"
                    +"a.canonical_draw_hash,a.* FROM "+DrawDependencyInputCP12.SOURCE+" d JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+
                    " a ON a.target_issue=d.issue AND a.status='CONFIRMED_CANONICAL_DRAW' WHERE d.issue=?",new String[]{issue})){
                if(!c.moveToFirst())throw new DevelopmentProductionCP12.Wait("WAIT_AUTHORITATIVE_DRAW");
                Models.Draw draw=new Models.Draw();draw.issue=issue;draw.openTime=c.getLong(1);
                for(int i=0;i<10;i++)draw.numbers[i]=c.getInt(i+2);
                require(c.getInt(0)==0&&draw.isValid()&&drawHash.equals(DrawHashR36.sha256V2(draw))
                        &&(drawHash.equals(c.getString(12))||DrawHashR36.sha256(draw).equals(c.getString(12)))
                        &&captured<draw.openTime&&draw.openTime<=completed,"CANONICAL_DRAW");
                // Older, narrow canonical adapters have no conflict counter.
                // On R811 a confirmed status alone does not clear a dispute.
                int disputes=c.getColumnIndex("conflict_count");
                require(disputes<0||(c.getType(disputes)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(disputes)==0L),
                        "CANONICAL_CONFLICT");
                actual=draw.getNumberAtPosition(position);
                for(int i=0;i<13;i++)bindings.add(c.getString(i));
                require(!c.moveToNext(),"MULTIPLE_DRAWS");
                var original=DrawDependencyInputCP12.originalsR24(db,Collections.singleton(issue)).get(issue);
                require(original!=null&&original.at(position)==actual&&original.opened==draw.openTime
                        &&original.seen>captured&&original.seen<=completed,"RETAINED_ORIGINAL");
                bindings.add(original.hash);
            }
        }
        private void bind(Cursor c){
            for(int i=0;i<c.getColumnCount();i++)bindings.add(c.getString(i));
        }
    }
    static final class Prepared {
        final Source source;
        final Snapshot prior;
        final Result result;
        Prepared(SQLiteDatabase db,Lease task){
            require(!db.inTransaction(),"NUMERICS_IN_WRITER");
            Source s=source=new Source(db,task);
            prior=read(db,s.stream,s.version);
            Snapshot base=s.version.equals(s.stream)?prior:read(db,s.stream,s.stream);
            prior.sameInput(base.m);
            Frame frame=null;
            if(!s.frameHash.isEmpty()){
                Snapshot original=s.observed.equals(s.version)?prior:read(db,s.stream,s.observed);
                original.sameInput(base.m);
                frame=new Frame(original,s.stream,s.issue,s.features,s.input,s.record);
                require(s.frameHash.equals(frame.hash)&&frame.mask==s.mask&&s.probabilities.equals(frame.probabilities),"FRAME_REPLAY");
            }
            result=new Result(prior,s.stream,s.issue,frame,s.event,s.actual);
        }
    }
    static String commit(SQLiteDatabase db,Lease task,Prepared p){
        require(db.inTransaction()&&ResearchTaskQueueR967.owns(db,task),"LEASE");
        Source s=p.source;
        require(s.stream.equals(task.sequence)&&s.issue.equals(task.issue)&&s.candidate.equals(task.candidate)
                &&s.version.equals(task.authorityRef)&&s.bindings.equals(new Source(db,task).bindings),"SOURCE_CAS");
        Snapshot prior=p.prior;Result r=p.result;
        try(Cursor c=db.rawQuery("SELECT model_hash,optimizer_hash,model,optimizer,steps FROM "+VERSION+
                " WHERE version=? AND stream=?",new String[]{s.version,s.stream})){
            require(c.moveToFirst()&&prior.modelHash.equals(c.getString(0))&&prior.optimizerHash.equals(c.getString(1))
                    &&prior.payload.equals(c.getString(2))&&Arrays.equals(prior.state,c.getBlob(3))
                    &&(prior.selected==null?0:prior.selected.steps)==c.getLong(4),"STATE_CAS");
        }
        if(r.updates>0){
            db.execSQL("INSERT INTO "+VERSION+" VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{r.version,s.stream,s.issue,
                    s.version,r.payload,r.model,r.state,r.optimizerHash,r.steps,r.receipt});
            ResearchTaskQueueR967.enqueue(db,FREEZE,s.candidate,s.issue,s.stream,r.receipt,r.version);
        }
        db.execSQL("INSERT INTO "+RECEIPT+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{s.stream,
                s.issue,s.event,s.settlement,s.version,r.version,prior.modelHash,r.model,r.frame,
                s.actual==0?null:s.actual,r.predrawLoss,r.gradientLoss,r.kind,r.updates,r.steps-r.updates,
                r.steps,r.receipt,System.currentTimeMillis()});
        String next=TargetIssueResolver.next(s.issue).targetIssue;
        db.execSQL("UPDATE "+HEAD+" SET next_issue=?,version=?,generation=generation+1,train_n=train_n+? WHERE stream=?"
                +" AND generation=? AND version=? AND next_issue=? AND state='ACTIVE'",new Object[]{next,r.version,
                r.updates,s.stream,s.generation,s.version,s.issue});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){require(c.moveToFirst()&&c.getInt(0)==1,"HEAD_CAS");}
        // Ignore-mode inserts, interrupted schema upgrades or stale triggers
        // cannot close this lease without the actual consumer state.
        try(Cursor c=db.rawQuery("SELECT h.next_issue,h.version,h.generation,r.receipt,r.updates,r.frame,r.source,"
                +"r.before_hash,r.after_hash,r.before_steps,r.after_steps,r.predraw_loss,r.gradient_loss,r.actual,"
                +"r.settlement,r.kind,v.model_hash,v.optimizer_hash,v.steps,v.target,v.prior,v.receipt"
                +" FROM "+HEAD+" h JOIN "+RECEIPT+" r ON r.stream=h.stream AND r.version=h.version"
                +" JOIN "+VERSION+" v ON v.stream=h.stream AND v.version=h.version"
                +" WHERE h.stream=? AND r.target=? AND r.prior=?",new String[]{s.stream,s.issue,s.version})){
            require(c.moveToFirst()&&next.equals(c.getString(0))&&r.version.equals(c.getString(1))
                    &&c.getLong(2)==s.generation+1&&r.receipt.equals(c.getString(3))&&r.updates==c.getInt(4)
                    &&r.frame.equals(c.getString(5))&&s.event.equals(c.getString(6))&&prior.modelHash.equals(c.getString(7))
                    &&r.model.equals(c.getString(8))&&c.getLong(9)==r.steps-r.updates&&c.getLong(10)==r.steps
                    &&sameLoss(c,11,r.predrawLoss)&&sameLoss(c,12,r.gradientLoss)
                    &&(s.actual==0?c.isNull(13):s.actual==c.getInt(13))&&s.settlement.equals(c.getString(14))
                    &&r.kind.equals(c.getString(15))&&r.model.equals(c.getString(16))&&r.optimizerHash.equals(c.getString(17))
                    &&r.steps==c.getLong(18)&&(r.updates==0||s.issue.equals(c.getString(19))
                    &&s.version.equals(c.getString(20))&&r.receipt.equals(c.getString(21)))&&!c.moveToNext(),"RECEIVER_CAS");
        }
        ResearchTaskQueueR967.complete(db,task,r.receipt);
        return r.receipt;
    }
    private static boolean sameLoss(Cursor c,int column,Double expected){
        return expected==null?c.isNull(column):!c.isNull(column)&&Double.compare(c.getDouble(column),expected)==0;
    }
    /** Consume a committed event again only as a consistency check. An authority
     * revision suspends the affected stream, never rewriting the original gradient. */
    static int reconcile(SQLiteDatabase db,String issue,String event,String settlement){
        if(!installed(db))return 0;
        require(db.inTransaction(),"REPLAY_TX");
        db.execSQL("INSERT OR IGNORE INTO "+REVIEW+" SELECT stream,target,source,?,'SETTLEMENT_REVISED',? FROM "
                +RECEIPT+" WHERE target=? AND (source<>? OR settlement<>?)",
                new Object[]{event,System.currentTimeMillis(),issue,event,settlement});
        db.execSQL("UPDATE "+HEAD+" SET state='QUARANTINED' WHERE state='ACTIVE' AND stream IN"
                +" (SELECT stream FROM "+REVIEW+" WHERE target=?)",new Object[]{issue});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){return c.moveToFirst()?c.getInt(0):0;}
    }
    static boolean quarantine(SQLiteDatabase db,Lease task,String reason){
        if(!ResearchTaskQueueR967.owns(db,task))return false;
        String observed="";
        try(Cursor c=db.rawQuery("SELECT settlement_hash FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" WHERE target_issue=?",
                new String[]{task.issue})){if(c.moveToFirst()&&!c.isNull(0))observed=c.getString(0);}
        db.execSQL("INSERT OR IGNORE INTO "+REVIEW+" VALUES(?,?,?,?,?,?)",new Object[]{task.sequence,task.issue,
                task.inputHash,observed,reason,System.currentTimeMillis()});
        db.execSQL("UPDATE "+HEAD+" SET state='QUARANTINED' WHERE stream=?",new Object[]{task.sequence});
        require(ResearchTaskQueueR967.failTerminalCP12(db,task,reason),"FAILED_CAS");
        return true;
    }
    /** Alternate admitted turns within the existing rolling slot. No separate executor. */
    static boolean drain(DbStore store,boolean publication,long end){
        if(!TrainingSliceR24.continuationTurn()||System.nanoTime()+100_000_000>=end)return false;
        SQLiteDatabase read=store.readable();
        if(!installed(read))return false;
        String kind=publication?FREEZE:TRAIN;
        if(!ResearchTaskQueueR967.hasReady(read,kind,System.currentTimeMillis())&&(publication||!due(read)))return false;
        DatabaseCoordinator owner=store.coordinatorForResearchR952();
        Lease task=owner.runAtomicWrite(publication?"R343_ROLLING_FREEZE_CLAIM":"R343_ROLLING_CLAIM",db->{
            if(!publication&&RollingLearnerR343.queueHasCapacityR343(db))plan(db);
            return ResearchTaskQueueR967.claim(db,kind,System.currentTimeMillis());
        },null);
        if(task==null)return false;
        TrainingSliceR24.claimed(task);
        String reason;
        try(MemoryBudgetCP4.Lease memory=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(4L<<20)){
            String pauseCode=TrainingSliceR24.pauseAfterClaim();
            if(pauseCode!=null)throw new DevelopmentProductionCP12.Wait(pauseCode);
            ResearchWorkBudgetR927.checkpoint();
            DatabaseCoordinator.WriteCallable<String> write;
            if(publication){
                OnlinePublicationR24.Frozen frozen=OnlinePublicationR24.prepare(read,task);
                write=db->OnlinePublicationR24.consume(db,task,frozen);
            }else{
                Prepared prepared=new Prepared(read,task);
                write=db->commit(db,task,prepared);
            }
            ResearchWorkBudgetR927.checkpoint();
            pauseCode=TrainingSliceR24.pauseAfterClaim();
            if(pauseCode!=null)throw new DevelopmentProductionCP12.Wait(pauseCode);
            if(System.nanoTime()+50_000_000L>=end)throw new DevelopmentProductionCP12.Wait("TRAIN_WRITER_RUNWAY");
            if(owner.runAtomicWrite(publication?"R343_ROLLING_FREEZE_COMMIT":"R343_ROLLING_COMMIT",write,null)!=null)return true;
            reason="R24_DEV_WRITER_RETRY";
        }catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded pressure){
            reason=TrainingSliceR24.preemption(pressure);
        }catch(DevelopmentProductionCP12.Wait hold){
            reason=hold.reason;
        }catch(IllegalStateException|IllegalArgumentException drift){
            String code=drift.getMessage();
            if(code==null||(!code.startsWith("R24_DEV_")&&!code.startsWith("R24_OPTIMIZER_")
                    &&!code.startsWith("FEATURE_VECTOR_")&&!code.startsWith("MODEL_")))throw drift;
            if(owner.runAtomicWrite("R343_ROLLING_COMMIT",db->quarantine(db,task,code),false))return true;
            reason="R24_DEV_REVIEW_PENDING";
        }
        final String pause=reason;
        ResearchWorkBudgetR927.finishLeaseReceiptR66(()->owner.runAtomicWrite("R343_ROLLING_YIELD",
                db->ResearchTaskQueueR967.yield(db,task,task.cursor,pause,1000),false));
        return true;
    }
}
