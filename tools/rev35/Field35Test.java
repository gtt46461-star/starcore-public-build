package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.lang.reflect.Method;
import java.util.*;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class Field35Test {
    @Rule public final TemporaryFolder dir = new TemporaryFolder();

    @Test public void cannotCreditAnotherPayloadWithSameBusinessKey() throws Exception {
        File path=dir.newFile();
        String issue="202612250528";
        RuntimeEventLedgerR926.Event a=event(issue,"source_1","shared"), b=event(issue,"source_2","shared");
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)) {
            db.beginTransaction();
            try {
                RuntimeEventLedgerR926.ensureSchema(db);
                RuntimeObservationScopeR341.installWithinTransaction(db);
                assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,a));
                RuntimeEventLedgerR926.enqueueExternal(db,b);
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            int n=RuntimeEventLedgerR926.drainOutbox(db,1);
            System.out.println("SYNTHETIC event conflict "+issue+" acknowledged="+n);
            assertEquals(0,n);
            RuntimeEventLedgerR926.enqueueExternal(db,event("202612250529","payload","independent"));
            assertEquals(1,RuntimeEventLedgerR926.drainOutbox(db,1));
            assertEquals(0,RuntimeEventLedgerR926.drainOutbox(db,10));
            assertTrue(RuntimeEventLedgerR926.exportText(db,10).contains(issue+"|"));
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.getPath(),null,1);
            Cursor c=db.rawQuery("SELECT payload_hash,status,attempts,last_error FROM "+RuntimeEventLedgerR926.TABLE_OUTBOX+
                    " WHERE dedup_key='shared'",null)) {
            assertTrue(c.moveToFirst());
            assertEquals(b.payloadHash,c.getString(0));assertEquals("PENDING",c.getString(1));
            assertEquals(2,c.getInt(2));assertTrue(c.getString(3).contains("CONFLICT"));
            assertEquals(a.eventId(),RuntimeEventLedgerR926.readProjection(db,issue).lastEventId);
            assertEquals(1,RuntimeEventLedgerR926.readProjection(db,"202612250529").requestSeen);
        }
    }
    @Test public void replayOriginalAfterCommitBeforeConfirmation() throws Exception {
        File path=dir.newFile();
        var event=event("202612250531","payload","same");
        var other=event("202612250531","conflict","same");
        for(int phase=0;phase<3;phase++) {
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)) {
                db.beginTransaction();
                try {
                    if(phase==0) {
                        RuntimeEventLedgerR926.ensureSchema(db);
                        RuntimeObservationScopeR341.installWithinTransaction(db);
                    }
                    assertTrue(RuntimeExternalEventWriterR926.handoff(db,event));
                    assertFalse(RuntimeExternalEventWriterR926.handoff(db,other));
                    if(phase==1) assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,event));
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
                if(phase==2) {
                    assertEquals(1,RuntimeEventLedgerR926.drainOutbox(db,1));
                    assertEquals(0,RuntimeEventLedgerR926.drainOutbox(db,1));
                }
            }
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.getPath(),null,1);
            Cursor c=db.rawQuery("SELECT count(*),max(payload_hash) FROM "+RuntimeEventLedgerR926.TABLE_EVENT,null)){
            assertTrue(c.moveToFirst());assertEquals(1,c.getInt(0));assertEquals(event.payloadHash,c.getString(1));
            assertTrue(RuntimeEventLedgerR926.hasOriginalReceipt(db,event));
            assertFalse(RuntimeEventLedgerR926.hasOriginalReceipt(db,other));
            System.out.println("SYNTHETIC reopen same events="+c.getInt(0)+" hash="+c.getString(1));
        }
    }
    private static RuntimeEventLedgerR926.Event event(String issue,String payload,String key){
        return RuntimeEventLedgerR926.Event.replay("",issue,"fixture","attempt","REQUESTED","REQUESTED",1,
                payload,"host",key,123L);
    }
    @Test public void firstRejectionSurvivesRetryAndReopen() throws Exception {
        File path=dir.newFile();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(path,null)) {
            db.execSQL("CREATE TABLE v57_analysis_request_r36(target_issue TEXT PRIMARY KEY,status TEXT,attempts INTEGER,"+
                "request_at INTEGER,deadline_at INTEGER,last_transition_at INTEGER,error_code TEXT,first_error_code TEXT,"+
                "last_stage TEXT,generation INTEGER,request_hash TEXT,history_hash TEXT,repair_version TEXT)");
            int index=0;
            for(String reason:new String[]{"HISTORY_LT_24","LEARNING_PENDING","MISSING_SCHEMA","UNKNOWN_TRIGGER","NO_LABEL","REPORT_TIMEOUT"}) {
                db.execSQL("INSERT INTO v57_analysis_request_r36 VALUES(?, 'RETRY_WAIT',2,100,200,201,'LOCK_TIMEOUT',?,'BACKOFF',3,?,?,?)",
                    new Object[]{"20261225052"+index++,reason,V51ChecksumEngine.sha256(reason),V51ChecksumEngine.sha256("history"),"fixture35"});
            }
        }
        String a=read(path),b=read(path);
        System.out.println("SYNTHETIC failure-index "+a);
        assertEquals(a,b);
        assertTrue(a.contains("first_error=HISTORY_LT_24"));
        assertTrue(a.contains("deadline_exceeded=1"));
        assertTrue(a.contains("generation=3"));
        assertTrue(a.contains(V51ChecksumEngine.sha256("HISTORY_LT_24")));
        assertTrue(a.contains("first_error=REPORT_TIMEOUT"));
    }
    private static String read(File path)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.getPath(),null,1)) {
            Method m=RuntimeAttemptObservabilityR926.class.getDeclaredMethod("appendRecentFailures",
                    SQLiteDatabase.class,StringBuilder.class,long.class);
            m.setAccessible(true);
            StringBuilder out=new StringBuilder();
            m.invoke(null,db,out,0L);
            return out.toString();
        }
    }
    @Test public void reproduceShortCycleAtRealEngine(){
        for(int depth:new int[]{12,13,23,24}){
            V51Models.DrawFrame[] frames=new V51Models.DrawFrame[depth];
            for(int i=0;i<depth;i++)frames[i]=new V51Models.DrawFrame("202612250"+(516+i),
                    new int[]{1,2,3,4,5,6,7,8,9,10},1000000+60000L*i);
            var cycle=new CycleRhythmEngine().buildB05Evidence(frames);
            System.out.println("SYNTHETIC history="+depth+" legacyReadable="+R36AnalysisHistoryPolicyR364.legacyReadable(depth)+
                    " live="+R36AnalysisHistoryPolicyR364.usable(depth)+
                    " cycleValid="+cycle.valid+" "+cycle.detail);
            assertEquals(depth>=24,cycle.valid);
            if(depth<24)assertEquals("HISTORY_LT_24",cycle.detail);
        }
    }
}
