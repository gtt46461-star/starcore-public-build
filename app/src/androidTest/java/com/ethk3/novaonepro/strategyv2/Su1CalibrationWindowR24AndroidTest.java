package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Synthetic originals only. One misplaced outcome must not shift a calibration boundary. */
@RunWith(AndroidJUnit4.class)
public class Su1CalibrationWindowR24AndroidTest {
    static final String ID="cal",TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final long BEGIN=TargetIssueResolver.sequenceOrdinalSU1("202610210001"),NOW=500000L;
    static final int DAY=20261021;
    static final class F implements AutoCloseable {
        SQLiteDatabase db=SQLiteDatabase.create(null);
        void sql(String s,Object... a){if(a.length==0)db.execSQL(s);else db.execSQL(s,a);}
        F(int count){
            sql("CREATE TABLE r31_source_event(event_seq INTEGER PRIMARY KEY)");
            sql("CREATE TABLE su1_live_attempt(strategy_id TEXT,sequence_ordinal INTEGER,outcome TEXT,detail TEXT,created_at INTEGER)");
            sql("CREATE TABLE su1_live_shadow(strategy_id TEXT,sequence_ordinal INTEGER,day_key INTEGER,position INTEGER,number_mask INTEGER,captured_at INTEGER,target_open_time INTEGER,hit INTEGER,settled_at INTEGER)");
            sql("CREATE TABLE su1_live_target(sequence_ordinal INTEGER PRIMARY KEY,target_issue TEXT,target_open_time INTEGER,legacy_settlement_hash TEXT,completed_at INTEGER)");
            sql("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,status TEXT,settlement_hash TEXT,completed_at INTEGER,draw_hash TEXT)");
            String spec="(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER,first_seen_at INTEGER,draw_hash_v2 TEXT,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)";
            sql("CREATE TABLE draws"+spec);sql("CREATE TABLE "+DrawDependencyInputCP12.TABLE+spec);
            sql("CREATE TABLE su1_live_day_archive(strategy_id TEXT,day_key INTEGER,compacted_at INTEGER)");
            sql("CREATE TABLE su1_sealed_plan(strategy_id TEXT,campaign_id TEXT,first_sequence INTEGER,last_sequence INTEGER)");
            sql("CREATE TABLE su1_strategy_version(strategy_id TEXT,calibration_state TEXT)");
            sql("CREATE TABLE su1_sealed_result(plan_campaign TEXT,eligibility TEXT)");
            sql("CREATE TABLE su1_sealed_cancelled(campaign_id TEXT)");
            sql("CREATE TABLE su1_calibration_attempt(source_strategy TEXT)");
            db.beginTransaction();
            try{for(int i=0;i<count;i++)insert(i);db.setTransactionSuccessful();}finally{db.endTransaction();}
        }
        void insert(int i){
            long seq=BEGIN+i,open=(i+1L)*1000L,paid=open+10;
            Models.Draw draw=new Models.Draw();
            draw.issue=String.format(Locale.ROOT,"20261021%04d",i+1);
            draw.openTime=open;
            for(int j=0;j<10;j++)draw.numbers[j]=j+1;
            int y=i%5==0?0:1;
            draw.numbers[0]=y==1?1:4;draw.numbers[3]=y==1?4:1;
            String hash=DrawHashR36.sha256V2(draw),receipt=HashingSU1.text("SU1_CONTROL_"+i);
            sql("INSERT INTO draws VALUES(?,?,0,?,?,?,2,3,?,5,6,7,8,9,10)",draw.issue,open,open+1,hash,draw.numbers[0],draw.numbers[3]);
            sql("INSERT INTO "+TASK+" VALUES(?,'COMPLETED',?,?,?)",draw.issue,receipt,paid,hash);
            sql("INSERT INTO su1_live_target VALUES(?,?,?,?,?)",seq,draw.issue,open,receipt,paid);
            sql("INSERT INTO su1_live_shadow VALUES(?,?,?,1,7,?,?,?,?)",ID,seq,DAY,open-10,open,y,paid);
            String detail=Su1LiveScoreR24.encode(1,7,.5);
            sql("INSERT INTO su1_live_attempt VALUES(?,?,'FROZEN',?,?)",ID,seq,detail,open-10);
        }
        Su1CalibrationWindowR24 read(){return Su1CalibrationWindowR24.read(db,ID,NOW);}
        void rejected(String reason){
            try{read();fail(reason);}catch(IllegalArgumentException e){assertEquals(reason,e.getMessage());}
        }
        boolean pin(){return Su1CalibrationWindowR24.pinned(db,ID,DAY);}
        public void close(){db.close();}
    }

