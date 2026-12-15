package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.CertificateSU2;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static com.ethk3.novaonepro.TradeHistoryR24AndroidTest.*;
import static com.ethk3.novaonepro.RealConsentR24AndroidTest.*;
import static com.ethk3.novaonepro.ExposureRowsR24AndroidTest.R;
import static com.ethk3.novaonepro.ExposureRowsR24AndroidTest.Q;
import static com.ethk3.novaonepro.ExposureRowsR24AndroidTest.open;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ExposureReportR24AndroidTest {
    static final long MIN=60000,END=open+9*MIN+7;
    static String issue(int offset){return TargetIssueResolver.fromSequenceOrdinalSU1(
            TargetIssueResolver.sequenceOrdinalSU1(TARGET)+offset);}
    static void drawn(SQLiteDatabase db,int n,boolean win){
        long at=open+n*MIN;
        db.execSQL("INSERT INTO draws VALUES(?,?,?,0,"+(win?"2,1,3,4,5,6,7,8,9,10":"4,2,3,1,5,6,7,8,9,10")+")",
                new Object[]{issue(n),at,at+1});
    }
    static void finish(SQLiteDatabase db,FrozenTradeR24 t,int n,boolean won){
        tx(db,()->{
            AuditRetentionR24AndroidTest.settle(db,t,won);
            Models.Draw d=new Models.Draw();d.issue=t.target;
            d.numbers=won?new int[]{2,1,3,4,5,6,7,8,9,10}:new int[]{4,2,3,1,5,6,7,8,9,10};
            String draw=DrawHashR36.sha256V2(d),label=h("oos"+t.target);
            String raw=V51ChecksumEngine.sha256("R36_REAL|"+t.trade+'|'+draw+'|'+d.numbers[0]+'|'+(won?1:0));
            String terminal=V51ChecksumEngine.sha256("R36_SETTLEMENT|"+draw+'|'+label+'|'+raw+"|COMPLETED");
            db.execSQL("UPDATE "+O+" SET settled=1,hit_label=?,settlement_hash=? WHERE target_issue=?",
                    new Object[]{won?1:0,label,t.target});
            db.execSQL("INSERT INTO "+Q+" VALUES(?,'COMPLETED',?,?)",new Object[]{t.target,terminal,draw});
        });
    }
    static FrozenTradeR24 ten(SQLiteDatabase db,boolean pending)throws Exception{
        var first=ExposureRowsR24AndroidTest.bind(db);AuditRetentionR24AndroidTest.deps(db);
        var cert=CertificateSU2.read(db,first.candidate.substring(CertificateSU2.PREFIX.length()),T+30);
        assertNotNull(cert);
        var second=action(db,cert,issue(0),issue(1),T+MIN,352);
        var last=action(db,cert,issue(1),issue(2),T+2*MIN,353);
        for(var t:new FrozenTradeR24[]{second,last})
            db.execSQL("INSERT INTO "+R+" VALUES(?,?,?,1)",new Object[]{t.target,t.candidate,t.action});
        for(int i=0;i<10;i++)drawn(db,i,i!=1);
        finish(db,first,0,true);finish(db,second,1,false);
        if(!pending)finish(db,last,2,true);
        for(int i=3;i<10;i++){
            select(db,RealConsentR24.read(db),cert.candidate(),cert.certificate,T+i*MIN+3,issue(i));
            db.execSQL("INSERT INTO "+O+"(game_code,target_issue,base_issue,pre_draw_frozen,decision_action,reject_code,"+
                    "commit_at,position,n1,n2,n3,selected_hit_p,record_hash,history_hash,settled,hit_label) "+
                    "VALUES(?,?,?,1,'SHADOW','MODEL_NOT_PROVEN',?,1,1,2,3,.4,?,?,1,1)",new Object[]{
                    V51Repository.GAME_CODE,issue(i),issue(i-1),T+i*MIN+23,h("shadow"+i),h("history"+i)});
        }
        return last;
    }
    static void check(ExposureReportR24 report){
        var x=report.formal;
        assertEquals(x.get("missingReason")+" "+x.get("conflicts"),"MEASURED",x.get("state"));
        assertEquals(10L,x.get("periods"));assertEquals(3L,x.get("submitted"));assertEquals(1L,x.get("pending"));
        assertEquals(2L,x.get("settled"));assertEquals(1L,x.get("hits"));assertEquals(1L,x.get("misses"));
        assertEquals(.5,x.get("settledHitRate"));assertEquals(.3,x.get("coverage"));
        assertEquals(.3,x.get("coverageOnNominations"));assertEquals(7L,x.get("pureShadow"));
        assertEquals(10L,x.get("frozenAll"));assertEquals(10L,x.get("qualifiedNominations"));
        assertEquals(AppConfig.WIN_PNL_K3+AppConfig.MISS_PNL_K3,(double)x.get("netPnl"),0);
        assertEquals("INSUFFICIENT",x.get("qualityDecision"));assertTrue(ExposureReportR24.consistent(x));
    }
    @Test public void originalTenPeriodsRetainPendingAndShadowDenominators()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ten(db,true);
            var initial=ExposureReportR24.read(db,END,null);
            check(initial);
            assertEquals(10,initial.account.recentDraws);assertEquals(3,initial.account.recentReal);
            var offline=ExposureReportR24.read(db,END+MIN,null);
            assertEquals(11,offline.periods);assertEquals(3/11d,offline.formal.get("coverage"));
            assertEquals(1L,offline.formal.get("missedDraws"));assertNotEquals(initial.readerDigest,offline.readerDigest);
            db.execSQL("CREATE TABLE decisions(target_issue,decision)");
            db.execSQL("INSERT INTO decisions VALUES(?,'BET')",new Object[]{TARGET});
            check(ExposureReportR24.read(db,END,null));
            db.execSQL("DELETE FROM "+F+" WHERE target_issue=?",new Object[]{TARGET});
            var conflict=ExposureReportR24.read(db,END,null);
            assertEquals("DATA_CONFLICT",conflict.state);assertNull(conflict.formal.get("coverage"));
            assertEquals(3,conflict.account.recorded);assertEquals(1,conflict.account.unverified);
            assertEquals(2,conflict.account.submitted);
        }
    }

    @Test public void compactProofReopensAfterSourceArchivalWithGapAndRollbackProtection()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ten(db,false);
            long at=END+5200*MIN;
            var s=ExposureReportR24.schedule(db,at,null);
            assertEquals(5210,s.periods);
            var first=ExposureSegmentsR24.prepare(db,s,s.through-ExposureSegmentsR24.LEAD);
            assertNotNull(first);assertEquals(issue(0),first.start);assertEquals(issue(1),first.end);
            assertEquals(0,AuditRetentionR24AndroidTest.eligible(db,ExactOriginR24.TABLE));
            db.beginTransaction();
            try{
                db.execSQL("UPDATE trades SET pnl=pnl+1 WHERE target_issue=?",new Object[]{TARGET});
                assertFalse(ExposureSegmentsR24.publish(db,first));
            }finally{db.endTransaction();}
            db.beginTransaction();
            try{assertTrue(ExposureSegmentsR24.publish(db,first));}
            finally{db.endTransaction();}
            assertEquals("",ExposureSegmentsR24.tail(db)[0]);
            tx(db,()->assertTrue(ExposureSegmentsR24.publish(db,first)));
            tx(db,()->assertFalse(ExposureSegmentsR24.publish(db,first)));
            assertEquals(2,AuditRetentionR24AndroidTest.eligible(db,ExactOriginR24.TABLE));
            var missing=ExposureReportR24.view(db,at,null);
            assertEquals(DeploymentR24.UNKNOWN,missing.state);assertNull(missing.formal.get("coverage"));
            int pages=1;
            for(;pages<50;pages++){
                var next=ExposureSegmentsR24.prepare(db,s,s.through-ExposureSegmentsR24.LEAD);
                if(next==null)break;
                tx(db,()->assertTrue(ExposureSegmentsR24.publish(db,next)));
            }
            assertTrue(pages>=30&&pages<50);
            db.beginTransaction();
            try{
                db.execSQL("DROP TRIGGER r24_calendar_no_delete");
                db.execSQL("DELETE FROM "+ExposureSegmentsR24.TABLE+" WHERE last_issue=(SELECT max(last_issue) FROM "+
                        ExposureSegmentsR24.TABLE+")");
                var truncated=ExposureReportR24.view(db,at,null);
                assertEquals("SEGMENT_TAIL_MISSING",truncated.reason);assertNull(truncated.formal.get("coverage"));
            }finally{db.endTransaction();}
            var before=ExposureReportR24.read(db,at,null);
            assertEquals(3,before.due.submitted);assertEquals(3,before.due.settled);assertEquals(2,before.due.hits);
            assertEquals(5210,before.periods);assertEquals(7,before.due.shadows);
            assertEquals(3/5210d,before.formal.get("coverage"));assertTrue(ExposureReportR24.consistent(before.formal));
            for(String name:new String[]{ExactOriginR24.TABLE,F,E,TR,A,S,O,H,UnifiedResearchChoiceR932.TABLE})
                db.execSQL("DELETE FROM "+name);
            var after=ExposureReportR24.read(db,at,null);
            assertEquals(before.readerDigest,after.readerDigest);
            db.beginTransaction();
            try{
                db.execSQL("DROP TRIGGER r24_calendar_no_delete");
                db.execSQL("DELETE FROM "+ExposureSegmentsR24.TABLE+" WHERE first_issue=?",new Object[]{issue(2)});
                var gap=ExposureReportR24.view(db,at,null);
                assertEquals("SEGMENT_GAP",gap.reason);assertNull(gap.formal.get("coverage"));
            }finally{db.endTransaction();}
        }
    }
    @Test public void undeployedZeroConflictsLateTargetAndNonRealRowsRemainSeparate()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            ten(db,true);
            db.execSQL("DELETE FROM draws WHERE issue>=?",new Object[]{issue(2)});
            var live=ExposureReportR24.read(db,open+MIN+20000,null);
            assertEquals(2,live.due.submitted);assertEquals(3,live.account.submitted);
        }
        try(var db=SQLiteDatabase.create(null)){
            ten(db,true);
            for(String name:new String[]{ExactOriginR24.TABLE,F,E,TR,A,S,O,H})db.execSQL("DELETE FROM "+name);
            db.execSQL("DROP TRIGGER r24_result_no_delete");
            db.execSQL("DELETE FROM "+ExposureResultR24.TABLE);
            db.execSQL("INSERT INTO trades(target_issue,action,stat_scope,source_type,is_realtime_real) VALUES(?,'BET','REAL_TRADE','REPLAY',0)",
                    new Object[]{TARGET});
            var none=ExposureReportR24.read(db,END,null);
            assertEquals(10,none.periods);assertEquals(0d,none.formal.get("coverage"));
            assertEquals(0,none.account.submitted);assertEquals(1,none.account.excluded);
            assertNull(none.formal.get("settledHitRate"));assertNull(none.formal.get("netPnl"));
            db.execSQL("DELETE FROM app_state");db.execSQL("DELETE FROM trades");
            var off=ExposureReportR24.read(db,END,null);
            assertEquals(DeploymentR24.NONE,off.state);assertNull(off.formal.get("coverage"));
        }
    }
}
