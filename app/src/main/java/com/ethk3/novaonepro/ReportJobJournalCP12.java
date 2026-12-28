package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.OwnerFramesR35;

import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.channels.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** The file lock owns this journal. It grants no business database write authority. */
public final class ReportJobJournalCP12 implements Closeable {
    public enum Stage { CLAIMED,BACKUP,SNAPSHOT_DURABLE,INDEXING,INDEX_DURABLE,COMPRESSING,VERIFYING,READY_TO_SHARE,RETENTION_ENCODING,RETENTION_RECEIPT_DURABLE,RETENTION_READY,PAUSED,FAILED,CANCELLED }
    public enum Recovery { BACKUP,REBUILD_INDEX,RECOMPRESS,VERIFY_AND_PUBLISH,READ_PUBLISHED,WAIT_FOR_KICK,TERMINAL }
    public static final int MAX_JSON=65536,MAX_FULL_OBSERVATIONS_R31=24;
    private static final java.util.concurrent.locks.ReentrantLock CANCEL_COMMANDS_LOCK=new java.util.concurrent.locks.ReentrantLock(true);
    private static final long CANCEL_READ_LOCK_MS_R334=100L,CANCEL_WRITE_LOCK_MS_R334=2000L;
    /** No command was read, changed or acknowledged when acquisition reaches this limit. */
    static final class CancellationLockBusyR334 extends IOException {
        final String operation,layer;final long waitedNanos;
        CancellationLockBusyR334(boolean readOnly,String layer,long waitedNanos){
            super("REPORT_CANCEL_COMMAND_LOCK_BUSY|"+(readOnly?"READ":"WRITE")+"|"+layer);
            this.operation=readOnly?"READ":"WRITE";this.layer=layer;this.waitedNanos=Math.max(0L,waitedNanos);
        }
    }
    private interface CancelWork<T>{T run()throws Exception;}
    /** Independent durable commands: cancelling one task cannot overwrite another task's command. */
    public static void requestCancellation(File root,String id)throws Exception {
        long requestedNanosR30=System.nanoTime();
        hash(id);withCancellationLock(root,false,()->{
            File job=ReportArchiveVerifierCP12.inside(root,"jobs/"+id+"/job.json");
            if(job.exists()) {
                if(!id.equals(Job.parse(readAtomic(job,MAX_JSON)).jobId))throw new IOException("REPORT_CANCEL_IDENTITY");
            } else {
                File request=ReportArchiveVerifierCP12.inside(root,"requests/"+id+".json");
                if(!request.exists())throw new IOException("REPORT_CANCEL_TASK_MISSING");
                JSONObject row=new JSONObject(readAtomic(request,MAX_JSON));
                if(!id.equals(row.getString("requestId"))||!"SAF_TRANSFER".equals(row.getString("mode")))throw new IOException("REPORT_CANCEL_IDENTITY");
            }
            File directory=ReportArchiveVerifierCP12.inside(root,"cancel-commands");
            if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("REPORT_CANCEL_DIRECTORY");
            File[] commands=DirectoryCursorR31.children(directory,1024);
            File destination=ReportArchiveVerifierCP12.inside(root,"cancel-commands/"+id+".json");
            if(!destination.exists()&&commands.length>=1024)throw new IOException("REPORT_CANCEL_COMMAND_LIMIT");
            JSONObject command=new JSONObject();command.put("jobId",id);command.put("cancel",true);command.put("createdWallMs",System.currentTimeMillis());
            ReportTaskControlR69.stampCancellationR30(command,destination,requestedNanosR30);
            writeAtomic(destination,command.toString());return null;
        });
    }
    public static boolean isCancellationRequested(File root,String id)throws Exception {
        hash(id);return withCancellationLock(root,true,()->{
            File command=ReportArchiveVerifierCP12.inside(root,"cancel-commands/"+id+".json");
            if(command.exists()) {
                try{JSONObject row=new JSONObject(readAtomic(command,4096));
                    if(!id.equals(row.getString("jobId"))||!row.getBoolean("cancel"))throw new IOException("REPORT_CANCEL_IDENTITY");
                }catch(org.json.JSONException malformed){throw new IOException("REPORT_CANCEL_FORMAT",malformed);}
                return true;
            }
            // Preserve commands written by releases that used the original single-command file.
            File legacy=ReportArchiveVerifierCP12.inside(root,"cancel.json");if(!legacy.exists())return false;
            JSONObject row=new JSONObject(readAtomic(legacy,4096));return id.equals(row.optString("jobId"))&&row.optBoolean("cancel");
        });
    }
    public static void removeCancellation(File root,String id)throws Exception {
        hash(id);withCancellationLock(root,false,()->{File command=ReportArchiveVerifierCP12.inside(root,"cancel-commands/"+id+".json");
            if(command.exists())new AtomicFile(command).delete();if(command.exists())throw new IOException("REPORT_CANCEL_CLEANUP");return null;});
    }
    /** One budget covers both lock acquisitions. Filesystem I/O and durable callback work are measured separately. */
    private static <T>T withCancellationLock(File root,boolean readOnly,CancelWork<T> work)throws Exception {
        final long started=System.nanoTime();
        final long budget=java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(readOnly?CANCEL_READ_LOCK_MS_R334:CANCEL_WRITE_LOCK_MS_R334);
        boolean entered=false;
        try {
            try {entered=CANCEL_COMMANDS_LOCK.tryLock(budget,java.util.concurrent.TimeUnit.NANOSECONDS);}
            catch(InterruptedException interrupted){Thread.currentThread().interrupt();InterruptedIOException failure=new InterruptedIOException("REPORT_CANCEL_COMMAND_LOCK_INTERRUPTED");failure.initCause(interrupted);throw failure;}
            if(!entered)throw new CancellationLockBusyR334(readOnly,"JVM",System.nanoTime()-started);
            if(!root.isDirectory())throw new IOException("REPORT_CANCEL_ROOT");
            try(RandomAccessFile io=new RandomAccessFile(ReportArchiveVerifierCP12.inside(root,"cancel-command.lock"),"rw")) {
                FileLock lease=null;
                while(lease==null) {
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("REPORT_CANCEL_COMMAND_LOCK_INTERRUPTED");
                    try {lease=io.getChannel().tryLock();}catch(OverlappingFileLockException busy){/* The other channel still owns the file. */}
                    if(lease!=null)break;
                    long remaining=budget-(System.nanoTime()-started);
                    if(remaining<=0)throw new CancellationLockBusyR334(readOnly,"FILE",System.nanoTime()-started);
                    java.util.concurrent.locks.LockSupport.parkNanos(Math.min(remaining,java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(2L)));
                }
                // try-with-resources preserves the original callback failure if release also fails.
                try(FileLock ownedLease=lease){return work.run();}
            }
        } finally {if(entered)CANCEL_COMMANDS_LOCK.unlock();}
    }
    public static final class Job {
        public final String jobId,requestId,releaseHash,mode;
        public String reportSourcePreparation="";
        public String stage="CLAIMED",resumeStage="BACKUP",lastReason="",snapshotSha="",publishedDir="",manifestSha="";
        public String snapshotQuickCheckSha="";
        public String failureDetailR32="",failurePhaseR32="",recoveryPublicationR32="",recoveryFailureR32="";
        public long revision,attempt,createdWallMs,updatedWallMs,snapshotWallMs,snapshotBytes,temporaryReservationBytes,publishedQuotaBytes;
        public int compressionAttempt,preemptions,failureAttempts;
        // failureAttempts counts functional failures only. Resource waits have their own durable state.
        public ReportResourceWaitR335.State resourceWaitR335=ReportResourceWaitR335.State.empty();
        public boolean evidenceComplete,checksComplete,allChecksPassed;
        public long acknowledgedRevision=-1L;
        public String semanticVerificationR31="LEGACY_NO_SEMANTIC_RECEIPT";
        public Job(String id,String request,String release,String mode,long now) {
            hash(id);hash(request);hash(release);if(!"FULL_REPORT".equals(mode)&&!"RETENTION_PAGE".equals(mode))throw new IllegalArgumentException("REPORT_MODE");
            jobId=id;requestId=request;releaseHash=release;this.mode=mode;createdWallMs=updatedWallMs=now;
        }
        JSONObject json()throws Exception {
            JSONObject o=new JSONObject();o.put("revision_name","REPORT_JOB_CP12_1");o.put("jobId",jobId);o.put("requestId",requestId);o.put("releaseHash",releaseHash);o.put("mode",mode);
            o.put("reportSourcePreparation",reportSourcePreparation);
            o.put("stage",stage);o.put("resumeStage",resumeStage);o.put("lastReason",lastReason);o.put("snapshotSha",snapshotSha);o.put("publishedDir",publishedDir);o.put("manifestSha",manifestSha);
            o.put("revision",revision);o.put("attempt",attempt);o.put("createdWallMs",createdWallMs);o.put("updatedWallMs",updatedWallMs);o.put("snapshotWallMs",snapshotWallMs);o.put("snapshotBytes",snapshotBytes);
            if(snapshotSha.equals(snapshotQuickCheckSha)&&!snapshotQuickCheckSha.isEmpty())
                o.put("snapshotQuickCheckSha",snapshotQuickCheckSha);
            o.put("waitReasonR335",resourceWaitR335.reason).put("dependencyFingerprintR335",resourceWaitR335.fingerprint)
                .put("retryBootR335",resourceWaitR335.boot).put("resourceWaitSinceWallMsR335",resourceWaitR335.sinceWallMs)
                .put("nextRetryElapsedMsR335",resourceWaitR335.nextElapsedMs).put("waitAttemptR335",resourceWaitR335.attempt);
            o.put("temporaryReservationBytes",temporaryReservationBytes);o.put("publishedQuotaBytes",publishedQuotaBytes);o.put("compressionAttempt",compressionAttempt);o.put("preemptions",preemptions);o.put("failureAttempts",failureAttempts);
            o.put("evidenceComplete",evidenceComplete);o.put("checksComplete",checksComplete);o.put("allChecksPassed",allChecksPassed);o.put("acknowledgedRevision",acknowledgedRevision);o.put("semanticVerificationR31",semanticVerificationR31);appendFailureR32(o,this);return o;
        }
        public static Job parse(String json)throws Exception {
          try {
            JSONObject o=new JSONObject(json);if(!"REPORT_JOB_CP12_1".equals(o.getString("revision_name")))throw new IOException("REPORT_JOB_REVISION");
            Job j=new Job(o.getString("jobId"),o.getString("requestId"),o.getString("releaseHash"),o.getString("mode"),o.getLong("createdWallMs"));
            j.stage=o.getString("stage");j.resumeStage=o.getString("resumeStage");Stage.valueOf(j.stage);Stage.valueOf(j.resumeStage);
            j.reportSourcePreparation=o.optString("reportSourcePreparation","");
            j.lastReason=o.getString("lastReason");j.snapshotSha=o.getString("snapshotSha");j.publishedDir=o.getString("publishedDir");j.manifestSha=o.getString("manifestSha");
            String verifiedSnapshot=o.optString("snapshotQuickCheckSha","");
            if(verifiedSnapshot.equals(j.snapshotSha))j.snapshotQuickCheckSha=verifiedSnapshot;
            if(j.lastReason.length()>512||(!j.snapshotSha.isEmpty()&&!j.snapshotSha.matches("[0-9a-f]{64}"))||(!j.manifestSha.isEmpty()&&!j.manifestSha.matches("[0-9a-f]{64}"))
               ||(!j.publishedDir.isEmpty()&&!j.publishedDir.matches("archive-[0-9]{1,9}")))throw new IOException("REPORT_JOB_FIELD");
            j.revision=o.getLong("revision");j.attempt=o.getLong("attempt");j.updatedWallMs=o.getLong("updatedWallMs");j.snapshotWallMs=o.getLong("snapshotWallMs");j.snapshotBytes=o.getLong("snapshotBytes");
            j.temporaryReservationBytes=o.getLong("temporaryReservationBytes");j.publishedQuotaBytes=o.getLong("publishedQuotaBytes");j.compressionAttempt=o.getInt("compressionAttempt");j.preemptions=o.getInt("preemptions");j.failureAttempts=o.optInt("failureAttempts",0);
            j.resourceWaitR335=new ReportResourceWaitR335.State(o.optString("waitReasonR335",""),
                o.optString("dependencyFingerprintR335",""),o.optString("retryBootR335",""),
                o.optLong("resourceWaitSinceWallMsR335",0L),o.optLong("nextRetryElapsedMsR335",0L),o.optInt("waitAttemptR335",0));
            j.evidenceComplete=o.getBoolean("evidenceComplete");j.checksComplete=o.getBoolean("checksComplete");j.allChecksPassed=o.getBoolean("allChecksPassed");
            j.acknowledgedRevision=o.optLong("acknowledgedRevision",-1L);
            j.semanticVerificationR31=o.optString("semanticVerificationR31","LEGACY_NO_SEMANTIC_RECEIPT");
            j.failureDetailR32=o.optString("failureDetailR32","");j.failurePhaseR32=o.optString("failurePhaseR32","");j.recoveryPublicationR32=o.optString("recoveryPublicationR32","");j.recoveryFailureR32=o.optString("recoveryFailureR32","");
            if(ReportIoR31.utf8Bytes(j.failureDetailR32)>3072||j.failurePhaseR32.length()>80||ReportIoR31.utf8Bytes(j.recoveryFailureR32)>512||!Arrays.asList("","PENDING","READY","FAILED").contains(j.recoveryPublicationR32))throw new IOException("REPORT_FAILURE_RECEIPT_BOUND");
            if(!java.util.Arrays.asList("LEGACY_NO_SEMANTIC_RECEIPT","REQUIRES_ZIP_READBACK","ZIP_READBACK_VERIFIED").contains(j.semanticVerificationR31))throw new IOException("REPORT_JOB_SEMANTIC_STATE");
            if(j.revision<0||j.attempt<0||j.compressionAttempt<0||j.preemptions<0||j.failureAttempts<0||j.snapshotBytes<0||j.temporaryReservationBytes<0||j.publishedQuotaBytes<0)throw new IOException("REPORT_JOB_RANGE");
            return j;
          } catch(IllegalArgumentException malformed) {
            // Journal identities and enum names are persisted input. A damaged
            // unrelated entry must not hide another valid immutable report.
            throw new IOException("REPORT_JOB_FORMAT",malformed);
          }
        }
    }
    // On Linux, closing *any* descriptor for this inode can drop the process's
    // record lock. Reject local contenders before opening job.lock, including
    // while an earlier owner is still closing its descriptor.
    private static final Set<File> LOCAL_CLAIMS=Collections.synchronizedSet(new HashSet<>());
    private final File root;private final RandomAccessFile lock;private final FileLock lease;
    private volatile boolean closed;
    private ReportJobJournalCP12(File root,RandomAccessFile lock,FileLock lease){this.root=root;this.lock=lock;this.lease=lease;}
    public static ReportJobJournalCP12 tryClaim(File files)throws IOException {
        File root=ReportDirectoriesCP12.root(files);
        if(!root.getAbsoluteFile().equals(root.getCanonicalFile()))throw new IOException("REPORT_ROOT_SYMLINK");
        if(!LOCAL_CLAIMS.add(root))return null;
        RandomAccessFile lock=null;
        boolean transferred=false;
        try{
            lock=new RandomAccessFile(new File(root,"job.lock"),"rw");
            FileLock lease;
            try{lease=lock.getChannel().tryLock();}
            catch(OverlappingFileLockException busy){return null;}
            if(lease==null)return null;
            ReportJobJournalCP12 journal=new ReportJobJournalCP12(root,lock,lease);
            transferred=true;
            return journal;
        }finally{
            if(!transferred){
                try{if(lock!=null)lock.close();}
                finally{LOCAL_CLAIMS.remove(root);}
            }
        }
    }
    public File root(){return root;}
    public void assertOwned()throws IOException {check();}
    // The service has one writer and may own either kind of job.  A retention
    // page (including a paused or completed one) is never the user's ZIP.
    // Before R24 both identities lived in the same locator.
    static final String OWNER_R24="owner-job-r24.json";
    static final String EXPORT_R24="current-job.json";