    @Test public void exactlyOneHundredTwentyGapAndOneHundredTwenty(){
        try(F f=new F(240)){
            assertNull(f.read());f.insert(240);
            Su1CalibrationWindowR24 w=f.read();
            assertEquals(BEGIN,w.first);assertEquals(BEGIN+240,w.last);
            assertTrue(w.cal.valid());assertEquals(120,w.cal.fitN);assertEquals(120,w.cal.validationN);
            f.insert(241);assertEquals(w.source,f.read().source);
            f.sql("INSERT INTO "+DrawDependencyInputCP12.TABLE+" SELECT * FROM draws WHERE issue='202610210001'");
            f.sql("DELETE FROM draws WHERE issue='202610210001'");
            assertEquals(w.source,f.read().source);
            f.sql("UPDATE su1_live_attempt SET detail='RAW_K3_HEX=0x1.0p-1' WHERE sequence_ordinal=?",BEGIN);
            assertNotEquals(w.source,f.read().source);assertTrue(f.read().cal.valid());
        }
    }
    @Test public void noCherryPickingAroundPendingOrMissingActions(){
        try(F f=new F(242)){
            f.sql("UPDATE su1_live_shadow SET hit=NULL WHERE sequence_ordinal=?",BEGIN);
            assertNull(f.read());
            f.sql("DELETE FROM su1_live_shadow WHERE sequence_ordinal=?",BEGIN);
            f.rejected("SU1_CAL_LEDGER_TYPE");
        }
    }
    @Test public void recomputeActionTimeOriginalPermutationAndLabel(){
        try(F f=new F(242)){
            f.sql("UPDATE su1_live_shadow SET position=2 WHERE sequence_ordinal=?",BEGIN);
            f.rejected("SU1_LIVE_BINDING");
            f.sql("UPDATE su1_live_shadow SET position=1,hit=1 WHERE sequence_ordinal=?",BEGIN);
            f.rejected("SU1_CAL_LABEL_ACTION");
            f.sql("UPDATE su1_live_shadow SET hit=0 WHERE sequence_ordinal=?",BEGIN);
            f.sql("UPDATE draws SET first_seen_at=990 WHERE issue='202610210001'");
            f.rejected("SU1_CAL_LABEL_TIME");
            f.sql("UPDATE draws SET first_seen_at=1001,n8=9,n9=8 WHERE issue='202610210001'");
            f.rejected("SU1_CAL_LABEL_SOURCE");
            f.sql("UPDATE draws SET n8=8,n9=9 WHERE issue='202610210001'");
            f.sql("UPDATE "+TASK+" SET settlement_hash=draw_hash WHERE target_issue='202610210001'");
            f.rejected("SU1_CAL_TERMINAL");
        }
    }
    @Test public void lateTrainingLabelCannotEnterValidation(){
        try(F f=new F(242)){
            f.sql("UPDATE su1_live_shadow SET settled_at=122000 WHERE sequence_ordinal=?",BEGIN);
            f.sql("UPDATE su1_live_target SET completed_at=122000 WHERE sequence_ordinal=?",BEGIN);
            f.sql("UPDATE "+TASK+" SET completed_at=122000 WHERE target_issue='202610210001'");
            f.rejected("SU1_CAL_SPLIT_LEAK");
        }
    }
    @Test public void verifyFrozenSourcesAgainBeforeCommitAndRejectAba(){
        try(F f=new F(242)){
            Su1CalibrationWindowR24 w=f.read();
            f.db.beginTransaction();
            try{
                assertTrue(w.unchanged(f.db,ID));
                f.sql("UPDATE su1_live_attempt SET detail=? WHERE sequence_ordinal=?",Su1LiveScoreR24.encode(1,7,.75),BEGIN);
                assertFalse(w.unchanged(f.db,ID));
                f.sql("UPDATE su1_live_attempt SET detail=? WHERE sequence_ordinal=?",Su1LiveScoreR24.encode(1,7,.5),BEGIN);
                f.sql("INSERT INTO r31_source_event VALUES(1)");
                assertFalse(w.unchanged(f.db,ID));
            }finally{f.db.endTransaction();}
        }
    }
    @Test public void archiveMustWaitForAnOutstandingPlanAndCalibration(){
        try(F f=new F(242)){
            f.sql("INSERT INTO su1_live_day_archive VALUES(?,?,NULL)",ID,DAY);
            f.sql("INSERT INTO su1_strategy_version VALUES(?,'MISSING')",ID);
            assertFalse(f.pin());
            f.sql("INSERT INTO su1_sealed_plan VALUES(?,'plan',?,?)",ID,BEGIN,BEGIN+1439);
            assertTrue(f.pin());
            f.sql("INSERT INTO su1_sealed_result VALUES('plan','FAIL_SCREEN')");assertFalse(f.pin());
            f.sql("UPDATE su1_sealed_result SET eligibility='PASS_SCREEN'");assertTrue(f.pin());
            f.sql("INSERT INTO su1_calibration_attempt VALUES(?)",ID);assertFalse(f.pin());
            f.sql("UPDATE su1_live_day_archive SET compacted_at=1");
            f.rejected("SU1_CAL_COMPACTED_PREFIX");
        }
    }
}
