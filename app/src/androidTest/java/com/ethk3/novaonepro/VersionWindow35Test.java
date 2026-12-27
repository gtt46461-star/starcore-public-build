package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.AnalysisSeal35Test.*;

public final class VersionWindow35Test {
    static final String OLD="e60d20a39ad3fcd6173761779d892e885d47242a";
    static final String THIS="1f9d12729ddc001c91bbb669ff684b703f995919";
    static final String FIELD414="85158ae5eda44168a1201c461ed60927cc3c5fde5c9802344d5a26268429f0d1";
    static final String RELEASE=ReleaseManifestR926.MANIFEST_SHA256;
    static final String ES=RuntimeObservationScopeR341.EVENT_SCOPE;
    static final String E=RuntimeEventLedgerR926.TABLE_EVENT;
    static RuntimeObservationScopeR341 scope(SQLiteDatabase db,String sha){
        // The actual immutable HISTORY_BOUND event is timestamped on the device.
        // Take the observation after setup, even if earlier tests took minutes.
        return scopeAt(db,sha,Math.max(P+60000,System.currentTimeMillis()));
    }
    static RuntimeObservationScopeR341 scopeAt(SQLiteDatabase db,String sha,long wall){
        return new RuntimeObservationScopeR341(RELEASE,THIS,"process35","boot35",
                RuntimeObservationScopeR341.databaseIdentity(db),wall,100000L,sha);
    }
    static void event(SQLiteDatabase db,String version,String issue,String attempt,String type,String stage,
                      String detail,String dedup,long wall){
        String epoch=attempt.isEmpty()?"":"1";
        var e=RuntimeEventLedgerR926.Event.replay("",issue,epoch,attempt,type,stage,20,detail,
                "AutoFetchService",dedup,wall);
        assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,e));
        if(version!=null)db.execSQL("INSERT INTO "+ES+" VALUES(?,?,?,'producer','boot',?,500,?)",
                new Object[]{e.eventId(),OLD.equals(version)?FIELD414:RELEASE,version,RuntimeObservationScopeR341.databaseIdentity(db),wall});
    }
    static void populated(SQLiteDatabase db){populated(db,false);}
    private static void populated(SQLiteDatabase db,boolean late){
        CanonicalAck35Test.createSchema(db);
        AnalysisAttemptsR35.DOMAIN.ensure(db);
        EngineEvidenceR35.DOMAIN.ensure(db);
        SettlementReceiptR35.DOMAIN.ensure(db);
        tx(db,()->{
            String bundle=text(db,"SELECT bundle FROM r35_analysis_binding");
            String hx=text(db,"SELECT history_hash FROM "+Q);
            var tx=CanonicalAck35Test.TX;
            db.execSQL("INSERT INTO "+CanonicalAck35Test.O+"(target_issue,game_code,base_issue,position,n1,n2,n3,lane,"+
                    "decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,record_hash,created_at,"+
                    "history_hash,snapshot_hash,request_at) VALUES(?,?,?,1,1,2,3,'FIXTURE','HOLD','NO',?,'contract','auth',?,?,?,?,?)",
                    new Object[]{TARGET,ReleaseManifestR926.GAME_CODE,BASE,bundle,CanonicalAck35Test.HASH,
                            P+4100,hx,CanonicalAck35Test.SNAP,R.requestAt});
            AnalysisRequestStoreR36.markCanonicalCommittedWithinTransaction(db,R,OWNER,CanonicalAck35Test.HASH,P+4100);
            long m=CanonicalAck35Test.M;
            CanonicalAckR35.within(db,tx,CanonicalAck35Test.HASH,CanonicalAck35Test.SNAP,"auth","HOLD",bundle,
                    m+501,m+5000,P+4100,P+4200,m+4200);
            db.execSQL("INSERT INTO b03_transaction_audit VALUES(?,?,?,?,?,'COMMITTED','',?)",
                    new Object[]{tx.idempotencyKey,tx.operation,tx.gameCode,TARGET,tx.transactionHash,P+4201});
            String earlier=TargetIssueResolver.previous(BASE);
            event(db,OLD,TARGET,"old-1","REQUESTED","REQUESTED","", "old-a",P+300);
            event(db,OLD,TARGET,"old-1","REJECTED","OLD_REJECT","", "old-b",P+600);
            // Old commit with new manifest and vice versa must match neither group.
            event(db,OLD,BASE,"mixed-a","REQUESTED","REQUESTED","", "mixed-release-a",P+400);
            event(db,THIS,BASE,"mixed-b","REQUESTED","REQUESTED","", "mixed-release-b",P+400);
            db.execSQL("UPDATE "+ES+" SET release_id=? WHERE event_id IN (SELECT event_id FROM "+
                    E+" WHERE dedup_key='mixed-release-a')",new Object[]{RELEASE});
            db.execSQL("UPDATE "+ES+" SET release_id=? WHERE event_id IN (SELECT event_id FROM "+
                    E+" WHERE dedup_key='mixed-release-b')",new Object[]{FIELD414});
            event(db,THIS,earlier,"a-1","REQUESTED","REQUESTED","", "first-opening",P-120000);
            event(db,THIS,earlier,"a-1","REJECTED","LIMIT|secret","", "first-rejection",P-119000);
            event(db,THIS,earlier,"a-1","REJECTED","NEXT","", "second-rejection",P-118000);
            event(db,THIS,TARGET,R.attemptId(),"REQUESTED","REQUESTED","", "real-request",P+501);
            event(db,THIS,TARGET,R.attemptId(),"STARTED","RUNNING","", "real-start",P+600);
            String history=text(db,"SELECT history_hash FROM "+Q);
            if(late){
                // Leave the original producer in its own scope. Only this separate
                // replay belongs to THIS and is one millisecond past the watermark.
                event(db,THIS,TARGET,R.attemptId(),"HISTORY_BOUND","HISTORY_FROZEN",
                        "request_hash="+R.requestHash+"|history_hash="+history,"late-bind",P+60001);
                db.execSQL("UPDATE "+ES+" SET sample_wall_at=? WHERE event_id IN "+
                        "(SELECT event_id FROM "+E+" WHERE dedup_key='late-bind')",new Object[]{P+4000});
            }else db.execSQL("UPDATE "+ES+" SET source_commit=?,sample_wall_at=? WHERE event_id IN "+
                    "(SELECT event_id FROM "+E+" WHERE event_type='HISTORY_BOUND')",new Object[]{THIS,P+4000});
            for(String name:new String[]{"WINDOW","TREND","BREAK","CYCLE","DRIFT"})
                db.execSQL("INSERT INTO r35_engine_evidence VALUES(?,?,?,?,?,1,'',?,?,?,?,?)",
                        new Object[]{TARGET,1,R.requestHash,history,name,history,history,history,history,P+4050});
            event(db,THIS,TARGET,R.attemptId(),"CANONICAL","CANONICAL_COMMITTED",
                    "canonical_hash="+CanonicalAck35Test.HASH+"|snapshot_hash="+CanonicalAck35Test.SNAP+
                    "|history_hash="+history,"linked",P+4250);
            event(db,null,BASE,"b-1","REQUESTED","REQUESTED","", "no-origin",P-14000);
            event(db,"bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",BASE,"b-2","CANONICAL","CANONICAL_COMMITTED",
                    "","foreign-origin",P-13000);
            event(db,THIS,BASE,"b-3","REQUESTED","REQUESTED","", "late",Long.MAX_VALUE-1);
            event(db,THIS,BASE,"b-4","REQUESTED","REQUESTED","", "wrong-db",P+630);
            db.execSQL("UPDATE "+ES+" SET database_identity='other' WHERE event_id IN "+
                    "(SELECT event_id FROM "+E+" WHERE dedup_key='wrong-db')");
        });
        assertEquals("DURABLE",CanonicalAck35Test.observe(db,CanonicalAck35Test.at(4700,5000,0)));
    }
    @Test public void twoReleasesWithTheSameTargetNeverBorrowEachOthersEvidence()throws Exception{
        File f=File.createTempFile("versions35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){populated(db);}
            String hash=ReportArchiveCP4.hash(f);
            for(int i=0;i<2;i++)try(var ro=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                var doc=VersionWindowR35.capture(ro,scope(ro,hash),()->true);
                var summary=VersionWindowR35.verify(doc,hash,THIS);
                var now=summary.getJSONObject("rev35");
                var old=summary.getJSONObject("original");
                assertEquals(3,now.getInt("calendar"));assertEquals(1,now.getInt("gaps"));
                assertEquals(2,now.getInt("requested"));assertEquals(1,now.getInt("rejected"));
                assertEquals("LIMIT",now.getString("firstReject"));
                assertEquals(1,now.getInt("bound"));assertEquals(1,now.getInt("engines"));
                assertEquals(1,now.getInt("canonical"));assertEquals(1,now.getInt("durable"));
                assertEquals(5000,now.getLong("maxDurableMs"));
                assertEquals(1,old.getInt("requested"));assertEquals(1,old.getInt("calendar"));
                assertEquals(0,old.getInt("canonical"));assertEquals("OLD_REJECT",old.getString("firstReject"));
                assertTrue(old.isNull("durable"));assertTrue(old.isNull("engines"));
                assertFalse(doc.toString().contains("secret"));
                assertThrows(IOException.class,()->VersionWindowR35.verify(doc,V51ChecksumEngine.sha256("changed"),THIS));
                doc.getJSONObject("summary").getJSONObject("rev35").put("durable",2);
                assertThrows(IOException.class,()->VersionWindowR35.verify(doc,hash,THIS));
            }
            assertEquals(hash,ReportArchiveCP4.hash(f));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void lateFreezeEventWithAnEarlierScopeCannotEarnConfirmation()throws Exception{
        File file=File.createTempFile("late-event35",".db").getCanonicalFile();
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                populated(db,true);
            }
            String hash=ReportArchiveCP4.hash(file);
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var doc=VersionWindowR35.capture(db,scopeAt(db,hash,P+60000),()->true);
                var now=VersionWindowR35.verify(doc,hash,THIS).getJSONObject("rev35");
                assertEquals(1,now.getInt("canonical"));
                for(String stage:new String[]{"bound","engines","durable"})assertEquals(stage,0,now.getInt(stage));
                assertFalse(now.has("maxDurableMs"));
            }
            assertEquals(hash,ReportArchiveCP4.hash(file));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void unobservableAckNeverBecomesAnObservedZero()throws Exception{
        File f=File.createTempFile("ackmissing35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                populated(db);
                db.execSQL("DROP TABLE "+CanonicalAckR35.ACK);
            }
            String hash=ReportArchiveCP4.hash(f);
            try(var ro=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                var captured=VersionWindowR35.capture(ro,scope(ro,hash),()->true);
                var now=VersionWindowR35.verify(captured,hash,THIS).getJSONObject("rev35");
                assertEquals(1,now.getInt("canonical"));
                assertEquals("READ_ERROR",now.getString("commitProof"));
                assertFalse(now.has("durable"));
                assertFalse(now.has("engines"));
                assertFalse(now.has("maxDurableMs"));
                captured.getJSONObject("rev35").put("release",hash);
                assertThrows(IOException.class,()->VersionWindowR35.verify(captured,hash,THIS));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void cancellationEmptyMissingAndWrongIdentityStayDistinct()throws Exception{
        File f=File.createTempFile("versionless35",".db");
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){SourceHistory35Test.schema(db);}
            String hash=ReportArchiveCP4.hash(f);
            try(var ro=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                var s=scope(ro,hash);
                var count=new AtomicInteger();
                assertThrows(InterruptedIOException.class,()->VersionWindowR35.capture(ro,s,()->count.incrementAndGet()<2));
                var empty=VersionWindowR35.verify(VersionWindowR35.capture(ro,s,()->true),hash,THIS);
                assertEquals("NO_SCOPED_EVENTS",empty.getJSONObject("original").getString("state"));
                assertEquals(0,empty.getJSONObject("rev35").getInt("calendar"));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                var mutable=scope(db,hash);assertThrows(IOException.class,()->VersionWindowR35.capture(db,mutable,()->true));
                db.execSQL("DROP TABLE "+ES);
            }
            hash=ReportArchiveCP4.hash(f);
            try(var ro=SQLiteDatabase.openDatabase(f.toString(),null,SQLiteDatabase.OPEN_READONLY)){
                var miss=VersionWindowR35.capture(ro,scope(ro,hash),()->true).getJSONObject("summary");
                for(String key:new String[]{"rev35","original"}){
                    assertEquals("READ_ERROR",miss.getJSONObject(key).getString("state"));
                    assertFalse(miss.getJSONObject(key).has("calendar"));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
