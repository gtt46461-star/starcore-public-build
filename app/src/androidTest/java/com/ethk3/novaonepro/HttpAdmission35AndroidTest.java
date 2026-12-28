package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.*;

/** Use only the disposable test application. The fixture never contacts a provider. */
public final class HttpAdmission35AndroidTest {
    private static final String LEDGER=SchemaRevisionR925.TABLE_FETCH_LEDGER;
    private static final String ISSUE="202612280511";
    private static final String SOURCE=AppConfig.API_LINE_PRIMARY;
    private static final String BODY="{\"diagnostic\":\"identical\"}";

    private static String read(SQLiteDatabase db,String sql,String... values) {
        try(var c=db.rawQuery(sql,values)){
            assertTrue(sql,c.moveToFirst());
            String value=c.getString(0);
            assertFalse(sql,c.moveToNext());
            return value;
        }
    }
    private static String state(SQLiteDatabase db,String id) {
        return read(db,"SELECT status||'/'||http_code||'/'||payload_hash||'/'||response_hash"
                +"||'/'||received_at||'/'||first_available_at||'/'||coalesce(source_line,'')"
                +"||'/'||coalesce(latest_issue,'') FROM "+LEDGER+" WHERE request_id=?",id);
    }
    private static String eventCount(SQLiteDatabase db,String id,String status){
        return read(db,"SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+
                " WHERE event_type='FETCH' AND target_issue=? AND dedup_key=?",ISSUE,
                "FETCH|"+ISSUE+"|"+id+"|"+status);
    }

