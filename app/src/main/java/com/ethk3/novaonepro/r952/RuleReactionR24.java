package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Map;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.RuleSearchR24.*;
import static com.ethk3.novaonepro.r952.CreationLedgerR24.*;

/** A development failure consumes a search turn in another idea. Attribution
 * requires the exact original AST, its work, design, task and optimizer tape.
 * This ledger can redirect attempts. It cannot move live weights or a gate. */
public final class RuleReactionR24 {
    public static final String STEP="R24_RULE_REACTION_1";
    static final String REQUEST="r24_rule_redirect",RECEIPT="r24_rule_redirect_use";
    private RuleReactionR24(){}
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+REQUEST+"(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                +"artifact TEXT NOT NULL,cause TEXT NOT NULL,work TEXT NOT NULL,task TEXT NOT NULL,"
                +"mechanism TEXT NOT NULL,question TEXT NOT NULL,created INTEGER NOT NULL,"
                +"UNIQUE(artifact,cause))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RECEIPT+"(id INTEGER PRIMARY KEY,mechanism TEXT NOT NULL,"
                +"variant INTEGER NOT NULL,rule TEXT UNIQUE NOT NULL,at_ms INTEGER NOT NULL)");
        for(String t:new String[]{REQUEST,RECEIPT}){
            String collision=t.equals(REQUEST)?"artifact=NEW.artifact AND cause=NEW.cause":"rule=NEW.rule";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+"_insert_guard BEFORE INSERT ON "+t+" WHEN EXISTS(SELECT 1 FROM "
                    +t+" WHERE id=NEW.id OR "+collision+") BEGIN SELECT RAISE(ABORT,'R24_NO_FEEDBACK_REPLACE'); END");
            for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+'_'+op
                    +" BEFORE "+op+" ON "+t+" BEGIN SELECT RAISE(ABORT,'R24_NO_FEEDBACK_REWRITE'); END");
        }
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
                +" JOIN "+EDGE+" e ON e.work=w.work_id AND e.rule=w.rule AND e.parameters=f.parameters AND e.outcome='COMPILED'"
                +" JOIN "+STREAM+" s ON s.rule=w.rule AND s.position=w.position LEFT JOIN "+PROGRAM+" p ON w.rule=p.rule"
                +" JOIN "+DESIGN+" d ON d.mechanism=p.mechanism OR (p.rule IS NULL AND d.ordinal<"+RECIPES.length
                +" AND d.grammar='"+RuleGrammarR24.VERSION+"' AND d.syntax=s.program)"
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
        final long id;final String question;
        Pending(long n,String q){id=n;question=q;}
    }
    static Pending next(SQLiteDatabase db){
        // Strict FIFO. No OFFSET proportional to the age of the installation.
        try(Cursor c=db.rawQuery("SELECT id,question FROM "+REQUEST+
                " WHERE id>coalesce((SELECT max(id) FROM "+RECEIPT+"),0) ORDER BY id LIMIT 1",null)){
            return c.moveToFirst()?new Pending(c.getLong(0),c.getString(1)):new Pending(0,"");
        }
    }
    static void consume(SQLiteDatabase db,Proposal p,long now){
        if(p.redirect==0)return;
        Pending pending=next(db);
        require(pending.id==p.redirect&&!pending.question.equals(p.design.question),"R24_REDIRECT_STALE");
        db.execSQL("INSERT INTO "+RECEIPT+" VALUES(?,?,?,?,?)",
                new Object[]{pending.id,p.design.mechanism,p.variant,p.program.id,now});
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!present(db))return;
        out.put("ruleRedirects",TrainingEvidenceR24.rows(db,"SELECT r.id,r.artifact,r.cause,r.task,r.work,r.mechanism,"
                +"r.question,u.mechanism AS next_mechanism,u.rule AS next_rule,u.variant,u.at_ms AS next_applied,"
                +"w.work_id AS next_work,w.state AS next_state,w.reason AS next_reason,w.task_id AS next_task,"
                +"t.artifact AS next_fit,t.result AS next_behavior FROM "+REQUEST+" r LEFT JOIN "+RECEIPT+" u ON u.id=r.id"
                +" LEFT JOIN "+WORK+" w ON w.rule=u.rule LEFT JOIN "+FORM+" f ON w.ast_hash=f.ast AND f.role='DEVELOPMENT'"
                +" LEFT JOIN "+TRACE+" t ON t.protocol=f.protocol ORDER BY r.id DESC,w.updated DESC LIMIT 32"));
    }
}
