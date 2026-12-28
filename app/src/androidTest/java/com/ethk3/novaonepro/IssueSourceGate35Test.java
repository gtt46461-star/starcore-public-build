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
        seed(db,3999);
    }
    private static void seed(SQLiteDatabase db,int offset){
        SourceHistory35Test.schema(db);
        AnalysisAttempts35Test.tx(db,()->{
            Models.Draw d=HistoryContract35Test.rows(BASE,1).get(0);
            d.fetchTime=P+offset;
            d.sourceLine=AppConfig.API_LINE_PRIMARY;
            SourceHistory35Test.add(db,d,true,d.fetchTime);
            for(String field:new String[]{"provider TEXT","first_available_at INTEGER",
                    "draw_at INTEGER","clock_epoch TEXT","label_version TEXT","error_code TEXT"})
                db.execSQL("ALTER TABLE "+TABLE+" ADD COLUMN "+field);
            db.execSQL("UPDATE "+TABLE+" SET provider=source_line,request_at=?,draw_at=?,"
                    +"received_at=?,first_available_at=?,request_role='LIVE',clock_epoch=?,label_version=?,error_code=''",
                    new Object[]{P-400,P,d.fetchTime,d.fetchTime,V51ChecksumEngine.sha256("epoch"),
                            FetchLedgerR925.SOURCE_EVENT_LABEL_VERSION});
        });
    }
    @Test public void onlyTheOriginalValidatedBindingCanProveTheInput()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db,2480);
            String original=read(db,P+3999);
            assertTrue(Batch2ContractCoreR926.isSha256(original));
            String clone="INSERT INTO "+TABLE+" SELECT 'other',http_code,endpoint,source_line,status,"
                    +"payload_hash,response_hash,request_at,received_at+1,received_mono_ms+1,received_boot_id,"
                    +"latest_issue,request_role,method,provider,first_available_at+1,draw_at,clock_epoch,label_version,error_code"
                    +" FROM "+TABLE+" WHERE request_id=?";
            db.execSQL(clone,new Object[]{"transport-"+BASE});
            assertEquals("a second request changed the original data evidence",original,read(db,P+3999));
            db.execSQL("UPDATE "+TABLE+" SET request_role='BACKFILL' WHERE request_id=?",new Object[]{"transport-"+BASE});
            assertEquals("a newer live request replaced the original backfill","",read(db,P+3999));
        }
    }
    @Test public void rejectedCanonicalEditsNeverGrantDataEvidence()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            seed(db,800);
            String original=read(db,P+3999);
            assertTrue(Batch2ContractCoreR926.isSha256(original));
            java.util.List<String> leaked=new java.util.ArrayList<>();
            for(String change:new String[]{"draws SET dirty=1","draws SET n4=n5","draws SET first_seen_at=fetch_time+1",
                    SourceHistory35Test.C+" SET conflict_count=1",TABLE+" SET endpoint='https://example.invalid'",
                    TABLE+" SET received_mono_ms=0",TABLE+" SET payload_hash=clock_epoch,response_hash=clock_epoch",
                    TABLE+" SET method='DELETE'",TABLE+" SET received_at=received_at+1"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+change);
                    if(!read(db,P+3999).isEmpty())leaked.add(change);
                }finally{db.endTransaction();}
                assertEquals(original,read(db,P+3999));
            }
            assertTrue("mutated canonical inputs "+leaked,leaked.isEmpty());
        }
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
        for(int late:new int[]{4000,4001,4900,59000}){
            try(var db=SQLiteDatabase.create(null)){
                seed(db,late);
                assertEquals("late ms="+late,"",read(db,P+late));
            }
        }
    }
}
