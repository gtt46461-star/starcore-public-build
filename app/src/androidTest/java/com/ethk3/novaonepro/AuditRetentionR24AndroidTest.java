package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.ethk3.novaonepro.AuditRetentionR24.*;
import static com.ethk3.novaonepro.TradeHistoryR24AndroidTest.fixture;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class AuditRetentionR24AndroidTest {
    static final String cutoff="203012310900";
    static int eligible(SQLiteDatabase db,String table){
        var rule=RetentionTableRegistryCP12.require(table);
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table+" WHERE "+rule.eligibleSql,
                rule.args(cutoff,2100000000000L))){
            assertTrue(c.moveToFirst());return c.getInt(0);
        }
    }
    static void deps(SQLiteDatabase db){
        ExposureResultR24.ensure(db);ExposureSegmentsR24.ensure(db);
        for(String table:new String[]{"v57_settlement_task_r36(target_issue,status)",
                "v57_deferred_evidence_job(target_issue,status)","r952_research_outbox(target_issue,state)",
                "v57_research_input_pin_r967(source_issue,task_id)","v57_research_task_r967(task_id,status)",
                "research_certificate_r929(certificate_hash,state)","research_fixed_window_r932(candidate_key,first_issue,last_issue,state)",
                "research_certificate_revocation_r932(certificate_hash,reason,revoked_at)"})
            db.execSQL("CREATE TABLE IF NOT EXISTS "+table);
    }
    static void settle(SQLiteDatabase db,FrozenTradeR24 t,boolean win){
        Models.Draw d=new Models.Draw();d.issue=t.target;
        d.numbers=win?new int[]{2,1,3,4,5,6,7,8,9,10}:new int[]{4,2,3,1,5,6,7,8,9,10};
        long now=t.committed+50000;
        db.execSQL("UPDATE trades SET settled=1,settled_at=?,settle_time=?,hit=?,actual_number=?,result=?,pnl=? WHERE target_issue=?",
                new Object[]{now,now,win?1:0,d.getNumberAtPosition(t.position),win?"WIN":"MISS",
                        win?AppConfig.WIN_PNL_K3:AppConfig.MISS_PNL_K3,t.target});
        ExposureResultR24.record(db,t,d,now);
    }
    @Test public void rollbackAndRebindingNeverProduceASecondResult()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var t=fixture(db);
            assertFalse(installed(db));deps(db);
            assertTrue(installed(db));
            assertEquals(0,eligible(db,EXACT));assertEquals(0,eligible(db,CERT));
            db.beginTransaction();
            try{settle(db,t,true);assertEquals(1,eligible(db,EXACT));}
            finally{db.endTransaction();}
            assertEquals(0,eligible(db,EXACT));
            db.beginTransaction();
            try{settle(db,t,false);db.setTransactionSuccessful();}finally{db.endTransaction();}
            for(String sql:new String[]{"DELETE FROM "+RESULT,"UPDATE "+RESULT+" SET actual_number=10",
                    "INSERT OR REPLACE INTO "+RESULT+" SELECT * FROM "+RESULT}){
                try{db.execSQL(sql);fail(sql);}catch(android.database.sqlite.SQLiteException denied){
                    assertTrue(denied.getMessage(),denied.getMessage().contains("R24_RESULT_IMMUTABLE"));
                }
            }
            try(Cursor c=db.rawQuery("SELECT "+ExposureResultR24.COLUMNS+" FROM "+RESULT,null)){
                assertTrue(c.moveToFirst());var r=new ExposureResultR24(c);assertTrue(r.valid());
                assertEquals(0,r.hit);assertEquals(4,r.actual);assertEquals(AppConfig.MISS_PNL_K3,r.pnl,0);
                assertEquals(t.version,r.version);assertEquals(t.proof,r.proof);assertFalse(c.moveToNext());
            }
        }
    }
    @Test public void everyDependencyAndBothOwnerBooksMustReleaseInOrder()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var t=fixture(db);deps(db);
            db.beginTransaction();
            try{settle(db,t,true);db.setTransactionSuccessful();}finally{db.endTransaction();}
            long row;
            try(Cursor c=db.rawQuery("SELECT rowid FROM "+EXACT,null)){assertTrue(c.moveToFirst());row=c.getLong(0);}
            assertTrue(readable(db,row));assertEquals(1,eligible(db,EXACT));
            assertEquals(0,eligible(db,F05));assertEquals(0,eligible(db,CERT));
            db.execSQL("INSERT INTO v57_research_task_r967 VALUES(5,'RUNNING')");
            for(String sql:new String[]{"INSERT INTO v57_settlement_task_r36 VALUES(?,'PENDING')",
                    "INSERT INTO v57_deferred_evidence_job VALUES(?,'RETRY')",
                    "INSERT INTO r952_research_outbox VALUES(?,'READY')",
                    "INSERT INTO v57_research_input_pin_r967 VALUES(?,5)",
                    "INSERT INTO research_certificate_r929 VALUES('"+t.certificate+"','ACTIVE'||substr(?,1,0))",
                    "INSERT INTO research_fixed_window_r932 VALUES('algorithm:"+t.candidate+"',?,'203012310900','OPEN')",
                    "UPDATE trades SET hit=0 WHERE target_issue=?","DELETE FROM "+R974+" WHERE target_issue=?",
                    "UPDATE "+F05+" SET proof_hash='wrong' WHERE target_issue=?"}){
                db.beginTransaction();
                try{db.execSQL(sql,new Object[]{t.target});assertEquals(sql,0,eligible(db,EXACT));}
                finally{db.endTransaction();}
            }
            db.beginTransaction();
            try{db.execSQL("DELETE FROM "+V51Repository.AUTH);assertFalse(readable(db,row));}
            finally{db.endTransaction();}
            // Simulate the verified CP12 delete step only in this private fixture.
            db.execSQL("DELETE FROM "+EXACT);assertEquals(1,eligible(db,F05));assertEquals(0,eligible(db,CERT));
            db.execSQL("DELETE FROM "+F05);assertEquals(0,eligible(db,CERT));
            db.execSQL("DELETE FROM "+R974);assertEquals(1,eligible(db,CERT));
            assertEquals(0,eligible(db,RESULT));
            assertFalse(RetentionTableRegistryCP12.require(RESULT).archiveAndPrune());
            assertNotEquals(RetentionTableRegistryCP12.hashForTable(F05),RetentionTableRegistryCP12.hashForTable(EXACT));
        }
    }
}
