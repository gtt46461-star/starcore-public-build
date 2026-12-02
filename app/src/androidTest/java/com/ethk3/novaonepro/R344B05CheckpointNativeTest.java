package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.Field173NativeEvidence.Checks;
import com.ethk3.novaonepro.r952.AtomCatalogImportCP12;
import com.ethk3.novaonepro.r952.AtomCatalogPinnedCP12;
import com.ethk3.novaonepro.r952.CandidateAstR952;
import com.ethk3.novaonepro.r952.LongScaleSummaryR80;
import com.ethk3.novaonepro.r952.ModernFamilyFactoryCP12;
import com.ethk3.novaonepro.r952.ResearchTrainingHookRegistryR952;
import com.ethk3.novaonepro.strategyv2.CheckpointArtifactsR26;
import com.ethk3.novaonepro.strategyv2.CheckpointGcStoreR31;
import com.ethk3.novaonepro.strategyv2.CheckpointRecoveryR335;
import com.ethk3.novaonepro.strategyv2.ChunkedCheckpointR26;
import com.ethk3.novaonepro.strategyv2.ColdCheckpointR324;
import com.ethk3.novaonepro.strategyv2.RuntimeSchemaR26;
import com.ethk3.novaonepro.strategyv2.SchemaR27;
import com.ethk3.novaonepro.strategyv2.WriterHoldFaultsR31;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Signed engineering cases using the production checkpoint, canonical history and family writers. */
public final class R344B05CheckpointNativeTest {
    private static final String RECOVERY = "r335_checkpoint_recovery";
    private static final String OBSERVATION = "r341_checkpoint_recovery_observation";
    private static final String FAMILY = ModernFamilyFactoryCP12.CREATION;
    private static final String FREQUENCY = " WHERE family='FREQUENCY' AND variant=0";
    private static final String TRAIN_COUNT = "SELECT count(*) FROM " + ResearchTaskQueueR967.TABLE + " WHERE kind='TRAIN_CANDIDATE'";

