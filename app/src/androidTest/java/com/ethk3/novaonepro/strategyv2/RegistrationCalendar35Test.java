package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CalibrationVersionR24AndroidTest.Original.*;
import static com.ethk3.novaonepro.strategyv2.PairedCalendarR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;

/** Isolated manufactured labels. The signal and reversal test the reviewer,
 * not predictive performance. Reopen all three real owner tapes. */
public final class RegistrationCalendar35Test {
    @Test public void noClaimAfterOnePartialPeriod()throws Exception{verify(65,false);}
    @Test public void twoFreshControlsRemainOnTheFirst720Ordinals()throws Exception{verify(720,false);}
    @Test public void strongPooledSignalCannotHideTheLastReversal()throws Exception{verify(720,true);}
    static void verify(int n,boolean reversal)throws Exception{
        File file=File.createTempFile("registration35-",".db");
        String id;
        long through=FIRST+n-1;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var scope=historical(db);id=scope.id;
                for(int i=0;i<n;i++){
                    // The original three-arm fixture uses a 1/2, 1/4, 1/5 schedule.
                    boolean last=reversal&&i>=540;
                    add(db,scope,i,last?0:-1,last?(i%5==0?Kind.WIN:Kind.LOSS):Kind.GOOD);
                }
                assertEquals(3L*n,close(db,n-1));
                var page=PairedSupportR27.prepare(db,id,through);assertNotNull(page);
                apply(db,page,false);
                assertNotEquals("unexpected committed rollback",null,PairedSupportR27.read(db,id,through).reason);
                apply(db,page,true);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                for(int j=0;j<32;j++){
                    var page=PairedSupportR27.prepare(db,id,through);
                    if(page==null)break;
                    apply(db,page,true);
                }
                var v=PairedSupportR27.read(db,id,through);
                assertNull(v.reason,v.reason);
                assertEquals(n,v.fold.paid.n);
                assertTrue(v.fold.paid.hits>.40*n);
                assertTrue(v.fold.quality.longest<6);
                var q=QualityDecisionR24.review(id,v,Collections.emptyMap(),
                        new LineageDecisionR24.Result("PENDING_FIXED_WINDOW"));
                var audit=(Map<?,?>)q.document.get("registrationAuditR35");
                assertNotNull("Missing preregistered natural periods",audit);
                assertEquals(n<720?"WAIT_COMPLETE_CALENDAR":reversal?"PERIOD_DETERIORATION":"STABLE",
                        audit.get("state"));
                assertEquals(4,((List<?>)audit.get("periods")).size());
                assertEquals(n,((Number)audit.get("opportunities")).longValue());
                assertEquals(PromotionLedgerR35.binding(db,id),audit.get("registration"));
                assertEquals(4,((Map<?,?>)audit.get("thresholds")).size());
                assertEquals(false,audit.get("passes35Conditions"));
                assertFalse(q.veto.isEmpty()); // a single comparison can never authorize the model
                if(n==720&&reversal)assertTrue(q.veto.contains("Q04_PERIOD_DETERIORATION"));
                assertNull(PairedSupportR27.prepare(db,id,through));
                System.out.println("ISOLATED_R35_REVIEW "+JsonR27.write(audit));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var owner=StoreR27.readEprocess(db,id);
                assertEquals(n,owner.n);
                var reopened=PairedSupportR27.read(db,id,through);
                assertNull(reopened.reason,reopened.reason);
                db.execSQL("UPDATE r27_live_frozen SET hit=1-hit WHERE policy_hash=? AND target_ordinal=?",
                        new Object[]{id,FIRST+18});
                assertNotNull(PairedSupportR27.read(db,id,through).reason);
                assertEquals(n,StoreR27.readEprocess(db,id).n);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
