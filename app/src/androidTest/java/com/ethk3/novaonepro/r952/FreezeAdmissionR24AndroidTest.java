package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.ResearchTaskQueueR967;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.PreparedTurnsR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class FreezeAdmissionR24AndroidTest {
    static final String SLOT="FREEZE_CANDIDATE";
    static final String OBS=" FROM r24_training_slice WHERE slot='FREEZE_CANDIDATE'";
    static boolean admit(SQLiteDatabase db,boolean first,long now,long budget) {
        return TrainingSliceR24.admission(db,new TrainingSliceR24.Visit(Long.MAX_VALUE),
            SLOT,budget,TrainingSliceR24.minimum(2),now,first);
    }
    static void push(SQLiteDatabase db,String owner,int target){
        ResearchTaskQueueR967.enqueue(db,SLOT,owner,issue(target),sha(owner),sha("input"+owner),"A"+owner);
    }
    @Test public void exhaustedHeadBecomesFirstOnceWithoutClaimOrAdvancingItsGeneration()throws Exception {
        File f=fresh();
        try{
            try(SQLiteDatabase db=PreparedTurnsR24AndroidTest.open(f)){
                setupQueue(db,0);
                tx(db,()->{
                    push(db,"sample",0);
                    assertTrue(admit(db,false,System.currentTimeMillis(),441));
                    Lease l=ResearchTaskQueueR967.claim(db,SLOT,System.currentTimeMillis());assertNotNull(l);
                    assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"TRAIN_SLICE_EXHAUSTED",0));
                    assertFalse(admit(db,false,System.currentTimeMillis(),441));
                    assertEquals("FRESH_TURN_AFTER_FREEZE_PREEMPTION",value(db,"SELECT reason"+OBS));
                    assertEquals("YIELDED",value(db,"SELECT status FROM "+QUEUE));
                    assertEquals(Long.toString(l.generation),value(db,"SELECT generation FROM "+QUEUE));
                });
            }
            try(SQLiteDatabase db=PreparedTurnsR24AndroidTest.open(f)){
                tx(db,()->{
                    long now=System.currentTimeMillis();
                    assertTrue(ResearchTaskQueueR967.freezeHeadInterruptedR24(db,now));
                    assertFalse(admit(db,true,now,249));
                    assertEquals("INSUFFICIENT_SLOT_BUDGET",value(db,"SELECT reason"+OBS));
                    assertTrue(admit(db,true,now,250));
                    assertEquals("4:2",value(db,"SELECT attempts||':'||admitted"+OBS));
                    Lease l=ResearchTaskQueueR967.claim(db,SLOT,now);assertNotNull(l);
                    assertEquals(2L,l.generation);
                    assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"WAIT_HISTORY",0));
                    assertTrue(admit(db,false,System.currentTimeMillis(),441));
                });
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void pendingOlderHeadDelayAndRollbackCannotReserveTheWheel() throws Exception {
        File f=fresh();
        try(SQLiteDatabase db=PreparedTurnsR24AndroidTest.open(f)){
            setupQueue(db,0);
            tx(db,()->{
                push(db,"hold",1);
                long now=System.currentTimeMillis();
                Lease l=ResearchTaskQueueR967.claim(db,SLOT,now);
                assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"TRAIN_RESOURCE_DEADLINE",60000));
                assertTrue(admit(db,false,now,408));
            });
            long later=System.currentTimeMillis()+60001;
            db.beginTransaction();
            try{assertFalse(admit(db,false,later,408));}finally{db.endTransaction();}
            assertEquals("1",value(db,"SELECT attempts"+OBS));
            tx(db,()->{
                push(db,"hold",0);
                assertTrue(admit(db,false,later,408));
                assertFalse(ResearchTaskQueueR967.freezeHeadInterruptedR24(db,later));
                assertEquals("2",value(db,"SELECT count(*) FROM "+QUEUE));
            });
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
