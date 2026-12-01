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
            db.beginTransaction();
            try {
                DrawDependencyInputCP12.schemaWithinMigration(db);
                RetentionRevisionSchemaCP12.installGrowthMeter(db,"draws");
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
            assertEquals(added,inserts);
            assertEquals(added-retained,deletes);
            emit("HOT_TAIL_READBACK",new JSONObject().put("added",added).put("retained",retained)
                    .put("retired",added-retained).put("pinnedIssue",first).put("pinnedCopies",preserved)
                    .put("insertEvents",inserts).put("deleteEvents",deletes).put("dbBytes",path.length()).put("afterRollback",retained));
        }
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
            ReportPublicationCP12.pruneTerminal(journal,"");
            ReportJobJournalCP12.Job recovered=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(new File(target,"job.json"),65536));
            assertEquals("READY_TO_SHARE",recovered.stage);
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
