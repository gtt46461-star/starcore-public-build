package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.RollingFrozenPublisherR343;
import com.ethk3.novaonepro.r952.RollingLearnerR343;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchTaskQueueR967.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class TrainingWakeR24AndroidTest {
    private static final long NOW=2_000_000_000_000L;
    private static final String[] FOUR={"TRAIN_CANDIDATE","FREEZE_CANDIDATE",
            RollingLearnerR343.KIND,RollingFrozenPublisherR343.KIND};
    private static String add(SQLiteDatabase db,String kind,String candidate,int seq,String status,long at){
        String id=kind+"-"+candidate+"-"+seq;
        db.execSQL("INSERT INTO "+TABLE+"(task_id,kind,candidate_id,target_issue,stream_seq,input_hash,"
                +"authority_ref,status,available_at,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,1,1)",
                new Object[]{id,kind,candidate,"20261201000"+seq,"protocol","bound","authority",status,at});
        return id;
    }
    private static long changes(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT total_changes()",null)){
            assertTrue(c.moveToFirst());return c.getLong(0);
        }
    }
    private static boolean independent(SQLiteDatabase db,long at){
        // Each worker's original predicate has its own target, same-kind predecessors,
        // availability clock and process fence. No running rows in this comparison.
        for(String kind:FOUR){
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" t WHERE "+readyPredicate()+" LIMIT 1",
                    readyArgsCP4(kind,at))){
                if(c.moveToFirst())return true;
            }
        }
        return false;
    }
    private static void compare(SQLiteDatabase db,long at,boolean want){
        long n=changes(db);
        assertEquals(want,independent(db,at));
        assertEquals(want,hasTrainingReadyR24(db,at));
        assertEquals(n,changes(db));
    }
    @Test public void oneWakeReadsAllFourExactKindsAndExcludesBlockedSuccessors(){
        for(String kind:FOUR)try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                schema(db);
                compare(db,NOW,false);
                add(db,"RESEARCH_ACTION","free",1,"PENDING",1);
                assertTrue(hasReady(db,"RESEARCH_ACTION",NOW));
                add(db,kind,"queued",1,"WAIT_INPUT",NOW+10);
                add(db,kind,"queued",2,"PENDING",1);
                add(db,kind,"blocked",1,"FAILED_TERMINAL",1);
                add(db,kind,"blocked",2,"PENDING",1);
                add(db,kind,"expired",1,"EXPIRED",1);
                add(db,kind,"expired",2,"YIELDED",1);
                compare(db,NOW,false);
                assertFalse(hasReady(db,kind,NOW));
                compare(db,NOW+9,false);
                compare(db,NOW+10,true);
                String id=add(db,kind,"free",3,"YIELDED",NOW);
                compare(db,NOW-1,false);
                compare(db,NOW,true);
                Lease held=claim(db,kind,NOW);
                assertNotNull(held);
                assertEquals(id,held.id);
                assertFalse(hasReady(db,kind,NOW));
                assertFalse(hasTrainingReadyR24(db,NOW));
                assertTrue(owns(db,held));
                complete(db,held,"receipt");
                compare(db,NOW,false);
            }finally{db.endTransaction();}
        }
    }

    @Test public void runningOwnersRetainForeignObservationAndMonotonicRecovery(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                schema(db);
                String k=FOUR[3],id=add(db,k,"paused",1,"RUNNING",1);
                db.execSQL("UPDATE "+TABLE+" SET lease_owner='other',generation=3,lease_until=? WHERE task_id=?",
                        new Object[]{NOW+100,id});
                long before=changes(db);
                assertTrue(hasTrainingReadyR24(db,NOW)); // first observation needed
                assertTrue(hasReady(db,k,NOW));
                assertEquals(before,changes(db));
                LeaseClockR24.record(db,LeaseClockR24.TASK,id,3,"other",NOW+100,
                        TimeSourceR811.monoNowMs()+LEASE_MS);
                before=changes(db);
                assertFalse(hasTrainingReadyR24(db,NOW+100_000)); // wall jump alone is insufficient
                assertFalse(hasReady(db,k,NOW+100_000));
                assertEquals(before,changes(db));
                LeaseClockR24.record(db,LeaseClockR24.TASK,id,3,"other",NOW+100,1);
                assertTrue(hasTrainingReadyR24(db,1));
                Lease resumed=claim(db,k,NOW);
                assertNotNull(resumed);
                assertEquals(4L,resumed.generation);
                assertFalse(hasTrainingReadyR24(db,NOW));
                complete(db,resumed,"receipt");
                compare(db,NOW,false);
            }finally{db.endTransaction();}
        }
    }

    @Test public void onlyTheExactRepairOfTheMatchingTrainingTaskCanWakeTheDirector(){
        for(int control=0;control<7;control++)try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                schema(db);
                String k=control==5?FOUR[1]:FOUR[0];
                String first=add(db,k,"x",1,control==6?"EXPIRED":"FAILED_TERMINAL",1);
                String next=add(db,k,"x",2,"PENDING",1);
                compare(db,NOW,false);
                db.execSQL("INSERT INTO research_training_recovery_r343(recovery_id,failed_task_id,successor_task_id,"
                        +"candidate_id,protocol_hash,input_hash,ast_hash,action_id,reason_hash,receipt_json,receipt_hash,created_at)"
                        +" VALUES(?,?,?,?,?,?,'ast','a','e','{}','receipt',1)",new Object[]{
                        V51ChecksumEngine.sha256("repair"),first,control==1?"other":next,
                        control==2?"other":"x",control==3?"other":"protocol",control==4?"other":"bound"});
                compare(db,NOW,control==0);
                assertEquals(control==0,hasReady(db,k,NOW));
                Lease selected=claim(db,k,NOW);
                assertEquals(control==0,selected!=null);
                if(selected!=null){
                    assertEquals(next,selected.id);
                    complete(db,selected,"ok");
                }
                compare(db,NOW,false);
            }finally{db.endTransaction();}
        }
    }
    @Test public void localOrphanIsFoundAfterRollbackWithoutGivingOtherKindsTrainingPriority(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                schema(db);
                String k=FOUR[0],id=add(db,k,"local",1,"RUNNING",1);
                db.execSQL("UPDATE "+TABLE+" SET generation=7,lease_owner=?,lease_until=? WHERE task_id=?",
                        new Object[]{readyArgsCP4(k,NOW)[2],NOW+1000,id});
                long before=changes(db);
                assertTrue(hasReady(db,k,NOW));
                assertTrue(hasTrainingReadyR24(db,NOW));
                assertFalse(hasReady(db,FOUR[2],NOW));
                assertEquals(before,changes(db));
                Lease lease=claim(db,k,NOW);
                assertNotNull(lease);
                assertEquals(8,lease.generation);
                assertFalse(hasTrainingReadyR24(db,NOW));
                assertTrue(owns(db,lease));
                complete(db,lease,"ok");
                compare(db,NOW,false);
            }finally{db.endTransaction();}
        }
    }

}
