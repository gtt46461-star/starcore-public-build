package com.ethk3.novaonepro;

import android.database.Cursor;
import java.util.function.BooleanSupplier;
import android.database.sqlite.SQLiteDatabase;
import static com.ethk3.novaonepro.SettlementTaskStoreR36.*;

/**
 * Bidirectional, resumable seek over existing obligations. No predictions,
 * labels, virtual draws, raw HTTP or task completions are created here.
 */
final class SettlementReconcileR35 {
    static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK,OBS=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    static final String REVIEW="r35_settlement_review",HEAD="r35_settlement_head",PAGE="r35_settlement_seek";
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("SETTLEMENT_REVIEW",new String[]{
        "CREATE TABLE "+REVIEW+"(target TEXT NOT NULL,digest TEXT NOT NULL,at INTEGER NOT NULL,direction TEXT NOT NULL,"
        +"task_status TEXT NOT NULL,task_hash TEXT NOT NULL,draw_state TEXT NOT NULL,hot INTEGER NOT NULL,"
        +"retained INTEGER NOT NULL,draw_hash TEXT NOT NULL,input_hash TEXT NOT NULL,opened INTEGER NOT NULL,"
        +"first_seen INTEGER NOT NULL,freeze_state TEXT NOT NULL,canonical TEXT NOT NULL,history TEXT NOT NULL,"
        +"snapshot TEXT NOT NULL,committed INTEGER NOT NULL,resolution TEXT NOT NULL,PRIMARY KEY(target,digest)) WITHOUT ROWID",
        "CREATE TABLE "+HEAD+"(target TEXT PRIMARY KEY,digest TEXT NOT NULL,"
        +"FOREIGN KEY(target,digest) REFERENCES "+REVIEW+"(target,digest)) WITHOUT ROWID",
        "CREATE TABLE "+PAGE+"(direction TEXT PRIMARY KEY,last_issue TEXT NOT NULL,visited INTEGER NOT NULL,"
        +"cycles INTEGER NOT NULL,at INTEGER NOT NULL) WITHOUT ROWID",
        "CREATE INDEX r35_settlement_status ON "+REVIEW+"(resolution,target)"},
        AdditiveDomainR35.appendOnly(REVIEW,"target=NEW.target AND digest=NEW.digest"));

    private static String value(SQLiteDatabase db,String sql,String target){
        try(Cursor c=db.rawQuery(sql,new String[]{target})){return c.moveToFirst()?c.getString(0):"";}
    }
    private static boolean has(SQLiteDatabase db,String sql,String target){return "1".equals(value(db,sql,target));}
    private static String field(Cursor c,int index){return c.isNull(index)?"":c.getString(index);}
    private static boolean positive(Cursor c,int index){
        return c.getType(index)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(index)>0;
    }
    private static boolean digest(String s){return Batch2ContractCoreR926.isSha256(s);}

