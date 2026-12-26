package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.AtomCatalogImportCP12;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.util.*;

public final class LanePacing35Test {
    static final String FIRST="202612240104",LAST="202612250528";
    static void tx(SQLiteDatabase db,Runnable unit){
        db.beginTransaction();
        try{unit.run();db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    static String text(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){return c.moveToFirst()?c.getString(0):"";}
    }
    static void initial(SQLiteDatabase db){
        tx(db,()->{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            ResearchLearningContinuityR912.ensureDesired(db,FIRST,false,false,false);
            db.execSQL("UPDATE v57_research_task_r967 SET attempt_count=16507 WHERE candidate_id='lane:13'");
        });
    }
    static ResearchTaskQueueR967.Lease take(SQLiteDatabase db,int id){
        return ResearchTaskQueueR967.claimFor(db,"MAINTENANCE","lane:"+id,System.currentTimeMillis()+60001);
    }
    @Test public void claimedGenerationIsNotBusinessProgress()throws Exception{
        File f=File.createTempFile("stall-r35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                initial(db);
                for(int n=0;n<5;n++)tx(db,()->{
                    var lease=take(db,13);assertNotNull(lease);
                    assertTrue(ResearchTaskQueueR967.yield(db,lease,lease.cursor,"MONOTONIC_SLICE_EXHAUSTED",0));
                });
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                String pace=text(db,"SELECT state_value FROM app_state WHERE state_key='r35_maintenance_13'");
                System.out.println("SYNTHETIC lane:13 durable cursor="+(pace.isEmpty()?"ABSENT":pace));
                assertFalse("same input/cursor stall forgotten on reopen",pace.isEmpty());
                assertEquals("16512",text(db,"SELECT attempt_count FROM v57_research_task_r967 WHERE candidate_id='lane:13'"));
                assertEquals("",text(db,"SELECT served_issue FROM v57_research_lane_cursor_r967 WHERE lane=13"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void original22RecoverWithoutOverwritingActiveLeasesOrResettingAttempts()throws Exception{
        File f=File.createTempFile("round-r35",".db");
        Set<String> observed=new HashSet<>();
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                initial(db);
                for(int k=0;k<22;k++)tx(db,()->{
                    var lease=ResearchLearningContinuityR912.claimNext(db,System.currentTimeMillis(),false);
                    assertNotNull(lease);assertTrue(observed.add(lease.candidate));
                    assertEquals(FIRST,lease.issue);
                    assertTrue(ResearchTaskQueueR967.yield(db,lease,lease.cursor,"YIELD_P0_PRESSURE",60000));
                });
                assertEquals(22,observed.size());
                tx(db,()->ResearchLearningContinuityR912.ensureDesired(db,LAST,false,false,false));
                assertEquals("22",text(db,"SELECT count(*) FROM v57_research_lane_cursor_r967 WHERE served_issue='' AND desired_issue='"+LAST+"'"));
                assertEquals("22",text(db,"SELECT count(*) FROM v57_research_task_r967 WHERE target_issue='"+FIRST+"'"));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                for(int k=0;k<22;k++){
                    final int lane=k;
                    tx(db,()->{
                        var lease=take(db,lane);
                        assertNotNull(lease);assertEquals(FIRST,lease.issue);assertEquals(1,lease.stallsR35());
                        ResearchLearningContinuityR912.reviewCommitted(db,lease,"REVIEW_ONLY");
                        assertFalse(ResearchTaskQueueR967.yield(db,lease,"fake","stale",0));
                    });
                }
                tx(db,()->ResearchLearningContinuityR912.ensureDesired(db,LAST,false,false,false));
                for(int k=0;k<22;k++){
                    final int lane=k;
                    tx(db,()->{
                        var lease=take(db,lane);
                        assertNotNull(lease);assertEquals(LAST,lease.issue);assertEquals(0,lease.stallsR35());
                        ResearchLearningContinuityR912.reviewCommitted(db,lease,"NEW_HEAD_REVIEW_ONLY");
                    });
                }
                assertEquals("22",text(db,"SELECT count(*) FROM v57_research_lane_cursor_r967 WHERE served_issue=desired_issue AND active_task_id=''"));
                assertEquals("44",text(db,"SELECT count(*) FROM v57_research_task_r967 WHERE status='COMPLETED' AND length(result_hash)=64"));
                assertEquals("16509",text(db,"SELECT attempt_count FROM v57_research_task_r967 WHERE candidate_id='lane:13' AND target_issue='"+FIRST+"'"));
                System.out.println("SYNTHETIC 22-lane recovery REVIEW_ONLY receipts="+text(db,"SELECT count(*) FROM v57_research_task_r967 WHERE status='COMPLETED'")
                        +" served="+text(db,"SELECT count(*) FROM v57_research_lane_cursor_r967 WHERE served_issue=desired_issue")+" numerical conclusions=none");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void pressureCanShrinkOnlyTheCurrentLane(){
        var parent=ResearchWorkBudgetR927.enterLane(500,8);
        try{
            assertEquals(1,ResearchWorkBudgetR927.pageLimitR35(96));
            var child=ResearchWorkBudgetR927.enter(250);
            try{assertEquals(1,ResearchWorkBudgetR927.pageLimitR35(25));}
            finally{ResearchWorkBudgetR927.leave(child);}
        }finally{ResearchWorkBudgetR927.leave(parent);}
        assertEquals(96,ResearchWorkBudgetR927.pageLimitR35(96));
        assertEquals(96,LanePacingR35.page(1,96));
        assertEquals(48,LanePacingR35.page(2,96));
        assertEquals(24,LanePacingR35.page(5,96));
        assertEquals(1,LanePacingR35.page(16507,96));
    }
    @Test public void rolledBackHintIsNotAReceipt()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            initial(db);
            db.beginTransaction();
            try{
                var lease=take(db,13);
                assertTrue(ResearchTaskQueueR967.yield(db,lease,"advanced","attempt",0));
                assertFalse(text(db,"SELECT state_value FROM app_state WHERE state_key='r35_maintenance_13'").isEmpty());
            }finally{db.endTransaction();}
            assertEquals("",text(db,"SELECT state_value FROM app_state WHERE state_key='r35_maintenance_13'"));
            tx(db,()->{
                var lease=take(db,13);assertEquals(0,lease.stallsR35());assertEquals("",lease.cursor);
                assertTrue(ResearchTaskQueueR967.yield(db,lease,lease.cursor,"YIELD",0));
            });
        }
    }
}
