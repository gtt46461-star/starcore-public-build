package com.ethk3.novaonepro;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.ArrayList;

/** W04. Reconcile only post-settlement side effects. No authority over bets or core settlement. */
final class ResearchOutboxDrainR906 {
    private ResearchOutboxDrainR906() {}
    private static final String OUT=DbHelper.TABLE_R906_SETTLEMENT_OUTBOX;
    private static final String JOB=DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB;
    private static final String DEFERRED="DEFERRED_ACTION_EVIDENCE", COMPACT="RESEARCH_COMPACT_LABEL";
    private static final int LIMIT=8;

    // Select the actual due events. Completed history must not use any of these slots.
    // Only released owners are eligible. A live RUNNING lease is never taken over here.
    private static final String QUEUE="SELECT e.event_id,e.event_type,e.target_issue,e.subject_id,"
            +"e.payload_hash,e.status,e.lease_generation,e.next_attempt_at,e.attempts,j.rowid,j.snapshot_hash"
            +" FROM "+OUT+" e LEFT JOIN "+JOB+" j ON j.target_issue=e.target_issue"
            +" WHERE e.event_type=? AND e.subject_id=? AND e.status IN ('PENDING','RETRY_WAIT')"
            +" AND e.next_attempt_at<=? AND e.lease_until<=? AND e.lease_owner=''"
            +" AND (e.event_type='RESEARCH_COMPACT_LABEL' OR j.status='COMPLETED')"
            +" ORDER BY CASE WHEN e.next_attempt_at=0 THEN e.created_at ELSE e.next_attempt_at END,"
            +"e.priority DESC,e.target_issue,e.event_id LIMIT ?";
    private static final String CAS="event_id=? AND event_type=? AND target_issue=? AND subject_id=?"
            +" AND payload_hash=? AND status=? AND lease_generation=? AND next_attempt_at=? AND attempts=?"
            +" AND lease_owner='' AND lease_until<=?";
    private static final String PROVENANCE="SELECT t.settlement_hash,l.record_hash,s.snapshot_hash,s.action_space_hash"
            +" FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t"
            +" JOIN "+DbHelper.TABLE_R906_ISSUE_CLOSURE+" c ON c.target_issue=t.target_issue"
            +" JOIN "+DbHelper.TABLE_R35_OOS_LABEL+" l ON l.target_issue=t.target_issue"
            +" JOIN "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" s ON s.target_issue=t.target_issue"
            +" WHERE t.target_issue=? AND t.status='COMPLETED' AND c.core_status='COMPLETED'"
            +" AND c.eligibility='ELIGIBLE_PREDRAW' AND t.settlement_hash=c.settlement_hash"
            +" AND t.draw_hash=c.draw_hash AND length(t.draw_hash)=64 AND length(t.settlement_hash)=64"
            +" AND l.strict_oos=1 AND l.pre_draw_frozen=1 AND s.settled=1 AND s.pre_draw_frozen=1"
            +" AND c.oos_record_hash=l.record_hash AND c.predraw_record_hash=s.record_hash"
            +" AND length(l.record_hash)=64 AND length(s.record_hash)=64"
            +" AND s.actual_number=l.actual_number AND s.hit_label=l.hit_label"
            +" AND c.actual_number=l.actual_number AND c.hit_label=l.hit_label";
    private static final String JOB_MATCH="SELECT 1 FROM "+JOB
            +" WHERE rowid=? AND target_issue=? AND snapshot_hash=? AND status='COMPLETED'"
            +" AND job_type='V51_FULL_EVIDENCE_R36' AND snapshot_schema=? AND core_materialized=1"
            +" AND number_rows=100 AND action_rows=1200 AND cursor_version=1 AND next_action_ordinal=1200";

    static final class Batch {
        int compact,deferred,retries,conflicts;
        boolean remaining;
        String lastTarget="",firstProblem="";
        boolean complete(){return retries==0&&conflicts==0&&!remaining;}
        String detail(){
            return "deferred="+deferred+"|feedbackRetries="+retries+"|feedbackConflicts="+conflicts
                    +"|dueRemaining="+remaining+"|feedbackFirst="+firstProblem;
        }
    }

    private static final class Entry {
        final String id,type,target,subject,payload,status,snapshot;
        final long generation,due,attempts,rowid;
        Entry(Cursor c){
            id=c.getString(0);type=c.getString(1);target=c.getString(2);subject=c.getString(3);
            payload=c.getString(4);status=c.getString(5);generation=c.getLong(6);due=c.getLong(7);
            attempts=c.getLong(8);rowid=c.getLong(9);snapshot=c.getString(10);
        }
        boolean deferred(){return DEFERRED.equals(type);}
        String[] token(long now){
            return new String[]{id,type,target,subject,payload,status,Long.toString(generation),
                    Long.toString(due),Long.toString(attempts),Long.toString(now)};
        }
    }

    private static ArrayList<Entry> due(SQLiteDatabase db,boolean deferred,long now){
        String at=Long.toString(now);
        ArrayList<Entry> out=new ArrayList<Entry>();
        try(Cursor rows=db.rawQuery(QUEUE,new String[]{deferred?DEFERRED:COMPACT,
                deferred?"1200_ACTION_SPACE":"PRODUCTION",at,at,Integer.toString(LIMIT+1)})){
            while(rows.moveToNext())out.add(new Entry(rows));
        }
        return out;
    }