    static final class Check {
        final String target;
        String task="",taskHash="",result="",drawHash="",input="",freeze="ABSENT",
                canonical="",snapshot="",history="",resolution="";
        long opened,seen,committed;
        int hot,retained;
        SettlementTruthR35 original;
        Check(SQLiteDatabase db,String issue){
            target=issue;
            try(Cursor c=db.rawQuery("SELECT status,draw_hash,draw_issue FROM "+TASK+
                    " WHERE target_issue=?",new String[]{target})){
                if(c.moveToFirst()){
                    task=field(c,0);taskHash=field(c,1);
                    if(!target.equals(field(c,2)))task="ISSUE_CONFLICT";
                }
            }
            hot=has(db,"SELECT 1 FROM draws WHERE issue=?",target)?1:0;
            retained=has(db,"SELECT 1 FROM "+DrawDependencyInputCP12.TABLE+" WHERE issue=?",target)?1:0;
            try{
                original=SettlementTruthR35.read(db,issue);
                opened=original.draw.openTime;seen=original.first;drawHash=original.hash;input=original.input;
                result=hot==1?(retained==1?"BOTH_EXACT":"HOT"):"RETAINED";
                if(!task.isEmpty()&&(!matchesTaskHash(taskHash,original.draw)||"ISSUE_CONFLICT".equals(task)))
                    result="TASK_CONFLICT";
            }catch(MissingSettlementInput missing){
                result=SettlementTruthR35.CONFLICT.equals(missing.getMessage())?"SOURCE_CONFLICT":
                        (hot+retained==0?"MISSING":"UNCONFIRMED");
            }
            inspectFreeze(db);
            if(result.endsWith("CONFLICT")||"CONFLICT".equals(freeze))resolution="ISOLATE";
            else if("SETTLED".equals(freeze))resolution="CHECK_TERMINAL";
            else if("LATE".equals(freeze))resolution="EXCLUDE_LATE";
            else if("ABSENT".equals(freeze))resolution=original==null?"WAIT_BOTH":"WAIT_FROZEN";
            else if(original==null)resolution="WAIT_DRAW";
            else if(task.isEmpty()&&SettlementArchiveRecoveryR35.priorTerminal(db,target))resolution="CHECK_TERMINAL";
            else if(task.isEmpty())resolution="DISPATCH";
            else if(COMPLETED.equals(task))resolution="CHECK_TERMINAL";
            else resolution="ORIGINAL_OWNER";
        }
        private void inspectFreeze(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT record_hash,history_hash,snapshot_hash,commit_at,created_at,deadline_at,"
                    +"base_issue,history_max_issue,pre_draw_frozen,position,n1,n2,n3,game_code,action_space_hash,settled "
                    +"FROM "+OBS+" WHERE target_issue=?",new String[]{target})){
                if(!c.moveToFirst())return;
                canonical=field(c,0);history=field(c,1);snapshot=field(c,2);committed=c.getLong(3);
                freeze="CONFLICT";
                String base=field(c,6);
                if(!TargetIssueResolver.exact(base,target).valid||!base.equals(field(c,7))
                        ||!V51Repository.GAME_CODE.equals(field(c,13))||!digest(canonical)||!digest(history)
                        ||!digest(snapshot)||!digest(field(c,14))||!positive(c,3)||!positive(c,4)||!positive(c,5)
                        ||c.getLong(4)>committed||c.getLong(8)!=1)return;
                for(int i=9;i<=12;i++)if(!positive(c,i)||c.getLong(i)>10)return;
                if(!DecisionGateEngine.b12K3(c.getInt(10),c.getInt(11),c.getInt(12)))return;
                String claim=value(db,"SELECT canonical_hash FROM "+DbHelper.TABLE_R36_ANALYSIS_REQUEST
                        +" WHERE status='CANONICAL_COMMITTED' AND target_issue=?",target);
                if(!claim.isEmpty()&&!claim.equals(canonical))return;
                if(committed>=c.getLong(5)||(opened>0&&(committed>=opened||committed>=seen))){
                    freeze="LATE";return;
                }
                freeze=c.getInt(15)==1?"SETTLED":"FROZEN";
            }
        }
        private String reviewDigest(String direction){
            return V51ChecksumEngine.sha256("R35_REVIEW_1|"+target+'|'+direction+'|'+task+'|'+taskHash+'|'+result
                    +'|'+hot+'|'+retained+'|'+drawHash+'|'+input+'|'+opened+'|'+seen+'|'+freeze+'|'+canonical
                    +'|'+history+'|'+snapshot+'|'+committed+'|'+resolution);
        }
        private void save(SQLiteDatabase db,String direction,long at){
            String id=reviewDigest(direction);
            if(id.equals(value(db,"SELECT digest FROM "+HEAD+" WHERE target=?",target)))return;
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+REVIEW+" WHERE target=? AND digest=?",new String[]{target,id})){
                if(!c.moveToFirst())db.execSQL("INSERT INTO "+REVIEW+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{target,id,at,direction,task,taskHash,result,hot,retained,drawHash,input,opened,seen,
                                freeze,canonical,history,snapshot,committed,resolution});
            }
            db.execSQL("INSERT OR REPLACE INTO "+HEAD+" VALUES(?,?)",new Object[]{target,id});
        }
    }

    // Keep a durable cursor per direction. Stop at a page boundary and wrap
    // only on the next call, even when no source ever arrives for the first key.
    static int page(SQLiteDatabase db,boolean reverse,int limit,long now){
        return page(db,reverse,limit,now,()->true);
    }

    static int page(SQLiteDatabase db,boolean reverse,int limit,long now,BooleanSupplier permit){
        if(!permit.getAsBoolean())return 0;
        DOMAIN.require(db);
        String direction=reverse?"FROZEN":"TASK";
        String after=value(db,"SELECT last_issue FROM "+PAGE+" WHERE direction=?",direction);
        int bound=Math.max(1,Math.min(limit,16)),count=0;
        java.util.List<String> issues=seek(db,reverse,after,bound);
        int visited=0;
        for(String issue:issues){
            if(!permit.getAsBoolean())break;
            Check check=new Check(db,issue);
            // A canonical read may span the opening. Do not dispatch a task,
            // record a review or advance the seek cursor for that unpaid key.
            if(!permit.getAsBoolean())break;
            if(reverse&&"DISPATCH".equals(check.resolution)){
                if(!FrozenFeedbackProofR335.observedLabelTime(check.opened,check.seen,now)){
                    check.resolution="WAIT_CLOCK";
                }else{
                    // The canonical result already exists. Do not re-observe a
                    // partial row as a second HTTP request or historical source.
                    enqueueConfirmedWithinWrite(db,check.original.draw,now,BACKLOG,PRIORITY_BACKLOG,"R35_FROZEN_ORIGINAL");
                    String stored=value(db,"SELECT draw_hash FROM "+TASK+" WHERE status='PENDING' AND target_issue=?",issue);
                    if(!check.drawHash.equals(stored))throw new IllegalStateException("R35_REPAIR_TASK_RECEIPT");
                    check.resolution="DISPATCHED";count++;
                }
            }
            check.save(db,direction,now);
            visited++;
        }
        if(visited==0&&(!issues.isEmpty()||after.isEmpty()||!permit.getAsBoolean()))return 0;
        boolean end=visited==issues.size()&&visited<bound;
        String last=end?"":issues.get(visited-1);
        db.execSQL("INSERT OR IGNORE INTO "+PAGE+" VALUES(?,'',0,0,?)",new Object[]{direction,now});
        db.execSQL("UPDATE "+PAGE+" SET last_issue=?,visited=visited+?,cycles=cycles+?,at=?"
                +" WHERE direction=? AND last_issue=?",new Object[]{last,visited,end?1:0,now,direction,after});
        return count;
    }

    private static java.util.List<String> seek(SQLiteDatabase db,boolean reverse,String after,int bound){
        String query=reverse?"SELECT o.target_issue FROM main."+OBS+" o WHERE o.settled=0 AND o.pre_draw_frozen=1 "
                +"AND o.target_issue>? AND NOT EXISTS(SELECT 1 FROM main."+TASK+" t WHERE t.target_issue=o.target_issue) "
                +"ORDER BY o.target_issue LIMIT ?":
                "SELECT t.target_issue FROM main."+TASK+" t WHERE t.target_issue>? AND t.status IN('PENDING','RETRY_WAIT','RUNNING') "
                +"ORDER BY t.target_issue LIMIT ?";
        java.util.ArrayList<String> issues=new java.util.ArrayList<>();
        try(Cursor c=db.rawQuery(query,new String[]{after,Integer.toString(bound)})){
            while(c.moveToNext())issues.add(c.getString(0));
        }
        return issues;
    }

    // Avoid taking the one writer just to cycle an empty queue or re-store
    // the same missing-freeze review. No clock, observation or task is updated
    // here. A positive work hint is never used as evidence inside page().
    static boolean idle(SQLiteDatabase db,boolean reverse,int limit){
        if(db.inTransaction())return false;
        String direction=reverse?"FROZEN":"TASK";
        String after=value(db,"SELECT last_issue FROM main."+PAGE+" WHERE direction=?",direction);
        if(!"".equals(after))return false; // even an empty tail owes a durable wrap
        java.util.List<String> found=seek(db,reverse,after,2);
        if(!found.isEmpty()){
            // A full page must advance. Never elide a reverse dispatch, a
            // partial source, a conflict or an unreviewed obligation.
            if(reverse||limit<=1||found.size()!=1)return false;
            String issue=found.get(0);
            Check check=new Check(db,issue);
            if(!"WAIT_FROZEN".equals(check.resolution)||check.original==null
                    ||!"PENDING".equals(check.task))return false;
            // Recheck the live task and absence of the freeze in the very
            // statement that reads its immutable, exact review and current head.
            try(Cursor c=db.rawQuery("SELECT 1 FROM main."+HEAD+" h JOIN main."+REVIEW
                    +" r USING(target,digest) JOIN main."+TASK+" t ON t.target_issue=h.target"
                    +" WHERE h.target=? AND h.digest=? AND r.direction='TASK' AND r.resolution='WAIT_FROZEN'"
                    +" AND t.status='PENDING' AND t.draw_issue=h.target AND t.draw_hash=?"
                    +" AND NOT EXISTS(SELECT 1 FROM main."+OBS+" o WHERE o.target_issue=h.target)",
                    new String[]{issue,check.reviewDigest(direction),check.taskHash})){
                if(!c.moveToFirst())return false;
            }
        }
        DOMAIN.checkCatalog(db);
        return true;
    }

    private static boolean available(){
        return !SettlementExecutionGateR819.isActive()&&!RealtimePressureGateR811.hasActiveCriticalWork()
                &&(!AutoFetchService.hasLiveCalendarR35()
                || AutoFetchService.historyDelayR35(TimeSourceR811.wallNowMs())==0);
    }
    static int scan(DbStore store,boolean reverse,int limit){
        if(store==null||!available())return 0;
        if(idle(store.readable(),reverse,limit)||!available())return 0;
        return store.coordinatorR36().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.SETTLEMENT,"R35_SETTLEMENT_OBLIGATIONS"),
                db->page(db,reverse,Math.min(4,limit),System.currentTimeMillis(),SettlementReconcileR35::available));
    }
}
