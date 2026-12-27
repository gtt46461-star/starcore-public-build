package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbHelper;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.TrainingCodeIdentityR964;
import com.ethk3.novaonepro.DrawDependencyInputCP12;
import java.io.File;
import java.util.StringJoiner;
import org.junit.Test;
import static org.junit.Assert.*;

public final class SealedWindow35Test {
    static final long FIRST=TargetIssueResolver.sequenceOrdinalSU1("202612251001"),LAST=FIRST+1439;
    static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;

    private static long terminal(SQLiteDatabase db)throws Exception{
        var m=SealedPlannerSU1.class.getDeclaredMethod("terminalCount",SQLiteDatabase.class,long.class,long.class);
        m.setAccessible(true);
        return (Long)m.invoke(null,db,FIRST,LAST);
    }
    private static void seed(SQLiteDatabase db){
        db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,status TEXT,settlement_hash TEXT,completed_at INTEGER)");
        db.execSQL("WITH RECURSIVE rows(n) AS (VALUES(0) UNION ALL SELECT n+1 FROM rows WHERE n<1439) "+
                "INSERT INTO "+TASK+" SELECT CASE WHEN n<440 THEN '20261225'||printf('%04d',n+1001) "+
                "ELSE '20261226'||printf('%04d',n-439) END,'COMPLETED',printf('%064x',n),4000+n FROM rows");
    }
    @Test public void aCompletedButImpossibleIssueCannotStandInForAGap()throws Exception{
        File f=File.createTempFile("sealed35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                seed(db);
                assertEquals("202612261000",TargetIssueResolver.fromSequenceOrdinalSU1(LAST));
                assertEquals(1440,terminal(db));
                db.execSQL("UPDATE "+TASK+" SET target_issue='202612251441' WHERE target_issue='202612260001'");
                assertNotEquals("invalid extra period replaced a calendar row",1440,terminal(db));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                for(String issue:new String[]{"202612260000","2026122514x0","20261225144 ","2026122514401"}){
                    db.beginTransaction();
                    try{
                        db.execSQL("UPDATE "+TASK+" SET target_issue=? WHERE target_issue='202612251441'",new Object[]{issue});
                        assertNotEquals(issue,1440,terminal(db));
                    }finally{db.endTransaction();}
                }
                db.execSQL("UPDATE "+TASK+" SET target_issue='202612260001',status='WAITING' WHERE target_issue='202612251441'");
                assertEquals(1439,terminal(db));
                db.execSQL("UPDATE "+TASK+" SET status='COMPLETED' WHERE target_issue='202612260001'");
                assertEquals(1440,terminal(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    private static void plan(SQLiteDatabase db){
        seed(db);
        db.execSQL("ALTER TABLE "+TASK+" ADD COLUMN draw_issue TEXT");
        db.execSQL("ALTER TABLE "+TASK+" ADD COLUMN draw_hash TEXT");
        db.execSQL("UPDATE "+TASK+" SET draw_issue=target_issue,draw_hash=printf('%064x',completed_at)");
        db.execSQL("CREATE TABLE su1_sealed_plan(campaign_id TEXT,strategy_id TEXT,dev_first INT,dev_last INT,"+
                "val_first INT,val_last INT,first_sequence INT,last_sequence INT,selected_at INT)");
        db.execSQL("CREATE TABLE su1_runtime_program(strategy_id TEXT,kernel_hash TEXT)");
        db.execSQL("CREATE TABLE su1_sealed_cancelled(campaign_id TEXT)");
        db.execSQL("CREATE TABLE su1_sealed_result(plan_campaign TEXT)");
        db.execSQL("CREATE TABLE su1_live_target(sequence_ordinal INTEGER PRIMARY KEY,target_issue TEXT,"+
                "target_open_time INTEGER,completed_at INTEGER,legacy_settlement_hash TEXT)");
        db.execSQL("CREATE TABLE su1_live_shadow(strategy_id TEXT,sequence_ordinal INTEGER,hit INTEGER,"+
                "captured_at INTEGER,target_open_time INTEGER,settled_at INTEGER,position INTEGER,number_mask INTEGER,"+
                "PRIMARY KEY(strategy_id,sequence_ordinal))");
        db.execSQL("CREATE TABLE su1_live_attempt(strategy_id TEXT,sequence_ordinal INTEGER,created_at INTEGER,"+
                "outcome TEXT,PRIMARY KEY(strategy_id,sequence_ordinal))");
        String format="(issue TEXT PRIMARY KEY,open_time INT,first_seen_at INT,dirty INT,draw_hash_v2 TEXT,"+
                "n1 INT,n2 INT,n3 INT,n4 INT,n5 INT,n6 INT,n7 INT,n8 INT,n9 INT,n10 INT)";
        db.execSQL("CREATE TABLE draws"+format);
        db.execSQL("CREATE TABLE "+DrawDependencyInputCP12.TABLE+format);
        db.execSQL("INSERT INTO su1_runtime_program VALUES('s',?)",new Object[]{TrainingCodeIdentityR964.SHA256});
        db.execSQL("INSERT INTO su1_sealed_plan VALUES('c','s',1,3,4,6,?,?,1000)",new Object[]{FIRST,LAST});
        db.execSQL("INSERT INTO su1_live_target SELECT ?+completed_at-4000,target_issue,completed_at-50,"+
                "completed_at,settlement_hash FROM "+TASK,new Object[]{FIRST});
        db.execSQL("INSERT INTO su1_live_shadow SELECT 's',sequence_ordinal,sequence_ordinal%2,"+
                "target_open_time-20,target_open_time,completed_at,3,7 FROM su1_live_target");
        db.execSQL("INSERT INTO su1_live_attempt SELECT strategy_id,sequence_ordinal,captured_at,'FROZEN' FROM su1_live_shadow");
        db.execSQL("INSERT INTO draws SELECT target_issue,target_open_time,completed_at-10,0,printf('%064x',completed_at),"+
                "1,2,4-sequence_ordinal%2,3+sequence_ordinal%2,5,6,7,8,9,10 FROM su1_live_target");
    }

    @Test public void fullOrderedProofReopensAndRefusesRacedOrReplacedRows()throws Exception{
        File f=File.createTempFile("sealed-proof35",".db");
        String suffix=" WHERE sequence_ordinal="+(FIRST+440);
        String issue=" WHERE target_issue='202612260001'",draw=" WHERE issue='202612260001'";
        String[] r;
        SealedPlannerSU1.Window proof;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                plan(db);
                r=SealedPlannerSU1.nextPlan(db);
                assertNotNull(r);
                proof=SealedPlannerSU1.frozenRows(db,r);
                assertNotNull(proof);
                StringJoiner rows=new StringJoiner("|");
                for(int i=0;i<1440;i++)rows.add((FIRST+i)+":"+(FIRST+i)%2+":"+(3930+i)+":3:7");
                assertEquals(rows.toString(),proof.rows);
                assertEquals(1440,proof.receipts.split("[|]").length);
                try{SealedPlannerSU1.unchanged(db,r,proof);fail("writer required");}
                catch(IllegalStateException expected){assertEquals("SU1_SEALED_WRITER_REQUIRED",expected.getMessage());}
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                for(String sql:new String[]{
                        "UPDATE su1_live_shadow SET hit=NULL"+suffix,
                        "UPDATE su1_live_shadow SET hit=1-hit"+suffix,
                        "UPDATE su1_live_shadow SET captured_at=999"+suffix,
                        "DELETE FROM su1_live_shadow"+suffix,
                        "DELETE FROM su1_live_attempt"+suffix,
                        "UPDATE su1_live_attempt SET outcome='GATE_SKIP'"+suffix,
                        "UPDATE su1_live_target SET legacy_settlement_hash='forged'"+suffix,
                        "UPDATE su1_live_target SET target_issue='202612251440'"+suffix,
                        "UPDATE su1_live_shadow SET settled_at=settled_at+1"+suffix,
                        "UPDATE draws SET dirty=1"+draw,
                        "UPDATE draws SET first_seen_at=open_time-20"+draw,
                        "UPDATE draws SET draw_hash_v2='foreign'"+draw,
                        "UPDATE draws SET n3=7-n3"+draw,
                        "UPDATE "+TASK+" SET status='RETRY_WAIT'"+issue,
                        "UPDATE "+TASK+" SET draw_issue='202612251440'"+issue,
                        "UPDATE "+TASK+" SET settlement_hash='wrong'"+issue,
                        "DELETE FROM "+TASK+issue,
                        "UPDATE su1_sealed_plan SET last_sequence=last_sequence-1",
                        "UPDATE su1_sealed_plan SET selected_at=1001",
                        "UPDATE su1_runtime_program SET kernel_hash='another'",
                        "INSERT INTO su1_sealed_cancelled VALUES('c')",
                        "INSERT INTO su1_sealed_result VALUES('c')"}){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql);
                        assertFalse(sql,SealedPlannerSU1.unchanged(db,r,proof));
                    }finally{db.endTransaction();}
                }
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+TASK+" SET settlement_hash=printf('%064x',50000)"+issue);
                    db.execSQL("UPDATE su1_live_target SET legacy_settlement_hash=printf('%064x',50000)"+suffix);
                    assertFalse(SealedPlannerSU1.unchanged(db,r,proof));
                }finally{db.endTransaction();}
                db.beginTransaction();
                try{
                    db.execSQL("DELETE FROM su1_live_shadow"+suffix);
                    db.execSQL("UPDATE su1_live_attempt SET outcome='GATE_SKIP'"+suffix);
                    var skip=SealedPlannerSU1.frozenRows(db,r);
                    assertNotNull(skip);
                    assertEquals(1439,skip.rows.split("[|]").length);
                    assertFalse(SealedPlannerSU1.unchanged(db,r,proof));
                }finally{db.endTransaction();}
                db.beginTransaction();
                try{
                    db.execSQL("INSERT INTO "+DrawDependencyInputCP12.TABLE+" SELECT * FROM draws"+draw);
                    db.execSQL("DELETE FROM draws"+draw);
                    assertTrue(SealedPlannerSU1.unchanged(db,r,proof));
                    db.execSQL("INSERT INTO su1_sealed_result VALUES('c')");
                    assertFalse(SealedPlannerSU1.unchanged(db,r,proof));
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertNull(SealedPlannerSU1.nextPlan(db));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
