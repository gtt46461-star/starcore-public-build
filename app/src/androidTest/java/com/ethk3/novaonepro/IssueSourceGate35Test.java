package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercise only the existing read side of the B11 gate against disposable original rows. */
public final class IssueSourceGate35Test {
    private static final String BASE="202612280530",TARGET="202612280531";
    private static final long P=StageClock.due(BASE);
    private static final String TABLE=SchemaRevisionR925.TABLE_FETCH_LEDGER;

    private static String read(SQLiteDatabase db,long request) throws Exception {
        var r=new AnalysisSingleFlightR36.Request(BASE,TARGET,1L,request,P+60000,"fixture",
                V51ChecksumEngine.sha256("request"),V51ChecksumEngine.sha256("history"));
        assertEquals(P+4000,r.cutoffR35());
        var method=Batch2GateEvidenceR926.class.getDeclaredMethod("sourceEvidence",
                SQLiteDatabase.class,AnalysisSingleFlightR36.Request.class);
        method.setAccessible(true);
        Object proof=method.invoke(null,db,r);
        var hash=proof.getClass().getDeclaredField("hash");
        hash.setAccessible(true);
        return (String)hash.get(proof);
    }
    private static void seed(SQLiteDatabase db){
        db.beginTransaction();
        try {
            insert(db);
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }
    private static void insert(SQLiteDatabase db){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
        DbHelper.ensureR35Schema(db);
        DbHelper.ensureR36Schema(db);
        DbHelper.ensureR906CriticalSchema(db);
        SchemaRevisionR925.ensureCriticalTables(db);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER)");
        db.execSQL("INSERT INTO draws VALUES(?,?,0)",new Object[]{BASE,P});
        String body=V51ChecksumEngine.sha256("one body");
        db.execSQL("INSERT INTO "+TABLE+"(request_id,method,endpoint,request_at,request_role,http_code,"
                +"provider,source_line,payload_hash,response_hash,latest_issue,received_at,first_available_at,"
                +"draw_at,status,clock_epoch,label_version,error_code) VALUES('id','GET','fixture',?,'LIVE',200,"
                +"?,?,?,?,?,?,?,?, 'HTTP_PAYLOAD_ACCEPTED',?,?,'')",new Object[]{P-400,
                AppConfig.API_LINE_PRIMARY,AppConfig.API_LINE_PRIMARY,body,body,BASE,P+3999,P+3999,P,
                V51ChecksumEngine.sha256("epoch"),FetchLedgerR925.SOURCE_EVENT_LABEL_VERSION});
    }
    @Test public void rejectedTransportOrUnboundTimeCannotCertifyTheInput()throws Exception {
        try(var db=SQLiteDatabase.create(null)){
            seed(db);
            String legal=read(db,P+3999);
            assertTrue(Batch2ContractCoreR926.isSha256(legal));
            assertEquals("",read(db,P+3998));
            java.util.List<String> leaked=new java.util.ArrayList<>();
            for(String change:new String[]{"request_role='BACKFILL'","request_role='UNKNOWN'",
                    "http_code=503","http_code=200.5","http_code=4294967496","response_hash='other'",
                    "source_line='BACKUP'","received_at=received_at-0.5","first_available_at=first_available_at-0.5",
                    "request_at=received_at+1","first_available_at=draw_at-1",
                    "draw_at=draw_at+0.5","status='PAYLOAD_REJECTED_BUSINESS'"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+TABLE+" SET "+change);
                    if(!read(db,P+3999).isEmpty())leaked.add(change);
                }finally{db.endTransaction();}
                assertEquals(legal,read(db,P+3999));
            }
            assertTrue("inadmissible B11 sources "+leaked,leaked.isEmpty());
        }
    }
    @Test public void deferredAuditNeverBindsAnObservationAtOrAfterTheFourSecondCut()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db);
            for(int late:new int[]{4000,4001,4900,59000}){
                db.execSQL("UPDATE "+TABLE+" SET received_at=?,first_available_at=?",new Object[]{P+late,P+late});
                assertEquals("late ms="+late,"",read(db,P+late));
            }
        }
    }
}
