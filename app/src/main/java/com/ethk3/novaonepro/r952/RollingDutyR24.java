package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.RollingLearnerR343.*;

/** One development obligation per original candidate, protocol and settled period.
 * A version or a new lease cannot change this key. No retroactive predraw writes. */
public final class RollingDutyR24 {
    private RollingDutyR24(){}
    static final String TABLE="r24_rolling_duty",INDEX="r24_rolling_index";
    static final String PENDING="state IN('QUEUED','WAIT','ACTIVE')";
    static final String ACTIVE="state IN('FEATURES','TRAINING')";
    static final int PAGE=128;
    public static void install(SQLiteDatabase db){
        RollingScanR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(candidate TEXT NOT NULL,protocol TEXT NOT NULL,target TEXT NOT NULL,"
            +"dev_receipt TEXT NOT NULL,receipt TEXT NOT NULL,source_at INTEGER NOT NULL,queued_at INTEGER NOT NULL,"
            +"state TEXT NOT NULL CHECK(state IN('QUEUED','WAIT','ACTIVE','COMPLETE','FAILED','DEPENDENCY_GAP')),"
            +"reason TEXT NOT NULL DEFAULT '',attempts INTEGER NOT NULL DEFAULT 0,retry_at INTEGER,version TEXT UNIQUE,"
            +"started_at INTEGER,closed_at INTEGER,output_hash TEXT,PRIMARY KEY(candidate,protocol,target))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_rolling_pending ON "+TABLE+"(candidate,protocol,target) WHERE "+PENDING);
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_rolling_retained ON "+TABLE+"(target) WHERE "+PENDING);
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_duty_no_replace BEFORE INSERT ON "+TABLE+
            " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE (candidate=NEW.candidate AND protocol=NEW.protocol AND target=NEW.target)"
            +" OR version=NEW.version) BEGIN SELECT RAISE(ABORT,'R24_DUTY_ALREADY_EXISTS'); END");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+INDEX+"(candidate TEXT PRIMARY KEY,protocol TEXT NOT NULL,dev_receipt TEXT NOT NULL,"
            +"first_eligible_after TEXT NOT NULL,scanned_through TEXT NOT NULL,last_scan_at INTEGER NOT NULL,"
            +"last_offer_at INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_duty_no_delete BEFORE DELETE ON "+TABLE+
            " BEGIN SELECT RAISE(ABORT,'R24_DUTY_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_duty_no_change BEFORE UPDATE OF candidate,protocol,target,"
            +"dev_receipt,receipt,source_at,queued_at ON "+TABLE+" BEGIN SELECT RAISE(ABORT,'R24_DUTY_BINDINGS'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_duty_terminal BEFORE UPDATE ON "+TABLE+
            " WHEN OLD.state IN('COMPLETE','FAILED','DEPENDENCY_GAP') BEGIN SELECT RAISE(ABORT,'R24_DUTY_CLOSED'); END");
    }
    static final class Job {
        long turnR24;
        final String candidate,protocol,dev,target,event,through;
        final long filledAt;
        final String reason;
        Job(String[] candidate,String target,String event,long filledAt,String reason){
            this.candidate=candidate[0];through=candidate[4];this.protocol=candidate[5];dev=candidate[6];
            this.target=target;this.event=event;this.filledAt=filledAt;this.reason=reason;
        }
    }
    static boolean sameSource(SQLiteDatabase db,String[] id){
        try(Cursor c=db.rawQuery("SELECT p.protocol_hash,d.receipt_hash,coalesce(h.version_id,''),"
                +"coalesce(nullif(h.through_issue,''),p.validation_last) FROM research_training_protocol_v2 p"
                +" JOIN research_development_receipt_v2 d ON d.protocol_hash=p.protocol_hash"
                +" LEFT JOIN "+HEAD+" h ON p.candidate_id=h.candidate_id WHERE p.candidate_id=?",new String[]{id[0]})){
            return c.moveToFirst()&&id[5].equals(c.getString(0))&&id[6].equals(c.getString(1))
                &&id[3].equals(c.getString(2))&&id[4].equals(c.getString(3));
        }
    }
    /** Work selection remains on the original training owner. Inserting a page
     * and moving its durable scan cursor are one short transaction. */
    static Job offer(SQLiteDatabase db,String[] id,long now){
        require(db.inTransaction(),"DUTY_TX");
        if(!sameSource(db,id))return null;
        db.execSQL("INSERT OR IGNORE INTO "+INDEX+"(candidate,protocol,dev_receipt,first_eligible_after,scanned_through,last_scan_at)"
                +" VALUES(?,?,?,?,?,?)",new Object[]{id[0],id[5],id[6],id[4],id[4],now});
        String from;
        try(Cursor c=db.rawQuery("SELECT protocol,dev_receipt,scanned_through FROM "+INDEX+" WHERE candidate=?",new String[]{id[0]})){
            require(c.moveToFirst()&&id[5].equals(c.getString(0))&&id[6].equals(c.getString(1)),"DUTY_SOURCE_CONFLICT");
            from=c.getString(2);
        }
        // Include a source delivered out of order behind a prior page, while it
        // remains outstanding. A completed legacy head is never retroactively fitted.
        String overdue="SELECT e.target_issue FROM "+EVENT+" e WHERE e.target_issue>? AND e.target_issue<=?"
            +" AND NOT EXISTS(SELECT 1 FROM "+TABLE+" d WHERE d.candidate=? AND d.protocol=? AND d.target=e.target_issue)"
            +" ORDER BY e.target_issue LIMIT 1";
        String late=null;
        if(id[4].compareTo(from)<0)try(Cursor c=db.rawQuery(overdue,new String[]{id[4],from,id[0],id[5]})){
            if(c.moveToFirst())late=c.getString(0);
        }
        String key=late==null?">?":"=?";
        // Insert at most one page with one SQLite statement. Do not run 128
        // separate writer calls while settlement is queued.
        db.execSQL("INSERT INTO "+TABLE+"(candidate,protocol,target,dev_receipt,receipt,source_at,queued_at,state)"
                +" SELECT ?,?,target_issue,?,receipt_hash,completed_at,?,'QUEUED' FROM "+EVENT+
                " WHERE target_issue"+key+" ORDER BY target_issue LIMIT "+PAGE,
                new Object[]{id[0],id[5],id[6],now,late==null?from:late});
        String high=from;
        if(late==null)try(Cursor c=db.rawQuery("SELECT target FROM "+TABLE+" WHERE candidate=? AND protocol=?"
                +" ORDER BY target DESC LIMIT 1",new String[]{id[0],id[5]})){
            if(c.moveToFirst()&&from.compareTo(c.getString(0))<0)high=c.getString(0);
        }
        db.execSQL("UPDATE "+INDEX+" SET scanned_through=?,last_scan_at=?,last_offer_at=? WHERE candidate=?",
                new Object[]{high,now,now,id[0]});
        Job due=oldest(db,id,now);
        if(due!=null&&!due.reason.isEmpty())defer(db,due,due.reason,now);
        return due;
    }
    static Job oldest(SQLiteDatabase db,String[] id,long now){
        try(Cursor c=db.rawQuery("SELECT target,receipt,queued_at,state,retry_at FROM "+TABLE+
                " WHERE candidate=? AND protocol=? AND target>? AND "+PENDING+" ORDER BY target LIMIT 1",
                new String[]{id[0],id[5],id[4]})){
            if(!c.moveToFirst()||"ACTIVE".equals(c.getString(3))||c.getLong(4)>now)return null;
            String target=c.getString(0),event=c.getString(1);
            String reason=sourceWait(db,id,target,event);
            return new Job(id,target,event,c.getLong(2),reason);
        }
    }
    static String sourceWait(SQLiteDatabase db,String[] id,String target,String event){
        long start=TargetIssueResolver.sequenceOrdinalSU1(id[4]),end=TargetIssueResolver.sequenceOrdinalSU1(target);
        if(end<=start)return "STALE_CUTOFF";
        // Do not erase an absent source just because a later period arrived.
        // Only exact no-predraw terminals and already receipted terminal gaps close holes.
        if(end-start>1){
            try(Cursor c=db.rawQuery("SELECT count(*) FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t"
                    +" WHERE t.target_issue>? AND t.target_issue<? AND ("
                    +"(t.status='NO_PREDRAW_CANONICAL_TERMINAL' AND length(t.settlement_hash)=64 AND t.completed_at>0)"
                    +" OR EXISTS(SELECT 1 FROM "+TABLE+" o WHERE o.candidate=? AND o.protocol=? AND o.target=t.target_issue"
                    +" AND o.state IN('FAILED','DEPENDENCY_GAP') AND o.closed_at>0 AND length(o.output_hash)=64))",
                    new String[]{id[4],target,id[0],id[5]})){
                if(!c.moveToFirst()||c.getLong(0)!=end-start-1)return "WAIT_EARLIER_AUTHORITY";
            }
        }
        return authenticated(db,target,event);
    }
    private static String authenticated(SQLiteDatabase db,String target,String event){
        try(Cursor c=db.rawQuery("SELECT e.receipt_hash,e.draw_hash,e.settlement_hash,e.completed_at"
                +" FROM "+EVENT+" e JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=e.target_issue"
                +" AND t.status='COMPLETED' AND t.completed_at=e.completed_at AND t.settlement_hash=e.settlement_hash"
                +" AND t.draw_issue=e.target_issue AND t.draw_hash=e.draw_hash WHERE e.target_issue=?",new String[]{target})){
            if(!c.moveToFirst())return "WAIT_EXACT_SETTLEMENT";
            String proof=V51ChecksumEngine.sha256("R343_SETTLED_LEARNING_SOURCE|"+target+'|'+c.getString(1)+'|'
                    +c.getString(2)+'|'+c.getLong(3));
            if(!event.equals(c.getString(0))||!proof.equals(event))return "SETTLEMENT_RECEIPT_CONFLICT";
        }
        return "";
    }
    static void defer(SQLiteDatabase db,Job job,String why,long now){
        db.execSQL("UPDATE "+TABLE+" SET state='WAIT',reason=?,attempts=attempts+1,retry_at=? "
            +"WHERE candidate=? AND protocol=? AND target=? AND receipt=? AND state IN('WAIT','QUEUED')",
            new Object[]{why,now+1000,job.candidate,job.protocol,job.target,job.event});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){
            if(!c.moveToFirst()||c.getInt(0)!=1)return;
        }
        db.execSQL("INSERT OR IGNORE INTO "+HEAD+"(candidate_id,updated_at) VALUES(?,?)",new Object[]{job.candidate,now});
        db.execSQL("UPDATE "+HEAD+" SET last_reason=?,updated_at=? WHERE candidate_id=?",
            new Object[]{why,now,job.candidate});
    }
    static String capacity(SQLiteDatabase db,String candidate,boolean bound){
        require(db.inTransaction(),"DUTY_TX");
        try(Cursor c=db.rawQuery("SELECT candidate_id,protocol_json FROM "+VERSION+" WHERE "+ACTIVE+" LIMIT 5",null)){
            int active=0;boolean used=false;
            while(c.moveToNext()){
                if(candidate.equals(c.getString(0)))return "WAIT_CANDIDATE_ALREADY_ACTIVE";
                if(++active>=4)return "WAIT_ROLLING_FOUR_SEATS";
                if(bound){
                    Object original=StrictCanonicalJson.readContextObject(c.getString(1)).get("requiresOriginal");
                    if(!(original instanceof Boolean))return "WAIT_UNVERIFIED_SEAT_PROTOCOL";
                    used|=Boolean.TRUE.equals(original);
                }
            }
            return bound&&used?"WAIT_ROLLING_ORIGINAL_SEAT":"";
        }
    }
    static boolean permit(SQLiteDatabase db,String[] id,Job job,boolean bound,long now,String blocked){
        if(!sameSource(db,id))return false;
        Job head=oldest(db,id,now);
        if(head==null||!head.target.equals(job.target)||!head.event.equals(job.event))return false;
        String why=head.reason;
        if(why.isEmpty())why=capacity(db,id[0],bound);
        if(why.isEmpty())why=blocked;
        if(!why.isEmpty()){defer(db,head,why,now);return false;}
        return true;
    }
    static void claim(SQLiteDatabase db,Job job,String version,long now){
        db.execSQL("UPDATE "+TABLE+" SET state='ACTIVE',version=?,started_at=?,attempts=attempts+1,retry_at=NULL,"
                +"reason='' WHERE candidate=? AND protocol=? AND target=? AND receipt=? AND state IN('WAIT','QUEUED')",
                new Object[]{version,now,job.candidate,job.protocol,job.target,job.event});
        changed(db,"DUTY_CLAIM_RACE");
    }
    static String beforeCommit(SQLiteDatabase db,String version){
        require(db.inTransaction(),"DUTY_TX");
        try(Cursor c=db.rawQuery("SELECT o.state,o.target,o.receipt,o.protocol,o.dev_receipt,v.candidate_id,"
                +"v.cutoff_issue,p.protocol_hash,d.receipt_hash,h.version_id,v.predecessor"
                +" FROM "+TABLE+" o LEFT JOIN "+VERSION+" v ON o.version=v.version_id AND o.candidate=v.candidate_id"
                +" LEFT JOIN research_training_protocol_v2 p ON p.candidate_id=o.candidate AND p.protocol_hash=o.protocol"
                +" LEFT JOIN research_development_receipt_v2 d ON d.protocol_hash=p.protocol_hash"
                +" LEFT JOIN "+HEAD+" h ON h.candidate_id=o.candidate WHERE o.version=?",new String[]{version})){
            if(!c.moveToFirst())return ""; // Original in-flight version, ABI preserved.
            if(!"ACTIVE".equals(c.getString(0))||c.isNull(5)||!c.getString(1).equals(c.getString(6))
                    ||!c.getString(3).equals(c.getString(7))||!c.getString(4).equals(c.getString(8))
                    ||c.isNull(9)||!c.getString(9).equals(c.getString(10)))return "DUTY_AUTHORITY_DRIFT";
            return authenticated(db,c.getString(1),c.getString(2));
        }
    }
    static void close(SQLiteDatabase db,String version,String state,String output,long now){
        require("COMPLETE".equals(state)||"FAILED".equals(state)||"DEPENDENCY_GAP".equals(state),"DUTY_STATE");
        require(db.inTransaction()&&output!=null&&output.matches("[0-9a-f]{64}"),"DUTY_COMMIT");
        try(Cursor c=db.rawQuery("SELECT state FROM "+TABLE+" WHERE version=?",new String[]{version})){
            if(!c.moveToFirst())return; // An already running pre-migration version keeps its original ABI.
            require("ACTIVE".equals(c.getString(0)),"DUTY_REPLAY");
        }
        db.execSQL("UPDATE "+TABLE+" SET state=?,closed_at=?,output_hash=? WHERE version=? AND state='ACTIVE'",
                new Object[]{state,now,output,version});
        changed(db,"DUTY_RECEIPT_RACE");
    }
    private static void changed(SQLiteDatabase db,String label){
        try(Cursor c=db.rawQuery("SELECT changes()",null)){require(c.moveToFirst()&&c.getInt(0)==1,label);}
    }
    private static void require(boolean valid,String why){if(!valid)throw new IllegalStateException("R24_"+why);}
}
