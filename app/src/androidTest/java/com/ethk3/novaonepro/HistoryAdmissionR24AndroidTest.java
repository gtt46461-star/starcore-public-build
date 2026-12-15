package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HistoryAdmissionR24AndroidTest {
    private static long count(SQLiteDatabase db, String sql) {
        try(Cursor c=db.rawQuery(sql,null)){
            assertTrue(c.moveToFirst());
            long value=c.getLong(0); assertFalse(c.moveToNext()); return value;
        }
    }
    private static Models.Draw row(int number) {
        Models.Draw draw=new Models.Draw();
        draw.issue=String.valueOf(202611020000L+number);
        draw.openTime=1793577600000L+60000L*number;
        draw.fetchTime=draw.openTime+200;
        for(int i=0;i<10;i++)draw.numbers[i]=(i+number)%10+1;
        return draw;
    }

    @Test public void fullReservationsDoNotDuplicateDrawsOrConsumePendingFaultsEarly()throws Exception{
        FutureTask<Void> run=new FutureTask<>(()->{
            DbStore store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull("isolated database required",store.getLatestDraw());

                // The ordinary fresh application lacks the strategy domain tables until
                // the original startup owner migrates them. No substitute schema here.
                assertEquals(0,count(store.readable(),"SELECT count(*) FROM sqlite_master WHERE name='r31_runtime_fault'"));
                List<Models.Draw> draws=new ArrayList<>();
                for(int i=1;i<=40;i++)draws.add(row(i));
                assertEquals(8,store.saveDraws(draws.subList(0,8)));
                String path = store.readable().getPath();
                String seen="SELECT count(DISTINCT event_id) FROM r31_runtime_fault WHERE operation='R24_ADMISSION_FIXTURE'";

                for (int n=0;n<29;n++)
                    WriterHoldFaultsR31.observe("R24_ADMISSION_FIXTURE",false,0,211,false,DatabaseCoordinator.CommitOutcome.COMMITTED);
                assertTrue(WriterHoldFaultsR31.snapshot().toString(), WriterHoldFaultsR31.deferResearch());
                SQLiteDatabase db = store.readable();
                db.beginTransaction();
                try {
                    assertFalse("no nested control write",store.recoverHistoryAdmissionR24());
                    assertEquals(0,count(db,"SELECT count(*) FROM sqlite_master WHERE name='r31_runtime_fault'"));
                }finally{db.endTransaction();}
                // Schema migration alone is never a fault receipt or a reason to retry a page.
                assertFalse(store.recoverHistoryAdmissionR24());
                Map<String,Object> status=WriterHoldFaultsR31.snapshot();
                assertEquals(status.toString(),"SCHEMA_VERIFIED_RETRY_BATCH",status.get("drainStatus"));
                assertTrue(((Number)status.get("durableInFlightRows")).intValue()>0);
                assertTrue(WriterHoldFaultsR31.deferResearch());
                assertEquals(0,count(db,seen));
                boolean recovered=store.recoverHistoryAdmissionR24();
                assertTrue(WriterHoldFaultsR31.snapshot().toString(),recovered);
                assertFalse(WriterHoldFaultsR31.deferResearch());
                assertEquals(16,store.saveDraws(draws.subList(8,24)));
                for(int n=0;n<24 && count(db,seen)<29;n++)
                    WriterHoldFaultsR31.drainControlSliceR32(store);
                assertEquals(29,count(db,seen));
                // Exercise the public history writer under pressure without a prior manual recovery.
                for (int n=0;n<29;n++)
                    WriterHoldFaultsR31.observe("R24_ADMISSION_FIXTURE",false,0,211,false,DatabaseCoordinator.CommitOutcome.COMMITTED);
                assertTrue(WriterHoldFaultsR31.deferResearch());
                assertEquals(16,store.saveDraws(draws.subList(24,40)));
                assertFalse(WriterHoldFaultsR31.deferResearch());
                for(int n=0;n<24 && count(db,seen)<58;n++)
                    WriterHoldFaultsR31.drainControlSliceR32(store);
                for(Models.Draw draw:draws)
                    assertArrayEquals(draw.numbers,store.getDrawByIssue(draw.issue).numbers);
                SQLiteDatabase duplicate=SQLiteDatabase.openDatabase(path,null,SQLiteDatabase.OPEN_READONLY);
                try {
                    assertEquals(58,count(duplicate,seen));
                    String tasks=" FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK;
                    assertEquals(40,count(duplicate,"SELECT count(*)"+tasks));
                    assertEquals(40,count(duplicate,"SELECT count(DISTINCT target_issue)"+tasks));
                }finally{duplicate.close();}
            } finally {store.close();}
            return null;
        });
        new Thread(run,"r24-isolated-history-pressure").start();
        run.get(180,TimeUnit.SECONDS);
    }
}
