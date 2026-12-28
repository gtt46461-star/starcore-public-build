package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteCursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.IssueTimelineR30;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.io.File;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** The two real ingress callbacks must each authenticate the current request and preserve clocks. */
public final class DrawReceipt35AndroidTest {
    private static final String LEDGER=SchemaRevisionR925.TABLE_FETCH_LEDGER;
    private static final String EVENTS=RuntimeEventLedgerR926.TABLE_EVENT;
    private static final String ISSUE="202612280349";
    private static final String REQUEST="http-r35-synthetic-1";
    private static final String SOURCE="SYNTHETIC_HTTP_LOCAL";
    private static final String RAW="{\"fixture\":\"one\"}";

    private static Models.Draw bound(String request) {
        Models.Draw d=new Models.Draw();
        d.issue=ISSUE;
        d.openTime=com.ethk3.novaonepro.research.slowstage.StageClock.due(ISSUE);
        d.fetchTime=d.openTime+137L;
        d.sourceLine=SOURCE;
        d.rawJson=RAW;
        for (int i=0;i<10;i++) d.numbers[i]=i+1;
        Models.ApiResult raw=new Models.ApiResult(), parsed=new Models.ApiResult();
        raw.rawJson=RAW;
        parsed.latestDraw=d;
        FetchLedgerR925.bindRawResultR82(raw,request);
        FetchLedgerR925.bindParsedResultR82(raw,parsed);
        assertTrue(FetchLedgerR925.hasDrawBindingR82(d));
        return d;
    }

    private static String scalar(SQLiteDatabase db,String sql,String... args) {
        try (var c=db.rawQuery(sql,args)) {
            assertTrue(sql,c.moveToFirst());
            String value=c.getString(0);
            assertFalse(sql,c.moveToNext());
            return value;
        }
    }

