package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;

/** A scheduling ledger. Only the original owners validate predictions, attach truth and learn. */
public final class PostQueueR24 {
    private PostQueueR24(){}
    public static final String TABLE="r24_post_retry";
    private static final String KEY="source=? AND target=? AND candidate=? AND terminal=?";
    public static final String DDL="CREATE TABLE IF NOT EXISTS r24_post_retry("
        +"source TEXT NOT NULL,target TEXT NOT NULL,candidate TEXT NOT NULL,terminal TEXT NOT NULL,"
        +"state TEXT NOT NULL,owner TEXT NOT NULL DEFAULT '',generation INTEGER NOT NULL DEFAULT 0,"
        +"lease_until INTEGER NOT NULL DEFAULT 0,wake_after INTEGER NOT NULL DEFAULT 0,"
        +"attempts INTEGER NOT NULL DEFAULT 0,reason TEXT NOT NULL DEFAULT '',input_hash TEXT NOT NULL,"
        +"updated_at INTEGER NOT NULL,PRIMARY KEY(source,target,candidate,terminal))";
    public static void install(SQLiteDatabase db){
        db.execSQL(DDL);
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_post_due ON r24_post_retry(state,wake_after,target)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_post_target ON r24_post_retry(target,state)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_post_change ON r24_post_retry(updated_at)");
        // A point lookup on the full primary key cannot be forced through
        // the due-time index on SQLite 3.32. Validate ownership and index
        // shape directly, then let the key probe use the primary key.
        verifyIndex(db,"idx_r24_post_due","state","wake_after","target");
        verifyIndex(db,"idx_r24_post_target","target","state");
        verifyIndex(db,"idx_r24_post_change","updated_at");
        try(Cursor c=db.rawQuery("SELECT owner,generation,attempts,lease_until,input_hash,reason,updated_at "
                +"FROM r24_post_retry WHERE "+KEY+" LIMIT 0",new String[]{"","","",""})){
            c.moveToFirst();
        }
    }
    private static void verifyIndex(SQLiteDatabase db,String name,String... expected){
        boolean found=false;
        try(Cursor c=db.rawQuery("PRAGMA index_list('r24_post_retry')",null)){
            while(c.moveToNext())if(name.equals(c.getString(1))){
                found=c.getInt(2)==0&&(c.getColumnCount()<5||c.getInt(4)==0);
                break;
            }
        }
        if(!found)throw new IllegalStateException("R24_POST_INDEX_OWNER:"+name);
        try(Cursor c=db.rawQuery("PRAGMA index_info('"+name+"')",null)){
            for(int i=0;i<expected.length;i++){
                if(!c.moveToNext()||c.getInt(0)!=i||!expected[i].equals(c.getString(2)))
                    throw new IllegalStateException("R24_POST_INDEX_COLUMNS:"+name);
            }
            if(c.moveToNext())throw new IllegalStateException("R24_POST_INDEX_COLUMNS:"+name);
        }
    }
    public static void register(SQLiteDatabase db,String issue,String terminal,String input,long at){
        if(!db.inTransaction()||terminal==null||!terminal.matches("[a-f0-9]{64}"))
            throw new IllegalStateException("R24_POST_TERMINAL_REQUIRED");
        // Install the two completion obligations in the business transaction. The four
        // freeze sources retain their own exact keys. Never fabricate new predraw rows.
        for(String source:new String[]{"ROLLING","BRIDGE"}){
            db.execSQL("INSERT OR IGNORE INTO r24_post_retry(source,target,candidate,terminal,state,input_hash,updated_at)"
                    +" VALUES(?,?,'',?,'RETRY',?,?)",new Object[]{source,issue,terminal,input,at});
            try(Cursor c=db.rawQuery("SELECT input_hash FROM r24_post_retry WHERE "+KEY,new String[]{source,issue,"",terminal})){
                if(!c.moveToFirst()||!input.equals(c.getString(0)))throw new IllegalStateException("R24_POST_IDENTITY_DRIFT");
            }
        }
    }

