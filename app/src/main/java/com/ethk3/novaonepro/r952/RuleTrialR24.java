package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.Map;
import static com.ethk3.novaonepro.r952.RuleStreamR24.*;
import static com.ethk3.novaonepro.r952.RuleDirectorR24.checkSource;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.SeedRow;
import static com.ethk3.novaonepro.r952.RuleSearchR24.*;

/** Compile a new operator on a common, immutable pair before spending a
 * stream slot on it. A receipt on this pair is not a training result. */
final class RuleTrialR24 {
    static final String TRIAL="r24_rule_compile";
    final SeedRow first,second;
    final CandidateAstR952 ast;
    final GraphMeaningR24 meaning;
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TRIAL+"(rule TEXT PRIMARY KEY,mechanism TEXT NOT NULL,variant INTEGER NOT NULL,"
                +"first_seed TEXT NOT NULL,second_seed TEXT NOT NULL,position INTEGER NOT NULL,ast TEXT NOT NULL,"
                +"structure TEXT NOT NULL,parameters TEXT UNIQUE NOT NULL,nodes INTEGER NOT NULL,revision TEXT NOT NULL,"
                +"at_ms INTEGER NOT NULL,UNIQUE(mechanism,variant),CHECK(first_seed<>second_seed AND position BETWEEN 1 AND 10))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_trial_shapes ON "+TRIAL+"(mechanism,structure)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_trial_no_alias BEFORE INSERT ON "+TRIAL+
                " WHEN EXISTS(SELECT 1 FROM "+TRIAL+" WHERE rule=NEW.rule OR parameters=NEW.parameters OR"
                +" (mechanism=NEW.mechanism AND variant=NEW.variant)) BEGIN SELECT RAISE(ABORT,'R24_TRIAL_ALIAS'); END");
        for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TRIAL+"_"+op
                +" BEFORE "+op+" ON "+TRIAL+" BEGIN SELECT RAISE(ABORT,'R24_TRIAL_PERMANENT'); END");
    }
    private RuleTrialR24(SQLiteDatabase db,RuleProgramR24 program,SeedRow a,SeedRow b){
        first=a;second=b;
        ast=RuleDirectorR24.lower(db,program,a,b);
        meaning=new GraphMeaningR24(ast,ModernFamilyFactoryCP12.registered(db,ast));
        require(meaning.activeNodes>=3,"R24_EMPTY_RULE");
    }
    static RuleTrialR24 prepare(SQLiteDatabase db,RuleProgramR24 program){
        require(!db.inTransaction(),"R24_TRIAL_UNDER_WRITER");
        long a,b;int position;
        try(Cursor c=db.rawQuery("SELECT a.entry,b.entry,a.position FROM "+INDEX+" a JOIN "+INDEX+
                " b ON b.position=a.position AND b.ordinal=1 WHERE a.ordinal=2 ORDER BY a.position LIMIT 1",null)){
            if(!c.moveToFirst())return null;
            a=c.getLong(0);b=c.getLong(1);position=c.getInt(2);
        }
        return new RuleTrialR24(db,program,RuleDirectorR24.source(db,a,position),RuleDirectorR24.source(db,b,position));
    }
    String prior(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT rule FROM "+TRIAL+" WHERE parameters=?",new String[]{meaning.parameters})){
            return c.moveToFirst()?c.getString(0):"";
        }
    }
    void commit(SQLiteDatabase db,Proposal p,long at){
        require(db.inTransaction(),"R24_TRIAL_TX");
        checkSource(db,first);checkSource(db,second);
        db.execSQL("INSERT INTO "+TRIAL+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{p.program.id,p.design.mechanism,
                p.variant,first.hash,second.hash,ast.position,ast.structuralHash,meaning.structure,meaning.parameters,
                meaning.activeNodes,GraphMeaningR24.REVISION,at});
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(number(db,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name='"+TRIAL+"'")==0)return;
        out.put("operatorTrialScope","CP12_COMMON_INPUT_COMPILATION_ONLY");
        if(number(db,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name='r35_rule_boundary'")==1){
            out.put("operatorNumericalProbes",TrainingEvidenceR24.rows(db,
                "SELECT b.mechanism,b.variant,b.attempt,b.prior,b.protocol,b.points,b.mask_hash,b.values_hash,"
                +"b.prior_mask,b.prior_values,b.mask_changes,b.numeric_changes,b.max_relative,b.first_delta,"
                +"b.witness,b.compiled_structure,b.compiled_parameters,a.result,t.ast AS original_compile "
                +"FROM r35_rule_boundary b JOIN "+ATTEMPT+" a USING(mechanism,variant) "
                +"LEFT JOIN "+TRIAL+" t ON t.rule=b.prior "
                +"WHERE a.proposed=b.attempt AND b.result=a.result ORDER BY b.rowid DESC LIMIT 32"));
        }
        out.put("operatorTrials",TrainingEvidenceR24.rows(db,"SELECT d.family,d.question,t.mechanism,d.hypothesis,d.control,"
                +"d.falsifier,t.rule,t.variant,p.program,t.position,t.first_seed,t.second_seed,t.ast,t.structure,t.parameters,"
                +"t.nodes,t.revision FROM "+TRIAL+" t JOIN "+DESIGN+" d USING(mechanism) JOIN "+PROGRAM
                +" p ON p.rule=t.rule AND p.mechanism=t.mechanism ORDER BY t.rowid DESC LIMIT 32"));
    }
}
