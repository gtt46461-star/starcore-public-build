package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.SettlementReceipt35Test.TASK;
import org.junit.Test;
import static org.junit.Assert.*;

public final class SettlementDispute35Test {
    static final String LABEL=DbHelper.TABLE_R35_OOS_LABEL,OBS=SettlementRepair35Test.OBS;
    static final String LEARNER="ResearchAdaptiveLearnerStoreR811";
    static void create(SQLiteDatabase db){
        SettlementRepair35Test.install(db);SettlementDisputeR35.DOMAIN.ensure(db);
        tx(db,()->{
            DbHelper.ensureR906CriticalSchema(db);
        });
    }
    static void used(SQLiteDatabase db,Models.Draw d,boolean learned){
        add(db,d,true);
        SchemaRevisionR925.ensureCriticalTables(db);
        long frozen=d.openTime-50000,completed=d.fetchTime+250;
        String source=sha("label:"+d.issue),terminal=sha("original-settlement:"+d.issue);
        SettlementRepair35Test.freeze(db,d,frozen);
        db.execSQL("UPDATE "+OBS+" SET settled=1,settled_at=?,actual_number=1,hit_label=1,settlement_hash=? WHERE target_issue=?",
                new Object[]{completed,source,d.issue});
        db.execSQL("INSERT INTO "+LABEL+"(target_issue,game_code,base_issue,position,n1,n2,n3,selected_hit_p,"
                +"actual_number,hit_label,strict_oos,pre_draw_frozen,prediction_created_at,draw_open_time,settled_at,"
                +"provenance_hash,record_hash) VALUES(?,?,?,1,1,2,3,0.33,1,1,1,1,?,?,?,?,?)",
                new Object[]{d.issue,V51Repository.GAME_CODE,TargetIssueResolver.previous(d.issue),frozen,d.openTime,
                completed,sha("provenance:"+d.issue),source});
        db.execSQL("INSERT INTO "+TASK+"(target_issue,draw_issue,status,created_at,updated_at,completed_at,draw_hash,settlement_hash)"
                +" VALUES(?,?,'COMPLETED',?,?,?,?,?)",new Object[]{d.issue,d.issue,d.fetchTime,completed,completed,
                DrawHashR36.sha256V2(d),terminal});
        assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,
                RuntimeEventHooksR926.settlementEventR35(d.issue,terminal,"COMPLETED",DrawHashR36.sha256V2(d))));
        if(learned)RuntimeEventHooksR926.learnedWithinTransaction(db,d.issue,LEARNER,sha("learned:"+d.issue),
                sha("parent:"+d.issue),sha("child:"+d.issue),d.issue,"SYNTHETIC");
    }
    static Models.Draw changed(){
        var d=rows(TARGET,1).get(0);
        d.numbers[0]=10;d.numbers[9]=1;d.fetchTime+=1000;d.rawJson="revised";return d;
    }
    @Test public void learnedLabelCannotCauseTheEntireConflictObservationToVanish()throws Exception{
        File file=File.createTempFile("draw-dispute",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                create(db);tx(db,()->used(db,rows(TARGET,1).get(0),true));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("UPDATE "+LABEL+" SET hit_label=0"));
                tx(db,()->assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,changed()).conflict));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                tx(db,()->assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,changed()).conflict));
                assertEquals("1",text(db,"SELECT dirty FROM draws"));
                assertEquals("DRAW_CONFLICT_HARD_BLOCK",text(db,"SELECT status FROM "+C));
                assertEquals("2",text(db,"SELECT count(*) FROM "+DbHelper.TABLE_R811_DRAW_PROVENANCE));
                assertEquals("1",text(db,"SELECT count(*) FROM "+LABEL+" WHERE strict_oos=1 AND hit_label=1"));
                assertEquals("1",text(db,"SELECT count(*) FROM "+E+" WHERE event_type='LEARNED'"));
                assertEquals(SettlementTaskStoreR36.INVALID_DRAW_TERMINAL,text(db,"SELECT status FROM "+TASK));
                assertEquals("1",text(db,"SELECT count(*) FROM "+SettlementDisputeR35.TABLE+
                        " WHERE learned<>'' AND strict_delta=-1 AND hit_delta=-1 AND hit=1"));
                assertEquals("DRAW_CONFLICT_HARD_BLOCK",text(db,"SELECT error_code FROM "+LABEL));
                assertEquals("0",text(db,"SELECT count(*) FROM "+LABEL+" WHERE "+SettlementDisputeR35.ELIGIBLE));
                assertEquals("0",text(db,"SELECT count(*) FROM "+LABEL+" o WHERE "+SettlementDisputeR35.ELIGIBLE_O));
                assertEquals("0",text(db,"SELECT count(*) FROM "+LABEL+" l WHERE "+SettlementDisputeR35.ELIGIBLE_L));
                assertTrue(SettlementDisputeR35.invalidates(db,TARGET));
                assertFalse(SettlementDisputeR35.invalidates(db,BASE));
                assertEquals("ok",text(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void unlearnedDisputeKeepsTheRawFailureAndRollsBackWithItsParent(){
        try(var db=SQLiteDatabase.create(null)){
            create(db);tx(db,()->used(db,rows(TARGET,1).get(0),false));
            db.beginTransaction();
            try{assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,changed()).conflict);}
            finally{db.endTransaction();}
            assertEquals("1",text(db,"SELECT count(*) FROM "+LABEL+" WHERE "+SettlementDisputeR35.ELIGIBLE));
            assertEquals("0",text(db,"SELECT count(*) FROM "+SettlementDisputeR35.TABLE));
            assertEquals("COMPLETED",text(db,"SELECT status FROM "+TASK));
            tx(db,()->assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,changed()).conflict));
            assertEquals("0",text(db,"SELECT strict_oos FROM "+LABEL));
            assertEquals("1",text(db,"SELECT count(*) FROM "+LABEL));
            assertFalse(SettlementDisputeR35.invalidates(db,TARGET));
            assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("DELETE FROM "+SettlementDisputeR35.TABLE));
        }
    }
    @Test public void priorShadowVersionLosesItsRightToPredictAfterCanonicalConflict()throws Exception{
        try(var f=new ShadowPipeline35Test.Fixture(24)){
            SettlementDisputeR35.DOMAIN.ensure(f.main);
            ShadowLearning35Test.settle(f);f.run(66000);
            assertTrue(f.connection.learned(ShadowPipeline35Test.GAME,TARGET));
            tx(f.main,()->{
                f.main.execSQL("CREATE TABLE IF NOT EXISTS "+DbHelper.TABLE_OOS_ACTION_LOG+"(target_issue TEXT PRIMARY KEY)");
                DbHelper.ensureR811CriticalSchema(f.main);
                assertTrue(DrawCanonicalizerR811.observeWithinWrite(f.main,changed()).conflict);
            });
            f.stop();
            try(var open=f.open()){
                assertThrows(IllegalStateException.class,()->SettlementDisputeR35.checkShadow(f.main,open,ShadowPipeline35Test.GAME,0L));
                assertTrue(open.quarantined(ShadowPipeline35Test.GAME));
                assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_learn"));
                assertEquals("1",f.sql("SELECT COUNT(*) FROM s35_score"));
            }
        }
    }
}
