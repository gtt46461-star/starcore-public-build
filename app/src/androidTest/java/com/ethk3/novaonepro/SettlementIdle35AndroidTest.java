package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.WriterHoldLedgerR30;
import java.util.UUID;
import org.junit.Test;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SettlementRepair35Test.*;
import static org.junit.Assert.*;

/** Isolated inspection process only. Count the existing writer's admissions, not elapsed time. */
public final class SettlementIdle35AndroidTest {
    static long writes(){
        long n=0;
        for(var s:WriterHoldLedgerR30.snapshot())
            if(s.operation.equals("R35_SETTLEMENT_OBLIGATIONS"))n+=s.count();
        return n;
    }
    @Test public void waitingOriginalDoesNotReacquireWriterAndLateInputNeverBackdates(){
        String lane="quiet"+UUID.randomUUID().toString().replace("-","").substring(0,16);
        DbStore store=DeferredFlow35AndroidTest.store(lane);
        try {
            SQLiteDatabase db=store.readable();
            assertNull(store.getLatestDraw());
            var d=rows(TARGET,1).get(0);
            assertTrue(store.saveDraw(d)>0);
            long initial=writes();
            assertEquals(0,SettlementReconcileR35.scan(store,false,4));
            assertEquals("WAIT_FROZEN",text(db,"SELECT resolution FROM "+STATUS));
            long first=writes();
            assertEquals(initial+1,first);
            String seek="SELECT last_issue||'/'||visited||'/'||cycles FROM "+SettlementReconcileR35.PAGE;
            String before=text(db,seek);
            long started=android.os.SystemClock.elapsedRealtime();
            for(int i=0;i<12;i++){
                assertEquals(0,SettlementReconcileR35.scan(store,false,4));
                assertEquals(0,SettlementTaskStoreR36.seedHistorical(store,4));
            }
            long after=writes();
            String visited=text(db,seek);
            System.out.println("R35_IDLE_NATIVE calls=24 writer="+(after-first)+" cursor="+before+"->"+visited
                    +" elapsedMs="+(android.os.SystemClock.elapsedRealtime()-started));
            assertEquals("repeated waiting or empty reverse scan acquired the writer",first,after);
            assertEquals(before,visited);
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+SettlementReconcileR35.REVIEW));
            // The missing input turns up after its own deadline. It must still be inspected.
            store.coordinatorR36().runAtomicWriteOrThrowF01("R35_SYNTHETIC_LATE",w->{
                freeze(w,d,d.openTime+5000);return 1;
            });
            assertEquals(0,SettlementReconcileR35.scan(store,false,4));
            assertEquals(after+1,writes());
            assertEquals("EXCLUDE_LATE",text(db,"SELECT resolution FROM "+STATUS));
            assertEquals("2",text(db,"SELECT COUNT(*) FROM "+SettlementReconcileR35.REVIEW));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM trades"));
            assertEquals("ok",text(db,"PRAGMA integrity_check"));
            assertEquals("",text(db,"PRAGMA foreign_key_check"));
        } finally {store.close();}
    }
}
