package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.junit.Test;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.SourceHistory35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;

/** Fail closed even when getInt/getLong would reproduce the expected value. */
public final class VerifiedRows35Test {
    @Test public void aTruncatedOrCoercedValueCannotMatchAPreviouslyFrozenRow() {
        try (var db=SQLiteDatabase.create(null)) {
            seed(db,24);
            var original=capture(db,240);
            assertEquals(24,original.depth);
            List<String> accepted=new ArrayList<>();
            String where=" WHERE issue='"+BASE+"'";
            String fetch=" WHERE latest_issue='"+BASE+"'";
            for(String sql:new String[]{
                    "UPDATE draws SET n1=n1+4294967296"+where,
                    "UPDATE draws SET n10=n10+0.25"+where,
                    "UPDATE draws SET n3=CAST(n3 AS TEXT)"+where,
                    "UPDATE draws SET fetch_time=fetch_time+0.5"+where,
                    "UPDATE draws SET dirty=4294967296"+where,
                    "UPDATE draws SET draw_hash_version=4294967298"+where,
                    "UPDATE "+C+" SET conflict_count=4294967296 WHERE target_issue='"+BASE+"'",
                    "UPDATE "+F+" SET http_code=4294967496"+fetch,
                    "UPDATE "+F+" SET received_mono_ms=received_mono_ms+0.5"+fetch}){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    try {original.recheck(db);accepted.add(sql);}
                    catch(IllegalStateException expected){assertTrue(expected.getMessage(),expected.getMessage().startsWith("R35_"));}
                }finally{db.endTransaction();}
                assertEquals(original.id,capture(db,240).id);
            }
            assertEquals("aliases admitted into verified history", Collections.emptyList(),accepted);
        }
    }

    @Test public void transportAndPayloadAreRecheckedAcrossTwoDatabasesAndNewCutoffs() {
        try (var a=SQLiteDatabase.create(null);var b=SQLiteDatabase.create(null)){
            seed(a,240);seed(b,240);
            var active=capture(a,240);
            assertEquals(240,active.depth);
            assertNotEquals(active.database,capture(b,240).database);
            assertThrows(IllegalStateException.class,()->active.compare(b));
            assertThrows(android.database.sqlite.SQLiteException.class,()->a.execSQL(
                    "UPDATE "+E+" SET payload_text=payload_text||' ' WHERE target_issue='"+BASE+"'"));
            for(String update:new String[]{
                    "UPDATE "+F+" SET status='TIMEOUT' WHERE latest_issue='"+BASE+"'",
                    "UPDATE "+F+" SET response_hash='"+sha("other")+"' WHERE latest_issue='"+BASE+"'",
                    "UPDATE draws SET draw_hash_v2=NULL WHERE issue='"+BASE+"'",
                    "UPDATE "+C+" SET canonical_draw_hash=NULL WHERE target_issue='"+BASE+"'"}){
                a.beginTransaction();
                try {
                    a.execSQL(update);
                    assertThrows(update,IllegalStateException.class,()->active.recheck(a));
                }finally{a.endTransaction();}
                assertEquals(active.id,capture(a,240).id);
            }
            assertEquals(0,VisibleHistoryR35.capture(a,TARGET,240,P+102,()->P+101,()->90L).depth);
            var raw=VisibleHistoryR35.decode(active.body(),active.id,active.database,TARGET);
            raw.compare(a);
            assertArrayEquals(active.body(),raw.body());
        }
    }

    @Test public void invalidOriginalCannotBeRepairedByALaterMatchingEvent(){
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            Models.Draw d=rows(BASE,1).get(0);
            AnalysisAttempts35Test.tx(db,()->{
                var original=RuntimeEventLedgerR926.Event.replay("",d.issue,sha("incorrect"),"transport-"+BASE,
                        "FETCH_CANONICAL_BINDING_R82","DRAW_COMMIT_LINKED",RuntimeEventLedgerR926.RANK_ACCEPTED,
                        "{\"version\":\"invalid\"}","DbStore.saveDraw/HistoryBatch","fixture-first",d.fetchTime+1);
                assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,original));
                add(db,d,true);
            });
            assertEquals(0,capture(db,24).depth);
        }
    }

    @Test public void aPreparedPrefixMustNotHideAStorageClassChange(){
        try(var db=SQLiteDatabase.create(null)){
            seed(db,240);
            var prefix=VisibleHistoryR35.prepare(db,BASE,()->P-10000,()->123300000L);
            assertEquals(239,prefix.source.depth);
            var ordinary=VisibleHistoryR35.extend(db,TARGET,P+4000,prefix,()->P+3700,()->123400000L);
            assertEquals(240,ordinary.depth);
            assertArrayEquals(capture(db,5000).body(),ordinary.body());
            db.execSQL("UPDATE draws SET n2=CAST(n2 AS TEXT) WHERE issue=?",
                    new Object[]{TargetIssueResolver.previous(BASE)});
            var changed=VisibleHistoryR35.extend(db,TARGET,P+4000,prefix,()->P+3700,()->123400000L);
            assertEquals(1,changed.depth);
            assertEquals("R35_HISTORY_INTEGER",changed.reason);
            assertThrows(IllegalStateException.class,()->ordinary.compare(db));
        }
    }

    @Test public void fractionalAndQuotedTimesDoNotMatchAnIntegerHttpReceipt() throws Exception {
        for(Object replacement:new Object[]{P+0.25,Long.toString(P),P}){
            try(var db=SQLiteDatabase.create(null)){
                schema(db);
                Models.Draw d=rows(BASE,1).get(0);
                AnalysisAttempts35Test.tx(db,()->add(db,d,false));
                String request="transport-"+d.issue,raw=sha(d.rawJson);
                String fingerprint=FetchLedgerR925.drawFingerprintR82(d,raw);
                String json=new org.json.JSONObject().put("version","HTTP_CANONICAL_BINDING_R82_1")
                        .put("request_id",request).put("http_payload_sha256",RawHttpIdentityR34.payloadSha256(d.rawJson))
                        .put("draw_raw_sha256",raw).put("draw_hash",DrawHashR36.sha256V2(d))
                        .put("draw_fingerprint",fingerprint).put("issue",d.issue).put("source",d.sourceLine)
                        .put("draw_at",replacement).put("draw_observed_at",d.fetchTime).put("draw_rowid",d.id).toString();
                var event=RuntimeEventLedgerR926.Event.replay("",d.issue,fingerprint,request,"FETCH_CANONICAL_BINDING_R82",
                        "DRAW_COMMIT_LINKED",RuntimeEventLedgerR926.RANK_ACCEPTED,json,
                        "DbStore.saveDraw/HistoryBatch","CANONICAL_REQUEST_LINK_R82|"+request+"|"+fingerprint,d.fetchTime+2);
                AnalysisAttempts35Test.tx(db,()->assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,event)));
                var sample=capture(db,24);
                assertEquals(sample.reason,replacement instanceof Long?1:0,sample.depth);
            }
        }
    }
}