    /** The rolling event or the SU1/SU2 settlement is committed together with its ACK. */
    public static void ack(SQLiteDatabase db,String source,String target,String terminal,Job j,String owner){
        if(!db.inTransaction()||!("BRIDGE".equals(source)||"ROLLING".equals(source)))
            throw new IllegalStateException("R24_POST_ACK_OWNER");
        boolean guarded=PostDeliveryR35.active(db);
        long generation=0;
        if(guarded){
            if(j!=null&&(!j.source.equals(source)||!j.target.equals(target)||!j.terminal.equals(terminal)
                    ||!j.candidate.isEmpty()))throw new IllegalStateException("R35_POST_KEY_DRIFT");
            try(Cursor c=db.rawQuery("SELECT state,generation,owner,lease_until FROM "+TABLE+" WHERE "+KEY,
                    new String[]{source,target,"",terminal})){
                if(!c.moveToFirst())throw new IllegalStateException("R35_POST_OBLIGATION_MISSING");
                generation=c.getLong(1);
                if(j==null){
                    if("DONE".equals(c.getString(0)))return;
                    if(!"RETRY".equals(c.getString(0)))throw new IllegalStateException("R35_POST_DIRECT_FENCE");
                }else if(!"RUNNING".equals(c.getString(0))||j.generation+1!=generation||!owner.equals(c.getString(2))
                        ||c.getLong(3)<=System.currentTimeMillis())throw new IllegalStateException("R35_POST_STALE_ACK");
            }
            PostDeliveryR35.seal(db,source,target,terminal,generation);
        }
        long now=System.currentTimeMillis();
        db.execSQL("UPDATE r24_post_retry SET state='DONE',reason='OWNER_COMMIT',owner='',lease_until=0,wake_after=0,updated_at=?"
                +" WHERE "+KEY+(j==null?" AND state='RETRY'":" AND state='RUNNING' AND owner=? AND generation=?"),
                j==null?new Object[]{now,source,target,"",terminal}:new Object[]{now,source,target,"",terminal,owner,j.generation+1});
        if((guarded||j!=null)&&!changed(db))throw new IllegalStateException("R24_POST_ACK_LOST");
        if(guarded)PostDeliveryR35.note(db,source,target,"",terminal,j==null?"DIRECT":"RECEIVER",generation,"OWNER_COMMIT");
        if("BRIDGE".equals(source))com.ethk3.novaonepro.TransferBranchR24.posted(db,target,terminal);
    }
    private static boolean changed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT changes()",null)){return c.moveToFirst()&&c.getLong(0)==1;}
    }
    static long delay(int attempts){
        return Math.min(300000L,1000L<<Math.min(9,Math.max(0,attempts-1)));
    }
    // Each projection reads its own business rows. A due check needs at most one
    // key per source. The last persistent claim, not a process counter, rotates it.
    static final String R952="SELECT target_issue target,candidate_id candidate FROM r952_candidate_predraw WHERE settled=0 AND proof_error=''";
    static final String R958="SELECT target_issue target,candidate_id candidate FROM r958_frozen_predraw WHERE settled=0 AND proof_error=''";
    static final String BOUND="SELECT target_issue target,cohort_hash||':'||candidate_id candidate FROM "+BoundAtomLifecycleR80.SOURCE+" WHERE settled=0 AND proof_error=''";
    static final String PROBE="SELECT target_issue target,forecast_hash candidate FROM r80_probe_forecast f WHERE NOT EXISTS"
            +"(SELECT 1 FROM r80_probe_label l WHERE l.forecast_hash=f.forecast_hash)";
    private static final String LABELED="SELECT p.target_issue target,p.candidate_id candidate FROM r952_candidate_predraw p"
            +" WHERE p.settled=1 AND p.proof_error='' AND length(p.label_hash)=64";
    static final String MATRIX=LABELED+" AND NOT EXISTS(SELECT 1 FROM r952_matrix_feedback m WHERE m.target_issue=p.target_issue)";
    // A retired or pruned delivery must not be re-trained. Require a fresh, unresolved
    // stream input, an original computation receipt and no numerical successor.
    static final String OUTBOX=LABELED+" AND p.evidence_role='TRAIN_STREAM_V2'"
            +" AND NOT EXISTS(SELECT 1 FROM r952_research_outbox o WHERE o.target_issue=p.target_issue AND o.candidate_id=p.candidate_id)"
            +" AND NOT EXISTS(SELECT 1 FROM r952_learning_cursor h WHERE h.consumer_id=('R952:'||p.candidate_id) AND h.trained_until_issue>=p.target_issue)"
            +" AND NOT EXISTS(SELECT 1 FROM r952_artifact a WHERE a.candidate_id=p.candidate_id AND a.target_issue=p.target_issue)"
            +" AND EXISTS(SELECT 1 FROM r974_computation_receipt c WHERE c.candidate_id=p.candidate_id AND c.target_issue=p.target_issue)";
    static final String OBLIGATION="SELECT q.target,q.candidate FROM r24_post_retry q JOIN v57_settlement_task_r36 u"
            +" ON u.target_issue=q.target AND u.settlement_hash=q.terminal WHERE q.state IN ('RUNNING','RETRY') AND q.source=";
    private static final String[] NAMES={"R952","R958","BOUND","PROBE","MATRIX","OUTBOX","ROLLING","BRIDGE"};
    private static final String[] SELECT={R952,R958,BOUND,PROBE,MATRIX,OUTBOX,OBLIGATION+"'ROLLING'",OBLIGATION+"'BRIDGE'"};
    static final String FROM=") p JOIN v57_settlement_task_r36 t ON t.target_issue=p.target LEFT JOIN r24_post_retry r ON r.source=";
    static final String FILTER=" AND r.target=p.target AND r.candidate=p.candidate AND r.terminal=t.settlement_hash"
            +" WHERE t.status='COMPLETED' AND t.completed_at>0 AND length(t.settlement_hash)=64"
            +" AND (r.source IS NULL OR (r.state='RETRY' AND r.wake_after<=?) OR (r.state='RUNNING' AND r.lease_until<=?))";
    static String query(int lane,boolean oldest){
        String name="'"+NAMES[lane]+"'";
        return "SELECT "+name+",p.target,p.candidate,t.settlement_hash,t.completed_at,t.draw_hash,"
                +"COALESCE(r.generation,0),COALESCE(r.attempts,0) FROM ("+SELECT[lane]+FROM+name+FILTER
                +" ORDER BY p.target "+(oldest?"ASC":"DESC")+",COALESCE(r.attempts,0),p.candidate LIMIT 1";
    }
    private static int index(String source){
        for(int i=0;i<NAMES.length;i++)if(NAMES[i].equals(source))return i;
        return -1;
    }
    public static final class Job {
        final String source,target,candidate,terminal,input;
        final long completed,generation;
        final int attempts;
        final PostDeliveryR35.Turn rotation;
        Job(Cursor c){this(c,null);}
        Job(Cursor c,PostDeliveryR35.Turn rotation){
            this.rotation=rotation;
            source=c.getString(0);target=c.getString(1);candidate=c.getString(2);terminal=c.getString(3);
            completed=c.getLong(4);input=c.getString(5);generation=c.getLong(6);attempts=c.getInt(7);
        }
        String[] key(){return new String[]{source,target,candidate,terminal};}
    }
    // The two terminal branches already have a durable natural key. Read
    // their queue once, without self-joining it to reconstruct that same key.
    static String directQuery(int lane,boolean oldest){
        if(lane<6||lane>7)throw new IllegalArgumentException("R35_POST_LANE");
        return "SELECT r.source,r.target,r.candidate,r.terminal,t.completed_at,r.input_hash,r.generation,r.attempts"
                +" FROM r24_post_retry r JOIN v57_settlement_task_r36 t ON t.target_issue=r.target AND t.settlement_hash=r.terminal"
                +" AND t.draw_hash=r.input_hash WHERE r.source='"+NAMES[lane]+"' AND r.candidate='' AND t.status='COMPLETED'"
                +" AND t.completed_at>0 AND length(t.settlement_hash)=64 AND ((r.state='RETRY' AND r.wake_after<=?)"
                +" OR (r.state='RUNNING' AND r.lease_until<=?)) ORDER BY r.target "+(oldest?"ASC":"DESC")+" LIMIT 1";
    }
    static Job due(SQLiteDatabase db,long now) {
        PostDeliveryR35.Turn rotation=PostDeliveryR35.read(db);
        int first=rotation==null?0:rotation.lane;
        String at=Long.toString(now);
        for(int i=0;i<NAMES.length;i++){
            int lane=(first+i)%NAMES.length;
            boolean oldest=rotation==null||rotation.oldest(lane);
            try(Cursor c=db.rawQuery(lane>=6?directQuery(lane,oldest):query(lane,oldest),new String[]{at,at})){
                if(c.moveToFirst())return new Job(c,rotation);
            }
        }
        return null;
    }
    public static long nextWake(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT MIN(CASE WHEN state='RUNNING' THEN lease_until ELSE wake_after END) FROM r24_post_retry"
                +" WHERE state IN('RUNNING','RETRY')",null)){return c.moveToFirst()&&!c.isNull(0)?Math.max(1,c.getLong(0)):0;}
    }
    public static boolean ready(SQLiteDatabase db){
        long now=System.currentTimeMillis(),wake=nextWake(db);
        return (wake>0&&wake<=now)||due(db,now)!=null;
    }
    static boolean remaining(SQLiteDatabase db,Job j){
        int lane=index(j.source);
        if(lane<0)throw new IllegalStateException("R24_POST_UNKNOWN_SOURCE");
        try(Cursor c=db.rawQuery("SELECT 1 FROM ("+SELECT[lane]+") p WHERE target=? AND candidate=? LIMIT 1",
                new String[]{j.target,j.candidate})){return c.moveToFirst();}
    }
    private static boolean current(SQLiteDatabase db,Job j){
        try(Cursor c=db.rawQuery("SELECT 1 FROM v57_settlement_task_r36 WHERE status='COMPLETED' AND target_issue=? "
                +"AND settlement_hash=? AND draw_hash=? AND completed_at=?",new String[]{j.target,j.terminal,j.input,Long.toString(j.completed)})){
            return c.moveToFirst();
        }
    }
    static boolean claim(SQLiteDatabase db,Job j,String owner){
        if(!db.inTransaction()||owner==null||owner.isEmpty())throw new IllegalStateException("R24_CLAIM_REQUIRES_OWNER_TX");
        long now=System.currentTimeMillis();
        if(!current(db,j)||!remaining(db,j))return false;
        if(j.rotation!=null&&j.rotation.turn!=PostDeliveryR35.read(db).turn)return false;
        db.execSQL("INSERT OR IGNORE INTO r24_post_retry(source,target,candidate,terminal,state,input_hash,updated_at)"
                +" VALUES(?,?,?,?,'RETRY',?,?)",new Object[]{j.source,j.target,j.candidate,j.terminal,j.input,now});
        db.execSQL("UPDATE r24_post_retry SET state='RUNNING',owner=?,lease_until=?,updated_at=?,generation=generation+1,"
                +"attempts=attempts+1 WHERE "+KEY+" AND generation=? AND input_hash=? AND "
                +"((state='RETRY' AND wake_after<=?) OR (state='RUNNING' AND lease_until<=?))",
                new Object[]{owner,now+30000,now,j.source,j.target,j.candidate,j.terminal,j.generation,j.input,now,now});
        if(!changed(db))return false;
        if(j.rotation!=null){
            PostDeliveryR35.advance(db,j.rotation,index(j.source));
            PostDeliveryR35.note(db,j.source,j.target,j.candidate,j.terminal,"CLAIM",j.generation+1,
                    j.rotation.oldest(index(j.source))?"OLDEST":"NEWEST");
        }
        return true;
    }
    public static void requireOwner(SQLiteDatabase db,Job j,String owner,Models.Draw d){
        if(!db.inTransaction()||!current(db,j)||!j.target.equals(d.issue)||!DrawHashR36.matchesPersisted(j.input,1,d)
                ||d.dirty!=0||d.openTime<=0||d.openTime>j.completed)throw new IllegalStateException("R24_POST_AUTHORITY");
        long now=System.currentTimeMillis();
        try(Cursor c=db.rawQuery("SELECT lease_until FROM r24_post_retry WHERE "+KEY
                +" AND state='RUNNING' AND owner=? AND generation=? AND input_hash=?",
                new String[]{j.source,j.target,j.candidate,j.terminal,owner,Long.toString(j.generation+1),j.input})){
            if(!c.moveToFirst()||c.getLong(0)<=now||c.getLong(0)>now+30000L)
                throw new IllegalStateException("R24_POST_OWNER_FENCE");
        }
        try(Cursor c=db.rawQuery("SELECT open_time,first_seen_at,draw_hash_v2,dirty FROM "+DrawDependencyInputCP12.SOURCE
                +" WHERE issue=?",new String[]{d.issue})){
            if(!c.moveToFirst()||c.getLong(0)!=d.openTime||c.getLong(1)<=0||c.getLong(1)>j.completed
                    ||!DrawHashR36.sha256V2(d).equals(c.getString(2))||c.getInt(3)!=0)
                throw new IllegalStateException("R24_POST_SOURCE_PROOF");
        }
    }
    private static String stateAfter(SQLiteDatabase db,Job j){
        if(!current(db,j))return "CONFLICT";
        if(remaining(db,j))return "RETRY";
        String sql;
        switch(j.source){
            case "PROBE":sql="SELECT CASE WHEN status='REJECTED' THEN 'REJECTED' ELSE 'DONE' END FROM r80_probe_label"
                    +" WHERE target_issue=? AND forecast_hash=? AND settlement_hash=?";break;
            case "MATRIX":sql="SELECT 'DONE' FROM r952_matrix_feedback WHERE target_issue=? AND ?<>'' AND settlement_hash=?";break;
            case "OUTBOX":sql="SELECT 'DONE' FROM r952_research_outbox WHERE target_issue=? AND candidate_id=? AND settlement_hash=?";break;
            case "R952":case "R958":case "BOUND":
                String table="R952".equals(j.source)?"r952_candidate_predraw":"R958".equals(j.source)?"r958_frozen_predraw":BoundAtomLifecycleR80.SOURCE;
                String id="BOUND".equals(j.source)?"cohort_hash||':'||candidate_id":"candidate_id";
                sql="SELECT CASE WHEN proof_error<>'' THEN 'REJECTED' ELSE 'DONE' END FROM "+table
                        +" WHERE target_issue=? AND "+id+"=? AND ((settled=1 AND length(label_hash)=64 AND settlement_hash=?) OR proof_error<>'')";break;
            default:return "CONFLICT"; // Completion sources ACK inside the owning transaction.
        }
        try(Cursor c=db.rawQuery(sql,new String[]{j.target,j.candidate,j.terminal})){
            return c.moveToFirst()?c.getString(0):"CONFLICT";
        }
    }
    /** A process can die between original business commit and queue close. A missing
     * obligation alone is never evidence of completion. Reopen the exact receipt. */
    static boolean reconcile(SQLiteDatabase db,long now){
        Job j;
        try(Cursor c=db.rawQuery("SELECT r.source,r.target,r.candidate,r.terminal,t.completed_at,r.input_hash,r.generation,r.attempts"
                +" FROM r24_post_retry r LEFT JOIN v57_settlement_task_r36 t ON r.target=t.target_issue"
                +" WHERE (r.state='RUNNING' AND r.lease_until<=?) OR (r.state='RETRY' AND r.wake_after<=?)"
                +" ORDER BY r.updated_at LIMIT 1",new String[]{Long.toString(now),Long.toString(now)})){
            if(!c.moveToFirst())return false;
            j=new Job(c);
        }
        String state=stateAfter(db,j);
        if("RETRY".equals(state))return false;
        db.execSQL("UPDATE r24_post_retry SET state=?,reason='INDEPENDENT_REOPEN',owner='',lease_until=0,wake_after=0,updated_at=?"
                +" WHERE "+KEY+" AND generation=? AND state IN('RUNNING','RETRY')",
                new Object[]{state,now,j.source,j.target,j.candidate,j.terminal,j.generation});
        boolean moved=changed(db);
        if(moved)PostDeliveryR35.note(db,j.source,j.target,j.candidate,j.terminal,state,j.generation,"INDEPENDENT_REOPEN");
        return moved;
    }
    /** Keep outstanding/conflicting keys. Retire only confirmed ACKs beyond the hot
     * window, with a bounded deletion and a durable count/watermark. */
    public static int trim(SQLiteDatabase db,String before){
        if(!db.inTransaction()||!TargetIssueResolver.isValid(before))return 0;
        // At the hot-window boundary almost every row is DONE. Suppress the
        // state-first plan (full history scan and sort). The target range
        // can instead stop at the first live issue. Both states are TEXT.
        db.execSQL("DELETE FROM r24_post_retry WHERE rowid IN(SELECT rowid FROM r24_post_retry WHERE +state IN('DONE','REJECTED')"
                +" AND target<? AND NOT EXISTS(SELECT 1 FROM draws d WHERE d.issue=r24_post_retry.target) ORDER BY target LIMIT 32)",new Object[]{before});
        int count;
        try(Cursor c=db.rawQuery("SELECT changes()",null)){c.moveToFirst();count=c.getInt(0);}
        if(count>0)db.execSQL("INSERT OR REPLACE INTO app_state(state_key,state_value,updated_at)"
                +" VALUES('r24_last_post_prune',?,?)",new Object[]{before+"|"+count,System.currentTimeMillis()});
        return count;
    }
    enum Result { IDLE, RESCHEDULED, CLAIM_LOST, ROLLED_BACK, DELIVERED, REJECTED, BUDGET, REVIEW }
    static boolean drain(DbStore store,long end){return drainOneR35(store,end)==Result.DELIVERED;}
    static boolean runway(long now,long end){return end-now>=25_000_000L;}
    private static void retain(DatabaseCoordinator co,Job j,String reason){
        ResearchWorkBudgetR927.finishLeaseReceiptR66(()->co.runAtomicWrite("R952_POST_R24_DEFER",db->{
            var wheel=PostDeliveryR35.read(db);
            if(wheel!=null&&!wheel.paying)PostDeliveryR35.reserve(db,true,reason);
            if(j!=null)PostDeliveryR35.note(db,j.source,j.target,j.candidate,j.terminal,"OFFER",j.generation,reason);
            return true;
        },false));
    }
    static Result drainOneR35(DbStore store,long end){
        if(SettlementExecutionGateR819.isActive()||RealtimePressureGateR811.hasActiveCriticalWork())return Result.BUDGET;
        DatabaseCoordinator co=store.coordinatorForResearchR952();
        Job j=due(store.readable(),System.currentTimeMillis());
        if(!runway(System.nanoTime(),end)){
            retain(co,j,"LOOKUP_BUDGET");
            return Result.BUDGET;
        }
        if(j==null){
            long wake=nextWake(store.readable());
            if(wake<=0||wake>System.currentTimeMillis())return Result.IDLE;
            return Boolean.TRUE.equals(co.runAtomicWrite("R952_POST_R24_RECONCILE",db->reconcile(db,System.currentTimeMillis()),false))
                    ?Result.REVIEW:Result.IDLE;
        }
        String owner=java.util.UUID.randomUUID().toString();
        try{
            if(!co.runAtomicWriteOrThrowF01("R952_POST_R24_CLAIM",db->claim(db,j,owner)))return Result.CLAIM_LOST;
        }catch(DatabaseCoordinator.WriteRejectedR31 rejection){
            if(rejection.commitOutcome!=DatabaseCoordinator.CommitOutcome.ROLLED_BACK)throw rejection;
            retain(co,j,rejection.category+"|"+rejection.phase);
            return Result.ROLLED_BACK;
        }
        String reason="NO_PROGRESS";
        try {
            Models.Draw d=DrawDependencyInputCP12.verifiedDrawR24(store.readable(),j.target);
            if(d==null||d.dirty!=0||!d.isValid()||d.openTime<=0)reason="WAIT_SOURCE";
            else if(!current(store.readable(),j)||!DrawHashR36.matchesPersisted(j.input,1,d)||d.openTime>j.completed)reason="CONFLICT";
            else if("MATRIX".equals(j.source)||"OUTBOX".equals(j.source)){
                boolean repaired=Boolean.TRUE.equals(co.runAtomicWrite("R952_POST_R24_FEEDBACK",db->{
                    requireOwner(db,j,owner,d);
                    return remaining(db,j)&&repairDerived(db,j,d);
                },false));
                if(!repaired)reason="MISSING_OR_INVALID_ORIGINAL";
            }else if(remaining(store.readable(),j)){
                if("BRIDGE".equals(j.source))
                    reason=com.ethk3.novaonepro.strategyv2.StrategyRuntimeSU1.completedR24(store,d,j.terminal,j.completed,j,owner);
                else{
                    if("ROLLING".equals(j.source))SettlementCoordinatorR815.derivedR35(store,d,j.terminal,j.completed);
                    ResearchDirectorR952.recoverR24(store,d,j.terminal,j.completed,j,owner);
                }
            }
        }catch(ResearchWorkBudgetR927.Yield pause){
            ResearchWorkBudgetR927.finishLeaseReceiptR66(()->co.runAtomicWrite("R952_POST_R24_CLOSE",
                    db->release(db,j,owner,"SLICE_YIELD",System.currentTimeMillis()),Result.ROLLED_BACK));
            throw pause;
        }catch(DatabaseCoordinator.WriteRejectedR31 failure){
            if(failure.commitOutcome!=DatabaseCoordinator.CommitOutcome.ROLLED_BACK)throw failure;
            reason=failure.category+"|"+failure.phase;
        }catch(RuntimeException failure){
            Throwable root=failure.getCause()==null?failure:failure.getCause();
            String detail=root.getMessage();
            reason=detail!=null&&detail.matches("[A-Z0-9_]{1,100}")?detail:root.getClass().getSimpleName();
        }
        if("BRIDGE".equals(j.source)||"ROLLING".equals(j.source)){
            // This SELECT is independent of the receiver write. On a crash the
            // original owner receipt and ACK remain committed or both roll back.
            SQLiteDatabase read=store.readable();
            if(PostDeliveryR35.active(read)&&PostDeliveryR35.delivered(read,j.source,j.target,j.terminal))
                return Result.DELIVERED;
        }
        final String cause=reason;
        return co.runAtomicWrite("R952_POST_R24_CLOSE",db->release(db,j,owner,cause,System.currentTimeMillis()),Result.ROLLED_BACK);
    }
    static Result release(SQLiteDatabase db,Job j,String owner,String cause,long now){
        if(!db.inTransaction())throw new IllegalStateException("R35_POST_CLOSE_TX");
        if("BRIDGE".equals(j.source)||"ROLLING".equals(j.source)){
            try(Cursor c=db.rawQuery("SELECT state,generation FROM r24_post_retry WHERE "+KEY,j.key())){
                if(c.moveToFirst()&&"DONE".equals(c.getString(0))&&c.getLong(1)==j.generation+1){
                    if(PostDeliveryR35.active(db)&&!PostDeliveryR35.delivered(db,j.source,j.target,j.terminal))
                        throw new IllegalStateException("R35_POST_MISSING_PROOF");
                    return Result.DELIVERED;
                }
            }
        }
        String state="CONFLICT".equals(cause)?"CONFLICT":stateAfter(db,j);
        String code="DONE".equals(state)?"READ_BACK":"REJECTED".equals(state)?"ORIGINAL_PROOF_REJECTED":cause;
        db.execSQL("UPDATE r24_post_retry SET state=?,reason=?,owner='',lease_until=0,wake_after=?,updated_at=? "
                +"WHERE "+KEY+" AND owner=? AND generation=? AND state='RUNNING'",
                new Object[]{state,code,"RETRY".equals(state)?now+("EVIDENCE_PAGE".equals(cause)?100:delay(j.attempts+1)):0,now,
                        j.source,j.target,j.candidate,j.terminal,owner,j.generation+1});
        if(!changed(db))return Result.CLAIM_LOST;
        PostDeliveryR35.note(db,j.source,j.target,j.candidate,j.terminal,state,j.generation+1,code);
        return "DONE".equals(state)?Result.DELIVERED:"RETRY".equals(state)?Result.RESCHEDULED:Result.REJECTED;
    }
    static final class InvalidFreeze extends IllegalStateException {
        InvalidFreeze(String reason){super(reason);}
    }
    static void checkFrozen(SQLiteDatabase db,String target,String id,long open,long completed){
        try(Cursor c=db.rawQuery("SELECT p.captured_at,p.snapshot_hash,p.frozen_features,p.input_hash,p.structure_hash,p.model_hash,"
                +"p.prediction_mask,p.evidence_role,m.created_at,m.feature_hash,m.snapshot_hash,c.world_output_hash,c.receipt_hash,"
                +"d.first_seen_at,c.created_at FROM r952_candidate_predraw p JOIN r952_matrix_snapshot m"
                +" ON m.target_issue=p.target_issue AND m.payload_hash=p.snapshot_hash AND m.state='PREDRAW_FROZEN'"
                +" JOIN "+DrawDependencyInputCP12.SOURCE+" d ON d.issue=p.target_issue AND d.dirty=0"
                +" LEFT JOIN r974_computation_receipt c ON c.target_issue=p.target_issue AND c.candidate_id=p.candidate_id"
                +" AND c.predraw_input_hash=p.input_hash AND c.model_hash=p.model_hash AND c.ast_hash=p.structure_hash"
                +" AND c.features=p.frozen_features AND c.prediction_mask=p.prediction_mask"
                +" WHERE p.target_issue=? AND p.candidate_id=?",new String[]{target,id})){
            if(!c.moveToFirst()||c.getLong(0)<=0||c.getLong(8)<=0||c.getLong(8)>c.getLong(0)
                    ||c.getLong(0)>=open||c.getLong(0)>=c.getLong(13)||c.getLong(13)>completed
                    ||!MatrixChainR24.snapshot(target,c.getString(9),c.getString(1)).equals(c.getString(10))
                    ||!V51ChecksumEngine.sha256("R958_INPUT|"+c.getString(2)+'|'+c.getString(1)).equals(c.getString(3)))
                throw new InvalidFreeze("R24_POST_PREDRAW_PROOF");
            if(ResearchEvaluationRunR967.ROLE.equals(c.getString(7))){
                String proof=V51ChecksumEngine.sha256("R974_COMPUTATION|"+target+'|'+id+'|'+c.getString(4)+'|'+c.getString(5)
                        +'|'+c.getString(3)+'|'+c.getString(11)+'|'+c.getInt(6));
                if(!proof.equals(c.getString(12))||c.getLong(14)<c.getLong(0)||c.getLong(14)>=open||c.getLong(14)>=c.getLong(13))
                    throw new InvalidFreeze("R24_POST_COMPUTATION_PROOF");
                ResearchEvaluationRunR967.verifyRecordedInput(db,id,target,c.getString(3),c.getString(5));
            }
        }
    }
    private static boolean repairDerived(SQLiteDatabase db,Job j,Models.Draw draw) {
        if(!current(db,j))return false;
        checkFrozen(db,j.target,j.candidate,draw.openTime,j.completed);
        try(Cursor c=db.rawQuery("SELECT p.position,p.prediction_mask,p.captured_at,p.label_hash,p.snapshot_hash,"
                +"p.actual_number,p.hit,p.input_hash,p.model_hash,p.evidence_role FROM r952_candidate_predraw p JOIN r952_matrix_snapshot m ON m.target_issue=p.target_issue "
                +"AND p.snapshot_hash=m.payload_hash WHERE p.target_issue=? AND p.candidate_id=? AND p.settlement_hash=?"
                +" AND p.settled=1 AND p.proof_error=''",new String[]{j.target,j.candidate,j.terminal})){
            if(!c.moveToFirst())return false;
            int position=c.getInt(0),mask=c.getInt(1),actual=draw.getNumberAtPosition(position);
            String label=V51ChecksumEngine.sha256("R958_LABEL|"+j.target+'|'+j.candidate+'|'+mask+'|'+position+'|'+actual+'|'+j.terminal+'|'+c.getString(4));
            if(c.getLong(2)<=0||c.getLong(2)>=draw.openTime||!label.equals(c.getString(3))
                    ||actual!=c.getInt(5)||AppConfig.countK3MaskNumbers(mask)!=3||c.getInt(6)!=((mask>>(actual-1))&1))return false;
            if("OUTBOX".equals(j.source)){
                if(!ResearchEvaluationRunR967.ROLE.equals(c.getString(9)))return false;
                ResearchEvaluationRunR967.verifyInput(db,j.candidate,j.target,c.getString(7),c.getString(8));
                ResearchOutboxR952.enqueue(db,j.target,j.candidate,j.terminal,label,c.getString(7));
                return true;
            }
        }
        FeedbackMatrixRegistryR952.postDraw(db,j.target,j.terminal);
        return true;
    }
}
