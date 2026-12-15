package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;

public class Su1ParentClaimR24AndroidTest {
    static SQLiteDatabase world(boolean structural){
        var db=SQLiteDatabase.create(null);
        db.execSQL("CREATE TABLE su1_runtime_program(strategy_id TEXT PRIMARY KEY,parent_id)");
        db.execSQL("CREATE TABLE su1_strategy_version(strategy_id TEXT PRIMARY KEY,strategy_role)");
        db.execSQL("CREATE TABLE su1_lineage(parent_strategy_id,child_strategy_id)");
        db.execSQL("CREATE TABLE su1_calibration_attempt(calibrated_strategy,source_strategy)");
        db.execSQL("CREATE TABLE su1_eval_cohort(cohort_id TEXT PRIMARY KEY,strategy_id,parent_strategy_id,"+
                "claim_kind,evidence_role,family_root_hash,first_issue,planned_opportunities,registered_sequence,look_schedule_json)");
        db.execSQL("CREATE TABLE su1_evidence_look(evidence_hash TEXT PRIMARY KEY,cohort_id,source_chain_hash,metrics_json,result_state)");
        db.execSQL("INSERT INTO su1_runtime_program VALUES('frozen',?)",new Object[]{structural?"ancestor":null});
        for(String id:new String[]{"source","ancestor","frozen"})
            db.execSQL("INSERT INTO su1_strategy_version VALUES(?,'CANDIDATE')",new Object[]{id});
        db.execSQL("INSERT INTO su1_lineage VALUES('source','frozen')");
        if(structural)db.execSQL("INSERT INTO su1_lineage VALUES('ancestor','frozen')");
        db.execSQL("INSERT INTO su1_calibration_attempt VALUES('frozen','source')");
        db.execSQL("INSERT INTO su1_eval_cohort VALUES('c','frozen','nullBase','VS_NULL_BASELINE','CONFIRM',"+
                "'family','202611050001',4096,72,'[4096]')");
        db.execSQL("INSERT INTO su1_evidence_look VALUES('b','c','source1','{}','PASS')");
        return db;
    }
    static void claim(SQLiteDatabase db,String parent){
        db.execSQL("INSERT INTO su1_eval_cohort SELECT 'pc',strategy_id,?,'PARENT_CHILD',evidence_role,family_root_hash,"+
                "first_issue,planned_opportunities,registered_sequence,look_schedule_json FROM su1_eval_cohort WHERE cohort_id='c'",
                new Object[]{parent});
        db.execSQL("INSERT INTO su1_evidence_look VALUES('p','pc','source2','{}','PASS')");
    }
    static boolean ready(SQLiteDatabase db){
        return StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_eval_cohort c JOIN su1_runtime_program k "+
                "ON k.strategy_id=c.strategy_id WHERE c.claim_kind='VS_NULL_BASELINE'"+Su1ParentClaimR24.ELIGIBLE);
    }
    static Su1ParentClaimR24.Claim get(SQLiteDatabase db){
        return Su1ParentClaimR24.resolve(db,"frozen","b","family");
    }
    @Test public void oldRootCalibrationNeverSubstitutesBaselineForParent(){
        try(var db=world(false)){
            assertEquals("source",Su1ParentClaimR24.declared(db,"frozen"));
            assertFalse(ready(db));assertNull(get(db));
            claim(db,"source");assertTrue(ready(db));assertEquals("p",get(db).evidence);
            assertFalse(Su1ParentClaimR24.bound(db,"frozen","b","family","b","source1"));
            assertFalse(Su1ParentClaimR24.bound(db,"frozen","b","family","p","source1"));
            assertTrue(Su1ParentClaimR24.bound(db,"frozen","b","family","p","source2"));
            db.execSQL("DELETE FROM su1_lineage");
            assertNull(get(db));
        }
    }
    @Test public void parentIsChosenBeforeTheLook(){
        try(var db=world(true)){
            assertEquals("ancestor",Su1ParentClaimR24.declared(db,"frozen"));
            claim(db,"source");assertFalse(ready(db));assertNull(get(db));
            db.execSQL("UPDATE su1_eval_cohort SET parent_strategy_id='ancestor' WHERE cohort_id='pc'");
            assertTrue(ready(db));assertNotNull(get(db));
            db.execSQL("INSERT INTO su1_evidence_look VALUES('p2','pc','source3','{}','PASS')");
            assertNull(get(db));
        }
    }
    @Test public void changingOneCalendarFieldOrTheRoleIsNotImprovement(){
        try(var db=world(true)){
            claim(db,"ancestor");assertNotNull(get(db));
            for(String drift:new String[]{"registered_sequence=73","first_issue='202611050002'","planned_opportunities=4095",
                    "evidence_role='RESEARCH_FUTURE'","family_root_hash='other'","strategy_id='source'",
                    "look_schedule_json='[512]'","claim_kind='NULL_CONTROL'"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE su1_eval_cohort SET "+drift+" WHERE cohort_id='pc'");
                    assertFalse(drift,ready(db));assertNull(drift,get(db));
                }finally{db.endTransaction();}
            }
            db.execSQL("UPDATE su1_evidence_look SET result_state='FAIL' WHERE evidence_hash='p'");
            assertFalse(ready(db));assertNull(get(db));
        }
    }
}
