package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.require;
import static com.ethk3.novaonepro.r952.DevelopmentScreenR24.*;

/** Append-only provenance, joined to actual screen plans and optimizer receipts.
 * The same policy on a new calendar can be tested again. The first occurrence
 * is not a certificate, an independent sample, or evidence of improvement. */
public final class CreationLedgerR24 {
    private CreationLedgerR24(){}
    public static final String STEP="R24_PROGRAM_BEHAVIOR_1";
    static final String FORM="r24_program_form",TRACE="r24_program_trace";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+FORM+"(protocol TEXT PRIMARY KEY,candidate TEXT NOT NULL,input_hash TEXT NOT NULL,"
                +"role TEXT NOT NULL,ast TEXT NOT NULL,idea TEXT NOT NULL,mechanism TEXT NOT NULL,structure TEXT NOT NULL,"
                +"parameters TEXT NOT NULL,active_nodes INTEGER NOT NULL,declared_nodes INTEGER NOT NULL,revision TEXT NOT NULL,"
                +"CHECK(active_nodes>=0 AND active_nodes<=declared_nodes))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_program_ast ON "+FORM+"(ast,role)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TRACE+"(artifact TEXT PRIMARY KEY,protocol TEXT UNIQUE NOT NULL,"
                +"role TEXT NOT NULL,calendar TEXT NOT NULL,position INTEGER NOT NULL,actions TEXT NOT NULL,scores TEXT NOT NULL,"
                +"distinct_actions INTEGER NOT NULL,original TEXT NOT NULL,result TEXT NOT NULL,committed INTEGER NOT NULL,"
                +"CHECK(position BETWEEN 1 AND 10 AND distinct_actions BETWEEN 1 AND 120))");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS r24_first_behavior ON "+TRACE+
                "(role,calendar,position,actions) WHERE result='FIRST_ON_CALENDAR'");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_trace_latest ON "+TRACE+"(committed,artifact)");
        for(String t:new String[]{FORM,TRACE}){
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+"_add BEFORE INSERT ON "+t
                    +" WHEN EXISTS(SELECT 1 FROM "+t+" WHERE protocol=NEW.protocol)"
                    +" BEGIN SELECT RAISE(ABORT,'R24_PROGRAM_DUPLICATE'); END");
            for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+'_'+op
                    +" BEFORE "+op+" ON "+t+" BEGIN SELECT RAISE(ABORT,'R24_PROGRAM_IMMUTABLE'); END");
        }
    }
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN(?,?)",new String[]{FORM,TRACE})){
            return c.moveToFirst()&&c.getInt(0)==2;
        }
    }
    static void bind(SQLiteDatabase db,String protocol,String candidate,String input,String role,String ast,GraphMeaningR24 m){
        require(db.inTransaction(),"R24_FORM_TX");
        db.execSQL("INSERT INTO "+FORM+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{protocol,candidate,input,role,ast,m.idea,m.mechanism,m.structure,m.parameters,m.activeNodes,
                        m.declaredNodes,GraphMeaningR24.REVISION});
    }
    static void record(SQLiteDatabase db,String artifact,String protocol,Score score,long now){
        require(db.inTransaction(),"R24_TRACE_TX");
        String role,calendar;int position;String original=artifact;
        try(Cursor c=db.rawQuery("SELECT s.role,s.calendar,s.position,s.mask_hash,s.tape_hash FROM "+SCORE+" s JOIN "+FORM+" f"
                +" ON f.protocol=s.protocol AND f.candidate=s.candidate AND f.ast=s.structure AND f.role=s.role"
                +" AND f.mechanism=s.mechanism WHERE s.artifact=? AND s.protocol=?",new String[]{artifact,protocol})){
            // Existing jobs from older ABIs have no matching registration. Never synthesize one retrospectively.
            if(!c.moveToFirst())return;
            role=c.getString(0);calendar=c.getString(1);position=c.getInt(2);
            require(score.maskHash.equals(c.getString(3))&&score.digest.equals(c.getString(4)),"R24_WITNESS_DRIFT");
        }
        String result="FIRST_ON_CALENDAR";
        if(score.distinctActions<=1)result="CONSTANT_ACTION";
        else try(Cursor c=db.rawQuery("SELECT artifact FROM "+TRACE+" WHERE role=? AND calendar=?"
                +" AND position=? AND actions=? AND result='FIRST_ON_CALENDAR'",new String[]{role,calendar,""+position,score.maskHash})){
            if(c.moveToFirst()){original=c.getString(0);result="REPEATED_ACTIONS";}
        }
        db.execSQL("INSERT INTO "+TRACE+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{artifact,protocol,role,calendar,
                position,score.maskHash,score.probabilityHash,score.distinctActions,original,result,now});
        if(!"FIRST_ON_CALENDAR".equals(result))RuleReactionR24.request(db,artifact,result,now);
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!installed(db))return;
        RuleTrialR24.report(db,out);
        RuleReactionR24.report(db,out);
        FactorStudyR24.report(db,out);
        TeacherTapeR24.report(db,out);
        LongOpenR24.report(db,out);
        out.put("programTraceScope","DEVELOPMENT_ONLY_SAME_TARGET_CALENDAR_NO_CERTIFICATE");
        out.put("programBehavior",TrainingEvidenceR24.rows(db,
                "SELECT f.candidate,f.protocol,f.ast,f.idea,f.mechanism,f.structure,f.parameters,f.active_nodes,"
                +"t.role,t.calendar,t.position,t.actions,t.scores,t.distinct_actions,t.result,t.original,t.artifact,"
                +"CASE WHEN t.result='FIRST_ON_CALENDAR' THEN 1 ELSE 0 END AS new_calendar_path,"
                +"u.applied_issue AS first_use,u.record_hash AS frozen_record"
                +" FROM "+TRACE+" t JOIN "+FORM+" f USING(protocol) LEFT JOIN "+TrainingEvidenceR24.USE
                +" u ON u.artifact=t.artifact ORDER BY t.committed DESC,t.artifact LIMIT 32"));
    }
}
