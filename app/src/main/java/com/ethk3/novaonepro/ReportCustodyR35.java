package com.ethk3.novaonepro;

import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** Only the existing export owner may resume a failed FULL_REPORT. A delivery
 * can repair a lost pointer, or a complete input set can re-enter the ordinary
 * queue. Neither action takes another snapshot or grants deletion authority. */
final class ReportCustodyR35 {
    private static final String RETRY="custody-r35.json";
    static final String ORIGINAL="original-failure-r35.json";
    private static final long WAIT=600_000L;
    private ReportCustodyR35(){}

    private static File file(File dir,String path)throws IOException{
        return ReportArchiveVerifierCP12.inside(dir,path);
    }
    static boolean frozen(File dir)throws IOException{
        for(String name:new String[]{"snapshot.db","snapshot.db-wal","inputs-complete.json","training-requests-r344.jsonl",
                "attachments.jsonl","source-manifest.json","delivery/index.json",ORIGINAL})
            if(file(dir,name).exists())return true;
        return false;
    }
    static ReportJobJournalCP12.Job job(File dir)throws Exception{
        if(!dir.getName().matches("[0-9a-f]{64}")||!dir.getAbsoluteFile().equals(dir.getCanonicalFile()))
            throw new IOException("R35_REPORT_JOB_PATH");
        ReportJobJournalCP12.Job state=ReportJobJournalCP12.Job.parse(
                ReportJobJournalCP12.readAtomic(file(dir,"job.json"),65536));
        if(!state.jobId.equals(dir.getName()))throw new IOException("R35_REPORT_IDENTITY");
        return state;
    }
    private static boolean candidate(File dir,ReportJobJournalCP12.Job state)throws IOException{
        return "FULL_REPORT".equals(state.mode)&&"FAILED".equals(state.stage)&&file(dir,"snapshot.db").isFile()
                &&(file(dir,"published.json").isFile()||file(dir,"delivery/index.json").isFile()
                ||file(dir,"inputs-complete.json").isFile());
    }
    /** Metadata changes wake a protected job. Reclassification checks actual
     * bytes under the journal lease, never this scheduling hint. */
    private static String hint(File dir,ReportJobJournalCP12.Job state)throws IOException{
        StringBuilder key=new StringBuilder(state.jobId).append('|').append(state.revision);
        for(String name:new String[]{"inputs-complete.json","snapshot.db","delivery/index.json",
                "published.json",ReportSemanticVerifierR31.RECEIPT,"attachments.jsonl","source-manifest.json"}){
            File f=file(dir,name);key.append('|').append(f.length()).append('/').append(f.lastModified());
        }
        return V51ChecksumEngine.sha256(key.toString());
    }
    static long delay(File dir,long now){
        try{
            if(!dir.isDirectory()||!new File(dir,"snapshot.db").isFile())return -1;
            ReportJobJournalCP12.Job state=job(dir);
            if("READY_TO_SHARE".equals(state.stage)&&file(dir,"published.json").isFile()
                    &&!file(dir,"cleanup-r31.json").exists())return 0;
            if(!candidate(dir,state))return -1;
            File retry=file(dir,RETRY);
            if(!retry.exists())return 0;
            JSONObject last=new JSONObject(ReportJobJournalCP12.readAtomic(retry,4096));
            if(!state.jobId.equals(last.getString("jobId"))||!hint(dir,state).equals(last.getString("hint")))return 0;
            if(!last.getBoolean("retry"))return -1;
            return Math.max(0L,Math.min(WAIT,last.getLong("next")-now));
        }catch(Exception unknown){return -1;}
    }
    private static void retain(File dir,ReportJobJournalCP12.Job job,String reason,boolean retry)throws Exception{
        long now=System.currentTimeMillis();
        JSONObject next=new JSONObject().put("jobId",job.jobId).put("hint",hint(dir,job)).put("retry",retry)
                .put("reason",reason).put("snapshotSha256",job.snapshotSha).put("detected",now)
                .put("next",now+WAIT).put("protectedBytes",file(dir,"snapshot.db").length());
        File prior=file(dir,RETRY);
        if(prior.isFile())try{
            JSONObject old=new JSONObject(ReportJobJournalCP12.readAtomic(prior,4096));
            if(job.jobId.equals(old.getString("jobId")))next.put("firstReason",old.optString("firstReason",old.optString("reason")));
        }catch(Exception uncertain){throw new IOException("R35_CUSTODY_RECORD_UNREADABLE",uncertain);}
        ReportJobJournalCP12.writeAtomic(prior,next.toString());
    }

