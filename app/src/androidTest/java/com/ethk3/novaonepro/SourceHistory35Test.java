package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;

public final class SourceHistory35Test {
    static final String F=SchemaRevisionR925.TABLE_FETCH_LEDGER;
    static final String C=DbHelper.TABLE_R811_DRAW_CANONICAL;
    static final String E=RuntimeEventLedgerR926.TABLE_EVENT;
    static void schema(SQLiteDatabase db){
        tx(db,()->{
            RuntimeEventLedgerR926.ensureSchema(db);
            RuntimeObservationScopeR341.installWithinTransaction(db);
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT NOT NULL,key TEXT NOT NULL,payload_json TEXT NOT NULL,updated_at INTEGER NOT NULL,PRIMARY KEY(panel_id,key))");
            com.ethk3.novaonepro.strategyv2.IssueTimelineR30.ensureEventSchema(db);
            db.execSQL("CREATE TABLE draws(_id INTEGER PRIMARY KEY,issue TEXT UNIQUE,open_time,fetch_time,source_line,"
                +"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,dirty INTEGER,dirty_reason,first_seen_at,draw_hash_version,draw_hash_v2,raw_json)");
            db.execSQL("CREATE TABLE "+C+"(target_issue TEXT PRIMARY KEY,status,canonical_draw_hash,evidence_hash,source_count,conflict_count,updated_at)");
            db.execSQL("CREATE TABLE "+F+"(request_id TEXT PRIMARY KEY,http_code,endpoint,source_line,status,payload_hash,response_hash,"
                +"request_at,received_at,received_mono_ms,received_boot_id,latest_issue,request_role,method)");
        });
    }
    static String sha(String value){return V51ChecksumEngine.sha256(value);}
    static void add(SQLiteDatabase db,Models.Draw d,boolean link){
        add(db,d,link,d.fetchTime+2);
    }
    static void add(SQLiteDatabase db,Models.Draw d,boolean link,long linkedAt){
        String revision=DrawHashR36.sha256V2(d),request="transport-"+d.issue;
        d.rawJson="{\"issue\":\""+d.issue+"\",\"result\":\""+d.numbersText()+"\"}";
        String http=RawHttpIdentityR34.payloadSha256(d.rawJson);
        db.execSQL("INSERT INTO draws VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,0,'',?,2,?,?)",new Object[]{
                d.id,d.issue,d.openTime,d.fetchTime,d.sourceLine,d.numbers[0],d.numbers[1],d.numbers[2],d.numbers[3],d.numbers[4],
                d.numbers[5],d.numbers[6],d.numbers[7],d.numbers[8],d.numbers[9],d.fetchTime,revision,d.rawJson});
        db.execSQL("INSERT INTO "+C+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?,?,1,0,?)",new Object[]{
                d.issue,revision,sha("evidence-"+d.issue),d.fetchTime+1});
        db.execSQL("INSERT INTO "+F+"(request_id,http_code,endpoint,source_line,status,payload_hash,response_hash,"
                +"request_at,received_at,received_mono_ms,received_boot_id,latest_issue,request_role,method)"
                +" VALUES(?,200,?,?,'HTTP_PAYLOAD_ACCEPTED',?,?,?,?,?,'fixture-boot',?,'BACKFILL','GET')",
                new Object[]{request,LiveWindowR35.endpoint(d.sourceLine),d.sourceLine,http,http,
                    d.fetchTime-90,d.fetchTime-20,1000000L+60000L*d.id,d.issue});
        if(!link)return;
        String raw=sha(d.rawJson);
        String fingerprint=sha("REQUEST_DRAW_R82|"+d.issue+"|"+revision+"|"+d.sourceLine+"|"+d.openTime+"|"+d.fetchTime+"|"+raw);
        try{
            JSONObject source=new JSONObject().put("version","HTTP_CANONICAL_BINDING_R82_1").put("request_id",request)
                .put("http_payload_sha256",http).put("draw_raw_sha256",raw).put("draw_hash",revision).put("draw_fingerprint",fingerprint)
                .put("issue",d.issue).put("source",d.sourceLine).put("draw_at",d.openTime)
                .put("draw_observed_at",d.fetchTime).put("draw_rowid",d.id);
            var event=RuntimeEventLedgerR926.Event.replay("",d.issue,fingerprint,request,"FETCH_CANONICAL_BINDING_R82",
                "DRAW_COMMIT_LINKED",RuntimeEventLedgerR926.RANK_ACCEPTED,source.toString(),
                "DbStore.saveDraw/HistoryBatch","CANONICAL_REQUEST_LINK_R82|"+request+"|"+fingerprint,linkedAt);
            assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,event));
        }catch(org.json.JSONException impossible){throw new AssertionError(impossible);}
    }
    static void seed(SQLiteDatabase db,int n){
        schema(db);
        tx(db,()->{
            for(Models.Draw d:rows(BASE,n)){
                if(d.id%3==0)d.sourceLine=AppConfig.API_LINE_BACKUP;
                add(db,d,true);
            }
        });
    }
    static VisibleHistoryR35 capture(SQLiteDatabase db,int cap){
        return VisibleHistoryR35.capture(db,TARGET,cap,P+4000,()->P+3700,()->123400000L);
    }
    @Test public void validateOriginalSourceAndRecheckBeforeBinding()throws Exception{
        File f=File.createTempFile("source-r35",".db");
        try{
            VisibleHistoryR35 h;
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                seed(db,64);
                h=capture(db,240);
                assertEquals(h.reason,64,h.depth);
                assertEquals(P+80,h.first);assertEquals(P+3700,h.latest);
                assertEquals(P+102,h.validated());assertEquals(17,h.supports().size());
                assertTrue(h.alarmAvailable());assertEquals(64,h.support(5000));
                assertFalse(capture(db,47).alarmAvailable());assertTrue(capture(db,48).alarmAvailable());
                assertThrows(IllegalStateException.class,()->VisibleHistoryR35.capture(db,TARGET,240,P+4000,()->P+4000,()->100L));
                tx(db,()->assertThrows(IllegalStateException.class,()->capture(db,240)));
                tx(db,()->h.recheck(db));
                assertEquals(64,V51RuntimeInputR36.freeze(h.history(),request(TARGET,P+301,P+60000)).history.size());
                var a=h.history().get(0);a.numbers[0]=999;a.sourceLine="Changed";
                assertTrue(h.history().get(0).isValid());
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                var copy=VisibleHistoryR35.decode(h.body(),h.id,RuntimeObservationScopeR341.databaseIdentity(db),TARGET);
                assertArrayEquals(h.body(),copy.body());assertEquals(h.id,capture(db,240).id);
                tx(db,()->copy.recheck(db));
                var bytes=h.body();bytes[bytes.length-1]^=1;
                assertThrows(IllegalStateException.class,()->VisibleHistoryR35.decode(bytes,h.id,h.database,TARGET));
                assertThrows(IllegalStateException.class,()->VisibleHistoryR35.decode(h.body(),h.id,DB,TARGET));
                assertThrows(IllegalStateException.class,()->VisibleHistoryR35.decode(h.body(),h.id,h.database,BASE));
                tx(db,()->db.execSQL("UPDATE "+C+" SET conflict_count=1 WHERE target_issue='202612250504'"));
                tx(db,()->assertThrows(IllegalStateException.class,()->copy.recheck(db)));
                assertEquals(23,capture(db,240).depth);
                System.out.println("SYNTHETIC source depth="+h.depth+" requested=240 bytes="+h.body().length+" id="+h.id+" correctedDepth=23");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void refuseLateOrUnboundPredecessorAndNeverCrossAGap(){
        try(var db=SQLiteDatabase.create(null)){
            seed(db,24);
            VisibleHistoryR35 h=capture(db,240);
            for(String mutate:new String[]{"UPDATE "+F+" SET payload_hash='revised' WHERE latest_issue='202612250510'",
                    "UPDATE "+F+" SET received_boot_id='' WHERE latest_issue='202612250510'",
                    "UPDATE "+F+" SET received_at="+(P+4000)+" WHERE latest_issue='202612250510'",
                    "UPDATE "+F+" SET endpoint='https://wrong.invalid' WHERE latest_issue='202612250510'",
                    "UPDATE draws SET dirty=1 WHERE issue='202612250510'",
                    "UPDATE draws SET n1=n2 WHERE issue='202612250510'",
                    "UPDATE draws SET first_seen_at="+(P+4000)+" WHERE issue='202612250510'",
                    "UPDATE draws SET source_line='FAKE' WHERE issue='202612250510'",
                    "DELETE FROM draws WHERE issue='202612250510'"}){
                db.beginTransaction();
                try{db.execSQL(mutate);assertThrows(mutate,IllegalStateException.class,()->h.recheck(db));}
                finally{db.endTransaction();}
                assertEquals(24,capture(db,240).depth);
            }
            db.execSQL("DELETE FROM draws WHERE issue='202612250510'");
            var missing=capture(db,240);
            assertEquals("202612250510",missing.gap);assertEquals(17,missing.depth);assertEquals("GAP",missing.reason);
            assertFalse(R36AnalysisHistoryPolicyR364.LIVE.allows(missing.depth));
            db.execSQL("UPDATE "+F+" SET http_code=503 WHERE latest_issue='202612250527'");
            assertEquals(0,capture(db,240).depth);
        }
    }
    @Test public void actualOriginalParserBindingCannotBeRecreatedFromCopy(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            Models.Draw d=rows(BASE,1).get(0);
            String request="transport-"+d.issue;
            tx(db,()->add(db,d,false));
            assertEquals(0,capture(db,1).depth);
            Models.ApiResult raw=new Models.ApiResult(),parsed=new Models.ApiResult();
            raw.rawJson=d.rawJson;parsed.latestDraw=d;
            FetchLedgerR925.bindRawResultR82(raw,request);
            FetchLedgerR925.bindParsedResultR82(raw,parsed);
            assertTrue(FetchLedgerR925.hasDrawBindingR82(d));
            assertFalse(FetchLedgerR925.hasDrawBindingR82(d.copy()));
            tx(db,()->{
                FetchLedgerR925.observeDrawWithinR82(db,d);
                FetchLedgerR925.canonicalDrawWithinR82(db,d);
            });
            assertEquals("1",text(db,"SELECT COUNT(*) FROM "+E+" WHERE stage='DRAW_COMMIT_LINKED'"));
            // This real append happened long after the historical issue. No
            // amount of replaying it can make it an early historical input.
            assertThrows(IllegalStateException.class,()->VisibleHistoryR35.capture(db,TARGET,1,P+4000));
            assertEquals(0,capture(db,1).depth);
            d.fetchTime++;
            tx(db,()->assertThrows(IllegalStateException.class,()->FetchLedgerR925.canonicalDrawWithinR82(db,d)));
        }
    }
}
