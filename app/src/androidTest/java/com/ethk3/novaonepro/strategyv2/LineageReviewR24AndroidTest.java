package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageReviewR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;

/** Controlled outcome tables only. No case supplies independent future evidence or an order. */
@RunWith(AndroidJUnit4.class)
public class LineageReviewR24AndroidTest {
    static void pay(SQLiteDatabase db,long to)throws Exception{
        for(int i=0;i<1024;i++){
            var pending=LiveShadowsR27.settleOutcomeChunksR31(db,to,new long[1],12);
            if(pending.isEmpty())return;
            for(var b:pending)apply(db,b,true);
        }
        fail("settlement failed to drain");
    }
    static long now(){return System.currentTimeMillis()+5000;}
    static void finish(SQLiteDatabase db,Window w,String fault)throws Exception{
        assertNull(step(db,now()));
        for(int i=0;i<720;i++){
            if(i==719)assertNull(step(db,now()));
            if(i==17&&"gap".equals(fault))continue;
            new Period(db,w,i,fault).pay(db);
            if(i%8==7&&i<719)pay(db,w.from+i);
        }
        apply(db,step(db,now()),true);
        assertEquals("PENDING_PAYMENT",text(db,"SELECT reason FROM "+WAIT));
        assertEquals(0,number(db,"SELECT count(*) FROM "+PAGE));
        assertNull(step(db,now()));
        pay(db,w.to);
        int n=9*("gap".equals(fault)?719:720);
        assertEquals(n,number(db,"SELECT count(*) FROM "+COST));
        assertEquals(n,number(db,"SELECT count(*) FROM r29_freeze_verdict_r24 WHERE reason='VALID'"));
        assertEquals(0,number(db,"SELECT count(*) FROM "+CLOSED));
        var page=step(db,now());
        assertNotNull(page);apply(db,page,false);
        assertEquals(0,number(db,"SELECT count(*) FROM "+PAGE));
        apply(db,page,true);
        assertEquals(Integer.valueOf(-1),page.before.call(db));
        assertEquals(1,number(db,"SELECT count(*) FROM "+PAGE));
    }
    static Map<String,Object> adjudicate(SQLiteDatabase db,Window w,String expected)throws Exception{
        for(int i=(int)number(db,"SELECT count(*) FROM "+PAGE);i<PAGES;i++){
            assertEquals(0,number(db,"SELECT count(*) FROM "+CLOSED));
            assertNull(current(db,w.e.task,now()));
            var b=step(db,now());assertNotNull("page "+i,b);apply(db,b,true);
            assertEquals(i+1,number(db,"SELECT count(*) FROM "+PAGE));
        }
        var end=step(db,now());assertNotNull(end);
        apply(db,end,false);assertEquals(0,number(db,"SELECT count(*) FROM "+CLOSED));
        apply(db,end,true);
        assertEquals(Integer.valueOf(-1),end.before.call(db));
        String details=text(db,"SELECT details FROM "+CLOSED);
        assertEquals(details.substring(0,Math.min(310,details.length())),expected,text(db,"SELECT decision FROM "+CLOSED));
        assertNull(step(db,now()+61000));
        assertEquals(0,number(db,"SELECT count(*) FROM r27_certificate"));
        assertEquals(0,number(db,"SELECT count(*) FROM r27_eprocess"));
        assertEquals(0,number(db,"SELECT count(*) FROM r29_qual_receipt"));
        assertEquals(0,number(db,"SELECT count(*) FROM "+DbHelper.TABLE_TRADES));
        var summary=MetricEvaluatorR29.map(JsonR27.parse(details));
        assertEquals(11,((Map<?,?>)summary.get("roles")).size());
        assertEquals(8,((Map<?,?>)summary.get("comparisons")).size());
        assertEquals(expected.equals(PASS),summary.get("eligibleForQ06"));
        assertEquals(false,summary.get("canIssueCertificate"));
        assertEquals(expected.equals(PASS),current(db,w.e.task,now())!=null);
        System.out.println("R24_Q06_CONTROLLED "+JsonR27.write(Arrays.asList(expected,w.e.ticket,w.e.arms,w.e.tests,
                number(db,"SELECT count(*) FROM "+COST),text(db,"SELECT proof FROM "+CLOSED))));
        return summary;
    }
    @Test public void paidOriginalsSurviveReopenOneLookAndCorrectionInvalidates()throws Exception{
        File path=File.createTempFile("review-r24",".db");
        try{
            Window w;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                w=isolated(db);
                finish(db,w,"ok");
                for(int p=1;p<15;p++)apply(db,step(db,now()),true);
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                w=open(db,w.from);assertNotNull(w);
                assertEquals(15,new Work(db,w).part);
                var doc=adjudicate(db,w,PASS);
                assertEquals(true,doc.get("genealogicalImprovementVerified"));
                assertNull(current(db,w.e.task,w.at));
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE r27_live_frozen SET hit=1-hit WHERE policy_hash=? AND target_ordinal=?",
                            new Object[]{w.ids()[0],w.to});
                    assertNull(current(db,w.e.task,now()));
                }finally{db.endTransaction();}
                assertNotNull(current(db,w.e.task,now()));
                db.execSQL("UPDATE draws SET n1=2,n2=1 WHERE issue=?",new Object[]{TargetIssueResolver.fromSequenceOrdinalSU1(w.from)});
                assertNull(current(db,w.e.task,now()));
                assertEquals(1,number(db,"SELECT count(*) FROM "+CLOSED));
                assertNull(step(db,now()));
            }
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
    @Test public void oneAblationTieBlocksOtherwiseImprovedChild()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var w=isolated(db);
            finish(db,w,"oneEqual");
            var doc=adjudicate(db,w,"NO_UPGRADE");
            var pairs=(Map<?,?>)doc.get("comparisons");
            assertEquals("NO_UPGRADE",((Map<?,?>)pairs.get(w.e.programs.roles.get("FIX_LEFT_UPDATER"))).get("state"));
            assertEquals("PAIRED_ADVANTAGE",((Map<?,?>)pairs.get(w.e.programs.roles.get("PARENT_0"))).get("state"));
        }
    }
    @Test public void skippedFreezeIsNeverAZeroCostHoldOrFreshWindow()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var w=isolated(db);
            finish(db,w,"gap");
            var doc=adjudicate(db,w,"INCOMPLETE");
            for(Object pair:((Map<?,?>)doc.get("comparisons")).values()){
                var m=(Map<?,?>)pair;
                assertEquals(w.from+17,m.get("firstMissing"));assertEquals(719L,m.get("reviewed"));
                assertFalse(m.containsKey("adjustedLower"));
            }
        }
    }
}