    private static boolean hasPointer(File file){
        return file.exists()||new File(file.getPath()+".bak").exists();
    }

    private static void removePointer(File file)throws IOException{
        new AtomicFile(file).delete();
        if(hasPointer(file))throw new IOException("REPORT_CURRENT_POINTER_DELETE");
    }

    private static void forgetIfNamed(File file,String id)throws Exception{
        if(hasPointer(file)&&id.equals(new JSONObject(readAtomic(file,4096)).getString("jobId")))
            removePointer(file);
    }

    public void forgetCurrent(String id)throws Exception {
        check();hash(id);
        // Remove the secondary entry first. An interrupted forget must not
        // promote another job or leave a live id pointing at a deleted journal.
        forgetIfNamed(new File(root,EXPORT_R24),id);
        forgetIfNamed(new File(root,OWNER_R24),id);
    }

    private static JSONObject pointer(Job job)throws Exception{
        return new JSONObject().put("jobId",job.jobId).put("requestId",job.requestId);
    }

    private void select(Job job)throws Exception{
        check();
        String body=pointer(job).toString();
        // Commit scheduling first. The queue is only released by the caller
        // after this returns. A restart between renames repairs the mirror.
        writeAtomic(new File(root,OWNER_R24),body);
        if("FULL_REPORT".equals(job.mode))writeAtomic(new File(root,EXPORT_R24),body);
    }

