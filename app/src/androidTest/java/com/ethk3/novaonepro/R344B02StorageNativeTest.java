package com.ethk3.novaonepro;

import static org.junit.Assert.*;

import android.content.Context;
import android.database.Cursor;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.io.File;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** The host starts two separate instrumentation processes against one disposable database. */
public final class R344B02StorageNativeTest {
    private static final String FIRST = "R344_B02_FIRST_WRITE";
    private static final String LOSS = "R344_B02_LOSS";
    private static final String MARKER = "r344_b02_process_fixture";

    private static Context sandbox() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        assertTrue(app.getDatabasePath(AppConfig.DB_NAME).getPath().contains("/r30-instrumentation/"));
        return app;
    }

    static void emit(String phase, JSONObject facts) throws Exception {
        facts.put("phase", phase).put("source", BuildConfig.SOURCE_COMMIT_R26)
            .put("session", WriterHoldFaultsR31.snapshot().get("observerProcessSession"));
        Bundle result = new Bundle();
        result.putString("r344Storage", facts.toString());
        InstrumentationRegistry.getInstrumentation().sendStatus(2, result);
    }

    private static long marker(DbStore store) {
        try (Cursor c = store.readable().rawQuery("SELECT state_value FROM app_state WHERE state_key=?",new String[]{MARKER})) {
            assertTrue(c.moveToFirst());
            return c.getLong(0);
        }
    }

    private static void commitSlow(DbStore store, String name) {
        DatabaseCoordinator.WriteContext work = DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION, name);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(work, db -> {
            db.execSQL("UPDATE app_state SET state_value=CAST(state_value AS INTEGER)+1 WHERE state_key=?",new Object[]{MARKER});
            SystemClock.sleep(230);
            return null;
        });
    }

    private static long integer(android.database.sqlite.SQLiteDatabase db,String query,String... args){
        try(Cursor c=db.rawQuery(query,args)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }

    @Test public void recoverOfflineCompactionWithProtectedOriginal() throws Exception {
        Context app=sandbox();
        File cache=app.getCacheDir();
        java.util.Set<String> previous=new java.util.HashSet<>(java.util.Arrays.asList(cache.list()));
        R341StorageTestCases.offlineSwapRecoveryR341(app);
        JSONArray recovered=new JSONArray();
        for(File run:cache.listFiles()){
            if(previous.contains(run.getName())||!run.getName().startsWith("r341-b10-"))continue;
            File directory=new File(new File(run,ReleaseManifestR926.APPLICATION_ID),"databases");
            File active=new File(directory,AppConfig.DB_NAME);
            boolean installed=new File(directory,AppConfig.DB_NAME+".r82-backup-receipt").isFile();
            assertEquals(installed,new File(directory,AppConfig.DB_NAME+".r82-original-backup").isFile());
            try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(active.getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
                recovered.put(new JSONObject().put("installed",installed).put("bytes",active.length())
                        .put("sha256",StorageMaintenanceFileR82.sha256(active))
                        .put("rows",integer(db,"SELECT count(*) FROM draws"))
                        .put("protected",integer(db,"SELECT count(*) FROM protected_original WHERE identity='original' AND hex(payload)='00017F80FEFF'")));
            }
        }
        assertEquals(2,recovered.length());
        emit("OFFLINE_RECOVERY_FILES",new JSONObject().put("files",recovered));
    }

    @Test public void preservesPinnedInputWhileAdvancingPastFiveThousand() throws Exception {
        File path = new File(sandbox().getCacheDir(),"retention-"+java.util.UUID.randomUUID()+".sqlite");
        String first="202601010001", next=first;
        int added=0;
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path,null)){
            db.execSQL("CREATE TABLE draws(_id INTEGER PRIMARY KEY,issue TEXT UNIQUE,open_time INTEGER,fetch_time INTEGER,"
                    +"source_line TEXT,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,"
                    +"n8 INTEGER,n9 INTEGER,n10 INTEGER,dirty INTEGER,dirty_reason TEXT,first_seen_at INTEGER,"
                    +"draw_hash_version INTEGER,draw_hash_v2 TEXT,raw_json TEXT)");
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
            db.execSQL("CREATE TABLE v57_research_input_pin_r967(task_id TEXT,source_table TEXT,source_issue TEXT)");
            db.execSQL("CREATE TABLE v57_research_task_r967(task_id TEXT PRIMARY KEY,status TEXT)");
            DbStore installed=new DbStore(sandbox());
            try{
                for(String role:new String[]{DbHelper.TABLE_R36_SETTLEMENT_TASK,DbHelper.TABLE_R35_SHADOW_OBSERVATION,
                        DbHelper.TABLE_TRADES,DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB}){
                    try(Cursor definition=installed.readable().rawQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name=?",new String[]{role})){
                        assertTrue("Installed critical schema lacks "+role,definition.moveToFirst());
                        db.execSQL(definition.getString(0));
                    }
                }
            }finally{installed.close();}
            db.beginTransaction();
            try {
                DrawDependencyInputCP12.schemaWithinMigration(db);
                RetentionRevisionSchemaCP12.installGrowthMeter(db,"draws");
                db.execSQL("INSERT INTO app_state VALUES('r979_retention_due_at','9000000000000',0)");
                db.execSQL("INSERT INTO v57_research_input_pin_r967 VALUES('b02','draws',?)",new Object[]{first});
                db.execSQL("INSERT INTO v57_research_task_r967 VALUES('b02','RUNNING')");
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            for(int group=0;group<21;group++){
                db.beginTransaction();
                try {
                    for(int index=0;index<250 && added<5016;index++){
                        if(added>=5000)assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next));
                        db.execSQL("INSERT INTO draws VALUES(NULL,?,1,2,'b02',1,2,3,4,5,6,7,8,9,10,0,'',3,2,?,'')",
                                new Object[]{next,V51ChecksumEngine.sha256(next)});
                        added++;
                        next=TargetIssueResolver.next(next).targetIssue;
                    }
                    db.setTransactionSuccessful();
                } finally { db.endTransaction(); }
            }
            db.beginTransaction();
            try {
                assertFalse(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,first));
                assertTrue(DataRetentionGovernorR900.reserveTailSlotWithinWriteCP12(db,next));
                assertEquals(4999,integer(db,"SELECT count(*) FROM draws"));
                // Leave this transaction unsuccessful to exercise a real post-eviction rollback.
            } finally { db.endTransaction(); }
        }
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                path.getPath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
            long retained=integer(db,"SELECT count(*) FROM draws");
            long preserved=integer(db,"SELECT count(*) FROM draw_dependency_input_cp12 WHERE issue=? AND length(input_hash)=64",first);
            assertEquals(5000,retained);
            assertEquals(1,preserved);
            assertEquals(0,integer(db,"SELECT count(*) FROM draws WHERE issue=?",first));
            long inserts=integer(db,"SELECT inserted_rows FROM r344_retention_growth WHERE source_table='draws'");
            long deletes=integer(db,"SELECT deleted_rows FROM r344_retention_growth WHERE source_table='draws'");
            assertEquals(0,integer(db,"SELECT CAST(state_value AS INTEGER) FROM app_state WHERE state_key='r979_retention_due_at'"));
            assertEquals(added,inserts);
            assertEquals(added-retained,deletes);
            emit("HOT_TAIL_READBACK",new JSONObject().put("added",added).put("retained",retained)
                    .put("retired",added-retained).put("pinnedIssue",first).put("pinnedCopies",preserved)
                    .put("insertEvents",inserts).put("deleteEvents",deletes).put("dbBytes",path.length()).put("afterRollback",retained));
        }
    }

    /** The inputs belong to a disposable engineering replay. Nothing is written to training or settlement. */
    private static DeferredEvidenceSnapshotR36.Snapshot replayFixture() {
        String base="202601010001",target=TargetIssueResolver.next(base).targetIssue;
        String hash=V51ChecksumEngine.sha256("b02-engineering-input");
        java.util.List<DeferredEvidenceSnapshotR36.NumberRow> numbers=new java.util.ArrayList<>();
        java.util.List<DeferredEvidenceSnapshotR36.ActionRow> actions=new java.util.ArrayList<>();
        StringBuilder payload=new StringBuilder();
        for(int p=1;p<=10;p++){
            for(int n=1;n<=10;n++)numbers.add(new DeferredEvidenceSnapshotR36.NumberRow(p,n,0.1,0.1,n,"fixture","b02",hash));
            for(int a=1;a<=8;a++)for(int b=a+1;b<=9;b++)for(int c=b+1;c<=10;c++){
                int boundary=1;
                while(boundary==a||boundary==b||boundary==c)boundary++;
                int rank=actions.size()+1;
                double score=rank/1201d;
                String record=V51ChecksumEngine.sha256("engineering-combination-"+rank);
                actions.add(new DeferredEvidenceSnapshotR36.ActionRow(p,a,b,c,boundary,0.1,score,-1,rank,hash,"[]",record,record));
                payload.append(K3ActionSpaceEngine.canonicalPayloadRow(p,a,b,c,boundary,0.1,score,rank,hash,record));
            }
        }
        String space=K3ActionSpaceEngine.actionSpaceHashFromPayloadBody(payload.toString(),actions.size());
        String record=V51ChecksumEngine.sha256("R36_SNAPSHOT|"+target+"|"+hash+"|"+hash+"|"+hash+"|"+space);
        return new DeferredEvidenceSnapshotR36.Snapshot(target,base,hash,hash,hash,space,record,"[]",hash,
                0,0,1,true,false,"[]",numbers,actions,java.util.Collections.emptyList(),java.util.Collections.emptyList());
    }

    private static void fillLaterDrawTail(DbStore store,DatabaseCoordinator.WriteContext work) {
        String[] position={"202602010001"};
        for(int batch=0;batch<50;batch++){
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(work,db->{
                for(int i=0;i<100;i++){
                    db.execSQL("INSERT INTO draws(issue,open_time,fetch_time,dirty,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)"
                            +" VALUES(?,1000,1100,0,1,2,3,4,5,6,7,8,9,10)",new Object[]{position[0]});
                    position[0]=TargetIssueResolver.next(position[0]).targetIssue;
                }
                return null;
            });
        }
    }

    /** Drive the existing D2 owner in the disposable DB without registering a model or training request. */
    private static String advanceEngineeringConsumer(DbStore store,DeferredEvidenceSnapshotR36.Snapshot snapshot) {
        String model=V51ChecksumEngine.sha256("B02_ENGINEERING_D2_CURSOR|"+snapshot.targetIssue);
        double[] input=UpstreamModelMathR932.features(new double[10][4],new double[9][10][10]);
        double[] initial=new double[UpstreamModelMathR932.NUMBER_INPUT];
        SlowStateR932.capture(store,model,snapshot.baseIssue,input,initial,TargetIssueResolver.previous(snapshot.baseIssue));
        assertArrayEquals(initial,SlowStateR932.frozenPast(store,model,snapshot.baseIssue,input),0.0);
        assertNull("Lagging consumer must retain its immutable job",DataRetentionGovernorR900.prepareArchivePageCP12(
                store.readable(),DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB));
        double[] consumed=SlowStateR932.capture(store,model,snapshot.targetIssue,input,initial,snapshot.baseIssue);
        assertArrayEquals(consumed,SlowStateR932.frozenPast(store,model,snapshot.targetIssue,input),0.0);
        try(Cursor cursor=store.readable().rawQuery("SELECT last_issue FROM research_slow_state_r932 WHERE model_hash=?",new String[]{model})){
            assertTrue(cursor.moveToFirst());
            assertEquals(snapshot.targetIssue,cursor.getString(0));
            return cursor.getString(0);
        }
    }

    private static RetentionArchiveProtocolCP12.Receipt publishTestPage(Context app,DbStore store,String table) throws Exception {
        RetentionArchiveProtocolCP12.Page page=DataRetentionGovernorR900.prepareArchivePageCP12(store.readable(),table,app.getFilesDir());
        if(page==null){
            RetentionTableRegistryCP12.Rule rule=RetentionTableRegistryCP12.require(table);
            String cutoff="";long openTime=0;
            try(Cursor rows=store.readable().rawQuery("SELECT issue,open_time FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1 OFFSET 4999",null)){
                if(rows.moveToFirst()){cutoff=rows.getString(0);openTime=rows.getLong(1);}
            }
            long eligible=integer(store.readable(),"SELECT count(*) FROM "+table+" WHERE "+rule.eligibleSql,rule.args(cutoff,openTime));
            fail("No eligible "+table+" page: cutoff="+cutoff+", eligibleRows="+eligible
                    +", activeCritical="+RealtimePressureGateR811.hasActiveCriticalWork()
                    +", ownerCooling="+DataRetentionGovernorR900.StalePageR31.waitingForStableRows(table));
        }
        assertTrue(store.getState("retention_cp12_inflight_request","").isEmpty());
        java.lang.reflect.Method persist=DataRetentionGovernorR900.class.getDeclaredMethod("persistRequestCP12",
                File.class,RetentionArchiveProtocolCP12.Page.class);
        persist.setAccessible(true);
        File request=(File)persist.invoke(null,app.getFilesDir(),page);
        store.setState("retention_cp12_inflight_request",page.requestId);
        String delivered=ReportExportServiceCP4.requestRetentionPage(app,request);
        assertEquals(page.requestId,delivered);
        File reply=new File(app.getFilesDir(),"retention-replies-cp12/"+page.requestId+".receipt");
        long until=SystemClock.elapsedRealtime()+180000;
        File ack=new File(app.getFilesDir(),"r981_reports/requests/"+page.requestId+".ack.json");
        String stage="UNACKNOWLEDGED";
        while(!reply.isFile()&&SystemClock.elapsedRealtime()<until){
            if(ack.isFile()){
                JSONObject result=new JSONObject(ReportJobJournalCP12.readAtomic(ack,8192));
                assertEquals(page.requestId,result.getString("requestId"));
                stage=result.getString("stage");
                if("FAILED".equals(stage)||"CANCELLED".equals(stage))fail(table+" "+stage+" "+result.optString("reason"));
            }
            SystemClock.sleep(250);
        }
        assertTrue(table+" delivery timed out at "+stage,reply.isFile());
        RetentionArchiveProtocolCP12.Receipt receipt=RetentionArchiveIoCP12.readReceipt(reply);
        String status="";
        until=SystemClock.elapsedRealtime()+180000;
        while(!store.getState("retention_cp12_inflight_request","").isEmpty()&&SystemClock.elapsedRealtime()<until){
            status=DataRetentionGovernorR900.trim(store,100);
            SystemClock.sleep(30);
        }
        assertTrue(status,store.getState("retention_cp12_inflight_request","").isEmpty());
        assertTrue(RetentionArchiveProtocolCP12.casFile(app.getFilesDir(),receipt.archiveHash).isFile());
        if(!store.getState("retention_cp12_cleanup_request","").isEmpty())DataRetentionGovernorR900.trim(store,100);
        return receipt;
    }

    /** Exercise corrupt persisted inputs without replacing the live append-only consumer receipt. */
    private static void rejectAlteredDeferredCopies(Context app,long row,DeferredEvidenceSnapshotR36.Snapshot snapshot,byte[] bytes) throws Exception {
        File clone=new File(app.getCacheDir(),"b02-negative-"+java.util.UUID.randomUUID()+".sqlite");
        String jobs=DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB,actions=V51Repository.ACTION_SPACE;
        String evidence=Batch34SchemaR930.TABLE_EVIDENCE_LINK;
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(clone,null)){
            db.execSQL("ATTACH DATABASE ? AS produced",new Object[]{app.getDatabasePath(AppConfig.DB_NAME).getPath()});
            db.beginTransaction();
            try{
                for(String table:new String[]{jobs,actions,evidence}){
                    db.execSQL("CREATE TABLE main."+table+" AS SELECT rowid AS rowid, * FROM produced."+table+" WHERE target_issue=?",
                            new Object[]{snapshot.targetIssue});
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            db.execSQL("DETACH DATABASE produced");
            assertEquals(snapshot.actionSpaceHash,DeferredEvidenceWriterR36.archivedActionSpaceR344(db,row));
            db.execSQL("UPDATE "+actions+" SET rank_score=rank_score+1 WHERE rank_no=1");
            assertNull(DeferredEvidenceWriterR36.archivedActionSpaceR344(db,row));
            db.execSQL("UPDATE "+actions+" SET rank_score=? WHERE rank_no=1",new Object[]{snapshot.actions.get(0).rankScore});
            db.execSQL("UPDATE "+jobs+" SET next_action_ordinal=1199");
            assertFalse(DeferredEvidenceWriterR36.confirmedActionReceiptR344(db,row,snapshot.actionSpaceHash));
            db.execSQL("UPDATE "+jobs+" SET next_action_ordinal=1200");
            byte[] changed=bytes.clone();
            changed[changed.length/2]^=1;
            db.execSQL("UPDATE "+jobs+" SET snapshot_blob=?",new Object[]{changed});
            assertNull(DeferredEvidenceWriterR36.archivedActionSpaceR344(db,row));
            db.execSQL("UPDATE "+jobs+" SET snapshot_blob=?",new Object[]{bytes});
            assertEquals(snapshot.actionSpaceHash,DeferredEvidenceWriterR36.archivedActionSpaceR344(db,row));
            assertEquals(1,db.delete(evidence,"evidence_type='FULL_1200_ACTION_EVIDENCE'",null));
            assertFalse(DeferredEvidenceWriterR36.confirmedActionReceiptR344(db,row,snapshot.actionSpaceHash));
        }finally{android.database.sqlite.SQLiteDatabase.deleteDatabase(clone);}
    }

    @Test public void reopenDeferredActionsAndRejectAlteredProofs() throws Exception {
        assertEquals("true",InstrumentationRegistry.getArguments().getString("r31qRealService"));
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        DbStore store=new DbStore(app);
        try{
            Field173NativeEvidence.prepareResearchSchema(store);
            DatabaseCoordinator coordinator=store.coordinatorForResearchR952();
            DatabaseCoordinator.WriteContext work=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R344_DEFERRED_REPLAY");
            DeferredEvidenceSnapshotR36.Snapshot snapshot=replayFixture();
            byte[] bytes=DeferredEvidenceSnapshotR36.encode(snapshot);
            String hash=DeferredEvidenceSnapshotR36.sha256(bytes);
            String issue=snapshot.targetIssue;
            java.lang.reflect.Method enqueue=V51Repository.class.getDeclaredMethod("insertDeferredJobR36",
                    android.database.sqlite.SQLiteDatabase.class,DeferredEvidenceSnapshotR36.Header.class,byte[].class,String.class,long.class);
            enqueue.setAccessible(true);
            coordinator.runAtomicWriteOrThrowF01(work,db->{
                // The installed app already migrated B03 triggers to retention permits.
                // Replaying the earlier V51 bootstrap would assert the obsolete trigger DDL.
                assertEquals(1,integer(db,"SELECT count(*) FROM sqlite_master WHERE type='table' AND name=?",V51Repository.ACTION_SPACE));
                Batch34SchemaR930.ensure(db);
                try{enqueue.invoke(null,db,snapshot.header(),bytes,hash,System.currentTimeMillis());}
                catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
                return null;
            });
            String jobs=DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB;
            long row=integer(store.readable(),"SELECT rowid FROM "+jobs+" WHERE target_issue=?",issue);
            assertNull(DeferredEvidenceWriterR36.archivedActionSpaceR344(store.readable(),row));
            int slices=0;
            long end=SystemClock.elapsedRealtime()+120000L;
            while(!"COMPLETED".equals(DeferredEvidenceWriterR36.statusForTarget(store,issue))){
                DeferredEvidenceWriterR36.WriteResult result=DeferredEvidenceWriterR36.writeOne(store,issue,"B02_EVIDENCE");
                assertTrue(result.status,result.success);
                assertTrue("live deferred cursor deadline",SystemClock.elapsedRealtime()<end);
                slices++;
            }
            assertEquals(snapshot.actionSpaceHash,DeferredEvidenceWriterR36.archivedActionSpaceR344(store.readable(),row));
            assertTrue(DeferredEvidenceWriterR36.confirmedActionReceiptR344(store.readable(),row,snapshot.actionSpaceHash));
            String table=V51Repository.ACTION_SPACE;
            coordinator.runAtomicWriteOrThrowF01(work,db->{
                try{
                    db.delete(Batch34SchemaR930.TABLE_EVIDENCE_LINK,"target_issue=? AND evidence_type='FULL_1200_ACTION_EVIDENCE'",new String[]{issue});
                    fail("An unpermitted deletion of an append-only consumer receipt was accepted");
                }catch(android.database.sqlite.SQLiteConstraintException rejected){
                    assertTrue(rejected.toString(),rejected.toString().contains("R930_APPEND_ONLY_DELETE"));
                }
                return null;
            });
            rejectAlteredDeferredCopies(app,row,snapshot,bytes);
            String reopened=DeferredEvidenceWriterR36.archivedActionSpaceR344(store.readable(),row);
            assertEquals(snapshot.actionSpaceHash,reopened);
            long actionCount=integer(store.readable(),"SELECT count(*) FROM "+table+" WHERE target_issue=?",issue);
            fillLaterDrawTail(store,work);
            String advancedIssue=advanceEngineeringConsumer(store,snapshot);
            assertNull(DataRetentionGovernorR900.prepareArchivePageCP12(store.readable(),table,app.getFilesDir()));
            RetentionArchiveProtocolCP12.Receipt jobReceipt=publishTestPage(app,store,jobs);
            assertEquals(0,integer(store.readable(),"SELECT count(*) FROM "+jobs+" WHERE rowid=?",Long.toString(row)));
            DeferredEvidenceWriterR36.ColdActionsR344 cold=DeferredEvidenceWriterR36.reopenColdActionsR344(store.readable(),app.getFilesDir(),issue);
            assertNotNull(cold);
            assertEquals(jobReceipt.archiveHash,cold.archiveSha);
            int covered=0;
            try(Cursor live=store.readable().rawQuery("SELECT rowid FROM "+table+" WHERE target_issue=?",new String[]{issue})){
                while(live.moveToNext()){assertTrue(cold.covers(store.readable(),live.getLong(0)));covered++;}
            }
            assertEquals(1200,covered);
            File archive=RetentionArchiveProtocolCP12.casFile(app.getFilesDir(),jobReceipt.archiveHash);
            try(java.io.RandomAccessFile io=new java.io.RandomAccessFile(archive,"rw")){
                int first=io.read();io.seek(0);io.write(first^1);io.getFD().sync();
                try{DeferredEvidenceWriterR36.reopenColdActionsR344(store.readable(),app.getFilesDir(),issue);fail("Corrupt dictionary replay");}
                catch(java.io.IOException rejected){assertFalse(rejected.getMessage().isEmpty());}
                finally{io.seek(0);io.write(first);io.getFD().sync();}
            }
            assertEquals(jobReceipt.archiveHash,ReportArchiveCP4.hash(archive));
            RetentionArchiveProtocolCP12.Receipt actionReceipt=publishTestPage(app,store,table);
            long rowsLeft=integer(store.readable(),"SELECT count(*) FROM "+table+" WHERE target_issue=?",issue);
            long retired=actionCount-rowsLeft;
            assertTrue(retired>0);
            assertEquals(actionReceipt.members.size(),retired);
            assertNotNull(DeferredEvidenceWriterR36.reopenColdActionsR344(store.readable(),app.getFilesDir(),issue));
            emit("DEFERRED_REPLAY",new JSONObject().put("verifiedConsumerCursor",advancedIssue).put("readableCombinations",covered).put("retiredActionRows",retired)
                    .put("afterPruneActionRows",rowsLeft).put("deferredArchiveSha256",jobReceipt.archiveHash)
                    .put("actionArchiveSha256",actionReceipt.archiveHash).put("deferredArchiveBytes",jobReceipt.byteCount)
                    .put("actionArchiveBytes",actionReceipt.byteCount).put("corruptColdRejected",true).put("issue",issue).put("snapshotSha256",hash).put("actionSpaceSha256",reopened)
                    .put("actions",actionCount)
                    .put("numbers",integer(store.readable(),"SELECT count(*) FROM "+V51Repository.NUMBER+" WHERE target_issue=?",issue))
                    .put("slices",slices).put("rejections",new JSONArray(java.util.Arrays.asList("changed-score","partial-cursor","missing-ack","changed-blob"))));
        }finally{store.close();}
    }

    private static String seedStartupFailure(Context app) throws Exception {
        String scope=InstrumentationRegistry.getArguments().getString("r30Sandbox");
        StartupStageJournalR341 journal=StartupStageJournalR341.open(app,"research");
        StartupStageJournalR341.Token token=journal.begin("research",scope,StartupStageJournalR341.Stage.RUNTIME_BASE,null);
        assertTrue(token.beginReceipt.durable);
        assertTrue(journal.recordUncaught(token,new IllegalStateException("R344_ENGINEERING_ATTACHMENT_READBACK")).durable);
        for(Object item:(java.util.List<?>)journal.snapshot().get("frames")){
            Map<?,?> row=(Map<?,?>)item;
            if(scope.equals(row.get("attempt"))&&"END".equals(row.get("record"))){
                String sha=(String)row.get("failureOriginalSha256");
                assertNotNull(sha);
                assertEquals(sha,ReportArchiveCP4.hash(StartupStageJournalR341.verifiedFailureOriginal(app,sha)));
                return sha;
            }
        }
        throw new AssertionError("Startup failure END not persisted");
    }

    @Test public void seedStartupAttachmentForSignedExport() throws Exception {
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        assertEquals("true",InstrumentationRegistry.getArguments().getString("r31qRealService"));
        String hash=seedStartupFailure(app);
        String scope=InstrumentationRegistry.getArguments().getString("r30Sandbox");
        StartupStageJournalR341 journal=StartupStageJournalR341.open(app,"research");
        File root=new File(app.getNoBackupFilesDir(),"r341-startup");
        for(int i=1;i<=512;i++){
            StartupStageJournalR341.Token token=journal.begin("research",scope,StartupStageJournalR341.Stage.RUNTIME_BASE,null);
            assertTrue(token.beginReceipt.durable);
            assertTrue(journal.end(token,StartupStageJournalR341.Outcome.VERIFIED,"export-"+i,0).durable);
            if(i%32!=0)continue;
            for(File segment:StartupStageJournalR341.archivedFrames(root,"research")){
                java.util.List<Map<String,Object>> frames=StartupStageJournalR341.readArchive(segment);
                for(Map<String,Object> row:frames){
                    if(!scope.equals(row.get("attempt"))||!"END".equals(row.get("record")))continue;
                    emit("STARTUP_EXPORT_SOURCE",new JSONObject().put("sha256",hash)
                            .put("bytes",StartupStageJournalR341.verifiedFailureOriginal(app,hash).length())
                            .put("scope",scope).put("token",row.get("token"))
                            .put("segmentSha256",ReportArchiveCP4.hash(segment)).put("segmentBytes",segment.length())
                            .put("segmentFrames",frames.size()));
                    return;
                }
            }
        }
        fail("No closed frame from this signed run was reopened");
    }

    @Test public void keepMissingStartupBodyDistinctFromAttachedEvidence() throws Exception {
        Context app=sandbox();
        String sha=seedStartupFailure(app);
        File original=StartupStageJournalR341.verifiedFailureOriginal(app,sha);
        File held=new File(app.getCacheDir(),"b02-startup-quarantine-"+sha);
        java.io.StringWriter plans=new java.io.StringWriter();
        JSONObject before=ReportAttachmentClosureCP12.captureStartupFailureOriginalsR342(app,plans,()->true);
        assertTrue(plans.toString().contains(sha));
        assertTrue(original.renameTo(held));
        try{
            plans=new java.io.StringWriter();
            JSONObject absent=ReportAttachmentClosureCP12.captureStartupFailureOriginalsR342(app,plans,()->true);
            assertFalse(plans.toString().contains(sha));
            assertEquals(before.getLong("referenced"),absent.getLong("referenced"));
            assertEquals(before.getLong("hashVerified")-1L,absent.getLong("hashVerified"));
            assertEquals(before.getLong("unavailable")+1L,absent.getLong("unavailable"));
            assertEquals(0,absent.getLong("attached"));
            emit("STARTUP_MISSING",new JSONObject().put("sha256",sha).put("present",before).put("absent",absent));
        }finally{assertTrue(held.renameTo(original));}
        assertEquals(sha,ReportArchiveCP4.hash(original));
    }

    @Test public void seedAcceptedPredecessorRows() throws Exception {
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        String scope=InstrumentationRegistry.getArguments().getString("r30Sandbox","");
        assertTrue(scope.matches("R344-b01-upgrade-[0-9a-f]{20}"));
        assertEquals("true",InstrumentationRegistry.getArguments().getString("r31qRealService"));
        android.os.Bundle args=InstrumentationRegistry.getArguments();
        long expected=Long.parseLong(args.getString("acceptedVersion","0"));
        assertTrue(expected>577311220);
        assertEquals(expected,app.getPackageManager().getPackageInfo(app.getPackageName(),0).getLongVersionCode());
        assertEquals(args.getString("acceptedApkSha256"),ReportArchiveCP4.hash(new File(app.getApplicationInfo().sourceDir)));
        File file=app.getDatabasePath(ReleaseManifestR926.DATABASE_NAME);
        assertTrue(file.isFile());
        String digest=V51ChecksumEngine.sha256(scope);
        try (android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(
                file.toString(),null,android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)) {
            db.beginTransaction();
            try {
                db.execSQL("INSERT INTO draws(issue,open_time,draw_hash_v2,dirty) VALUES(?,?,?,1)",
                        new Object[]{"200001010001",946684800000L,digest});
                db.execSQL("INSERT INTO v48_model_artifact(model_id,checksum,payload,promoted) VALUES(?,?,?,0)",
                        new Object[]{scope,digest,scope});
                db.execSQL("INSERT INTO r26_certificate_protocol(certificate_id,protocol,evidence_digest) VALUES(?,?,?)",
                        new Object[]{scope,"INACTIVE_UPGRADE_FIXTURE",digest});
                db.execSQL("INSERT INTO r26_certificate_revocation(certificate_id,reason,revoked_at) VALUES(?,?,1)",
                        new Object[]{scope,"DISPOSABLE_UPGRADE_FIXTURE"});
                db.execSQL("INSERT INTO r27_holdout_exposure(block_id,policy_hash,looked_at) VALUES(1,?,1)",
                        new Object[]{digest});
                db.execSQL("INSERT INTO v57_batch34_alpha_ledger_r930(family,initial_alpha,available_alpha,global_index,updated_at) VALUES(?,0.05,0.04,1,1)",
                        new Object[]{scope});
                db.setTransactionSuccessful();
            } finally {db.endTransaction();}
        }
    }

    private static String upgradeOwner() {
        String name=InstrumentationRegistry.getArguments().getString("b02Owner");
        assertNotNull(name);
        assertTrue(name.matches("upgrade-[a-f0-9]{16}"));
        return name;
    }

    private static String frameDigest(Object row) {
        return V51ChecksumEngine.sha256(com.ethk3.novaonepro.strategyv2.JsonR27.write(row));
    }

    private static void upgradeFacts(Context app, JSONObject facts) throws Exception {
        facts.put("installedVersion",app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionCode);
        Bundle wire=new Bundle();
        wire.putString("r344StartupUpgrade",facts.toString());
        InstrumentationRegistry.getInstrumentation().sendStatus(2,wire);
    }

    @Test public void seedPreviousStartupOriginals() throws Exception {
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String owner=upgradeOwner();
        StartupStageJournalR341 j=StartupStageJournalR341.open(app,owner);
        assertTrue(((java.util.List<?>)j.snapshot().get("frames")).isEmpty());
        for(int i=0;i<8;i++){
            StartupStageJournalR341.Token token=j.begin(owner,"previous",StartupStageJournalR341.Stage.RUNTIME_BASE,null);
            assertTrue(token.beginReceipt.durable);
            assertTrue(j.end(token,StartupStageJournalR341.Outcome.VERIFIED,"complete-"+i,0).durable);
        }
        assertTrue(j.begin(owner,"open-before-upgrade",StartupStageJournalR341.Stage.OWNER_BEGIN,null).beginReceipt.durable);
        Map<String,Object> state=j.snapshot();
        java.util.List<?> open=(java.util.List<?>)state.get("openTokens");
        assertEquals(1,open.size());
        JSONArray hashes=new JSONArray();
        for(Object row:(java.util.List<?>)state.get("frames"))hashes.put(frameDigest(row));
        assertEquals(17,hashes.length());
        upgradeFacts(app,new JSONObject().put("owner",owner).put("originalFrames",hashes).put("open",open.get(0)));
    }

    @Test public void reopenPreviousStartupAfterCover() throws Exception {
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String owner=upgradeOwner();
        StartupStageJournalR341 j=StartupStageJournalR341.open(app,owner);
        Map<String,Object> initial=j.snapshot();
        java.util.List<?> open=(java.util.List<?>)initial.get("openTokens");
        assertEquals(1,open.size());
        JSONArray original=new JSONArray();
        for(Object row:(java.util.List<?>)initial.get("frames"))original.put(frameDigest(row));
        assertEquals(17,original.length());
        assertEquals(1,j.recoverOpenAttempts("upgrade-"+owner,java.util.UUID.randomUUID().toString()));
        for(int i=0;i<440;i++){
            StartupStageJournalR341.Token token=j.begin(owner,"after-cover",StartupStageJournalR341.Stage.RUNTIME_BASE,null);
            assertTrue(token.beginReceipt.durable);
            assertTrue(j.end(token,StartupStageJournalR341.Outcome.VERIFIED,"candidate-"+i,0).durable);
        }
        Map<String,Object> current=StartupStageJournalR341.open(app,owner).snapshot();
        assertTrue(((java.util.List<?>)current.get("openTokens")).isEmpty());
        java.util.List<Object> frames=new java.util.ArrayList<>((java.util.List<?>)current.get("frames"));
        JSONArray sealed=new JSONArray();
        for(File f:StartupStageJournalR341.archivedFrames(new File(app.getNoBackupFilesDir(),"r341-startup"),owner)){
            frames.addAll(StartupStageJournalR341.readArchive(f));
            assertEquals(StartupStageJournalR341.archiveHash(f),ReportArchiveCP4.hash(f));
            sealed.put(new JSONObject().put("sha256",ReportArchiveCP4.hash(f)).put("bytes",f.length()));
        }
        java.util.Set<String> unique=new java.util.HashSet<>();
        int interrupted=0;
        for(Object frame:frames){
            assertTrue(unique.add(frameDigest(frame)));
            Map<?,?> row=(Map<?,?>)frame;
            if(open.get(0).equals(row.get("token")) && "INTERRUPTED".equals(row.get("outcome")))interrupted++;
        }
        for(int i=0;i<original.length();i++)assertTrue(unique.contains(original.getString(i)));
        assertEquals(1,interrupted);
        assertEquals(898,unique.size());
        assertTrue(sealed.length()>0);
        upgradeFacts(app,new JSONObject().put("owner",owner).put("open",open.get(0)).put("originalFrames",original)
                .put("allFrames",unique.size()).put("interrupted",interrupted).put("sealed",sealed));
    }

    private static void copyMember(File from,File to,String relative) throws Exception {
        File target=ReportArchiveVerifierCP12.inside(to,relative);
        if(!target.getParentFile().isDirectory())assertTrue(target.getParentFile().mkdirs());
        java.nio.file.Files.copy(ReportArchiveVerifierCP12.inside(from,relative).toPath(),target.toPath());
    }

    @Test public void recoverOnlyTheCoveredFailureFromFiveDistinctSnapshots() throws Exception {
        Context app=InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        String id=InstrumentationRegistry.getArguments().getString("b02PublishedJob");
        assertNotNull(id);
        File source=ReportPublicationCP12.job(app.getFilesDir(),id);
        File fixture=new File(app.getCacheDir(),"b02-sealed-"+java.util.UUID.randomUUID());
        try(ReportPublicationCP12.Lease leased=ReportPublicationCP12.shared(source);
            ReportJobJournalCP12 journal=ReportJobJournalCP12.tryClaim(fixture)){
            assertNotNull(journal);
            ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(source,"job.json"),65536));
            File target=journal.directory(state);
            for(String member:new String[]{"published.json","delivery/index.json",ReportSemanticVerifierR31.RECEIPT,
                    "attachments.jsonl","source-manifest.json",state.publishedDir+"/manifest.jsonl"})copyMember(source,target,member);
            JSONArray parts=ReportPublicationCP12.delivery(source).getJSONArray("files");
            java.util.Vector<java.io.InputStream> streams=new java.util.Vector<>();
            for(int i=0;i<parts.length();i++){
                String part=parts.getJSONObject(i).getString("path");
                copyMember(source,target,part);
                streams.add(new java.io.FileInputStream(ReportArchiveVerifierCP12.inside(target,part)));
            }
            File image=new File(target,"snapshot.db");
            try(java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(new java.io.SequenceInputStream(streams.elements()))){
                java.util.zip.ZipEntry entry;
                while((entry=zip.getNextEntry())!=null)if(entry.getName().equals("snapshot.db")){
                    java.nio.file.Files.copy(zip,image.toPath()); break;
                }
            }
            assertEquals(state.snapshotSha,ReportArchiveCP4.hash(image));
            assertEquals(state.snapshotBytes,image.length());
            String request="requests/"+state.requestId+".json";
            copyMember(ReportDirectoriesCP12.root(app.getFilesDir()),journal.root(),request);
            JSONObject envelope=new JSONObject(ReportJobJournalCP12.readAtomic(new File(journal.root(),request),65536));
            assertTrue(envelope.getBoolean("includeRawEvidence"));
            state.stage="FAILED";state.failurePhaseR32="ZIP_DELIVERY";state.lastReason="INTERRUPTED_AFTER_PUBLICATION";
            ReportJobJournalCP12.writeAtomic(new File(target,"job.json"),state.json().toString());
            java.util.Set<String> hashes=new java.util.HashSet<>();
            hashes.add(state.snapshotSha);
            java.util.List<File> unproven=new java.util.ArrayList<>();
            for(int index=1;index<=4;index++){
                String wrongId=V51ChecksumEngine.sha256(id+"#"+index);
                ReportJobJournalCP12.Job other=new ReportJobJournalCP12.Job(wrongId,wrongId,state.releaseHash,"FULL_REPORT",10+index);
                File directory=journal.directory(other), original=new File(directory,"snapshot.db");
                java.nio.file.Files.write(original.toPath(),new byte[]{(byte)index});
                other.stage="FAILED";other.snapshotBytes=original.length();other.snapshotSha=ReportArchiveCP4.hash(original);
                ReportJobJournalCP12.writeAtomic(new File(directory,"job.json"),other.json().toString());
                assertTrue(hashes.add(other.snapshotSha));unproven.add(original);
            }
            File originalRequest=new File(journal.root(),request);
            envelope.put("includeRawEvidence",false);ReportJobJournalCP12.writeAtomic(originalRequest,envelope.toString());
            try{journal.recoverSealedPublicationR344(state,()->true);fail("Accepted changed profile");}
            catch(java.io.IOException mismatch){assertEquals("REPORT_CLEANUP_PROFILE_OR_SNAPSHOT_MISMATCH",mismatch.getMessage());}
            assertTrue(image.isFile());
            envelope.put("includeRawEvidence",true);ReportJobJournalCP12.writeAtomic(originalRequest,envelope.toString());
            try{ReportPublicationCP12.verifyPublishedZip(target,()->true);fail("Shared an unrecovered FAILED publication");}
            catch(java.io.IOException refused){assertEquals("REPORT_ZIP_NOT_PUBLISHED",refused.getMessage());}
            ReportPublicationCP12.pruneTerminal(journal,"");
            ReportJobJournalCP12.Job recovered=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(target,"job.json"),65536));
            File deferredReason=new File(target,"custody-retry-r344.json");
            assertEquals(deferredReason.isFile()?ReportJobJournalCP12.readAtomic(deferredReason,4096):"Failed custody recovery","READY_TO_SHARE",recovered.stage);
            assertTrue(new File(target,"training-requests-r344.jsonl").isFile());
            try(ReportPublicationCP12.Lease open=ReportPublicationCP12.shared(target)){
                try{ReportPublicationCP12.cleanRaw(target,state.publishedDir);fail("Removed input while share was held");}
                catch(java.io.IOException busy){assertEquals("REPORT_CLEANUP_ACTIVE_SHARE",busy.getMessage());}
            }
            ReportPublicationCP12.cleanRaw(target,state.publishedDir);
            assertFalse(image.exists());
            assertTrue(ReportPublicationCP12.verifyPublishedZip(target,()->true));
            ReportSemanticVerifierR31.verifyDelivery(target,recovered,()->true);
            for(File original:unproven)assertTrue(hashes.contains(ReportArchiveCP4.hash(original)));
            assertTrue(new File(target,"recovered-failure-r344.json").isFile());
            emit("COVERED_FAILURE_READY",new JSONObject().put("jobId",id).put("distinctSnapshots",hashes.size())
                .put("readySnapshot",state.snapshotSha).put("protectedOriginals",unproven.size())
                .put("profileRejection","REPORT_CLEANUP_PROFILE_OR_SNAPSHOT_MISMATCH")
                .put("leaseRejection","REPORT_CLEANUP_ACTIVE_SHARE").put("deliverySha",ReportArchiveCP4.hash(new File(target,"delivery/index.json"))));
        }finally{if(fixture.isDirectory())ReportBudgetSU2.deleteTree(fixture);}
    }

    @Test public void sealedTaskFaultOpensNewRevisionAndProtectsOpenMinute() throws Exception {
        Context app=sandbox();
        DbStore store=new DbStore(app);
        try{
            DatabaseCoordinator owner=store.coordinatorForResearchR952();
            DatabaseCoordinator.WriteContext prep=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R344_MUTABLE_FIXTURE");
            owner.runAtomicWriteOrThrowF01(prep,db->{
                SchemaR27.ensureR31Observations(db);SchemaR27.ensureR31WriteProtocol(db);
                RuntimeFaultOriginalStoreR335.ensureSchema(db);
                db.execSQL("WITH RECURSIVE n(i) AS (VALUES(1) UNION ALL SELECT i+1 FROM n WHERE i<1030)"
                      +" INSERT INTO r31_runtime_fault SELECT printf('protected-%04d',i),'other','owner',NULL,'existing','BODY','BUG',"
                      +"printf('unknown-%04d',i),1,'[]','','unproven','[]','','unproven','ROLLED_BACK','fixture',1,1,1,1,2,256 FROM n");
                return 1;
            });
            String task="R344_TEST_REPLAY",epoch="R344_TEST_OWNER";
            com.ethk3.novaonepro.strategyv2.RuntimeFaultEvidenceR31 fault=com.ethk3.novaonepro.strategyv2.RuntimeFaultEvidenceR31
                    .capture(new IllegalStateException("R344_STORAGE_ENGINEERING_FAILURE"),"TASK_BODY");
            // Replay an observed producer timestamp through the same private SQLite producer as observeAttemptR31.
            java.lang.reflect.Method record=com.ethk3.novaonepro.strategyv2.ResearchPoolR27.class.getDeclaredMethod(
                    "persistFaultR31",android.database.sqlite.SQLiteDatabase.class,String.class,String.class,
                    com.ethk3.novaonepro.strategyv2.RuntimeCoordinatorR26.Claim.class,String.class,
                    com.ethk3.novaonepro.strategyv2.RuntimeFaultEvidenceR31.class,long.class,long.class);
            record.setAccessible(true);
            long now=System.currentTimeMillis(),past=now-180000,minute=Math.floorDiv(past,60000L);
            owner.runAtomicWriteOrThrowF01(prep,db->{
                try{
                    record.invoke(null,db,task,epoch,null,"BODY",fault,past,1L);
                    record.invoke(null,db,task,epoch,null,"BODY",fault,past,2L);
                    record.invoke(null,db,task,epoch,null,"BODY",fault,now+360000,3L);
                }catch(ReflectiveOperationException failed){throw new IllegalStateException(failed);}
                return 1;
            });
            String id=com.ethk3.novaonepro.strategyv2.StatsR27.sha256(task+"|"+epoch+"|"+fault.fingerprint+"|"+minute);
            String first=FaultOriginalCodecR335.sha256(RuntimeFaultOriginalStoreR335.hot(store.readable(),id));
            RuntimeFaultOriginalStoreR335 archive=new RuntimeFaultOriginalStoreR335();
            long until=SystemClock.elapsedRealtime()+45000;
            while(RuntimeFaultOriginalStoreR335.hot(store.readable(),id)!=null && SystemClock.elapsedRealtime()<until){
                archive.runOne(store,until);SystemClock.sleep(50);
            }
            Map<String,Object> sealed=RuntimeFaultOriginalStoreR335.readHotCold(store.readable(),app.getFilesDir(),id);
            assertEquals(2L,sealed.get("occurrences"));
            assertNull(RuntimeFaultOriginalStoreR335.hot(store.readable(),id));
            String next=RuntimeFaultOriginalStoreR335.taskFaultRevision(store.readable(),task,epoch,fault.fingerprint,minute);
            assertNotEquals(id,next);
            owner.runAtomicWriteOrThrowF01(prep,db->{
                try{record.invoke(null,db,task,epoch,null,"BODY",fault,past,4L);}
                catch(ReflectiveOperationException failed){throw new IllegalStateException(failed);}
                return 1;
            });
            assertEquals(1L,integer(store.readable(),"SELECT occurrences FROM r31_runtime_fault WHERE event_id=?",next));
            assertEquals(1L,integer(store.readable(),"SELECT count(*) FROM r31_runtime_fault WHERE task_id=? AND minute_bucket=?",
                    task,Long.toString(Math.floorDiv(now+360000,60000L))));
            File body=new File(new File(app.getFilesDir(),RuntimeFaultOriginalStoreR335.DIRECTORY),first+".row");
            assertEquals(first,ReportArchiveCP4.hash(body));
            try(java.io.RandomAccessFile corrupt=new java.io.RandomAccessFile(body,"rw")){
                int original=corrupt.read();corrupt.seek(0);corrupt.write(original^1);corrupt.getFD().sync();
                try{RuntimeFaultOriginalStoreR335.readHotCold(store.readable(),app.getFilesDir(),id);fail("Accepted corrupted cold body");}
                catch(java.io.IOException rejected){assertTrue(rejected.getMessage().contains("R335")); }
                finally{corrupt.seek(0);corrupt.write(original);corrupt.getFD().sync();}
            }
            assertEquals(first,ReportArchiveCP4.hash(body));
            emit("MUTABLE_REVISION",new JSONObject().put("sealedEvent",id).put("sealedOriginal",first)
                    .put("sealedOccurrences",sealed.get("occurrences")).put("nextEvent",next)
                    .put("nextOccurrences",1).put("openMinuteRows",1).put("corruptOriginalRejected",true));
        }finally{store.close();}
    }

    @Test public void persistBeforeProcessDeathAndRecordIndependentLoss() throws Exception {
        Context app = sandbox();
        DbStore store = new DbStore(app);
        try {
            store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R344_B02_PREPARE", db -> {
                SchemaR27.ensureR31Observations(db);
                SchemaR27.ensureR31WriteProtocol(db);
                RuntimeFaultOriginalStoreR335.ensureSchema(db);
                db.execSQL("INSERT INTO app_state(state_key,state_value,updated_at) VALUES(?,'0',1)", new Object[]{MARKER});
                return null;
            });
            commitSlow(store, FIRST);
            assertEquals(1, marker(store));
            File root = new File(app.getNoBackupFilesDir(), "r344-writer-fault-spool");
            File original = null;
            for (File file : java.util.Objects.requireNonNull(root.listFiles((dir,n) -> n.endsWith(".evt")))) {
                JSONObject envelope = new JSONObject(ReportJobJournalCP12.readAtomic(file,8192));
                JSONObject event = new JSONObject(envelope.getString("body"));
                if (FIRST.equals(event.getString("operation"))) {
                    assertNull(original);
                    original = file;
                    assertEquals("COMMITTED",event.getString("outcome"));
                }
            }
            assertNotNull(original);
            String hash = ReportArchiveCP4.hash(original);
            long before = ((Number) WriterHoldFaultsR31.snapshot().get("spoolLossCount")).longValue();
            File backup = new File(app.getNoBackupFilesDir(), "r344-test-preserved-spool");
            assertTrue(root.renameTo(backup));
            try {
                assertTrue(root.createNewFile());
                commitSlow(store, LOSS);
            } finally {
                if (root.isFile()) assertTrue(root.delete());
                assertTrue(backup.renameTo(root));
            }
            assertEquals(2, marker(store));
            long after = ((Number) WriterHoldFaultsR31.snapshot().get("spoolLossCount")).longValue();
            assertEquals(before+1, after);
            JSONArray ranges = new JSONArray((String)WriterHoldFaultsR31.snapshot().get("spoolLossRanges"));
            JSONObject receipt = new JSONObject().put("eventFile",original.getName()).put("eventSha256",hash)
                    .put("lossCount",after).put("lossRanges",ranges).put("businessCount",marker(store));
            ReportJobJournalCP12.writeAtomic(new File(app.getNoBackupFilesDir(),"r344-b02-test-receipt.json"),receipt.toString());
            emit("BEFORE_FORCE_STOP",receipt);
        } finally { store.close(); }
    }

    @Test public void recoverAfterProcessDeathAndDrainOriginal() throws Exception {
        Context app = sandbox();
        DbStore store = new DbStore(app);
        try {
            JSONObject prior = new JSONObject(ReportJobJournalCP12.readAtomic(
                    new File(app.getNoBackupFilesDir(),"r344-b02-test-receipt.json"),16384));
            WriterHoldFaultsR31.restoreSpool(app);
            Map<String,Object> recovered = WriterHoldFaultsR31.snapshot();
            assertEquals(prior.getLong("lossCount"),((Number)recovered.get("spoolLossCount")).longValue());
            assertEquals(prior.getJSONArray("lossRanges").toString(),recovered.get("spoolLossRanges"));
            File original = new File(new File(app.getNoBackupFilesDir(),"r344-writer-fault-spool"),prior.getString("eventFile"));
            assertEquals(prior.getString("eventSha256"),ReportArchiveCP4.hash(original));
            JSONObject event = new JSONObject(new JSONObject(ReportJobJournalCP12.readAtomic(original,8192)).getString("body"));
            long deadline = SystemClock.elapsedRealtime()+60000;
            while (original.exists() && SystemClock.elapsedRealtime()<deadline) {
                WriterHoldFaultsR31.drainControlSliceR32(store);
                SystemClock.sleep(100);
            }
            assertFalse(WriterHoldFaultsR31.snapshot().toString(),original.exists());
            Map<String,Object> persisted = RuntimeFaultOriginalStoreR335.readHotCold(store.readable(),app.getFilesDir(),event.getString("id"));
            assertNotNull(persisted);
            assertEquals(FIRST,persisted.get("operation"));
            assertEquals("COMMITTED",persisted.get("commit_outcome"));
            assertEquals(2,marker(store));
            emit("AFTER_FORCE_STOP",new JSONObject().put("eventSha256",prior.getString("eventSha256"))
                    .put("persisted",new JSONObject(persisted)).put("businessCount",marker(store))
                    .put("lossCount",prior.getLong("lossCount")).put("lossRanges",prior.getJSONArray("lossRanges")));
        } finally { store.close(); }
    }
}
