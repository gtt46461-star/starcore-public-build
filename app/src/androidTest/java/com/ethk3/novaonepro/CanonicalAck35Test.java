package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisSeal35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.CanonicalAckR35.*;

public final class CanonicalAck35Test {
    static final long M=MONO-3700;
    static final String HASH=V51ChecksumEngine.sha256("fixture-record"), SNAP=V51ChecksumEngine.sha256("fixture-snapshot");
    static final String O=DbHelper.TABLE_R35_SHADOW_OBSERVATION;
    static final DatabaseCoordinator.TransactionContext TX=new DatabaseCoordinator.TransactionContext(
            "R36_CANONICAL",TARGET,V51ChecksumEngine.sha256("fixture-ack"));
    static Observed at(long end,long seen,long drift){
        return new Observed(P+end,M+end,P+end,M+end,P+seen,M+seen,drift,IssueTimelineWriterR30.bootId());
    }
    static void createSchema(SQLiteDatabase db){
        prepare(db,24);
        db.execSQL("CREATE TABLE b03_transaction_audit(idempotency_key TEXT PRIMARY KEY,operation,game_code,target_issue,transaction_hash,status,error_detail,created_at)");
        DOMAIN.ensure(db);
        assertEquals(LEGACY,state(db,TARGET,HASH));
        var a=create(db);
        tx(db,()->assertTrue(bind(db,a,OWNER,4000)));
        assertEquals(UNKNOWN,state(db,TARGET,HASH));
    }
    static void commit(SQLiteDatabase db){
        String history=text(db,"SELECT history_hash FROM "+Q);
        db.execSQL("INSERT INTO "+O+"(target_issue,game_code,base_issue,position,n1,n2,n3,lane,"
                +"decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,record_hash,created_at,"
                +"history_hash,snapshot_hash,request_at) VALUES(?,'Binance1-PK10',?,1,1,2,3,'FIXTURE','HOLD','NO',"
                +"'bundle','contract','auth',?,?,?,?,?)",new Object[]{TARGET,BASE,HASH,P+4100,history,SNAP,R.requestAt});
        AnalysisRequestStoreR36.markCanonicalCommittedWithinTransaction(db,R,OWNER,HASH,P+4100);
        within(db,TX,HASH,SNAP,"auth","HOLD","bundle",M+501,M+5000,P+4100,P+4200,M+4200);
        db.execSQL("INSERT INTO b03_transaction_audit VALUES(?,?,?,?,?,'COMMITTED','',?)",
                new Object[]{TX.idempotencyKey,TX.operation,TX.gameCode,TARGET,TX.transactionHash,P+4201});
    }
    static String observe(SQLiteDatabase db,Observed t){
        tx(db,()->record(db,TARGET,HASH,t,true));
        return state(db,TARGET,HASH);
    }
    @Test public void returnAndReadbackMustBothBeOnTime(){
        assertEquals(DURABLE,at(4998,5000,0).classify(P+501,P+4200,M+4200,P+5000,M+5000,IssueTimelineWriterR30.bootId()));
        assertEquals(LATE,at(5001,5001,0).classify(P+501,P+4200,M+4200,P+5000,M+5000,IssueTimelineWriterR30.bootId()));
        assertEquals(LATE,at(4999,5001,0).classify(P+501,P+4200,M+4200,P+5000,M+5000,IssueTimelineWriterR30.bootId()));
        assertEquals(SKEW,at(4999,4998,0).classify(P+501,P+4200,M+4200,P+5000,M+5000,IssueTimelineWriterR30.bootId()));
        assertEquals(SKEW,at(4999,5000,251).classify(P+501,P+4200,M+4200,P+5000,M+5000,IssueTimelineWriterR30.bootId()));
        assertEquals(SKEW,at(4999,5000,0).classify(P+501,P+4200,M+4200,P+5000,M+5000,"wrong-boot"));
        try(var db=SQLiteDatabase.create(null)){
            createSchema(db);
            tx(db,()->commit(db));
            assertEquals(UNKNOWN,state(db,TARGET,HASH));
            assertEquals(DURABLE,observe(db,at(5000,5000,0)));
            assertEquals("4499",text(db,"SELECT request_ms FROM "+ACK));
            assertEquals(INVALID,state(db,TARGET,SNAP));
            assertEquals(DURABLE,observe(db,at(8000,8001,0)));
            assertTrue(usable(state(db,TARGET,HASH)));
        }
    }
    @Test public void lostConfirmationCannotBeInferredAfterRestart()throws Exception{
        File f=File.createTempFile("acked35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                createSchema(db);
                db.beginTransaction();
                try{commit(db);}finally{db.endTransaction();}
                assertEquals("0",text(db,"SELECT count(*) FROM "+O));
                assertEquals("0",text(db,"SELECT count(*) FROM "+INTENT));
                tx(db,()->commit(db));
                db.beginTransaction();
                try{assertEquals(DURABLE,record(db,TARGET,HASH,at(4300,4301,0),true));}finally{db.endTransaction();}
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                DOMAIN.ensure(db);
                assertFalse(usable(state(db,TARGET,HASH)));
                assertEquals(LOST,observe(db,Observed.now(0,0,0,0)));
                assertEquals(LOST,observe(db,at(4600,4601,0)));
                assertEquals("0",text(db,"SELECT end_wall FROM "+ACK));
                assertEquals("1",text(db,"SELECT count(*) FROM "+O));
                assertEquals("1",text(db,"SELECT count(*) FROM "+ACK));
                assertEquals("CANONICAL_COMMITTED",text(db,"SELECT status FROM "+Q));
                assertFalse(usable(state(db,TARGET,HASH)));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void lateAcknowledgementAndConflictingReadbackQuarantineWithoutRewritingTradeTruth(){
        for(boolean bad:new boolean[]{true,false})try(var db=SQLiteDatabase.create(null)){
            createSchema(db);tx(db,()->commit(db));
            if(bad)db.execSQL("UPDATE b03_transaction_audit SET transaction_hash='other'");
            String status=observe(db,at(5001,5001,0));
            assertEquals(bad?INVALID:LATE,status);
            assertFalse(usable(status));
            assertEquals(status,observe(db,at(4400,4401,0)));
            for(String sql:new String[]{"UPDATE "+ACK+" SET status='DURABLE'","DELETE FROM "+ACK,
                    "INSERT OR REPLACE INTO "+ACK+" SELECT * FROM "+ACK}){
                try{db.execSQL(sql);fail(sql);}catch(android.database.sqlite.SQLiteException expected){}
            }
            db.execSQL("UPDATE "+O+" SET settled=1,actual_number=9,hit_label=0");
            assertEquals("0",text(db,"SELECT hit_label FROM "+O));
            assertEquals(HASH,text(db,"SELECT record_hash FROM "+O));
            assertEquals(status,state(db,TARGET,HASH));
            System.out.println("SYNTHETIC durable receipt "+status+" original kept="+text(db,"SELECT COUNT(*) FROM "+O));
        }
    }
}