    static boolean reconcileOne(ReportJobJournalCP12 journal,ReportNativeCP4.Control control)throws Exception{
        journal.assertOwned();
        File root=journal.root();
        if(ReportInputsLeaseCP12.currentThreadHoldsInput()||ReportRequestQueueCP12.head(root)!=null)return false;
        File[] dirs=DirectoryCursorR31.children(new File(root,"jobs"),1024);
        Arrays.sort(dirs,Comparator.comparingLong(File::lastModified).thenComparing(File::getName));
        for(File dir:dirs){
            if(delay(dir,System.currentTimeMillis())!=0)continue;
            ReportJobJournalCP12.Job state=job(dir);
            if("READY_TO_SHARE".equals(state.stage)){
                ReportCleanupR31.enqueue(journal,state,"R35_RESTART_ENROLL");return true;
            }
            try{
                if(!control.shouldContinue())throw new InterruptedIOException("R35_RECOVERY_CANCELLED");
                if(ReportJobJournalCP12.isCancellationRequested(root,state.requestId)
                        ||file(root,"control-r69/cancel-"+state.requestId+".json").exists()){
                    retain(dir,state,"CANCELLED_KEEP_ORIGINAL",false);return false;
                }
                if(!file(dir,"published.json").exists()&&file(dir,"delivery/index.json").isFile()){
                    ReportPublicationCP12.rebuildPointerR35(journal,dir,state,control);
                }
                if(file(dir,"published.json").exists()){
                    if(!journal.recoverSealedPublicationR344(state,control))
                        throw new IOException("R35_INCOMPLETE_SEALED_DELIVERY");
                    ReportCleanupR31.enqueue(journal,state,"R35_SEALED_RESTORED");
                    return true;
                }
                if(!ReleaseManifestR926.MANIFEST_SHA256.equals(state.releaseHash))
                    throw new IOException("R35_ORIGINAL_BUILD_REQUIRED");
                JSONObject request=new JSONObject(ReportJobJournalCP12.readAtomic(
                        file(root,"requests/"+state.requestId+".json"),65536));
                if(!state.requestId.equals(request.getString("requestId"))||!state.mode.equals(request.getString("mode"))
                        ||!state.releaseHash.equals(request.getString("releaseHash"))||!(request.get("includeRawEvidence") instanceof Boolean))
                    throw new IOException("R35_REQUEST_CHANGED");
                try(ReportPublicationCP12.Lease pin=ReportPublicationCP12.shared(dir)){
                    File snapshot=file(dir,"snapshot.db");
                    long minimum=ReportPhaseBudgetR31.initial(1);
                    if(snapshot.getUsableSpace()<minimum)throw new IOException("R35_STORAGE_REQUIRED_"+minimum);
                    if(snapshot.length()!=state.snapshotBytes||!state.snapshotSha.equals(ReportArchiveCP4.hash(snapshot,control))
                            ||!ReportAttachmentClosureCP12.isComplete(dir,state.snapshotSha,control))
                        throw new IOException("R35_UNVERIFIED_FROZEN_INPUTS");
                    JSONObject source=new JSONObject(ReportCoverageR24.readSource(file(dir,"source-manifest.json")));
                    if(!state.snapshotSha.equals(source.getString("snapshotSha256"))
                            ||request.getBoolean("includeRawEvidence")!=source.getBoolean("rawEvidenceIncluded")
                            ||!BuildConfig.SOURCE_COMMIT_R26.equals(source.getString("sourceCommit")))
                        throw new IOException("R35_FROZEN_PROFILE_CHANGED");
                    // Preserve failure and retry counters. One extra admission per
                    // original is allowed, including a crash before enqueue.
                    File original=file(dir,ORIGINAL);
                    if(!original.isFile())ReportJobJournalCP12.writeAtomic(original,state.json().toString());
                    ReportJobJournalCP12.Job previous=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(original,65536));
                    if(!previous.jobId.equals(state.jobId)||previous.revision!=state.revision||!"FAILED".equals(previous.stage)
                            ||!previous.snapshotSha.equals(state.snapshotSha)||!previous.requestId.equals(state.requestId))
                        throw new IOException("R35_RETRY_ALREADY_ATTEMPTED");
                    if(!control.shouldContinue())throw new InterruptedIOException("R35_RECOVERY_CANCELLED");
                    if(ReportJobJournalCP12.isCancellationRequested(root,state.requestId))
                        throw new IOException("R35_CANCELLED");
                    ReportRequestQueueCP12.enqueue(root,state.requestId,state.mode);
                    retain(dir,state,"SAME_SNAPSHOT_ENQUEUED",false);
                    return true;
                }
            }catch(InterruptedIOException stop){throw stop;}
            catch(Exception failure){
                String code=String.valueOf(failure.getMessage());
                if(!code.matches("[A-Z0-9_]{1,120}"))code=failure.getClass().getSimpleName();
                retain(dir,state,code,code.startsWith("R35_STORAGE_REQUIRED_")||failure instanceof StorageBudgetR31.Rejected
                        ||failure instanceof ReportPublicationCP12.ShareBusyR31);
            }
            return false;
        }
        return false;
    }
    static void verifyRetry(File directory,ReportJobJournalCP12.Job job,boolean snapshot,boolean inputs)throws Exception{
        File original=file(directory,ORIGINAL);
        if(!original.exists())return;
        ReportJobJournalCP12.Job failed=ReportJobJournalCP12.Job.parse(ReportJobJournalCP12.readAtomic(original,65536));
        if(!snapshot||!inputs||!job.jobId.equals(failed.jobId)||!job.snapshotSha.equals(failed.snapshotSha)
                ||job.snapshotBytes!=failed.snapshotBytes||!job.releaseHash.equals(failed.releaseHash)
                ||!job.requestId.equals(failed.requestId)||!"FAILED".equals(failed.stage))
            throw new IOException("R35_RETRY_ORIGINAL_CHANGED");
    }
}
