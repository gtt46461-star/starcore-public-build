package com.ethk3.novaonepro;

import android.content.Context;
import com.ethk3.novaonepro.strategyv2.RequirementRegistryR35;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.StatFs;
import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.json.JSONObject;

/** Explicit external evidence registry, bound to the copied SQLite file; no live DbStore/model runtime is opened. */
public final class ReportAttachmentClosureCP12 {
    private static final long MiB=1024L*1024L;
    private static final String RUNTIME_COHORT = "runtime-opportunity-cohort.json";
    /** Shared with the read-only report context: producer and consumer name one format. */
    public static String reportProfileR80(boolean compact){
        return compact?ReportReadContextCP4.COMPLETE_DIAGNOSTIC_PROFILE_R68:ReportReadContextCP4.RAW_EVIDENCE_PROFILE;
    }

    private ReportAttachmentClosureCP12() {}
    /** A committed intent can outlive its optional observer process. Missing is
     * unavailable evidence, never a fabricated healthy/zero observation. */
    static JSONObject requestObservationR31(JSONObject request)throws Exception {
        Object value=request.opt("observation");
        if(value==null||value==JSONObject.NULL)return new JSONObject()
                .put("observationState","UNKNOWN_NOT_COLLECTED")
                .put("evidenceScope","DURABLE_REQUEST_RECOVERED_WITHOUT_OPTIONAL_OBSERVATIONS");
        if(!(value instanceof JSONObject))throw new IOException("REPORT_REQUEST_OBSERVATION_TYPE");
        return new JSONObject(value.toString());
    }
    private static WriterFaultSnapshotViewR343.Anchor snapshotAnchor(Context app,SQLiteDatabase copy,
            File job,String snapshot,long bytes,android.os.Bundle before,android.os.Bundle after,
            ReportNativeCP4.SnapshotPin pin,JSONObject manifest)throws org.json.JSONException {
        long[] interval = pin==null ? null : pin.interval;
        if (interval == null || interval.length != 2 || interval[0] < 0 || interval[1] < interval[0]
                || before == null || after == null) return null;
        String observerEpoch = ProcessBootIdentityR906.id();
        String boot = MainWriterFaultProjectionR342.bootIdentity(app,observerEpoch);
        String epoch = before.getString("epoch");
        int pid = before.getInt("pid",-1), observer = android.os.Process.myPid();
        long first = before.getLong("elapsed",-1), last = after.getLong("elapsed",-1);
        if (boot == null || !(boot.startsWith("KERNEL_BOOT:") || boot.startsWith("ANDROID_BOOT_COUNT:"))
                || !boot.equals(before.getString("boot")) || !boot.equals(after.getString("boot"))
                || epoch == null || epoch.isEmpty() || !epoch.equals(after.getString("epoch"))
                || pid <= 0 || pid == observer || pid != after.getInt("pid",-1)
                || first < 0 || first > interval[0] || last < interval[1]-1) return null;
        String db = RuntimeObservationScopeR341.databaseIdentity(copy);
        if (db == null || db.isEmpty() || db.equals("UNRESOLVED")) return null;
        String release = ReleaseManifestR926.MANIFEST_SHA256, commit = BuildConfig.SOURCE_COMMIT_R26;
        JSONObject original = new JSONObject().put("format","R344_SNAPSHOT_PIN_V1")
                .put("captureId",pin.captureId).put("jobId",job.getName())
                .put("snapshotSha256",snapshot).put("snapshotBytes",bytes)
                .put("releaseId",release).put("sourceCommit",commit).put("databaseIdentity",db)
                .put("bootId",boot).put("observerPid",observer).put("observerEpoch",observerEpoch)
                .put("producerPid",pid).put("producerEpoch",epoch).put("mainBeforeMonoMs",first)
                .put("mainAfterMonoMs",last).put("pinBeforeMonoMs",interval[0]).put("pinAfterMonoMs",interval[1]);
        String body = original.toString();
        String digest=com.ethk3.novaonepro.strategyv2.StatsR27.sha256(body);
        try {
            File file=ReportArchiveVerifierCP12.inside(job,"snapshot-pin-r344.json");
            String envelope=new JSONObject().put("original",body).put("sha256",digest).toString();
            ReportJobJournalCP12.writeAtomic(file,envelope);
            JSONObject readback=new JSONObject(ReportJobJournalCP12.readAtomic(file,8192));
            String reopened=readback.getString("original");
            if (!body.equals(reopened) || !digest.equals(readback.getString("sha256"))
                    || !digest.equals(com.ethk3.novaonepro.strategyv2.StatsR27.sha256(reopened)))
                throw new IOException("REPORT_PIN_RECEIPT_HASH");
            manifest.put("snapshotPinR344",new JSONObject().put("member",file.getName())
                    .put("sha256",com.ethk3.novaonepro.strategyv2.StatsR27.sha256(envelope))
                    .put("originalSha256",digest).put("captureId",pin.captureId));
            manifest.put("rev35PinOriginal",reopened);
        } catch (IOException | org.json.JSONException unavailable) {
            manifest.put("snapshotPinStateR344","UNKNOWN_SIDECAR_READBACK");
            return null;
        }
        return new WriterFaultSnapshotViewR343.Anchor(snapshot,release,commit,boot,db,interval[0],interval[1],pid,epoch);
    }

    public static void capture(Context context,SQLiteDatabase copy,File job,JSONObject request,
                               ReportNativeCP4.Control control,Writer members)throws Exception {
        capture(context,copy,job,request,control,members,ReportArchiveCP4.hash(new File(copy.getPath()),control),new File(copy.getPath()).length());
    }
    /** Caller supplies the hash of its closed immutable backup, already verified on resume. */
    public static void capture(Context context,SQLiteDatabase copy,File job,JSONObject request,
                               ReportNativeCP4.Control control,Writer members,String snapshotHash,long snapshotBytes)throws Exception {
        capture(context,copy,job,request,control,members,snapshotHash,snapshotBytes,null,null,null);
    }

