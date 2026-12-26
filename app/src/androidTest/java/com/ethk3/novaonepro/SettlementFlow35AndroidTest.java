package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SettlementRepair35Test.OBS;
import static com.ethk3.novaonepro.SettlementReceipt35Test.TASK;
import static org.junit.Assert.*;
import org.junit.Test;

/** Run in separate instrumentation processes in the inspection-only isolated directory. */
public final class SettlementFlow35AndroidTest {
    static final String LABEL=DbHelper.TABLE_R35_OOS_LABEL;
    private static void count(SQLiteDatabase db,String from,int expected){
        assertEquals(from,Integer.toString(expected),text(db,"SELECT COUNT(*) FROM "+from));
    }
    private static void verify(SQLiteDatabase db){
        count(db,TASK+" WHERE status='COMPLETED'",1);
        count(db,TASK+" WHERE status='NO_PREDRAW_CANONICAL_TERMINAL'",1);
        count(db,OBS+" WHERE pre_draw_frozen=1 AND settled=1 AND hit_label=1",1);
        count(db,LABEL+" WHERE actual_number=1 AND hit_label=1 AND strict_oos=1",1);
        count(db,"r24_post_retry p JOIN "+TASK+" t ON t.target_issue=p.target AND t.settlement_hash=p.terminal "
                +"AND t.draw_hash=p.input_hash WHERE p.source IN ('BRIDGE','ROLLING')",2);
        count(db,"r26_feedback",2);count(db,"trades",0);
        count(db,RuntimeEventLedgerR926.TABLE_EVENT+" WHERE event_type='SETTLED'",2);
        assertEquals("ok",text(db,"PRAGMA integrity_check"));
        assertEquals("",text(db,"PRAGMA foreign_key_check"));
    }
    @Test public void realOwnerSettlesOnlyTheOneSyntheticFreeze(){
        DbStore store=DeferredFlow35AndroidTest.store("settlement");
        try{
            SQLiteDatabase db=store.readable();
            assertNull("new isolated fixture",store.getLatestDraw());
            var d=rows(TARGET,1).get(0);
            var previous=rows(BASE,1).get(0);
            store.coordinatorR36().runAtomicWriteOrThrowF01("R35_SETTLEMENT_FIXTURE",w->{
                SettlementRepair35Test.freeze(w,d,d.openTime-55000L);return 1;
            });
            assertTrue(store.saveDraw(previous)>0);
            assertTrue(store.saveDraw(d)>0);
            count(db,TASK,2);count(db,LABEL,0);
            long before=SystemClock.elapsedRealtime();
            int done=new SettlementEngine().drainSettlementTasksR36(store,2);
            long after=SystemClock.elapsedRealtime();
            assertEquals(text(db,"SELECT group_concat(status||'/'||last_error) FROM "+TASK),2,done);
            verify(db);
            long limit=SystemClock.elapsedRealtime()+30000L;
            while(!"2".equals(text(db,"SELECT COUNT(*) FROM "+SettlementReceiptR35.TABLE))
                    &&SystemClock.elapsedRealtime()<limit)SystemClock.sleep(100);
            count(db,SettlementReceiptR35.TABLE+" WHERE http_received=0 AND returned>=body_at",2);
            System.out.println("R35_SETTLE_SYNTHETIC pid="+android.os.Process.myPid()+" outcomes="+done+
                    " oos=1 noPredraw=1 posts=2 real=0 elapsedMs="+(after-before)+" clocks="+
                    text(db,"SELECT group_concat(kind||'/'||mono_ms) FROM "+SettlementReceiptR35.TABLE));
        }finally{store.close();}
    }
    @Test public void reopenAndReconcileNeverDuplicatesALabelOrFeedback(){
        DbStore store=DeferredFlow35AndroidTest.store("settlement");
        try{
            SQLiteDatabase db=store.readable();verify(db);
            String before=text(db,"SELECT group_concat(settlement_hash) FROM "+TASK);
            assertEquals(0,new SettlementEngine().drainSettlementTasksR36(store,32));
            assertEquals(0,SettlementTaskStoreR36.seedHistorical(store,16));
            verify(db);
            assertEquals(before,text(db,"SELECT group_concat(settlement_hash) FROM "+TASK));
            System.out.println("R35_SETTLE_REOPEN pid="+android.os.Process.myPid()+" immutable="+before);
        }finally{store.close();}
    }
}
