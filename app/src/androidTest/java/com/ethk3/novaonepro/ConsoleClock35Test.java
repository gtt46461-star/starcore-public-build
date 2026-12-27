package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisSeal35Test.R;
import static com.ethk3.novaonepro.CanonicalAck35Test.*;
import static com.ethk3.novaonepro.CanonicalAckR35.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ConsoleClockR35.read;

public final class ConsoleClock35Test {
    private static void add(SQLiteDatabase db,String target,String attempt,String canonical,String timing,String key){
        String payload="canonical_hash="+canonical+"|snapshot_hash="+SNAP+"|stage_trace=target="+target
                +"|scope=COMPLETED_SPANS_BEFORE_COMMIT|nested=INCLUSIVE_NOT_ADDITIVE"
                +"|r35_compute_return="+timing+"|R36_COMPUTE=210ms:OK";
        tx(db,()->assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,RuntimeEventLedgerR926.Event.of(
                target,"1",attempt,"CANONICAL","CANONICAL_COMMITTED",RuntimeEventLedgerR926.RANK_CANONICAL,
                payload,"V51Repository",key))));
    }

    @Test public void firstVisibleReadbackAndComputeSurviveColdOpen()throws Exception{
        File f=File.createTempFile("console35",".sqlite");
        ConsoleClockR35 issued;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertNull(read(db,"bad"));
                assertEquals(ConsoleClockR35.UNREADABLE,read(db,TARGET).state);
                createSchema(db);
                var input=read(db,TARGET);
                assertEquals(ConsoleClockR35.PENDING,input.state);
                assertEquals(P,input.planned);
                assertEquals(ConsoleClockR35.WAIT,read(db,BASE).state);
                assertTrue(input.text(true,0).contains("未记录"));
                tx(db,()->commit(db));
                var pending=read(db,TARGET);
                assertEquals(UNKNOWN,pending.state);
                assertFalse(input.sameReceipt(pending));
                assertEquals(0,pending.confirmed);
                String time=(P+4010)+","+(M+4010);
                add(db,TARGET,"other",HASH,time,"wrong-attempt");
                assertEquals(0,read(db,TARGET).compute);
                add(db,TARGET,R.attemptId(),HASH,time,"observed");
                assertEquals(DURABLE,observe(db,at(4900,5000,0)));
                issued=read(db,TARGET);
                assertEquals(DURABLE,issued.state);
                assertEquals(P+4010,issued.compute);
                assertEquals(P+5000,issued.confirmed);
                assertTrue(issued.label().contains("+5000 ms"));
                assertTrue(issued.text(true,P+5700).contains(".700"));
                assertTrue(issued.detail.contains(".080"));
                assertTrue(issued.detail.contains(".102"));
                assertTrue(issued.detail.contains(".800"));
                assertFalse(issued.text(false,0).contains("来源"));
                assertFalse(pending.sameReceipt(issued));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                var recovered=read(db,TARGET);
                assertTrue(issued.sameReceipt(recovered));
                assertEquals(issued.detail,recovered.detail);
                assertEquals(0,read(db,BASE).confirmed);
                assertFalse(issued.sameReceipt(read(db,BASE)));
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE b03_transaction_audit SET status='FAILED'");
                    assertEquals(INVALID,read(db,TARGET).state);
                }finally{db.endTransaction();}
                assertEquals(DURABLE,read(db,TARGET).state);
                add(db,TARGET,R.attemptId(),HASH,(P+4001)+","+(M+4001),"duplicate-event");
                assertEquals(INVALID,read(db,TARGET).state);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void lostLateOrForeignComputeNeverAppearOnTime(){
        try(var db=SQLiteDatabase.create(null)){
            createSchema(db);
            tx(db,()->commit(db));
            add(db,TARGET,R.attemptId(),SNAP,(P+4001)+","+(M+4001),"different-canonical");
            assertEquals(LATE,observe(db,at(4999,5001,0)));
            var v=read(db,TARGET);
            assertEquals(LATE,v.state);
            assertEquals(0,v.compute);
            assertTrue(v.label().contains("迟到"));
        }
        try(var db=SQLiteDatabase.create(null)){
            createSchema(db);
            tx(db,()->commit(db));
            add(db,TARGET,R.attemptId(),HASH,(P+4031)+","+(M+3250),"before-freeze");
            assertEquals(LOST,observe(db,new Observed(0,0,0,0,P+9000,M+9000,0,"newBoot")));
            var v=read(db,TARGET);
            assertEquals(LOST,v.state);
            assertEquals(0,v.compute);
            assertTrue(v.detail.contains("跨启动"));
            assertFalse(v.label().contains("已确认"));
        }
    }
}
