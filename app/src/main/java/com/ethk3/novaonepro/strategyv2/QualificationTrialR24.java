package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.require;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24.*;

/** Common readback for the two incompatible executable formats. Programs
 * always stay in their own engine. This ledger cannot issue a trade or grade
 * an independent future. Every arm is fixed before any paired score is read. */
final class QualificationTrialR24 {
    static final String PLAN="r24_qualification_trial",RESULT="r24_qualification_result";
    static final String ROLE="DEVELOPMENT_ONLY",R26="R26_FOUNDRY",R27="R27_STRICT_I14";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PLAN+"(id TEXT PRIMARY KEY NOT NULL,case_id TEXT NOT NULL,"
                +"owner_proof TEXT NOT NULL,hypothesis TEXT NOT NULL,engine TEXT NOT NULL,stage TEXT NOT NULL,"
                +"version TEXT NOT NULL,source TEXT NOT NULL,revision INTEGER NOT NULL,first INTEGER NOT NULL,"
                +"last INTEGER NOT NULL,opening INTEGER NOT NULL,offset INTEGER NOT NULL,expected INTEGER NOT NULL,"
                +"programs TEXT NOT NULL,contract TEXT NOT NULL,proof TEXT NOT NULL,created INTEGER NOT NULL,"
                +"CHECK(expected>0 AND last>=first AND offset>=0))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_trials ON "+PLAN+"(case_id,stage)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RESULT+"(id TEXT PRIMARY KEY NOT NULL,state TEXT NOT NULL,"
                +"summary TEXT NOT NULL,proof TEXT NOT NULL,finished INTEGER NOT NULL)");
        ResearchDutyR24.protect(db,PLAN);
        ResearchDutyR24.protect(db,RESULT);
    }
    static final class Contract {
        final Original o;
        final String id,hypothesis,engine,stage,version,source,programs,contract,proof;
        final int offset,n;
        final long revision,first,last,opening;
        Contract(Original o,String engine,String stage,String hypothesis,String source,long revision,long first,
                 long last,long opening,int offset,int n,String programs,String contract){
            this(o,engine,stage,hypothesis,source,revision,first,last,opening,offset,n,programs,contract,
                    BuildConfig.SOURCE_COMMIT_R26);
        }
        Contract(Original o,String engine,String stage,String hypothesis,String source,long revision,long first,
                 long last,long opening,int offset,int n,String programs,String contract,String version){
            this.o=o;this.engine=engine;this.stage=stage;this.hypothesis=hypothesis;this.source=source;
            this.revision=revision;this.first=first;this.last=last;this.opening=opening;this.offset=offset;this.n=n;
            this.programs=programs;this.contract=contract;
            this.version=version;
            require(version.matches("[a-f0-9]{40}")&&o.end<=first&&o.revealed<opening&&n>0&&last-first+1==n&&offset>=0
                    &&ResearchDutyR24.hex(hypothesis)&&!programs.isEmpty()&&!contract.isEmpty(),"TRIAL_BOUNDARY");
            id=hash(ADAPTER,o.id,engine,stage,hypothesis,source,revision,version);
            proof=hash(id,o.proof,first,last,opening,offset,n,programs,contract,ROLE);
        }
        void append(ResearchWriteQueueR27.Batch b,long at){
            require(at>=opening,"TRIAL_TIME");
            b.add("INSERT INTO "+PLAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",id,o.id,o.proof,hypothesis,
                    engine,stage,version,source,revision,first,last,opening,offset,n,programs,contract,proof,at);
        }
        void store(SQLiteDatabase db,long at){
            require(db.inTransaction()&&at>=opening,"TRIAL_TIME");
            db.execSQL("INSERT INTO "+PLAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    id,o.id,o.proof,hypothesis,engine,stage,version,source,revision,first,last,opening,offset,n,
                    programs,contract,proof,at});
            check(db);
        }
        void check(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT case_id,owner_proof,hypothesis,engine,stage,version,source,revision,"
                    +"first,last,opening,offset,expected,programs,contract,proof FROM "+PLAN+" WHERE id=?",
                    new String[]{id})){
                require(c.moveToFirst()&&o.id.equals(c.getString(0))&&o.proof.equals(c.getString(1))
                        &&hypothesis.equals(c.getString(2))&&engine.equals(c.getString(3))&&stage.equals(c.getString(4))
                        &&version.equals(c.getString(5))&&source.equals(c.getString(6))&&revision==c.getLong(7)
                        &&first==c.getLong(8)&&last==c.getLong(9)&&opening==c.getLong(10)&&offset==c.getInt(11)
                        &&n==c.getInt(12)&&programs.equals(c.getString(13))&&contract.equals(c.getString(14))
                        &&proof.equals(c.getString(15)),"TRIAL_WRITEBACK");
            }
        }
    }

    static void running(SQLiteDatabase db,Contract t,String status){
        t.check(db);
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+WORK+" WHERE id=? AND status=? AND trial=? AND hypothesis=?"
                +" AND NOT EXISTS(SELECT 1 FROM "+RESULT+" WHERE id=?)",
                new String[]{t.o.id,status,t.id,t.hypothesis,t.id})){
            require(c.moveToFirst(),"TRIAL_REVOKED");
        }
    }
    static void end(SQLiteDatabase db,Contract t,String before,String after,String reason,
                    Map<String,Object> result,long at){
        running(db,t,before);
        String payload=JsonR27.write(result);
        db.execSQL("INSERT INTO "+RESULT+" VALUES(?,?,?,?,?)",
                new Object[]{t.id,after,payload,hash(t.proof,after,payload),at});
        advance(db,t.o,before,after,reason,t.hypothesis,t.id,at);
    }
    static void appendReport(SQLiteDatabase db,Map<String,Object> out){
        List<Map<String,Object>> trials=rows(db,"SELECT p.id,p.case_id,p.hypothesis,p.engine,p.stage,p.source,p.revision,p.first,p.last,"
                +"p.opening,p.expected,p.version,p.proof,p.created,r.state,r.proof AS result_digest,r.finished,"
                +"CASE WHEN length(r.summary)<=2000 THEN r.summary ELSE NULL END AS result"
                +" FROM "+PLAN+" p LEFT JOIN "+RESULT+" r ON p.id=r.id ORDER BY p.created DESC,p.id LIMIT 10");
        out.put("trials",trials);
        IntersectionReadbackR24.append(db,trials,out);
    }
}
