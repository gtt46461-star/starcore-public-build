package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static org.junit.Assert.*;
import org.junit.Test;

public final class SettlementReceipt35Test {
    static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final String NO=SettlementTaskStoreR36.NO_PREDRAW_CANONICAL_TERMINAL;
    static final long DUE=P+60000;
    static final String TERMINAL=sha("synthetic-settlement:"+TARGET);

    static void setup(SQLiteDatabase db){
        tx(db,()->{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            DrawDependencyInputCP12.schemaWithinMigration(db);
            DbHelper.ensureR35Schema(db);DbHelper.ensureR36Schema(db);
        });
        SettlementReceiptR35.DOMAIN.ensure(db);
    }
    static Models.Draw reveal(Fixture f,boolean link){
        Models.Draw d=rows(TARGET,1).get(0);d.id=f.d.id+1;
        tx(f.main,()->add(f.main,d,link));
        return d;
    }
    static void task(SQLiteDatabase db,Models.Draw d){
        tx(db,()->{
            db.execSQL("INSERT INTO "+TASK+"(target_issue,draw_issue,status,created_at,updated_at,completed_at,draw_hash,settlement_hash)"
                +" VALUES(?,?,?,?,?,?,?,?)",new Object[]{TARGET,TARGET,NO,DUE+150,DUE+200,DUE+200,DrawHashR36.sha256V2(d),TERMINAL});
            assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,
                    RuntimeEventHooksR926.settlementEventR35(TARGET,TERMINAL,NO,DrawHashR36.sha256V2(d))));
        });
    }
    @Test public void noOfficialPredictionStillDeliversOneMatchingShadowReceipt()throws Exception{
        try(var f=new Fixture(24)){
            setup(f.main);
            f.insert();f.run(1000);var initial=f.run(1001);assertEquals("DURABLE",initial.get("actionAck"));
            var d=reveal(f,true);
            f.run(60190);
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_receipt"));
            task(f.main,d);
            var after=f.run(60250);
            String got=f.sql("SELECT COUNT(*) FROM s35_receipt");
            System.out.println("SYNTHETIC terminal="+NO+" receipts="+got+" pending="+after.get("pending"));
            assertEquals(after.toString(),"1",got);
            assertEquals(String.valueOf(DUE+80),f.sql("SELECT first_visible FROM s35_receipt"));
            assertEquals("123456789A",f.sql("SELECT result FROM s35_receipt"));
            assertEquals(TERMINAL,f.sql("SELECT revision FROM s35_source"));
            assertEquals(DrawHashR36.sha256V2(d),f.sql("SELECT draw_hash FROM s35_source"));
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_selected WHERE issue='"+TARGET+"' AND real_allowed=0"));
            f.run(60252);f.run(61000);
            assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_receipt"));
        }
    }

    @Test public void missingOrDisputedRevelationAlwaysWaitsOrIsolates()throws Exception{
        for(String error:new String[]{"http","terminal","draw","revision","clock","pending","wrongIssue","failed"}){
            try(var f=new Fixture(24)){
                setup(f.main);f.insert();f.run(1200);f.run(1201);
                var d=reveal(f,!"http".equals(error));task(f.main,d);
                tx(f.main,()->{
                    switch(error){
                        case "terminal":f.main.execSQL("UPDATE "+TASK+" SET settlement_hash=?",new Object[]{sha("replaced")});break;
                        case "draw":f.main.execSQL("UPDATE draws SET n1=2 WHERE issue=?",new Object[]{TARGET});break;
                        case "revision":f.main.execSQL("UPDATE "+C+" SET conflict_count=1 WHERE target_issue=?",new Object[]{TARGET});break;
                        case "clock":f.main.execSQL("UPDATE "+TASK+" SET completed_at=?",new Object[]{DUE+50});break;
                        case "pending":f.main.execSQL("UPDATE "+TASK+" SET status='PENDING'");break;
                        case "wrongIssue":f.main.execSQL("UPDATE "+TASK+" SET draw_issue=?",new Object[]{BASE});break;
                        case "failed":f.main.execSQL("UPDATE "+TASK+" SET status='FAILED_TERMINAL'");break;
                    }
                });
                var check=f.run(61000);f.run(63000);
                assertEquals(error+check,"0",f.sql("SELECT COUNT(*) FROM s35_receipt"));
                assertEquals(error,"0",f.sql("SELECT COUNT(*) FROM s35_learn"));
                if("draw".equals(error)||"revision".equals(error))assertTrue(f.connection.quarantined(GAME));
                System.out.println("SYNTHETIC withheld "+error+" reason="+check.get("receiptWait")+" "+check.get("error"));
            }
        }
    }
    @Test public void crashAndLateCallbacksNeverRewriteTheOriginalReturn()throws Exception{
        for(int mode=0;mode<4;mode++)try(var f=new Fixture(24)){
            setup(f.main);f.insert();f.run(1200);f.run(1201);
            var d=reveal(f,true);task(f.main,d);
            long returned=DUE+(mode==1?1700:230);
            var t=mode==2?null:new DurableReturnTimingR334(DUE+150,1110,returned,1110+returned-DUE-150);
            long skew=mode==3?800L:0;
            var original=SettlementReceiptR35.read(f.main,TARGET,DUE+1900);
            assertNotNull(original);assertEquals(DUE+80,original.first);assertEquals(DUE+100,original.truth.first);
            String expected=mode==2?"RETURN_UNOBSERVED":mode==3?"CLOCK_UNTRUSTED":"RETURN_OBSERVED";
            String table=SettlementReceiptR35.TABLE;
            for(int n=0;n<2;n++)tx(f.main,()->assertEquals(expected,SettlementReceiptR35.record(f.main,original,t,DUE+1900,skew)));
            tx(f.main,()->assertEquals(expected,SettlementReceiptR35.record(f.main,original,null,DUE+1950,0L)));
            assertEquals("1",AnalysisAttempts35Test.text(f.main,"SELECT count(*) FROM "+table));
            assertThrows(android.database.sqlite.SQLiteException.class,()->f.main.execSQL("UPDATE "+table+" SET returned=body_at"));
            var ack=f.run(62000);
            if(mode==3){
                assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_receipt"));assertNotNull(ack.get("error"));
                continue;
            }
            long observed=mode==2?DUE+2000:returned;
            assertEquals(ack.toString(),String.valueOf(observed),f.sql("SELECT settled FROM s35_source"));
            assertEquals(String.valueOf(mode==2?0L:returned),AnalysisAttempts35Test.text(f.main,"SELECT returned FROM "+table));
            assertEquals("0",f.sql("SELECT COUNT(*) FROM s35_selected WHERE real_allowed<>0"));
            f.stop();
            try(var ledger=f.open()){
                assertNull(ledger.pending(GAME,TARGET,DUE+2000));
                var sample=ledger.pending(GAME,TARGET,DUE+2001);
                assertNotNull(sample);assertEquals(observed,sample.settled);
                assertEquals(DUE+2000,sample.received);assertEquals(DUE+80,sample.firstVisible);
                assertEquals("1-2-3-4-5-6-7-8-9-10",sample.result);
                assertEquals(TERMINAL,sample.revision);
            }
            System.out.println("SYNTHETIC "+expected+" durable upper bound from HTTP="+(observed-original.first)
                    +"ms from draw="+(observed-d.openTime)+"ms actual return="+(mode==2?"unknown":returned));
        }
    }
}
