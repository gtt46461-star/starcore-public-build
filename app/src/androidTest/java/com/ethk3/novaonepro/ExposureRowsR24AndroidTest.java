package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static com.ethk3.novaonepro.TradeHistoryR24AndroidTest.*;
import static com.ethk3.novaonepro.RealConsentR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ExposureRowsR24AndroidTest {
    static final String Q=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final String R=ResearchMainlineContributionAuditR922.TABLE;
    static final long open=T+49_000;
    static FrozenTradeR24 bind(SQLiteDatabase db)throws Exception{
        var t=fixture(db,()->{
            db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,first_seen_at INTEGER,dirty INTEGER,"+
                    "n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
            db.execSQL("INSERT INTO draws VALUES(?,?,?,0,1,2,3,4,5,6,7,8,9,10)",new Object[]{BASE,open-60000,open-59999});
        });
        ExposureResultR24.ensure(db);
        for(String col:new String[]{"settled","hit_label","settlement_hash"})db.execSQL("ALTER TABLE "+O+" ADD COLUMN "+col);
        db.execSQL("CREATE TABLE "+Q+"(target_issue TEXT PRIMARY KEY,status,settlement_hash,draw_hash)");
        db.execSQL("CREATE TABLE "+R+"(target_issue TEXT PRIMARY KEY,candidate_id,rank1_hash,applied)");
        db.execSQL("INSERT INTO "+R+" VALUES(?,?,?,1)",new Object[]{TARGET,t.candidate,t.action});
        return t;
    }
    static void settle(SQLiteDatabase db,FrozenTradeR24 t){
        tx(db,()->{
            AuditRetentionR24AndroidTest.settle(db,t,true);
            Models.Draw d=new Models.Draw();d.issue=t.target;d.numbers=new int[]{2,1,3,4,5,6,7,8,9,10};
            String draw=DrawHashR36.sha256V2(d),label=h("oos");
            String raw=V51ChecksumEngine.sha256("R36_REAL|"+t.trade+'|'+draw+"|2|1");
            String terminal=V51ChecksumEngine.sha256("R36_SETTLEMENT|"+draw+'|'+label+'|'+raw+"|COMPLETED");
            db.execSQL("UPDATE "+O+" SET settled=1,hit_label=1,settlement_hash=?",new Object[]{label});
            db.execSQL("INSERT INTO draws VALUES(?,?,?,0,2,1,3,4,5,6,7,8,9,10)",new Object[]{t.target,open,open+1});
            db.execSQL("INSERT INTO "+Q+" VALUES(?,'COMPLETED',?,?)",new Object[]{t.target,terminal,draw});
        });
    }
    static ExposureRowsR24.Period one(SQLiteDatabase db){
        var calendar=DeploymentR24AndroidTest.readAt(db,T+60000);
        assertEquals(1,calendar.periods);
        var data=new ExposureRowsR24(db,calendar,calendar.first,calendar.through,null).collect();
        assertEquals(1,data.size());return data.iterator().next();
    }
    @Test public void fullEnvelopePendingAndSettledNeverBecomeBareHashes()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var t=bind(db);
            assertTrue(V51AuthorizationCore.isBetEnvelope(t.authorization));
            assertEquals(1,FormulaAccountsR24.originalResults(db,Collections.singleton(TARGET)).size());
            var before=one(db);
            assertTrue(before.problem,before.exposed()&&before.submitted&&before.qualified);
            assertFalse(before.shadow);assertEquals(-1,before.hit);
            settle(db,t);
            var after=one(db);
            assertTrue(after.problem,after.exposed()&&after.submitted);
            assertEquals(1,after.hit);assertEquals(AppConfig.WIN_PNL_K3,after.pnl,0);
            assertEquals(before.proof,after.proof);assertEquals(64,after.result.length());
            assertFalse(after.feedback.isEmpty());assertFalse(ExposureFeedbackR24.hash(after.next));
        }
    }
    @Test public void conflictsRemainExposuresButCannotIssueACoverageRate()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var t=bind(db);settle(db,t);
            assertTrue(one(db).submitted);
            for(String sql:new String[]{"DELETE FROM "+TR,"DELETE FROM "+O,"DELETE FROM "+S,"DELETE FROM "+A,
                    "DELETE FROM "+E,"DELETE FROM "+F,"DELETE FROM "+R,"DELETE FROM "+Q,
                    "UPDATE "+O+" SET decision_action='SHADOW'","UPDATE "+TR+" SET pnl=pnl+1",
                    "UPDATE "+TR+" SET authorization_id='wrong'","UPDATE "+F+" SET target_issue='202612100001'",
                    "INSERT INTO "+TR+" SELECT * FROM "+TR,"INSERT INTO "+O+" SELECT * FROM "+O,
                    "UPDATE draws SET n1=1,n2=2 WHERE issue='"+TARGET+"'"}){
                db.beginTransaction();
                try{
                    db.execSQL(sql);var r=one(db);
                    assertTrue(sql+" "+r.problem,r.exposed()&&r.isolated()&&!r.submitted);
                }finally{db.endTransaction();}
            }
        }
    }
}
