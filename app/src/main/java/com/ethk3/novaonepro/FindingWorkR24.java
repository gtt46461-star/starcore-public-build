package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.*;
import java.util.*;
import static com.ethk3.novaonepro.ResearchFeedbackCP12.*;

/** L02. An episode, each observation of it, a budgeted action and a
 * child are distinct identities. The existing ACK remains the only way to
 * complete an input. No work in this class awards an evaluation or a win. */
final class FindingWorkR24 {
    private FindingWorkR24(){}
    static final String STEP="R24_FINDING_AND_FEEDBACK_RECEIPTS_1";
    static final String EVENTS="r24_finding_observation",ACK="r24_finding_ack",
            DEBT="r24_deferred_finding",CHARGE="r24_finding_work";
    static final int DAILY_LIMIT=4;
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+EVENTS+"(life TEXT NOT NULL,source TEXT NOT NULL,problem TEXT NOT NULL,"
                +"episode TEXT NOT NULL,issue TEXT NOT NULL,finding TEXT NOT NULL,evidence TEXT NOT NULL,"
                +"target TEXT NOT NULL,reason TEXT NOT NULL,receipt TEXT NOT NULL UNIQUE,created_at INTEGER NOT NULL,"
                +"PRIMARY KEY(life,source,problem,episode))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_detection_source ON "+EVENTS+"(source,receipt)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+ACK+"(source TEXT PRIMARY KEY,life TEXT NOT NULL,issue TEXT NOT NULL,"
                +"input_hash TEXT NOT NULL,triggers INTEGER NOT NULL,receipt_root TEXT NOT NULL,ack_hash TEXT NOT NULL,"
                +"commit_id TEXT NOT NULL,created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CHARGE+"(action TEXT PRIMARY KEY,life TEXT NOT NULL,day TEXT NOT NULL,"
                +"problem TEXT NOT NULL,issue TEXT NOT NULL,task_id TEXT NOT NULL UNIQUE,source TEXT NOT NULL,"
                +"protocol TEXT NOT NULL,created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_spent ON "+CHARGE+"(life,day,problem)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+DEBT+"(action TEXT PRIMARY KEY,life TEXT NOT NULL,source TEXT NOT NULL,"
                +"window_id TEXT NOT NULL,issue TEXT NOT NULL,problem TEXT NOT NULL,finding TEXT NOT NULL,"
                +"fingerprint TEXT NOT NULL,evidence TEXT NOT NULL,proposal TEXT NOT NULL CHECK(length(proposal)<=65536),"
                +"protocol TEXT NOT NULL,state TEXT NOT NULL,next_day TEXT NOT NULL,through_issue TEXT NOT NULL,"
                +"created_at INTEGER NOT NULL,changed_at INTEGER NOT NULL,reason TEXT NOT NULL)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_r24_one_finding_wait ON "+DEBT+"(finding) WHERE state='WAIT'");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_wait ON "+DEBT+"(state,next_day,issue,problem,action)");
        for(String table:new String[]{EVENTS,ACK,CHARGE}){
            for(String op:new String[]{"UPDATE","DELETE"})
                db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_guard_"+op+" BEFORE "+op+" ON "+table
                        +" BEGIN SELECT RAISE(ABORT,'R24_FINDING_RECEIPT_IMMUTABLE'); END");
            String key=table.equals(EVENTS)?"receipt=NEW.receipt OR (life=NEW.life AND source=NEW.source AND problem=NEW.problem AND episode=NEW.episode)"
                    :table.equals(ACK)?"source=NEW.source":"action=NEW.action OR task_id=NEW.task_id";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_new BEFORE INSERT ON "+table+" WHEN EXISTS(SELECT 1 FROM "
                    +table+" WHERE "+key+") BEGIN SELECT RAISE(ABORT,'R24_FINDING_RECEIPT_DUPLICATE'); END");
        }
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_wait_frozen BEFORE UPDATE OF action,life,source,window_id,issue,"
                +"problem,finding,fingerprint,evidence,proposal,protocol,through_issue,created_at ON "+DEBT
                +" BEGIN SELECT RAISE(ABORT,'R24_DEFERRED_ACTION_IMMUTABLE'); END");
    }
    static String h(String text){return V51ChecksumEngine.sha256(text);}
    static String read(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){return c.moveToFirst()?c.getString(0):null;}
    }
    private static void require(boolean ok,String why){
        if(!ok)throw new IllegalStateException("R24_FINDING_"+why);
    }
    static String day(String issue){return issue.substring(0,8);}
    static String after(String day){
        return TargetIssueResolver.fromSequenceOrdinalSU1(
                TargetIssueResolver.sequenceOrdinalSU1(day+"0001")+TargetIssueResolver.ISSUES_PER_DAY).substring(0,8);
    }
    static String active(SQLiteDatabase db,String id){
        return read(db,"SELECT action_id FROM research_action_v2 WHERE finding_id=? AND action_type<>'HOLD'"
                +" AND (state='PROPOSED' OR (state IN ('CREATED','WAIT_FUTURE') AND child_id IS NOT NULL))"
                +" ORDER BY action_id LIMIT 1",id);
    }
    // Count both already charged work and legacy actions, never the number
    // of distinct symptoms. Old HOLDs cannot block a mature observation.
    static int used(SQLiteDatabase db,String life,String day){
        String count=read(db,"SELECT (SELECT count(*) FROM "+CHARGE+" WHERE life=? AND day=?)"
                +" +(SELECT count(*) FROM research_action_input_boundary_cp12 b"
                +" JOIN research_action_v2 a ON a.action_id=b.action_id JOIN research_finding_v2 f ON f.finding_id=a.finding_id"
                +" WHERE f.candidate_version=? AND b.source_issue BETWEEN ? AND ? AND a.action_type<>'HOLD'"
                +" AND NOT EXISTS(SELECT 1 FROM "+CHARGE+" w WHERE w.action=a.action_id))",life,day,life,day+"0001",day+"9999");
        return Integer.parseInt(count);
    }
    static String receipt(String life,String source,String kind,String episode,String issue,String id,
                          String evidence,String target,String why){
        return h("DETECTION_R24|"+StrictCanonicalJson.writeContext(
                Arrays.asList(life,source,kind,episode,issue,id,evidence,target,why)));
    }
    private static String retain(SQLiteDatabase db,Source s,Finding f,String target,String why,long now){
        require(f.json.equals(read(db,"SELECT evidence_json FROM research_finding_evidence_v2 WHERE finding_id=? "
                +"AND evidence_hash=? AND source_issue=?",f.id,f.evidence,s.issue))&&f.evidence.equals(h(f.json)),"EVIDENCE");
        String digest=receipt(s.life,s.hash,f.kind,f.episode,s.issue,f.id,f.evidence,target,why);
        db.execSQL("INSERT INTO "+EVENTS+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{s.life,s.hash,f.kind,f.episode,s.issue,f.id,f.evidence,target,why,digest,now});
        return digest;
    }
    static String activate(SQLiteDatabase db,Source s,Finding f,String day,long now){
        require(!"HOLD".equals(f.type)&&f.protocol.equals(h(f.proposal))&&s.issue.compareTo(day+"9999")<=0,"INPUT");
        require(used(db,s.life,day)<DAILY_LIMIT,"DAILY_CAP");
        String task=ResearchFeedbackCP12.insertAction(db,s,f,now);
        require(task.equals(read(db,"SELECT t.task_id FROM "+ResearchTaskQueueR967.TABLE+" t"
                +" JOIN research_action_v2 a ON a.action_id=t.authority_ref"
                +" JOIN research_action_input_boundary_cp12 b ON b.action_id=a.action_id"
                +" WHERE t.task_id=? AND t.kind='RESEARCH_ACTION' AND t.input_hash=? AND t.candidate_id=a.action_id"
                +" AND a.action_id=? AND a.protocol_hash=? AND a.finding_id=? AND b.source_issue=? AND b.evidence_hash=?",
                task,f.protocol,f.actionId,f.protocol,f.id,s.issue,f.evidence)),"TASK_READBACK");
        db.execSQL("INSERT INTO "+CHARGE+" VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[]{f.actionId,s.life,day,f.kind,s.issue,task,s.hash,f.protocol,now});
        require(task.equals(read(db,"SELECT task_id FROM "+CHARGE+" WHERE action=? AND day=?",f.actionId,day)),"CHARGE");
        return f.actionId;
    }
    static String disposition(SQLiteDatabase db,Source s,Finding f,long now){
        require(f.id.equals(read(db,"SELECT finding_id FROM research_finding_v2 WHERE finding_id=? "
                +"AND candidate_version=? AND problem_type=? AND episode_start_issue=?",f.id,s.life,f.kind,f.episode)),
                "EPISODE");
        if("HOLD".equals(f.type)){
            db.execSQL("UPDATE research_finding_v2 SET state='HOLD',updated_at=? WHERE finding_id=? AND state='OPEN'",
                    new Object[]{now,f.id});
            return retain(db,s,f,f.id,"WAIT_SUPPORT",now);
        }
        String inFlight=active(db,f.id);
        if(inFlight!=null){
            String since=read(db,"SELECT source_issue FROM research_action_input_boundary_cp12 WHERE action_id=?",inFlight);
            if(since==null||since.compareTo(s.issue)>0)return retain(db,s,f,f.id,"LATE_EVIDENCE_ALREADY_ACTIVE",now);
            return retain(db,s,f,inFlight,"MERGED_ACTIVE",now);
        }
        String pending=read(db,"SELECT action FROM "+DEBT+" WHERE finding=? AND state='WAIT' AND issue<=?",f.id,s.issue);
        if(pending!=null)return retain(db,s,f,pending,"MERGED_WAIT",now);
        if(read(db,"SELECT 1 FROM "+DEBT+" WHERE finding=? AND state='WAIT'",f.id)!=null)
            return retain(db,s,f,f.id,"LATE_EVIDENCE_WAIT_EXISTS",now);
        String day=day(s.issue);
        if(used(db,s.life,day)<DAILY_LIMIT)
            return retain(db,s,f,activate(db,s,f,day,now),"TASK_RECORDED",now);
        String through=read(db,"SELECT last_issue FROM research_cp4_frozen_lifetime WHERE lifetime_id=?",s.life);
        require(through!=null&&TargetIssueResolver.isValid(through)&&through.compareTo(s.issue)>=0,"EXPIRY");
        db.execSQL("INSERT INTO "+DEBT+" VALUES(?,?,?,?,?,?,?,?,?,?,?,'WAIT',?,?,?,?,'DAY_LIMIT')",
                new Object[]{f.actionId,s.life,s.hash,s.window,s.issue,f.kind,f.id,s.fingerprint,
                        f.evidence,f.proposal,f.protocol,after(day),through,now,now});
        require(f.protocol.equals(read(db,"SELECT protocol FROM "+DEBT+" WHERE action=? AND state='WAIT'",f.actionId)),
                "WAIT_READBACK");
        return retain(db,s,f,f.actionId,"WAIT_DAY_LIMIT",now);
    }
    private static SortedSet<String> readReceipts(SQLiteDatabase db,String source){
        SortedSet<String> found=new TreeSet<>();
        try(Cursor c=db.rawQuery("SELECT life,problem,episode,issue,finding,evidence,target,reason,receipt FROM "+EVENTS
                +" WHERE source=? LIMIT 5",new String[]{source})){
            while(c.moveToNext()){
                String actual=receipt(c.getString(0),source,c.getString(1),c.getString(2),c.getString(3),c.getString(4),
                        c.getString(5),c.getString(6),c.getString(7));
                require(actual.equals(c.getString(8))&&found.add(actual)&&found.size()<=4,"RECEIPT_DRIFT");
            }
        }
        return found;
    }
    static String seal(SQLiteDatabase db,Source s,String projection,Set<String> expected,int triggers){
        require(expected.size()==triggers&&expected.equals(readReceipts(db,s.hash)),"MISSING_DISPOSITION");
        String root=h("R24_DISPOSITIONS|"+new TreeSet<>(expected));
        String ack=h("PROJECTION_R24|"+s.hash+"|"+s.life+"|"+s.issue+"|"+projection+"|"+triggers+"|"+root);
        db.execSQL("INSERT INTO "+ACK+" VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[]{s.hash,s.life,s.issue,projection,triggers,root,ack,BuildConfig.SOURCE_COMMIT_R26,System.currentTimeMillis()});
        require(ack.equals(read(db,"SELECT ack_hash FROM "+ACK+" WHERE source=?",s.hash)),"SEAL");
        return ack;
    }
    static String verify(SQLiteDatabase db,String hash,String issue,String expected,String recorded){
        try(Cursor c=db.rawQuery("SELECT life,issue,input_hash,triggers,receipt_root,ack_hash FROM "+ACK+" WHERE source=?",
                new String[]{hash})){
            if(!c.moveToFirst())return "LEGACY_DISPOSITIONS_UNKNOWN";
            SortedSet<String> seen=readReceipts(db,hash);
            String root=h("R24_DISPOSITIONS|"+seen);
            String ack=h("PROJECTION_R24|"+hash+"|"+c.getString(0)+"|"+issue+"|"+c.getString(2)+"|"+seen.size()+"|"+root);
            require(issue.equals(c.getString(1))&&c.getInt(3)==seen.size()&&root.equals(c.getString(4))
                    &&ack.equals(recorded)&&ack.equals(c.getString(5))&&(expected==null||expected.equals(c.getString(2))
                    ||expected.equals(ack)),"ACK_DRIFT");
            return "ACK_AND_DISPOSITIONS_VERIFIED";
        }
    }
    private static final String OBS="research_formal_observation_cp12";
    static String head(SQLiteDatabase db){
        return read(db,"SELECT target_issue FROM "+OBS+" ORDER BY target_issue DESC LIMIT 1");
    }
    // Occurrences stay immutable. A waiting proposal may be debited only on
    // a day with actual settled research data and inside its original lifetime.
    static String due(SQLiteDatabase db,String head){
        if(head==null)return null;
        return read(db,"SELECT action FROM "+DEBT+" WHERE state='WAIT' AND next_day<=?"
                +" ORDER BY next_day,issue,problem,action LIMIT 1",day(head));
    }
    static boolean drain(DbStore store,long deadline){
        SQLiteDatabase db=store.readable();
        String head=head(db),id=due(db,head);
        if(id==null)return false;
        String window,issue,through;
        try(Cursor c=db.rawQuery("SELECT window_id,issue,through_issue FROM "+DEBT+" WHERE action=? AND state='WAIT'",
                new String[]{id})){
            if(!c.moveToFirst())return false;
            window=c.getString(0);issue=c.getString(1);through=c.getString(2);
        }
        Source check=null;
        String invalid="";
        if(head.compareTo(through)<=0){
            try{check=readSource(db,window,issue,true,deadline);}
            catch(IllegalStateException|IllegalArgumentException e){
                if(e.getMessage()==null||!e.getMessage().startsWith("RESEARCH_"))throw e;
                invalid=e.getMessage();
            }
        }
        final Source prepared=check;
        final String failure=invalid;
        return Boolean.TRUE.equals(store.coordinatorForResearchR952().runAtomicWrite("R24_RESUME_FINDING",tx->{
            if(!id.equals(due(tx,head))||!head.equals(head(tx)))return false;
            if(prepared!=null){
                Source latest=readSource(tx,window,issue,false,deadline);
                if(!prepared.fingerprint.equals(latest.fingerprint))return false;
            }
            return resume(tx,id,head,prepared,failure,System.currentTimeMillis());
        },false));
    }
    static boolean resume(SQLiteDatabase db,String id,String head,Source s,String failure,long now){
        require(db.inTransaction(),"TX");
        String state="WAIT",why="DAY_LIMIT",today=day(head);
        try(Cursor c=db.rawQuery("SELECT life,source,issue,problem,finding,fingerprint,evidence,proposal,protocol,through_issue"
                +" FROM "+DEBT+" WHERE action=? AND state='WAIT' AND next_day<=?",new String[]{id,today})){
            if(!c.moveToFirst())return false;
            if(head.compareTo(c.getString(9))>0){state="EXPIRED";why="LIFETIME_ENDED";}
            else if(s==null||!s.life.equals(c.getString(0))||!s.hash.equals(c.getString(1))||
                    !s.issue.equals(c.getString(2))||!s.fingerprint.equals(c.getString(5))){
                if("RESEARCH_DRAW_SOURCE_NOT_READY".equals(failure)){why="SOURCE_RECHECK";}
                else {state="QUARANTINE";why=failure.isEmpty()?"SOURCE_CHANGED":failure;}
            }else if(active(db,c.getString(4))!=null){state="MERGED";why="ACTION_ALREADY_ACTIVE";}
            else if(used(db,s.life,today)<DAILY_LIMIT){
                Finding f=new Finding();f.id=c.getString(4);f.evidence=c.getString(6);f.proposal=c.getString(7);
                f.protocol=c.getString(8);f.kind=c.getString(3);
                f.json=read(db,"SELECT evidence_json FROM research_finding_evidence_v2 WHERE finding_id=? AND evidence_hash=?",
                        f.id,f.evidence);
                f.seed=new java.math.BigInteger(f.protocol.substring(0,16),16).longValue();
                f.actionId=h("RESEARCH_ACTION_CP12|"+f.id+'|'+f.protocol+'|'+f.seed);
                Map<String,Object> p=StrictCanonicalJson.readContextObject(f.proposal);
                require(id.equals(f.actionId)&&f.protocol.equals(h(f.proposal))&&f.json!=null&&f.evidence.equals(h(f.json))
                        &&f.evidence.equals(p.get("evidence_hash"))&&f.id.equals(p.get("finding_id"))
                        &&s.issue.equals(p.get("source_issue"))&&s.life.equals(p.get("parent_lifetime")),"DEBT_BINDING");
                f.operator=(String)p.get("operator");f.type=(String)p.get("action_type");
                // Peer validation is the first operation in insertAction, before the first write.
                try{activate(db,s,f,today,now);state="RELEASED";why="ORIGINAL_TASK_ENQUEUED";}
                catch(PeerSearchR24.Withdrawn invalid){state="QUARANTINE";why=invalid.getMessage();}
            }
        }
        db.execSQL("UPDATE "+DEBT+" SET state=?,next_day=?,changed_at=?,reason=? WHERE action=? AND state='WAIT'",
                new Object[]{state,after(today),now,why,id});
        require("1".equals(read(db,"SELECT changes()")),"WAIT_CAS");
        return true;
    }
}
