package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

public final class AnalysisAttempts35Test {
    static final String REQUEST=DbHelper.TABLE_R36_ANALYSIS_REQUEST;
    static final String ATTEMPT=AnalysisAttemptsR35.TABLE;
    static final AnalysisSingleFlightR36.Request R=request(TARGET,P+100,P+60000);
    static void tx(SQLiteDatabase db,Runnable unit){
        db.beginTransaction();
        try{unit.run();db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    static String text(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){return c.moveToFirst()?c.getString(0):"";}
    }
    static void create(SQLiteDatabase db){
        tx(db,()->{
            DbHelper.ensureR35Schema(db);DbHelper.ensureR36Schema(db);
            db.execSQL("INSERT INTO "+REQUEST+"(target_issue,base_issue,status,generation,request_at,deadline_at,request_hash) VALUES(?,?,'REQUESTED',1,?,?,?)",
                new Object[]{TARGET,BASE,R.requestAt,R.deadlineAt,R.requestHash});
        });
        AnalysisAttemptsR35.DOMAIN.ensure(db);
    }
    static void start(SQLiteDatabase db,long now){
        tx(db,()->db.execSQL("UPDATE "+REQUEST+" SET attempts=attempts+1,lease_owner='me',status='RUNNING',started_at=?"
                +" WHERE status IN ('REQUESTED','RETRY_WAIT') AND next_attempt_at<=?",new Object[]{now,now}));
        assertEquals("RUNNING",text(db,"SELECT status FROM "+REQUEST));
    }
    static AnalysisRequestStoreR36.TransitionResult finish(SQLiteDatabase db,long now,Throwable failure){
        return AnalysisAttemptsR35.exit(db,R,"me",now,failure.getMessage(),failure,false,false);
    }
    @Test public void afterFourWaitsTheFirstRealFaultIsStillRetryableAcrossReopen()throws Exception{
        File f=File.createTempFile("retry-r35",".db");
        try{
            for(int claim=1;claim<=7;claim++){
                final int n=claim;
                long now=P+100+new long[]{0,260,520,780,1040,2050,4060}[n-1];
                try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    if(n==1)create(db);else AnalysisAttemptsR35.DOMAIN.ensure(db);
                    assertEquals(Math.max(0,n-5),AnalysisAttemptsR35.faults(db,R));
                    start(db,now);
                    tx(db,()->{
                        var result=finish(db,now+1,n<=4?new AnalysisAttemptsR35.Waiting(BASE,n+11):
                                new ArithmeticException("NUMERIC_FAILURE"));
                        assertTrue(result.updated);
                        assertEquals(n==7?"FAILED_TERMINAL":"RETRY_WAIT",result.status);
                        if(n<7)assertEquals(now+1+(n<=4?250:n==5?1000:2000),result.retryAt);
                        System.out.println("SYNTHETIC Rev35 claim="+n+" status="+result.status+" faults="+
                            AnalysisAttemptsR35.faults(db,R)+" retryAt="+result.retryAt);
                    });
                }
            }
            try(var db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                AnalysisAttemptsR35.DOMAIN.verify(db);
                assertEquals("7",text(db,"SELECT attempts FROM "+REQUEST));
                assertEquals("4",text(db,"SELECT COUNT(*) FROM "+ATTEMPT+" WHERE disposition='WAIT_HISTORY' AND charged=0"));
                assertEquals("3",text(db,"SELECT SUM(charged) FROM "+ATTEMPT));
                assertTrue(text(db,"SELECT first_error_code FROM "+REQUEST).contains("contiguous=12"));
                assertEquals("202612250515",text(db,"SELECT gap FROM "+ATTEMPT+" WHERE claim=1"));
                assertEquals("NUMERIC_FAILURE",text(db,"SELECT error_code FROM "+REQUEST));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void historyArrivalCannotResetAnotherGenerationOrBoundInput(){
        try(var db=SQLiteDatabase.create(null)){
            create(db);start(db,P+500);
            tx(db,()->{
                assertFalse(AnalysisAttemptsR35.exit(db,R,"stale",P+502,"boom",null,false,false).updated);
                assertTrue(finish(db,P+503,new AnalysisAttemptsR35.Waiting(BASE,23)).updated);
            });
            var stale=new AnalysisSingleFlightR36.Request(BASE,TARGET,2,R.requestAt,R.deadlineAt,"",R.requestHash,"");
            tx(db,()->{
                assertFalse(AnalysisAttemptsR35.wake(db,stale,P+509));
                assertFalse(AnalysisAttemptsR35.wake(db,R,P+4000));
                assertTrue(AnalysisAttemptsR35.wake(db,R,P+509));
                assertFalse(AnalysisAttemptsR35.wake(db,R,P+510));
            });
            start(db,P+509);
            tx(db,()->{
                finish(db,P+510,new AnalysisAttemptsR35.Waiting(BASE,23));
                db.execSQL("UPDATE "+REQUEST+" SET history_hash='historical'");
                assertFalse(AnalysisAttemptsR35.wake(db,R,P+512));
            });
            assertEquals("2",text(db,"SELECT COUNT(*) FROM "+ATTEMPT));
            assertEquals(0,AnalysisAttemptsR35.faults(db,R));
        }
    }
    @Test public void interruptedTransactionCannotChargeOrWakeAndLateInputCannotRearm(){
        try(var db=SQLiteDatabase.create(null)){
            create(db);start(db,P+120);
            db.execSQL("CREATE TRIGGER abort_release BEFORE UPDATE ON "+REQUEST+" BEGIN SELECT RAISE(ABORT,'fixture'); END");
            assertThrows(RuntimeException.class,()->tx(db,()->finish(db,P+200,new ArithmeticException("FAIL"))));
            assertEquals("RUNNING",text(db,"SELECT status FROM "+REQUEST));
            assertEquals("0",text(db,"SELECT COUNT(*) FROM "+ATTEMPT));
            db.execSQL("DROP TRIGGER abort_release");
            tx(db,()->assertEquals("EXPIRED",finish(db,P+4000,new AnalysisAttemptsR35.Waiting(BASE,13)).status));
            for(String sql:new String[]{"DELETE FROM "+ATTEMPT,"UPDATE "+ATTEMPT+" SET reason='changed'",
                    "INSERT OR REPLACE INTO "+ATTEMPT+" SELECT * FROM "+ATTEMPT})
                assertThrows(RuntimeException.class,()->db.execSQL(sql));
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+ATTEMPT));
            assertEquals(0,AnalysisAttemptsR35.faults(db,R));
            db.execSQL("CREATE TRIGGER foreign_attachment BEFORE DELETE ON "+ATTEMPT+" BEGIN SELECT 1; END");
            assertThrows(IllegalStateException.class,()->AnalysisAttemptsR35.DOMAIN.ensure(db));
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+ATTEMPT));
        }
    }
    @Test public void unchargedCasesAreDistinctAndCannotSwallowRealErrors(){
        assertEquals("RETRY_LATER",AnalysisAttemptsR35.disposition("",new IllegalStateException("database is locked")));
        assertEquals("CANCELLED",AnalysisAttemptsR35.disposition("",new InterruptedException("stop")));
        assertEquals("STALE_OWNER",AnalysisAttemptsR35.disposition("R31_DEPENDENCY_",new IllegalArgumentException("FENCE_LOST")));
        assertEquals("FAULT",AnalysisAttemptsR35.disposition("R31_DEPENDENCY_",new ArithmeticException("divide by zero")));
        assertEquals("RESOURCE_EXIT",AnalysisAttemptsR35.disposition("WORKER_THREAD_DIED_BEFORE_COMMIT",null));
        assertEquals("FATAL",AnalysisAttemptsR35.disposition("",new IllegalStateException("SQLITE_FULL")));
    }
    @Test public void expiredActualTimeAndLaterIssueCannotStealTheCurrentEarlySlot(){
        try(var db=SQLiteDatabase.create(null)){
            create(db);
            db.execSQL("INSERT INTO "+REQUEST+"(target_issue,base_issue,status,generation,request_at,deadline_at,request_hash) VALUES(?,?,'RETRY_WAIT',2,?,?,?)",
                    new Object[]{BASE,TargetIssueResolver.previous(BASE),P-58000,P+999,V51ChecksumEngine.sha256(BASE)});
            assertNull(AnalysisRequestStoreR36.latestRunnableR35(db,P+99));
            assertEquals(TARGET,AnalysisRequestStoreR36.latestRunnableR35(db,P+200).targetIssue);
            assertEquals(TARGET,AnalysisRequestStoreR36.latestRunnableR35(db,P+3999).targetIssue);
            assertNull(AnalysisRequestStoreR36.latestRunnableR35(db,P+4000));
            db.execSQL("UPDATE "+REQUEST+" SET history_hash=?",new Object[]{V51ChecksumEngine.sha256("bound")});
            assertEquals(TARGET,AnalysisRequestStoreR36.latestRunnableR35(db,P+4999).targetIssue);
            assertNull(AnalysisRequestStoreR36.latestRunnableR35(db,P+5000));
            assertEquals("2",text(db,"SELECT count(*) FROM "+REQUEST));
        }
    }
}
