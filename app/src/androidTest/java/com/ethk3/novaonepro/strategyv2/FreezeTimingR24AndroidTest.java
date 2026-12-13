package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public class FreezeTimingR24AndroidTest {
    static final long BASE=AT-60000;
    @Test public void actualOpenAt52FreezeAt54Deadline60FirstSeen62IsNeverEligible()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);insert(db,0,ISSUE,BASE+54000,AT);
            Models.Draw d=new Models.Draw();d.issue=ISSUE;d.openTime=BASE+52000;
            for(int n=0;n<10;n++)d.numbers[n]=n+1;
            RollingFixtureR24.save(db,d);
            db.execSQL("UPDATE draws SET first_seen_at=?,fetch_time=?",new Object[]{BASE+62000,BASE+62000});
            for(int replay=0;replay<2;replay++){
                for(ResearchWriteQueueR27.Batch batch:settle(db))apply(db,batch,true);
                assertEquals(0,consume(db).consumed);
                assertEquals(0,value(db,"SELECT count(*) FROM r27_live_frozen WHERE hit>=0"));
                assertEquals(0,value(db,"SELECT n FROM r27_eprocess"));
                assertEquals(0,value(db,"SELECT count(*) FROM r29_qual_receipt"));
            }
        }
    }
    static void evaluate(long open,long frozen,long returned,long first,String boot,String issue,
                         String result)throws Exception{
        java.io.File file=java.io.File.createTempFile("clockproof-","case.db");
        boolean ok="VALID".equals(result);
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                setup(db,true);
                recorded(db,0,issue,BASE+frozen,AT,"boot-a",BASE+returned,boot,100+returned-frozen);
                assertEquals(1,value(db,"SELECT count(*) FROM r29_freeze_return_r24"));
                assertEquals(0,value(db,"SELECT count(*) FROM draws"));
                assertTrue(settle(db).isEmpty());
                Models.Draw d=new Models.Draw();d.issue=issue;d.openTime=BASE+open;
                for(int n=0;n<10;n++)d.numbers[n]=n+1;
                RollingFixtureR24.save(db,d);
                db.execSQL("UPDATE draws SET first_seen_at=?,fetch_time=?",new Object[]{BASE+first,BASE+62000});
                var pair=settle(db);
                assertEquals(result,1,pair.size());apply(db,pair.get(0),false);
                assertEquals(0,value(db,"SELECT count(*) FROM r29_freeze_verdict_r24"));
                apply(db,settle(db).get(0),true);
                assertEquals(result,FreezeReturnR24.one(db,ID,ORD).verdict.reason);
                assertTrue(settle(db).isEmpty());
                assertEquals(ok?1:0,value(db,"SELECT count(*) FROM r27_live_frozen WHERE hit>=0"));
                assertEquals(ok?1:0,value(db,"SELECT count(*) FROM r29_freeze_verdict_r24 WHERE actual>0"));
                long consumed=consume(db).consumed;
                assertEquals(ok?1:0,consumed);
                java.util.List<CalibrationRowsR27.Row> validation=new java.util.ArrayList<>();
                LiveShadowsR27.futureCalibrationR24(db,ID,1,validation);
                assertEquals(1,validation.size());var item=validation.get(0);
                assertEquals(ok,item.evaluationPresent);assertEquals(ok?1:-1,item.hit);
                if(ok){assertEquals(BASE+open,item.openTime);assertEquals(BASE+returned,item.frozenAt);}
                assertEquals(0,consume(db).consumed);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals(ok,FreezeReturnR24.one(db,ID,ORD).valid());
                for(int i=0;i<2;i++){
                    assertTrue(settle(db).isEmpty());
                    assertEquals(0,consume(db).consumed);
                }
                assertEquals(ok?1:0,value(db,"SELECT count(*) FROM r29_qual_receipt"));
                assertEquals(ok?1:0,value(db,"SELECT n FROM r27_eprocess"));
                assertEquals(ok?1:0,value(db,"SELECT acts FROM r27_eprocess"));
                assertEquals(ok?1:0,value(db,"SELECT hits FROM r27_eprocess"));
                assertEquals(1,value(db,"SELECT count(*) FROM r29_freeze_verdict_r24"));
            }
        }finally{file.delete();}
    }
    @Test public void returnEvidenceSurvivesRestartButCannotCreditEarlyOrEqualDraw()throws Exception{
        evaluate(60000,49000,49100,62000,"boot-a",ISSUE,"VALID");
        evaluate(52000,54000,54100,62000,"boot-a",ISSUE,"ACTUAL_MARGIN_MISSED");
        evaluate(52000,52000,52000,62000,"boot-a",ISSUE,"ACTUAL_MARGIN_MISSED");
        evaluate(52000,43000,52100,62000,"boot-a",ISSUE,"ACTUAL_MARGIN_MISSED");
        evaluate(52000,46000,46999,62000,"boot-a",ISSUE,"VALID");
    }
    @Test public void restartDriftWrongSequenceAndRegistrationEdgesClosed()throws Exception{
        evaluate(60000,49000,49100,62000,"boot-b",ISSUE,"BOOT_UNPROVEN");
        evaluate(60000,49000,49100,62000,"boot-a",issue(1),"ISSUE_ORDINAL_OR_POSITION");
        evaluate(60000,49000,49100,49000,"boot-a",ISSUE,"DRAW_CLOCK_UNPROVEN");
        evaluate(60000,49000,55001,62000,"boot-a",ISSUE,"SCHEDULED_MARGIN_MISSED");
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);freeze(db,0);draw(db,0);
            var pending=settle(db).get(0);
            db.execSQL("UPDATE r29_qual_calendar SET registered_at=registered_at+1");
            assertEquals(Integer.valueOf(-1),pending.before.call(db));
            apply(db,settle(db).get(0),true);
            assertEquals("RETURN_ORIGINAL_CHANGED",FreezeReturnR24.one(db,ID,ORD).verdict.reason);
            assertEquals(0,consume(db).consumed);
        }
    }
    @Test public void signedOffStampCannotBeReplacedOrBackfilledAndClockRegressionIsUnknown()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,true);
            recorded(db,0,ISSUE,AT-8000,AT,"a",AT-7000,"a",29);
            draw(db,0);
            apply(db,settle(db).get(0),true);
            assertEquals("CLOCK_UNPROVEN",FreezeReturnR24.one(db,ID,ORD).verdict.reason);
            assertEquals(0,consume(db).consumed);
            for(String name:new String[]{FreezeReturnR24.STAMP,FreezeReturnR24.RESULT}){
                for(String op:new String[]{"DELETE FROM "+name,"UPDATE "+name+" SET target_issue='changed'",
                    "INSERT OR REPLACE INTO "+name+" SELECT * FROM "+name}){
                    boolean blocked=false;try{db.execSQL(op);}catch(RuntimeException expected){blocked=true;}
                    assertTrue(op,blocked);
                }
            }
            var writer=new ResearchWriteQueueR27.Batch();
            new FreezeReturnR24.Attempt(writer,java.util.Collections.singletonList(new FreezeReturnR24.Key(ID,ORD)),
                    new FreezeReturnR24.Edge("a",AT-20000,5));
            assertEquals(Integer.valueOf(-1),writer.before.call(db));
        }
    }
    static void originalOne(SQLiteDatabase db)throws Exception{
        setup(db,true);
        tx(db,()->QualificationInboxR29.ensureLegacyReceiptGuardsR31(db));
        freeze(db,0);draw(db,0);
        apply(db,settle(db).get(0),true);assertEquals(1,consume(db).consumed);
        assertTrue(QualificationInboxR29.provenReceiptsR24(db,ID));
        db.execSQL("INSERT INTO r27_certificate VALUES(?,'ACTIVE','{}','legacy',1,9999999999999,'legacy')",new Object[]{ID});
    }
    @Test public void exposureFromAnOlderWriterIsQuarantinedWithoutRewritingAnOldReceipt()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            originalOne(db);
            db.execSQL("DROP TRIGGER r29_freeze_return_r24_no_delete");
            db.execSQL("DELETE FROM r29_freeze_return_r24"); // simulate a previous version lacking the edge
            assertTrue(QualificationInboxR29.needsRebuild(db,ID));
            assertFalse(QualificationInboxR29.provenReceiptsR24(db,ID));
            for(int n=0;n<2;n++)assertEquals(0,consume(db).consumed);
            assertEquals(1,value(db,"SELECT count(*) FROM r27_certificate WHERE status='REVOKED_LEGACY_EXPOSURE'"));
            assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_rebuild"));
            assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_receipt WHERE hit=1 AND rowid=1"));
            assertTrue(QualificationInboxR29.blockedForCertificate(db,ID));
            assertEquals(1,value(db,"SELECT n FROM r27_eprocess"));
        }
    }
    @Test public void missingCursorCanRecoverFromTheSameVerifiedOriginalWithoutCreditingTwice()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            originalOne(db);
            db.execSQL("DELETE FROM r29_qual_cursor");
            assertTrue(QualificationInboxR29.needsRebuild(db,ID));
            for(int n=0;n<2;n++)assertEquals(0,consume(db).consumed);
            assertFalse(QualificationInboxR29.needsRebuild(db,ID));
            assertEquals(1,value(db,"SELECT count(*) FROM r29_qual_receipt WHERE hit=1 AND rowid=1"));
            assertEquals(1,value(db,"SELECT consumed_total FROM r29_qual_cursor"));
        }
    }
}
