package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ExactGraphR24AndroidTest {
    private static final String SHADOW=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    private static final String TRADE=DbHelper.TABLE_TRADES;
    private static final String TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final String AUDIT=ResearchMainlineContributionAuditR922.TABLE;
    private static final String OLD="202611270881";
    private static final String NEW=MainlineFreezeProofR31.PREFIX+"current-experiment";
    static String sha(String x){return V51ChecksumEngine.sha256(x);}
    private static void add(SQLiteDatabase db,int i){
        String issue="20261127"+String.format(Locale.US,"%04d",881+i);
        String auth=sha("authorization"+i),rank=sha("rank"+i),draw=sha("test"+i),label=sha("test-label"+i);
        int trade=42+i;
        String prefix="R36_SETTLEMENT|"+draw+"|"+label+"|";
        String terminal=sha(prefix+sha("R36_REAL|"+trade+"|"+draw+"|9|0")+"|COMPLETED");
        db.execSQL("INSERT INTO r974_exact_real_receipt VALUES(?,?,?,?,?,?,?,?)",
                new Object[]{issue,NEW,sha("model"+i),sha("certificate"+i),sha("proof"+i),auth,trade,rank});
        db.execSQL("INSERT INTO "+TRADE+" VALUES(?,?,?,1,9,0,-1.0,'LOSS',4000,4000,'BET','REAL_TRADE',1,1,2,3)",
                new Object[]{trade,issue,auth});
        db.execSQL("INSERT INTO "+SHADOW+" VALUES(?,?,'bundle','contract',?,?,1000,?,1,'BET',1,1,2,3)",
                new Object[]{issue,auth,sha("canonical"+i),label,V51Repository.GAME_CODE});
        db.execSQL("INSERT INTO "+V51Repository.AUTH+" VALUES(?,?,'bundle','contract')",new Object[]{issue,auth});
        db.execSQL("INSERT INTO "+AUDIT+" VALUES(?,?,?,1)",new Object[]{issue,NEW,rank});
        db.execSQL("INSERT INTO "+TASK+" VALUES(?,'COMPLETED',?,?)",new Object[]{issue,draw,terminal});
        db.execSQL("INSERT INTO draws VALUES(?,0,2000,3000)",new Object[]{issue});
    }
    public static void setup(SQLiteDatabase db,int n){
        db.beginTransaction();
        try{
            R344SettlementProjectionTest.prepareRows(db);
            db.execSQL("INSERT INTO r30r1_proposal VALUES('newRun','proposalB',2)");
            db.execSQL("INSERT INTO r30r1_consume VALUES('proposalB','new-child')");
            db.execSQL("INSERT INTO r27_policy VALUES('new-child','ACTIVE')");
            db.execSQL("INSERT INTO r30_frozen_confirm VALUES('new-child','confirmationB','DONE',1,'current-experiment')");
            for(int i=1;i<=n;i++)add(db,i);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static Map<?,?> first(Map<String,Object> f){return (Map<?,?>)((List<?>)f.get("sourceRecords")).get(0);}
    static Map<String,Object> find(SQLiteDatabase db,String filter){
        return new OriginalResearchR24.Reader(db,"R18",filter,10).read(0);
    }
    static long count(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT total_changes()",null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    @Test public void noTradeIsLostAfterTheDisplayLimitAndExactFiltersDoNotWrite(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,80);long start=count(db);db.execSQL("PRAGMA query_only=ON");
            OriginalResearchR24.Reader r=new OriginalResearchR24.Reader(db,"R18",null,10);
            Set<Object> unique=new HashSet<>(),keys=new HashSet<>();Object snapshot=null;
            for(int i=0;i<9;i++){
                Map<String,Object> frame=r.read(i);
                assertEquals(81L,frame.get("totalRows"));assertEquals(81L,frame.get("distinctReceiptTrades"));
                assertEquals(2L,frame.get("distinctProposals"));assertEquals(9L,frame.get("pageCount"));
                if(i==0)snapshot=frame.get("snapshot");else assertEquals(snapshot,frame.get("snapshot"));
                for(Object item:(List<?>)frame.get("sourceRecords")){
                    Map<?,?> path=(Map<?,?>)item;
                    assertTrue(unique.add(path.get("tradeId")));assertTrue(keys.add(path.get("originalPathR24")));
                    assertEquals("SETTLED_EXACT",path.get("lastStage"));
                    if(i==8){assertEquals(OLD,path.get("targetIssue"));assertEquals(42L,path.get("tradeId"));}
                }
                for(Object item:(List<?>)frame.get("edges")){
                    Map<?,?> edge=(Map<?,?>)item;
                    assertTrue(unique.contains(edge.get("tradeId")));assertTrue(keys.contains(edge.get("originalPathR24")));
                }
            }
            assertEquals(81,unique.size());assertThrows(IllegalArgumentException.class,()->r.read(9));
            for(String k:Arrays.asList("fixture-experiment","fixture-auth",OLD,"42","proposal","child","confirmation",sha("model"),sha("certificate"))){
                Map<String,Object> f=find(db,k);assertEquals(k,1L,f.get("totalRows"));assertEquals(42L,first(f).get("tradeId"));
            }
            assertEquals(80L,find(db,NEW).get("totalRows"));
            assertEquals("EMPTY",find(db,"' OR 1=1 --").get("status"));
            assertEquals(start,count(db));
        }
    }
    @Test public void mutationStopsPaginationAndUnverifiedResultsNeverEarnASettlementEdge(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setup(db,2);
            OriginalResearchR24.Reader r=new OriginalResearchR24.Reader(db,"R18","",1);
            r.read(0);
            db.execSQL("UPDATE "+TRADE+" SET settled=0 WHERE _id=42");
            assertThrows(OriginalResearchR24.Changed.class,()->r.read(1));
            assertEquals("BET_AWAITING_SETTLEMENT",first(find(db,OLD)).get("lastStage"));
            db.execSQL("UPDATE "+TRADE+" SET settled=1");
            db.execSQL("UPDATE "+TASK+" SET settlement_hash='other' WHERE target_issue=?",new Object[]{OLD});
            Map<String,Object> f=find(db,OLD);
            assertEquals("SETTLEMENT_IDENTITY_UNKNOWN",first(f).get("lastStage"));
            assertFalse(((Map<?,?>)first(f).get("attributedRealSettlement")).containsKey("pnl"));
            db.execSQL("UPDATE r974_exact_real_receipt SET authorization_hash='changed' WHERE target_issue=?",new Object[]{OLD});
            Map<String,Object> wrong=find(db,OLD);
            assertNull(first(wrong).get("attributedRealSettlement"));
            assertEquals("ORIGINAL_AUTHORIZATION_TRADE_OR_RANK_MISMATCH",first(wrong).get("lastStage"));
            for(Object edge:(List<?>)wrong.get("edges"))
                assertNotEquals("EXACT_AUTHORITATIVE_SETTLEMENT_RECEIPT",((Map<?,?>)edge).get("label"));
            db.execSQL("DROP TABLE r974_exact_real_receipt");
            Map<String,Object> unavailable=find(db,"");
            assertEquals("SOURCE_UNAVAILABLE",unavailable.get("status"));assertNull(unavailable.get("distinctReceiptTrades"));
            db.execSQL("CREATE TABLE r974_exact_real_receipt(target_issue,candidate_id,model_hash,certificate_hash,proof_hash,authorization_hash,trade_id,action_hash)");
            db.execSQL("DELETE FROM r30r1_proposal");
            assertEquals("EMPTY",find(db,"").get("status"));
        }
    }
}
