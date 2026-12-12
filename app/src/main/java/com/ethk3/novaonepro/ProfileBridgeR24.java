package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.ProfileModelR24.*;

/** CP12 feedback subturn for typed R958 candidate learning. Does not call
 * learnAndPersist... or mutate any real-time profile, trade or threshold. */
public final class ProfileBridgeR24 {
    private ProfileBridgeR24(){}
    static final String WORK="r24_profile_feedback",HEAD="r24_profile_state",TURN="r24_profile_subturn";
    private static final String SOURCE=FrozenCandidateAdapterR958.PREDRAW;
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WORK+"(candidate TEXT NOT NULL,target TEXT NOT NULL,"
                +"record_hash TEXT NOT NULL,settlement TEXT NOT NULL,label TEXT NOT NULL,state TEXT NOT NULL,"
                +"reason TEXT NOT NULL,available INTEGER NOT NULL,prior TEXT,after_hash TEXT,version INTEGER,"
                +"hit INTEGER,action TEXT,feedback REAL,receipt TEXT UNIQUE,PRIMARY KEY(candidate,target),"
                +"CHECK(state IN('PENDING','WAIT','QUARANTINED','COMMITTED')))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_profile_available ON "+WORK+"(state,available,target,candidate)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+HEAD+"(candidate TEXT PRIMARY KEY,through_issue TEXT NOT NULL,"
                +"version INTEGER NOT NULL,profile_hash TEXT NOT NULL,payload BLOB NOT NULL,receipt TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TURN+"(singleton INTEGER PRIMARY KEY,pulse INTEGER NOT NULL)");
        db.execSQL("INSERT OR IGNORE INTO "+TURN+" VALUES(1,0)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_profile_receipt_guard BEFORE UPDATE ON "+WORK+
                " WHEN OLD.state IN('COMMITTED','QUARANTINED') OR OLD.candidate<>NEW.candidate OR OLD.target<>NEW.target"
                +" OR OLD.record_hash<>NEW.record_hash OR OLD.settlement<>NEW.settlement OR OLD.label<>NEW.label"
                +" BEGIN SELECT RAISE(ABORT,'R24_PROFILE_IMMUTABLE'); END");
    }
    static boolean exists(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{WORK})){
            return c.moveToFirst();
        }
    }
    static void enqueue(SQLiteDatabase db,String candidate,String issue,String record,String settlement,String label){
        if(!candidate.startsWith(ResearchEvaluationRunR967.PREFIX)||!exists(db))return;
        check(db.inTransaction(),"ENQUEUE_TX");
        db.execSQL("INSERT OR IGNORE INTO "+WORK+"(candidate,target,record_hash,settlement,label,state,reason,available)"
                +" VALUES(?,?,?,?,?,'PENDING','',0)",new Object[]{candidate,issue,record,settlement,label});
        try(Cursor c=db.rawQuery("SELECT record_hash,settlement,label FROM "+WORK+" WHERE candidate=? AND target=?",
                new String[]{candidate,issue})){
            check(c.moveToFirst()&&record.equals(c.getString(0))&&settlement.equals(c.getString(1))
                    &&label.equals(c.getString(2)),"SOURCE_CONFLICT");
        }
    }
    private static final String NEXT="SELECT w.candidate,w.target FROM "+WORK+" w WHERE w.state IN('PENDING','WAIT')"
            +" AND w.available<=? AND NOT EXISTS(SELECT 1 FROM "+WORK+" a WHERE a.candidate=w.candidate"
            +" AND a.target<w.target AND a.state<>'COMMITTED') ORDER BY w.available,w.target,w.candidate LIMIT 1";
    static String[] head(SQLiteDatabase db,long now){
        if(!exists(db))return null;
        try(Cursor c=db.rawQuery(NEXT,new String[]{""+now})){
            return c.moveToFirst()?new String[]{c.getString(0),c.getString(1)}:null;
        }
    }
    static final class Source {
        final String[] key;
        final List<String> raw=new ArrayList<>();
        final Models.ComboCandidate candidate=new Models.ComboCandidate();
        final Models.Draw draw=new Models.Draw();
        final long completed;
        final String prior,record,settlement,label;
        final byte[] profile;
        final int version,hit;
        Source(SQLiteDatabase db,String[] key){
            this.key=key.clone();
            try(Cursor c=db.rawQuery("SELECT w.record_hash,w.settlement,w.label,p.position,p.n1,p.n2,p.n3,p.score,"
                    +"p.captured_at,p.record_hash,p.input_hash,p.settled,p.hit,p.settlement_hash,p.label_hash,p.proof_error,"
                    +"t.status,t.draw_issue,t.draw_hash,t.completed_at,t.settlement_hash,d.open_time,d.dirty,"
                    +"d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,a.canonical_draw_hash,a.status,"
                    +"f.model_hash,f.structural_hash,f.created_issue,f.trained_until_issue "
                    +"FROM "+WORK+" w LEFT JOIN "+SOURCE+" p ON p.candidate_id=w.candidate AND p.target_issue=w.target "
                    +"LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=w.target "
                    +"LEFT JOIN "+DrawDependencyInputCP12.SOURCE+" d ON d.issue=w.target LEFT JOIN "
                    +DbHelper.TABLE_R811_DRAW_CANONICAL+" a ON a.target_issue=w.target LEFT JOIN "
                    +ResearchEvaluationRunR967.EVAL+" f ON f.candidate_id=w.candidate"
                    +" WHERE w.candidate=? AND w.target=? AND w.state IN('PENDING','WAIT')",key)){
                if(!c.moveToFirst())throw new Missing("WORK_MOVED");
                if(c.isNull(3)||c.isNull(35))throw new Missing("WAIT_FROZEN_VERSION");
                if(c.isNull(16)||c.isNull(21)||c.isNull(33))throw new Missing("WAIT_DRAW_OR_AUTHORITY");
                record=c.getString(0);settlement=c.getString(1);label=c.getString(2);
                candidate.position=c.getInt(3);candidate.n1=c.getInt(4);candidate.n2=c.getInt(5);candidate.n3=c.getInt(6);
                candidate.k3Mask=Models.buildK3Mask(candidate.n1,candidate.n2,candidate.n3);
                candidate.rawP=candidate.finalP=c.getDouble(7);
                candidate.probabilityMode="R958_FROZEN_RAW_DEV";candidate.stateMode=AppConfig.MODE_UNKNOWN;
                candidate.targetIssue=key[1];candidate.candidateHash=record;
                hit=c.getInt(12);completed=c.getLong(19);
                draw.issue=key[1];draw.openTime=c.getLong(21);draw.dirty=c.getInt(22);
                for(int i=0;i<10;i++)draw.numbers[i]=c.getInt(23+i);
                check(TargetIssueResolver.isValid(draw.issue)&&draw.isValid()&&draw.dirty==0&&draw.openTime>0
                        &&completed>=draw.openTime&&c.getLong(8)>0&&c.getLong(8)<draw.openTime,"CLOCK");
                String business=DrawHashR36.sha256V2(draw);
                check("COMPLETED".equals(c.getString(16))&&draw.issue.equals(c.getString(17))
                        &&business.equals(c.getString(18))&&settlement.equals(c.getString(20))
                        &&"CONFIRMED_CANONICAL_DRAW".equals(c.getString(34))
                        &&(business.equals(c.getString(33))||DrawHashR36.sha256(draw).equals(c.getString(33))),"AUTHORITY");
                int actual=draw.getNumberAtPosition(candidate.position);
                check(!c.isNull(7)&&record.equals(c.getString(9))&&c.getString(10).matches("[0-9a-f]{64}")
                        &&c.getInt(11)==1&&hit==(Models.maskContains(candidate.k3Mask,actual)?1:0)
                        &&settlement.equals(c.getString(13))&&label.equals(c.getString(14))&&"".equals(c.getString(15))
                        &&V51ChecksumEngine.sha256("R958_EVAL_LABEL|"+record+'|'+settlement+'|'+actual).equals(label)
                        &&c.getString(35).matches("[0-9a-f]{64}")&&c.getString(36).matches("[0-9a-f]{64}")
                        &&c.getString(37).compareTo(draw.issue)<=0&&c.getString(38).compareTo(draw.issue)<0,"PROOF");
                for(int i=0;i<c.getColumnCount();i++)raw.add(c.getString(i));
                check(!c.moveToNext(),"AMBIGUOUS");
            }
            try(Cursor c=db.rawQuery("SELECT through_issue,version,profile_hash,payload FROM "+HEAD+" WHERE candidate=?",
                    new String[]{key[0]})){
                if(c.moveToFirst()){
                    check(c.getString(0).compareTo(key[1])<0,"ORDER");
                    version=c.getInt(1);prior=c.getString(2);profile=c.getBlob(3);
                }else{version=0;prior="";profile=null;}
            }
        }
    }
    static final class Missing extends RuntimeException {Missing(String code){super(code);}}
    static final class Prepared {
        final Source source;
        final Delta next;
        final String receipt;
        Prepared(SQLiteDatabase db,String[] key){
            check(!db.inTransaction(),"WRITER");
            Source s=source=new Source(db,key);
            Models.DeepProfile old=s.profile==null?null:decode(s.profile,s.prior);
            check(old==null?s.version==0:old.totalSample==s.version,"VERSION");
            next=learn(s.candidate,s.draw,s.completed,old);
            check(next.hit==s.hit&&next.total==s.version+1,"COUNT");
            receipt=V51ChecksumEngine.sha256("R24_PROFILE_TYPED_V1|"+key[0]+'|'+key[1]+'|'+s.record+'|'+s.settlement
                    +'|'+s.label+'|'+s.prior+'|'+next.profile+'|'+next.action+'|'+Double.toHexString(next.feedback));
        }
        boolean commit(SQLiteDatabase db){
            check(db.inTransaction(),"TX");
            Source s=source;String id=s.key[0],issue=s.key[1];
            try(Cursor c=db.rawQuery("SELECT receipt FROM "+WORK+" WHERE candidate=? AND target=? AND state='COMMITTED'",s.key)){
                if(c.moveToFirst()){check(receipt.equals(c.getString(0)),"ACK_CONFLICT");return false;}
            }
            Source now=new Source(db,s.key);
            check(now.raw.equals(s.raw)&&now.prior.equals(s.prior)&&now.version==s.version
                    &&Arrays.equals(s.profile,now.profile)&&digest(next.bytes).equals(next.profile),"CAS");
            if(s.version==0){
                db.execSQL("INSERT INTO "+HEAD+" VALUES(?,?,?,?,?,?)",new Object[]{id,issue,next.total,next.profile,next.bytes,receipt});
            }else{
                db.execSQL("UPDATE "+HEAD+" SET through_issue=?,version=?,profile_hash=?,payload=?,receipt=?"
                        +" WHERE candidate=? AND version=? AND profile_hash=?",
                        new Object[]{issue,next.total,next.profile,next.bytes,receipt,id,s.version,s.prior});
                check(changed(db),"HEAD_CAS");
            }
            db.execSQL("UPDATE "+WORK+" SET state='COMMITTED',reason='',prior=?,after_hash=?,version=?,hit=?,"
                    +"action=?,feedback=?,receipt=? WHERE candidate=? AND target=? AND state IN('PENDING','WAIT')"
                    +" AND NOT EXISTS(SELECT 1 FROM "+WORK+" a WHERE a.candidate=? AND a.target<? AND a.state<>'COMMITTED')",
                    new Object[]{s.prior,next.profile,next.total,next.hit,next.action,next.feedback,receipt,id,issue,id,issue});
            check(changed(db),"RECEIPT_CAS");
            return true;
        }
    }
    static boolean changed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT changes()",null)){return c.moveToFirst()&&c.getInt(0)==1;}
    }
    static boolean hold(SQLiteDatabase db,String[] key,String code,boolean terminal,long now){
        check(db.inTransaction(),"HOLD_TX");
        db.execSQL("UPDATE "+WORK+" SET state=?,reason=?,available=? WHERE candidate=? AND target=? AND state IN('PENDING','WAIT')",
                new Object[]{terminal?"QUARANTINED":"WAIT",code,now+30000L,key[0],key[1]});
        return changed(db);
    }
    static boolean drain(DbStore store,long deadline){
        SQLiteDatabase db=store.readable();long now=System.currentTimeMillis();
        String[] key=head(db,now);
        if(key==null||System.nanoTime()+100_000_000L>=deadline)return false;
        DatabaseCoordinator writer=store.coordinatorForResearchR952();
        boolean turn=writer.runAtomicWrite("CP12_FORMAL_RESEARCH_ACK",tx->{
            tx.execSQL("UPDATE "+TURN+" SET pulse=pulse+1 WHERE singleton=1");
            try(Cursor c=tx.rawQuery("SELECT pulse%4 FROM "+TURN+" WHERE singleton=1",null)){
                return c.moveToFirst()&&c.getInt(0)==1;
            }
        },false);
        if(!turn)return false;
        ResearchWorkBudgetR927.checkpoint();
        Prepared p;
        try{
            p=new Prepared(db,key);
        }catch(Missing wait){
            return writer.runAtomicWrite("CP12_FORMAL_RESEARCH_ACK",tx->hold(tx,key,wait.getMessage(),false,now),false);
        }catch(IllegalArgumentException invalid){
            String reason=invalid.getMessage();
            if(reason==null||!reason.startsWith("R24_PROFILE_"))throw invalid;
            return writer.runAtomicWrite("CP12_FORMAL_RESEARCH_ACK",tx->hold(tx,key,reason,true,now),false);
        }
        ResearchWorkBudgetR927.checkpoint();
        return System.nanoTime()<deadline&&writer.runAtomicWrite("CP12_FORMAL_RESEARCH_ACK",p::commit,false);
    }
}