    private void preserveMalformed(File file,String original,Exception cause)throws Exception{
        String quarantine=StorageBudgetR31.sha((original+"|"+UUID.randomUUID()).getBytes(StandardCharsets.UTF_8));
        writeAtomic(new File(root,"quarantine/"+quarantine+".json"),new JSONObject().put("originalPointer",original)
                .put("name",file.getName()).put("reason",boundedFailureR32(cause,384)).toString());
        removePointer(file);
        android.util.Log.w("ReportJournalCP12","Orphan locator quarantined; original job preserved",cause);
    }

    private void repairExport(Job owner)throws Exception{
        File file=new File(root,EXPORT_R24);
        if("FULL_REPORT".equals(owner.mode)){
            String body=pointer(owner).toString();
            if(!hasPointer(file)||!body.equals(readAtomic(file,4096)))writeAtomic(file,body);
            return;
        }
        // New retention owners leave an existing export untouched. On a
        // pre-R24 database the old entry can instead be a retention journal.
        if(!hasPointer(file))return;
        String original=readAtomic(file,4096);
        try {
            JSONObject prior=new JSONObject(original);
            String id=prior.getString("jobId");hash(id);
            String request=prior.getString("requestId");hash(request);
            if(!id.equals(owner.jobId))return;
            if(!owner.requestId.equals(request))throw new IOException("REPORT_RECOVERY_IDENTITY");
        } catch(Exception malformed) {
            preserveMalformed(file,original,malformed);
            return;
        }
        Job full=latestFullReport(root);
        if(full==null)removePointer(file);
        else writeAtomic(file,pointer(full).toString());
    }

    public File directory(Job j)throws IOException {check();File directory=ReportArchiveVerifierCP12.inside(root,"jobs/"+j.jobId);
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("REPORT_JOB_CREATE");return directory;}
    public Job current()throws Exception {
        check();
        File worker=new File(root,OWNER_R24);
        boolean inherited=!hasPointer(worker);
        File current=inherited?new File(root,EXPORT_R24):worker;
        if(!hasPointer(current))return null;
        String original=readAtomic(current,4096);
        Job job;
        try {
            JSONObject pointer=new JSONObject(original);String id=pointer.getString("jobId");hash(id);
            job=Job.parse(readAtomic(ReportArchiveVerifierCP12.inside(root,"jobs/"+id+"/job.json"),MAX_JSON));
            if(!id.equals(job.jobId)||!job.requestId.equals(pointer.getString("requestId")))throw new IOException("REPORT_JOB_POINTER");
        } catch(Exception malformed) {
            preserveMalformed(current,original,malformed);
            return null;
        }
        // I/O failures during promotion are retryable. Do not quarantine a
        // valid original or consume a queue request on an incomplete mirror.
        if(inherited)writeAtomic(worker,pointer(job).toString());
        repairExport(job);
        return job;
    }
    /** Read-only UI recovery lookup: retention jobs cannot hide the latest full export. */
    public static Job latestFullReport(File root)throws Exception {
        File jobs=ReportArchiveVerifierCP12.inside(root,"jobs");File[] directories=DirectoryCursorR31.children(jobs,1024);
        if(directories==null)return null;if(directories.length>1024)throw new IOException("REPORT_RECOVERY_JOB_LIMIT");
        Job latest=null;
        for(File directory:directories){
          try {
            if(!directory.getName().matches("[0-9a-f]{64}"))throw new IOException("REPORT_RECOVERY_JOB_PATH");
            File journal=ReportArchiveVerifierCP12.inside(root,"jobs/"+directory.getName()+"/job.json");
            Job job=Job.parse(readAtomic(journal,MAX_JSON));
            if(!directory.getName().equals(job.jobId))throw new IOException("REPORT_RECOVERY_JOB_IDENTITY");
            if(job.mode.equals("FULL_REPORT")&&(latest==null||job.createdWallMs>latest.createdWallMs
                    ||job.createdWallMs==latest.createdWallMs&&job.jobId.compareTo(latest.jobId)>0))latest=job;
          } catch(Exception invalid) { android.util.Log.w("ReportJournalCP12","Unrelated orphan or damaged journal preserved: "+directory.getName(),invalid); }
        }
        return latest;
    }
    public void create(Job j)throws Exception {check();File d=directory(j);File journal=new File(d,"job.json");if(journal.exists())throw new IOException("REPORT_JOB_EXISTS");
        writeAtomic(journal,j.json().toString());select(j);}
    public void transition(Job j,Stage next,long now)throws Exception {check();Stage prior=Stage.valueOf(j.stage);if(!allowed(prior,next))throw new IOException("REPORT_STAGE_TRANSITION|"+prior+"|"+next);
        // Persist a detached copy first. The in-memory state must not claim success if fsync fails.
        Job copy=Job.parse(j.json().toString());copy.stage=next.name();copy.updatedWallMs=now;copy.revision=Math.addExact(copy.revision,1);
        if(next==Stage.READY_TO_SHARE||next==Stage.RETENTION_READY||next==Stage.CANCELLED||next==Stage.FAILED)
            copy.resourceWaitR335=ReportResourceWaitR335.State.empty();
        writeAtomic(new File(directory(j),"job.json"),copy.json().toString());j.stage=copy.stage;j.updatedWallMs=copy.updatedWallMs;j.revision=copy.revision;j.resourceWaitR335=copy.resourceWaitR335;
        try{acknowledge(j.requestId,j);}catch(IOException retry){android.util.Log.w("ReportJournalCP12","Durable ACK outbox pending for "+j.requestId+"@"+j.revision,retry);}
    }
    /** The job lease is held. Only a complete, byte-verified publication can repair a failed pointer. */
    boolean recoverSealedPublicationR344(Job job,ReportNativeCP4.Control control)throws Exception {
        check();
        if(!Stage.FAILED.name().equals(job.stage)||!"FULL_REPORT".equals(job.mode))return false;
        File dir=directory(job);
        Job persisted=Job.parse(readAtomic(new File(dir,"job.json"),MAX_JSON));
        if(!job.jobId.equals(persisted.jobId)||job.revision!=persisted.revision||!job.stage.equals(persisted.stage))return false;
        File published=new File(dir,"published.json");
        if(!published.isFile()||!new File(dir,ReportSemanticVerifierR31.RECEIPT).isFile())return false;
        JSONObject pointer=new JSONObject(readAtomic(published,4096));
        if(!job.jobId.equals(pointer.getString("jobId"))||!job.publishedDir.equals(pointer.getString("relativeDir"))
                ||!job.manifestSha.equals(pointer.getString("manifestSha256"))||!pointer.getBoolean("evidenceComplete"))return false;
        try(ReportPublicationCP12.Lease ignored=ReportPublicationCP12.shared(dir)){
            File manifest=ReportArchiveVerifierCP12.inside(dir,job.publishedDir+"/manifest.jsonl");
            File index=ReportArchiveVerifierCP12.inside(dir,"delivery/index.json");
            JSONObject delivery=new JSONObject(readAtomic(index,65536));
            if(!job.manifestSha.equals(ReportArchiveCP4.hash(manifest,control))
                    ||!pointer.getString("deliveryIndexSha256").equals(ReportArchiveCP4.hash(index,control))
                    ||!job.jobId.equals(delivery.getString("jobId"))||!job.manifestSha.equals(delivery.getString("manifestSha256"))
                    ||!delivery.getBoolean("evidenceComplete")||!job.evidenceComplete
                    ||job.checksComplete!=delivery.getBoolean("checksComplete")||job.allChecksPassed!=delivery.getBoolean("allChecksPassed"))return false;
            ReportPublicationCP12.requireRawCoverageR31(dir,job.publishedDir);
            ReportPublicationCP12.restoreTrainingInventoryR344(dir,control);
            ReportSemanticVerifierR31.verifyDelivery(dir,job,control);
            if(!control.shouldContinue())throw new InterruptedIOException("REPORT_RECOVERY_CANCELLED");
            File evidence=new File(dir,"recovered-failure-r344.json");
            if(!evidence.exists())writeAtomic(evidence,persisted.json().toString());
            Job previous=Job.parse(readAtomic(evidence,MAX_JSON));
            if(!previous.jobId.equals(job.jobId)||previous.revision!=persisted.revision||!previous.stage.equals("FAILED"))
                throw new IOException("REPORT_FAILED_ORIGINAL_CHANGED");
            Job ready=Job.parse(persisted.json().toString());
            ready.stage=Stage.READY_TO_SHARE.name();ready.semanticVerificationR31="ZIP_READBACK_VERIFIED";
            checkpoint(ready,System.currentTimeMillis());
            job.stage=ready.stage;job.revision=ready.revision;job.updatedWallMs=ready.updatedWallMs;
            job.semanticVerificationR31=ready.semanticVerificationR31;
            acknowledge(job.requestId,job);
            return true;
        }
    }