    private static void prepare(SQLiteDatabase db,Models.Draw d) {
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
        DbHelper.ensureR35Schema(db);
        DbHelper.ensureR36Schema(db);
        DbHelper.ensureR906CriticalSchema(db);
        SchemaRevisionR925.ensureCriticalTables(db);
        RuntimeEventLedgerR926.ensureSchema(db);
        db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT NOT NULL,key TEXT NOT NULL,payload_json TEXT NOT NULL,"
                +"updated_at INTEGER NOT NULL,PRIMARY KEY(panel_id,key))");
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,draw_hash_v2 TEXT,draw_hash_version INTEGER,"
                +"n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
        db.execSQL("INSERT INTO draws VALUES(?,?,?,1,2,3,4,5,6,7,8,9,10)",
                new Object[]{ISSUE,DrawHashR36.sha256V2(d),DrawHashR36.CURRENT_VERSION});
        db.execSQL("INSERT INTO "+LEDGER+"(request_id,method,endpoint,request_at,request_role,payload_hash,http_code,"
                +"received_at,source_line,status,latest_issue,received_mono_ms,received_boot_id)"
                +" VALUES(?,'GET','synthetic',?,'LIVE',?,200,?,?,'HTTP_PAYLOAD_ACCEPTED',?,9912,'first-boot')",
                new Object[]{REQUEST,d.openTime,RawHttpIdentityR34.payloadSha256(RAW),d.fetchTime,SOURCE,ISSUE});
        db.execSQL("CREATE TABLE r35_trace_writes(name TEXT)");
        db.execSQL("CREATE TRIGGER r35_timeline_audit AFTER INSERT ON r27_chart_cache "
                +"BEGIN INSERT INTO r35_trace_writes VALUES(NEW.panel_id); END");
    }

    private static void refuseChange(SQLiteDatabase db,Models.Draw d,String sql,String reason) {
        db.beginTransaction();
        try {
            FetchLedgerR925.observeDrawWithinR82(db,d);
            db.execSQL(sql);
            try {
                FetchLedgerR925.canonicalDrawWithinR82(db,d);
                fail("Accepted modified "+sql);
            } catch (IllegalStateException expected) {
                assertEquals(reason,expected.getMessage());
            }
        } finally { db.endTransaction(); }
        assertEquals("0",scalar(db,"SELECT count(*) FROM "+EVENTS));
        assertEquals("0",scalar(db,"SELECT count(*) FROM r27_chart_cache"));
    }

    private static void verifyDiagnosticFallback(SQLiteDatabase db,Models.Draw d,String id,String timeline)
            throws Exception {
        db.beginTransaction();
        try {
            db.execSQL("CREATE TRIGGER r35_diagnostic_failure BEFORE INSERT ON r27_chart_cache "
                    +"WHEN instr(NEW.payload_json,'wall_validated')>0 BEGIN SELECT RAISE(ABORT,'test-only'); END");
            FetchLedgerR925.observeDrawWithinR82(db,d);
            JSONObject original=new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_RAW_PANEL,id));
            assertEquals(d.fetchTime,original.getLong("wall_first_observed"));
            assertFalse(original.has("wall_validated"));
            assertEquals("1",scalar(db,"SELECT count(*) FROM "+EVENTS+" WHERE attempt_id=?",REQUEST));
        } finally { db.endTransaction(); }
        for (String update:new String[]{"received_mono_ms=NULL","received_boot_id=NULL","received_boot_id=''"}) {
            db.beginTransaction();
            try {
                db.execSQL("UPDATE "+LEDGER+" SET "+update+",latest_issue='202612280350'");
                FetchLedgerR925.observeDrawWithinR82(db,d);
                FetchLedgerR925.canonicalDrawWithinR82(db,d);
                JSONObject missing=new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_DRAW_PANEL,id));
                assertFalse(missing.has("wall_first_observed"));
                assertFalse(missing.has("mono_first_observed"));
                assertEquals("BACKFILL",missing.getString("event_role"));
                assertTrue(missing.has("wall_validated"));
                assertTrue(missing.has("wall_draw_committed"));
            } finally { db.endTransaction(); }
        }
        // This private test DB models the previous receipt layout without either elapsed clock.
        // The original HTTP fields remain mandatory even when the optional telemetry is missing.
        db.beginTransaction();
        try {
            db.execSQL("ALTER TABLE "+LEDGER+" RENAME TO synthetic_receipts_with_clock");
            db.execSQL("CREATE TABLE "+LEDGER+" AS SELECT request_id,method,endpoint,request_at,request_role,"
                    +"payload_hash,http_code,received_at,source_line,status,latest_issue FROM synthetic_receipts_with_clock");
            FetchLedgerR925.observeDrawWithinR82(db,d);
            FetchLedgerR925.canonicalDrawWithinR82(db,d);
            JSONObject old=new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_DRAW_PANEL,id));
            assertFalse(old.has("wall_first_observed"));
            assertTrue(old.has("wall_draw_committed"));
            db.execSQL("UPDATE "+LEDGER+" SET http_code=NULL");
            try {
                FetchLedgerR925.canonicalDrawWithinR82(db,d);
                fail("Missing HTTP code on legacy schema was accepted");
            } catch (IllegalStateException refused) {
                assertEquals("HTTP_REQUEST_NOT_ACCEPTED_SOURCE_RECEIPT",refused.getMessage());
            }
        } finally { db.endTransaction(); }
        db.beginTransaction();
        try {
            FetchLedgerR925.observeDrawWithinR82(db,d);
            db.execSQL("UPDATE "+LEDGER+" SET request_role='REPLAY'");
            FetchLedgerR925.canonicalDrawWithinR82(db,d);
            JSONObject dispute=new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_RAW_PANEL,id));
            assertEquals("EVENT_IDENTITY_CONFLICT",dispute.getString("outcome"));
            assertEquals("LIVE",dispute.getString("event_role"));
            assertFalse(dispute.has("wall_draw_committed"));
            assertEquals("0",scalar(db,"SELECT count(*) FROM r27_chart_cache WHERE panel_id=?",IssueTimelineR30.EVENT_HEAD_PANEL));
        } finally { db.endTransaction(); }
        assertEquals("0",scalar(db,"SELECT count(*) FROM "+EVENTS));
        assertEquals("0",scalar(db,"SELECT count(*) FROM r27_chart_cache"));
    }

    @Test public void canonicalReceiptIsRecheckedAfterTheDrawAndOriginalClocksSurviveReopen() throws Exception {
        File file=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "r35-http-"+java.util.UUID.randomUUID()+".db");
        Models.Draw d=bound(REQUEST);
        AtomicInteger http=new AtomicInteger(),panels=new AtomicInteger(),proofs=new AtomicInteger();
        SQLiteDatabase.CursorFactory count=(db,driver,editTable,query)->{
            String sql=query.toString().toLowerCase(Locale.ROOT);
            if(sql.contains("from "+EVENTS+" where dedup_key=")
                    ||sql.contains("from draws where issue="))proofs.incrementAndGet();
            if(sql.contains("from "+LEDGER)&&sql.contains("request_id=?")) http.incrementAndGet();
            if(sql.contains("from r27_chart_cache") && sql.contains("key=?")) panels.incrementAndGet();
            return new SQLiteCursor(driver,editTable,query);
        };
        String id=IssueTimelineWriterR30.eventId(ISSUE,IssueTimelineR30.EventKind.DRAW,REQUEST,DrawHashR36.sha256V2(d));
        String timeline="SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=?";
        int reads,lookups,windows;
        try (SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,count)) {
            db.beginTransaction();
            try { prepare(db,d); db.setTransactionSuccessful(); }
            finally { db.endTransaction(); }
            for(String change:new String[]{"source_line='unrelated'","status='REJECTED'","http_code=NULL",
                    "http_code=403","received_at=0"})
                refuseChange(db,d,"UPDATE "+LEDGER+" SET "+change,"HTTP_REQUEST_NOT_ACCEPTED_SOURCE_RECEIPT");
            refuseChange(db,d,"UPDATE "+LEDGER+" SET payload_hash='"+RawHttpIdentityR34.payloadSha256("other")+"'",
                    "HTTP_REQUEST_PAYLOAD_IDENTITY_MISMATCH");
            refuseChange(db,d,"UPDATE draws SET n4=6,n6=4","HTTP_CANONICAL_NUMBERS_CONFLICT");
            verifyDiagnosticFallback(db,d,id,timeline);
            http.set(0);panels.set(0);proofs.set(0);
            db.beginTransaction();
            try {
                FetchLedgerR925.observeDrawWithinR82(db,d);
                FetchLedgerR925.canonicalDrawWithinR82(db,d);
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            reads=http.get();windows=proofs.get();
            lookups=panels.get();
            String writes=scalar(db,"SELECT count(*) FROM r35_trace_writes WHERE name IN (?,?)",
                    IssueTimelineR30.EVENT_RAW_PANEL, IssueTimelineR30.EVENT_DRAW_PANEL);
            System.out.println("SYNTHETIC_HTTP reads="+reads+" panelReads="+lookups+" eventWrites="+writes+" proofWindows="+windows);
            assertEquals("2",scalar(db,"SELECT count(*) FROM "+EVENTS+" WHERE attempt_id=?",REQUEST));
            assertEquals("0",scalar(db,"SELECT count(*) FROM r27_chart_cache WHERE panel_id=?",IssueTimelineR30.EVENT_RAW_PANEL));
            String body=scalar(db,timeline,IssueTimelineR30.EVENT_DRAW_PANEL,id);
            db.beginTransaction();
            try {
                IssueTimelineWriterR30.markEventAt(db,ISSUE,IssueTimelineR30.EventRole.LIVE,
                        IssueTimelineR30.EventKind.DRAW,REQUEST,null,null,DrawHashR36.sha256V2(d),
                        IssueTimelineR30.Stage.FIRST_OBSERVED,d.fetchTime+1,9913L,"another-boot");
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            JSONObject original=new JSONObject(body);
            assertEquals(0,original.getInt("duplicate_marks"));
            assertEquals(REQUEST,original.getString("source_trace"));
            assertTrue(original.getBoolean("canonical_draw_head"));
            // An identical event in two storage panels must be refused, never picked by LIMIT 1.
            db.beginTransaction();
            try {
                db.execSQL("INSERT INTO r27_chart_cache VALUES(?,?,?,1)",
                        new Object[]{IssueTimelineR30.EVENT_PRED_PANEL,id,body});
                IssueTimelineWriterR30.markEventAt(db,ISSUE,IssueTimelineR30.EventRole.LIVE,
                        IssueTimelineR30.EventKind.DRAW,REQUEST,null,null,DrawHashR36.sha256V2(d),
                        IssueTimelineR30.Stage.SETTLED,d.fetchTime+10,9922L,"first-boot");
                assertEquals("2",scalar(db,"SELECT count(*) FROM r27_chart_cache WHERE key=?",id));
                assertFalse(new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_DRAW_PANEL,id)).has("wall_settled"));
            } finally { db.endTransaction(); }
        }
        try (SQLiteDatabase other=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)) {
            JSONObject row=new JSONObject(scalar(other,timeline,IssueTimelineR30.EVENT_DRAW_PANEL,id));
            assertEquals(1,row.getInt("duplicate_marks"));
            assertEquals(d.fetchTime,row.getLong("wall_first_observed"));
            assertEquals(9912L,row.getLong("mono_first_observed"));
            assertEquals("first-boot",row.getString("boot_first_observed"));
            assertEquals("LIVE",row.getString("event_role"));
            assertTrue(row.has("wall_validated") && row.has("wall_draw_committed"));
            assertEquals("ok",scalar(other,"PRAGMA quick_check"));
            assertEquals("2",scalar(other,"SELECT count(*) FROM "+EVENTS+" WHERE attempt_id=?",REQUEST));
            assertEquals("exact draw and event readbacks do not need cursor windows",0,windows);
            assertEquals("one current HTTP row at validation and one independent row at commit",2,reads);
            assertEquals("two stage reads plus the authoritative head",3,lookups);
            assertEquals("3",scalar(other,"SELECT count(*) FROM r35_trace_writes WHERE name IN (?,?)",
                    IssueTimelineR30.EVENT_RAW_PANEL,IssueTimelineR30.EVENT_DRAW_PANEL)); // Including later conflict.
        }
    }

    @Test public void absentTimelineReadDoesNotRetryTheSameAbsentPanelWithinOneTransaction() throws Exception {
        File file=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "r35-optional-cold-"+java.util.UUID.randomUUID()+".db");
        Models.Draw draw=bound(REQUEST);
        String hash=DrawHashR36.sha256V2(draw);
        String id=IssueTimelineWriterR30.eventId(ISSUE,IssueTimelineR30.EventKind.DRAW,REQUEST,hash);
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.execSQL("CREATE TABLE parent(receipt TEXT PRIMARY KEY)");
            db.beginTransaction();
            try{
                db.execSQL("INSERT INTO parent VALUES('kept')");
                int before=failures();
                IssueTimelineWriterR30.markReceivedDrawR35(db,ISSUE,IssueTimelineR30.EventRole.LIVE,
                        REQUEST,hash,draw.fetchTime,9912L,"first-boot",IssueTimelineR30.Stage.VALIDATED);
                int attempts=failures()-before;
                System.out.println("SYNTHETIC_MISSING_TIMELINE failures="+attempts);
                assertEquals(1,attempts);
                assertTrue(db.inTransaction());
                assertEquals("kept",scalar(db,"SELECT receipt FROM parent"));
                assertEquals("0",scalar(db,"SELECT COUNT(*) FROM sqlite_master WHERE name='r27_chart_cache'"));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.beginTransaction();
            try{
                db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT NOT NULL,key TEXT NOT NULL,"
                        +"payload_json TEXT NOT NULL,updated_at INTEGER NOT NULL,PRIMARY KEY(panel_id,key))");
                IssueTimelineWriterR30.markReceivedDrawR35(db,ISSUE,IssueTimelineR30.EventRole.LIVE,
                        REQUEST,hash,draw.fetchTime,9912L,"first-boot",IssueTimelineR30.Stage.VALIDATED);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            assertEquals("kept",scalar(db,"SELECT receipt FROM parent"));
            JSONObject mark=new JSONObject(scalar(db,"SELECT payload_json FROM r27_chart_cache WHERE key=?",id));
            assertTrue(mark.has("wall_validated"));
            assertEquals(9912L,mark.getLong("mono_first_observed"));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    private static int failures(){
        return ((Number)IssueTimelineWriterR30.commitObservationState().get("diagnosticFailures")).intValue();
    }

    @Test public void legacyTimelineUpgradeIsAdditiveAndTransactional() {
        var dir=InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir();
        File file=new File(dir,"r35-nonempty-timeline-"+java.util.UUID.randomUUID()+".db");
        String cache="SELECT payload_json FROM r27_chart_cache WHERE panel_id='old' AND key='k'";
        String installed="SELECT count(*) FROM sqlite_master WHERE name IN "
                +"('r30_issue_timeline','r30_timeline_cache_window','r30_issue_timeline_updated')";
        try {
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL(com.ethk3.novaonepro.strategyv2.SchemaR27.CHART_CACHE_DDL);
                db.execSQL("INSERT INTO r27_chart_cache VALUES('old','k','untouched',5678)");
                db.beginTransaction();
                try {
                    SchemaDomainCoordinatorR926.ensureRealtimeTimelineR35(db);
                    assertEquals("2",scalar(db,installed));
                    assertEquals("untouched",scalar(db,cache));
                    // Simulate a startup interruption before the outer transaction commits.
                }finally{db.endTransaction();}
                assertEquals("0",scalar(db,installed));
                assertEquals("untouched",scalar(db,cache));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                SchemaDomainCoordinatorR926.ensureRealtimeTimelineR35(db);
                assertEquals("2",scalar(db,installed));
                String version=scalar(db,"PRAGMA schema_version");
                SchemaDomainCoordinatorR926.ensureRealtimeTimelineR35(db);
                assertEquals(version,scalar(db,"PRAGMA schema_version"));
                assertEquals("untouched",scalar(db,cache));
                db.beginTransaction();
                try {
                    // Only the original full owner builds the legacy covering index.
                    IssueTimelineR30.ensureEventSchema(db);
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                SchemaDomainCoordinatorR926.ensureRealtimeTimelineR35(db);
                assertEquals("3",scalar(db,installed));
                assertEquals("untouched",scalar(db,cache));
                assertEquals("ok",scalar(db,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }

    @Test public void incompatibleTimelineDoesNotLoseRowsOrLeaveHalfAnUpgrade(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT PRIMARY KEY, legacy_value TEXT)");
            db.execSQL("INSERT INTO r27_chart_cache VALUES('old','evidence')");
            String prior=scalar(db,"PRAGMA schema_version");
            assertThrows(DatabaseCoordinator.SchemaPendingR31.class,
                    ()->SchemaDomainCoordinatorR926.ensureRealtimeTimelineR35(db));
            assertEquals(prior,scalar(db,"PRAGMA schema_version"));
            assertEquals("evidence",scalar(db,"SELECT legacy_value FROM r27_chart_cache WHERE panel_id='old'"));
            assertEquals("0",scalar(db,"SELECT count(*) FROM sqlite_master WHERE name='r30_issue_timeline'"));
            assertFalse(db.inTransaction());
        }
    }

    @Test public void payloadCallbackSurvivesAnIdenticalPollWithAnotherRequest() throws Exception {
        var task=new java.util.concurrent.FutureTask<Void>(()->{
            DbStore store=new DbStore(InstrumentationRegistry.getInstrumentation().getTargetContext());
            try {
                assertNull("requires a disposable instrumentation store",store.getLatestDraw());
                assertEquals("startup must provide timeline storage before the first HTTP receipt","4",
                        scalar(store.readable(),"SELECT count(*) FROM sqlite_master WHERE name IN "
                                +"('r27_chart_cache','r30_issue_timeline','r30_timeline_cache_window','r30_issue_timeline_updated')"));
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                                "R344_B05_CHECKPOINT_FIXTURE_SCHEMA"),db->{
                            FetchLedgerR925.ensureR31Timing(db);
                            // Only the disposable fixture has this BEFORE INSERT witness. IGNORE can
                            // suppress a conflict, but cannot hide the attempted business mutation.
                            db.execSQL("CREATE TABLE r35_provenance_attempts(issue TEXT,raw TEXT)");
                            db.execSQL("CREATE TRIGGER r35_poll_write_audit BEFORE INSERT ON "
                                    +DbHelper.TABLE_R811_DRAW_PROVENANCE+" BEGIN INSERT INTO r35_provenance_attempts "
                                    +"VALUES(NEW.parsed_issue,NEW.raw_payload_sha256); END");
                            db.execSQL("CREATE TABLE r35_acceptance_attempts(issue TEXT,event_key TEXT)");
                            db.execSQL("CREATE TRIGGER r35_observe_acceptance BEFORE INSERT ON "+EVENTS
                                    +" WHEN NEW.event_type='FETCH' AND NEW.stage='CANONICAL_ACCEPTED'"
                                    +" BEGIN INSERT INTO r35_acceptance_attempts VALUES(NEW.target_issue,NEW.dedup_key); END");
                            return 0;
                        });
                SQLiteDatabase db=store.readable();
                String timeline="SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=?";
                String head=null;
                Models.Draw[] delivered=new Models.Draw[2];
                for(int poll=0;poll<2;poll++){
                    String id;
                    try(var scope=IssueTimelineWriterR30.requestScope(IssueTimelineR30.EventRole.LIVE)){
                        id=FetchLedgerR925.begin(store,"GET","https://fixture.invalid/receipt");
                    }
                    assertFalse(id.isEmpty());
                    Models.Draw d=bound(id);
                    ApiClient.RawHttpResult response=new ApiClient.RawHttpResult();
                    response.httpCode=200;
                    response.ok=true;
                    response.body=RAW;
                    response.bodyCompleteWallMs=d.fetchTime+poll*1000L;
                    response.bodyCompleteMonoMs=42000L+poll*1000L;
                    FetchLedgerR925.complete(store,id,10,response);
                    String hash=DrawHashR36.sha256V2(d);
                    FetchLedgerR925.payload(store,id,SOURCE,ISSUE,true,"synthetic",hash);
                    String event=IssueTimelineWriterR30.eventId(ISSUE,IssueTimelineR30.EventKind.DRAW,id,hash);
                    JSONObject origin=new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_RAW_PANEL,event));
                    assertEquals("LIVE",origin.getString("event_role"));
                    assertEquals(response.bodyCompleteWallMs,origin.getLong("wall_first_observed"));
                    assertEquals(response.bodyCompleteMonoMs,origin.getLong("mono_first_observed"));
                    assertFalse(origin.has("wall_validated"));
                    assertFalse(origin.has("wall_draw_committed"));
                    assertFalse("a different request cannot resolve this poll",
                            FetchLedgerR925.committedPollR35(db,d));
                    delivered[poll]=d;
                    long row=store.saveDraw(d);
                    assertTrue(FetchLedgerR925.committedPollR35(db,d));
                    if(poll==0){assertTrue(row>0);head=event;}
                    else assertEquals(-1L,row);
                    JSONObject linked=new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_DRAW_PANEL,event));
                    assertEquals(poll==0,linked.getBoolean("canonical_draw_head"));
                    assertTrue(linked.has("wall_draw_committed"));
                    assertEquals(0,linked.getInt("duplicate_marks"));
                    assertEquals(response.bodyCompleteMonoMs,linked.getLong("mono_first_observed"));
                    assertEquals(head,new JSONObject(scalar(db,timeline,IssueTimelineR30.EVENT_HEAD_PANEL,
                            ISSUE+"|"+hash)).getString("event_id"));
                    assertEquals("2",scalar(db,"SELECT COUNT(*) FROM "+EVENTS
                            +" WHERE attempt_id=? AND event_type IN('FETCH_BINDING_R82','FETCH_CANONICAL_BINDING_R82')",id));
                }
                try(SQLiteDatabase other=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    for(Models.Draw d:delivered)assertTrue(FetchLedgerR925.committedPollR35(other,d));
                    checkUnknownAfterReopen(other,delivered[1]);
                    assertEquals("2",scalar(other,"SELECT COUNT(*) FROM "+LEDGER+" WHERE latest_issue=?",ISSUE));
                    assertEquals("1",scalar(other,"SELECT COUNT(*) FROM draws WHERE issue=?",ISSUE));
                    assertEquals("1",scalar(other,"SELECT COUNT(*) FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK
                            +" WHERE target_issue=?",ISSUE));
                    assertEquals("1",scalar(other,"SELECT COUNT(*) FROM r26_feedback"));
                    assertEquals("2",scalar(other,"SELECT COUNT(*) FROM r27_chart_cache WHERE panel_id=?",IssueTimelineR30.EVENT_DRAW_PANEL));
                    String attempts=scalar(other,"SELECT count(*) FROM r35_provenance_attempts WHERE issue=?",ISSUE);
                    String accepts=scalar(other,"SELECT count(*) FROM r35_acceptance_attempts WHERE issue=?",ISSUE);
                    System.out.println("INDEPENDENT_HTTP separateRequests=2 committedTimelineRows=2 draws=1 feedback=1 tasks=1 provenanceWrites="+attempts+" acceptedInserts="+accepts);
                    assertEquals("1",attempts);
                    assertEquals("identical polling hit canonical INSERT", "1",accepts);
                    assertEquals("1",scalar(other,"SELECT count(*) FROM "+EVENTS
                            +" WHERE event_type='FETCH' AND stage='CANONICAL_ACCEPTED' AND target_issue=?",ISSUE));
                }
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                        DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                                "R344_B05_CHECKPOINT_FIXTURE_SCHEMA"),w->{
                            verifyReplayEvidence(w);
                            return 0;
                        });
                try(SQLiteDatabase other=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                    assertEquals("1",scalar(other,"SELECT COUNT(*) FROM "+DbHelper.TABLE_R811_DRAW_PROVENANCE));
                    assertEquals("0",scalar(other,"SELECT dirty FROM draws WHERE issue=?",ISSUE));
                    assertEquals("1",scalar(other,"SELECT COUNT(*) FROM r26_feedback"));
                    assertEquals("1",scalar(other,"SELECT COUNT(*) FROM r35_provenance_attempts"));
                    assertEquals("1",scalar(other,"SELECT COUNT(*) FROM r35_acceptance_attempts"));
                    assertEquals("ok",scalar(other,"PRAGMA integrity_check"));
                }
            } finally {store.close();}
            return null;
        });
        new Thread(task,"synthetic-r35-receipt").start();
        task.get(360,java.util.concurrent.TimeUnit.SECONDS);
    }

    // Corrupt a disposable copy only. Losing a commit acknowledgement must not
    // trigger a write to the raw request, a later timestamp, or a second callback.
    private static void checkUnknownAfterReopen(SQLiteDatabase original,Models.Draw d) throws Exception {
        File copy=File.createTempFile("recovery35-",".db",InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getCacheDir());
        String canonical=DbHelper.TABLE_R811_DRAW_CANONICAL;
        String tasks=DbHelper.TABLE_R36_SETTLEMENT_TASK;
        try{
            try(SQLiteDatabase w=SQLiteDatabase.openOrCreateDatabase(copy,null)){
                w.execSQL("ATTACH DATABASE ? AS observed",new Object[]{original.getPath()});
                for(String name:new String[]{LEDGER,EVENTS,"draws",canonical,tasks,"r26_feedback"})
                    w.execSQL("CREATE TABLE main."+name+" AS SELECT * FROM observed."+name);
                w.execSQL("UPDATE main.draws SET rowid=(SELECT rowid FROM observed.draws WHERE issue=?)",
                        new Object[]{ISSUE});
                w.execSQL("DETACH DATABASE observed");
            }
            try(SQLiteDatabase r=SQLiteDatabase.openDatabase(copy.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertTrue(FetchLedgerR925.committedPollR35(r,d));
                d.fetchTime++;
                try{assertThrows(IllegalStateException.class,()->FetchLedgerR925.committedPollR35(r,d));}
                finally{d.fetchTime--;}
            }
            try(SQLiteDatabase w=SQLiteDatabase.openOrCreateDatabase(copy,null)){
                w.beginTransaction();
                try{assertFalse(FetchLedgerR925.committedPollR35(w,d));}finally{w.endTransaction();}
                var clocks=new java.util.LinkedHashMap<String,Object>();
                FetchLedgerR925.copyBoundRoundClocks(d,clocks);
                String id=(String)clocks.get("requestId");
                assertNotNull(id);
                java.util.List<String> attacks=new java.util.ArrayList<>();
                for(int i=1;i<=10;i++) attacks.add("UPDATE draws SET n"+i+"=n"+i+"+10");
                java.util.Collections.addAll(attacks,
                        "UPDATE draws SET dirty=1","UPDATE draws SET open_time=open_time+1",
                        "UPDATE draws SET rowid=rowid+1","UPDATE draws SET draw_hash_v2='foreign'",
                        "UPDATE "+canonical+" SET status='DRAW_CONFLICT_HARD_BLOCK'",
                        "UPDATE "+canonical+" SET canonical_draw_hash='foreign'",
                        "UPDATE "+tasks+" SET draw_hash='foreign'",
                        "UPDATE "+tasks+" SET draw_issue='foreign'",
                        "UPDATE r26_feedback SET payload='foreign'",
                        "UPDATE r26_feedback SET source_hash='foreign'",
                        "UPDATE "+LEDGER+" SET status='PAYLOAD_REJECTED_BUSINESS' WHERE request_id=?",
                        "UPDATE "+LEDGER+" SET payload_hash='foreign' WHERE request_id=?",
                        "UPDATE "+LEDGER+" SET source_line='foreign' WHERE request_id=?",
                        "UPDATE "+LEDGER+" SET http_code=429 WHERE request_id=?",
                        "UPDATE "+LEDGER+" SET received_at=0 WHERE request_id=?",
                        "UPDATE "+EVENTS+" SET payload_text='foreign' WHERE attempt_id=? AND event_type='FETCH_BINDING_R82'",
                        "UPDATE "+EVENTS+" SET payload_hash='foreign' WHERE attempt_id=? AND event_type='FETCH_CANONICAL_BINDING_R82'",
                        "UPDATE "+EVENTS+" SET attempt_id='foreign' WHERE attempt_id=?");
                for(String attack:attacks){
                    w.execSQL("SAVEPOINT bad_receipt");
                    try{
                        if(attack.endsWith("?")||attack.contains("=? "))w.execSQL(attack,new Object[]{id});
                        else w.execSQL(attack);
                        assertTrue(attack,Long.parseLong(scalar(w,"SELECT changes()"))>0L);
                        String writes=scalar(w,"SELECT total_changes()");
                        boolean accepted;
                        try{accepted=FetchLedgerR925.committedPollR35(w,d);}
                        catch(IllegalStateException rejected){
                            assertTrue(rejected.toString(),rejected.getMessage().startsWith("HTTP_REQUEST_"));
                            accepted=false;
                        }
                        assertFalse(attack,accepted);
                        assertEquals(writes,scalar(w,"SELECT total_changes()"));
                    }finally{
                        w.execSQL(";ROLLBACK TO bad_receipt");
                        w.execSQL("RELEASE bad_receipt");
                    }
                    assertTrue(attack,FetchLedgerR925.committedPollR35(w,d));
                }
                assertEquals(28,attacks.size());
                assertEquals("ok",scalar(w,"PRAGMA integrity_check"));
            }
        }finally{SQLiteDatabase.deleteDatabase(copy);}
    }

    private static void verifyReplayEvidence(SQLiteDatabase db){
        String provenance=DbHelper.TABLE_R811_DRAW_PROVENANCE;
        String canonical=DbHelper.TABLE_R811_DRAW_CANONICAL;
        db.execSQL("SAVEPOINT poll_negative");
        try{
            // A later observation time cannot move first visibility or reimport a proven row.
            Models.Draw repeat=bound("r35-synthetic-provenance-only");
            String first=scalar(db,"SELECT first_seen_at FROM draws WHERE issue=?",ISSUE);
            repeat.fetchTime+=5000L;
            assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,repeat).confirmed);
            assertEquals(first,scalar(db,"SELECT first_seen_at FROM draws WHERE issue=?",ISSUE));
            assertEquals("1",scalar(db,"SELECT COUNT(*) FROM r35_provenance_attempts"));
            // A new source and distinct raw bytes both still require genuine evidence.
            Models.Draw alternate=bound("r35-synthetic-second-source");
            alternate.sourceLine="OTHER_SYNTHETIC";
            assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,alternate).confirmed);
            alternate.rawJson="changed reply";
            assertTrue(DrawCanonicalizerR811.observeWithinWrite(db,alternate).confirmed);
            assertEquals("3",scalar(db,"SELECT COUNT(*) FROM "+provenance));
            assertEquals("3",scalar(db,"SELECT source_count FROM "+canonical));
            String inserts=scalar(db,"SELECT COUNT(*) FROM r35_provenance_attempts");
            // Restoring an older observation with a conflicting permutation must
            // revoke the previously confirmed state, even on an exact primary replay.
            db.execSQL("UPDATE "+provenance+" SET permutation='02,01,03,04,05,06,07,08,09,10' "
                    +"WHERE source_line='OTHER_SYNTHETIC'");
            assertFalse(DrawCanonicalizerR811.observeWithinWrite(db,repeat).confirmed);
            assertEquals(inserts,scalar(db,"SELECT COUNT(*) FROM r35_provenance_attempts"));
            assertEquals("DRAW_CONFLICT_HARD_BLOCK",scalar(db,"SELECT status FROM "+canonical));
            assertEquals("1",scalar(db,"SELECT dirty FROM draws WHERE issue=?",ISSUE));
            assertEquals(SettlementTaskStoreR36.INVALID_DRAW_TERMINAL,
                    scalar(db,"SELECT status FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" WHERE target_issue=?",ISSUE));
        }finally{
            db.execSQL(";ROLLBACK TO poll_negative");
            db.execSQL("RELEASE poll_negative");
        }
    }

    @Test public void receiptScalarChecksEveryOriginalFieldAfterReopen() throws Exception{
        File file=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),
                "proof35-"+java.util.UUID.randomUUID()+".db");
        String[] names={"event_id","game_code","target_issue","epoch_id","attempt_id","event_type","stage",
                "state_rank","payload_text","payload_hash","source","dedup_key"};
        java.util.List<RuntimeEventLedgerR926.Event> events=new java.util.ArrayList<>();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            db.beginTransaction();
            try{
                RuntimeEventLedgerR926.ensureSchema(db);
                for(int i=0;i<names.length+2;i++){
                    var e=RuntimeEventLedgerR926.Event.of(ISSUE,"epoch-r35","poll-"+i,"FETCH_BINDING_R82",
                            "PARSED_DRAW",3,"{\"canonical\":\"回执\"}","synthetic","poll-receipt-"+i);
                    events.add(e);
                    android.content.ContentValues v=new android.content.ContentValues();
                    String[] values={e.eventId(),e.gameCode,e.targetIssue,e.epochId,e.attemptId,e.type,e.stage,
                            null,e.payloadText,e.payloadHash,e.source,e.dedupKey};
                    for(int k=0;k<names.length;k++){
                        if(k==7)v.put(names[k],e.rank);
                        else v.put(names[k],values[k]);
                    }
                    v.put("created_at",e.createdAt+1);
                    if(i==7)v.put("state_rank",3.25);
                    else if(i<names.length)v.put(names[i],values[i]+"/drift");
                    else if(i==names.length)v.put("state_rank",4);
                    db.insertOrThrow(EVENTS,null,v);
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            for(int pass=0;pass<2;pass++)for(int i=0;i<events.size();i++){
                assertEquals(i<names.length?names[i]:"rank or new timestamp",
                        i==events.size()-1,RuntimeEventLedgerR926.hasOriginalReceipt(db,events.get(i)));
            }
            assertEquals("ok",scalar(db,"PRAGMA integrity_check"));
        }
    }
}
