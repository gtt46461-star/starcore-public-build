package com.ethk3.novaonepro;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.LegacyHandoffR24.*;
import static com.ethk3.novaonepro.ResearchLearningContinuityR912.*;
import static org.junit.Assert.*;

/** Isolated, manufactured cross-check rows. No permission state or formal ledger. */
@RunWith(AndroidJUnit4.class)
public final class LegacyHandoffR24AndroidTest {
    static final String CORE=DbHelper.TABLE_R36_SETTLEMENT_TASK,MIRROR=DbHelper.TABLE_R906_ISSUE_CLOSURE;
    static final String Q=ResearchTaskQueueR967.TABLE,OUT=DbHelper.TABLE_R906_SETTLEMENT_OUTBOX;
    static final long START=TargetIssueResolver.sequenceOrdinalSU1("202601010001");
    static String hash(String x){return V51ChecksumEngine.sha256(x);}
    static String issue(int i){return TargetIssueResolver.fromSequenceOrdinalSU1(START+i);}
    static void tx(SQLiteDatabase db,Runnable r){
        db.beginTransactionNonExclusive();
        try{r.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void denied(Runnable r,String reason){
        try{r.run();fail(reason);}
        catch(RuntimeException e){assertTrue(e.toString(),String.valueOf(e.getMessage()).contains(reason));}
    }
    static void setup(SQLiteDatabase db){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_DRAWS+"(issue TEXT PRIMARY KEY,dirty,open_time,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
        db.execSQL("CREATE TABLE "+CORE+"(target_issue TEXT PRIMARY KEY,status,draw_hash,settlement_hash)");
        db.execSQL("CREATE TABLE "+MIRROR+"(target_issue TEXT PRIMARY KEY,draw_hash,settlement_hash,previous_task_status,"
                +"predraw_record_hash,oos_record_hash,eligibility,core_status,actual_number,hit_label,completed_at,record_hash)");
        db.execSQL("CREATE TABLE r27_live_frozen(target_issue TEXT PRIMARY KEY,target_ordinal INTEGER,position,n1,n2,n3,"
                +"frozen_at,deadline_at,settled_at,hit,policy_hash,status)");
        db.execSQL("CREATE TABLE "+OUT+"(target_issue TEXT,event_type,subject_id,payload_hash,status,event_id)");
        ResearchTaskQueueR967.schema(db);install(db);
    }
    static void fixture(SQLiteDatabase db,int i){
        String s=issue(i);
        Models.Draw d=new Models.Draw();d.issue=s;d.openTime=1767225600000L+60000L*i;
        for(int j=0;j<10;j++)d.numbers[j]=j+1;
        String draw=DrawHashR36.sha256V2(d),settled=hash("settled"+s);
        boolean predicted=i==0;
        String status=predicted?"COMPLETED":SettlementTaskStoreR36.NO_PREDRAW_CANONICAL_TERMINAL;
        IssueClosureContractR906.Receipt r=new IssueClosureContractR906.Receipt(s,draw,
                predicted?hash("predraw"):"",predicted?hash("oos"):"",settled,
                predicted?IssueClosureContractR906.Eligibility.ELIGIBLE_PREDRAW:IssueClosureContractR906.Eligibility.EXCLUDED_NO_PREDRAW,
                predicted?IssueClosureContractR906.CoreStatus.COMPLETED:IssueClosureContractR906.CoreStatus.EXCLUDED,
                predicted?1:0,predicted?1:-1,d.openTime+1);
        db.execSQL("INSERT INTO "+DbHelper.TABLE_DRAWS+" VALUES(?,0,?,1,2,3,4,5,6,7,8,9,10)",new Object[]{s,d.openTime});
        db.execSQL("INSERT INTO "+CORE+" VALUES(?,?,?,?)",new Object[]{s,status,draw,settled});
        db.execSQL("INSERT INTO "+MIRROR+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{s,draw,settled,status,r.predrawHash,r.oosHash,r.eligibility.name(),r.status.name(),r.actualNumber,r.hitLabel,r.completedAt,r.recordHash});
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,1,1,2,3,?,?,?,1,?,'FROZEN')",
                new Object[]{s,START+i,d.openTime-9000,d.openTime-5000,d.openTime+100,hash("policy")});
        for(int lane=2;lane<=3;lane++){
            String key="lane:"+lane,seq=""+i;
            String input=hash("R967_MAINTENANCE_REVIEW_ONLY|"+key+'|'+s+'|'+seq);
            String task=ResearchTaskQueueR967.naturalKey("MAINTENANCE",key,s,seq);
            db.execSQL("INSERT INTO "+Q+"(kind,task_id,candidate_id,target_issue,stream_seq,input_hash,authority_ref,generation,"
                    +"status,result_hash,created_at,updated_at) VALUES('MAINTENANCE',?,?,?,?,?,?,1,'COMPLETED',?,?,?)",
                    new Object[]{task,key,s,seq,input,"MAINTENANCE_WATERMARK:"+s,hash("test"+task),d.openTime,d.openTime+50});
        }
        if(predicted)for(int j=0;j<2;j++){
            String type=j==0?"RESEARCH_COMPACT_LABEL":"DEFERRED_ACTION_EVIDENCE";
            String subject=j==0?"PRODUCTION":"1200_ACTION_SPACE",payload=j==0?r.oosHash:r.settlementHash;
            db.execSQL("INSERT INTO "+OUT+" VALUES(?,?,?,?,'DONE',?)",
                    new Object[]{s,type,subject,payload,SettlementOutboxR906.eventId(type,s,subject,payload)});
        }
    }
    @Test public void compareAndSetReopenAndRejectCorrectionsEvenWith1440()throws Exception{
        Context ctx=ApplicationProvider.getApplicationContext();
        File f=File.createTempFile("ow05-r24-",".db",ctx.getCacheDir());
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertTrue(db.enableWriteAheadLogging());
                tx(db,()->{setup(db);for(int i=0;i<1439;i++)fixture(db,i);});
                String token=switchToken(db);assertEquals("1|default",token);
                denied(()->inspect(db,0),"1439");
                tx(db,()->fixture(db,1439));
                db.execSQL("UPDATE r27_live_frozen SET hit=0 WHERE target_issue=?",new Object[]{issue(3)});
                denied(()->inspect(db,0),"差异");
                db.execSQL("UPDATE r27_live_frozen SET hit=1 WHERE target_issue=?",new Object[]{issue(3)});
                db.execSQL("UPDATE "+OUT+" SET status='PENDING'");
                denied(()->inspect(db,0),"反馈");
                db.execSQL("UPDATE "+OUT+" SET status='DONE'");
                try(SQLiteDatabase reader=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS)){
                    long v=version(reader);
                    Witness evidence=inspect(reader,0);
                    assertEquals(issue(0),evidence.first);assertEquals(issue(1439),evidence.last);
                    tx(db,()->ResearchTaskQueueR967.enqueue(db,"MAINTENANCE","lane:14",issue(1439),"queue",hash("test"),"test"));
                    denied(()->tx(db,()->commit(db,reader,v,token,evidence)),"更新");
                    long v2=version(reader);
                    denied(()->tx(db,()->commit(db,reader,v2,token,evidence)),"交接完毕");
                    assertEquals(token,switchToken(db));
                    tx(db,()->{
                        ResearchTaskQueueR967.Lease task=ResearchTaskQueueR967.claim(db,"MAINTENANCE",System.currentTimeMillis());
                        assertNotNull(task);ResearchTaskQueueR967.complete(db,task,hash("receipt"));
                    });
                    long stable=version(reader);
                    Witness fresh=inspect(reader,0);
                    assertEquals(evidence.hash,fresh.hash);
                    tx(db,()->commit(db,reader,stable,token,fresh));
                    denied(()->tx(db,()->commit(db,reader,stable,token,fresh)),"已经改变");
                    assertFalse(legacyEnabled(db));
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertFalse(legacyEnabled(db));
                for(int k:new int[]{0,2,3,13})assertTrue(allowed(false,k));
                assertFalse(allowed(false,14));
                String token=switchToken(db);
                db.beginTransaction();
                try{commit(db,null,-1,token,null);}finally{db.endTransaction();}
                assertEquals(token,switchToken(db));
                tx(db,()->commit(db,null,-1,token,null));
                assertTrue(legacyEnabled(db));
                try(Cursor c=db.rawQuery("SELECT count(*),sum(matched) FROM "+JOURNAL,null)){
                    assertTrue(c.moveToFirst());assertEquals(2,c.getInt(0));assertEquals(1440,c.getInt(1));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