    static Batch drain(DbStore store,long deadline){
        Batch batch=new Batch();
        ResearchWorkBudgetR927.checkpoint();
        long now=System.currentTimeMillis();
        SQLiteDatabase reader=store.readable();
        ArrayList<Entry> labels=due(reader,false,now),proofs=due(reader,true,now);
        batch.remaining=labels.size()>LIMIT||proofs.size()>LIMIT;
        for(int i=0;i<LIMIT;i++){
            if(i>=labels.size()&&i>=proofs.size())break;
            for(int kind=0;kind<2;kind++){
                ArrayList<Entry> list=kind==0?labels:proofs;
                if(i>=list.size())continue;
                if(TimeSourceR811.monoNowMs()>=deadline){batch.remaining=true;return batch;}
                ResearchWorkBudgetR927.checkpoint();
                Entry item=list.get(i);
                batch.lastTarget=item.target;
                // Replay original snapshot bytes, the 1200 distinct K3 keys and their values
                // outside the coordinator's writer. The writer rechecks the proof identity.
                String action=null;
                if(item.deferred()){
                    try{action=DeferredEvidenceWriterR36.archivedActionSpaceR344(reader,item.rowid);}
                    catch(IllegalArgumentException|IllegalStateException badProof){action=null;}
                }
                ResearchWorkBudgetR927.checkpoint();
                final String validated=action;
                String state=store.coordinatorR36().runAtomicWrite(
                        item.deferred()?"R906_DEFERRED_OUTBOX_RECONCILE":"R906_COMPACT_LABEL",
                        new DatabaseCoordinator.WriteCallable<String>(){
                            public String call(SQLiteDatabase db){
                                return commit(db,item,validated);
                            }
                        },"WRITE_FAILED");
                if("DONE".equals(state)){
                    if(item.deferred())batch.deferred++;else batch.compact++;
                }else{
                    if("CHANGED".equals(state)||"WRITE_FAILED".equals(state))batch.conflicts++;
                    else batch.retries++;
                    if(batch.firstProblem.isEmpty())batch.firstProblem=item.type+"@"+item.target+"/"+state;
                }
            }
        }
        return batch;
    }

    private static String commit(SQLiteDatabase db,Entry e,String action){
        if(!db.inTransaction())throw new IllegalStateException("R906_ATOMIC_REQUIRED");
        ResearchWorkBudgetR927.checkpointRealtime();
        long now=System.currentTimeMillis();
        String[] token=e.token(now);
        try(Cursor lock=db.rawQuery("SELECT 1 FROM "+OUT+" WHERE "+CAS,token)){
            if(!lock.moveToFirst()||e.due>now)return "CHANGED";
        }
        String reason=checkAndCapture(db,e,action);
        boolean done=reason.isEmpty();
        ContentValues fields=new ContentValues();
        fields.put("status",done?SettlementOutboxR906.DONE:SettlementOutboxR906.RETRY_WAIT);
        fields.put("attempts",e.attempts+1L);
        fields.put("completed_at",done?now:0L);
        fields.put("updated_at",now);
        fields.put("last_progress_at",now);
        fields.put("last_error_code",reason);
        fields.put("next_attempt_at",done?0L:now+5000L*(1L<<Math.min(6L,Math.max(0L,e.attempts))));
        if(db.update(OUT,fields,CAS,token)!=1)throw new IllegalStateException("R906_RECEIPT_CHANGED");
        return done?"DONE":reason;
    }

    private static String checkAndCapture(SQLiteDatabase db,Entry e,String action){
        if(!TargetIssueResolver.isValid(e.target)
                ||!SettlementOutboxR906.eventId(e.type,e.target,e.subject,e.payload).equals(e.id))
            return "EVENT_IDENTITY";
        try(Cursor source=db.rawQuery(PROVENANCE,new String[]{e.target})){
            if(!source.moveToFirst())return "SOURCE_MISSING_OR_CONFLICT";
            if(!e.payload.equals(source.getString(e.deferred()?0:1)))return "PAYLOAD_CONFLICT";
            if(e.deferred()&&(action==null||e.snapshot==null||!e.snapshot.equals(source.getString(2))
                    ||!action.equals(source.getString(3))))return "FULL_REPLAY_UNCONFIRMED";
        }
        if(!e.deferred())return ResearchCompactLabelR906.captureWithinWrite(db,e.target)?"":"COMPACT_NOT_COMMITTED";
        try(Cursor job=db.rawQuery(JOB_MATCH,new String[]{Long.toString(e.rowid),e.target,e.snapshot,
                Integer.toString(AppConfig.R36_SNAPSHOT_SCHEMA)})){
            if(!job.moveToFirst())return "DEFERRED_JOB_CHANGED";
        }
        return DeferredEvidenceWriterR36.confirmedActionReceiptR344(db,e.rowid,action)?"":"FULL_RECEIPT_CHANGED";
    }
}
