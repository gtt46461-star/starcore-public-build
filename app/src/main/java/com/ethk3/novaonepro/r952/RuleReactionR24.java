package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import java.util.Map;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.RuleSearchR24.*;
import static com.ethk3.novaonepro.r952.CreationLedgerR24.*;

/** A development failure consumes a search turn in another idea. Attribution
 * requires the exact work and either an optimizer tape or a terminal
 * input coverage failure. Only the former has a fitted artifact.
 * This ledger can redirect attempts. It cannot move live weights or a gate. */
public final class RuleReactionR24 {
    public static final String STEP="R24_RULE_REACTION_2";
    static final String REQUEST="r24_rule_redirect_v2",RECEIPT="r24_rule_redirect_use_v2";
    private RuleReactionR24(){}
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+REQUEST+"(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                +"artifact TEXT,cause TEXT NOT NULL,work TEXT NOT NULL,task TEXT NOT NULL,"
                +"mechanism TEXT NOT NULL,question TEXT NOT NULL,created INTEGER NOT NULL,"
                +"UNIQUE(artifact,cause),CHECK(artifact IS NOT NULL OR cause IN('TRAIN_ALL_FEATURES_MISSING','TRAIN_FEATURE_ALL_MISSING')))");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS r24_no_double_gap ON "+REQUEST+"(task,cause) WHERE artifact IS NULL");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RECEIPT+"(id INTEGER PRIMARY KEY,mechanism TEXT NOT NULL,"
                +"variant INTEGER NOT NULL,rule TEXT UNIQUE NOT NULL,at_ms INTEGER NOT NULL,without_signal TEXT)");
        if(number(db,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN('r24_rule_redirect','r24_rule_redirect_use')")==2){
            db.execSQL("INSERT INTO "+REQUEST+" SELECT a.* FROM r24_rule_redirect a WHERE NOT EXISTS"
                    +"(SELECT 1 FROM "+REQUEST+" b WHERE b.id=a.id)");
            db.execSQL("INSERT INTO "+RECEIPT+" SELECT a.*,NULL FROM r24_rule_redirect_use a WHERE NOT EXISTS"
                    +"(SELECT 1 FROM "+RECEIPT+" b WHERE b.id=a.id)");
        }
        for(String t:new String[]{REQUEST,RECEIPT}){
            String collision=t.equals(REQUEST)?"(artifact=NEW.artifact OR (artifact IS NULL AND NEW.artifact IS NULL"
                    +" AND task=NEW.task)) AND cause=NEW.cause":"rule=NEW.rule";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+"_insert_guard BEFORE INSERT ON "+t+" WHEN EXISTS(SELECT 1 FROM "
                    +t+" WHERE id=NEW.id OR "+collision+") BEGIN SELECT RAISE(ABORT,'R24_NO_FEEDBACK_REPLACE'); END");
            for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+'_'+op
                    +" BEFORE "+op+" ON "+t+" BEGIN SELECT RAISE(ABORT,'R24_NO_FEEDBACK_REWRITE'); END");
        }
    }
    private static final String OWNED=" "
                +" JOIN "+EDGE+" e ON e.work=w.work_id AND e.rule=w.rule AND e.parameters=f.parameters AND e.outcome='COMPILED'"
                +" JOIN "+STREAM+" s ON s.rule=w.rule AND s.position=w.position LEFT JOIN "+PROGRAM+" p ON w.rule=p.rule"
                +" JOIN "+DESIGN+" d ON d.mechanism=p.mechanism OR (p.rule IS NULL AND d.ordinal<"+RECIPES.length
                +" AND d.grammar='"+RuleGrammarR24.VERSION+"' AND d.syntax=s.program)";
    static void onTerminal(SQLiteDatabase db,ResearchTaskQueueR967.Lease lease,String reason,long now){
        require(db.inTransaction(),"R24_TERMINAL_TX");
        String cause=DevelopmentFeatureRepairR78.coverageCode(reason);
        if(cause.isEmpty()||!"TRAIN_CANDIDATE".equals(lease.kind)||!present(db))return;
        // A missing-feature verdict follows the exact queue CAS, never a text
        // match on a generic error, time limit, retry, or old candidate label.
        db.execSQL("INSERT INTO "+REQUEST+"(artifact,cause,work,task,mechanism,question,created)"
                +" SELECT NULL,?,w.work_id,w.task_id,d.mechanism,d.question,? FROM "+ResearchTaskQueueR967.TABLE+" q"
                +" JOIN "+FORM+" f ON f.protocol=q.stream_seq AND f.input_hash=q.input_hash AND f.candidate=q.candidate_id"
                +" JOIN "+WORK+" w ON w.task_id=q.task_id AND w.state='REGISTERED' AND w.ast_hash=f.ast"
                +" AND w.action_id=q.authority_ref"+OWNED
                +" JOIN r952_candidate c ON c.candidate_id=f.candidate AND c.structural_hash=f.ast AND c.state='QUARANTINED'"
                +" WHERE q.task_id=? AND q.status='FAILED_TERMINAL' AND q.last_error=? AND q.generation=?"
                +" AND f.role='DEVELOPMENT' AND NOT EXISTS(SELECT 1 FROM "+TRACE+" t WHERE t.protocol=f.protocol)"
                +" AND NOT EXISTS(SELECT 1 FROM "+REQUEST+" r WHERE r.task=q.task_id AND r.artifact IS NULL AND r.cause=?)",
                new Object[]{cause,now,lease.id,reason,lease.generation,cause});
    }
    static void request(SQLiteDatabase db,String artifact,String cause,long now){
        require(db.inTransaction(),"R24_SIGNAL_TX");
        if(!present(db))return;
        boolean loss=cause.equals("PARETO_DOMINATED");
        require(loss||cause.equals("REPEATED_ACTIONS")||cause.equals("CONSTANT_ACTION"),"R24_SIGNAL_CAUSE");
        db.execSQL("INSERT INTO "+REQUEST+"(artifact,cause,work,task,mechanism,question,created)"
                +" SELECT t.artifact,?,w.work_id,w.task_id,d.mechanism,d.question,? FROM "+TRACE+" t"
                +" JOIN "+FORM+" f ON t.protocol=f.protocol AND t.role=f.role"
                +" JOIN "+WORK+" w ON w.ast_hash=f.ast AND w.state='REGISTERED' AND w.task_id IS NOT NULL"
                +OWNED
                +" WHERE t.artifact=? AND "+(loss?"EXISTS(SELECT 1 FROM "+DevelopmentScreenR24.LOSS+" l WHERE l.loser=t.artifact)"
                        :"t.result=?")+" AND NOT EXISTS(SELECT 1 FROM "+REQUEST+" r WHERE r.artifact=t.artifact AND r.cause=?)",
                loss?new Object[]{cause,now,artifact,cause}:new Object[]{cause,now,artifact,cause,cause});
    }
    static boolean installed(SQLiteDatabase db){
        return number(db,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN('"+REQUEST+"','"+RECEIPT+"')")==2;
    }
    private static boolean present(SQLiteDatabase db){
        return number(db,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN('"+REQUEST+"','"+RECEIPT+
                "','"+WORK+"','"+FORM+"','"+TRACE+"')")==5;
    }
    static final class Pending {
        final long id;final String question,cause,family;
        Pending(long n,String q,String c,String f){id=n;question=q;cause=c;family=f;}
        String preferred(){
            if(id==0)return "";
            if(!DevelopmentFeatureRepairR78.coverageCode(cause).isEmpty())return "SATURATING_SUM";
            if(cause.equals("REPEATED_ACTIONS"))return "COMPETITION";
            if(cause.equals("CONSTANT_ACTION")){
                // Constant products may have a dead input. Keep one expert
                // visible through a smooth gate instead of multiplying raw scores.
                if("COACTIVATION".equals(family))return "GATED_EXPERT";
                // Constant pooled levels discard changes in disagreement.
                if("POOL".equals(family))return "DISAGREEMENT_GATE";
                // Preserve order information when a fixed difference saturates.
                return "SWITCH";
            }
            return "GATED_EXPERT";
        }
    }
    static Pending next(SQLiteDatabase db){
        // Strict FIFO. No OFFSET proportional to the age of the installation.
        try(Cursor c=db.rawQuery("SELECT r.id,r.question,r.cause,d.family FROM "+REQUEST+" r LEFT JOIN "+DESIGN+
                " d ON d.mechanism=r.mechanism WHERE r.id>coalesce((SELECT max(id) FROM "+RECEIPT+"),0) ORDER BY r.id LIMIT 1",null)){
            return c.moveToFirst()?new Pending(c.getLong(0),c.getString(1),c.getString(2),c.getString(3)):new Pending(0,"","","");
        }
    }
    static void consume(SQLiteDatabase db,Proposal p,long now){
        if(p.redirect==0)return;
        Pending pending=next(db);
        require(pending.id==p.redirect&&!pending.question.equals(p.design.question),"R24_REDIRECT_STALE");
        db.execSQL("INSERT INTO "+RECEIPT+" VALUES(?,?,?,?,?,?)",
                new Object[]{pending.id,p.design.mechanism,p.variant,p.program.id,now,p.withoutSignal});
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!present(db))return;
        out.put("ruleRedirects",TrainingEvidenceR24.rows(db,"SELECT r.id,r.artifact,r.cause,r.task,r.work,r.mechanism,"
                +"r.question,u.without_signal,u.mechanism AS next_mechanism,u.rule AS next_rule,u.variant,u.at_ms AS next_applied,"
                +"w.work_id AS next_work,w.state AS next_state,w.reason AS next_reason,w.task_id AS next_task,"
                +"t.artifact AS next_fit,t.result AS next_behavior FROM "+REQUEST+" r LEFT JOIN "+RECEIPT+" u ON u.id=r.id"
                +" LEFT JOIN "+WORK+" w ON w.rule=u.rule LEFT JOIN "+FORM+" f ON w.ast_hash=f.ast AND f.role='DEVELOPMENT'"
                +" LEFT JOIN "+TRACE+" t ON t.protocol=f.protocol ORDER BY r.id DESC,w.updated DESC LIMIT 32"));
    }
}
