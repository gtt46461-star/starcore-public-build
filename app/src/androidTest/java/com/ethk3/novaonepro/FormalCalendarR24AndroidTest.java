package com.ethk3.novaonepro;
import java.util.*;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormalCalendarR24.*;
import static com.ethk3.novaonepro.FormulaAccountsR24AndroidTest.*;
import static com.ethk3.novaonepro.TargetIssueResolver.*;

@RunWith(AndroidJUnit4.class)
public class FormalCalendarR24AndroidTest {
    static final long FIRST=sequenceOrdinalSU1("202611270882");
    static void tables(SQLiteDatabase db,int count){
        authorization(db,count);
        db.execSQL("DELETE FROM r974_exact_real_receipt WHERE trade_id=42");
        db.execSQL("CREATE TABLE IF NOT EXISTS app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
        db.execSQL("CREATE TABLE "+SOURCE+"(target_issue TEXT PRIMARY KEY,bundle_hash,consumer,candidate_id,certificate_hash,roster_hash,frozen_at)");
    }
    static void publish(SQLiteDatabase db,int i){
        String issue=fromSequenceOrdinalSU1(FIRST+i-1),cert=sha("certificate"+i),roster=sha("roster"+i);
        db.execSQL("INSERT INTO "+SOURCE+" VALUES(?,?,?,?,?,?,?)",new Object[]{issue,"bundle",OWNER,POLICY,cert,roster,800});
        deploy(db,issue,"bundle",OWNER,POLICY,cert,roster,800);
    }
    static void insert(SQLiteDatabase db,int count){
        db.beginTransaction();
        try{for(int i=1;i<=count;i++)publish(db,i);db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    static Map<String,Object> view(SQLiteDatabase db,int periods){return read(db,FIRST+periods-1,null);}
    @Test public void twoThousandAndTwoThousandOneAreDifferentWithSameOriginals(){
        try(var db=SQLiteDatabase.create(null)){
            tables(db,300);insert(db,300);db.execSQL("PRAGMA query_only=ON");
            long at=writes(db);
            var pos=view(db,2000);
            assertEquals(pos.toString(),"MEASURED",pos.get("state"));
            assertTrue(consistent(pos));assertEquals("PASS",pos.get("qualityDecision"));
            assertEquals(false,pos.get("targetMet"));assertEquals(1700L,pos.get("missingChoices"));
            assertEquals(1.0,(Double)pos.get("coverageOnNominations"),0);
            assertEquals(.15,(Double)pos.get("coverage"),0);
            assertEquals(300L,pos.get("settled"));assertEquals(100L,pos.get("hits"));
            assertEquals(90.0,(Double)pos.get("netPnl"),1e-6);
            var neg=view(db,2001);
            assertTrue(consistent(neg));assertEquals("FAIL",neg.get("qualityDecision"));
            for(var value:new Object[][]{{"Q02|positive","PASS",pos},{"Q02|negative","FAIL",neg}})
                System.out.println("R24_QUALITY_CONTROLLED "+com.ethk3.novaonepro.strategyv2.JsonR27.write(
                        Arrays.asList("qualityDecision",value[0],value[1],((Map<?,?>)value[2]).get("qualityDecision"))));
            assertEquals(300L,neg.get("uniqueFrozen"));assertEquals(2001L,neg.get("periods"));
            assertEquals(true,view(db,1000).get("targetMet"));
            assertEquals(false,view(db,1001).get("targetMet"));
            assertFalse((Boolean)neg.get("canGrant"));assertEquals(at,writes(db));
            System.out.println("R24_Q02_CONTROLLED "+pos+" "+neg);
        }
    }
    @Test public void neverShiftOriginAfterMissingPrefixRollbackOrCandidateReplacement(){
        try(var db=SQLiteDatabase.create(null)){
            tables(db,2);
            db.beginTransaction();try{publish(db,1);}finally{db.endTransaction();}
            assertEquals("DEPLOYMENT_ORIGINAL_REQUIRED",view(db,2).get("state"));
            db.beginTransaction();try{
                db.execSQL("DELETE FROM r974_exact_real_receipt");
                assertEquals("NOT_DEPLOYED",view(db,2).get("qualityDecision"));
            }finally{db.endTransaction();}
            insert(db,2);
            assertTrue(consistent(view(db,2)));
            assertNull(view(db,5001).get("coverage"));
            db.execSQL("DELETE FROM "+SOURCE+" WHERE target_issue='202611270882'");
            assertEquals("DEPLOYMENT_ORIGINAL_REQUIRED",view(db,2).get("state"));
            db.beginTransaction();try{
                deploy(db,"202611270883","x",OWNER,"replace","c","r",900);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertEquals("DEPLOYMENT_ORIGINAL_REQUIRED",view(db,2).get("state"));
        }
    }
    @Test public void noAutoCreditForMismatchedProofOrCorrection(){
        try(var db=SQLiteDatabase.create(null)){
            tables(db,3);insert(db,3);
            assertTrue(consistent(view(db,3)));
            for(String sql:new String[]{
                    "UPDATE r974_exact_real_receipt SET target_issue='202611270881' WHERE trade_id=44",
                    "UPDATE "+SOURCE+" SET candidate_id='other' WHERE target_issue='202611270883'",
                    "UPDATE "+SOURCE+" SET roster_hash='forged' WHERE target_issue='202611270882'",
                    "UPDATE draws SET n1=5 WHERE issue='202611270882'",
                    "UPDATE "+DbHelper.TABLE_TRADES+" SET pnl=123 WHERE _id=43",
                    "UPDATE research_exact_probability_f05 SET action_hash='x' WHERE trade_id=43",
                    "DELETE FROM "+SOURCE+" WHERE target_issue='202611270884'",
                    "UPDATE "+SOURCE+" SET frozen_at=2000 WHERE target_issue='202611270883'"}){
                db.beginTransaction();try{
                    db.execSQL(sql);
                    var rejected=view(db,3);
                    assertFalse(sql,consistent(rejected));assertNull(sql,rejected.get("coverage"));
                }finally{db.endTransaction();}
            }
        }
    }
    @Test public void pendingIsAnActionAndNeverCountsAsAHitOrLoss(){
        try(var db=SQLiteDatabase.create(null)){
            tables(db,1);insert(db,1);
            db.execSQL("UPDATE "+DbHelper.TABLE_TRADES+" SET settled=0,settle_time=NULL,settled_at=NULL WHERE _id=43");
            db.execSQL("DELETE FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK);
            Map<String,Object> r=capture(db,2000L,null);
            assertEquals(r.toString(),"MEASURED",r.get("state"));assertTrue(consistent(r));
            assertEquals(1L,r.get("pending"));assertEquals(0L,r.get("settled"));assertEquals(1L,r.get("uniqueFrozen"));
            assertNull(r.get("settledHitRate"));assertNull(r.get("netPnl"));
            var totals=new Totals();var item=new HashMap<String,Object>();item.put("tradeId",23L);item.put("state","BET_AWAITING_SETTLEMENT");
            assertTrue(totals.accept(item));assertFalse(totals.accept(item));
        }
    }
}
