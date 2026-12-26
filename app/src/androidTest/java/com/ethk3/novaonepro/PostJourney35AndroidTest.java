package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.r952.PostDelivery35Test;
import com.ethk3.novaonepro.r952.PostQueueR24;
import com.ethk3.novaonepro.r952.RollingLearnerR343;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU2;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SettlementReceipt35Test.TASK;
import static org.junit.Assert.*;
import org.junit.Test;

/** Run each step in a fresh instrumentation process with an isolated inspection-only store. */
public final class PostJourney35AndroidTest {
    private static final String QUEUE=PostQueueR24.TABLE;
    private static DbStore store(){return DeferredFlow35AndroidTest.store("post");}
    private static String state(SQLiteDatabase db){
        return text(db,"SELECT group_concat(source||'/'||state||'/'||attempts||'/'||reason) FROM "+QUEUE);
    }
    private static void proof(SQLiteDatabase db){
        String revision=text(db,"SELECT settlement_hash FROM "+TASK+" WHERE target_issue='"+TARGET+"'");
        for(String source:new String[]{"ROLLING","BRIDGE"})
            assertTrue(state(db),PostDeliveryR35.delivered(db,source,TARGET,revision));
        assertEquals("1",text(db,"SELECT count(*) FROM "+RollingLearnerR343.EVENT));
        assertEquals("1",text(db,"SELECT count(*) FROM "+PostDeliveryR35.RECEIPT+" WHERE kind='NO_BRANCH_PREDICTION'"));
        assertEquals("2",text(db,"SELECT count(*) FROM "+QUEUE+" WHERE state='DONE'"));
        assertEquals("0",text(db,"SELECT count(*) FROM trades"));
        assertEquals("ok",text(db,"PRAGMA integrity_check"));
        assertEquals("",text(db,"PRAGMA foreign_key_check"));
        System.out.println("R35_POST_VERIFIED pid="+android.os.Process.myPid()+" revision="+revision+" "+state(db));
    }
    @Test public void ownerWithoutAResearchSchemaStillCommitsBothAndReturns(){
        DbStore store=store();
        try{
            SQLiteDatabase db=store.readable();
            var d=rows(TARGET,1).get(0);
            assertNull(store.getLatestDraw());
            store.coordinatorR36().runAtomicWriteOrThrowF01("R35_POST_FIXTURE",w->{
                SettlementRepair35Test.freeze(w,d,d.openTime-55000L);return 1;
            });
            assertTrue(store.saveDraw(rows(BASE,1).get(0))>0);
            assertTrue(store.saveDraw(d)>0);
            long start=SystemClock.elapsedRealtime();
            assertEquals(2,new SettlementEngine().drainSettlementTasksR36(store,2));
            long wall=SystemClock.elapsedRealtime()-start;
            assertEquals(state(db),"2",text(db,"SELECT count(*) FROM "+QUEUE+" WHERE state='RETRY' AND attempts=0"));
            assertEquals("0",text(db,"SELECT count(*) FROM "+PostDeliveryR35.RECEIPT));
            assertEquals("0",text(db,"SELECT count(*) FROM trades"));
            System.out.println("R35_POST_CREATED pid="+android.os.Process.myPid()+" settlementMs="+wall+" "+state(db));
        }finally{store.close();}
    }
    @Test public void migrateAndDrainThroughOriginalReceivers(){
        DbStore store=store();
        try{
            long limit=SystemClock.elapsedRealtime()+1_500_000L;
            var co=store.coordinatorForResearchR952();var db=store.readable();
            int n=0;
            while(!store.ensureResearchSidecarR811()){
                if(++n%25==0)System.out.println("R35_POST_STEP n="+n+" "+ResearchSchemaCoordinatorR926.summary());
                assertTrue(ResearchSchemaCoordinatorR926.summary(),SystemClock.elapsedRealtime()<limit);
                SystemClock.sleep(20);
            }
            while(!StrategySchemaSU2.ready(db)){
                assertTrue("strategy readiness",SystemClock.elapsedRealtime()<limit);
                if(!co.tryStrategySchemaSU2R24(StrategySchemaSU2::ensure))SystemClock.sleep(50);
            }
            if("0".equals(text(db,"SELECT count(*) FROM "+PostDeliveryR35.RECEIPT))){
                assertEquals("BUDGET",PostDelivery35Test.serve(store,System.nanoTime()));
                assertEquals("0",text(db,"SELECT sum(attempts) FROM "+QUEUE));
                assertTrue(PostDeliveryR35.read(db).owed);
            }
            for(int k=0;k<12&&!"2".equals(text(db,"SELECT count(*) FROM "+PostDeliveryR35.RECEIPT));k++){
                String out=PostDelivery35Test.serve(store,System.nanoTime()+5000000000L);
                System.out.println("R35_POST_DRAIN attempt="+k+" "+out+" "+state(db));
                if(!"DELIVERED".equals(out))SystemClock.sleep(1100);
            }
            proof(db);
        }finally{store.close();}
    }
    @Test public void replayAfterReceiverCommitIsReadOnly(){
        DbStore store=store();
        try{
            SQLiteDatabase db=store.readable();proof(db);
            assertEquals(0,new SettlementEngine().drainSettlementTasksR36(store,4));
            assertEquals(0L,PostQueueR24.nextWake(db));
            proof(db);
        }finally{store.close();}
    }
}
