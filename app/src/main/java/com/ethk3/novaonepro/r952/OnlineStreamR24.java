package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import static com.ethk3.novaonepro.r952.OnlineStateR24.*;
import static com.ethk3.novaonepro.r952.RollingLearnerR343.EVENT;

/** Development-only stream. The original evaluation, its label and formal Future
 * remain read-only. One anchor is activated by the original CP8 freeze transaction. */
public final class OnlineStreamR24 {
    private OnlineStreamR24(){}
    static final String BASE="r24_dev_anchor",HEAD="r24_dev_head",VERSION="r24_dev_version",
            INPUT="r24_dev_predraw",RECEIPT="r24_dev_receipt",FROZEN="r24_dev_readback",
            REVIEW="r24_dev_revision",TURN="r24_dev_turn";
    public static final String TRAIN="R24_DEV_SINGLE_TRAIN",FREEZE="R24_DEV_SINGLE_FREEZE";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+BASE+"(stream TEXT PRIMARY KEY,candidate TEXT NOT NULL,"
                +"artifact TEXT UNIQUE NOT NULL,protocol TEXT NOT NULL,ast TEXT NOT NULL,validation TEXT NOT NULL,"
                +"position INTEGER NOT NULL CHECK(position BETWEEN 1 AND 10),validation_last TEXT NOT NULL,"
                +"mode TEXT NOT NULL,model_hash TEXT NOT NULL,optimizer_hash TEXT NOT NULL,UNIQUE(candidate,protocol))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+HEAD+"(stream TEXT PRIMARY KEY,frozen_id TEXT NOT NULL UNIQUE,"
                +"first_issue TEXT NOT NULL,next_issue TEXT NOT NULL,version TEXT NOT NULL,generation INTEGER NOT NULL,"
                +"train_n INTEGER NOT NULL,state TEXT NOT NULL CHECK(state IN('ACTIVE','QUARANTINED','RETIRED')),"
                +"CHECK(next_issue>=first_issue AND generation>=train_n AND train_n>=0))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_dev_due ON "+HEAD+"(state,next_issue,stream)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+VERSION+"(version TEXT PRIMARY KEY,stream TEXT NOT NULL,"
                +"target TEXT NOT NULL,prior TEXT NOT NULL,model TEXT NOT NULL,model_hash TEXT NOT NULL,"
                +"optimizer BLOB NOT NULL,optimizer_hash TEXT NOT NULL,steps INTEGER NOT NULL,receipt TEXT NOT NULL,"
                +"UNIQUE(stream,target))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+INPUT+"(stream TEXT NOT NULL,target TEXT NOT NULL,"
                +"version TEXT NOT NULL,features TEXT NOT NULL,probabilities TEXT NOT NULL,mask INTEGER NOT NULL,"
                +"input_hash TEXT NOT NULL,record_hash TEXT NOT NULL,captured INTEGER NOT NULL,deadline INTEGER NOT NULL,"
                +"frame_hash TEXT NOT NULL UNIQUE,PRIMARY KEY(stream,target),CHECK(captured>0 AND captured<deadline))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RECEIPT+"(stream TEXT NOT NULL,target TEXT NOT NULL,"
                +"source TEXT NOT NULL,settlement TEXT NOT NULL,prior TEXT NOT NULL,version TEXT NOT NULL,"
                +"before_hash TEXT NOT NULL,after_hash TEXT NOT NULL,frame TEXT NOT NULL,actual INTEGER,"
                +"predraw_loss REAL,gradient_loss REAL,kind TEXT NOT NULL,updates INTEGER NOT NULL,"
                +"before_steps INTEGER NOT NULL,after_steps INTEGER NOT NULL,receipt TEXT NOT NULL UNIQUE,"
                +"committed INTEGER NOT NULL,PRIMARY KEY(stream,target),CHECK(updates IN(0,1) AND after_steps=before_steps+updates))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_dev_consumed ON "+RECEIPT+"(target,settlement)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+FROZEN+"(version TEXT PRIMARY KEY,stream TEXT NOT NULL,"
                +"target TEXT NOT NULL,model_hash TEXT NOT NULL,optimizer_hash TEXT NOT NULL,"
                +"source_receipt TEXT NOT NULL,readback_hash TEXT NOT NULL UNIQUE,verified_at INTEGER NOT NULL,"
                +"scope TEXT NOT NULL CHECK(scope='DEVELOPMENT_ONLY'),UNIQUE(stream,target))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+REVIEW+"(stream TEXT NOT NULL,target TEXT NOT NULL,"
                +"expected TEXT NOT NULL,observed TEXT NOT NULL,reason TEXT NOT NULL,detected INTEGER NOT NULL,"
                +"PRIMARY KEY(stream,target,observed,reason))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TURN+"(lane TEXT PRIMARY KEY,n INTEGER NOT NULL)");
        for(String table:new String[]{BASE,VERSION,INPUT,RECEIPT,FROZEN}){
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_sealed BEFORE UPDATE ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_DEV_IMMUTABLE'); END");
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_retained BEFORE DELETE ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_DEV_SOURCE_PIN'); END");
        }
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_dev_head_identity BEFORE UPDATE OF stream,frozen_id,first_issue ON "+HEAD+
                " BEGIN SELECT RAISE(ABORT,'R24_DEV_BASE_IMMUTABLE'); END");
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE name=? AND type='table'",new String[]{EVENT})){
            if(c.moveToFirst())calendar(db);
        }
    }
    static void calendar(SQLiteDatabase db){
        db.execSQL("CREATE VIEW IF NOT EXISTS r24_dev_calendar AS SELECT b.candidate,h.stream,e.target_issue,"
                +"h.next_issue,e.receipt_hash,CASE WHEN r.receipt IS NOT NULL THEN r.kind WHEN h.state<>'ACTIVE' THEN h.state "
                +"WHEN e.target_issue>h.next_issue THEN 'WAIT_EARLIER' WHEN i.frame_hash IS NULL THEN 'HISTORY_NO_PREDRAW' "
                +"ELSE 'PENDING' END AS state FROM "+HEAD+" h JOIN "+BASE+" b ON b.stream=h.stream JOIN "+EVENT+
                " e ON e.target_issue>=h.first_issue LEFT JOIN "+RECEIPT+" r ON r.stream=h.stream AND r.target=e.target_issue "
                +"LEFT JOIN "+INPUT+" i ON i.stream=h.stream AND i.target=e.target_issue");
    }
    /** A canonical dispute revokes dependent development heads in the
     * existing draw transaction, before a new forecast can use them. */
    public static void disputedR35(SQLiteDatabase db,String issue,String evidence){
        if(!installed(db))return;
        OnlineTrainR24.reconcile(db,issue,hash("CANONICAL_CONFLICT",issue,evidence),"");
    }
    public static boolean unfinished(SQLiteDatabase db){
        if(!installed(db))return false;
        return OnlineTrainR24.due(db);
    }
    public static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{HEAD})){
            return c.moveToFirst();
        }
    }
    static void remember(SQLiteDatabase db,Seed s,String artifact){
        require(db.inTransaction()&&s!=null,"ANCHOR_TX");
        db.execSQL("INSERT INTO "+BASE+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{s.stream,s.candidate,
                artifact,s.protocol,s.ast,s.validation,s.position,s.until,s.mode,s.model,s.optimizerHash});
        db.execSQL("INSERT INTO "+VERSION+" VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{s.stream,s.stream,
                s.until,"",s.payload,s.model,s.optimizer,s.optimizerHash,s.steps,s.validation});
    }
    public static void activate(SQLiteDatabase db,FrozenCandidateAdapterR958.PreparedFreezeCP8 p,String frozen){
        require(db.inTransaction(),"OPEN_TX");
        try(Cursor c=db.rawQuery("SELECT stream,candidate,protocol,ast,validation,position,validation_last,mode,model_hash"
                +" FROM "+BASE+" WHERE artifact=?",new String[]{p.artifactHash})){
            // A pre-upgrade completed fit has no authenticated best epoch state.
            if(!c.moveToFirst()||"WINDOW_ONLY".equals(c.getString(7)))return;
            require(p.candidateId.equals(c.getString(1))&&p.protocolHash.equals(c.getString(2))
                    &&p.astHash.equals(c.getString(3))&&p.validationHash.equals(c.getString(4))
                    &&p.ast.position==c.getInt(5)&&p.validationLast.equals(c.getString(6))
                    &&p.modelHash.equals(c.getString(8))&&frozen.startsWith(ResearchEvaluationRunR967.PREFIX),"BASE_CAS");
            open(db,c.getString(0),frozen,p.target);
        }
    }
    static void open(SQLiteDatabase db,String stream,String frozen,String first){
        require(db.inTransaction()&&TargetIssueResolver.isValid(first),"OPEN_IDENTITY");
        db.execSQL("INSERT OR IGNORE INTO "+HEAD+" SELECT stream,?,?,?,stream,0,0,'ACTIVE' FROM "+BASE+
                " WHERE stream=? AND mode<>'WINDOW_ONLY' AND validation_last<?",new Object[]{frozen,first,first,stream,first});
        try(Cursor c=db.rawQuery("SELECT first_issue FROM "+HEAD+" WHERE stream=? AND frozen_id=?",new String[]{stream,frozen})){
            require(c.moveToFirst()&&first.equals(c.getString(0)),"OPEN_REPLAY");
        }
    }
    static Snapshot read(SQLiteDatabase db,String stream,String version){
        try(Cursor c=db.rawQuery("SELECT model,model_hash,optimizer,optimizer_hash,steps FROM "+VERSION+
                " WHERE stream=? AND version=?",new String[]{stream,version})){
            require(c.moveToFirst(),"STATE_MISSING");
            return new Snapshot(version,c.getString(0),c.getString(1),c.getBlob(2),c.getString(3),c.getLong(4));
        }
    }
    public static final class Forecast {
        final Frame frame;
        final String input,record,frozen;
        final long deadline;
        Forecast(Frame frame,String frozen,String input,String record,long deadline){
            this.frame=frame;this.input=input;this.record=record;this.frozen=frozen;this.deadline=deadline;
        }
    }
    public static Forecast forecast(SQLiteDatabase db,FrozenCandidateAdapterR958.Frozen f,String target,
            String features,String input,String record,long deadline){
        if(features==null||!f.id.startsWith(ResearchEvaluationRunR967.PREFIX)||!installed(db))return null;
        try(Cursor c=db.rawQuery("SELECT h.stream,h.version FROM "+HEAD+" h JOIN "+BASE+" b ON b.stream=h.stream"
                +" WHERE h.frozen_id=? AND b.candidate=? AND b.ast=? AND b.model_hash=? AND h.state='ACTIVE'"
                +" AND h.next_issue<=? AND NOT EXISTS(SELECT 1 FROM "+INPUT+" i WHERE i.stream=h.stream AND i.target=?)",
                new String[]{f.id,f.learner,f.ast.structuralHash,f.modelHash,target,target})){
            if(!c.moveToFirst())return null;
            Snapshot state=read(db,c.getString(0),c.getString(1));
            state.sameInput(f.model.modern());
            if(!OnlinePublicationR24.verified(db,c.getString(0),state.version,state.modelHash,target,
                    System.currentTimeMillis()))return null;
            return new Forecast(new Frame(state,c.getString(0),target,features,input,record),f.id,input,record,deadline);
        }catch(IllegalStateException|IllegalArgumentException invalid){
            // No feature vector is reconstructed later. Leave this development
            // date without a predraw. A corrupt optimizer cannot veto R958.
            android.util.Log.w("R24_DEV","Development forecast rejected "+invalid.getClass().getSimpleName());
            return null;
        }
    }
    /** No extra timing window. A changed head leaves the formal prediction intact.
     * A later settlement on that date will have no online evidence. */
    public static void capture(SQLiteDatabase db,Forecast p){
        if(p==null)return;
        require(db.inTransaction(),"PREDRAW_TX");
        Frame f=p.frame;
        if(!OnlinePublicationR24.verified(db,f.stream,f.version,f.model,f.issue,System.currentTimeMillis()))return;
        db.execSQL("INSERT OR IGNORE INTO "+INPUT+" SELECT h.stream,r.target_issue,h.version,?,?,?,"
                +"r.input_hash,r.record_hash,r.captured_at,?,? FROM "+HEAD+" h JOIN "+FrozenCandidateAdapterR958.PREDRAW+
                " r ON r.candidate_id=h.frozen_id WHERE h.stream=? AND h.state='ACTIVE' AND h.version=? AND h.frozen_id=?"
                +" AND r.target_issue=? AND h.next_issue<=r.target_issue AND r.input_hash=? AND r.record_hash=? "
                +"AND r.captured_at>0 AND r.captured_at<? AND r.settled=0 AND r.proof_error='' AND ?<?",
                new Object[]{f.features,f.probabilities,f.mask,p.deadline,f.hash,f.stream,f.version,p.frozen,
                        f.issue,p.input,p.record,p.deadline,System.currentTimeMillis(),p.deadline});
    }
}
