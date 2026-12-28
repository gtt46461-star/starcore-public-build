package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class R344B04RealtimeNativeTest {
    private static final String TASKS = DbHelper.TABLE_R36_SETTLEMENT_TASK;
    private static final String SHADOWS = DbHelper.TABLE_R35_SHADOW_OBSERVATION;

    private static Models.Draw draw(int index, long at) {
        Models.Draw draw = new Models.Draw();
        draw.issue = String.format(Locale.ROOT, "20261201%04d", index);
        draw.openTime = at;
        draw.fetchTime = at + 1;
        draw.sourceLine = "R344_ENGINEERING_MONITORED_DRAW";
        for (int i=0; i<10; i++) draw.numbers[i]=(i+index)%10+1;
        return draw;
    }

    private static String scalar(SQLiteDatabase db, String sql, String issue) {
        try (Cursor c=db.rawQuery(sql, new String[]{issue})) {
            return c.moveToFirst() ? c.getString(0) : "";
        }
    }

    @Test public void fetchAdmissionRollsBackAndReplaysOnlyTheFailedSideEffect() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            var instrument=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
            var activity=instrument.startActivitySync(new android.content.Intent(app,MainActivity.class)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            DbStore store=new DbStore(app);
            ServiceHeartbeatStore heartbeat=new ServiceHeartbeatStore(app);
            var instance=AutoFetchService.class.getDeclaredField("activeInstanceR82");
            var generation=AutoFetchService.class.getDeclaredField("fetchGenerationR31");
            var ready=AutoFetchService.class.getDeclaredMethod("liveFetchGenerationR344",long.class);
            var ingest=AutoFetchService.class.getDeclaredMethod("saveApiResultDraws",Models.ApiResult.class,
                    Runnable.class,boolean.class,boolean.class,java.util.Map.class);
            var publish=AutoFetchService.class.getDeclaredMethod("postLiveRuntimeStateR344",long.class,
                    String.class,String.class);
            var hint=AutoFetchService.class.getDeclaredMethod("readLiveFetchTargetHintR344",long.class);
            var remember=AutoFetchService.class.getDeclaredMethod("rememberLiveFetchHeadR344",long.class,Models.Draw.class);
            var lastError=AutoFetchService.class.getDeclaredField("lastError");
            for(var member:new java.lang.reflect.AccessibleObject[]{instance,generation,ready,ingest,publish,hint,remember,lastError})
                member.setAccessible(true);
            try {
                instrument.runOnMainSync(()->activity.findViewById(R.id.btn_start).performClick());
                AutoFetchService owner=null;
                long version=0, waitBy=SystemClock.elapsedRealtime()+30000L;
                while(SystemClock.elapsedRealtime()<waitBy){
                    owner=(AutoFetchService)instance.get(null);
                    if(owner!=null){version=generation.getLong(owner);if((Boolean)ready.invoke(owner,version))break;}
                    SystemClock.sleep(100L);
                }
                checks.require(owner!=null && (Boolean)ready.invoke(owner,version),"The UI started the original ingest owner");
                long opened=System.currentTimeMillis()-1000L;
                Models.Draw source=draw(717,opened),stale=draw(718,opened),stopped=draw(719,opened);
                Models.ApiResult value=Models.ApiResult.ok(source,"PRIMARY");
                SQLiteDatabase db=store.readable();
                java.util.Map<String,Object> rejected=fetchGenerationClocksR344(version);
                java.util.concurrent.atomic.AtomicInteger sideEffects=new java.util.concurrent.atomic.AtomicInteger();
                store.coordinatorR36().runAtomicWriteOrThrowF01("R344_TEST_DRAW_REFUSAL",tx->{
                    tx.execSQL("CREATE TRIGGER r344_test_reject_controlled_draw BEFORE INSERT ON draws "
                            + "WHEN NEW.issue='"+source.issue+"' BEGIN SELECT RAISE(ABORT,'R344_TEST_DRAW_BEFORE_WRITE'); END");
                    return null;
                });
                try {
                    requireFetchSideFailureR344(ingest,owner,value,sideEffects::incrementAndGet,rejected,checks);
                } finally {
                    store.coordinatorR36().runAtomicWriteOrThrowF01("R344_TEST_DRAW_REFUSAL",tx->{
                        tx.execSQL("DROP TRIGGER r344_test_reject_controlled_draw");return null;
                    });
                }
                checks.equal(source.issue,rejected.get("attemptedIssue"),"The unsuccessful attempt retained its input issue");
                checks.require(rejected.containsKey("writeSubmittedMono") && !rejected.containsKey("commitReturnMono")
                                && !rejected.containsKey("issue") && !rejected.containsKey("writeOutcome")
                                && !rejected.containsKey("readbackMono") && sideEffects.get()==0,
                        "The rejected write had neither a verified receipt nor a consumer");
                checks.equal("0",scalar(db,"SELECT count(*) FROM draws WHERE issue=?",source.issue),"The write rolled back");
                checks.equal("0",scalar(db,"SELECT count(*) FROM "+TASKS+" WHERE target_issue=?",source.issue),
                        "Rollback left no partial settlement task");
                java.util.Map<String,Object> failedSide=fetchGenerationClocksR344(version);
                requireFetchSideFailureR344(ingest,owner,value,()->{throw new IllegalStateException("CONTROLLED_POST_COMMIT_FAILURE");},failedSide,checks);
                checks.equal("NEW_COMMIT",failedSide.get("writeOutcome"),"The original durable draw preceded the side failure");
                checks.equal(source.issue,failedSide.get("attemptedIssue"),"The attempted issue matched the original");
                checks.equal(source.issue,failedSide.get("issue"),"Readback independently matched the submitted issue");
                checks.require((long)failedSide.get("writeSubmittedMono")<=(long)failedSide.get("commitReturnMono")
                                && (long)failedSide.get("commitReturnMono")<=(long)failedSide.get("readbackMono")
                                && (long)failedSide.get("readbackMono")<=(long)failedSide.get("dispatchMono")
                                && !failedSide.containsKey("dispatchReturnedMono"),
                        "Only actual phases through dispatch survived the failed consumer");
                String hash=DrawHashR36.sha256V2(source);
                checks.equal(hash,scalar(db,"SELECT draw_hash_v2 FROM draws WHERE issue=?",source.issue),"The verified draw survived");
                remember.invoke(owner,version,store.getDrawByIssue(source.issue));
                checks.equal(AppConfig.nextIssueText(source.issue),hint.invoke(owner,version),
                        "HTTP can begin with the last durable source before another database read");
                remember.invoke(owner,version-1,stale);
                checks.equal(AppConfig.nextIssueText(source.issue),hint.invoke(owner,version),
                        "An earlier owner cannot replace the confirmed head used by the transport");
                java.util.Map<String,Object> replay=fetchGenerationClocksR344(version);
                ingest.invoke(owner,value,(Runnable)sideEffects::incrementAndGet,false,false,replay);
                checks.equal("DURABLE_REPLAY",replay.get("writeOutcome"),"Recovery reused the same original write");
                checks.equal(hash,replay.get("drawHash"),"Replay read back the same canonical bytes");
                checks.require(!replay.containsKey("commitReturnMono") && sideEffects.get()==1,
                        "Only the designated side effect ran during replay");
                checks.equal("1",scalar(db,"SELECT count(*) FROM "+TASKS+" WHERE target_issue=?",source.issue),
                        "A single exact settlement task remained");
                java.util.Map<String,Object> staleClocks=fetchGenerationClocksR344(version-1);
                ingest.invoke(owner,Models.ApiResult.ok(stale,"PRIMARY"),(Runnable)sideEffects::incrementAndGet,false,false,staleClocks);
                String staleProjection="R344_STALE_RUNTIME_PROJECTION";
                publish.invoke(owner,version-1,AppConfig.SERVICE_STATUS_API_ERROR,staleProjection);
                checks.require(!staleProjection.equals(lastError.get(owner)),"The old generation could not publish runtime state");
                instrument.runOnMainSync(()->activity.findViewById(R.id.btn_stop).performClick());
                waitBy=SystemClock.elapsedRealtime()+10000L;
                while(SystemClock.elapsedRealtime()<waitBy && (Boolean)ready.invoke(owner,version))SystemClock.sleep(50L);
                checks.require(!heartbeat.isUserEnabled() && !(Boolean)ready.invoke(owner,version),"The original UI stopped the service");
                java.util.Map<String,Object> stoppedClocks=fetchGenerationClocksR344(version);
                ingest.invoke(owner,Models.ApiResult.ok(stopped,"PRIMARY"),(Runnable)sideEffects::incrementAndGet,false,false,stoppedClocks);
                publish.invoke(owner,version,AppConfig.SERVICE_STATUS_API_ERROR,staleProjection);
                checks.equal("",hint.invoke(owner,version),"The stopped service did not retain an active HTTP hint");
                checks.require(!staleProjection.equals(lastError.get(owner))
                                && !staleProjection.equals(store.getState("last_error","")),
                        "A stopped service could not leave a stale persisted or visible projection");
                for(Models.Draw invalid:new Models.Draw[]{stale,stopped})
                    checks.equal("0",scalar(db,"SELECT count(*) FROM draws WHERE issue=?",invalid.issue),"Late response left no business draw");
                checks.equal("GENERATION_INVALID_BEFORE_WRITE",staleClocks.get("writeOutcome"),"The older generation was rejected");
                checks.require(!stoppedClocks.containsKey("readbackMono") && sideEffects.get()==1,"Stopped round did not publish");
                checks.database("ENGINEERING_SYNTHETIC",source.issue,opened,RuntimeObservationScopeR341.databaseIdentity(db));
                checks.record("originalDrawHash",hash);checks.record("insertRefusedBeforeReadback",true);
                checks.record("durableAfterFailure",failedSide.get("writeOutcome"));checks.record("replayed",replay.get("writeOutcome"));
                checks.record("olderGeneration",staleClocks.get("writeOutcome"));checks.record("stoppedReadbacks",0);
                checks.record("staleStatusProjectionRejected",true);
                checks.record("confirmedHeadHintSurvivedOldGeneration",true);
                checks.record("sideEffectCalls",sideEffects.get());
            } finally {
                heartbeat.setUserEnabled(false);
                BootReceiver.stopAutoFetchService(app);
                instrument.runOnMainSync(activity::finish);
                store.close();
            }
        });
    }

    private static java.util.Map<String,Object> fetchGenerationClocksR344(long generation) {
        java.util.Map<String,Object> clocks=new java.util.LinkedHashMap<>();
        clocks.put("generation",generation);
        return clocks;
    }

    private static void requireFetchSideFailureR344(java.lang.reflect.Method method,AutoFetchService owner,
            Models.ApiResult value,Runnable effect,java.util.Map<String,Object> clocks,Field173NativeEvidence.Checks checks)
            throws Exception {
        try {
            method.invoke(owner,value,effect,false,false,clocks);
            throw new AssertionError("The original ingest must expose its failed phase");
        } catch (java.lang.reflect.InvocationTargetException failure) {
            checks.equal("R48_DRAW_SAVE_RETRY_REQUIRED",failure.getCause().getMessage(),"Ingest exposed the original recovery reason");
        }
    }

    @Test public void actualFetchWriterRowsReopenIntoSeparateHoldAndWaitDistributions() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            String issue="202612010633", dbId;
            java.util.Map<String,Object> anchor=new java.util.LinkedHashMap<>();
            DbStore store=new DbStore(app);
            try{
                Field173NativeEvidence.prepareResearchSchema(store);
                SQLiteDatabase db=store.readable();
                DatabaseCoordinator migration=store.coordinatorForResearchR952();
                try {
                    migration.runRuntimeBaseMigrationR344(ignored -> null);
                    throw new AssertionError("The original startup reservation must be required");
                } catch (IllegalStateException rejected) {
                    checks.equal("R344_RUNTIME_BASE_STARTUP_TURN_REQUIRED",rejected.getMessage(),
                            "Without the startup owner the DDL does not enter SQLite");
                }
                try (DatabaseCoordinator.StartupRetentionTurnR343 turn=migration.startupRetentionTurnR343()) {
                    checks.require(turn.acquire(),"The original startup owner acquired its reservation");
                    migration.runRuntimeBaseMigrationR344(ddl -> {
                        checks.require(ddl!=db && ddl.inTransaction(),"Startup used the existing single writer and its dedicated DDL handle");
                        checks.equal(db.getPath(),ddl.getPath(),"Migration kept the exact application database file");
                        com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.ensure(ddl);
                        com.ethk3.novaonepro.strategyv2.SchemaR27.ensure(ddl);
                        return null;
                    });
                }
                checks.require(com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26.ready(db),
                        "The live pool reopened the runtime schema from the original database");
                checks.record("runtimeBaseDdlDedicatedSameFile",true);
                checks.record("runtimeBaseDdlMissingTurnRejected",true);
                dbId=RuntimeObservationScopeR341.databaseIdentity(db);
                String envelope=MainWriterFaultProjectionR342.capture(app,db,null);
                checks.require(envelope!=null,"Original report sampler provided producer scope");
                com.ethk3.novaonepro.strategyv2.WriterHoldLedgerR30.bindMainWriterScope(envelope);
                org.json.JSONObject original=new org.json.JSONObject(new org.json.JSONObject(envelope).getString("original"));
                for(String field:new String[]{"releaseId","sourceCommit","processEpoch","bootId","databaseIdentity"})
                    anchor.put(field,original.getString(field));
                for(int i=0;i<6;i++){
                    String id=FetchLedgerR925.begin(store,"GET","https://fixture.invalid/writer-window");
                    ApiClient.RawHttpResult raw=new ApiClient.RawHttpResult();
                    raw.ok=true;raw.httpCode=200;raw.body="writer measurements "+i;
                    FetchLedgerR925.complete(store,id,15,raw);
                    FetchLedgerR925.payload(store,id,"engineering",issue,true,"observed");
                }
                long limit=SystemClock.elapsedRealtime()+30000;
                do{
                    com.ethk3.novaonepro.strategyv2.HoldLedgerFlushR30.maybeFlush(store);
                    if("2".equals(scalar(db,"SELECT count(DISTINCT operation) FROM r30_writer_hold WHERE critical=1"
                            +" AND operation IN ('R925_FETCH_COMPLETE','R925_FETCH_PAYLOAD') AND count>=CAST(? AS INTEGER)",
                            "6")))break;
                    SystemClock.sleep(50);
                }while(SystemClock.elapsedRealtime()<limit);
                anchor.put("observationState","OBSERVED_AS_OF_SNAPSHOT_INTERVAL");
                anchor.put("snapshotPinEarliestMonoMs",SystemClock.elapsedRealtime());
            }finally{store.close();}
            try(SQLiteDatabase reopened=SQLiteDatabase.openDatabase(store.readable().getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                java.util.List<Object> windows=new java.util.ArrayList<>();
                try(Cursor row=reopened.rawQuery("SELECT operation,critical,count,histogram_json,process_session FROM r30_writer_hold"
                        +" WHERE critical=1 AND operation IN ('R925_FETCH_COMPLETE','R925_FETCH_PAYLOAD') ORDER BY operation",null)){
                    while(row.moveToNext()){
                        java.util.Map<String,Object> values=new java.util.LinkedHashMap<>();
                        values.put("operation",row.getString(0));values.put("critical",row.getLong(1));
                        values.put("count",row.getLong(2));values.put("histogram_json",row.getString(3));
                        values.put("process_session",row.getString(4));windows.add(values);
                    }
                }
                checks.equal(2,windows.size(),"Both original fetch operation histograms survived reopening");
                java.util.Map<?,?> measured=writerMetricR344(windows,anchor);
                checks.equal("MEASURED_MATCHING_CLOSED_WINDOWS",measured.get("status"),"Captured closed window matched its producer");
                long hold=((Number)measured.get("holdObservations")).longValue();
                long wait=((Number)measured.get("waitObservations")).longValue();
                checks.require(hold>=12 && hold==wait,"Both distributions had the full denominator");
                java.util.Map<String,Object> mismatched=new java.util.LinkedHashMap<>(anchor);
                mismatched.put("processEpoch","foreign-control");
                checks.equal("UNKNOWN_NO_MATCHING_OBSERVATIONS",writerMetricR344(windows,mismatched).get("status"),
                        "Different producer epoch did not contribute any observations");
                checks.equal("UNKNOWN_SNAPSHOT_CLOCK_ANCHOR",writerMetricR344(windows,java.util.Collections.emptyMap()).get("status"),
                        "Missing monotonic pin stayed unknown");
                checks.database("ENGINEERING_SYNTHETIC",issue,System.currentTimeMillis(),dbId);
                checks.record("operations",2);checks.record("holdObservations",hold);checks.record("waitObservations",wait);
                checks.record("holdP95",measured.get("holdP95IntervalMs"));checks.record("waitP95",measured.get("waitP95IntervalMs"));
                checks.record("writerWindows",windows);checks.record("writerScope",anchor);
                checks.record("reopenedWindowSha256",V51ChecksumEngine.sha256(com.ethk3.novaonepro.strategyv2.JsonR27.write(windows)));
            }
        });
    }

    private static java.util.Map<?,?> writerMetricR344(java.util.List<Object> windows,java.util.Map<String,Object> anchor){
        com.ethk3.novaonepro.strategyv2.ReportR27.R30Input snapshot=
                new com.ethk3.novaonepro.strategyv2.ReportR27.R30Input(java.util.Collections.emptyMap(),
                        java.util.Collections.emptyMap(),java.util.Map.of("writerWindows",windows,"writerScopeR344",anchor),
                        java.util.Collections.emptyList());
        for(java.util.Map<String,Object> metric:snapshot.metricResults)
            if("M07".equals(metric.get("metricId")))return (java.util.Map<?,?>)metric.get("matchingWriterWindowR344");
        throw new AssertionError("M07 missing");
    }

    @Test public void normalServiceFreezesAndSettlesWhileActivityIsStopped() throws Exception {
        backgroundService(false,false);
    }

    /** Keep the historical B04 reproduction independent. The current transport uses
     * only issued history. Its next two draws arrive over the original HTTPS client. */
    @Test public void scheduledServiceFreezesAndSettlesAfterHomeR35() throws Exception {
        backgroundService(true,false);
    }

    /** Separate warm-history diagnostic. The cold import test above remains
     * independent. The current and following issues are still network only. */
    @Test public void scheduledServiceWithPriorHistoryAfterHomeR35() throws Exception {
        backgroundService(true,true);
    }

    /** Keep both direct-insert probes. This separate case obtains even the
     * historical input via the original network, parser, ledger and writer. */
    @Test public void scheduledServiceWithBoundHistoryAfterHomeR35() throws Exception {
        backgroundService(true,false,true);
    }

    private void backgroundService(boolean scheduled,boolean priorHistory) throws Exception {
        backgroundService(scheduled,priorHistory,false);
    }

    private void backgroundService(boolean scheduled,boolean priorHistory,boolean boundHistory) throws Exception {
        backgroundService(scheduled,priorHistory,boundHistory,false);
    }

    /** The historical R30 fixed issue no longer identifies the current calendar.
     * Use an actual P and P+1 from the scheduled, TLS-bound HOME case. */
    @Test public void clockedServiceDiesAfterTheDrawBeforeSettlementR35() throws Exception {
        backgroundService(true,false,true,true);
    }

    private void backgroundService(boolean scheduled,boolean priorHistory,boolean boundHistory,
                                   boolean interrupt) throws Exception {
        Field173NativeEvidence.CheckedCase scenario=(app,checks)->{
            android.app.Instrumentation instrument=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
            android.os.Bundle args=androidx.test.platform.app.InstrumentationRegistry.getArguments();
            int port=Integer.parseInt(args.getString("r344ProxyPort"));
            String token=args.getString("r344ProviderToken");
            checks.require(port>0 && port<=65535 && token.matches("[a-f0-9]{32}"),"Disposable provider is bound");
            java.net.Proxy endpoint=new java.net.Proxy(java.net.Proxy.Type.HTTP,new java.net.InetSocketAddress("127.0.0.1",port));
            java.net.ProxySelector previousProxy=java.net.ProxySelector.getDefault();
            javax.net.ssl.SSLSocketFactory previousTls=javax.net.ssl.HttpsURLConnection.getDefaultSSLSocketFactory();
            java.net.ProxySelector.setDefault(new java.net.ProxySelector(){
                @Override public java.util.List<java.net.Proxy> select(java.net.URI uri){return java.util.Collections.singletonList(endpoint);}
                @Override public void connectFailed(java.net.URI uri,java.net.SocketAddress address,java.io.IOException failure){}
            });
            javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(testTlsFactoryR344(args.getString("r344FixtureCertificate")));
            java.util.concurrent.CountDownLatch keyStored=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicBoolean readyKey=new java.util.concurrent.atomic.AtomicBoolean();
            KeyProvider.configureAsync(app,"R344SyntheticProviderFixture281406".toCharArray(),(ok,why)->{
                readyKey.set(ok);keyStored.countDown();
            });
            checks.require(keyStored.await(15,java.util.concurrent.TimeUnit.SECONDS) && readyKey.get(),
                    "Fixture used its own credential");
            DbStore store=new DbStore(app);
            android.app.Activity activity=null;
            java.util.concurrent.atomic.AtomicBoolean restartedUi=new java.util.concurrent.atomic.AtomicBoolean();
            java.util.concurrent.atomic.AtomicLong hiddenSince=new java.util.concurrent.atomic.AtomicLong();
            java.util.concurrent.CountDownLatch hidden=new java.util.concurrent.CountDownLatch(1);
            android.app.Application.ActivityLifecycleCallbacks visibility=new android.app.Application.ActivityLifecycleCallbacks(){
                @Override public void onActivityCreated(android.app.Activity a,android.os.Bundle state){}
                @Override public void onActivityStarted(android.app.Activity a){if(hiddenSince.get()>0)restartedUi.set(true);}
                @Override public void onActivityResumed(android.app.Activity a){if(hiddenSince.get()>0)restartedUi.set(true);}
                @Override public void onActivityPaused(android.app.Activity a){}
                @Override public void onActivityStopped(android.app.Activity a){
                    if(a instanceof MainActivity && hiddenSince.compareAndSet(0,SystemClock.elapsedRealtime()))hidden.countDown();
                }
                @Override public void onActivitySaveInstanceState(android.app.Activity a,android.os.Bundle state){}
                @Override public void onActivityDestroyed(android.app.Activity a){}
            };
            android.app.Application runtime=(android.app.Application)app;
            ServiceHeartbeatStore heartbeat=new ServiceHeartbeatStore(app);
            try{
                checks.require(android.os.Build.VERSION.SDK_INT<33 || app.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                                ==android.content.pm.PackageManager.PERMISSION_GRANTED,
                        "The disposable user had already completed notification permission setup");
                if(interrupt){
                    checks.require(!heartbeat.isUserEnabled(),"Watchdog remains off until the real UI start");
                    prepareInterruptedSchemaR35(instrument,store);
                    checks.require(!heartbeat.isUserEnabled()&&store.getLatestDraw()==null,
                            "No default background owner consumed the single scheduled seed request");
                }else Field173NativeEvidence.prepareResearchSchema(store);
                if(scheduled){
                    // Choose the test interval only after a real UTC minute boundary.
                    // This leaves the full setup interval for the 240-row cold seed
                    // and Android navigation. Never retarget once the base is fixed.
                    long now=System.currentTimeMillis();
                    String edge=com.ethk3.novaonepro.research.slowstage.StageClock.targetAt(now);
                    ClockedHistoryR35.await(com.ethk3.novaonepro.research.slowstage.StageClock.due(edge));
                }
                long started=System.currentTimeMillis();
                long base=scheduled ? ClockedHistoryR35.nextBase(priorHistory?120000L:60000L)
                        : TargetIssueResolver.firstUnseenOrdinalSU1(started)-1;
                long opened=scheduled ? ClockedHistoryR35.due(base) : started;
                // At most two draws remain until the chosen base. Populate neither
                // of them here. A delayed service must not get help from the test.
                int lastPrior=scheduled?-2:0;
                java.util.List<Models.Draw> history=new java.util.ArrayList<>();
                for(int offset=lastPrior-239;offset<=lastPrior;offset++){
                    if(priorHistory && offset==lastPrior){
                        // The 239 prior rows were already available at the fixed
                        // start. Do not even construct P-2 until it is due.
                        checks.require(history.size()==239&&history.get(238).openTime<=System.currentTimeMillis(),
                                "Existing history precedes the final available minute");
                        checks.equal(239,store.saveDraws(history),"Prior rows committed through the ordinary writer");
                        ClockedHistoryR35.await(opened-120000L);
                    }
                    long ordinal=base+offset;
                    Models.Draw row=new Models.Draw();
                    row.issue=TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
                    row.openTime=opened+offset*60000L;row.fetchTime=row.openTime;row.sourceLine=AppConfig.API_LINE_PRIMARY;
                    for(int i=0;i<10;i++)row.numbers[i]=(int)((ordinal+i)%10)+1;
                    history.add(row);
                }
                if(scheduled){
                    checks.require(history.get(239).openTime<=System.currentTimeMillis(),
                            "No future history was seeded");
                    for(Models.Draw draw:history){
                        org.junit.Assert.assertEquals(com.ethk3.novaonepro.research.slowstage.StageClock.due(draw.issue),draw.openTime);
                    }
                }
                if(priorHistory){
                    checks.equal(1,store.saveDraws(history.subList(239,240)),"Only the last issued minute is new");
                    checks.equal(240,store.getRecentDraws(240).size(),"The full warm history reopens");
                    checks.record("priorHistoryR35",239);
                }else if(!boundHistory)checks.equal(240,store.saveDraws(history),"The existing writer retained the controlled original history");
                checks.require(new DataGuard().checkHistory(history,AppConfig.R815_MIN_CANONICAL_HISTORY).ok,
                        "The original history passed the production source and continuity checks");
                try(java.net.Socket control=new java.net.Socket("127.0.0.1",port)){
                    control.setSoTimeout(8000);
                    control.getOutputStream().write(((scheduled?"R35 ":"R344 ")+token+" "+base+" "+opened+"\n")
                            .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                    java.io.BufferedReader reply=new java.io.BufferedReader(new java.io.InputStreamReader(
                            control.getInputStream(),java.nio.charset.StandardCharsets.US_ASCII));
                    checks.equal("OK",reply.readLine(),"Received the scheduled controlled provider interval");
                }
                if(boundHistory){
                    Models.ApiResult response;
                    try(var role=com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30.requestScope(
                            com.ethk3.novaonepro.strategyv2.IssueTimelineR30.EventRole.BACKFILL)){
                        response=new ApiClient(store).fetchHistory(240);
                    }
                    if(interrupt)checks.require(!heartbeat.isUserEnabled(),
                            "History is bound before the first user-requested start");
                    checks.require(response!=null&&response.success&&response.history!=null,
                            "Original HTTPS history parsed");
                    checks.equal(history.size(),response.history.size(),"Every issued history row arrived");
                    for(int i=0;i<history.size();i++){
                        Models.Draw expected=history.get(i),received=response.history.get(i);
                        org.junit.Assert.assertEquals(expected.issue,received.issue);
                        org.junit.Assert.assertEquals(expected.openTime,received.openTime);
                        org.junit.Assert.assertArrayEquals(expected.numbers,received.numbers);
                        org.junit.Assert.assertTrue(FetchLedgerR925.hasDrawBindingR82(received));
                    }
                    checks.require(new DataGuard().checkHistory(response.history,AppConfig.R815_MIN_CANONICAL_HISTORY).ok,
                            "Production check accepted the downloaded history");
                    checks.equal(240,store.saveDraws(response.history),"Original HTTPS history committed");
                    String next=ClockedHistoryR35.issue(base-1);
                    long bound=com.ethk3.novaonepro.research.slowstage.StageClock.cutoff(next,
                            com.ethk3.novaonepro.research.slowstage.StageClock.Lane.BACKGROUND);
                    VisibleHistoryR35 confirmed=VisibleHistoryR35.capture(store.readable(),next,240,bound);
                    checks.equal(240,confirmed.depth,"Every seed row retains its first HTTP binding");
                    checks.record("boundHistoryR35",confirmed.depth);
                }
                runtime.registerActivityLifecycleCallbacks(visibility);
                activity=instrument.startActivitySync(new android.content.Intent(app,MainActivity.class)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                android.app.Activity shown=activity;
                instrument.runOnMainSync(()->shown.findViewById(R.id.btn_start).performClick());
                org.junit.Assert.assertTrue("Actual app owner enabled from the start control",heartbeat.isUserEnabled());
                try (java.io.InputStream home=new android.os.ParcelFileDescriptor.AutoCloseInputStream(
                        instrument.getUiAutomation().executeShellCommand("input keyevent KEYCODE_HOME"))) {
                    while (home.read()!=-1) { /* Wait for the system input command to return. */ }
                }
                long limit=SystemClock.elapsedRealtime()+150000L;
                if(scheduled){
                    long until=opened-System.currentTimeMillis();
                    checks.require(until>0L,"Service and Home were started before the planned base");
                    limit+=until;
                }
                checks.require(hidden.await(12L,java.util.concurrent.TimeUnit.SECONDS),
                        "The system Home action stopped the actual MainActivity before observation began");
                checks.require(!activityFocusedR344(instrument,shown) && !restartedUi.get(),
                        "The system left the app hidden before the first business observation");
                if(scheduled){
                    checks.require(System.currentTimeMillis()<opened,"Home completed before the planned base");
                    checks.record("baseIssueR35",ClockedHistoryR35.issue(base));
                    checks.record("baseDueR35",opened);
                }
                SQLiteDatabase db=store.readable();
                String issue1=TargetIssueResolver.fromSequenceOrdinalSU1(base+1);
                String issue2=TargetIssueResolver.fromSequenceOrdinalSU1(base+2);
                if(interrupt){
                    interruptPendingSettlementR35(instrument,db,store,heartbeat,shown,restartedUi,issue1,opened+60000L);
                    throw new AssertionError("The settlement interruption returned");
                }
                java.util.List<Object> proof=new java.util.ArrayList<>();
                // Keep the original 2500 ms regression unchanged. In the network-bound
                // case hold the worker from P+2 minus 1s until AFTER the full five-second
                // critical interval. Never choose the hold from an observed arrival.
                final long holdMillis=boundHistory?6500L:2500L;
                long[] delay={0L,0L,0L,0L};
                java.util.concurrent.CountDownLatch delayedDone=new java.util.concurrent.CountDownLatch(1);
                for(String issue:new String[]{issue1,issue2}){
                    if(issue.equals(issue2)){
                        android.os.Handler projections=activeBackgroundProjectionR344();
                        // Schedule directly on the original worker after the first result.
                        // Tester wake-up latency must not shift the intended opening window.
                        long until=Math.max(0L,opened+119000L-System.currentTimeMillis());
                        delay[2]=SystemClock.elapsedRealtime();
                        delay[3]=delay[2]+until;
                        checks.require(projections.postAtTime(()->{
                            delay[0]=SystemClock.elapsedRealtime();
                            SystemClock.sleep(holdMillis);
                            delay[1]=SystemClock.elapsedRealtime();
                            delayedDone.countDown();
                        },SystemClock.uptimeMillis()+until),"Injected delay was posted to the original projection handler");
                    }
                    while(SystemClock.elapsedRealtime()<limit && !"COMPLETED".equals(
                            scalar(db,"SELECT status FROM "+TASKS+" WHERE target_issue=?",issue)))SystemClock.sleep(100);
                    String taskStatus=scalar(db,"SELECT status FROM "+TASKS+" WHERE target_issue=?",issue);
                    if(!"COMPLETED".equals(taskStatus)){
                        android.os.Bundle diagnostic=new android.os.Bundle();
                        org.json.JSONObject observed=new org.json.JSONObject(heartbeat.fetchCadenceJsonR31());
                        var transport=ApiClient.tianshuTransportSnapshot();
                        String writerError=store.getState("draw_save_error","");
                        java.util.regex.Matcher writerCodes=java.util.regex.Pattern.compile("(?:HTTP|R31|R34|R48|R50|CP[0-9]+)_[A-Z0-9_]+").matcher(writerError);
                        java.util.Set<String> writeCodes=new java.util.LinkedHashSet<>();
                        while(writerCodes.find()&&writeCodes.size()<8)writeCodes.add(writerCodes.group());
                        org.json.JSONArray receipts=new org.json.JSONArray();
                        try(Cursor raw=db.rawQuery("SELECT status,latest_issue,error_code FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER
                                +" WHERE request_at>CAST(? AS INTEGER) ORDER BY request_at DESC LIMIT 10",new String[]{Long.toString(opened)})){
                            while(raw.moveToNext())receipts.put(new org.json.JSONObject().put("status",raw.getString(0))
                                    .put("issue",raw.getString(1)).put("error",raw.getString(2)));
                        }
                        org.json.JSONArray failures=new org.json.JSONArray();
                        org.json.JSONArray rounds=observed.optJSONArray("recentRoundClocks");
                        if(rounds!=null)for(int i=Math.max(0,rounds.length()-16);i<rounds.length();i++){
                            org.json.JSONObject round=rounds.getJSONObject(i);
                            if(round.has("failureStage"))failures.put(new org.json.JSONObject()
                                    .put("stage",round.getString("failureStage")).put("class",round.getString("failureClass"))
                                    .put("codes",round.getJSONArray("failureCodes")));
                        }
                        diagnostic.putString("r344BackgroundStages", new org.json.JSONObject()
                                .put("activityStopped",hiddenSince.get()>0)
                                .put("serviceState",heartbeat.runtimeTruthState())
                                .put("drawRows",scalar(db,"SELECT count(*) FROM draws WHERE issue=?",issue))
                                .put("frozenRows",scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION
                                        +" WHERE target_issue=? AND pre_draw_frozen=1",issue))
                                .put("taskState",taskStatus).put("lastProviderAcceptedIssue",transport.lastSuccessfulIssue)
                                .put("roundOutcomes",observed.optJSONObject("roundOutcomes"))
                                .put("writerCodes",new org.json.JSONArray(writeCodes)).put("fetchReceipts",receipts)
                                .put("roundFailures",failures).toString());
                        instrument.sendStatus(2,diagnostic);
                    }
                    checks.equal("COMPLETED",taskStatus,
                            "Actual background owner closed the controlled issue");
                    boolean focused=activityFocusedR344(instrument,shown);
                    android.os.Bundle visibilityReceipt=new android.os.Bundle();
                    visibilityReceipt.putString("r344ActivityVisibility",new org.json.JSONObject()
                            .put("issue",issue).put("task",taskStatus).put("stoppedMono",hiddenSince.get())
                            .put("sampleMono",SystemClock.elapsedRealtime()).put("windowFocused",focused)
                            .put("activityReopened",restartedUi.get()).toString());
                    instrument.sendStatus(2,visibilityReceipt);
                    checks.require(hiddenSince.get()>0 && !focused && !restartedUi.get(),
                            "The Activity remained absent while this issue progressed");
                    long[] clocks=new long[3];
                    String[] hashes=new String[3];
                    String epoch=ProcessBootIdentityR906.id();
                    String boot=com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30.bootId();
                    try(Cursor row=db.rawQuery("SELECT e.event_type,e.payload_hash,s.sample_mono_at FROM "
                            +RuntimeEventLedgerR926.TABLE_EVENT+" e JOIN "+RuntimeObservationScopeR341.EVENT_SCOPE
                            +" s ON s.event_id=e.event_id WHERE e.target_issue=? AND s.release_id=? AND s.source_commit=?"
                            +" AND s.boot_id=? AND s.process_epoch=? AND s.sample_mono_at>=? AND"
                            +" ((e.event_type='CANONICAL' AND e.stage='CANONICAL_COMMITTED')"
                            +" OR (e.event_type='FETCH_CANONICAL_BINDING_R82' AND e.stage='DRAW_COMMIT_LINKED')"
                            +" OR (e.event_type='SETTLED' AND e.stage='COMPLETED')) ORDER BY e.seq LIMIT 128",
                            new String[]{issue,ReleaseManifestR926.MANIFEST_SHA256,BuildConfig.SOURCE_COMMIT_R26,boot,epoch,
                                    Long.toString(hiddenSince.get())})){
                        while(row.moveToNext()){
                            int index="CANONICAL".equals(row.getString(0))?0:"SETTLED".equals(row.getString(0))?2:1;
                            if(hashes[index]==null){hashes[index]=row.getString(1);clocks[index]=row.getLong(2);}
                        }
                    }
                    checks.require(clocks[0]>=hiddenSince.get() && clocks[1]>=clocks[0] && clocks[2]>=clocks[1],
                            "The exact scope reopened freeze, committed source and unique settlement in clock order");
                    checks.equal("1",scalar(db,"SELECT COUNT(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL+" WHERE target_issue=?",issue),
                            "One OOS row remained in the database");
                    proof.add(java.util.Map.of("issue",issue,"freezeMono",clocks[0],"openCommitMono",clocks[1],
                            "settlementMono",clocks[2],"freezeEvidence",hashes[0],"sourceEvidence",hashes[1],"settledEvidence",hashes[2]));
                }
                checks.require(delayedDone.await(10,java.util.concurrent.TimeUnit.SECONDS) && delay[1]-delay[0]>=holdMillis,
                        "The background worker completed the entire scheduled hold");
                org.json.JSONObject cadence=new org.json.JSONObject();
                org.json.JSONObject secondCommit=null,secondProjection=null;
                long sampleLimit=SystemClock.elapsedRealtime()+12000L;
                do{
                    cadence=new org.json.JSONObject(heartbeat.fetchCadenceJsonR31());
                    secondCommit=findTimelineR344(cadence.optJSONArray("recentRoundClocks"),issue2,"writeOutcome","NEW_COMMIT");
                    secondProjection=findTimelineR344(cadence.optJSONArray("recentProjectionClocks"),issue2,"outcome","PROJECTED");
                    if(secondCommit!=null && secondProjection!=null)break;
                    SystemClock.sleep(150);
                }while(SystemClock.elapsedRealtime()<sampleLimit);
                // A late readback can have both stamps present. Preserve the real phase
                // clocks as well as anonymous failed attempts, before the original checks.
                {
                    android.os.Bundle gap=new android.os.Bundle();
                    org.json.JSONObject raw=new org.json.JSONObject();
                    raw.put("issue",issue2);
                    raw.put("sampleMono",SystemClock.elapsedRealtime());
                    raw.put("pauseQueued",delay[2]);raw.put("pauseDue",delay[3]);
                    raw.put("pauseStart",delay[0]);raw.put("pauseEnd",delay[1]);
                    raw.put("newCommit",secondCommit!=null);
                    raw.put("projected",secondProjection!=null);
                    raw.put("holdMs",holdMillis);
                    if(boundHistory){
                        for(String field:new String[]{"wakes","targetSlots","earlyExplicitWakes","missed_tick",
                                "missedByReason","roundOutcomes","recentRoundPhases","durableRoundCountsR344"})
                            raw.put(field,cadence.get(field));
                    }
                    if(secondCommit!=null)for(String stage:new String[]{
                            "writeSubmittedMono","commitReturnMono","readbackMono","dispatchMono"})
                        raw.put(stage,secondCommit.getLong(stage));
                    if(secondProjection!=null)for(String stage:new String[]{"startedMono","finishedMono"})
                        raw.put(stage,secondProjection.getLong(stage));
                    raw.put("latestPersisted",store.getState("latest_draw_issue",""));
                    raw.put("lastUpdate",store.getState("latest_draw_updated_at",""));
                    for(String key:new String[]{"recentRoundClocks","recentProjectionClocks"}){
                        org.json.JSONArray source=cadence.optJSONArray(key);
                        org.json.JSONArray matching=new org.json.JSONArray();
                        if(source!=null)for(int pass=0;pass<3;pass++) {
                            for(int i=0;i<source.length()&&matching.length()<5;i++){
                                org.json.JSONObject row=source.getJSONObject(i);
                                boolean same=issue2.equals(row.optString("issue"))
                                        || issue2.equals(row.optString("attemptedIssue"));
                                boolean interval=key.equals("recentRoundClocks")
                                        && row.optLong("finishedMono",0)>=delay[3]-3000L
                                        && row.optLong("wakeMono",0)<=delay[1];
                                int rank=same && ("NEW_COMMIT".equals(row.optString("writeOutcome"))
                                        || !row.has("readbackMono")) ? 0 : same ? 1 : interval ? 2 : 3;
                                if(rank==pass)matching.put(row);
                            }
                        }
                        raw.put(key,matching);
                    }
                    gap.putString(secondCommit==null || secondProjection==null
                            ?"r24ProjectionGap":"r24ProjectionClocks",raw.toString());
                    instrument.sendStatus(2,gap);
                }
                checks.require(secondCommit!=null && secondProjection!=null,"The service retained both post-commit original clocks");
                if(boundHistory)checks.require(delay[0]<=delay[3]+1000L && delay[1]>=delay[3]+6000L,
                        "Delayed projections cover the full five seconds including the planned opening");
                long wakes=cadence.getLong("wakes"),early=cadence.getLong("earlyExplicitWakes"),missed=cadence.getLong("missed_tick");
                long targetSlots=cadence.getLong("targetSlots");
                checks.equal(wakes-early+missed,targetSlots,"Opportunity accounting retained late and skipped slots");
                checks.require(secondCommit.getLong("writeSubmittedMono")<=secondCommit.getLong("commitReturnMono")
                        && secondCommit.getLong("commitReturnMono")<=secondCommit.getLong("readbackMono")
                        && secondCommit.getLong("readbackMono")<=secondCommit.getLong("dispatchMono")
                        && delay[0]<=secondCommit.getLong("commitReturnMono")
                        && secondCommit.getLong("readbackMono")<delay[1]
                        && secondCommit.getLong("dispatchMono")<delay[1]
                        && delay[1]<=secondProjection.getLong("startedMono")
                        && secondProjection.getLong("startedMono")<=secondProjection.getLong("finishedMono"),
                        "Durable ingest and dispatch were independent of the delayed projection worker");
                long last=secondCommit.getLong("wakeMono");
                for(String stage:new String[]{"transportReturnMono","headStartedMono","headReturnedMono",
                        "validatedMono","originalReadMono","writeSubmittedMono","commitReturnMono",
                        "readbackMono","dispatchMono","finishedMono"}){
                    long sample=secondCommit.getLong(stage);
                    checks.require(sample>=last,"The new-commit phase clock "+stage+" did not regress");
                    last=sample;
                }
                checks.equal(secondCommit.getLong("generation"),secondProjection.getLong("generation"),
                        "The projection and draw shared the same service generation");
                String missing=TargetIssueResolver.fromSequenceOrdinalSU1(base+3);
                String jumped=TargetIssueResolver.fromSequenceOrdinalSU1(base+4);
                long waitForJump=SystemClock.elapsedRealtime()+Math.max(0,opened+270000L-System.currentTimeMillis());
                Models.Draw received=store.getDrawByIssue(jumped);
                while(received==null && SystemClock.elapsedRealtime()<waitForJump){
                    SystemClock.sleep(100);
                    received=store.getDrawByIssue(jumped);
                }
                checks.require(received!=null && received.isValid(),"The ordinary owner ingested the later reported draw");
                checks.require(!activityFocusedR344(instrument,shown) && !restartedUi.get(),
                        "The missing slot was observed without restarting the UI");
                String missingRows=scalar(db,"SELECT count(*) FROM draws WHERE issue=?",missing);
                String late=scalar(db,"SELECT count(1) FROM "+SHADOWS+" s JOIN draws d ON d.issue=s.target_issue"
                        +" WHERE s.target_issue=? AND s.pre_draw_frozen=1 AND s.commit_at>=d.open_time",jumped);
                checks.equal("0",missingRows,"An omitted provider response did not fabricate source data");
                checks.equal("0",late,"The replayed then skipped draw did not manufacture a late predraw");
                checks.equal("1",scalar(db,"SELECT count(*) FROM "+TASKS+" WHERE target_issue=?",jumped),
                        "Source recovery retained a single subsequent settlement duty");
                // A committed draw can be visible before the asynchronous round publication.
                // Wait for the same owner and input, never for a threshold or a particular result.
                org.json.JSONObject finalCadence,jumpReceipt;
                String jumpedHash=DrawHashR36.sha256V2(received);
                do {
                    finalCadence=new org.json.JSONObject(heartbeat.fetchCadenceJsonR31());
                    jumpReceipt=matchingReadbackR24(finalCadence,secondCommit,jumped,jumpedHash);
                    long left=waitForJump-SystemClock.elapsedRealtime();
                    if(jumpReceipt!=null||left<=0)break;
                    SystemClock.sleep(Math.min(100L,left));
                } while(true);
                org.json.JSONObject diagnosticCounts=new org.json.JSONObject();
                diagnosticCounts.put("jumped",jumped);
                diagnosticCounts.put("ownerGeneration",secondCommit.getLong("generation"));
                diagnosticCounts.put("readback",jumpReceipt==null?org.json.JSONObject.NULL:jumpReceipt);
                diagnosticCounts.put("counts",finalCadence.optJSONObject("durableRoundCountsR344"));
                diagnosticCounts.put("recoveries",finalCadence.optJSONArray("recentRecoveryClocksR24"));
                android.os.Bundle receiptStatus=new android.os.Bundle();
                receiptStatus.putString("r24DurableReadback",diagnosticCounts.toString());
                instrument.sendStatus(2,receiptStatus);
                checks.require(jumpReceipt!=null,"The same process and service generation published the exact subsequent draw readback");
                checks.record("jumpReceipt",jumpReceipt);
                org.json.JSONObject counts=finalCadence.getJSONObject("durableRoundCountsR344");
                checks.equal(counts.getLong("observed"),counts.getLong("newCommits")+counts.getLong("durableReplays")
                        +counts.getLong("recoveredUnknownCommits")+counts.getLong("withoutDurableReadback"),
                        "Every recorded round contributed to exactly one durable observation denominator");
                checks.require(counts.getLong("newCommits")>=2 && counts.getLong("durableReplays")>0
                        && counts.getLong("failed")<=counts.getLong("observed"),"Commits, replays and failures have separate counters");
                checks.record("cadence",java.util.Map.of("wakes",wakes,"early",early,"missed",missed,"targetSlots",targetSlots));
                checks.record("durableRoundCounts",counts);
                checks.record("projectionDelayMs",delay[1]-delay[0]);checks.record("projectionDelayFinishedMono",delay[1]);
                checks.record("secondCommit",secondCommit);checks.record("secondProjection",secondProjection);
                checks.record("providerGap",java.util.Map.of("missingIssue",missing,"receivedIssue",jumped,
                        "canonicalDrawHash",DrawHashR36.sha256V2(received),"lateFreezes",Integer.parseInt(late),
                        "missingDraws",Integer.parseInt(missingRows)));
                checks.database("ENGINEERING_SYNTHETIC",issue2,opened+120000L,RuntimeObservationScopeR341.databaseIdentity(db));
                checks.record("activityStoppedMono",hiddenSince.get());checks.record("persistedIssues",proof);
                checks.record("notificationPermissionReady",true);checks.record("activityNeverReopened",!restartedUi.get());
                checks.record("pid",android.os.Process.myPid());checks.record("processEpoch",ProcessBootIdentityR906.id());
            }finally{
                heartbeat.setUserEnabled(false);
                BootReceiver.stopAutoFetchService(app);
                runtime.unregisterActivityLifecycleCallbacks(visibility);
                if(activity!=null){android.app.Activity done=activity;instrument.runOnMainSync(done::finish);}
                store.close();
                java.net.ProxySelector.setDefault(previousProxy);
                javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(previousTls);
            }
        };
        if(!interrupt){
            Field173NativeEvidence.run(scenario);
            return;
        }
        android.content.Context app=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        org.junit.Assert.assertEquals("com.starcore.research.r13.inspection",app.getPackageName());
        org.junit.Assert.assertEquals("/data/user/0/"+app.getPackageName(),app.getApplicationInfo().dataDir);
        org.junit.Assert.assertTrue(android.os.Build.FINGERPRINT.contains("generic")
                ||android.os.Build.HARDWARE.matches("ranchu|goldfish"));
        scenario.run(app,new Field173NativeEvidence.Checks());
    }

    // Same eight-step slices and 150 s cutoff as the existing B04 setup.
    // Sample after the write has returned. Never publish a credential, raw
    // error message, provider body or unverified identifier in the CI output.
    private static void prepareInterruptedSchemaR35(android.app.Instrumentation instrument,
                                                      DbStore store) throws Exception {
        long start=SystemClock.elapsedRealtime(),next=start;
        DatabaseCoordinator owner=store.coordinatorForResearchR952();
        int turns=0;
        for(;;){
            boolean ready=ResearchSchemaCoordinatorR926.ensureToReady(owner,8);
            turns++;
            long now=SystemClock.elapsedRealtime();
            if(now>=next||ready||now-start>=150000L){
                String summary=ResearchSchemaCoordinatorR926.summary();
                String[] fields=summary.split("[|]",3);
                SQLiteDatabase db=store.readable();
                long units=0;
                try(Cursor table=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table'"
                        +" AND name='su1_migration_unit_v2'",null)){
                    if(table.moveToFirst())try(Cursor c=db.rawQuery("SELECT count(*) FROM su1_migration_unit_v2",null)){
                        if(c.moveToFirst())units=c.getLong(0);
                    }
                }
                String cursor=fields.length>1?fields[1].replaceFirst("^cursor=",""):"";
                StringBuilder coded=new StringBuilder();
                java.util.regex.Matcher m=java.util.regex.Pattern.compile(
                        "(?:SU1|CP3|R[0-9]{1,4}|F01|SQLITE)_[A-Z0-9_]{2,64}|SQLite[A-Za-z]+Exception").matcher(summary);
                while(m.find()&&coded.length()<128)coded.append(m.group()).append(' ');
                org.json.JSONObject sample=new org.json.JSONObject()
                        .put("ms",now-start).put("turns",turns).put("units",units).put("ready",ready)
                        .put("step",cursor.matches("[A-Z0-9_]{1,88}")?cursor:"UNKNOWN")
                        .put("state",fields[0].matches("[A-Z0-9_]{1,48}")?fields[0]:"UNKNOWN")
                        .put("codes",coded.toString().trim());
                android.os.Bundle report=new android.os.Bundle();
                report.putString("r35MigrationWindow",sample.toString());
                instrument.sendStatus(2,report);
                next=now+15000L;
            }
            if(ready)return;
            if(now-start>=150000L)throw new AssertionError(ResearchSchemaCoordinatorR926.summary());
            SystemClock.sleep(15L);
        }
    }

    private static String commandR35(android.app.Instrumentation instrument,String command)throws java.io.IOException{
        try(java.io.InputStream in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(
                instrument.getUiAutomation().executeShellCommand(command));
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
            byte[] block=new byte[4096];int n;
            while((n=in.read(block))>=0)out.write(block,0,n);
            return out.toString("UTF-8").trim();
        }
    }

    private static void interruptPendingSettlementR35(android.app.Instrumentation instrument,SQLiteDatabase db,
            DbStore store,ServiceHeartbeatStore heartbeat,android.app.Activity shown,
            java.util.concurrent.atomic.AtomicBoolean restarted,String target,long due)throws Exception {
        org.junit.Assert.assertEquals(com.ethk3.novaonepro.research.slowstage.StageClock.due(target),due);
        // Hold only the existing settlement handler, after the preceding
        // prediction's deadline. The network and real draw writer remain live.
        long start=SystemClock.elapsedRealtime();
        while(System.currentTimeMillis()<due-15000L && SystemClock.elapsedRealtime()-start<240000L)
            SystemClock.sleep(150L);
        org.junit.Assert.assertTrue(System.currentTimeMillis()<due-5000L);
        String frozen=scalar(db,"SELECT record_hash FROM "+SHADOWS+
                " WHERE pre_draw_frozen=1 AND settled=0 AND target_issue=?",target);
        org.junit.Assert.assertTrue("Clocked prediction must precede interruption",frozen.matches("[a-f0-9]{64}"));
        org.junit.Assert.assertNull(store.getDrawByIssue(target));
        android.os.Handler worker=activeWorkerR35("settlementRecoveryHandlerR908");
        java.util.concurrent.CountDownLatch paused=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch finish=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean blocking=new java.util.concurrent.atomic.AtomicBoolean();
        org.junit.Assert.assertTrue(worker.postAtTime(()->{
            blocking.set(true);paused.countDown();
            try{finish.await(30L,java.util.concurrent.TimeUnit.SECONDS);}
            catch(InterruptedException stopped){Thread.currentThread().interrupt();}
            finally{blocking.set(false);}
        },SystemClock.uptimeMillis()+Math.max(0L,due-2000L-System.currentTimeMillis())));
        try{
            org.junit.Assert.assertTrue(paused.await(18,java.util.concurrent.TimeUnit.SECONDS));
            org.junit.Assert.assertTrue("Settlement interruption must precede draw",System.currentTimeMillis()<due);
            while(System.currentTimeMillis()<due+10000L && !"1".equals(
                    scalar(db,"SELECT count(*) FROM draws WHERE issue=?",target)))SystemClock.sleep(50L);
            Models.Draw actual=store.getDrawByIssue(target);
            org.junit.Assert.assertNotNull("The real HTTP owner must commit the draw",actual);
            org.junit.Assert.assertEquals(due,actual.openTime);
            org.junit.Assert.assertTrue(heartbeat.isUserEnabled());
            org.junit.Assert.assertFalse(activityFocusedR344(instrument,shown)||restarted.get());
            // Keep the cold process offline before terminating the test proxy's
            // process. The emulator is permanently discarded after this test.
            commandR35(instrument,"cmd connectivity airplane-mode enable");
            commandR35(instrument,"svc wifi disable");
            commandR35(instrument,"svc data disable");
            org.junit.Assert.assertEquals("1",commandR35(instrument,"settings get global airplane_mode_on"));
            long limit=SystemClock.elapsedRealtime()+6000L;
            while(SystemClock.elapsedRealtime()<limit&&!commandR35(instrument,"ip route show").isEmpty())SystemClock.sleep(150);
            org.junit.Assert.assertEquals("",commandR35(instrument,"ip route show"));
            org.junit.Assert.assertNull(SettlementTaskStoreR36.terminal(store,target));
            org.junit.Assert.assertEquals("0",scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL+
                    " WHERE target_issue=?",target));
            org.junit.Assert.assertEquals("1",scalar(db,"SELECT count(*) FROM "+TASKS+" WHERE target_issue=?",target));
            org.junit.Assert.assertEquals(frozen,scalar(db,"SELECT record_hash FROM "+SHADOWS+
                    " WHERE settled=0 AND target_issue=?",target));
            org.junit.Assert.assertTrue(blocking.get());
            org.json.JSONObject mark=new org.json.JSONObject().put("event","WARM_COMMITTED_BEFORE_SIGKILL")
                    .put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26).put("pid",android.os.Process.myPid())
                    .put("processEpoch",ProcessBootIdentityR906.id()).put("issue",target)
                    .put("databaseIdentity",RuntimeObservationScopeR341.databaseIdentity(db))
                    .put("freezeHash",frozen).put("elapsedMs",SystemClock.elapsedRealtime())
                    .put("clockedDue",due).put("noLabel",true);
            android.util.Log.i("R344_SERVICE_DEATH",mark.toString());
            android.os.Process.killProcess(android.os.Process.myPid());
            throw new AssertionError("Actual SIGKILL returned");
        }finally{finish.countDown();}
    }

    private static boolean activityFocusedR344(android.app.Instrumentation instrument,android.app.Activity activity) {
        java.util.concurrent.atomic.AtomicBoolean focused=new java.util.concurrent.atomic.AtomicBoolean();
        instrument.runOnMainSync(()->focused.set(activity.hasWindowFocus()));
        return focused.get();
    }

    @Test public void realServiceDiesAfterTheDrawAndBeforeBackgroundSettlement() throws Exception {
        android.app.Instrumentation instrument=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        android.content.Context app=instrument.getTargetContext().getApplicationContext();
        org.junit.Assert.assertEquals("The preceding test must use the disposable package's real data root",
                "/data/user/0/"+app.getPackageName(),app.getApplicationInfo().dataDir);
        DbStore store=new DbStore(app);
        final String issue=R30FaultMatrixTest.TARGET;
        R30FaultMatrixTest.seed(store);
        R30FaultMatrixTest.freeze(store);
        android.app.Activity shown=instrument.startActivitySync(new android.content.Intent(app,MainActivity.class)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        instrument.runOnMainSync(()->{
            shown.findViewById(R.id.btn_start).performClick();
            shown.startActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_HOME).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        ServiceHeartbeatStore heartbeat=new ServiceHeartbeatStore(app);
        long readyBy=SystemClock.elapsedRealtime()+20000L;
        while(SystemClock.elapsedRealtime()<readyBy && (shown.hasWindowFocus() || heartbeat.processStartScopeR341().isEmpty()))
            SystemClock.sleep(50);
        org.junit.Assert.assertTrue(heartbeat.isUserEnabled());
        org.junit.Assert.assertFalse(shown.hasWindowFocus());
        org.junit.Assert.assertFalse(heartbeat.processStartScopeR341().isEmpty());
        SQLiteDatabase db=store.readable();
        String canonical=scalar(db,"SELECT record_hash FROM "+SHADOWS+" WHERE target_issue=?",issue);
        org.junit.Assert.assertTrue(canonical.matches("[0-9a-f]{64}"));
        R30FaultMatrixTest.actual(store);
        org.junit.Assert.assertNull("Warm process must leave the already committed draw to the recovered service",
                SettlementTaskStoreR36.terminal(store,issue));
        org.json.JSONObject marker=new org.json.JSONObject().put("event","WARM_COMMITTED_BEFORE_SIGKILL")
                .put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26).put("pid",android.os.Process.myPid())
                .put("processEpoch",ProcessBootIdentityR906.id()).put("issue",issue)
                .put("databaseIdentity",RuntimeObservationScopeR341.databaseIdentity(db))
                .put("freezeHash",canonical).put("elapsedMs",SystemClock.elapsedRealtime());
        android.util.Log.i("R344_SERVICE_DEATH",marker.toString());
        android.os.Process.killProcess(android.os.Process.myPid());
        throw new AssertionError("Actual SIGKILL returned");
    }

    @Test public void recoveredServiceClosesTheOriginalWithNoActivityRestart() throws Exception {
        reopenInterruptedServiceR35(R30FaultMatrixTest.TARGET);
    }

    @Test public void recoveredServiceClosesClockedOriginalWithNoActivityRestartR35() throws Exception {
        android.os.Bundle args=androidx.test.platform.app.InstrumentationRegistry.getArguments();
        String issue=args.getString("r35ClockedIssue");
        org.junit.Assert.assertTrue(TargetIssueResolver.isValid(issue));
        org.junit.Assert.assertEquals(com.ethk3.novaonepro.research.slowstage.StageClock.due(issue),
                Long.parseLong(args.getString("r35ClockedDue")));
        reopenInterruptedServiceR35(issue);
    }

    private void reopenInterruptedServiceR35(String issue) throws Exception {
        android.app.Instrumentation instrument=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        android.os.Bundle args=androidx.test.platform.app.InstrumentationRegistry.getArguments();
        android.content.Context app=instrument.getTargetContext().getApplicationContext();
        ServiceHeartbeatStore heartbeat=new ServiceHeartbeatStore(app);
        DbStore store=new DbStore(app);
        try{
            org.junit.Assert.assertTrue("Original UI enablement survived ordinary process termination",heartbeat.isUserEnabled());
            int oldPid=Integer.parseInt(args.getString("r344InterruptedPid"));
            org.junit.Assert.assertNotEquals(oldPid,android.os.Process.myPid());
            String previousEpoch=args.getString("r344InterruptedEpoch");
            org.junit.Assert.assertNotEquals(previousEpoch,ProcessBootIdentityR906.id());
            SQLiteDatabase db=store.readable();
            String canonical=scalar(db,"SELECT record_hash FROM "+SHADOWS+" WHERE target_issue=?",issue);
            org.junit.Assert.assertEquals(args.getString("r344OriginalFreeze"),canonical);
            org.junit.Assert.assertEquals(args.getString("r344OriginalDatabase"),RuntimeObservationScopeR341.databaseIdentity(db));
            org.junit.Assert.assertNotNull("Confirmed draw survived the terminated process",store.getDrawByIssue(issue));
            boolean recoveryControl=BootReceiver.reconcileAutoFetchService(app,"R344_ORDINARY_PROCESS_RECONNECT");
            long end=SystemClock.elapsedRealtime()+60000L;
            while(SystemClock.elapsedRealtime()<end && !SettlementTaskStoreR36.COMPLETED.equals(
                    scalar(db,"SELECT status FROM "+TASKS+" WHERE target_issue=?",issue)))SystemClock.sleep(100);
            org.junit.Assert.assertEquals(SettlementTaskStoreR36.COMPLETED,scalar(db,"SELECT status FROM "+TASKS+" WHERE target_issue=?",issue));
            org.junit.Assert.assertEquals("1",scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL+" WHERE target_issue=?",issue));
            String settlement=scalar(db,"SELECT settlement_hash FROM "+TASKS+" WHERE target_issue=?",issue);
            org.junit.Assert.assertTrue(settlement.matches("[0-9a-f]{64}"));
            String writer=scalar(db,"SELECT s.process_epoch FROM "+RuntimeObservationScopeR341.EVENT_SCOPE
                    +" s JOIN "+RuntimeEventLedgerR926.TABLE_EVENT+" e ON s.event_id=e.event_id"
                    +" WHERE e.target_issue=? AND e.event_type='SETTLED' AND e.stage='COMPLETED' ORDER BY e.seq DESC LIMIT 1",issue);
            org.junit.Assert.assertEquals(ProcessBootIdentityR906.id(),writer);
            org.json.JSONObject marker=new org.json.JSONObject().put("event","COLD_OWNER_COMMITTED_ORIGINAL")
                    .put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26).put("pid",android.os.Process.myPid())
                    .put("processEpoch",writer).put("issue",issue)
                    .put("databaseIdentity",RuntimeObservationScopeR341.databaseIdentity(db))
                    .put("freezeHash",canonical).put("settlementHash",settlement).put("recoveryRequested",recoveryControl)
                    .put("elapsedMs",SystemClock.elapsedRealtime());
            android.os.Bundle result=new android.os.Bundle();
            result.putString("r344ServiceDeathReadback",marker.toString());
            instrument.sendStatus(2,result);
        }finally{
            heartbeat.setUserEnabled(false);
            BootReceiver.stopAutoFetchService(app);
            store.close();
        }
    }

    private static android.os.Handler activeBackgroundProjectionR344() throws Exception {
        return activeWorkerR35("backfillHandler");
    }
    private static android.os.Handler activeWorkerR35(String worker) throws Exception {
        var instance=AutoFetchService.class.getDeclaredField("activeInstanceR82");
        instance.setAccessible(true);
        var handler=AutoFetchService.class.getDeclaredField(worker);
        handler.setAccessible(true);
        Object owner=instance.get(null);
        if(owner==null)throw new AssertionError("The normal service owner is absent");
        android.os.Handler projection=(android.os.Handler)handler.get(owner);
        if(projection==null)throw new AssertionError("The normal service projection worker is absent");
        return projection;
    }

    private static org.json.JSONObject matchingReadbackR24(org.json.JSONObject cadence,org.json.JSONObject owner,
            String issue,String hash) throws org.json.JSONException {
        for(String key:new String[]{"recentRoundClocks","recentRecoveryClocksR24"}){
            org.json.JSONArray rows=cadence.optJSONArray(key);
            if(rows==null)continue;
            for(int i=0;i<rows.length();i++){
                org.json.JSONObject row=rows.getJSONObject(i);
                if(!issue.equals(row.optString("issue"))||!hash.equals(row.optString("drawHash")))continue;
                if(row.getLong("generation")!=owner.getLong("generation")
                        ||!row.getString("process").equals(owner.getString("process"))
                        ||!row.getString("boot").equals(owner.getString("boot"))
                        ||!row.getString("sourceCommit").equals(owner.getString("sourceCommit")))continue;
                long read=row.optLong("readbackMono",0);
                if(read>0 && row.optLong("finishedMono",0)>=read)return row;
            }
        }
        return null;
    }

    private static org.json.JSONObject findTimelineR344(org.json.JSONArray records,String issue,String field,String value)
            throws org.json.JSONException {
        if(records!=null)for(int i=0;i<records.length();i++){
            org.json.JSONObject row=records.getJSONObject(i);
            if(issue.equals(row.optString("issue")) && value.equals(row.optString(field)))return row;
        }
        return null;
    }

    private static javax.net.ssl.SSLSocketFactory testTlsFactoryR344(String encoded) throws Exception {
        byte[] der=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
        java.security.cert.Certificate cert=java.security.cert.CertificateFactory.getInstance("X.509")
                .generateCertificate(new java.io.ByteArrayInputStream(der));
        java.security.KeyStore roots=java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType());
        roots.load(null,null);roots.setCertificateEntry("local-test-origin",cert);
        javax.net.ssl.TrustManagerFactory trust=javax.net.ssl.TrustManagerFactory.getInstance(
                javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
        trust.init(roots);
        javax.net.ssl.SSLContext tls=javax.net.ssl.SSLContext.getInstance("TLS");
        tls.init(null,trust.getTrustManagers(),null);
        return tls.getSocketFactory();
    }

    @Test public void invalidSettlementMustReopenTheSelectedOriginal() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                Models.Draw draw=draw(531,System.currentTimeMillis()-1000L);
                String hash=DrawHashR36.sha256V2(draw);
                checks.require(store.saveDraw(draw)>0,"Original valid draw entered through the canonical writer");
                SQLiteDatabase db=store.readable();
                store.coordinatorR36().runAtomicWriteOrThrowF01("R344_INVALID_SOURCE_FIXTURE",tx->{
                    tx.execSQL("UPDATE "+TASKS+" SET task_class='LIVE_RETRY',lease_generation=7,attempts=5 WHERE target_issue=?",
                            new Object[]{draw.issue});
                    return null;
                });
                checks.require(!SettlementTaskStoreR36.markInvalidDrawTerminal(store,draw.issue,"controlled invalid",hash,6),
                        "The earlier selection cannot claim a new generation");
                String readState="SELECT status||'|'||attempts||'|'||lease_generation FROM "+TASKS+" WHERE target_issue=?";
                checks.equal("PENDING|5|7",scalar(db,readState,draw.issue),"Stale generation did not consume attempts");
                checks.require(!SettlementTaskStoreR36.markInvalidDrawTerminal(store,draw.issue,"controlled invalid",hash,7),
                        "A newly valid source was reopening evidence against the stale invalid selection");
                checks.equal("RETRY_WAIT|5|8",scalar(db,readState,draw.issue),"The valid source kept its original duty and attempt count");
                store.coordinatorR36().runAtomicWriteOrThrowF01("R344_INVALID_SOURCE_FIXTURE",tx->{
                    tx.execSQL("UPDATE draws SET n1=n2 WHERE issue=?",new Object[]{draw.issue});
                    tx.execSQL("UPDATE "+TASKS+" SET next_attempt_at=0 WHERE target_issue=?",new Object[]{draw.issue});
                    return null;
                });
                checks.require(!store.getDrawByIssue(draw.issue).isValid(),"Actual readback confirmed the corrupt referenced payload");
                SettlementCoordinatorR815.drainCurrent(store,12);
                String terminal=scalar(db,"SELECT status FROM "+TASKS+" WHERE target_issue=?",draw.issue);
                checks.equal(SettlementTaskStoreR36.INVALID_DRAW_TERMINAL,terminal,"Verified invalid payload used the original terminal path");
                checks.equal("0",scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL+" WHERE target_issue=?",draw.issue),
                        "The invalid payload produced no label");
                checks.database("ENGINEERING_SYNTHETIC",draw.issue,draw.openTime,RuntimeObservationScopeR341.databaseIdentity(db));
                checks.record("invalidTerminal",terminal);checks.record("originalHash",hash);
                checks.record("staleGenerationAttempts",5);checks.record("correctedGenerationAttempts",5);
            }finally{store.close();}
        });
    }

    @Test public void heartbeatWithoutBusinessRecordsDoesNotShowProgress() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            ServiceHeartbeatStore heartbeat=new ServiceHeartbeatStore(app);
            heartbeat.setUserEnabled(true);
            heartbeat.markActualProcessStart("R344_ENGINEERING_OBSERVER");
            heartbeat.markServiceReady("R344_ENGINEERING_OBSERVER");
            heartbeat.markBusinessStage("CONTROL_REQUESTED_AWAITING_PROGRESS","controlled test");
            DbStore store=new DbStore(app);
            try{
                SQLiteDatabase db=store.readable();
                String identity=RuntimeObservationScopeR341.databaseIdentity(db);
                checks.require(!RuntimeObservationScopeR341.UNRESOLVED.equals(identity),"Original schema supplied durable DB identity");
                heartbeat.writeBusinessTruth(new RuntimeHealthLedgerR36.BusinessTruth(),"IDLE","IDLE",identity);
                org.json.JSONObject empty=new org.json.JSONObject(ReportExportServiceCP4.businessReceiptsR344(app,heartbeat));
                checks.equal("NO_SCOPED_BUSINESS_RECEIPTS",empty.getString("status"),
                        "Ready heartbeat and control activity did not produce a receipt");
                checks.equal(0,empty.getJSONArray("receipts").length(),"No issue appeared in an empty owner window");
                String issue="202612010521";
                store.coordinatorR36().runAtomicWriteOrThrowF01("R344_CONTROLLED_ORIGINAL_EVENT",tx->{
                    RuntimeEventLedgerR926.appendWithinTransaction(tx,RuntimeEventLedgerR926.Event.of(
                            issue,"","engineered","CANONICAL","CANONICAL_COMMITTED",RuntimeEventLedgerR926.RANK_CANONICAL,
                            "scope fixture only","R344Test","engineered single original"));
                    return null;
                });
                org.json.JSONObject read=new org.json.JSONObject(ReportExportServiceCP4.businessReceiptsR344(app,heartbeat));
                org.json.JSONArray events=read.getJSONArray("receipts");
                checks.equal(1,events.length(),"A source-bound durable event supplied one readback row");
                org.json.JSONObject event=events.getJSONObject(0);
                checks.equal(issue,event.getString("issue"),"The event binds the original issue");
                checks.equal("NOT_OBSERVED_BY_DATABASE_READER",read.getString("activityVisibility"),
                        "One record alone did not prove the Activity was absent");
                checks.equal(event.getString("payloadSha256"),scalar(db,"SELECT payload_hash FROM "
                        +RuntimeEventLedgerR926.TABLE_EVENT+" WHERE event_id=?",event.getString("eventId")),"Readback matched SQLite");
                heartbeat.setUserEnabled(false);
                org.json.JSONObject stopped=new org.json.JSONObject(ReportExportServiceCP4.businessReceiptsR344(app,heartbeat));
                checks.equal("STOPPED_BY_USER",stopped.getString("status"),"Stopping the service removed the active window");
                checks.require(!stopped.has("receipts"),"An old callback does not qualify after stopping");
                checks.database("ENGINEERING_SYNTHETIC",issue,System.currentTimeMillis(),identity);
                checks.record("heartbeatOnly",empty.getString("status"));
                checks.record("controlledEventCount",events.length());
                checks.record("eventSha256",event.getString("payloadSha256"));
                checks.record("stopped",stopped.getString("status"));
            }finally{store.close();}
        });
    }

    @Test public void expiredOriginalRequestIsRejectedBeforeAdmission() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            try(R30DecisionChainAndroidTest.Fixture f=new R30DecisionChainAndroidTest.Fixture()){
                long now=System.currentTimeMillis();
                AnalysisSingleFlightR36.Request expired=new AnalysisSingleFlightR36.Request(f.base,f.target,91L,
                        now-2000L,now-1L,"R344 expired request",V51ChecksumEngine.sha256("expired|"+f.target),"");
                String rejection="";
                try{AnalysisSingleFlightR36.shared().submit(expired);}
                catch(IllegalStateException denied){rejection=denied.getMessage();}
                checks.equal("F01_TARGET_DEADLINE_EXPIRED",rejection,"The original admission refused the expired immutable request");
                checks.equal("0",scalar(f.db,"SELECT count(*) FROM "+SHADOWS+" WHERE target_issue=?",f.target),
                        "The missed deadline created no canonical row");
                checks.database("ENGINEERING_SYNTHETIC",f.target,expired.deadlineAt,RuntimeObservationScopeR341.databaseIdentity(f.db));
                checks.record("earliestFailure",rejection);
                checks.record("canonicalCount",0);
            }
        });
    }

    @Test public void changedSourceHashCannotEnterTheRankingOwner() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            try(R30DecisionChainAndroidTest.Fixture f=new R30DecisionChainAndroidTest.Fixture()){
                AnalysisRequestStoreR36 requests=new AnalysisRequestStoreR36(f.store);
                AnalysisSingleFlightR36.Request pending=requests.ensurePending(f.base,f.target,f.deadline,"R344 exact history");
                AnalysisSingleFlightR36.SubmitResult flight=AnalysisSingleFlightR36.shared().submit(pending);
                checks.require(flight.startNow,"Original owner admitted the unchanged request");
                AnalysisSingleFlightR36.Lease lease=flight.lease;
                try{
                    lease.bindCurrentThread();
                    AnalysisSingleFlightR36.Request claimed=requests.claim(pending,lease.ownerId,System.currentTimeMillis());
                    checks.require(claimed!=null,"The actual owner claimed its immutable reservation");
                    V51RuntimeInputR36 input=V51RuntimeInputR36.freeze(f.history,claimed);
                    AnalysisSingleFlightR36.Request bound=requests.bindHistoryHash(claimed,input.historyHash,lease.ownerId);
                    checks.require(bound!=null,"The original frozen source was persisted against its lease");
                    java.util.List<Models.Draw> changedHistory=new java.util.ArrayList<>(f.history);
                    int tail=changedHistory.size()-1;
                    Models.Draw changedDraw=changedHistory.get(tail).copy();
                    int first=changedDraw.numbers[0];
                    changedDraw.numbers[0]=changedDraw.numbers[1];changedDraw.numbers[1]=first;
                    changedHistory.set(tail,changedDraw);
                    V51RuntimeInputR36 altered=V51RuntimeInputR36.freeze(changedHistory,bound);
                    checks.require(!input.historyHash.equals(altered.historyHash),"A real input change changed the frozen hash");
                    String reject="";
                    try{V51AutoFetchBridge.runR36(f.store,altered,bound,lease);}
                    catch(IllegalArgumentException denied){reject=denied.getMessage();}
                    checks.equal("R815_DISPATCH_REQUEST_INVALID",reject,"The production dispatcher rejected the original lease with changed source input");
                    checks.equal("0",scalar(f.db,"SELECT count(*) FROM "+SHADOWS+" WHERE target_issue=?",f.target),
                            "Changing the submitted hash did not create a canonical row");
                    checks.database("ENGINEERING_SYNTHETIC",f.target,claimed.deadlineAt,RuntimeObservationScopeR341.databaseIdentity(f.db));
                    checks.record("earliestFailure",reject);checks.record("originalHash",input.historyHash);
                    checks.record("changedHash",altered.historyHash);checks.record("canonicalCount",0);
                }finally{AnalysisSingleFlightR36.shared().releaseAndTakeNext(lease);}
            }
        });
    }

    @Test public void actualDrawBeforeFreezeLeavesNoCanonicalReceipt() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            try(R30DecisionChainAndroidTest.Fixture f=new R30DecisionChainAndroidTest.Fixture()){
                String identity=BuildIdentity.verifyAndPersist(f.app,f.store);
                checks.require(BuildIdentity.isBetCompatible(identity),"Original owner recognized the candidate identity");
                AnalysisRequestStoreR36 requests=new AnalysisRequestStoreR36(f.store);
                AnalysisSingleFlightR36.Request pending=requests.ensurePending(f.base,f.target,f.deadline,"R344 reveal before freeze");
                AnalysisSingleFlightR36.SubmitResult flight=AnalysisSingleFlightR36.shared().submit(pending);
                checks.require(flight.startNow,"Actual request reached single flight");
                AnalysisSingleFlightR36.Lease lease=flight.lease;
                RuntimeResourceAuditR927.Scope resources=null;
                try{
                    lease.bindCurrentThread();
                    AnalysisSingleFlightR36.Request claimed=requests.claim(pending,lease.ownerId,System.currentTimeMillis());
                    checks.require(claimed!=null,"The original request was claimed before the draw arrived");
                    V51RuntimeInputR36 input=V51RuntimeInputR36.freeze(f.history,claimed);
                    AnalysisSingleFlightR36.Request bound=requests.bindHistoryHash(claimed,input.historyHash,lease.ownerId);
                    R30FaultMatrixTest.actual(f.store);
                    Models.Draw revealed=f.store.getDrawByIssue(f.target);
                    checks.require(revealed!=null && revealed.isValid(),"The exact target first entered the original draw writer");
                    resources=RuntimeResourceAuditR927.begin(f.store,lease);
                    String earliest="";
                    try{V51AutoFetchBridge.runR36(f.store,input,bound,lease);}
                    catch(RuntimeException refused){
                        for(Throwable cause=refused;cause!=null;cause=cause.getCause()){
                            String reason=cause.getMessage();
                            if(reason!=null && (reason.contains("TARGET_ALREADY_DRAWN")||reason.contains("TARGET_OPENED"))){
                                earliest=reason;
                                break;
                            }
                        }
                    }
                    checks.require(!earliest.isEmpty(),"Actual reveal activated the production no-post-draw gate");
                    checks.equal("0",scalar(f.db,"SELECT count(*) FROM "+SHADOWS+" WHERE target_issue=?",f.target),
                            "PIT refusal left no canonical row");
                    checks.equal("0",scalar(f.db,"SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT
                            +" WHERE event_type='CANONICAL' AND target_issue=?",f.target),"A refused freeze emitted no canonical event");
                    checks.database("ENGINEERING_SYNTHETIC",f.target,bound.deadlineAt,RuntimeObservationScopeR341.databaseIdentity(f.db));
                    checks.record("earliestFailure",earliest);
                    checks.record("drawHash",DrawHashR36.sha256V2(revealed));checks.record("canonicalCount",0);
                }finally{
                    try{RuntimeResourceAuditR927.finish(f.store,resources,false,"R344_PRE_REVEALED_TARGET");}
                    finally{AnalysisSingleFlightR36.shared().releaseAndTakeNext(lease);}
                }
            }
        });
    }

    @Test public void certifiedRankingFreezesThroughOriginalOwner() throws Exception {runRanked(true);}
    @Test public void baseRankingFreezesThroughOriginalOwner() throws Exception {runRanked(false);}

    private void runRanked(boolean qualified) throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            try(R30DecisionChainAndroidTest.Fixture f=new R30DecisionChainAndroidTest.Fixture()){
                if(!qualified){
                    f.store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_BASE_INPUT",tx->{
                        tx.execSQL("DELETE FROM su2_mainline_choice WHERE from_sequence=?",
                                new Object[]{f.seq});
                        return null;
                    });
                }
                V51RuntimeOrchestrator.OutcomeR36 result=R30DecisionChainAndroidTest.originalOwnerAttempt(f,"R344_RANKED");
                checks.require(result.runtime.success && result.commit!=null && result.commit.success,
                        "The original single-flight owner durably committed its frozen result");
                String expected=qualified?"PREDRAW_SUBSTEP_STABILITY_CERTIFIED":"PREDRAW_SUBSTEP_STABILITY_BASE";
                java.util.Map<String,Object> elapsed=new java.util.LinkedHashMap<>();
                int stabilitySpans=0;
                for(RuntimeTraceR36.Span span:result.trace.spans()){
                    if(!span.stage.startsWith("PREDRAW_SUBSTEP_"))continue;
                    checks.require(span.success && span.elapsedMs>=0 && !elapsed.containsKey(span.stage),
                            "Each ranked substep completed once within the same trace");
                    elapsed.put(span.stage,span.elapsedMs);
                    if(span.stage.startsWith("PREDRAW_SUBSTEP_STABILITY_"))stabilitySpans++;
                }
                checks.require(stabilitySpans==1 && elapsed.containsKey(expected)
                        && elapsed.containsKey("PREDRAW_SUBSTEP_MODEL_INPUT")
                        && elapsed.containsKey("PREDRAW_SUBSTEP_ORDER_1200")
                        && elapsed.containsKey("PREDRAW_SUBSTEP_CERTIFICATE"),"Exactly the active stability branch was traced");
                V51Models.PositionAction best=result.runtime.selected.action;
                V51Models.PositionAction[] actions=result.runtime.actions;
                checks.require(actions.length==1200 && best.rank==1,"The full action population retained its top rank");
                String space=new K3ActionSpaceEngine().freeze(best,actions,result.commit.commitAt).actionSpaceHash;
                V51RankStabilityEngine.Result recalculated=new V51RankStabilityEngine().evaluate(best,actions);
                V51RankStabilityEngine.Result actual=result.runtime.contract.stability;
                checks.require(Double.compare(actual.retention,recalculated.retention)==0
                        && Double.compare(actual.thirdRobustness,recalculated.thirdRobustness)==0
                        && Double.compare(actual.rankMarginRobustness,recalculated.rankMarginRobustness)==0
                        && actual.stable==recalculated.stable,"Stability matched a fresh evaluation of these 1200 actions");
                String row=scalar(f.db,"SELECT record_hash||'|'||action_space_hash FROM "+SHADOWS+" WHERE target_issue=?",f.target);
                checks.equal(result.commit.canonicalHash+"|"+space,row,"Committed canonical and action hashes matched the frozen inputs");
                checks.require(result.commit.commitAt>0 && result.commit.commitAt<=f.deadline,"The actual commit preceded the immutable deadline");
                checks.database("ENGINEERING_SYNTHETIC",f.target,f.deadline,RuntimeObservationScopeR341.databaseIdentity(f.db));
                checks.record("activeStage",expected);checks.record("elapsedMs",elapsed);checks.record("actionCount",actions.length);
                checks.record("rankOne",best.fingerprint);checks.record("actionSpaceHash",space);
                checks.record("canonicalHash",result.commit.canonicalHash);checks.record("commitAt",result.commit.commitAt);
            }
        });
    }

    @Test public void readsActualRateLimitAndFallbackThroughSameRound() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            android.os.Bundle args=androidx.test.platform.app.InstrumentationRegistry.getArguments();
            String url=args.getString("r344FixtureUrl");
            checks.require(url!=null && url.matches("https://127[.]0[.]0[.]1:[0-9]+/r344/[a-f0-9]{32}"),
                    "Only the disposable loopback origin is eligible for this fixture");
            javax.net.ssl.SSLSocketFactory fixtureTls=testTlsFactoryR344(args.getString("r344FixtureCertificate"));
            javax.net.ssl.SSLSocketFactory previous=javax.net.ssl.HttpsURLConnection.getDefaultSSLSocketFactory();
            java.util.Map<String,Object> round=new java.util.LinkedHashMap<>();
            DbStore store=new DbStore(app);
            try(FetchLedgerR925.RoundHttpR344 owner=new FetchLedgerR925.RoundHttpR344(round)){
                javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(fixtureTls);
                ApiClient client=new ApiClient(store);
                ApiClient.RawHttpResult first=client.requestGet(url), second=client.requestGet(url);
                checks.require(!first.ok && first.httpCode==429 && second.ok && second.httpCode==200,
                        "Actual provider responses were a rate limit followed by success");
            }finally{
                javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(previous);
                store.close();
            }
            DbStore reopened=new DbStore(app);
            try{
                SQLiteDatabase db=reopened.readable();
                java.util.List<?> attempts=(java.util.List<?>)round.get("httpAttempts");
                checks.equal(2,attempts.size(),"The original round retained both requests");
                java.util.List<Integer> codes=new java.util.ArrayList<>();
                for(Object item:attempts){
                    java.util.Map<?,?> row=(java.util.Map<?,?>)item;
                    int code=((Number)row.get("httpCode")).intValue();codes.add(code);
                    String hash=RawHttpIdentityR34.payloadSha256("controlled-http-"+code);
                    checks.equal(hash,row.get("payloadSha256"),"The received body matched its response");
                    long complete=((Number)row.get("bodyCompleteMono")).longValue();
                    checks.require(complete>0,"The HTTP reader observed completion on its monotonic clock");
                    checks.equal(code+"|"+hash+"|"+complete,scalar(db,"SELECT http_code||'|'||payload_hash||'|'||received_mono_ms"
                            +" FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?",(String)row.get("requestId")),
                            "SQLite retained the original status, body and completion clock");
                }
                checks.equal(java.util.Arrays.asList(429,200),codes,"Both source statuses remained in order");
                checks.equal(1,round.get("http429Count"),"Rate-limit denominator used the actual response");
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(db),
                        "Transport receipts precede issue admission");
                checks.record("httpCodes",codes);checks.record("attempts",attempts.size());checks.record("clockMatches",codes.size());
                checks.record("omitted",round.get("httpAttemptsOmitted"));checks.record("limits",round.get("http429Count"));
            }finally{reopened.close();}
        });
    }

    @Test public void reopensScopedFailureOriginalAndKeepsOtherProcessHistorical() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            android.content.SharedPreferences prefs=app.getSharedPreferences("v20_crash_snapshot",android.content.Context.MODE_PRIVATE);
            String key="r342_timestamped_events";
            checks.require(!prefs.contains(key),"Fresh isolated recorder has no observed event index");
            org.json.JSONObject absent=new org.json.JSONObject(ReportExportServiceCP4.processStabilityR344(app));
            checks.equal("UNKNOWN_INDEX_OR_PROCESS_SCOPE",absent.getString("status"),"Absent index remained unknown");
            CrashRecorder.recordCaught(app,new IllegalStateException("R344 controlled report-stage recovery"),"R344_REPORT_RECOVERY");
            String original=prefs.getString(key,null);
            checks.require(original!=null,"Original failure reached the recorder");
            org.json.JSONArray rows=new org.json.JSONArray(original);
            org.json.JSONObject current=rows.getJSONObject(rows.length()-1);
            org.json.JSONObject foreign=new org.json.JSONObject(current.toString()).put("processEpoch","previous-controlled-process");
            rows.put(foreign);
            checks.require(prefs.edit().putString(key,rows.toString()).commit(),"Retained foreign event was durably seeded");
            String snapshot=V51ChecksumEngine.sha256("R344 report scope|"+java.util.UUID.randomUUID());
            java.io.File root=new java.io.File(app.getCacheDir(),snapshot);
            org.json.JSONObject entry=new org.json.JSONObject();
            ReportJobJournalCP12.collectObservation(root,snapshot,entry,"processStabilityR344",
                    ()->ReportExportServiceCP4.processStabilityR344(app));
            String raw=entry.getString("processStabilityR344");
            if(raw.startsWith("FULL_OBSERVATION_MEMBER:")){
                java.io.File file=new java.io.File(root,"observations/"+snapshot+"/processStabilityR344.txt");
                byte[] bytes=java.nio.file.Files.readAllBytes(file.toPath());
                raw=new String(bytes,java.nio.charset.StandardCharsets.UTF_8);
                checks.equal(V51ChecksumEngine.sha256(raw),entry.getJSONArray("fullObservations").getJSONObject(0).getString("sha256"),
                        "Reopened immutable report member matched its published pointer");
            }
            org.json.JSONObject window=new org.json.JSONObject(raw);
            checks.equal("BOUNDED_RECORDED_APP_EVENTS",window.getString("status"),"Scoped failures were read");
            checks.equal(1,window.getInt("matchingAppEvents"),"Controlled event matched the exact producer");
            checks.equal(1,window.getInt("foreignScopeEntries"),"Same release, boot and PID with a different epoch was excluded");
            checks.equal(current.getString("stackPrefixSha256"),window.getJSONArray("originalLocators")
                    .getJSONObject(0).getString("stackPrefixSha256"),"Stack fingerprint points to the original");
            checks.require(window.isNull("fatalCrashCount") && window.isNull("systemExitsAttributedToThisProcessEpoch"),
                    "A caught exception or unbound exit did not increase a fatal count");
            org.json.JSONObject history=window.getJSONObject("systemExitHistory");
            checks.equal("ActivityManager.getHistoricalProcessExitReasons",history.getString("source"),
                    "The report retained the OS source independently of application failure originals");
            if("BOUNDED_SYSTEM_EXIT_HISTORY".equals(history.getString("status"))){
                org.json.JSONArray originals=history.getJSONArray("originals");
                checks.require(originals.length()<=8,"Only the bounded OS history was requested");
                for(int i=0;i<originals.length();i++){
                    org.json.JSONObject exit=originals.getJSONObject(i);
                    checks.equal("UNVERIFIED_PER_EXIT",exit.getString("buildBootAndProcessEpoch"),
                            "An OS exit without exact scope remained in historical evidence");
                    checks.require(exit.getString("originalLocator").matches("[0-9a-f]{64}"),
                            "A stable locator identifies the original OS history tuple");
                }
            }
            checks.require(window.getInt("samplePssKiB")>0 && window.getLong("sampleJavaHeapUsedBytes")>0,
                    "The reporting process supplied real point-in-time memory observations");
            checks.noDatabase("ENGINEERING_PROCESS_OBSERVATION","Crash index and report member are persisted outside SQLite");
            checks.record("matchingAppEvents",window.getInt("matchingAppEvents"));
            checks.record("foreignScopeEntries",window.getInt("foreignScopeEntries"));
            checks.record("indexSha256",window.getString("indexSha256"));
            checks.record("observationSha256",V51ChecksumEngine.sha256(raw));
            checks.record("pssKiB",window.getInt("samplePssKiB"));
            checks.record("systemExitStatus",history.getString("status"));
        });
    }

    @Test public void fetchWriterReopensOriginalBodyAndRejectsReplacement() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            String target="202612010411", prefix="R344 controlled response ";
            String body=prefix+"v1", hash=RawHttpIdentityR34.payloadSha256(body);
            ApiClient.RawHttpResult raw=new ApiClient.RawHttpResult();
            raw.ok=true;raw.httpCode=200;raw.body=body;
            long received=System.currentTimeMillis();
            raw.bodyCompleteWallMs=received;raw.bodyCompleteMonoMs=SystemClock.elapsedRealtime();
            String id;
            DbStore store=new DbStore(app);
            try{
                id=FetchLedgerR925.begin(store,"GET","https://fixture.invalid/r344");
                FetchLedgerR925.complete(store,id,12,raw);
                FetchLedgerR925.payload(store,id,"engineering",target,true,"accepted");
                SQLiteDatabase db=store.readable();
                String sql="SELECT payload_hash||'|'||status FROM "+SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?";
                checks.equal(hash+"|HTTP_PAYLOAD_ACCEPTED",scalar(db,sql,id),"Application persisted the classified exact body");
                FetchLedgerR925.payload(store,id,"engineering",target,true,"duplicate");
                String eventQuery="SELECT count(*) FROM "+RuntimeEventLedgerR926.TABLE_EVENT+" WHERE dedup_key=?";
                String dedup="FETCH|"+target+"|"+id+"|HTTP_PAYLOAD_ACCEPTED";
                checks.equal("1",scalar(db,eventQuery,dedup),"Duplicate payload preserved one original event");
                raw.body=prefix+"different";
                FetchLedgerR925.complete(store,id,19,raw);
                checks.require(!FetchLedgerR925.lastWriteError.isEmpty(),"A different body could not replace an admitted receipt");
                raw.body=body;
                FetchLedgerR925.complete(store,id,20,raw);
                checks.equal("",FetchLedgerR925.lastWriteError,"The original could be delivered again after the conflict");
            }finally{store.close();}
            DbStore reopened=new DbStore(app);
            try{
                SQLiteDatabase db=reopened.readable();
                String original=scalar(db,"SELECT payload_hash||'|'||status||'|'||first_available_at FROM "
                        +SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?",id);
                checks.equal(hash+"|HTTP_PAYLOAD_ACCEPTED|"+received,original,"Cold read retained the first accepted clock and payload");
                String event=scalar(db,"SELECT payload_text FROM "+RuntimeEventLedgerR926.TABLE_EVENT+" WHERE dedup_key=?",
                        "FETCH|"+target+"|"+id+"|HTTP_PAYLOAD_ACCEPTED");
                checks.require(event.contains("|payload_hash="+hash+"|first_available_at="+received+"|received_at="+received+"|"),
                        "The event and receipt bind the same clock and payload after reopening");
                checks.database("ENGINEERING_SYNTHETIC",target,received,RuntimeObservationScopeR341.databaseIdentity(db));
                checks.record("bodySha256",hash);checks.record("receivedAt",received);checks.record("receipt",original);
                checks.record("eventSha256",V51ChecksumEngine.sha256(event));
            }finally{reopened.close();}
        });
    }

    private static void freezeFixture(SQLiteDatabase db, Models.Draw draw, String previous, long at) {
        String hash = V51ChecksumEngine.sha256("engineering frozen input|" + draw.issue + "|" + at);
        db.execSQL("INSERT INTO "+SHADOWS+"(target_issue,game_code,base_issue,position,n1,n2,n3,selected_hit_p,"
                        +"lane,decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,record_hash,"
                        +"created_at,commit_at,history_hash,history_max_issue,snapshot_hash,action_space_hash)"
                        +" VALUES(?,?,?,1,1,2,3,0.3,'SHADOW','NO_BET','ENGINEERING',?,?,?,?,?,?,?,?,?,?)",
                new Object[]{draw.issue,ReleaseManifestR926.GAME_CODE,previous,hash,hash,hash,hash,at,at,hash,previous,hash,hash});
    }

    private static void taskFixture(SQLiteDatabase db, Models.Draw draw, String lane) {
        db.execSQL("INSERT INTO "+TASKS+"(target_issue,draw_issue,status,created_at,updated_at,draw_hash,"
                        +"task_class,source,attempts,lease_generation) VALUES(?,?,'PENDING',1,1,?,?,'ENGINEERING',5,7)",
                new Object[]{draw.issue,draw.issue,DrawHashR36.sha256V2(draw),lane});
    }

    private static int runLane(DbStore store, String lane) {
        if (lane.equals("CURRENT")) return SettlementCoordinatorR815.drainCurrent(store,12);
        if (lane.equals("BACKLOG")) return SettlementCoordinatorR815.drainBacklog(store,12);
        return SettlementCoordinatorR815.drainReadyPredraw(store,12,2500);
    }

    @Test public void currentPreservesOriginalAndSettlesOnce() throws Exception { runDrain("CURRENT",101); }
    @Test public void backlogPreservesOriginalAndSettlesOnce() throws Exception { runDrain("BACKLOG",201); }
    @Test public void readyPreservesOriginalAndSettlesOnce() throws Exception { runDrain("READY",301); }

    private void runDrain(String lane, int first) throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                long frozen = System.currentTimeMillis(), opened = frozen + 100;
                Models.Draw missing=draw(first,opened), ready=draw(first+1,opened), held=draw(first+2,opened);
                String taskClass=lane.equals("BACKLOG")?"BACKLOG":"LIVE_RETRY";
                store.coordinatorR36().runAtomicWriteOrThrowF01("R344_DRAIN_FIXTURE_PREOPEN",db -> {
                    for (int i=0;i<3;i++) {
                        Models.Draw current=i==0?missing:i==1?ready:held;
                        freezeFixture(db,current,draw(first+i-1,opened).issue,frozen);
                        taskFixture(db,current,taskClass);
                    }
                    db.execSQL("UPDATE "+TASKS+" SET status='RUNNING',lease_owner='fixture-held',lease_until=?,"
                            +"process_boot_id='independent-active' WHERE target_issue=?",
                            new Object[]{opened+600000,held.issue});
                    return null;
                });
                while (System.currentTimeMillis()<=opened) SystemClock.sleep(10);
                checks.require(store.saveDraw(ready)>0,"The second issue entered through normal draw ingestion");
                java.util.concurrent.atomic.AtomicBoolean withdrawn=new java.util.concurrent.atomic.AtomicBoolean();
                if(lane.equals("READY")){
                    checks.require(store.saveDraw(missing)>0,"Ready SELECT could see the verified source before withdrawal");
                    store.coordinatorR36().runAtomicWriteOrThrowF01("R344_SOURCE_WITHDRAW_ORDER",tx->{
                        tx.execSQL("UPDATE "+TASKS+" SET priority=900 WHERE target_issue=?",new Object[]{missing.issue});
                        return null;
                    });
                    SettlementCoordinatorR815.afterDrainSelectionR344.set(selected->{
                        if(!selected.equals(missing.issue) || !withdrawn.compareAndSet(false,true))return;
                        store.coordinatorR36().runAtomicWriteOrThrowF01("R344_SOURCE_WITHDRAW_AFTER_SELECTION",tx->{
                            tx.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{missing.issue});
                            return null;
                        });
                    });
                }
                SQLiteDatabase db=store.readable();
                String original=scalar(db,"SELECT record_hash FROM "+SHADOWS+" WHERE target_issue=?",missing.issue);
                for (int pass=0;pass<14;pass++) {
                    store.coordinatorR36().runAtomicWriteOrThrowF01("R344_DRAIN_FIXTURE_TICK",tx -> {
                        tx.execSQL("UPDATE "+TASKS+" SET next_attempt_at=0 WHERE target_issue=? AND status='PENDING'",
                                new Object[]{missing.issue});
                        return null;
                    });
                    runLane(store,lane);
                }
                if(lane.equals("READY"))
                    checks.require(withdrawn.get() && store.getDrawByIssue(missing.issue)==null,
                            "The actual SELECT chose the draw before it disappeared from the production reader");
                checks.equal("COMPLETED",scalar(db,"SELECT status FROM "+TASKS+" WHERE target_issue=?",ready.issue),
                        "The already-ready issue settled while the first source was absent");
                checks.equal("PENDING|5|7",scalar(db,"SELECT status||'|'||attempts||'|'||lease_generation FROM "+TASKS
                        +" WHERE target_issue=?",missing.issue),"Source absence preserved the original retry allowance");
                checks.equal("RUNNING|fixture-held|7",scalar(db,"SELECT status||'|'||lease_owner||'|'||lease_generation FROM "
                        +TASKS+" WHERE target_issue=?",held.issue),"The active independent owner retained its lease");
                checks.require(store.saveDraw(missing)>0,"The exact original became durable through normal draw ingestion");
                SystemClock.sleep(1050L);
                runLane(store,lane);
                String receipt=scalar(db,"SELECT settlement_hash FROM "+TASKS+" WHERE status='COMPLETED' AND target_issue=?",missing.issue);
                checks.require(receipt.matches("[0-9a-f]{64}"),"The recovered issue has an exact terminal hash");
                runLane(store,lane);
                checks.equal(receipt,scalar(db,"SELECT settlement_hash FROM "+TASKS+" WHERE target_issue=?",missing.issue),
                        "Redelivery reused the terminal original");
                checks.equal(original,scalar(db,"SELECT record_hash FROM "+SHADOWS+" WHERE target_issue=?",missing.issue),
                        "Recovery retained the original predraw");
                checks.equal("1",scalar(db,"SELECT count(*) FROM "+DbHelper.TABLE_R35_OOS_LABEL+" WHERE target_issue=?",missing.issue),
                        "Exactly one label persisted");
                checks.database("ENGINEERING_SYNTHETIC",missing.issue,opened,RuntimeObservationScopeR341.databaseIdentity(db));
                checks.record("lane",lane);
                checks.record("missedInputPasses",14);
                checks.record("withdrewAfterSelection",withdrawn.get());
                checks.record("terminal",receipt);
                checks.record("frozen",original);
            } finally {
                SettlementCoordinatorR815.afterDrainSelectionR344.remove();
                store.close();
            }
        });
    }
}