    public void checkpoint(Job j,long now)throws Exception {check();Job copy=Job.parse(j.json().toString());copy.updatedWallMs=now;copy.revision=Math.addExact(copy.revision,1);
        writeAtomic(new File(directory(j),"job.json"),copy.json().toString());j.updatedWallMs=copy.updatedWallMs;j.revision=copy.revision;}
    /** Job revision is the outbox sequence. Persisting READY never depends on ACK I/O. */
    public void acknowledge(String requestId,Job j)throws Exception {
        check();hash(requestId);if(!j.requestId.equals(requestId))throw new IOException("REPORT_ACK_IDENTITY");
        File target=new File(root,"requests/"+requestId+".ack.json");
        if(target.exists()) {
            String original=readAtomic(target,8192);
            try {
                JSONObject prior=new JSONObject(original);
                if(!requestId.equals(prior.getString("requestId"))||!j.jobId.equals(prior.getString("jobId")))throw new org.json.JSONException("ACK_IDENTITY");
                if(prior.optLong("revision",-1)>j.revision)return; // never regress an observer
            }catch(org.json.JSONException corrupt){
                String id=StorageBudgetR31.sha((target.getName()+"|"+original).getBytes(StandardCharsets.UTF_8));
                writeAtomic(new File(root,"quarantine/"+id+".json"),new JSONObject().put("originalAck",original).put("reason","ACK_INVALID:"+corrupt.getMessage()).toString());
            }
        }
        JSONObject ack=new JSONObject();ack.put("requestId",requestId);ack.put("jobId",j.jobId);ack.put("mode",j.mode);ack.put("stage",j.stage);ack.put("revision",j.revision);ack.put("reason",j.lastReason);ack.put("createdWallMs",j.createdWallMs);ack.put("updatedWallMs",j.updatedWallMs);ack.put("resumeStage",j.resumeStage);ack.put("evidenceComplete",j.evidenceComplete);ack.put("checksComplete",j.checksComplete);ack.put("allChecksPassed",j.allChecksPassed);
        ack.put("semanticVerificationR31",j.semanticVerificationR31);
        if(!j.reportSourcePreparation.isEmpty())ack.put("reportSourcePreparation",j.reportSourcePreparation);
        appendFailureR32(ack,j);
        addRecoveryReceipt(root,requestId,ack);writeAtomic(target,ack.toString());
        // Crash after ACK and before this receipt only causes an idempotent resend.
        j.acknowledgedRevision=j.revision;writeAtomic(new File(directory(j),"job.json"),j.json().toString());
    }
    public static Job findRequestR31(File root,String request)throws Exception {
        hash(request);File jobs=new File(root,"jobs");if(!jobs.isDirectory())return null;
        Job found=null;boolean conflict=false;
        for(File directory:DirectoryCursorR31.children(jobs,1024)) {
            try {
                Job job=Job.parse(readAtomic(new File(directory,"job.json"),MAX_JSON));
                if(!directory.getName().equals(job.jobId))throw new IOException("REPORT_JOB_IDENTITY");
                if(request.equals(job.requestId)) {
                    if(found!=null&&!found.jobId.equals(job.jobId))conflict=true;
                    found=job;
                }
            }catch(IOException|org.json.JSONException damaged){android.util.Log.w("ReportJournalCP12","Orphan journal preserved: "+directory.getName(),damaged);}
        }
        if(conflict)throw new IOException("REPORT_DUPLICATE_REQUEST_JOBS");return found;
    }
    public Job recoverOrCreateR31(String request,String release,String mode)throws Exception {
        check();Job existing=findRequestR31(root,request);
        if(existing==null){existing=new Job(request,request,release,mode,System.currentTimeMillis());create(existing);return existing;}
        if(!existing.releaseHash.equals(release)||!existing.mode.equals(mode))throw new IOException("REPORT_RECOVERY_IDENTITY");
        select(existing);return existing;
    }
    public void reconcileAcknowledgementsR31()throws Exception {
        check();File jobs=new File(root,"jobs");if(!jobs.isDirectory())return;
        for(File directory:DirectoryCursorR31.children(jobs,1024))try {
            Job job=Job.parse(readAtomic(new File(directory,"job.json"),MAX_JSON));
            if(!directory.getName().equals(job.jobId))throw new IOException("REPORT_JOB_IDENTITY");
            if(needsAcknowledgementR31(job))acknowledge(job.requestId,job);
        }catch(Exception retry){android.util.Log.w("ReportJournalCP12","ACK reconciliation pending: "+directory.getName(),retry);}
    }
    private boolean needsAcknowledgementR31(Job job)throws Exception {
        if(job.acknowledgedRevision<job.revision)return true;
        File ack=new File(root,"requests/"+job.requestId+".ack.json");if(!ack.exists())return true;
        try{JSONObject row=new JSONObject(readAtomic(ack,8192));return !job.requestId.equals(row.optString("requestId"))||!job.jobId.equals(row.optString("jobId"))||row.optLong("revision",-1)!=job.revision||!job.stage.equals(row.optString("stage"));}
        catch(org.json.JSONException malformed){return true;}
    }
    /** Read-only reattachment to the authoritative job also recovers a missing ACK.
     * Consumers still verify published.json, manifest and ZIP before opening it. */
    public static JSONObject authoritativeStateR31(File root,String request)throws Exception {
        Job job=findRequestR31(root,request);if(job==null)return null;
        JSONObject value=new JSONObject();value.put("requestId",request);value.put("jobId",job.jobId);value.put("mode",job.mode);value.put("stage",job.stage);value.put("revision",job.revision);value.put("reason",job.lastReason);value.put("createdWallMs",job.createdWallMs);value.put("updatedWallMs",job.updatedWallMs);value.put("resumeStage",job.resumeStage);value.put("evidenceComplete",job.evidenceComplete);value.put("checksComplete",job.checksComplete);value.put("allChecksPassed",job.allChecksPassed);value.put("semanticVerificationR31",job.semanticVerificationR31);
        appendFailureR32(value,job);
        // The UI prefers this authority over ACK. Preserve the independently
        // durable recovery receipt even when both ACK writes were lost.
        if(Stage.FAILED.name().equals(job.stage)) {
            try { addRecoveryReceipt(root,request,value); }
            catch(IOException|org.json.JSONException damaged) {
                // A damaged optional recovery record must not hide the job's
                // original failure or turn reattachment into a polling loop.
                value.put("recoveryFailure",damaged.getClass().getSimpleName()+":"+String.valueOf(damaged.getMessage()));
            }
        }
        return value;
    }
    /** Read-only reattachment survives retention of ACKs after job cleanup. */
    public static JSONObject requestStateR31(File root,String request)throws Exception {
        hash(request);JSONObject job=authoritativeStateR31(root,request);if(job!=null)return job;
        File file=ReportArchiveVerifierCP12.inside(root,"requests/"+request+".ack.json");
        if(!file.isFile())return null;
        JSONObject ack=new JSONObject(readAtomic(file,65536));
        if(!request.equals(ack.getString("requestId")))throw new IOException("REPORT_ACK_REQUEST_IDENTITY");
        if(ack.has("jobId"))hash(ack.getString("jobId"));Stage.valueOf(ack.getString("stage"));
        File input=ReportArchiveVerifierCP12.inside(root,"requests/"+request+".json");
        JSONObject envelope=null;
        try{if(input.isFile())envelope=new JSONObject(readAtomic(input,MAX_JSON));}
        catch(IOException|org.json.JSONException unavailable){ack.put("requestEnvelopeUnavailable",true);}
        if(envelope!=null&&!request.equals(envelope.getString("requestId")))throw new IOException("REPORT_REQUEST_IDENTITY");
        String mode=ack.optString("mode",envelope==null?"":envelope.optString("mode"));
        if(envelope!=null&&envelope.has("mode")&&!mode.equals(envelope.getString("mode")))throw new IOException("REPORT_ACK_MODE_IDENTITY");
        ack.put("mode",mode);
        long created=envelope==null?0:envelope.optLong("createdWallMs",0);
        if(created<=0)created=ack.optLong("createdWallMs",ack.optLong("updatedWallMs",file.lastModified()));
        ack.put("createdWallMs",created);return ack;
    }
    /** Bounded, deterministic history merge. Never kicks work or cleans evidence. */
    public static JSONObject latestFullReportStateR31(File root,boolean failedOnly)throws Exception {
        java.util.Set<String> requests=new java.util.TreeSet<>();
        File jobs=ReportArchiveVerifierCP12.inside(root,"jobs");
        for(File directory:DirectoryCursorR31.children(jobs,1024))try{
            File path=ReportArchiveVerifierCP12.inside(root,"jobs/"+directory.getName()+"/job.json");
            Job job=Job.parse(readAtomic(path,MAX_JSON));
            if(directory.getName().equals(job.jobId)&&job.mode.equals("FULL_REPORT"))requests.add(job.requestId);
        }catch(Exception damaged){android.util.Log.w("ReportJournalCP12","Unrelated journal unavailable during history lookup");}
        for(File file:DirectoryCursorR31.children(ReportArchiveVerifierCP12.inside(root,"requests"),2048))
            if(file.getName().matches("[0-9a-f]{64}\\.ack\\.json"))requests.add(file.getName().substring(0,64));
        JSONObject latest=null;
        for(String request:requests)try{
            JSONObject value=requestStateR31(root,request);if(value==null||!"FULL_REPORT".equals(value.optString("mode")))continue;
            String stage=value.getString("stage");if("CANCELLED".equals(stage)||failedOnly&&!"FAILED".equals(stage))continue;
            long time=value.optLong("createdWallMs",value.optLong("updatedWallMs",0));
            if(latest==null||time>latest.optLong("createdWallMs",0)||time==latest.optLong("createdWallMs",0)&&request.compareTo(latest.getString("requestId"))>0)latest=value;
        }catch(Exception damaged){android.util.Log.w("ReportJournalCP12","Unrelated ACK unavailable during history lookup");}
        return latest;
    }
    /** Select a retained publication independently of a newer running report. */
    static Job latestReadyZip(File files)throws Exception {
        File root=ReportDirectoriesCP12.root(files);
        Job latest=null;
        for(File directory:DirectoryCursorR31.children(ReportArchiveVerifierCP12.inside(root,"jobs"),1024)) {
            try {
                File published=ReportPublicationCP12.job(files,directory.getName());
                Job job=Job.parse(readAtomic(new File(published,"job.json"),MAX_JSON));
                if(!"FULL_REPORT".equals(job.mode))continue;
                if(latest!=null && (job.createdWallMs<latest.createdWallMs ||
                        job.createdWallMs==latest.createdWallMs && job.jobId.compareTo(latest.jobId)<=0))continue;
                ReportPublicationCP12.delivery(published);
                latest=job;
            }catch(IOException|org.json.JSONException unavailable){/* incomplete or pruned job */}
        }
        return latest;
    }
    /** Select a matching live request without cancelling another profile or reopening a completed report. */
    static String reusableFullRequestR335(File root, boolean raw, String submitted) throws Exception {
        if (submitted != null) {
            JSONObject state = requestStateR31(root, submitted);
            if ((state == null || activeFullStateR335(state)) && ReportRequestStatusR31.failure(submitted) == null
                    && !new File(root, "failures/"+submitted+".txt").isFile()) {
                return submitted;
            }
        }
        if (!new File(root, "requests").isDirectory()) return null;
        for (File directory : DirectoryCursorR31.children(new File(root, "jobs"), 1024)) {
            Job job;
            try {
                job = Job.parse(readAtomic(new File(directory, "job.json"), MAX_JSON));
            } catch (IOException | org.json.JSONException unavailable) {
                android.util.Log.w("ReportJournalCP12", "Job unavailable while reattaching a report", unavailable);
                continue;
            }
            if (directory.getName().equals(job.jobId) && "FULL_REPORT".equals(job.mode)
                    && activeStageR335(Stage.valueOf(job.stage)) && profileMatchesR335(root, job.requestId, raw)) return job.requestId;
        }
        // The process can exit after committing the request envelope and before updating the FIFO.
        if (submitted == null) ReportRequestQueueCP12.reconcileRequestsR31(root);
        JSONArray queued = ReportRequestQueueCP12.pending(root);
        for (int i = 0; i < queued.length(); i++) {
            JSONObject item = queued.getJSONObject(i);
            if (!"FULL_REPORT".equals(item.getString("mode"))) continue;
            String id = item.getString("requestId");
            if (!profileMatchesR335(root, id, raw)) continue;
            JSONObject state = requestStateR31(root, id);
            if (state == null || activeFullStateR335(state)) return id;
        }
        return null;
    }
    private static boolean activeFullStateR335(JSONObject state) throws org.json.JSONException {
        if (!"FULL_REPORT".equals(state.optString("mode"))) return false;
        return activeStageR335(Stage.valueOf(state.getString("stage")));
    }
    private static boolean activeStageR335(Stage stage) {
        return stage != Stage.READY_TO_SHARE && stage != Stage.FAILED && stage != Stage.CANCELLED;
    }
    private static boolean profileMatchesR335(File root, String id, boolean raw) throws Exception {
        hash(id);
        File path = ReportArchiveVerifierCP12.inside(root, "requests/"+id+".json");
        if (!path.isFile()) return false;
        JSONObject input = new JSONObject(readAtomic(path, MAX_JSON));
        return id.equals(input.getString("requestId")) && "FULL_REPORT".equals(input.getString("mode"))
                && ReleaseManifestR926.MANIFEST_SHA256.equals(input.getString("releaseHash"))
                && input.optBoolean("includeRawEvidence", false) == raw;
    }
    public static final class FailureDetailR31 {
        public final String text,requestId,recoverySha;
        FailureDetailR31(String text,String request,String sha){this.text=redactFailureR31(text);requestId=request;recoverySha=sha;}
    }
    /** Persist the first useful cause with the terminal journal/ACK. A recovery
     * ZIP is a separate publication and may not exist when the UI sees FAILED. */
    public static void rememberFailureR32(Job job,String phase,Throwable error){
        job.failureDetailR32=boundedFailureR32(error,3072);job.failurePhaseR32=phase==null?"UNKNOWN":phase.substring(0,Math.min(80,phase.length()));
        job.recoveryPublicationR32="";job.recoveryFailureR32="";
    }
    static String boundedFailureR32(Throwable error,int maximum){
        final StringBuilder text=new StringBuilder(8192);
        Writer sink=new Writer(){public void write(char[] value,int start,int count){int n=Math.min(count,8192-text.length());if(n>0)text.append(value,start,n);}public void flush(){}public void close(){}};
        PrintWriter writer=new PrintWriter(sink);error.printStackTrace(writer);writer.flush();
        return utf8PrefixR32(redactFailureR31(text.toString()),maximum);
    }
    static String utf8PrefixR32(String value,int maximum){
        int end=0,bytes=0;while(end<value.length()){
            int cp=value.codePointAt(end),n=cp<=127?1:cp<=2047?2:cp<=65535?3:4;
            if(bytes+n>maximum)break;bytes+=n;end+=Character.charCount(cp);
        }return value.substring(0,end);
    }
    private static void appendFailureR32(JSONObject value,Job job)throws Exception{
        if(!job.failureDetailR32.isEmpty())value.put("failureDetailR32",job.failureDetailR32).put("failurePhaseR32",job.failurePhaseR32).put("failureDetailBoundaryR32","BOUNDED_REDACTED_ORIGINAL_UTF8_PREFIX_3072");
        if(!job.recoveryPublicationR32.isEmpty())value.put("recoveryPublicationR32",job.recoveryPublicationR32);
        if(!job.recoveryFailureR32.isEmpty())value.put("recoveryFailureR32",job.recoveryFailureR32);
    }
    public static String redactFailureR31(String text){
        String key=BuildConfig.DUOQU_API_KEY_A+BuildConfig.DUOQU_API_KEY_B;
        if(key.length()>=8)text=text.replace(key,"[REDACTED]");
        text=text.replaceAll("(?im)(authorization\\s*[:=]\\s*)(?:Bearer\\s+|Basic\\s+)?[^\\r\\n]+","$1[REDACTED]");
        text=text.replaceAll("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]+","$1[REDACTED]");
        text=text.replaceAll("(?i)((?:[A-Za-z0-9_]*api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|[A-Za-z0-9_]*password|token|secret|cookie)[\\\"']?\\s*[:=]\\s*[\\\"']?)[^\\s\\\"'&,;<>}]+","$1[REDACTED]");
        return text.replaceAll("(?i)(https?://)[^/\\s:@]+:[^/\\s@]+@","$1[REDACTED]@");
    }
    /** The ACK reason is always usable; recovery enriches it only after identity,
     * exact size and SHA verification. No SQLite file is opened or hashed here. */
    public static FailureDetailR31 failureDetailR31(File root,JSONObject state)throws Exception {
        String request=state.getString("requestId");hash(request);
        if(!"FULL_REPORT".equals(state.getString("mode"))||!"FAILED".equals(state.getString("stage")))throw new IOException("REPORT_FAILURE_STATE_IDENTITY");
        StringBuilder text=new StringBuilder("完整报告失败\nrequestId="+request+"\njobId="+state.optString("jobId","未领取")+"\n阶段="+state.getString("stage")+" / "+state.optString("failurePhaseR32",state.optString("resumeStage","未记录"))+"\n原因="+state.optString("reason","UNKNOWN")+"\n");
        String share="";
        try{
            File directory=ReportArchiveVerifierCP12.inside(root,"recovery/"+request);
            JSONObject receipt;
            try{receipt=new JSONObject(readAtomic(ReportArchiveVerifierCP12.inside(directory,"receipt.json"),4096));}
            catch(IOException|org.json.JSONException unavailable){receipt=state.optJSONObject("recovery");if(receipt==null)throw unavailable;}
            String sha=receipt.getString("sha256");hash(sha);long bytes=receipt.getLong("bytes");
            if(!"EXPORT_FAILURE_RECOVERY_ONLY".equals(receipt.getString("scope"))||bytes<=0||bytes>(512L<<20))throw new IOException("REPORT_RECOVERY_RECEIPT_BOUND");
            JSONObject linked=state.optJSONObject("recovery");
            if(linked!=null&&(!sha.equals(linked.getString("sha256"))||bytes!=linked.getLong("bytes")))throw new IOException("REPORT_RECOVERY_ACK_IDENTITY");
            File archive=ReportArchiveVerifierCP12.inside(directory,sha+".zip");
            try(ReportPublicationCP12.Lease pin=ReportPublicationCP12.shared(directory)){
                if(!archive.isFile()||bytes!=archive.length()||!sha.equals(ReportArchiveCP4.hash(archive,()->!Thread.currentThread().isInterrupted())))throw new IOException("REPORT_RECOVERY_SIZE_OR_SHA256");
                try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(archive)){
                    if(zip.size()>64)throw new IOException("REPORT_RECOVERY_ENTRY_BOUND");
                    JSONObject boundary=new JSONObject(recoveryTextR31(zip,"EVIDENCE_BOUNDARY.json",65536));
                    if(!request.equals(boundary.getString("requestId"))||!"EXPORT_FAILURE_RECOVERY_ONLY".equals(boundary.getString("scope")))throw new IOException("REPORT_RECOVERY_REQUEST_IDENTITY");
                    if(boundary.has("jobId")&&!state.optString("jobId").equals(boundary.getString("jobId")))throw new IOException("REPORT_RECOVERY_JOB_IDENTITY");
                    JSONObject input=new JSONObject(recoveryTextR31(zip,"request.json",MAX_JSON));
                    if(!request.equals(input.getString("requestId"))||!"FULL_REPORT".equals(input.getString("mode")))throw new IOException("REPORT_RECOVERY_REQUEST_IDENTITY");
                    String original=recoveryTextR31(zip,"original-failure.txt",262144);
                    text.append("\n原始异常（恢复包大小和 SHA-256 已核验）：\n").append(original);share=sha;
                }
            }
        }catch(Exception unavailable){
            String inline=state.optString("failureDetailR32","");
            if(!inline.isEmpty())text.append("\n原始异常（任务回执内保存的有界原文；不依赖恢复包）：\n").append(utf8PrefixR32(inline,3072));
            else text.append("\n原始异常暂不可用；保留以上任务回执原因。");
            text.append("\n恢复包状态=").append(state.optString("recoveryPublicationR32","尚未发布或不可用"));
            if(state.has("recoveryFailureR32"))text.append("\n恢复包写入异常：").append(state.optString("recoveryFailureR32"));
            text.append("\n恢复包读取：").append(unavailable.getClass().getSimpleName()).append(':').append(unavailable.getMessage());
        }
        return new FailureDetailR31(text.toString(),request,share);
    }
    private static String recoveryTextR31(java.util.zip.ZipFile zip,String name,int maximum)throws IOException {
        java.util.zip.ZipEntry entry=null;java.util.Enumeration<? extends java.util.zip.ZipEntry> entries=zip.entries();
        while(entries.hasMoreElements()){java.util.zip.ZipEntry value=entries.nextElement();if(name.equals(value.getName())){if(entry!=null)throw new IOException("REPORT_RECOVERY_DUPLICATE_MEMBER");entry=value;}}
        if(entry==null||entry.isDirectory()||entry.getSize()<0||entry.getSize()>maximum)throw new IOException("REPORT_RECOVERY_MEMBER_BOUND:"+name);
        ByteArrayOutputStream out=new ByteArrayOutputStream();java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        try(InputStream in=zip.getInputStream(entry)){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(n>maximum-out.size())throw new IOException("REPORT_RECOVERY_MEMBER_BOUND:"+name);crc.update(buffer,0,n);out.write(buffer,0,n);}}
        if(out.size()!=entry.getSize()||crc.getValue()!=entry.getCrc())throw new IOException("REPORT_RECOVERY_MEMBER_CRC:"+name);
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
    public static Recovery recovery(Job j,boolean snapshotValid,boolean finishedManifest,boolean publishedValid) {
        Stage stage=Stage.valueOf(j.stage);
        if(stage==Stage.READY_TO_SHARE||stage==Stage.RETENTION_READY)return publishedValid?Recovery.READ_PUBLISHED:Recovery.TERMINAL;
        if(stage==Stage.CANCELLED)return Recovery.TERMINAL;
        if(stage==Stage.PAUSED)return Recovery.WAIT_FOR_KICK;
        if(stage==Stage.VERIFYING&&finishedManifest)return Recovery.VERIFY_AND_PUBLISH; // raw temporaries may already have been safely deleted.
        if(stage==Stage.FAILED)return Recovery.TERMINAL;
        if(!snapshotValid||stage==Stage.CLAIMED||stage==Stage.BACKUP)return Recovery.BACKUP;
        if(stage==Stage.SNAPSHOT_DURABLE||stage==Stage.INDEXING)return Recovery.REBUILD_INDEX;
        return Recovery.RECOMPRESS;
    }
    public static boolean allowed(Stage from,Stage to) {
        if(from==to)return true;if(from==Stage.READY_TO_SHARE||from==Stage.RETENTION_READY||from==Stage.CANCELLED)return false;
        if(to==Stage.FAILED||to==Stage.CANCELLED||to==Stage.PAUSED)return true;
        if(to==Stage.BACKUP)return from!=Stage.READY_TO_SHARE;
        if(from==Stage.PAUSED||from==Stage.FAILED)return to==Stage.INDEXING||to==Stage.COMPRESSING||to==Stage.VERIFYING||to==Stage.RETENTION_ENCODING;
        switch(from){case CLAIMED:return to==Stage.BACKUP;case BACKUP:return to==Stage.SNAPSHOT_DURABLE;
            case SNAPSHOT_DURABLE:return to==Stage.INDEXING||to==Stage.RETENTION_ENCODING;case INDEXING:return to==Stage.INDEX_DURABLE;
            case INDEX_DURABLE:return to==Stage.COMPRESSING||to==Stage.INDEXING;case COMPRESSING:return to==Stage.VERIFYING||to==Stage.INDEXING;
            case RETENTION_ENCODING:return to==Stage.RETENTION_RECEIPT_DURABLE;case RETENTION_RECEIPT_DURABLE:return to==Stage.RETENTION_READY||to==Stage.RETENTION_ENCODING;
            case VERIFYING:return to==Stage.READY_TO_SHARE||to==Stage.COMPRESSING||to==Stage.INDEXING;default:return false;}
    }
    private void check()throws IOException{if(closed||!lease.isValid())throw new IOException("REPORT_LEASE_NOT_OWNED");}
    public synchronized void close()throws IOException{
        if(closed)return;
        closed=true;
        try{lease.release();}
        finally{
            try{lock.close();}
            finally{LOCAL_CLAIMS.remove(root);}
        }
    }
    public static String readAtomic(File file,int maximum)throws IOException {
        // Android's AtomicFile.openRead can delete a concurrent writer's .new
        // whenever a base file is present. A committed observation is
        // replaced by rename. Pin its inode without touching the staging file.
        // Failure details read both locators off the owner thread. The
        // exporter keeps exclusive responsibility for committing their .new.
        // Legacy requests and locators can still have an AtomicFile .bak.
        File parent=file.getParentFile();
        boolean request=parent!=null&&"requests".equals(parent.getName())&&file.getName().matches("[0-9a-f]{64}[.]json");
        boolean locator=parent!=null&&"r981_reports".equals(parent.getName())
                &&(OWNER_R24.equals(file.getName())||EXPORT_R24.equals(file.getName()));
        boolean pinCommitted=(request||locator)&&file.isFile()&&!new File(file.getPath()+".bak").exists();
        try(InputStream in=pinCommitted?new FileInputStream(file):new AtomicFile(file).openRead()){ByteArrayOutputStream out=new ByteArrayOutputStream(Math.min(4096,maximum));byte[] b=new byte[4096];int n;
            while((n=in.read(b))!=-1){if(n>maximum-out.size())throw new IOException("REPORT_JSON_BOUND");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}
    }
    public static void writeAtomic(File file,String json)throws IOException {
        writeBoundedAtomic(file,json,MAX_JSON);
    }
    static void writeSourceAtomic(File file,String json)throws IOException {
        writeBoundedAtomic(file,json,ReportCoverageR24.limit(file));
        if(!json.equals(ReportCoverageR24.readSource(file)))throw new IOException("REPORT_SOURCE_READBACK");
    }
    private static final File USER_ZERO=new File("/data/user/0");
    private static final File PRIVATE_ROOT=new File("/data/data");

    /** API 29 can expose the same package under a system-owned user-zero link.
     * Preserve the entire suffix, including the package name. Resolving an
     * arbitrary link under the private directory would redirect the writer. */
    static File atomicTarget(File file,File userZero,File data)throws IOException {
        File absolute=file.getAbsoluteFile(),canonical=file.getCanonicalFile();
        if(absolute.equals(canonical))return absolute;
        String prefix=userZero.getAbsolutePath()+File.separator;
        String path=absolute.getPath();
        if(path.startsWith(prefix+BuildConfig.APPLICATION_ID+File.separator)
                &&userZero.getCanonicalFile().equals(data)
                &&new File(data,path.substring(prefix.length())).equals(canonical)){
            return canonical;
        }
        throw new IOException("REPORT_JSON_PATH");
    }

    private static void writeBoundedAtomic(File file,String json,int maximum)throws IOException {
        if(json.length()>maximum)throw new IOException("REPORT_JSON_BOUND");
        byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>maximum)throw new IOException("REPORT_JSON_BOUND");
        file=atomicTarget(file,USER_ZERO,PRIVATE_ROOT);
        File parent=file.getParentFile();
        if(parent==null||!parent.isDirectory()&&!parent.mkdirs()&&!parent.isDirectory())
            throw new IOException("REPORT_JSON_PARENT");
        try(ReportIoR31.AtomicPermit permit=ReportIoR31.beforeAtomic(file,bytes.length)){
            AtomicFile atomic=new AtomicFile(file);FileOutputStream out=null;
            try{out=atomic.startWrite();OutputStream admitted=permit.stream(out);admitted.write(bytes);admitted.flush();out.getFD().sync();atomic.finishWrite(out);out=null;}finally{if(out!=null)atomic.failWrite(out);}
        }
    }
    /** Full observations never prevent an export merely because a bounded request JSON is small. */
    public static void putObservation(File root,String requestId,JSONObject observation,String key,String value)throws Exception {
        hash(requestId);
        if(key==null||!key.matches("[A-Za-z][A-Za-z0-9]{0,63}"))throw new IOException("REPORT_OBSERVATION_KEY");
        if(value==null){observation.put(key,"OBSERVATION_UNAVAILABLE");return;}
        // Bound inline fields collectively; longer originals are immutable report members.
        if(value.length()<=1024&&value.getBytes(StandardCharsets.UTF_8).length<=4096){observation.put(key,value);return;}
        File file=ReportArchiveVerifierCP12.inside(root,"observations/"+requestId+"/"+key+".txt");
        File parent=file.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("REPORT_OBSERVATION_PARENT");
        org.json.JSONArray existing=observation.optJSONArray("fullObservations");if(existing!=null&&existing.length()>=MAX_FULL_OBSERVATIONS_R31)throw new IOException("REPORT_OBSERVATION_REFERENCE_BOUND");
        try(ReportIoR31.AtomicPermit permit=ReportIoR31.beforeAtomic(file,ReportIoR31.utf8Bytes(value))){
            AtomicFile atomic=new AtomicFile(file);FileOutputStream fd=atomic.startWrite();
            try{Writer writer=new BufferedWriter(new OutputStreamWriter(permit.stream(fd),StandardCharsets.UTF_8),8192);writer.write(value);writer.flush();fd.getFD().sync();atomic.finishWrite(fd);fd=null;}finally{if(fd!=null)atomic.failWrite(fd);}
        }
        JSONObject ref=new JSONObject();ref.put("key",key);ref.put("path","observations/"+requestId+"/"+key+".txt");ref.put("bytes",file.length());ref.put("sha256",ReportArchiveCP4.hash(file,()->true));
        org.json.JSONArray refs=observation.optJSONArray("fullObservations");if(refs==null){refs=new org.json.JSONArray();observation.put("fullObservations",refs);}refs.put(ref);
        observation.put(key,"FULL_OBSERVATION_MEMBER:"+key+"|bytes="+file.length()+"|sha256="+ref.getString("sha256"));
    }
    private static final long OBSERVATION_TIMEOUT_MS_R31Q=5000L;
    // A Future can wake its caller before a worker is back in take(). With
    // direct handoff this gap used to drop fields even between ordinary
    // sequential reads. Reserve capacity by actual reader lifetime instead.
    private static final int OBSERVER_LIMIT=2;
    private static final java.util.concurrent.Semaphore OBSERVER_SLOTS=
            new java.util.concurrent.Semaphore(OBSERVER_LIMIT);
    private static final java.util.concurrent.ThreadPoolExecutor OBSERVERS_R31Q=
            new java.util.concurrent.ThreadPoolExecutor(OBSERVER_LIMIT,OBSERVER_LIMIT,30L,
                    java.util.concurrent.TimeUnit.SECONDS,
                    new java.util.concurrent.ArrayBlockingQueue<>(OBSERVER_LIMIT),
                    r->{Thread t=new Thread(r,"report-observer-r31q");t.setDaemon(true);return t;},
                    new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());
    static { OBSERVERS_R31Q.allowCoreThreadTimeOut(true); }

    private static java.util.concurrent.Future<String> admitObserver(
            java.util.concurrent.Callable<String> observer){
        if(!OBSERVER_SLOTS.tryAcquire())return null;
        java.util.concurrent.atomic.AtomicBoolean held=new java.util.concurrent.atomic.AtomicBoolean(true);
        Runnable release=()->{if(held.compareAndSet(true,false))OBSERVER_SLOTS.release();};
        try{
            java.util.concurrent.FutureTask<String> result=new java.util.concurrent.FutureTask<>(()->{
                // Return the reservation before publishing a normal or exceptional result.
                // Cancellation alone must not release an uncooperative running reader.
                try{return observer.call();}finally{release.run();}
            });
            OBSERVERS_R31Q.execute(()->{
                // Cancellation before the callable starts skips its finally block.
                try{result.run();}finally{release.run();}
            });
            return result;
        }catch(RuntimeException|Error failure){
            release.run();
            throw failure;
        }
    }
    /** Optional observers may fail without preventing the immutable DB snapshot or other observations. */
    public static void collectObservation(File root,String requestId,JSONObject observation,String key,
            java.util.concurrent.Callable<String> observer)throws Exception {
        String value;
        // R31Q: an observer that blocks (on a lock held by a stalled business thread) must not hold the
        // report request forever. After the limit retain the reader's last self-observed boundary.
        final OwnerFramesR35.Reader reader=new OwnerFramesR35.Reader();
        java.util.concurrent.Future<String> pending;
        try{pending=admitObserver(()->reader.call(observer));}
        catch(java.util.concurrent.RejectedExecutionException full){pending=null;}
        if(pending==null){
            observation.put(key,"OBSERVATION_CAPACITY_WAIT");
            observation.put(key+"Error","Two optional observers are still active; not sampled. No unbounded worker or queue was created.");
            return;
        }
        try { value=pending.get(OBSERVATION_TIMEOUT_MS_R31Q,java.util.concurrent.TimeUnit.MILLISECONDS); }
        catch(InterruptedException cancelled){pending.cancel(true);Thread.currentThread().interrupt();throw new IOException("REPORT_OBSERVATION_CANCELLED",cancelled);}
        catch(java.util.concurrent.TimeoutException blocked) {
            pending.cancel(true);
            observation.put(key,"OBSERVATION_TIMEOUT");
            StringBuilder frames=new StringBuilder("OBSERVATION_TIMEOUT_AFTER_MS="+OBSERVATION_TIMEOUT_MS_R31Q+"\n");
            reader.append(frames,40);
            putObservation(root,requestId,observation,key+"Error",frames.toString());
            return;
        }
        catch(java.util.concurrent.ExecutionException failed) {
            Throwable cause=failed.getCause()==null?failed:failed.getCause();
            if(cause instanceof Error&&!(cause instanceof LinkageError))throw (Error)cause;
            observation.put(key,"OBSERVATION_READ_ERROR");
            StringWriter original=new StringWriter();PrintWriter writer=new PrintWriter(original);
            cause.printStackTrace(writer);writer.flush();
            putObservation(root,requestId,observation,key+"Error",original.toString());
            return;
        }
        catch(Exception | LinkageError unavailable) {
            observation.put(key,"OBSERVATION_READ_ERROR");
            StringWriter original=new StringWriter();PrintWriter writer=new PrintWriter(original);
            unavailable.printStackTrace(writer);writer.flush();
            // Preserve the cause in a separate immutable member; never turn the failed observer into PASS.
            putObservation(root,requestId,observation,key+"Error",original.toString());
            return;
        }
        // Disk/identity/publication failures are still fatal: no successful receipt without durable evidence.
        putObservation(root,requestId,observation,key,value);
    }
    /** Recovery evidence remains shareable even if SQLite, JNI or a report check cannot run. */
    public static JSONObject writeFailureArtifact(File root,String requestId,Throwable error)throws Exception {
        return writeFailureArtifact(root,requestId,error,null);
    }
    public static JSONObject writeFailureArtifact(File root,String requestId,Throwable error,Job job)throws Exception{return writeFailureArtifact(root,requestId,error,job,()->false);}
    public static JSONObject writeFailureArtifact(File root,String requestId,Throwable error,Job job,java.util.function.BooleanSupplier cancelled)throws Exception {
        java.util.Objects.requireNonNull(cancelled);hash(requestId);
        File snapshot=null;
        if(job!=null) {
            if(!requestId.equals(job.requestId)||!"FULL_REPORT".equals(job.mode))throw new IOException("REPORT_RECOVERY_JOB_IDENTITY");
            hash(job.jobId);File candidate=ReportArchiveVerifierCP12.inside(root,"jobs/"+job.jobId+"/snapshot.db");
            if(!job.snapshotSha.isEmpty()&&ReportBudgetSU2.recoveryMayIncludeDatabase(ReportArchiveVerifierCP12.inside(root,"requests/"+requestId+".json"),job.snapshotBytes)&&candidate.isFile()&&candidate.length()==job.snapshotBytes
                    &&job.snapshotSha.equals(ReportArchiveCP4.hash(candidate,()->true)))snapshot=candidate;
        }
        // R13-P34: a recovery package never carries the whole database unless raw evidence was requested and it is small
        if(snapshot!=null&&!ReportBudgetSU2.recoveryMayIncludeDatabase(ReportArchiveVerifierCP12.inside(root,"requests/"+requestId+".json"),snapshot.length()))snapshot=null;
        File directory=ReportArchiveVerifierCP12.inside(root,"recovery/"+requestId);
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("REPORT_RECOVERY_DIRECTORY");
        File requestInput=ReportArchiveVerifierCP12.inside(root,"requests/"+requestId+".json"),observations=ReportArchiveVerifierCP12.inside(root,"observations/"+requestId);
        File[] originals=DirectoryCursorR31.children(observations,MAX_FULL_OBSERVATIONS_R31);
        long rawBytes=(snapshot==null?0:snapshot.length())+(requestInput.isFile()?requestInput.length():0);for(File file:originals){if(!file.getName().matches("[A-Za-z][A-Za-z0-9]{0,63}\\.txt"))throw new IOException("REPORT_RECOVERY_OBSERVATION_PATH");rawBytes=Math.addExact(rawBytes,file.length());}
        long recoveryBound=Math.addExact(ReportPhaseBudgetR31.zipUpper(rawBytes,originals.length+4),8L<<20);
        try(ReportIoR31.Artifact admitted=ReportIoR31.reserveArtifact(directory,recoveryBound,cancelled)){
        File partial=File.createTempFile("recovery-",".partial",directory);
        JSONObject boundary=new JSONObject();boundary.put("scope","EXPORT_FAILURE_RECOVERY_ONLY");
        boundary.put("requestId",requestId);boundary.put("evidenceComplete",false);
        if(job!=null)boundary.put("jobId",job.jobId);
        boundary.put("checksComplete",false);boundary.put("allChecksPassed",false);
        boundary.put("databaseIncluded",snapshot!=null);boundary.put("reason","Full report failed; available request observations, original exception and any identity-verified durable snapshot are retained. Diagnostic checks are incomplete.");
        if(snapshot!=null){boundary.put("snapshotSha256",job.snapshotSha);boundary.put("snapshotBytes",job.snapshotBytes);}
        try {
            try(FileOutputStream fd=new FileOutputStream(partial);
                java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(new BufferedOutputStream(ReportIoR31.protect(partial,fd,admitted),32768))) {
                admitted.checkpoint();zip.putNextEntry(new java.util.zip.ZipEntry("EVIDENCE_BOUNDARY.json"));
                zip.write(boundary.toString().getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                zip.putNextEntry(new java.util.zip.ZipEntry("original-failure.txt"));
                PrintWriter stack=new PrintWriter(new OutputStreamWriter(zip,StandardCharsets.UTF_8));
                error.printStackTrace(stack);stack.flush();if(stack.checkError())throw new IOException("REPORT_RECOVERY_STACK_WRITE");zip.closeEntry();
                File request=ReportArchiveVerifierCP12.inside(root,"requests/"+requestId+".json");
                if(request.isFile())copyRecoveryMember(zip,request,"request.json",admitted);
                if(snapshot!=null)copyRecoveryMember(zip,snapshot,"snapshot.db",admitted);
                for(File file:originals){
                    if(!file.getName().matches("[A-Za-z][A-Za-z0-9]{0,63}\\.txt"))throw new IOException("REPORT_RECOVERY_OBSERVATION_PATH");
                    copyRecoveryMember(zip,ReportArchiveVerifierCP12.inside(observations,file.getName()),"observations/"+file.getName(),admitted);
                }
                zip.finish();zip.flush();fd.getFD().sync();
            }
            // Reopen every member: a partial ZIP is never offered to the provider.
            try(java.util.zip.ZipFile read=new java.util.zip.ZipFile(partial)){
                byte[] buffer=new byte[32768];Enumeration<? extends java.util.zip.ZipEntry> entries=read.entries();
                while(entries.hasMoreElements()){admitted.checkpoint();java.util.zip.ZipEntry entry=entries.nextElement();java.util.zip.CRC32 crc=new java.util.zip.CRC32();java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");long bytes=0;try(InputStream in=read.getInputStream(entry)){int n;while((n=in.read(buffer))!=-1){admitted.checkpoint();crc.update(buffer,0,n);digest.update(buffer,0,n);bytes=Math.addExact(bytes,n);}}if(bytes!=entry.getSize()||crc.getValue()!=entry.getCrc())throw new IOException("REPORT_RECOVERY_MEMBER_CRC");if(entry.getName().equals("snapshot.db")&&(job==null||bytes!=job.snapshotBytes||!job.snapshotSha.equals(ReportArchiveCP4.hex(digest.digest()))))throw new IOException("REPORT_RECOVERY_SNAPSHOT_HASH");}
            }
            admitted.checkpoint();String sha=ReportArchiveCP4.hash(partial,admitted);admitted.checkpoint();File archive=new File(directory,sha+".zip");
            if(archive.exists()){if(archive.length()!=partial.length()||!sha.equals(ReportArchiveCP4.hash(archive,()->true)))throw new IOException("REPORT_RECOVERY_HASH_CONFLICT");if(!partial.delete())throw new IOException("REPORT_RECOVERY_TEMP_REMOVE");}
            else if(!partial.renameTo(archive))throw new IOException("REPORT_RECOVERY_PUBLISH");
            JSONObject receipt=new JSONObject();receipt.put("sha256",sha);receipt.put("bytes",archive.length());receipt.put("scope","EXPORT_FAILURE_RECOVERY_ONLY");
            receipt.put("databaseIncluded",snapshot!=null);
            writeAtomic(new File(directory,"receipt.json"),receipt.toString());return receipt;
        }finally{if(partial.exists()&&!partial.delete())throw new IOException("REPORT_RECOVERY_TEMP_REMOVE");}
        }
    }
    private static void copyRecoveryMember(java.util.zip.ZipOutputStream zip,File source,String name,ReportIoR31.Artifact admitted)throws IOException {
        admitted.checkpoint();zip.putNextEntry(new java.util.zip.ZipEntry(name));try(InputStream in=new FileInputStream(source)){byte[] buffer=new byte[32768];int n;while((n=in.read(buffer))!=-1){admitted.checkpoint();zip.write(buffer,0,n);}}zip.closeEntry();
    }
    public static void addRecoveryReceipt(File root,String requestId,JSONObject ack)throws Exception {
        hash(requestId);File receipt=ReportArchiveVerifierCP12.inside(root,"recovery/"+requestId+"/receipt.json");
        if(receipt.isFile())ack.put("recovery",new JSONObject(readAtomic(receipt,4096)));
    }
    // The checkpoint timer and the report worker share the same exact
    // lowercase-hex format. Avoid compiling a pattern on every poll.
    static boolean validReportIdR35(String s){
        if(s==null||s.length()!=64)return false;
        for(int i=0;i<64;i++){
            char c=s.charAt(i);
            if(!(c>='0'&&c<='9'||c>='a'&&c<='f'))return false;
        }
        return true;
    }
    private static void hash(String s){if(!validReportIdR35(s))throw new IllegalArgumentException("REPORT_HASH");}
}