    @Test public void recoversOnlyTheExactCurrentCheckpointClosure() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store = new DbStore(app);
            try {
                prepareCheckpointWriter(store);
                checks.require(CheckpointRecoveryR335.ready(store.readable()), "Recovery production schema exists");
                File hot = new File(app.getFilesDir(), "r26-checkpoints");
                File intake = new File(app.getFilesDir(), CheckpointRecoveryR335.DIRECTORY);
                checks.require(intake.mkdir(), "Exact-original intake exists");
                byte[] originalState = new byte[5 << 20];
                new Random(344025).nextBytes(originalState);
                CheckpointArtifactsR26 cas = CheckpointArtifactsR26.forStore(store);
                byte[] manifest;
                byte[] reference;
                String root;
                try (CheckpointArtifactsR26.Prepared prepared = cas.prepareState(output -> {
                    int block = 64 << 10;
                    for (int offset = 0; offset < originalState.length; offset += block) {
                        drainWriter(store);
                        output.write(originalState, offset, Math.min(block, originalState.length - offset));
                    }
                    drainWriter(store);
                })) {
                    root = prepared.hash();
                    manifest = cas.readHash(root);
                    reference = prepared.reference();
                }
                List<String> children = new ArrayList<>(ChunkedCheckpointR26.children(manifest));
                checks.require(children.size() > 16, "Native root has multiple recovery pages");
                File child = ColdCheckpointR324.hotFile(hot, children.get(0));
                byte[] childOriginal = cas.readHash(children.get(0));
                File withheld = new File(app.getCacheDir(), root + ".original.bin");
                checks.require(ColdCheckpointR324.hotFile(hot, root).renameTo(withheld), "Missing original remains available in the isolated archive");
                try {
                    CheckpointArtifactsR26.resolveSerializedR31(store.readable(), reference);
                    throw new AssertionError("Missing original entered consumer");
                } catch (CheckpointArtifactsR26.ArtifactReadR31 absent) {
                    checks.equal("DEPENDENCY", absent.failureCategory(), "The original consumer requested this exact root");
                }
                String[] absent = recovery(store, root, "WAIT_SOURCE", "NO_EXACT_BYTES_IN_HOT_COLD_OR_RECOVERY_INTAKE");
                checks.equal("MISSING", one(store, "SELECT status FROM "+OBSERVATION+" WHERE expected_hash=? ORDER BY attempt_id DESC LIMIT 1", root), "Missing old identity was retained");
                File archive = new File(app.getCacheDir(), "checkpoint-original.zip");
                String member = "r26-checkpoint-" + root + ".bin";
                try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(archive))) {
                    zip.putNextEntry(new ZipEntry(member));
                    zip.write(manifest);
                    zip.closeEntry();
                }
                JSONObject proof = new JSONObject().put("format", "R335_EXACT_CHECKPOINT_INTAKE_V1")
                        .put("expectedSha256", root).put("bytes", manifest.length).put("sourceMember", member)
                        .put("sourceArchiveSha256", ReportArchiveCP4.hash(archive));
                File source = new File(intake, root + ".bin");
                byte[] changedRoot = manifest.clone();
                changedRoot[changedRoot.length-1] ^= 1;
                put(source, changedRoot);
                put(new File(intake, root + ".proof.json"), proof.toString().getBytes(StandardCharsets.UTF_8));
                String[] wrong = recovery(store, root, "HASH_OR_SOURCE_INVALID_PRESERVED", "EXACT_OLD_HASH_MISMATCH");
                checks.require(withheld.isFile(), "Both original and substitution remain inspectable");
                put(source, manifest);
                String[] page = recovery(store, root, "VERIFYING_CHILDREN", "PAGE_VERIFIED");
                checks.equal("16", page[1], "Actual recovery cursor advanced one page");
                byte[] changedChild = childOriginal.clone();
                changedChild[0] ^= 1;
                put(child, changedChild);
                String[] changed = recovery(store, root, "HASH_OR_SOURCE_INVALID_PRESERVED", "CURRENT_CLOSURE_INVALID");
                String verifiedSql = "SELECT count(*) FROM "+OBSERVATION+" WHERE expected_hash=? AND status='VERIFIED' AND observed_hash=expected_hash";
                checks.equal("0", one(store, verifiedSql, root), "Historical page proof cannot verify the changed bytes");
                checks.require(!ColdCheckpointR324.exists(hot, root), "Incomplete closure did not install the missing root");
                put(child, childOriginal);
                String[] restored = recovery(store, root, "BYTES_RESTORED_NOT_MODEL_ACCEPTED", "");
                byte[] readback = CheckpointArtifactsR26.resolveSerializedR31(store.readable(), reference);
                checks.require(Arrays.equals(originalState, readback), "The original production consumer read the exact restored state");
                checks.equal(Integer.toString(children.size()), restored[1], "All old children were verified");
                CheckpointRecoveryR335.step(store, SystemClock.elapsedRealtime() + 10_000L);
                checks.equal("1", one(store, verifiedSql, root), "Only one verified old-identity receipt after retry");
                scope(checks, store, "Exact checkpoint identity requires no prediction target");
                checks.record("checkpoint", Map.ofEntries(Map.entry("root",root),Map.entry("children",children.size()),
                        Map.entry("restoredChildCount",Integer.parseInt(restored[1])),Map.entry("firstPage",Integer.parseInt(page[1])),
                        Map.entry("absentReason",absent[2]),Map.entry("wrongRootReason",wrong[2]),Map.entry("currentClosureReason",changed[2]),
                        Map.entry("rootState",restored[0]),Map.entry("originalSha256",CheckpointArtifactsR26.sha(originalState)),
                        Map.entry("restoredSha256",CheckpointArtifactsR26.sha(readback)),Map.entry("verifiedReceipts",1)));
            } finally {store.close();}
        });
    }

    @Test public void lateCanonicalStartsANewEpochAndRefusesStalePreparation() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                Field173NativeEvidence.prepareResearchSchema(store);
                long now=System.currentTimeMillis();
                String head=LongScaleSummaryR80.HEAD;
                checks.equal(2,store.saveDraws(List.of(draw(1,now-360_000),draw(2,now-300_000))),"Original canonical draws committed");
                checks.require(LongScaleSummaryR80.drainOne(store,deadline()),"First actual epoch published");
                String old=one(store,"SELECT epoch_hash FROM "+head),oldSnapshot=snapshot(store,old);
                checks.equal(2L,support(oldSnapshot),"Original window remained insufficient");
                checks.equal(2,store.saveDraws(List.of(draw(4,now-180_000),draw(5,now-120_000))),"Actual history gap installed");
                checks.require(LongScaleSummaryR80.drainOne(store,deadline()),"Gap consumed by the summary owner");
                String gap=one(store,"SELECT last_error FROM "+head);
                checks.equal("INVALID_SOURCE",one(store,"SELECT status FROM "+head),"Undrawn gap did not count as history");
                checks.require(gap.endsWith(":EXPECTED=202611250003"),"Exact missing period recorded");
                checks.require(LongScaleSummaryR80.drainOne(store,deadline()),"An independent contiguous suffix continues");
                String suffix=one(store,"SELECT epoch_hash FROM "+head),suffixSnapshot=snapshot(store,suffix);
                checks.equal("202611250004",new JSONObject(suffixSnapshot).getString("firstIssue"),"Suffix starts on actual data");
                checks.equal(1,store.saveDraws(List.of(draw(6,now-60_000))),"Next canonical draw stored");
                LongScaleSummaryR80.Prepared stale=LongScaleSummaryR80.prepare(store.readable(),deadline());
                long lateAt=System.currentTimeMillis();
                Models.Draw late=draw(3,now-240_000);
                late.fetchTime=lateAt;
                checks.equal(1,store.saveDraws(List.of(late)),"The actual missing period arrived late through store.saveDraws");
                String refusal;
                try {
                    store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("LONG_SUMMARY_R80",db->{LongScaleSummaryR80.commit(db,stale);return 0;});
                    throw new AssertionError("Changed source accepted stale preparation");
                } catch(RuntimeException expected) {
                    refusal=reasons(expected);
                    checks.require(refusal.contains("LONG_PREDECESSOR_CAS"),"Sole writer refused the changed canonical/history token");
                }
                checks.require(LongScaleSummaryR80.drainOne(store,deadline()),"Repaired sequence published a fresh epoch");
                String recovered=one(store,"SELECT epoch_hash FROM "+head),current=snapshot(store,recovered);
                JSONObject payload=new JSONObject(current);
                checks.require(!recovered.equals(old)&&!recovered.equals(suffix),"Old epochs retain their own identities");
                checks.equal("202611250001",payload.getString("firstIssue"),"The new epoch reopens its original contiguous start");
                checks.equal("202611250006",payload.getString("throughIssue"),"No synthetic rows extend the sequence");
                checks.equal(6L,support(current),"All three long windows have only six real engineering observations");
                checks.require(payload.getLong("availableAt")>=lateAt,"Late original is never considered known earlier");
                checks.equal(oldSnapshot,snapshot(store,old),"Original invalidated snapshot is byte-identical");
                checks.equal(suffixSnapshot,snapshot(store,suffix),"Original suffix snapshot is byte-identical");
                checks.equal("1",one(store,"SELECT count(*) FROM "+LongScaleSummaryR80.JOURNAL+" WHERE epoch_hash=? AND reason=?",old,gap),"Exact gap remains in original journal");
                scope(checks,store,"Historical summary has no live action target");
                checks.record("epochs",Map.of("old",old,"suffix",suffix,"late",recovered,"gap",gap,
                        "sourceTokenRefusal",refusal,"lateArrival",lateAt,"storedAvailableAt",payload.getLong("availableAt"),
                        "actualSupport",support(current),"sourcePeriod",List.of(payload.getString("firstIssue"),payload.getString("throughIssue"))));
            } finally {store.close();}
        });
    }

    @Test public void stageFamilyProposalAndTerminateBeforeItRegisters() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                stageFamily(store,checks);
                checks.record("proposed",withPid(family(store)));
                scope(checks,store,"Durable proposal was read before actual process death");
            } finally {store.close();}
        });
        android.os.Process.killProcess(android.os.Process.myPid());
        throw new AssertionError("SIGKILL returned");
    }

    @Test public void resumeOriginalFamilyProposalAndRegisterOneTrainTask() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                drainWriter(store);
                Map<String,Object> before=family(store);
                checks.equal("PROPOSED",before.get("state"),"New PID reopened durably proposed source");
                choose(store,CandidateAstR952.Family.FREQUENCY);
                String task=ModernFamilyFactoryCP12.maintain(store,deadline());
                Map<String,Object> after=family(store);
                checks.equal("REGISTERED",after.get("state"),"Existing Director finalized original proposal");
                for(String field:List.of("candidateId","astHash","astBodyHash","sourceHash","selectionBoundary","actionId"))
                    checks.equal(before.get(field),after.get(field),"Recovery preserves "+field);
                try(Cursor c=store.readable().rawQuery("SELECT q.task_id,q.status,c.parent_id,c.future_n,c.may_create_real,p.input_hash"
                        +" FROM r952_candidate c JOIN research_training_protocol_v2 p ON p.candidate_id=c.candidate_id JOIN "
                        +ResearchTaskQueueR967.TABLE+" q ON q.input_hash=p.input_hash AND q.kind='TRAIN_CANDIDATE' WHERE c.candidate_id=?",
                        new String[]{(String)after.get("candidateId")})){
                    checks.require(c.moveToFirst(),"Original task and exact input were durable");
                    checks.equal(task,c.getString(0),"Director returns the same task hash");
                    checks.equal("PENDING",c.getString(1),"Initial development task is pending");
                    checks.equal("",c.getString(2),"Independent identity has no old parent");
                    checks.equal(0,c.getInt(3),"No Future count");
                    checks.equal(0,c.getInt(4),"No REAL authority");
                    checks.record("train",Map.of("task",c.getString(0),"state",c.getString(1),"parent",c.getString(2),
                            "futureN",c.getInt(3),"realAuthority",c.getInt(4),"inputHash",c.getString(5)));
                    checks.require(!c.moveToNext(),"Unique initial TRAIN per independent candidate");
                }
                checks.equal("1",one(store,TRAIN_COUNT),"Exactly one TRAIN task");
                checks.equal("0",one(store,"SELECT count(*) FROM "+ResearchEvaluationRunR967.EVAL),"No teacher result invented");
                checks.equal("1",one(store,"SELECT count(*) FROM "+RECOVERY+" WHERE status='WAIT_SOURCE'"),"Old missing checkpoint retained its own hold");
                checks.record("registered",withPid(after));
                scope(checks,store,"The existing Director committed an independent research candidate");
            } finally {store.close();}
        });
    }

    @Test public void refusesChangedProposalWithoutConsumingTheFamilyCursor() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                stageFamily(store,checks);
                Map<String,Object> before=family(store);
                String bad=hash("different persisted AST identity");
                String trigger="cp12_family_creation_identity";
                String ddl=one(store,"SELECT sql FROM sqlite_master WHERE name=?",trigger);
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(DatabaseCoordinator.WriteContext.of(
                        DatabaseCoordinator.WriteClass.MIGRATION,"R344_B05_CASE_SOURCE_DAMAGE"),db->{
                    db.execSQL("DROP TRIGGER "+trigger);
                    db.execSQL("UPDATE "+FAMILY+" SET ast_hash=?"+FREQUENCY,new Object[]{bad});
                    db.execSQL(ddl);
                    return 0;
                });
                choose(store,CandidateAstR952.Family.FREQUENCY);
                String rejection=ModernFamilyFactoryCP12.maintain(store,deadline());
                checks.equal("HELD:FREQUENCY:WAIT_PROPOSED_ORIGINAL_IDENTITY",rejection,"Altered AST hash refused");
                Map<String,Object> after=family(store);
                checks.equal("PROPOSED",after.get("state"),"Recovery did not replace original proposal");
                checks.equal(bad,after.get("astHash"),"Damage remains observable");
                checks.equal(before.get("astBodyHash"),after.get("astBodyHash"),"Stored AST bytes remain unchanged");
                checks.equal("0",one(store,"SELECT next_variant FROM "+ModernFamilyFactoryCP12.CURSOR+" WHERE family='FREQUENCY'"),"Original cursor retained");
                checks.equal("0",one(store,TRAIN_COUNT),"Refusal creates no task");
                String teacher=one(store,"SELECT last_reason FROM "+ModernFamilyFactoryCP12.CURSOR+" WHERE family='BANDIT'");
                checks.require(teacher.startsWith("WAIT_FROZEN_TEACHER"),"Teacher blocker remains isolated");
                checks.record("rejected",Map.of("reason",rejection,"oldHash",before.get("astHash"),"wrongHash",bad,
                        "heldTeacher",teacher,"nextVariant",0,"trainRows",0));
                scope(checks,store,"Fresh Android attempt against one changed immutable proposal");
            } finally {store.close();}
        });
    }

    @Test public void independentTrainingUsesNewHistoryWhileTheOldCheckpointIsMissing() throws Exception {
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try {
                stageFamily(store,checks,1500);
                choose(store,CandidateAstR952.Family.FREQUENCY);
                String task=ModernFamilyFactoryCP12.maintain(store,deadline());
                checks.require(task.matches("[a-f0-9]{64}"),"The real Director handed a distinct input to TRAIN");
                String candidate=(String)family(store).get("candidateId");
                String state="";
                long end=System.nanoTime()+320_000_000_000L;
                while(System.nanoTime()<end){
                    drainWriter(store);
                    state=one(store,"SELECT status FROM "+ResearchTaskQueueR967.TABLE+" WHERE task_id=?",task);
                    if("COMPLETED".equals(state)||"FAILED_TERMINAL".equals(state)||"EXPIRED".equals(state))break;
                    if(!ResearchTrainingHookRegistryR952.drainTrainingSlotCP11(store,Math.min(end,deadline())))SystemClock.sleep(50L);
                }
                checks.equal("COMPLETED",state,"Current TRAIN must finish from valid independent input. Actual error: "
                        +one(store,"SELECT last_error FROM "+ResearchTaskQueueR967.TABLE+" WHERE task_id=?",task));
                try(Cursor row=store.readable().rawQuery("SELECT q.input_hash,q.result_hash,a.payload_hash,a.model_payload,r.receipt_hash,r.receipt_json,"
                        +"c.parent_id,c.future_n,c.may_create_real FROM "+ResearchTaskQueueR967.TABLE+" q"
                        +" JOIN r952_artifact a ON a.artifact_hash=q.result_hash AND a.candidate_id=q.candidate_id"
                        +" JOIN research_development_receipt_v2 r ON r.artifact_hash=a.artifact_hash"
                        +" JOIN r952_candidate c ON c.candidate_id=q.candidate_id WHERE q.task_id=? AND c.candidate_id=?",
                        new String[]{task,candidate})){
                    checks.require(row.moveToFirst(),"Actual completed task, model and development receipt join on the same identity");
                    JSONObject receipt=new JSONObject(row.getString(5));
                    checks.equal(row.getString(0),receipt.getString("inputHash"),"Development receipt reopens the exact training input");
                    checks.equal(hash(row.getString(5)),row.getString(4),"Development receipt bytes rehash to their durable identity");
                    checks.require(!row.getString(3).isEmpty()&&receipt.getInt("trainN")>0,"Completed model contains actual development results");
                    checks.equal("",row.getString(6),"Independent model has no old parent");
                    checks.equal(0,row.getInt(7),"Development did not count as Future");
                    checks.equal(0,row.getInt(8),"Development did not authorize REAL");
                    checks.record("independentTrain",Map.of("task",task,"state",state,"candidate",candidate,
                            "input",row.getString(0),"artifact",row.getString(1),"model",row.getString(2),
                            "receipt",row.getString(4),"trainRows",receipt.getInt("trainN"),"futureN",row.getInt(7),"real",row.getInt(8)));
                    checks.require(!row.moveToNext(),"One original receipt and artifact for the task");
                }
                checks.equal("1",one(store,"SELECT count(*) FROM "+RECOVERY+" WHERE status='WAIT_SOURCE'"),"Old root still has its independent unresolved proof");
                scope(checks,store,"Actual training uses new engineering history and independent development evidence");
            } finally {store.close();}
        });
    }

    private static void stageFamily(DbStore store,Checks checks){stageFamily(store,checks,520);}

    private static void stageFamily(DbStore store,Checks checks,int rows){
        prepareCheckpointWriter(store);
        long end=System.nanoTime()+150_000_000_000L;
        while(!AtomCatalogImportCP12.completeCP12(store.readable())){
            if(System.nanoTime()>=end)throw new AssertionError("Pinned atom catalog deadline");
            drainWriter(store);
            AtomCatalogImportCP12.drainOneCP12(store,end);
        }
        checks.equal(AtomCatalogPinnedCP12.SHA256,AtomCatalogImportCP12.readCursorCP12(store.readable()).prefixHash,"Actual imported catalog checked");
        String absent=hash("engineering unavailable old checkpoint");
        CheckpointRecoveryR335.request(absent,"ENGINEERING_OLD_MODEL");
        recovery(store,absent,"WAIT_SOURCE","NO_EXACT_BYTES_IN_HOT_COLD_OR_RECOVERY_INTAKE");
        List<Models.Draw> history=new ArrayList<>();
        long now=System.currentTimeMillis();
        long first=TargetIssueResolver.sequenceOrdinalSU1("202611250001");
        for(int index=1;index<=rows;index++){
            Models.Draw original=draw(index,now-2_000L-(rows-index)*60_000L);
            original.issue=TargetIssueResolver.fromSequenceOrdinalSU1(first+index-1);
            history.add(original);
        }
        checks.equal(rows,saveHistory(store,history),"Independent foundation verified actual canonical history rows");
        choose(store,CandidateAstR952.Family.BANDIT);
        checks.require(ModernFamilyFactoryCP12.maintain(store,deadline()).startsWith("HELD:BANDIT:WAIT_FROZEN_TEACHER"),"Missing teacher holds only its own family");
        String result="";
        for(int retry=0;retry<12&&!"FAMILY_PROPOSAL_READY".equals(result);retry++){
            choose(store,CandidateAstR952.Family.FREQUENCY);
            try{result=ModernFamilyFactoryCP12.maintain(store,System.nanoTime()+245_000_000L);}
            catch(IllegalStateException timeout){if(!"FAMILY_PROPOSAL_COMMIT_FAILED".equals(timeout.getMessage()))throw timeout;}
        }
        checks.equal("FAMILY_PROPOSAL_READY",result,"Actual budget yields after committing proposal");
        checks.equal("0",one(store,TRAIN_COUNT),"No TRAIN task exists before original registration");
    }

    private static void prepareCheckpointWriter(DbStore store){
        Field173NativeEvidence.prepareResearchSchema(store);
        DatabaseCoordinator writer=store.coordinatorForResearchR952();
        DatabaseCoordinator.WriteContext migration=DatabaseCoordinator.WriteContext.of(
                DatabaseCoordinator.WriteClass.MIGRATION,"R344_B05_CHECKPOINT_FIXTURE_SCHEMA");
        writer.runAtomicWriteOrThrowF01(migration,db->{RuntimeSchemaR26.ensure(db);SchemaR27.ensure(db);return 0;});
        for(int unit=0;unit<256&&!CheckpointGcStoreR31.ready(store.readable());unit++)
            writer.runAtomicWriteOrThrowF01(migration,LifecycleSchemaR31::advanceWithinMigration);
        if(!CheckpointGcStoreR31.ready(store.readable())||!CheckpointRecoveryR335.ready(store.readable()))
            throw new AssertionError("Original checkpoint writer and reference schema are incomplete");
        drainWriter(store);
    }

    public static void drainWriter(DbStore store) {
        long end = SystemClock.elapsedRealtime() + 15_000L;
        do {
            WriterHoldFaultsR31.drainControlSliceR32(store);
            if (!WriterHoldFaultsR31.deferResearch()) return;
            SystemClock.sleep(80L);
        } while (SystemClock.elapsedRealtime() < end);
        throw new AssertionError("Original Health writer could not admit research: " + WriterHoldFaultsR31.snapshot());
    }

    public static int saveHistory(DbStore store, List<Models.Draw> history) {
        int saved = 0;
        for (int offset = 0; offset < history.size(); offset += 64) {
            drainWriter(store);
            saved += store.saveDraws(history.subList(offset, Math.min(offset + 64, history.size())));
        }
        drainWriter(store);
        return saved;
    }

    private static void choose(DbStore store,CandidateAstR952.Family family){
        drainWriter(store);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("CP12_FAMILY_WHEEL",db->{
            db.execSQL("UPDATE "+ModernFamilyFactoryCP12.WHEEL+" SET next_family=? WHERE singleton=1",new Object[]{family.ordinal()});
            return 0;
        });
    }

    private static Map<String,Object> family(DbStore store){
        try(Cursor c=store.readable().rawQuery("SELECT c.candidate_id,c.ast_hash,c.ast,c.source_hash,c.state,c.action_id,b.selection_boundary"
                +" FROM "+FAMILY+" c JOIN research_action_input_boundary_cp12 b ON b.action_id=c.action_id"
                +" WHERE c.family='FREQUENCY' AND c.variant=0",null)){
            if(!c.moveToFirst())throw new AssertionError("Original proposal or boundary is absent");
            Map<String,Object> row=Map.of("candidateId",c.getString(0),"astHash",c.getString(1),"astBodyHash",hash(c.getString(2)),
                    "sourceHash",c.getString(3),"state",c.getString(4),"actionId",c.getString(5),"selectionBoundary",c.getString(6));
            if(c.moveToNext())throw new AssertionError("Non-unique original proposal");
            return row;
        }
    }

    private static Map<String,Object> withPid(Map<String,Object> saved){
        Map<String,Object> result=new LinkedHashMap<>(saved);
        result.put("pid",android.os.Process.myPid());
        return result;
    }
    private static String snapshot(DbStore store,String epoch){
        return one(store,"SELECT payload_json FROM "+LongScaleSummaryR80.SNAPSHOT+" WHERE epoch_hash=?",epoch);
    }
    private static long support(String snapshot)throws Exception {
        JSONArray windows=new JSONObject(snapshot).getJSONArray("scales");
        long support=windows.getJSONObject(0).getLong("support");
        for(int i=0;i<3;i++){
            JSONObject entry=windows.getJSONObject(i);
            if(entry.getInt("window")!=new int[]{1440,10080,43200}[i]||entry.getLong("support")!=support)
                throw new AssertionError("Unexpected scale support "+entry);
        }
        return support;
    }
    private static Models.Draw draw(int index,long open){
        Models.Draw draw=new Models.Draw();
        draw.issue=String.format(Locale.ROOT,"20261125%04d",index);
        draw.openTime=open;
        draw.fetchTime=open+100;
        for(int i=0;i<10;i++)draw.numbers[i]=(index+i)%10+1;
        return draw;
    }
    private static long deadline(){return System.nanoTime()+25_000_000_000L;}
    private static String[] recovery(DbStore store,String root,String status,String reason){
        long deadline=SystemClock.elapsedRealtime()+90_000L;
        String last="";
        while(SystemClock.elapsedRealtime()<deadline){
            drainWriter(store);
            CheckpointRecoveryR335.step(store,Math.min(deadline,SystemClock.elapsedRealtime()+10_000L));
            try(Cursor c=store.readable().rawQuery("SELECT status,child_cursor,last_error FROM "+RECOVERY+" WHERE expected_hash=?",new String[]{root})){
                if(c.moveToFirst()){
                    last=c.getString(0)+':'+c.getInt(1)+':'+c.getString(2);
                    if(status.equals(c.getString(0))&&c.getString(2).contains(reason))
                        return new String[]{c.getString(0),c.getString(1),c.getString(2)};
                }
            }
        }
        throw new AssertionError("Recovery did not reach "+status+" ("+reason+"): "+last);
    }
    private static void put(File path,byte[] data)throws Exception {
        try(FileOutputStream out=new FileOutputStream(path)){out.write(data);out.getFD().sync();}
    }
    private static String one(DbStore store,String sql,String... binds){
        try(Cursor row=store.readable().rawQuery(sql,binds)){
            if(!row.moveToFirst())throw new AssertionError("Missing readback "+sql);
            String value=row.getString(0);
            if(row.moveToNext())throw new AssertionError("Non-unique readback "+sql);
            return value;
        }
    }
    private static String hash(String s){return CheckpointArtifactsR26.sha(s.getBytes(StandardCharsets.UTF_8));}
    private static String reasons(Throwable failure){
        StringBuilder out=new StringBuilder();
        for(Throwable cause=failure;cause!=null;cause=cause.getCause())out.append(cause.getMessage()).append('|');
        return out.toString();
    }
    private static void scope(Checks checks,DbStore store,String reason)throws Exception {
        String identity=RuntimeObservationScopeR341.databaseIdentity(store.readable());
        checks.require(!RuntimeObservationScopeR341.UNRESOLVED.equals(identity),"Disposable scope identity is present");
        checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",identity,reason);
    }
}