    static void capture(Context context,SQLiteDatabase copy,File job,JSONObject request,
                        ReportNativeCP4.Control control,Writer members,String snapshotHash,long snapshotBytes,
                        android.os.Bundle ownerBefore,android.os.Bundle ownerAfter,ReportNativeCP4.SnapshotPin capturePin)throws Exception {
        requireHash(snapshotHash);
        if(new File(copy.getPath()).length()!=snapshotBytes)throw new IOException("REPORT_SNAPSHOT_BYTES_CHANGED");
        if(!copy.isReadOnly())throw new IOException("REPORT_ATTACHMENT_READONLY_REQUIRED");Context app=context.getApplicationContext();
        File attachments=new File(job,"attachments");if(!attachments.isDirectory()&&!attachments.mkdir())throw new IOException("REPORT_ATTACHMENT_DIRECTORY");
        File plans=new File(job,"attachments-plan-"+UUID.randomUUID().toString().replace("-","")+".jsonl");
        JSONObject frozenObservation=requestObservationR31(request);
        File observation=new File(job,"runtime-observation.json");ReportJobJournalCP12.writeAtomic(observation,frozenObservation.toString());
        ReportMemberPlanCP12.append(members,"runtime-observation.json",observation.getName(),ReportArchiveCP4.hash(observation,control),observation.length());
        String apkBefore=ReportArchiveCP4.hash(new File(app.getApplicationInfo().sourceDir),control);JSONObject source=new JSONObject();source.put("releaseSha256",request.getString("releaseHash"));source.put("apkSha256",apkBefore);source.put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26);source.put("sourceTreeSha256",SourceManifestR815.SOURCE_TREE_SHA256);source.put("generatedRuleSha256",ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256);source.put("sourceIndexAsset",RuntimeChainDiagnosisR975.INDEX);
        BuildProvenanceR815.Snapshot runtimeIdentity=BuildProvenanceR815.lastSnapshot();
        if(!runtimeIdentity.valid||!apkBefore.equals(runtimeIdentity.apkSha256))runtimeIdentity=BuildProvenanceR815.verifyRuntime(app);
        source.put("verifiedInstallationR341",new JSONObject(BuildIdentity.observedReportIdentityR341(runtimeIdentity,apkBefore)));
        source.put("runtimeObservedAt",frozenObservation.has("sampleWallMs")?frozenObservation.opt("sampleWallMs"):JSONObject.NULL);
        // collectObservation normally stores a JSON string. Older requests may have an object.
        for (String key : new String[]{"r341ProcessStartScope", "r341BusinessScope"}) {
            Object raw=frozenObservation.opt(key);
            if (raw == null || raw.toString().length()>4096) continue;
            try {
                JSONObject scope=raw instanceof JSONObject ? (JSONObject)raw : new JSONObject(raw.toString());
                source.put(key,scope);
                if ("r341ProcessStartScope".equals(key)) source.put("runtimeProcessEpochR341",scope.opt("processEpoch"));
            } catch (org.json.JSONException unavailable) {
                source.put(key+"State","OBSERVATION_UNAVAILABLE");
            }
        }
        if(runtimeIdentity.valid&&apkBefore.equals(runtimeIdentity.apkSha256))source.put("signingCertificateSha256",runtimeIdentity.certSha256);else source.put("signingCertificateState","MATCHED_RUNTIME_FINGERPRINT_UNAVAILABLE");
        JSONObject registries=new JSONObject();
        for(String table:new String[]{ResearchPlatformStoreR929.TABLE_BUNDLE,"research_evidence_archive_v2","research_training_input_v2","research_training_attachment_cp12","r335_fault_original"})
            registries.put(table,hasTable(copy,table)?"PRESENT":"MISSING_SCHEMA");
        source.put("attachmentRegistries",registries);
        source.put("registryEvidenceBoundary","MISSING_SCHEMA is unavailable evidence, never an empty initialized registry or a passed business check");
        final boolean compact = !request.optBoolean("includeRawEvidence", false);
        source.put("reportProfile", reportProfileR80(compact));
        source.put("rawEvidenceIncluded", !compact);
        source.put("snapshotSha256", snapshotHash);
        try {
            source.put("retentionMeasuresR344",DataRetentionGovernorR900.archiveMeasuresR344(copy));
        } catch (android.database.sqlite.SQLiteException | IllegalArgumentException | IllegalStateException unreadable) {
            source.put("retentionMeasuresR344",new JSONObject().put("state","READ_ERROR")
                    .put("reason",unreadable.getClass().getSimpleName()));
        }
        source.put("snapshotBytes", new File(copy.getPath()).length());
        source.put("reproductionR342",new JSONObject()
                .put("scope",compact?"DIAGNOSTIC_ONLY":"REQUESTED_RAW_SNAPSHOT_AND_ORIGINALS")
                .put("includesSqlite",!compact).put("includesInstalledApk",!compact)
                .put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26).put("snapshotSha256",snapshotHash)
                .put("metadataMember",compact?"DIAGNOSTIC_SCOPE.json":"attachments.jsonl")
                .put("state",compact?"ORIGINAL_BYTES_NOT_INCLUDED":"VERIFY_MEMBER_HASHES_ON_READBACK"));
        WriterFaultSnapshotViewR343.Anchor anchor = snapshotAnchor(app,copy,job,snapshotHash,
                snapshotBytes,ownerBefore,ownerAfter,capturePin,source);
        if (anchor == null && !source.has("snapshotPinStateR344"))
            source.put("snapshotPinStateR344","UNKNOWN_INDEPENDENT_OWNER_OR_PIN");
        if (anchor != null) appendPin(job,members,source.getJSONObject("snapshotPinR344").getString("sha256"),control);
        source.put("mainWriterFaultsR342", new JSONObject(MainWriterFaultProjectionR342.fromSnapshot(app,copy,snapshotHash,anchor)));
        String sourcePreparation = request.optString("reportSourcePreparation");
        if (!sourcePreparation.isEmpty()) source.put("reportSourcePreparation", sourcePreparation);
        source.put("omittedPayloads", compact ? "installed APK; raw SQLite; model/training/retention binaries; historical duplicate ledgers" : "NONE");
        source.put("coverage","PENDING_CATALOG_READBACK");
        long total,seedRows=0,seedMismatches=0;
        File seedEvidence=new File(job,"seed-bundle-observations.jsonl");
        source.put("installedSeedBundleSha256",V51ArtifactBundleManifest.BUNDLE_HASH);
        try(FileOutputStream fd=new FileOutputStream(plans);Writer out=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(plans,fd,control),StandardCharsets.UTF_8),8192)) {
            captureRuntimeCohort(app, copy, job, snapshotHash, source, out, control);
            org.json.JSONArray observations=frozenObservation.optJSONArray("fullObservations");
            if(observations!=null){if(observations.length()>ReportJobJournalCP12.MAX_FULL_OBSERVATIONS_R31)throw new IOException("REPORT_OBSERVATION_REFERENCE_BOUND");
                for(int i=0;i<observations.length();i++){JSONObject ref=observations.getJSONObject(i);String key=ref.getString("key"),requestId=request.getString("requestId"),hash=ref.getString("sha256");
                    if(!key.matches("[A-Za-z][A-Za-z0-9]{0,63}")||!requestId.matches("[0-9a-f]{64}")||!ref.getString("path").equals("observations/"+requestId+"/"+key+".txt"))throw new IOException("REPORT_OBSERVATION_REFERENCE_PATH");requireHash(hash);
                    File original=ReportArchiveVerifierCP12.inside(ReportDirectoriesCP12.root(app.getFilesDir()),ref.getString("path"));
                    if(!original.isFile()||original.length()!=ref.getLong("bytes")||!hash.equals(ReportArchiveCP4.hash(original,control)))throw new IOException("REPORT_OBSERVATION_CHANGED");
                    descriptor(out,"runtime-observation-"+key+".txt",hash,original.length(),"OBSERVATION",original.getPath(),"");
                }
            }
            File installed=new File(app.getApplicationInfo().sourceDir).getCanonicalFile();if(!installed.isFile())throw new IOException("REPORT_INSTALLED_APK_MISSING");source.put("installedApkBytes",installed.length());source.put("installedApkIncluded",!compact);if(!compact){descriptor(out,"installed-app.apk",apkBefore,installed.length(),"INSTALLED_APK",installed.getPath(),"");source.put("installedApkMember","installed-app.apk");}
            control.onIndexProgress("检查点原件",0);
            File r26Root=new File(app.getFilesDir(),"r26-checkpoints");
            com.ethk3.novaonepro.strategyv2.CheckpointClosureR324.RootSource r26Roots=sink->com.ethk3.novaonepro.strategyv2.CheckpointReferencesR26.forEachHashR324(copy,sink);
            if(compact){
                File metadata=new File(job,CheckpointReportAuditR32.MEMBER);JSONObject audit;
                try(FileOutputStream auditFd=new FileOutputStream(metadata);Writer auditOut=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(metadata,auditFd,control),StandardCharsets.UTF_8),8192)){
                    File files=app.getFilesDir();
                    if(ReportInputsLeaseCP12.currentThreadHoldsInput(files)){
                        File cursor=new File(ReportDirectoriesCP12.root(files),CheckpointAuditContinuationR343.FILE);
                        audit=CheckpointReportAuditR32.observePage(r26Root,r26Roots,auditOut,control::shouldContinue,
                                cursor,snapshotHash,RuntimeObservationScopeR341.databaseIdentity(copy),BuildConfig.SOURCE_COMMIT_R26);
                    }else audit=CheckpointReportAuditR32.observe(r26Root,r26Roots,auditOut,control::shouldContinue);
                    auditOut.flush();auditFd.getFD().sync();
                }
                descriptor(out,metadata.getName(),ReportArchiveCP4.hash(metadata,control),metadata.length(),"FILE",metadata.getCanonicalPath(),new File(app.getFilesDir(),"r32-checkpoint-report-metadata.lock").getCanonicalPath());
                source.put("r26CheckpointAuditR32",audit).put("r26CheckpointObjects",audit.getLong("observedObjects")).put("r26CheckpointBytes",audit.getLong("observedBytes"))
                        .put("r26CheckpointBodiesIncluded",false).put("r26CheckpointByteValidation","BOUNDED_DIAGNOSTIC_AUDIT_SEE_MEMBER").put("r26CheckpointScope","Exact-snapshot references and observed availability; missing originals and unknown children are explicit evidence gaps, never repaired or exported bodies");
            }else{
                com.ethk3.novaonepro.strategyv2.CheckpointClosureR324.Result closure;
                try(com.ethk3.novaonepro.strategyv2.CheckpointClosureR324 index=new com.ethk3.novaonepro.strategyv2.CheckpointClosureR324(job,r26Root,control::shouldContinue,(file,growth)->{control.reserveFutureBytesR31(Math.addExact(growth,65536));control.beforeOutputBytesR31(file,growth);})){
                    closure=index.traverse(r26Roots,(hash,size)->{checkpoint(control);File input=ReportArchiveVerifierCP12.inside(r26Root,hash+".bin");
                        descriptor(out,"r26-checkpoint-"+hash+".bin",hash,size,"R26_CHECKPOINT",input.getPath(),"");});
                }
                source.put("r26CheckpointObjects",closure.objects).put("r26CheckpointBytes",closure.bytes).put("r26CheckpointBodiesIncluded",true).put("r26CheckpointByteValidation","EACH_INCLUDED_BODY_SHA256_VERIFIED").put("r26CheckpointScope","Complete disk-indexed reference closure of this exact SQLite snapshot, including lossless cold originals; every included body is independently copied and checked before publication");
            }
            source.put("keepOriginalsR31",captureKeepOriginalsR31(copy,app.getFilesDir(),job,out,control,compact));
            source.put("faultOriginalsR335",captureFaultOriginalsR335(copy,app.getFilesDir(),job,out,control,compact));
            source.put("startupFailureOriginalsR342", captureStartupFailureOriginalsR342(app, out, control));
            String last="";
            try(FileOutputStream seedFd=new FileOutputStream(seedEvidence);Writer seeds=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(seedEvidence,seedFd,control),StandardCharsets.UTF_8),8192)) {
            while(hasTable(copy,ResearchPlatformStoreR929.TABLE_BUNDLE)) {
                checkpoint(control);String hash,key;long bytes;
                try(Cursor c=copy.rawQuery("SELECT bundle_hash,key_id,total_bytes FROM "+ResearchPlatformStoreR929.TABLE_BUNDLE+" WHERE bundle_hash>? ORDER BY bundle_hash LIMIT 1",new String[]{last})) {
                    if(!c.moveToFirst())break;hash=c.getString(0);key=c.getString(1);bytes=c.getLong(2);
                }
                last=hash;requireHash(hash);
                if("INSTALLED_APK_SEED".equals(key)) {
                    // Old APK seeds and credential-dependent hashes remain database evidence.
                    // A diagnostic must describe that mismatch instead of rejecting its snapshot.
                    boolean matches=bytes==0&&hash.equals(V51ArtifactBundleManifest.BUNDLE_HASH);
                    JSONObject row=new JSONObject();row.put("databaseBundleSha256",hash);row.put("totalBytes",bytes);
                    row.put("installedBundleSha256",V51ArtifactBundleManifest.BUNDLE_HASH);
                    row.put("outcome",matches?"CURRENT_SEED":"SEED_IDENTITY_MISMATCH");row.put("productionAuthorized",false);
                    seeds.write(row.toString());seeds.write('\n');seedRows++;if(!matches)seedMismatches++;
                } else if("PINNED_MODEL_OWNER".equals(key)&&bytes>0&&bytes<=ModelBundleManagerR929.MAX_BUNDLE_BYTES){if(!compact)bundle(app,hash,out,control);}
                else throw new IOException("REPORT_BUNDLE_ORIGIN_UNKNOWN");
            }
            seeds.flush();seedFd.getFD().sync();}
            String seedSha=ReportArchiveCP4.hash(seedEvidence,control);
            descriptor(out,"seed-bundle-observations.jsonl",seedSha,seedEvidence.length(),"FILE",seedEvidence.getCanonicalPath(),new File(app.getFilesDir(),"r994-seed-observations.lock").getCanonicalPath());
            source.put("seedRegistryRows",seedRows);source.put("seedIdentityMismatches",seedMismatches);
            source.put("seedRegistryMember","seed-bundle-observations.jsonl");
            if(!compact) for(String stateKey:new String[]{ModelBundleManagerR929.STATE_ACTIVE,ModelBundleManagerR929.STATE_PREVIOUS,ModelBundleManagerR929.STATE_STAGED,"r932_bundle_capture_hash"}) {
                String hash=state(copy,stateKey);if(hash.isEmpty())continue;requireHash(hash);
                if(hash.equals(V51ArtifactBundleManifest.BUNDLE_HASH))continue;
                if(hasTable(copy,ResearchPlatformStoreR929.TABLE_BUNDLE))
                    try(Cursor c=copy.rawQuery("SELECT key_id,total_bytes FROM "+ResearchPlatformStoreR929.TABLE_BUNDLE+" WHERE bundle_hash=?",new String[]{hash})) {
                        if(c.moveToFirst()&&"INSTALLED_APK_SEED".equals(c.getString(0)))continue;
                    }
                bundle(app,hash,out,control);
            }
            File archiveObservations=new File(job,"r80-archive-observations.jsonl");
            source.put("r80ArchivedOriginals",observeR80Archives(copy,app.getFilesDir(),archiveObservations,control,compact));
            source.put("r80ArchivedBodiesIncluded",!compact);
            source.put("r80ArchiveRecovery","FULL_RAW_EVIDENCE exports exact verified bodies; compact exports availability/hash/locator metadata and hot originals only");
            descriptor(out,archiveObservations.getName(),ReportArchiveCP4.hash(archiveObservations,control),archiveObservations.length(),"FILE",archiveObservations.getCanonicalPath(),new File(app.getFilesDir(),"r80-archive-observations.lock").getCanonicalPath());
            last="";
            while(!compact && hasTable(copy,"research_evidence_archive_v2")) {
                checkpoint(control);String id,hash,path;
                try(Cursor c=copy.rawQuery("SELECT archive_id,archive_hash,relative_path FROM research_evidence_archive_v2 WHERE archive_id>? AND state IN ('VERIFIED','REFERENCED','PRUNED') ORDER BY archive_id LIMIT 1",new String[]{last})) {
                    if(!c.moveToFirst())break;id=c.getString(0);hash=c.getString(1);path=c.getString(2);
                }
                last=id;requireHash(hash);String expected="retention-cas-cp12/"+hash+".scrow";if(!expected.equals(path))throw new IOException("REPORT_ARCHIVE_REFERENCE_PATH");
                File original=ReportArchiveVerifierCP12.inside(app.getFilesDir().getCanonicalFile(),path);
                try(SharedLease lease=shared(new File(original.getParentFile(),hash+".lock"))) {
                    if(!original.isFile()||!hash.equals(ReportArchiveCP4.hash(original,control)))throw new IOException("REPORT_ARCHIVE_MISSING_OR_CHANGED");
                    descriptor(out,"artifact-"+hash+".bin",hash,original.length(),"FILE",original.getPath(),lease.path.getPath());
                }
            }
            // Training input and bound protocol artifacts are external CAS. Metadata comes only from this immutable SQLite snapshot.
            if (!compact) {
                File inventory = new File(job,"training-requests-r344.jsonl");
                try (FileOutputStream inventoryFd=new FileOutputStream(inventory);
                     Writer inventoryOut=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(inventory,inventoryFd,control),StandardCharsets.UTF_8))) {
                    trainingFiles(app,copy,out,inventoryOut,control,"research_training_input_v2","input_hash",".scdev","training-input-");
                    trainingFiles(app,copy,out,inventoryOut,control,"research_training_attachment_cp12","attachment_hash",".scbind","training-bound-");
                    inventoryOut.flush();
                    inventoryFd.getFD().sync();
                }
                descriptor(out,inventory.getName(),ReportArchiveCP4.hash(inventory,control),inventory.length(),"FILE",
                        inventory.getCanonicalPath(),new File(app.getFilesDir(),"r344-training-inventory.lock").getCanonicalPath());
            }
            JSONObject assets=new JSONObject();
            captureAsset(app,out,control,assets,"r925_software_audit.txt","software-audit-",".txt");
            if(!compact) for(String name:new String[]{"REQUIREMENTS_1832.csv","DETECTIONS_166.csv","TEST_CASES_328.csv","CARDS_299.json"})captureAsset(app,out,control,assets,"diagnostics/construction-"+name,"construction-",".txt");
            for(String name:new String[]{"REQUIREMENTS_1832.csv","CARDS_299.csv","SUBITEMS.csv","IDENTITY.json"})
                captureAsset(app,out,control,assets,"diagnostics/construction-current-"+name,
                        "construction-current-",".txt");
            String buildPath=ReportEvidenceR35.ASSET;
            captureAsset(app,out,control,assets,buildPath,"construction-rev35-",".json");
            JSONObject ref=assets.getJSONObject(buildPath);
            long size=ref.getLong("bytes");
            if(size<=0 || size>8192) throw new IOException("REPORT_R35_BUILD_SIZE");
            byte[] buildBytes=new byte[(int)size];
            try(DataInputStream build=new DataInputStream(app.getAssets().open(buildPath))){
                build.readFully(buildBytes);
                if(build.read()!=-1 || !ref.getString("sha256").equals(
                        com.ethk3.novaonepro.strategyv2.StatsR27.sha256(buildBytes)))
                    throw new IOException("REPORT_R35_BUILD_CHANGED");
            }
            source.put("rev35Build",new String(buildBytes,StandardCharsets.UTF_8));
            source.put("rev35Fingerprint",V51BuildManifest.reportFingerprintR35(apkBefore,
                    source.optString("signingCertificateSha256",""),ref.getString("sha256")));
            captureRequirementsR35(app,out,control,assets,source);
            source.put("assets",assets);
            // One bundled source index, streamed twice with exact hash; no repeated source TSV expansion in each section.
            MessageDigest digest=MessageDigest.getInstance("SHA-256");long indexBytes=0;try(InputStream index=app.getAssets().open(RuntimeChainDiagnosisR975.INDEX)){byte[] buffer=new byte[32768];int n;while((n=index.read(buffer))!=-1){checkpoint(control);digest.update(buffer,0,n);indexBytes=Math.addExact(indexBytes,n);}}
            String indexSha=ReportArchiveCP4.hex(digest.digest());
            source.put("sourceIndexSha256",indexSha);
            source.put("sourceIndexBytes",indexBytes);
            JSONObject indexRef=new JSONObject();
            indexRef.put("sha256",indexSha);
            indexRef.put("bytes",indexBytes);
            if(compact){
                indexRef.put("scope","EXACT_INSTALLED_APK_ASSET");
                indexRef.put("assetPath",RuntimeChainDiagnosisR975.INDEX);
                indexRef.put("sourceCommit",source.optString("sourceCommit"));
                indexRef.put("apkSha256",source.optString("apkSha256"));
                source.put("sourceIndexReference",indexRef);
            }else{
                indexRef.put("member","source-index-"+indexSha+".tsv");
                source.getJSONObject("assets").put(RuntimeChainDiagnosisR975.INDEX,indexRef);
                descriptor(out,"source-index-"+indexSha+".tsv",indexSha,indexBytes,"ASSET",RuntimeChainDiagnosisR975.INDEX,"");
            }
            out.flush();fd.getFD().sync();
        }
        control.onIndexProgress("附件清单",0);
        File sorted=ReportMemberPlanCP12.sort(job,plans,control);total=0;long missingCopyBytes=0,plannedMembers=0,missingMembers=0;
        try(ReportArchiveVerifierCP12.LineReader rows=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(sorted),8192)) {byte[] line;while((line=rows.next())!=null){
            checkpoint(control);JSONObject row=new JSONObject(new String(line,StandardCharsets.UTF_8));long bytes=row.getLong("bytes");total=Math.addExact(total,bytes);plannedMembers++;
            File fixed=ReportArchiveVerifierCP12.inside(job,row.getString("path"));if(fixed.exists()){
                if(fixed.length()!=bytes||!row.getString("sha256").equals(ReportArchiveCP4.hash(fixed,control)))throw new IOException("REPORT_FROZEN_ATTACHMENT_CHANGED");
            }else{
                missingCopyBytes=Math.addExact(missingCopyBytes,bytes);
                missingMembers++;
            }
        }}
        control.reserveFutureBytesR31(ReportPhaseBudgetR31.frozenCopyBytes(missingCopyBytes,missingMembers));
        source.put("r31PlannedAttachmentPayloadBytes",total).put("r31PlannedAttachmentMembers",plannedMembers).put("r31MissingAttachmentCopyBytes",missingCopyBytes)
                .put("r31AdmissionBoundary","MISSING_VERIFIED_SOURCE_BYTES_AND_FILESYSTEM_METADATA");
        long available=new StatFs(app.getFilesDir().getPath()).getAvailableBytes();if(available<Math.addExact(missingCopyBytes,64*MiB))throw new IOException("REPORT_ATTACHMENT_DISK_BUDGET");
        long attachedStartupBodies=0,attachedStartupSegments=0;
        File manifest=new File(job,"attachments.jsonl");try(ReportArchiveVerifierCP12.LineReader rows=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(sorted),8192);FileOutputStream fd=new FileOutputStream(manifest);Writer refs=new OutputStreamWriter(ReportIoR31.protect(manifest,fd,control),StandardCharsets.UTF_8)) {
            byte[] line;while((line=rows.next())!=null){checkpoint(control);JSONObject row=new JSONObject(new String(line,StandardCharsets.UTF_8));String hash=row.getString("sha256");File fixed=ReportArchiveVerifierCP12.inside(job,row.getString("path"));long bytes=row.getLong("bytes");
                if(fixed.exists()){if(fixed.length()!=bytes||!hash.equals(ReportArchiveCP4.hash(fixed,control)))throw new IOException("REPORT_FROZEN_ATTACHMENT_CHANGED");}
                else {
                    String kind=row.getString("sourceKind"),input=row.getString("source"),lock=row.getString("lock");
                    if(kind.equals("INSTALLED_APK")){File installed=new File(app.getApplicationInfo().sourceDir).getCanonicalFile();if(!installed.getPath().equals(input))throw new IOException("REPORT_INSTALLED_APK_PATH");try(InputStream in=new FileInputStream(installed)){copy(in,fixed,bytes,hash,control);}}
                    else if(kind.equals("ASSET")){try(InputStream in=app.getAssets().open(input)){copy(in,fixed,bytes,hash,control);}}
                    else if(kind.equals("TRAINING")){File root=new File(app.getFilesDir(),"research-input-v2").getCanonicalFile();String suffix=input.endsWith(".scdev")?".scdev":input.endsWith(".scbind")?".scbind":"";
                        try(com.ethk3.novaonepro.r952.TrainingCasCP12.LockedFile lease=com.ethk3.novaonepro.r952.TrainingCasCP12.open(root,hash,suffix);InputStream in=lease.open()){if(lease.bytes!=bytes)throw new IOException("REPORT_TRAINING_CAS_BYTES");copy(in,fixed,bytes,hash,control);}}
                    else if(kind.equals("OBSERVATION")){File file=new File(input),root=new File(app.getFilesDir(),"r981_reports/observations").getCanonicalFile();
                        if(!file.getCanonicalFile().equals(file.getAbsoluteFile())||!file.getCanonicalPath().startsWith(root.getPath()+File.separator))throw new IOException("REPORT_OBSERVATION_SOURCE_PATH");
                        // Unique request files are immutable after queue publication. Copy verifies every original byte.
                        try(InputStream in=new FileInputStream(file)){copy(in,fixed,bytes,hash,control);}}
                    else if(kind.equals("R26_CHECKPOINT")){File expected=ReportArchiveVerifierCP12.inside(new File(app.getFilesDir(),"r26-checkpoints").getCanonicalFile(),hash+".bin");if(!expected.getPath().equals(input))throw new IOException("REPORT_R26_CHECKPOINT_SOURCE_PATH");try(InputStream in=com.ethk3.novaonepro.strategyv2.ColdCheckpointR324.open(expected.getParentFile(),hash)){copy(in,fixed,bytes,hash,control);}}
                    else if(kind.equals("R335_FAULT_ORIGINAL")){File expected=RuntimeFaultOriginalStoreR335.path(app.getFilesDir(),hash);if(!expected.getPath().equals(input))throw new IOException("REPORT_FAULT_ORIGINAL_SOURCE_PATH");try(InputStream in=new ByteArrayInputStream(RuntimeFaultOriginalStoreR335.readFile(app.getFilesDir(),hash,bytes))){copy(in,fixed,bytes,hash,control);}}
                    else if(kind.equals("R31_KEEP_ORIGINAL")){File expected=ReportArchiveVerifierCP12.inside(new File(app.getFilesDir(),"r31-keep").getCanonicalFile(),hash+".row");if(!expected.getPath().equals(input)||!expected.isFile()||expected.length()!=bytes)throw new IOException("REPORT_KEEP_ORIGINAL_SOURCE_PATH_OR_BYTES");try(InputStream in=new FileInputStream(expected)){copy(in,fixed,bytes,hash,control);}}
                    else if(kind.equals("R342_STARTUP_FAILURE")){
                        File expected=StartupStageJournalR341.verifiedFailureOriginal(app,hash);
                        if(!expected.getCanonicalPath().equals(input)||expected.length()!=bytes)throw new IOException("REPORT_STARTUP_ORIGINAL_IDENTITY");
                        try(InputStream in=new FileInputStream(expected)){copy(in,fixed,bytes,hash,control);}
                    }
                    else if(kind.equals("R344_STARTUP_CLOSED_FRAMES")){
                        File original=new File(input);
                        File archives=new File(app.getNoBackupFilesDir(),"r341-startup/closed-frames").getCanonicalFile();
                        File expected=ReportArchiveVerifierCP12.inside(archives,original.getName());
                        if(!expected.getPath().equals(input)
                                ||!expected.getName().matches("(service|research)-"+hash+"[.]frames"))
                            throw new IOException("REPORT_STARTUP_CLOSED_SEGMENT_IDENTITY");
                        byte[] body=StartupArchiveR35.original(expected);
                        if(body.length!=bytes)throw new IOException("REPORT_STARTUP_CLOSED_SEGMENT_SIZE");
                        try(InputStream in=new ByteArrayInputStream(body)){copy(in,fixed,bytes,hash,control);}
                    }
                    else if(kind.equals("FILE")){File file=new File(input);if(!file.getCanonicalFile().equals(file.getAbsoluteFile())||!file.getCanonicalPath().startsWith(app.getFilesDir().getCanonicalPath()+File.separator))throw new IOException("REPORT_ATTACHMENT_SOURCE_PATH");
                        try(SharedLease lease=shared(new File(lock));InputStream in=new FileInputStream(file)){copy(in,fixed,bytes,hash,control);}}
                    else throw new IOException("REPORT_ATTACHMENT_KIND");
                }
                JSONObject ref=new JSONObject();ref.put("logicalName",row.getString("name"));ref.put("sourceKind",row.getString("sourceKind"));ref.put("sourceKey",row.getString("source"));ref.put("sha256",hash);ref.put("bytes",bytes);ref.put("state","FIXED_VERIFIED");String text=ref.toString()+"\n";
                if(text.getBytes(StandardCharsets.UTF_8).length>8192)throw new IOException("REPORT_ATTACHMENT_REF_BOUND");refs.write(text);
                ReportMemberPlanCP12.append(members,row.getString("name"),row.getString("path"),hash,bytes);
                if("R342_STARTUP_FAILURE".equals(row.getString("sourceKind")))attachedStartupBodies++;
                if("R344_STARTUP_CLOSED_FRAMES".equals(row.getString("sourceKind")))attachedStartupSegments++;
            }refs.flush();fd.getFD().sync();
        }
        if(!apkBefore.equals(ReportArchiveCP4.hash(new File(app.getApplicationInfo().sourceDir),control)))throw new IOException("REPORT_APK_CHANGED_DURING_CAPTURE");
        JSONObject startup=source.getJSONObject("startupFailureOriginalsR342");
        if(attachedStartupBodies!=startup.getLong("hashVerified")||attachedStartupSegments!=startup.getLong("verifiedClosedSegments"))
            throw new IOException("REPORT_STARTUP_FIXED_MEMBER_COUNT");
        startup.put("attached",attachedStartupBodies).put("verifiedAndAttached",attachedStartupBodies)
                .put("closedSegmentsAttached",attachedStartupSegments);
        File sourceManifest=new File(job,ReportCoverageR24.SOURCE);ReportJobJournalCP12.writeSourceAtomic(sourceManifest,source.toString());
        ReportMemberPlanCP12.append(members,ReportCoverageR24.ORIGINAL,sourceManifest.getName(),ReportArchiveCP4.hash(sourceManifest,control),sourceManifest.length());
        ReportMemberPlanCP12.append(members,"attachments.jsonl",manifest.getName(),ReportArchiveCP4.hash(manifest,control),manifest.length());
        JSONObject complete=new JSONObject();complete.put("format","CP12_FIXED_INPUT_CLOSURE_V1");complete.put("snapshotSha256",snapshotHash);complete.put("attachmentsSha256",ReportArchiveCP4.hash(manifest,control));complete.put("sourceSha256",ReportArchiveCP4.hash(sourceManifest,control));if(source.has("snapshotPinR344"))complete.put("snapshotPinSha256",source.getJSONObject("snapshotPinR344").getString("sha256"));complete.put("observationSha256",ReportArchiveCP4.hash(observation,control));
        ReportJobJournalCP12.writeAtomic(new File(job,"inputs-complete.json"),complete.toString());
    }

    /** Freeze the derived observations under their own content address. The
     * ledger is private and independently sampled, never a second primary DB. */
    static void attachResearchR35(File job,JSONObject source,Writer plans,JSONObject ledger,
                                   String snapshot,String owner,ReportNativeCP4.Control control)throws Exception{
        ShadowReportR35.check(control);
        byte[] bytes=ledger.toString().getBytes(StandardCharsets.UTF_8);
        if(bytes.length>1048576)throw new IOException("REPORT_SHADOW_PAYLOAD_LIMIT");
        String digest=ReportArchiveCP4.hex(MessageDigest.getInstance("SHA-256").digest(bytes));
        File fixed=ReportArchiveVerifierCP12.inside(job,fixedPath(digest));
        if(!fixed.isFile())try(InputStream in=new ByteArrayInputStream(bytes)){
            copy(in,fixed,bytes.length,digest,control);
        }
        var ref=new JSONObject().put("member",ShadowReportR35.MEMBER).put("bytes",bytes.length)
                .put("sha256",digest).put("snapshot",snapshot).put("database",owner)
                .put("summary",ledger.getJSONObject("summary"));
        ShadowReportR35.reopen(job,ref,snapshot,owner,control);
        descriptor(plans,ShadowReportR35.MEMBER,digest,bytes.length,"SHADOW_OBSERVATION",snapshot,"");
        source.put(ShadowReportR35.KEY,ref);
    }

    /** The snapshot cohort can contain 120 periods of effects. It is a verified attachment in both report profiles. */
    private static void captureRuntimeCohort(Context app, SQLiteDatabase snapshot, File job, String snapshotHash,
            JSONObject source, Writer plans, ReportNativeCP4.Control control) throws Exception {
        RuntimeObservationScopeR341 scope;
        try {
            scope = RuntimeObservationScopeR341.capture(app, RuntimeObservationScopeR341.databaseIdentity(snapshot),
                    snapshotHash, RuntimeObservationScopeR341.SYSTEM);
        } catch (android.database.sqlite.SQLiteException unavailable) {
            source.put("r341SqlObservationScopeState", "RESOURCE_WAIT");
            source.put("versionCalendarStateR35","RESOURCE_WAIT");
            return;
        }
        if(scope.identified()){
            JSONObject versions=VersionWindowR35.capture(snapshot,scope,control);
            byte[] data=versions.toString().getBytes(StandardCharsets.UTF_8);
            String digest=ReportArchiveCP4.hex(MessageDigest.getInstance("SHA-256").digest(data));
            File attachment=ReportArchiveVerifierCP12.inside(job,fixedPath(digest));
            if(!attachment.isFile())try(InputStream in=new ByteArrayInputStream(data)){
                copy(in,attachment,data.length,digest,control);
            }
            JSONObject projection=new JSONObject().put("member",VersionWindowR35.MEMBER)
                    .put("sha256",digest).put("bytes",data.length).put("summary",versions.getJSONObject("summary"));
            VersionWindowR35.reopen(job,projection,snapshotHash,scope.sourceCommit,control);
            descriptor(plans,VersionWindowR35.MEMBER,digest,data.length,"SQL_SNAPSHOT",snapshotHash,"");
            source.put(VersionWindowR35.KEY,projection);
            JSONObject ledger=ShadowReportR35.capture(app,snapshot,scope,control);
            attachResearchR35(job,source,plans,ledger,snapshotHash,scope.databaseIdentity,control);
        }else source.put("versionCalendarStateR35","UNRESOLVED_SNAPSHOT_SCOPE");
        JSONObject cohort = new JSONObject(RuntimeScenarioRecorderR341.exportFixture(snapshot, scope));
        byte[] payload = cohort.toString().getBytes(StandardCharsets.UTF_8);
        String sha256 = ReportArchiveCP4.hex(MessageDigest.getInstance("SHA-256").digest(payload));
        File fixed = ReportArchiveVerifierCP12.inside(job, fixedPath(sha256));
        if (!fixed.isFile()) {
            try (InputStream input = new ByteArrayInputStream(payload)) {
                copy(input, fixed, payload.length, sha256, control);
            }
        }
        descriptor(plans, RUNTIME_COHORT, sha256, payload.length, "SQL_SNAPSHOT", snapshotHash, "");
        source.put("r341SqlObservationScope", new JSONObject(scope.exportEnvelope()));
        source.put("r341RuntimeCohort", new JSONObject().put("member", RUNTIME_COHORT)
                .put("bytes", payload.length).put("sha256", sha256).put("state", cohort.getString("state")));
    }

    static JSONObject captureStartupFailureOriginalsR342(Context app, Writer plans,
            ReportNativeCP4.Control control) throws Exception {
        Set<String> hashes = new LinkedHashSet<>();
        long archived = 0, archiveUnavailable = 0, referencedSegments=0;
        File root = new File(app.getNoBackupFilesDir(), "r341-startup");
        for (String owner : new String[]{"service", "research"}) {
            Set<String> expected = new LinkedHashSet<>(), observed = new LinkedHashSet<>();
            Object frames = StartupStageJournalR341.snapshot(app, owner).get("frames");
            if (frames instanceof List) for (Object row : (List<?>) frames) addStartupOriginal(hashes, expected, (Map<?, ?>) row);
            File[] segments;
            try {
                segments = StartupStageJournalR341.archivedFrames(root, owner);
            } catch (IOException unavailable) {
                referencedSegments+=expected.size();
                archiveUnavailable+=Math.max(1,expected.size());
                continue;
            }
            for (File segment : segments) {
                checkpoint(control);
                String hash = StartupStageJournalR341.archiveHash(segment);
                observed.add(hash);
                List<Map<String, Object>> closed;
                long rawBytes;
                try {
                    byte[] bytes=StartupArchiveR35.original(segment);
                    closed = StartupStageJournalR341.decodeClosedR35(bytes);
                    rawBytes=bytes.length;
                } catch (IOException invalid) {
                    archiveUnavailable++;
                    continue;
                }
                for (Map<?, ?> row : closed) addStartupOriginal(hashes, expected, row);
                descriptor(plans, "startup-closed-" + segment.getName(), hash, rawBytes,
                        "R344_STARTUP_CLOSED_FRAMES", StartupArchiveR35.logical(segment).getCanonicalPath(), "");
                archived++;
            }
            java.util.Set<String> referenced=new java.util.HashSet<>(expected);
            referenced.addAll(observed);
            referencedSegments+=referenced.size();
            expected.removeAll(observed);
            archiveUnavailable += expected.size();
        }
        long attached = 0, missing = 0;
        for (String hash : hashes) {
            checkpoint(control);
            File original;
            try {
                original = StartupStageJournalR341.verifiedFailureOriginal(app, hash);
            } catch (IOException unavailable) {
                missing++;
                continue;
            }
            descriptor(plans, "startup-failure-" + hash + ".json", hash, original.length(), "R342_STARTUP_FAILURE",
                    original.getCanonicalPath(), "");
            attached++;
        }
        return new JSONObject().put("scope", "FILESYSTEM_STARTUP_JOURNAL_OUTSIDE_SQL_WATERMARK")
                .put("referenced", hashes.size()).put("hashVerified", attached).put("attached", 0).put("verifiedAndAttached", 0)
                .put("closedSegmentsReferenced",referencedSegments).put("closedSegmentsAttached",0)
                .put("pending", 0).put("unavailable", missing).put("verifiedClosedSegments", archived)
                .put("closedSegmentsUnavailable", archiveUnavailable);
    }

    private static void addStartupOriginal(Set<String> hashes, Set<String> expected, Map<?, ?> row) {
        Object hash = row.get("failureOriginalSha256");
        if (hash instanceof String) hashes.add((String) hash);
        Object segment = row.get("closedSegmentSha256");
        if (segment instanceof String) expected.add((String) segment);
    }

    /** Exact-snapshot locators, receipts and byte-identical originals; compact mode records unavailable bytes explicitly. */
    private static JSONObject captureFaultOriginalsR335(SQLiteDatabase snapshot,File files,File job,Writer plans,
            ReportNativeCP4.Control control,boolean compact)throws Exception {
        if(!ReportInputsLeaseCP12.currentThreadHoldsInput(files))throw new IOException("REPORT_FAULT_SOURCE_PIN_REQUIRED");
        File metadata=new File(job,"r335-fault-originals.jsonl");long originals=0,bytes=0,verified=0,missing=0,unverified=0,checked=0;
        boolean ready=RuntimeFaultOriginalStoreR335.ready(snapshot);String after="";
        try(FileOutputStream fd=new FileOutputStream(metadata);Writer rows=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(metadata,fd,control),StandardCharsets.UTF_8),8192)){
            // Page only locator metadata. Original bytes stay bounded to one file and
            // receipt/hot presence come from the same immutable snapshot as the locator.
            control.onIndexProgress("故障原件",0);
            while(ready) {
                checkpoint(control);
                try(Cursor c=snapshot.rawQuery("SELECT o.event_id,o.original_hash,o.original_bytes,o.relative_path,o.codec,"
                        +"r.payload_hash,r.operator_version,h.event_id FROM r335_fault_original o "
                        +"LEFT JOIN r31_commit_receipt r ON r.commit_key=o.receipt_key "
                        +"LEFT JOIN r31_runtime_fault h ON h.event_id=o.event_id "
                        +"WHERE o.event_id>? ORDER BY o.event_id LIMIT 128",new String[]{after})) {
                    if(!c.moveToFirst())break;
                    do {
                        checkpoint(control);
                        String event=c.getString(0),hash=c.getString(1),path=c.getString(3);
                        long length=c.getLong(2);
                        after=event;originals++;String state="UNKNOWN";File original=null;
                        try{
                            requireHash(hash);if(length<1||length>FaultOriginalCodecR335.MAX_BYTES||!(RuntimeFaultOriginalStoreR335.DIRECTORY+"/"+hash+".row").equals(path))throw new IOException("REPORT_FAULT_LOCATOR_IDENTITY");
                            bytes=Math.addExact(bytes,length);original=RuntimeFaultOriginalStoreR335.path(files,hash);
                            if(!original.isFile()||original.length()!=length)throw new IOException("REPORT_FAULT_BODY_MISSING_OR_BYTES");
                            if(compact&&checked+length>8*MiB){state="PRESENT_NOT_HASHED_COMPACT_BYTE_BUDGET";unverified++;}
                            else {
                                checked=Math.addExact(checked,length);
                                if(!FaultOriginalCodecR335.CODEC.equals(c.getString(4)) || !hash.equals(c.getString(5))
                                        || !FaultOriginalCodecR335.CODEC.equals(c.getString(6)))throw new IOException("R335_FAULT_LOCATOR_RECEIPT_INTEGRITY");
                                byte[] cold=RuntimeFaultOriginalStoreR335.readFile(files,hash,length);
                                if(!c.isNull(7) && !Arrays.equals(cold,RuntimeFaultOriginalStoreR335.hot(snapshot,event)))
                                    throw new IOException("R335_FAULT_HOT_COLD_IDENTITY_CONFLICT");
                                if(!event.equals(FaultOriginalCodecR335.values(cold).get("event_id")))throw new IOException("R335_FAULT_ORIGINAL_EVENT_ID");
                                state="EXACT_ORIGINAL_HASH_AND_RECEIPT_VERIFIED";
                                verified++;
                            }
                        }catch(IOException invalid){if(!compact)throw invalid;state="UNAVAILABLE:"+invalid.getMessage();missing++;}
                        JSONObject row=new JSONObject().put("eventId",event).put("originalSha256",hash).put("bytes",length).put("relativePath",path).put("codec",FaultOriginalCodecR335.CODEC).put("availability",state).put("bodyIncluded",!compact);
                        rows.write(row.toString());rows.write('\n');
                        if(!compact)descriptor(plans,"r335-fault-original-"+hash+".row",hash,length,"R335_FAULT_ORIGINAL",original.getPath(),"");
                    } while(c.moveToNext());
                }
                control.onIndexProgress("故障原件",originals);
            }
            rows.flush();fd.getFD().sync();
        }
        descriptor(plans,metadata.getName(),ReportArchiveCP4.hash(metadata,control),metadata.length(),"FILE",metadata.getCanonicalPath(),new File(files,"r335-fault-report-metadata.lock").getCanonicalPath());
        return new JSONObject().put("schemaState",ready?"PRESENT":"MISSING_SCHEMA").put("indexedOriginals",originals).put("indexedOriginalBytes",bytes)
            .put("hashAndReceiptVerified",verified).put("unavailable",missing).put("unverifiedByCompactBudget",unverified).put("rawBodiesIncluded",!compact)
            .put("pendingVerification",unverified).put("backgroundAuditR342",new JSONObject(RuntimeFaultOriginalStoreR335.auditObservation(snapshot)))
            .put("metadataMember",metadata.getName()).put("hotQuotaMeaning","HOT_ROWS_ONLY; ALL_ARCHIVED_ORIGINALS_REMAIN_PROTECTED");
    }
    /** Snapshot-keyset metadata is streamed. Compact diagnostics spend at most
     * 8 MiB verifying keep bodies; a missing/hash-invalid original stays explicit.
     * Full raw export goes through the ordinary exact-byte attachment admission
     * and copy/readback path. No keep migration or deletion runs in a report. */
    static JSONObject captureKeepOriginalsR31(SQLiteDatabase snapshot,File files,File job,Writer plans,
            ReportNativeCP4.Control control,boolean compact)throws Exception {
        if(!snapshot.isReadOnly()||snapshot.inTransaction())throw new IOException("REPORT_KEEP_READONLY_SNAPSHOT_REQUIRED");
        if(!ReportInputsLeaseCP12.currentThreadHoldsInput(files))throw new IOException("REPORT_KEEP_INPUT_PIN_REQUIRED");
        checkpoint(control);
        JSONObject result=new JSONObject().put("snapshotBound",true).put("readOnly",true).put("bodiesIncluded",!compact);
        File metadata=new File(job,"r31-keep-originals.jsonl"),root=new File(files.getCanonicalFile(),"r31-keep");
        if(root.exists()&&!root.getCanonicalFile().equals(root.getAbsoluteFile()))throw new IOException("REPORT_KEEP_SOURCE_SYMLINK");
        boolean anyRegistry=hasTable(snapshot,"r31_keep_original")||hasTable(snapshot,"r31_keep_checkpoint");
        boolean registered=com.ethk3.novaonepro.strategyv2.KeepMigrationStoreR31.ready(snapshot);
        if(anyRegistry&&!registered&&!compact)throw new IOException("SCHEMA_PENDING:REPORT_KEEP_REGISTRY_PARTIAL");
        long objects=0,bytes=0,verified=0,unavailable=0,notRun=0,remaining=8L*MiB;
        try(FileOutputStream fd=new FileOutputStream(metadata);Writer out=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(metadata,fd,control),StandardCharsets.UTF_8),8192)) {
            String after="";
            control.onIndexProgress("保留原件",0);
            while(registered) {
                checkpoint(control);
                List<com.ethk3.novaonepro.strategyv2.KeepMigrationStoreR31.ArtifactRef> page=com.ethk3.novaonepro.strategyv2.KeepMigrationStoreR31.snapshotArtifactPage(snapshot,after,64);
                if(page.isEmpty())break;
                for(com.ethk3.novaonepro.strategyv2.KeepMigrationStoreR31.ArtifactRef reference:page) {
                    checkpoint(control);requireHash(reference.hash);if(reference.hash.compareTo(after)<=0)throw new IOException("REPORT_KEEP_KEYSET_NOT_ADVANCING");after=reference.hash;
                    File original=ReportArchiveVerifierCP12.inside(root.getCanonicalFile(),reference.hash+".row");String availability;
                    if(!original.isFile()||original.length()!=reference.bytes)availability="MISSING_OR_SIZE_MISMATCH";
                    else if(compact&&reference.bytes>remaining)availability="NOT_RUN_COMPACT_BYTE_BUDGET";
                    else {String actual=ReportArchiveCP4.hash(original,control);if(compact)remaining-=reference.bytes;availability=reference.hash.equals(actual)?"VERIFIED_BYTES":"CORRUPT_HASH_MISMATCH";}
                    objects++;bytes=Math.addExact(bytes,reference.bytes);
                    if("VERIFIED_BYTES".equals(availability))verified++;else if("NOT_RUN_COMPACT_BYTE_BUDGET".equals(availability))notRun++;else unavailable++;
                    if(!compact){if(!"VERIFIED_BYTES".equals(availability))throw new IOException("REPORT_KEEP_ORIGINAL_UNAVAILABLE");descriptor(plans,"keep-original-"+reference.hash+".row",reference.hash,reference.bytes,"R31_KEEP_ORIGINAL",original.getCanonicalPath(),"");}
                    JSONObject row=new JSONObject().put("sha256",reference.hash).put("bytes",reference.bytes).put("scope",reference.scope).put("availability",availability).put("bodyIncluded",!compact);
                    out.write(row.toString());out.write('\n');
                }
                control.onIndexProgress("保留原件",objects);
            }
            out.flush();fd.getFD().sync();
        }
        descriptor(plans,metadata.getName(),ReportArchiveCP4.hash(metadata,control),metadata.length(),"FILE",metadata.getCanonicalPath(),new File(files,"r31-keep-report-metadata.lock").getCanonicalPath());
        result.put("state",registered?"MEASURED_SNAPSHOT_REGISTRY":anyRegistry?"UNKNOWN_PARTIAL_SCHEMA":"SCHEMA_NOT_PRESENT").put("objects",registered?objects:JSONObject.NULL).put("registeredBytes",registered?bytes:JSONObject.NULL)
                .put("verifiedBodies",verified).put("unavailableBodies",unavailable).put("bodyVerificationNotRun",notRun).put("metadataMember",metadata.getName())
                .put("codec","R31_KEEP_SQLITE_CAS_1").put("evidenceScope","COMPLETE_ORIGINAL_SQLITE_ROW_CAS; COMPACT_OMISSION_IS_NOT_EXPORTED_PAYLOAD");
        return result;
    }
    /** Stream availability evidence, never archived bodies, into compact diagnostics.
     * Exact body export remains the existing full-raw closure above; no duplicated payloads.
     */
    static JSONObject observeR80Archives(SQLiteDatabase snapshot,File files,File report,ReportNativeCP4.Control control)throws Exception {
        return observeR80Archives(snapshot,files,report,control,false);
    }
    static JSONObject observeR80Archives(SQLiteDatabase snapshot,File files,File report,ReportNativeCP4.Control control,boolean compact)throws Exception {
        final long byteBudget=8L*MiB;long[] remaining={byteBudget};
        long pages=0,rows=0,bytes=0,verified=0,unavailable=0,notRun=0;
        boolean present=hasTable(snapshot,"research_evidence_archive_v2");
        try(FileOutputStream fd=new FileOutputStream(report);Writer out=new BufferedWriter(new OutputStreamWriter(ReportIoR31.protect(report,fd,control),StandardCharsets.UTF_8),8192)) {
            if(present)try(Cursor c=snapshot.rawQuery(
                    "SELECT a.archive_id,a.source_table,a.archive_hash,a.relative_path,a.row_count,coalesce(l.n,0) "
                    +"FROM research_evidence_archive_v2 a LEFT JOIN "
                    +"(SELECT archive_id,count(*) AS n FROM research_evidence_locator_v2 GROUP BY archive_id) l ON l.archive_id=a.archive_id "
                    +"WHERE a.archive_id>'' AND a.source_table IN('r80_probe_input','r80_probe_forecast','r80_probe_label','r80_probe_opportunity','research_bound_source_r80','research_bound_input_r80') "
                    +"AND a.state IN('VERIFIED','REFERENCED','PRUNED') ORDER BY a.archive_id",null)) {
                while(c.moveToNext()) {
                    checkpoint(control);
                    String id=c.getString(0),table=c.getString(1),hash=c.getString(2),path=c.getString(3);
                    long rowCount=c.getLong(4),locators=c.getLong(5);
                    pages++;rows=Math.addExact(rows,rowCount);String status;long size=0;
                    if(hash==null||!hash.matches("[0-9a-f]{64}")||!("retention-cas-cp12/"+hash+".scrow").equals(path))status="INVALID_REGISTRY_IDENTITY";
                    else {
                        File original=ReportArchiveVerifierCP12.inside(files.getCanonicalFile(),path);
                        if(!original.isFile())status="MISSING_ARCHIVE";
                        else try(SharedLease lease=shared(new File(original.getParentFile(),hash+".lock"))) {
                            size=original.length();
                            String observedHash=compact?boundedArchiveHashR80(original,remaining,control):ReportArchiveCP4.hash(original,control);
                            status=observedHash==null?"NOT_RUN_COMPACT_BYTE_BUDGET":hash.equals(observedHash)?"VERIFIED_BYTES":"CORRUPT_HASH_MISMATCH";
                        }
                    }
                    bytes=Math.addExact(bytes,size);if(status.equals("VERIFIED_BYTES"))verified++;else if(status.equals("NOT_RUN_COMPACT_BYTE_BUDGET"))notRun++;else unavailable++;
                    JSONObject row=new JSONObject().put("archiveId",id).put("sourceTable",table).put("expectedSha256",hash).put("relativePath",path).put("registeredRows",rowCount).put("auditLocators",locators).put("observedBytes",size).put("availability",status).put("bodyIncludedInCompact",false);
                    out.write(row.toString());out.write('\n');
                    if((pages&127)==0)control.onIndexProgress("研究归档",pages);
                }
            }
            out.flush();fd.getFD().sync();
        }
        return new JSONObject().put("status",present?(unavailable>0?"ARCHIVE_EVIDENCE_UNAVAILABLE":notRun>0?"VERIFICATION_PARTIAL":"VERIFIED_ARCHIVE_AVAILABILITY"):"MISSING_SCHEMA").put("pages",pages).put("registeredRows",rows).put("observedTotalDiskBytes",bytes).put("verifiedPages",verified).put("missingOrCorruptPages",unavailable).put("byteVerificationNotRunPages",notRun).put("byteVerificationMode",compact?"COMPACT_CUMULATIVE_BYTE_BUDGET":"FULL_RAW_ALL_BYTES").put("compactByteVerificationBudget",compact?byteBudget:JSONObject.NULL).put("compactArchiveBytesRead",compact?byteBudget-remaining[0]:JSONObject.NULL).put("metadataMember",report.getName()).put("hotDatabaseBoundIsNotTotalDiskBound",true);
    }
    /** Budget accounts actual reads, including file growth. A skipped/partial hash is never verified. */
    static String boundedArchiveHashR80(File original,long[] remaining,ReportNativeCP4.Control control)throws Exception {
        checkpoint(control);
        // Reserve room to establish EOF. Equality conservatively skips rather than claiming a hash.
        if(remaining[0]<=0||original.length()>=remaining[0])return null;
        MessageDigest digest=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[32768];
        try(InputStream in=new FileInputStream(original)) {
            while(remaining[0]>0) {
                checkpoint(control);int n=in.read(buffer,0,(int)Math.min(buffer.length,remaining[0]));
                if(n<0)return ReportArchiveCP4.hex(digest.digest());
                if(n>0){remaining[0]-=n;digest.update(buffer,0,n);}
            }
        }
        return null;
    }
    private static void bundle(Context app,String hash,Writer out,ReportNativeCP4.Control control)throws Exception {
        File root=new File(app.getFilesDir(),"model-bundles-r929").getCanonicalFile(),directory=ReportArchiveVerifierCP12.inside(root,hash),lock=new File(root,hash+".lock");
        try(SharedLease lease=shared(lock)) {
            File manifest=ReportArchiveVerifierCP12.inside(directory,"manifest.json");String body=readBounded(manifest,65536);
            ModelBundleManagerR929.BundleManifest parsed=ModelBundleManagerR929.parse(body);if(!hash.equals(parsed.bundleHash))throw new IOException("REPORT_BUNDLE_IDENTITY");
            descriptorFile(out,manifest,lock,control);
            File signature=ReportArchiveVerifierCP12.inside(directory,"signature.bin");if(signature.length()<1||signature.length()>8192)throw new IOException("REPORT_SIGNATURE_BOUND");descriptorFile(out,signature,lock,control);
            File key=ReportArchiveVerifierCP12.inside(app.getFilesDir().getCanonicalFile(),"trusted-model-key-r932.der");if(key.length()<1||key.length()>8192)throw new IOException("REPORT_PUBLIC_KEY_BOUND");descriptorFile(out,key,lock,control);
            byte[] signatureBytes=readBytes(signature,8192),keyBytes=readBytes(key,8192);ModelBundleManagerR929.verifySignature(parsed,signatureBytes,ModelBundleRuntimeR932.decodeKey(keyBytes));
            for(ModelBundleManagerR929.ArtifactEntry artifact:parsed.artifacts){checkpoint(control);File file=ReportArchiveVerifierCP12.inside(directory,artifact.path);
                if(!file.isFile()||file.length()!=artifact.size||!artifact.sha256.equals(ReportArchiveCP4.hash(file,control)))throw new IOException("REPORT_MODEL_ARTIFACT_CHANGED");
                descriptor(out,"artifact-"+artifact.sha256+".bin",artifact.sha256,artifact.size,"FILE",file.getPath(),lock.getPath());}
        }
    }
    private static void descriptorFile(Writer out,File file,File lock,ReportNativeCP4.Control control)throws Exception {String hash=ReportArchiveCP4.hash(file,control);descriptor(out,"artifact-"+hash+".bin",hash,file.length(),"FILE",file.getCanonicalPath(),lock.getCanonicalPath());}
    private static void descriptor(Writer out,String name,String hash,long bytes,String kind,String source,String lock)throws Exception {requireHash(hash);if(bytes<0)throw new IOException("REPORT_ATTACHMENT_BYTES");JSONObject o=new JSONObject();o.put("name",name);o.put("path",fixedPath(hash));o.put("sha256",hash);o.put("bytes",bytes);o.put("sourceKind",kind);o.put("source",source);o.put("lock",lock);String line=o.toString()+"\n";if(line.getBytes(StandardCharsets.UTF_8).length>8192)throw new IOException("REPORT_ATTACHMENT_BOUND");out.write(line);}
    private static String state(SQLiteDatabase copy,String key)throws IOException {try(Cursor c=copy.rawQuery("SELECT length(CAST(state_value AS BLOB)) FROM app_state WHERE state_key=?",new String[]{key})){if(!c.moveToFirst())return "";if(c.isNull(0)||c.getLong(0)>128)throw new IOException("REPORT_BUNDLE_STATE_BOUND");}try(Cursor c=copy.rawQuery("SELECT state_value FROM app_state WHERE state_key=?",new String[]{key})){if(!c.moveToFirst())throw new IOException("REPORT_SNAPSHOT_STATE_DISAPPEARED");return c.isNull(0)?"":c.getString(0);}}
    private static void copy(InputStream input,File fixed,long expectedBytes,String expectedSha,ReportNativeCP4.Control control)throws Exception {
        File parent=fixed.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("REPORT_ATTACHMENT_BUCKET");File partial=new File(fixed.getPath()+".partial");if(partial.exists()&&!partial.delete())throw new IOException("REPORT_ATTACHMENT_PARTIAL_REMOVE");if(!partial.createNewFile())throw new IOException("REPORT_ATTACHMENT_PARTIAL_EXISTS");
        MessageDigest digest=MessageDigest.getInstance("SHA-256");long size=0;try(FileOutputStream fd=new FileOutputStream(partial);OutputStream out=ReportIoR31.protect(partial,fd,control)){byte[] buffer=new byte[32768];int n;while((n=input.read(buffer))!=-1){checkpoint(control);if(n>expectedBytes-size)throw new IOException("REPORT_ATTACHMENT_OVERSIZE");out.write(buffer,0,n);digest.update(buffer,0,n);size+=n;}out.flush();fd.getFD().sync();}
        if(size!=expectedBytes||!expectedSha.equals(ReportArchiveCP4.hex(digest.digest())))throw new IOException("REPORT_ATTACHMENT_COPY_HASH");if(!partial.renameTo(fixed))throw new IOException("REPORT_ATTACHMENT_RENAME");
    }
    private static final class SharedLease implements Closeable {final File path;final RandomAccessFile file;final FileLock lease;SharedLease(File path,RandomAccessFile file,FileLock lease){this.path=path;this.file=file;this.lease=lease;}public void close()throws IOException{try{lease.release();}finally{file.close();}}}
    private static SharedLease shared(File path)throws IOException {if(!path.getCanonicalFile().equals(path.getAbsoluteFile()))throw new IOException("REPORT_ATTACHMENT_LOCK_PATH");RandomAccessFile file=new RandomAccessFile(path,"rw");FileLock lease=null;try{lease=file.getChannel().tryLock(0,Long.MAX_VALUE,true);if(lease==null)throw new IOException("REPORT_ATTACHMENT_LEASE_BUSY");return new SharedLease(path,file,lease);}catch(IOException|RuntimeException|Error error){if(lease!=null)lease.release();file.close();throw error;}}
    private static byte[] readBytes(File file,int maximum)throws IOException {if(!file.isFile()||file.length()>maximum)throw new IOException("REPORT_SMALL_FILE_BOUND");try(InputStream input=new FileInputStream(file)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;while((n=input.read(buffer))!=-1){if(n>maximum-out.size())throw new IOException("REPORT_SMALL_FILE_BOUND");out.write(buffer,0,n);}return out.toByteArray();}}
    private static String readBounded(File file,int maximum)throws IOException{return new String(readBytes(file,maximum),StandardCharsets.UTF_8);}
    private static void requireHash(String hash)throws IOException{if(hash==null||!hash.matches("[0-9a-f]{64}"))throw new IOException("REPORT_ATTACHMENT_HASH");}
    private static void checkpoint(ReportNativeCP4.Control control)throws IOException{if(Thread.currentThread().isInterrupted()||!control.shouldContinue())throw new InterruptedIOException("REPORT_CANCELLED");}
    public static long failedCheckCount(List<File> catalog)throws Exception {long failed=0;for(File page:catalog){try(ReportArchiveVerifierCP12.LineReader input=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(page),131072)){byte[] line;while((line=input.next())!=null){JSONObject row=new JSONObject(new String(line,StandardCharsets.UTF_8));if("check_result".equals(row.optString("kind"))&&"FAIL".equals(row.optString("state")))failed++;}}}return failed;}

    static void trainingFiles(Context app,SQLiteDatabase snapshot,Writer out,Writer inventory,ReportNativeCP4.Control control,String table,String hashColumn,String suffix,String prefix)throws Exception {
        if (!hasTable(snapshot,table)) {
            inventory.write(new JSONObject().put("table",table).put("state","MISSING_SCHEMA").toString()+"\n");
            return;
        }
        File root=new File(app.getFilesDir(),"research-input-v2").getCanonicalFile();String last="";
        while(true){checkpoint(control);String hash,relative;long bytes;
            try(Cursor row=snapshot.rawQuery("SELECT "+hashColumn+",relative_path,byte_count FROM "+table+" WHERE "+hashColumn+">? ORDER BY "+hashColumn+" LIMIT 1",new String[]{last})){
                if(!row.moveToFirst())break;hash=row.getString(0);relative=row.getString(1);bytes=row.getLong(2);
            }last=hash;requireHash(hash);if(!relative.equals(hash+suffix)||bytes<1||bytes>8*MiB)throw new IOException("REPORT_TRAINING_CAS_IDENTITY");
            File file=ReportArchiveVerifierCP12.inside(root,relative),lock=ReportArchiveVerifierCP12.inside(root,"publication.lock");
            JSONObject item=new JSONObject().put("table",table).put("member",prefix+relative)
                    .put("sha256",hash).put("bytes",bytes);
            if (!file.exists()) {
                inventory.write(item.put("state","MISSING_ORIGINAL").toString()+"\n");
                continue;
            }
            try(com.ethk3.novaonepro.r952.TrainingCasCP12.LockedFile lease=com.ethk3.novaonepro.r952.TrainingCasCP12.open(root,hash,suffix)){checkpoint(control);if(lease.bytes!=bytes||!lease.file.equals(file))throw new IOException("REPORT_TRAINING_CAS_MISSING_OR_CHANGED");descriptor(out,prefix+hash+suffix,hash,bytes,"TRAINING",file.getPath(),lock.getPath());}
            inventory.write(item.put("state","VERIFIED_BYTES").toString()+"\n");
        }
    }
    private static byte[] registryAssetR35(Context app,String name,int length,
            ReportNativeCP4.Control control)throws IOException {
        byte[] data=new byte[length];
        try(InputStream in=app.getAssets().open(name)){
            int offset=0;
            while(offset<length){
                checkpoint(control);
                int n=in.read(data,offset,Math.min(16384,length-offset));
                if(n<1)return null;
                offset+=n;
            }
            if(in.read()!=-1)return null;
        }catch(FileNotFoundException absent){
            return null;
        }
        return data;
    }

    // Freeze the same two originals for compact and full archives. Do not publish
    // half a pair when an old development build lacks the other source.
    static void captureRequirementsR35(Context app,Writer out,ReportNativeCP4.Control control,
            JSONObject assets,JSONObject source)throws Exception {
        checkpoint(control);
        byte[] trace=registryAssetR35(app,RequirementRegistryR35.TRACE,RequirementRegistryR35.TRACE_BYTES,control);
        byte[] cards=registryAssetR35(app,RequirementRegistryR35.CARDS,RequirementRegistryR35.CARDS_BYTES,control);
        if(trace==null||cards==null)return;
        String measured;
        try { measured=RequirementRegistryR35.measure(trace,cards); }
        catch(IllegalArgumentException invalid){ return; }
        checkpoint(control);
        for(String name:new String[]{RequirementRegistryR35.TRACE,RequirementRegistryR35.CARDS}){
            byte[] body=RequirementRegistryR35.TRACE.equals(name)?trace:cards;
            String hash=com.ethk3.novaonepro.strategyv2.StatsR27.sha256(body);
            String member="construction-r26-"+hash+".json";
            descriptor(out,member,hash,body.length,"ASSET",name,"");
            assets.put(name,new JSONObject().put("sha256",hash).put("bytes",body.length).put("member",member));
        }
        source.put(RequirementRegistryR35.KEY,measured);
    }

    private static void captureAsset(Context app,Writer out,ReportNativeCP4.Control control,JSONObject assets,String asset,String prefix,String suffix)throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");long bytes=0;try(InputStream in=app.getAssets().open(asset)){byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1){checkpoint(control);digest.update(buffer,0,n);bytes=Math.addExact(bytes,n);}}
        String hash=ReportArchiveCP4.hex(digest.digest()),member=prefix+hash+suffix;descriptor(out,member,hash,bytes,"ASSET",asset,"");JSONObject ref=new JSONObject();ref.put("member",member);ref.put("sha256",hash);ref.put("bytes",bytes);assets.put(asset,ref);
    }
    /** Recovery can reuse an immutable snapshot only if every fixed external member is durably bound and present. */
    private static boolean validPin(File job,String expected,ReportNativeCP4.Control control)throws Exception {
        File pin=ReportArchiveVerifierCP12.inside(job,"snapshot-pin-r344.json");
        return pin.isFile() && pin.length()<=8192 && expected.equals(ReportArchiveCP4.hash(pin,control));
    }

    private static void appendPin(File job,Writer members,String expected,ReportNativeCP4.Control control)throws Exception {
        if (!validPin(job,expected,control)) throw new IOException("REPORT_SNAPSHOT_PIN_CHANGED");
        File pin=ReportArchiveVerifierCP12.inside(job,"snapshot-pin-r344.json");
        ReportMemberPlanCP12.append(members,pin.getName(),pin.getName(),expected,pin.length());
    }

    public static boolean isComplete(File job,String snapshotSha,ReportNativeCP4.Control control)throws Exception {
        File marker=new File(job,"inputs-complete.json");if(!marker.isFile())return false;JSONObject complete=new JSONObject(ReportJobJournalCP12.readAtomic(marker,4096));
        if(!complete.getString("format").equals("CP12_FIXED_INPUT_CLOSURE_V1")||!complete.getString("snapshotSha256").equals(snapshotSha))return false;
        if(complete.has("snapshotPinSha256") && !validPin(job,complete.getString("snapshotPinSha256"),control))return false;
        for(String[] pair:new String[][]{{"attachments.jsonl","attachmentsSha256"},{"source-manifest.json","sourceSha256"},{"runtime-observation.json","observationSha256"}}){File file=ReportArchiveVerifierCP12.inside(job,pair[0]);if(!file.isFile()||!complete.getString(pair[1]).equals(ReportArchiveCP4.hash(file,control)))return false;}
        try(ReportArchiveVerifierCP12.LineReader rows=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(new File(job,"attachments.jsonl")),8192)){byte[] line;while((line=rows.next())!=null){checkpoint(control);JSONObject ref=new JSONObject(new String(line,StandardCharsets.UTF_8));String hash=ref.getString("sha256");requireHash(hash);File file=ReportArchiveVerifierCP12.inside(job,fixedPath(hash));if(!file.isFile()||file.length()!=ref.getLong("bytes")||!hash.equals(ReportArchiveCP4.hash(file,control)))return false;}}
        return true;
    }
    /** Reuses verified fixed members, without reopening a live CAS file after a crash. */
    public static void appendComplete(File job,Writer members,ReportNativeCP4.Control control)throws Exception {
        JSONObject closure=new JSONObject(ReportJobJournalCP12.readAtomic(new File(job,"inputs-complete.json"),4096));
        if (closure.has("snapshotPinSha256")) appendPin(job,members,closure.getString("snapshotPinSha256"),control);
        try(ReportArchiveVerifierCP12.LineReader rows=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(new File(job,"attachments.jsonl")),8192)){byte[] line;while((line=rows.next())!=null){JSONObject ref=new JSONObject(new String(line,StandardCharsets.UTF_8));String hash=ref.getString("sha256");ReportMemberPlanCP12.append(members,ref.getString("logicalName"),fixedPath(hash),hash,ref.getLong("bytes"));}}
        for(String file:new String[]{"attachments.jsonl","source-manifest.json","runtime-observation.json"}){File fixed=ReportArchiveVerifierCP12.inside(job,file);String member=ReportCoverageR24.SOURCE.equals(file)?ReportCoverageR24.ORIGINAL:file;
            ReportMemberPlanCP12.append(members,member,file,ReportArchiveCP4.hash(fixed,control),fixed.length());}
    }

    private static boolean hasTable(SQLiteDatabase snapshot,String table) {
        try(Cursor c=snapshot.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{table})){return c.moveToFirst();}
    }

    static String fixedPath(String hash){return "attachments/"+hash.substring(0,2)+"/"+hash.substring(2,4)+"/"+hash+".fixed";}
}