    private static String begin(DbStore store) throws Exception {
        String id=FetchLedgerR925.begin(store,"GET","https://fixture.invalid/transport");
        store.coordinatorR36().submitBackgroundWrite("R31_FETCH_TIMING",db->{}).get(15,TimeUnit.SECONDS);
        return id;
    }
    private static String beginScoped(DbStore store,boolean live)throws Exception{
        try(var s=com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30.requestScope(
                live?com.ethk3.novaonepro.strategyv2.IssueTimelineR30.EventRole.LIVE
                        :com.ethk3.novaonepro.strategyv2.IssueTimelineR30.EventRole.BACKFILL)){
            return begin(store);
        }
    }
    private static void response(DbStore store,String id,int code,boolean ok) {
        var raw=new ApiClient.RawHttpResult();
        raw.body=BODY;raw.httpCode=code;raw.ok=ok;
        raw.bootId="SYNTHETIC";
        raw.requestStartWallMs=raw.headersWallMs=raw.firstByteWallMs=raw.bodyCompleteWallMs=
                raw.finishedWallMs=System.currentTimeMillis();
        raw.requestStartMonoMs=raw.headersMonoMs=raw.firstByteMonoMs=raw.bodyCompleteMonoMs=
                raw.finishedMonoMs=android.os.SystemClock.elapsedRealtime();
        FetchLedgerR925.complete(store,id,1L,raw);
    }
    private static void fixture(DbStore store,String... sql){
        store.coordinatorR36().runAtomicWriteOrThrowF01(
                DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                        "R344_B05_CHECKPOINT_FIXTURE_SCHEMA"),db->{
                    for(String command:sql)db.execSQL(command);
                    return 0;
                });
    }
    private interface Case { void run(DbStore store) throws Exception; }
    private static void scoped(Case check) throws Exception{
        var work=new FutureTask<Void>(()->{
            DbStore store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try{
                assertNull("run in a separate disposable store",store.getLatestDraw());
                check.run(store);
                return null;
            }finally{store.close();}
        });
        new Thread(work,"r35-admission-tests").start();
        work.get(150,TimeUnit.SECONDS);
    }

    @Test public void failedTransportCannotBePromotedByParsing() throws Exception {
        scoped(store->{
            var db=store.readable();
            for(int code:new int[]{429,503,200}){
                String id=begin(store);
                response(store,id,code,false);
                String original=state(db,id);
                assertFalse(original.startsWith("HTTP_OK_BODY_RECEIVED"));
                FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"unexpected late callback");
                assertEquals("accepted callback overwrote unsuccessful HTTP "+code,original,state(db,id));
                assertEquals("0",eventCount(db,id,"HTTP_PAYLOAD_ACCEPTED"));
            }
        });
    }

    @Test public void ignoredAdmissionCannotEmitAnAcceptedFetch() throws Exception {
        scoped(store->{
            var db=store.readable();
            String id=begin(store);
            response(store,id,200,true);
            String original=state(db,id);
            fixture(store,"CREATE TRIGGER r35_ignore_validation BEFORE UPDATE OF first_available_at ON "
                    +LEDGER+" BEGIN SELECT RAISE(IGNORE); END");
            try {FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"silently ignored");}
            finally {fixture(store,"DROP TRIGGER r35_ignore_validation");}
            try(var reader=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals(original,state(reader,id));
                assertEquals("uncommitted status was published","0",eventCount(reader,id,"HTTP_PAYLOAD_ACCEPTED"));
            }
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"retry");
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"retry");
            assertTrue(state(db,id).startsWith("HTTP_PAYLOAD_ACCEPTED/200/"));
            assertEquals("1",eventCount(db,id,"HTTP_PAYLOAD_ACCEPTED"));
        });
    }
    @Test public void missingOrRewrittenFetchEventCannotLeaveAnAcceptedReceipt() throws Exception {
        scoped(store->{
            var db=store.readable();
            String events=RuntimeEventLedgerR926.TABLE_EVENT;
            for(String action:new String[]{"BEFORE INSERT ON "+events+" WHEN NEW.event_type='FETCH' BEGIN SELECT RAISE(IGNORE); END",
                    "AFTER INSERT ON "+events+" WHEN NEW.event_type='FETCH' BEGIN UPDATE "+events
                            +" SET payload_text='changed' WHERE seq=NEW.seq; END"}){
                String id=beginScoped(store,true);
                response(store,id,200,true);
                String original=state(db,id);
                fixture(store,"CREATE TRIGGER r35_fail_fetch_event "+action);
                try {FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"lost event");}
                finally {fixture(store,"DROP TRIGGER r35_fail_fetch_event");}
                assertEquals(action,original,state(db,id));
                assertEquals("0",eventCount(db,id,"HTTP_PAYLOAD_ACCEPTED"));
                FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"retry");
                assertEquals("1",eventCount(db,id,"HTTP_PAYLOAD_ACCEPTED"));
            }
        });
    }

    @Test public void earlierInvalidOrBackfilledReceiptCannotBackdateLiveAvailability() throws Exception {
        scoped(store->{
            var db=store.readable();
            int ordinal=721;
            for(String change:new String[]{"status='PAYLOAD_REJECTED_BUSINESS'","received_at=0",
                    "http_code=503","http_code=200.5","response_hash='wrong'","source_line='another'",
                    "first_available_at=1","request_role='BACKFILL'"}){
                String target="202612280"+ordinal++;
                String previous=beginScoped(store,!change.contains("BACKFILL"));
                response(store,previous,200,true);
                FetchLedgerR925.payload(store,previous,SOURCE,target,true,"original");
                assertTrue(state(db,previous).startsWith("HTTP_PAYLOAD_ACCEPTED/200/"));
                store.coordinatorR36().runAtomicWriteOrThrowF01(
                        DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                                "R344_B05_CHECKPOINT_FIXTURE_SCHEMA"),w->{
                            w.execSQL("UPDATE "+LEDGER+" SET "+change+" WHERE request_id=?",new Object[]{previous});
                            return 0;
                        });
                String unchanged=state(db,previous);
                Thread.sleep(5);
                String live=beginScoped(store,true);
                response(store,live,200,true);
                FetchLedgerR925.payload(store,live,SOURCE,target,true,"live");
                assertEquals(change,"1",read(db,"SELECT first_available_at=received_at AND received_at>0 FROM "
                        +LEDGER+" WHERE request_id=?",live));
                assertEquals(unchanged,state(db,previous));
                String repeat=beginScoped(store,true);
                response(store,repeat,200,true);
                FetchLedgerR925.payload(store,repeat,SOURCE,target,true,"duplicate");
                try(var other=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals("2/1",read(other,"SELECT count(*)||'/'||count(DISTINCT first_available_at) FROM "
                            +LEDGER+" WHERE request_id IN (?,?) AND status='HTTP_PAYLOAD_ACCEPTED'",live,repeat));
                }
            }
        });
    }

    @Test public void changedAdmissionIsRolledBackBeforePublication() throws Exception {
        scoped(store->{
            var db=store.readable();
            for(String change:new String[]{"source_line='mismatch'","provider='mismatch'",
                    "latest_issue='202612280512'","received_at=received_at+1",
                    "first_available_at=first_available_at+0.5","first_available_at=0",
                    "received_mono_ms=received_mono_ms+1","received_boot_id='other-boot'",
                    "response_hash='changed'","request_role='changed'","method='DELETE'",
                    "http_code=201","status='changed'","error_code='changed'","draw_at=999"}){
                String id=begin(store);
                response(store,id,200,true);
                String original=state(db,id);
                var unchanged=otherRows(db,id);
                fixture(store,"CREATE TRIGGER r35_substitute_validation AFTER UPDATE OF first_available_at ON "
                        +LEDGER+" BEGIN UPDATE "+LEDGER+" SET "+change+" WHERE request_id=NEW.request_id; END");
                try { FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"substitution"); }
                finally {fixture(store,"DROP TRIGGER r35_substitute_validation");}
                assertEquals(change,original,state(db,id));
                assertEquals(change,"0",eventCount(db,id,"HTTP_PAYLOAD_ACCEPTED"));
                assertEquals(unchanged,otherRows(db,id));
                FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"retry");
                assertEquals(change,"1",eventCount(db,id,"HTTP_PAYLOAD_ACCEPTED"));
            }
            try(var reader=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals("ok",read(reader,"PRAGMA integrity_check"));
            }
        });
    }

    @Test public void existingBeginIsNotReinsertedAndMissingBeginIsRecovered() throws Exception {
        scoped(store->{
            var db=store.readable();
            fixture(store,"CREATE TABLE r35_begin_attempts(request TEXT NOT NULL)",
                    "CREATE TRIGGER r35_watch_request BEFORE INSERT ON "+LEDGER
                    +" BEGIN INSERT INTO r35_begin_attempts VALUES(NEW.request_id); END");
            String id=begin(store);
            assertEquals("REQUESTED",read(db,"SELECT status FROM "+LEDGER+" WHERE request_id=?",id));
            response(store,id,200,true);
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"valid");
            assertTrue(state(db,id).startsWith("HTTP_PAYLOAD_ACCEPTED/200/"));
            assertEquals("duplicate BEGIN reached the writer","1",read(db,
                    "SELECT count(*) FROM r35_begin_attempts WHERE request=?",id));
            fixture(store,"CREATE TRIGGER r35_skip_begin BEFORE INSERT ON "+LEDGER
                    +" BEGIN SELECT RAISE(IGNORE); END");
            String other=begin(store);
            assertEquals("0",read(db,"SELECT count(*) FROM "+LEDGER+" WHERE request_id=?",other));
            fixture(store,"DROP TRIGGER r35_skip_begin");
            response(store,other,200,true);
            FetchLedgerR925.payload(store,other,SOURCE,ISSUE,true,"valid");
            try (var reader=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertTrue(state(reader,other).startsWith("HTTP_PAYLOAD_ACCEPTED/200/"));
                assertNotEquals(id,other);
                assertEquals("2/1",read(reader,"SELECT count(*)||'/'||count(DISTINCT first_available_at) FROM "
                        +LEDGER+" WHERE request_id IN (?,?)",id,other));
                assertEquals("ok",read(reader,"PRAGMA integrity_check"));
            }
        });
    }

    private static java.util.List<String> otherRows(SQLiteDatabase db,String except) {
        var values=new java.util.ArrayList<String>();
        try(var c=db.rawQuery("SELECT * FROM "+LEDGER+" WHERE request_id<>? ORDER BY request_id",
                new String[]{except})){
            while(c.moveToNext())for(int i=0;i<c.getColumnCount();i++){
                values.add(c.getType(i)+"/"+c.getString(i));
            }
        }
        return values;
    }

    @Test public void corruptedOrRolledBackValidationCannotGainVisibility() throws Exception {
        scoped(store->{
            var db=store.readable();
            for(String change:new String[]{"http_code=4294967496","http_code=200.25","http_code=NULL",
                    "response_hash=NULL","response_hash='mismatched'","received_at=0","received_at=1.5"}){
                String id=begin(store);
                response(store,id,200,true);
                store.coordinatorR36().runAtomicWriteOrThrowF01(
                        DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                                "R344_B05_CHECKPOINT_FIXTURE_SCHEMA"),w->{
                            w.execSQL("UPDATE "+LEDGER+" SET "+change+" WHERE request_id=?",new Object[]{id});
                            return 0;
                        });
                FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"corrupt");
                assertEquals(change,"HTTP_OK_BODY_RECEIVED/0",read(db,
                        "SELECT status||'/'||first_available_at FROM "+LEDGER+" WHERE request_id=?",id));
            }
            fixture(store,"CREATE TRIGGER r35_payload_fail AFTER UPDATE OF first_available_at ON "+LEDGER
                    +" BEGIN SELECT RAISE(ABORT,'TEST_VALIDATION_ROLLBACK'); END");
            String id=begin(store);
            response(store,id,200,true);
            String original=state(db,id);
            var unchanged=otherRows(db,id);
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"fault");
            assertEquals(original,state(db,id));
            assertEquals("0",read(db,"SELECT first_available_at FROM "+LEDGER+" WHERE request_id=?",id));
            assertEquals(unchanged,otherRows(db,id));
            fixture(store,"DROP TRIGGER r35_payload_fail");
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"retry");
            assertTrue(state(db,id).startsWith("HTTP_PAYLOAD_ACCEPTED/200/"));
            assertEquals("1",read(db,"SELECT count(*) FROM "+LEDGER+" WHERE request_id=? AND first_available_at>0",id));
            assertEquals(unchanged,otherRows(db,id));
        });
    }

    @Test public void completedReceiptKeepsItsIssueSourceAndBody() throws Exception {
        scoped(store->{
            String id=begin(store);
            var db=store.readable();
            response(store,id,200,true);
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"observed");
            String original=state(db,id);
            assertTrue(original.startsWith("HTTP_PAYLOAD_ACCEPTED/200/"));
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"observed");
            assertEquals(original,state(db,id));
            FetchLedgerR925.payload(store,id,SOURCE,"202612280512",true,"other target");
            assertEquals("changed target",original,state(db,id));
            FetchLedgerR925.payload(store,id,AppConfig.API_LINE_BACKUP,ISSUE,true,"other source");
            assertEquals("changed source",original,state(db,id));
            FetchLedgerR925.payload(store,id,SOURCE,ISSUE,false,"late rejection");
            assertEquals("changed result",original,state(db,id));
            try(var reader=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals(original,state(reader,id));
                assertEquals("0",read(reader,"SELECT count(*) FROM draws"));
            }
        });
    }
}
