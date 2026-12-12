package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.*;
import static com.ethk3.novaonepro.r952.RuleDirectorR24.hash;

/** A separate discovery cursor, under the original IMPORT lease. A design
 * or an operator probe carries no training, future or qualification credit. */
public final class RuleSearchR24 {
    public static final String STEP="R24_RULE_SEARCH_1";
    static final String DESIGN="r24_rule_design",ATTEMPT="r24_rule_candidate",PROGRESS="r24_rule_progress",
            PROGRAM="r24_rule_operator",EDGE="r24_rule_edges";
    private RuleSearchR24(){}
    private static final String[] TABLES={DESIGN,ATTEMPT,PROGRESS,PROGRAM,EDGE};
    private static final String[] DDL={
        "CREATE TABLE IF NOT EXISTS "+DESIGN+"(mechanism TEXT PRIMARY KEY,question TEXT NOT NULL,description TEXT NOT NULL,"
            +"family TEXT NOT NULL,hypothesis TEXT NOT NULL,control TEXT NOT NULL,falsifier TEXT NOT NULL,objective TEXT NOT NULL,"
            +"syntax TEXT NOT NULL,grammar TEXT NOT NULL,ordinal INTEGER NOT NULL,UNIQUE(grammar,ordinal))",
        "CREATE TABLE IF NOT EXISTS "+PROGRESS+"(mechanism TEXT PRIMARY KEY,next_variant INTEGER NOT NULL DEFAULT 0,"
            +"served INTEGER NOT NULL DEFAULT 0,accepted INTEGER NOT NULL DEFAULT 0,last_reason TEXT NOT NULL DEFAULT '',"
            +"next_due INTEGER NOT NULL DEFAULT 0,failures INTEGER NOT NULL DEFAULT 0,"
            +"CHECK(next_variant>=0 AND served>=0 AND accepted>=0 AND accepted<=next_variant))",
        "CREATE TABLE IF NOT EXISTS "+ATTEMPT+"(mechanism TEXT NOT NULL,variant INTEGER NOT NULL,proposed TEXT NOT NULL,"
            +"program TEXT NOT NULL,prior TEXT NOT NULL,witness TEXT NOT NULL,result TEXT NOT NULL,at_ms INTEGER NOT NULL,"
            +"PRIMARY KEY(mechanism,variant))",
        "CREATE TABLE IF NOT EXISTS "+PROGRAM+"(rule TEXT PRIMARY KEY,program TEXT NOT NULL,mechanism TEXT NOT NULL,"
            +"variant INTEGER NOT NULL,witness TEXT UNIQUE NOT NULL,created INTEGER NOT NULL,UNIQUE(mechanism,variant))",
        "CREATE TABLE IF NOT EXISTS "+EDGE+"(work TEXT PRIMARY KEY,rule TEXT NOT NULL,first_seed TEXT NOT NULL,"
            +"second_seed TEXT NOT NULL,structure TEXT NOT NULL,parameters TEXT NOT NULL,original TEXT NOT NULL,"
            +"outcome TEXT NOT NULL,created INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS r24_rule_priority ON "+PROGRESS+"(next_due,served)",
        "CREATE INDEX IF NOT EXISTS r24_rule_edge_shape ON "+EDGE+"(structure,parameters)",
        "CREATE UNIQUE INDEX IF NOT EXISTS r24_rule_first ON "+EDGE+"(parameters) WHERE outcome='COMPILED'"
    };
    public static void install(SQLiteDatabase db){
        for(String sql:DDL)db.execSQL(sql);
        for(String table:TABLES){
            if(table.equals(PROGRESS))continue;
            String pk=table.equals(PROGRAM)?"rule":table.equals(EDGE)?"work":"mechanism";
            String variant=table.equals(ATTEMPT)?" AND variant=NEW.variant":"";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_insert_guard BEFORE INSERT ON "+table
                    +" WHEN EXISTS(SELECT 1 FROM "+table+" WHERE "+pk+"=NEW."+pk+variant+")"
                    +" BEGIN SELECT RAISE(ABORT,'R24_REPLACEMENT'); END");
            for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_"+op
                    +" BEFORE "+op+" ON "+table+" BEGIN SELECT RAISE(ABORT,'R24_IMMUTABLE_SEARCH'); END");
        }
        for(int i=0;i<DESIGNS.length;i++){
            Design d=DESIGNS[i];
            db.execSQL("INSERT INTO "+DESIGN+" SELECT ?,?,?,?,?,?,?,?,?,?,? WHERE NOT EXISTS"
                    +"(SELECT 1 FROM "+DESIGN+" WHERE mechanism=?)",new Object[]{d.mechanism,d.question,d.description,
                      d.family,d.hypothesis,CONTROL,FAIL,OBJECTIVE,d.skeleton,VERSION,i,d.mechanism});
            db.execSQL("INSERT OR IGNORE INTO "+PROGRESS+"(mechanism) VALUES(?)",new Object[]{d.mechanism});
        }
        require(installed(db),"R24_GRAMMAR_MIGRATION");
    }
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN(?,?,?,?,?)",TABLES)){
            if(!c.moveToFirst()||c.getInt(0)!=TABLES.length)return false;
        }
        int i=0;
        try(Cursor c=db.rawQuery("SELECT d.mechanism,d.description,d.question,d.syntax,d.ordinal FROM "+DESIGN
                +" d JOIN "+PROGRESS+" p USING(mechanism) WHERE d.grammar=? ORDER BY d.ordinal",new String[]{VERSION})){
            while(c.moveToNext()){
                if(i>=DESIGNS.length||c.getInt(4)!=i)return false;
                Design d=DESIGNS[i++];
                if(!d.mechanism.equals(c.getString(0))||!d.description.equals(c.getString(1))
                        ||!d.question.equals(c.getString(2))||!d.skeleton.equals(c.getString(3)))return false;
            }
        }
        return i==DESIGNS.length;
    }
    private static final String SELECT_DESIGN="SELECT d.ordinal,p.mechanism,p.next_variant,p.served,p.failures,d.description"
            +" FROM "+PROGRESS+" p JOIN "+DESIGN+" d USING(mechanism) WHERE d.grammar=? AND p.next_due<=?"
            +" ORDER BY p.served,d.ordinal LIMIT 1";
    static final class Proposal {
        final Design design;
        final RuleProgramR24 program;
        final String witness,refusal;
        final long variant,served;
        final int failures;
        Proposal(Design d,long v,long turn,int bad){
            design=d;variant=v;served=turn;failures=bad;
            RuleProgramR24 p=null;String proof="",reason="";
            try{p=expand(d,v);proof=witness(p);}
            catch(IllegalArgumentException invalid){reason=invalid.getMessage();}
            program=p;witness=proof;refusal=reason;
        }
    }
    /** Read and execute the numerical sanity probe outside the writer. */
    static Proposal prepare(SQLiteDatabase db,long now){
        require(!db.inTransaction(),"R24_SYNTHESIS_UNDER_WRITER");
        int ordinal,failures;long variant,turn;
        try(Cursor c=db.rawQuery(SELECT_DESIGN,new String[]{VERSION,""+now})){
            if(!c.moveToFirst())return null;
            ordinal=c.getInt(0);variant=c.getLong(2);turn=c.getLong(3);failures=c.getInt(4);
            require(ordinal>=0&&ordinal<DESIGNS.length&&DESIGNS[ordinal].mechanism.equals(c.getString(1))
                    &&DESIGNS[ordinal].description.equals(c.getString(5)),"R24_PROGRAM_IDENTITY");
        }
        return new Proposal(DESIGNS[ordinal],variant,turn,failures);
    }
    /** Stable scheduling. Discovery is quicker on cold start, then adds at
     * most ten position streams per 16 visits. Existing streams retain a turn. */
    static boolean scheduled(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT pulse+1,revision,dispatch FROM "+WHEEL+" WHERE singleton=1",null)){
            if(!c.moveToFirst()||c.getLong(0)%4!=0||c.getInt(1)<RECIPES.length)return false;
            return c.getLong(0)%64==0||number(db,"SELECT count(*) FROM "+PROGRAM+" WHERE variant=0")<DESIGNS.length;
        }
    }
    static boolean canExpand(SQLiteDatabase db,long wall){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+INDEX+" WHERE ordinal>=2 LIMIT 1",null)){
            if(!c.moveToFirst())return false;
        }
        try(Cursor c=db.rawQuery(SELECT_DESIGN,new String[]{VERSION,""+wall})){return c.moveToFirst();}
    }
    /** A stale writer loses the compare-and-set and cannot advance the search
     * or take a second discovery credit. An existing witness retains its edge. */
    static String commit(SQLiteDatabase db,Proposal p,long now){
        require(db.inTransaction(),"R24_SYNTHESIS_TX");
        Design d=p.design;
        String chosen=p.program==null?"":p.program.id,prior="",result=p.refusal;
        String expression=p.program==null?"":p.program.program;
        if(result.isEmpty()){
            try(Cursor c=db.rawQuery("SELECT rule,program,witness FROM "+PROGRAM+" WHERE rule=? OR witness=?",
                    new String[]{chosen,p.witness})){
                if(c.moveToFirst()){
                    prior=c.getString(0);
                    if(prior.equals(chosen)){
                        require(new RuleProgramR24(c.getString(1)).id.equals(chosen)
                                &&p.witness.equals(c.getString(2)),"R24_OPERATOR_HASH_CONFLICT");
                        result="SAME_EXPRESSION";
                    }else result="SAME_OPERATOR_PROBE";
                    require(!c.moveToNext(),"R24_PROGRAM_EDGE_CONFLICT");
                }
            }
        }
        boolean accepted=result.isEmpty();
        if(accepted)result="OPERATOR_READY";
        long served=number(db,"SELECT coalesce(max(served),0) FROM "+PROGRESS)+1;
        long due=accepted?0:now+Math.min(60000L,250L<<Math.min(8,p.failures));
        db.execSQL("UPDATE "+PROGRESS+" SET next_variant=next_variant+1,served=?,accepted=accepted+?,"
                +"last_reason=?,next_due=?,failures=? WHERE mechanism=? AND next_variant=? AND served=? AND next_due<=?",
                new Object[]{served,accepted?1:0,result,due,accepted?0:Math.min(63,p.failures+1),
                        d.mechanism,p.variant,p.served,now});
        if(number(db,"SELECT changes()")!=1)return "STALE_SELECTION";
        db.execSQL("INSERT INTO "+ATTEMPT+" VALUES(?,?,?,?,?,?,?,?)",
                new Object[]{d.mechanism,p.variant,chosen,expression,prior,p.witness,result,now});
        if(accepted){
            db.execSQL("INSERT INTO "+PROGRAM+" VALUES(?,?,?,?,?,?)",new Object[]{chosen,expression,d.mechanism,p.variant,p.witness,now});
            appendRule(db,p.program,now);
            try(Cursor c=db.rawQuery("SELECT position,program FROM "+STREAM+" WHERE rule=? ORDER BY position",new String[]{chosen})){
                for(int i=1;i<=10;i++)require(c.moveToNext()&&c.getInt(0)==i&&
                        new RuleProgramR24(c.getString(1)).id.equals(chosen),"R24_STREAM_MISSING");
                require(!c.moveToNext(),"R24_STREAM_EXTRA");
            }
        }
        return result;
    }
}
