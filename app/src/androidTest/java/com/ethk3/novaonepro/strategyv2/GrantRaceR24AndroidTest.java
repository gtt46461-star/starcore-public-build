package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.count;
import static com.ethk3.novaonepro.strategyv2.GrantR24.*;
import static com.ethk3.novaonepro.strategyv2.GrantPacketR24.*;

@RunWith(AndroidJUnit4.class)
public final class GrantRaceR24AndroidTest {
    private static GrantR24 prepare(SQLiteDatabase db){
        for(String sql:GrantR24.DDL)db.execSQL(sql);
        GrantPacketR24.install(db);
        db.execSQL("CREATE TABLE r26_session(session_id TEXT PRIMARY KEY,state TEXT)");
        String version=GrantR24.version("run","session","r27-atoms","view");
        db.execSQL("INSERT INTO "+TABLE+" VALUES(1,?,'session','r27-atoms','run','R16','view','',200,200,NULL,1)",
                new Object[]{version});
        return prior(db,"session","r27-atoms");
    }
    private static void row(SQLiteDatabase db,GrantR24 grant,int seq,long cpu){
        String proof=ExecutionGrantR24.proof(grant.token,1,seq,200,0,2,"NORMAL",cpu,1,"PROGRESS",null,seq+1);
        db.execSQL("INSERT INTO "+EXEC+" VALUES(1,1,?,200,0,2,'NORMAL',?,1,'PROGRESS',NULL,?,?)",
                new Object[]{seq,cpu,seq+1,proof});
    }
    private static void conflict(SQLiteDatabase db,Pending p,String reason)throws Exception{
        try{apply(db,p.batch);fail("damaged grant archive accepted");}
        catch(IllegalArgumentException error){assertTrue(error.getMessage(),error.getMessage().contains(reason));}
    }
    @Test public void suspendedWorkersNeverCountOrDeleteAnExecutionTwice()throws Exception{
        for(boolean early:new boolean[]{true,false})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            GrantR24 grant=prepare(db);
            for(int i=1;i<=32;i++)row(db,grant,i,100+i);
            Pending small=next(db);
            for(int i=33;i<=97;i++)row(db,grant,i,100+i);
            Pending page=next(db),other=next(db);
            assertEquals(page.receipt,other.receipt);
            apply(db,(early?small:page).batch);
            apply(db,(early?page:small).batch);
            apply(db,other.batch);
            assertEquals("1",count(db,PAGE));
            assertEquals(early?"65":"1",count(db,EXEC));
            Pending last=next(db);
            apply(db,last.batch);
            apply(db,small.batch);
            apply(db,page.batch);
            assertNull(next(db));
            assertEquals("2",count(db,PAGE));assertEquals("0",count(db,EXEC));
            int seen=0;
            try(Cursor q=db.rawQuery("SELECT "+PACKED+" FROM "+PAGE+" ORDER BY first_seq",null)){
                while(q.moveToNext())for(Row item:open(q,grant)){
                    assertEquals(++seen,item.seq);assertEquals(100+seen,(long)item.cpu);
                }
            }
            assertEquals(97,seen);
            db.execSQL("UPDATE "+PAGE+" SET original=zeroblob(8) WHERE first_seq=1");
            conflict(db,early?small:page,"PACKET_DIGEST");
        }
    }

    @Test public void earlierMissingOrChangedSourcesAbortWithoutLoss()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            GrantR24 grant=prepare(db);
            row(db,grant,2,20);row(db,grant,3,30);
            Pending stale=next(db);
            row(db,grant,1,10);
            conflict(db,stale,"PAGE_CAS");
            assertEquals("0",count(db,PAGE));assertEquals("3",count(db,EXEC));
            Pending first=next(db);
            db.execSQL("DELETE FROM "+EXEC+" WHERE seq=2");
            conflict(db,first,"PAGE_CAS");
            row(db,grant,2,40);
            conflict(db,first,"PAGE_CAS");
            Pending changed=next(db);
            apply(db,changed.batch);
            conflict(db,first,"SEALED_EXECUTION_CONFLICT");
            row(db,grant,2,40);
            conflict(db,changed,"SEALED_EXECUTION_OVERLAP");
            assertEquals("1",count(db,EXEC));assertEquals("1",count(db,PAGE));
        }
    }

    @Test public void emptyDecisionIsReusableOnlyForExactCurrentSubjectlessTarget(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_live_shadow(policy_hash TEXT PRIMARY KEY,status TEXT)");
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
            var result=new StablePoolR24(55L,null).decide(java.util.Collections.emptyList());
            String saved=LiveShadowsR27.projectionR24(result,"",0,0L,3000);
            db.execSQL("INSERT INTO r27_chart_cache VALUES('mainline','choice',?,3000)",new Object[]{saved});
            assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"contract"));
            db.beginTransaction();
            try{
                MainlineChoiceStoreR31.ensureSchemaR31(db);
                MainlineChoiceStoreR31.appendChoice(db,null,null,"contract","","",9,56,2,3000);
                assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"contract"));
                MainlineChoiceStoreR31.switchToTypedRead(db,3000);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            db.execSQL("INSERT INTO r27_live_shadow VALUES('random','CONTROL_I00'),('preview','OBSERVE_REPAIR1')");
            assertTrue(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"contract"));
            assertNull(MainlineChoiceStoreR31.effectiveChoice(db,3001));
            assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,57,9,"contract"));
            assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,56,10,"contract"));
            assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"changed"));
            db.execSQL("INSERT INTO r27_live_shadow VALUES('subject','ACTIVE_REPAIR1')");
            assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"contract"));
            db.execSQL("UPDATE r27_live_shadow SET status='ACTIVE' WHERE policy_hash='subject'");
            assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"contract"));
            db.execSQL("UPDATE r27_live_shadow SET status='RETIRED' WHERE policy_hash='subject'");
            assertTrue(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"contract"));
            db.execSQL("UPDATE r27_chart_cache SET payload_json='{}'");
            assertFalse(LiveShadowsR27.emptyAlreadyReportedR24(db,56,9,"contract"));
            assertEquals("1",count(db,"r31_mainline_choice"));
            assertNull(MainlineChoiceStoreR31.effectiveChoice(db,3001));
        }
    }
}
