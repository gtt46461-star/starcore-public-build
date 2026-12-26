package com.ethk3.novaonepro;

import java.io.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ReportCustody35Test {
    static final String ID=V51ChecksumEngine.sha256("s35-original");
    static final String VERSION=ReleaseManifestR926.MANIFEST_SHA256;
    static File home() throws IOException{
        File dir=File.createTempFile("s35-custody","tmp");
        assertTrue(dir.delete());assertTrue(dir.mkdir());return dir.getCanonicalFile();
    }
    static File fixture(File root,String stage) throws Exception{
        File dir=new File(root,"jobs/"+ID);assertTrue(dir.mkdirs());
        ReportJobJournalCP12.Job job=new ReportJobJournalCP12.Job(ID,ID,VERSION,"FULL_REPORT",1L);
        job.stage=stage;job.revision=5;job.lastReason="SYNTHETIC_INTERRUPTED";
        File original=new File(dir,"snapshot.db");
        try(FileOutputStream out=new FileOutputStream(original)){out.write(new byte[]{7,8,9,10});}
        job.snapshotSha=ReportArchiveCP4.hash(original);job.snapshotBytes=original.length();
        ReportJobJournalCP12.writeAtomic(new File(dir,"job.json"),job.json().toString());
        ReportJobJournalCP12.writeAtomic(new File(dir,"inputs-complete.json"),new JSONObject().put("snapshotSha256",job.snapshotSha).toString());
        ReportJobJournalCP12.writeAtomic(new File(root,"requests/"+ID+".json"),new JSONObject()
                .put("mode",job.mode).put("requestId",ID).put("releaseHash",VERSION).put("includeRawEvidence",true).toString());
        return dir;
    }
    @Test public void cancellationCannotDeleteUniqueSnapshotOrTrainingEvidence() throws Exception{
        File files=home();
        try{
            File dir=fixture(files,"CANCELLED");
            File body=new File(dir,"snapshot.db");
            File training=new File(dir,"training-requests-r344.jsonl");
            ReportJobJournalCP12.writeAtomic(training,"{}");
            String before=ReportArchiveCP4.hash(body);
            ReportPublicationCP12.cleanCancelledR30(dir);
            assertTrue("preserve sole original",body.isFile());
            assertEquals(before,ReportArchiveCP4.hash(body));assertTrue(training.isFile());
        }finally{ReportBudgetSU2.deleteTree(files);}
    }
    @Test public void failedWorkspaceHasIndependentRecoveryOpportunity() throws Exception{
        File files=home();
        try{
            File root=files;
            File directory=fixture(root,"FAILED");
            long delay=ReportCleanupR31.nextDelayMs(root);
            System.out.println("SYNTHETIC failed snapshot without publication nextDelayMs="+delay);
            assertTrue(delay>=0&&delay<=600000);
            assertTrue(new File(directory,"snapshot.db").isFile());
        }finally{ReportBudgetSU2.deleteTree(files);}
    }
    static Closeable budget(File data)throws Exception{
        if(System.getProperty("java.vm.name","").equalsIgnoreCase("Dalvik"))return ()->{};
        return ReportIoR31.hostFixture(data,new StorageBudgetR31(data,
                new StorageBudgetR31.Config(128L<<20,192L<<20,1L<<20,0,"HOST_R35"),File::getUsableSpace));
    }
    static void complete(File dir)throws Exception{
        var job=ReportCustodyR35.job(dir);
        JSONObject marker=new JSONObject().put("format","CP12_FIXED_INPUT_CLOSURE_V1").put("snapshotSha256",job.snapshotSha);
        for(String[] item:new String[][]{{"runtime-observation.json","observationSha256","{}"},
                {"attachments.jsonl","attachmentsSha256",""},
                {"source-manifest.json","sourceSha256",new JSONObject().put("snapshotSha256",job.snapshotSha)
                    .put("sourceCommit",BuildConfig.SOURCE_COMMIT_R26).put("rawEvidenceIncluded",true).toString()}}){
            File file=new File(dir,item[0]);ReportJobJournalCP12.writeAtomic(file,item[2]);
            marker.put(item[1],ReportArchiveCP4.hash(file));
        }
        ReportJobJournalCP12.writeAtomic(new File(dir,"inputs-complete.json"),marker.toString());
    }
    @Test public void unverifiedOriginalAndChangedRetryNeverRecopyOrClaimSuccess() throws Exception{
        for(String kind:new String[]{"valid","attachment","cancel","partial","profile","snapshot","stopped"}){
            File data=home(),files=new File(data,"files");assertTrue(files.mkdir());
            try(var grant=budget(data)){
                File root=ReportDirectoriesCP12.root(files),dir=fixture(root,"FAILED");
                complete(dir);
                switch(kind){
                    case "attachment":ReportJobJournalCP12.writeAtomic(new File(dir,"attachments.jsonl"),"changed");break;
                    case "cancel":ReportJobJournalCP12.requestCancellation(root,ID);break;
                    case "partial":ReportJobJournalCP12.writeAtomic(new File(dir,"delivery/index.json"),"{}");break;
                    case "profile":
                        File req=new File(root,"requests/"+ID+".json");
                        ReportJobJournalCP12.writeAtomic(req,new JSONObject(ReportJobJournalCP12.readAtomic(req,65536))
                                .put("includeRawEvidence",false).toString());break;
                    case "snapshot":ReportJobJournalCP12.writeAtomic(new File(dir,"snapshot.db"),"new");break;
                }
                String original=ReportArchiveCP4.hash(new File(dir,"snapshot.db"));
                try(var journal=ReportJobJournalCP12.tryClaim(files)){
                    assertNotNull(journal);assertNull(ReportJobJournalCP12.tryClaim(files));
                    if("stopped".equals(kind))assertThrows(InterruptedIOException.class,()->ReportCustodyR35.reconcileOne(journal,()->false));
                    else assertEquals(kind,"valid".equals(kind),ReportCustodyR35.reconcileOne(journal,()->true));
                }
                try(var restarted=ReportJobJournalCP12.tryClaim(files)){
                    assertEquals("FAILED",ReportCustodyR35.job(dir).stage);
                    assertEquals(original,ReportArchiveCP4.hash(new File(dir,"snapshot.db")));
                    assertFalse(new File(dir,"published.json").exists());
                    if("valid".equals(kind)){
                        assertEquals(ID,ReportRequestQueueCP12.head(root));
                        assertEquals(1,ReportRequestQueueCP12.pending(root).length());
                        assertFalse(ReportCustodyR35.reconcileOne(restarted,()->true));
                        assertTrue(new File(dir,ReportCustodyR35.ORIGINAL).exists());
                        var job=ReportCustodyR35.job(dir);
                        assertThrows(IOException.class,()->ReportCustodyR35.verifyRetry(dir,job,false,true));
                        ReportCustodyR35.verifyRetry(dir,job,true,true);
                        assertEquals("SYNTHETIC_INTERRUPTED",job.lastReason);
                    }else assertNull(ReportRequestQueueCP12.head(root));
                }
            }finally{ReportBudgetSU2.deleteTree(data);}
        }
    }
    @Test public void readerKeepsPrivateBytesUntilLeaseReleased() throws Exception{
        File files=home();
        try{
            File dir=fixture(files,"CANCELLED");File part=new File(dir,"phase.partial");
            ReportJobJournalCP12.writeAtomic(part,"unsent");
            try(var pin=ReportPublicationCP12.shared(dir)){
                assertThrows(IOException.class,()->ReportPublicationCP12.cleanCancelledR30(dir));assertTrue(part.exists());
            }
            ReportPublicationCP12.cleanCancelledR30(dir);
            assertFalse(part.exists());assertTrue(new File(dir,"snapshot.db").exists());
        }finally{ReportBudgetSU2.deleteTree(files);}
    }

    @Test public void reverifyZipBeforeReclaimAndReadDeliveryAgainAfterRestart()throws Exception{
        File files=home();
        try{
            File dir=fixture(files,"READY_TO_SHARE");
            var job=ReportCustodyR35.job(dir);
            String page="catalog-0001.jsonl",body="synthetic";
            String hash=V51ChecksumEngine.sha256(body);
            File catalog=new File(dir,"catalog/"+page);
            ReportJobJournalCP12.writeAtomic(catalog,body);
            File unknown=new File(dir,"catalog/catalog-0023.jsonl");
            ReportJobJournalCP12.writeAtomic(unknown,"unique");
            String receipt=new JSONObject().put("jobId",ID).put("snapshotSha256",job.snapshotSha)
                    .put("rawEvidence",false).put("reportSha256",hash)
                    .put("catalogPages",1).put("catalogHashXor",V51ChecksumEngine.sha256(page+(char)0+hash)).toString();
            ReportJobJournalCP12.writeAtomic(new File(dir,ReportSemanticVerifierR31.RECEIPT),receipt);
            File zip=new File(dir,"delivery/fixture.zip");
            assertTrue(zip.getParentFile().mkdirs());
            try(var out=new java.util.zip.ZipOutputStream(new FileOutputStream(zip))){
                for(String name:new String[]{"R30_REPORT.json","R30_REPORT.md",ReportSemanticVerifierR31.RECEIPT,
                        "REPORT_DETAILS.txt","R26_REPORT.json","R27_REPORT.md","R26_POLICY_IDENTITIES.jsonl",
                        "R26_FROZEN_SURFACE.json","STORAGE_CENSUS.txt","DIAGNOSTIC_SCOPE.json",page}){
                    out.putNextEntry(new java.util.zip.ZipEntry(name));
                    out.write((name.equals(ReportSemanticVerifierR31.RECEIPT)?receipt:body).getBytes("UTF-8"));
                    out.closeEntry();
                }
            }
            JSONObject rendered=new JSONObject().put("path","delivery/fixture.zip").put("bytes",zip.length())
                    .put("sha256",ReportArchiveCP4.hash(zip));
            ReportJobJournalCP12.writeAtomic(new File(dir,"delivery/index.json"),new JSONObject().put("jobId",ID)
                    .put("format","SCREPORT_SINGLE_ZIP_R992").put("files",new org.json.JSONArray().put(rendered)).toString());
            File report=new File(dir,"R30_REPORT.json");
            ReportJobJournalCP12.writeAtomic(report,"newer");
            assertThrows(IOException.class,()->ReportSemanticVerifierR31.retireVerifiedCopiesR35(dir,job,()->true));
            assertTrue(catalog.isFile());assertTrue(report.isFile());
            ReportJobJournalCP12.writeAtomic(report,body);
            long[] counts=ReportSemanticVerifierR31.retireVerifiedCopiesR35(dir,job,()->true);
            assertEquals(2,counts[1]);assertEquals(2L*body.length(),counts[2]);
            assertTrue(unknown.isFile());assertFalse(catalog.exists());assertFalse(report.exists());
            ReportSemanticVerifierR31.verifyDelivery(dir,ReportCustodyR35.job(dir),()->true);
            assertEquals(0,ReportSemanticVerifierR31.retireVerifiedCopiesR35(dir,job,()->true)[1]);
            try(FileOutputStream corrupt=new FileOutputStream(zip,true)){corrupt.write(33);}
            assertThrows(IOException.class,()->ReportSemanticVerifierR31.retireVerifiedCopiesR35(dir,job,()->true));
            assertTrue(unknown.isFile());assertTrue(new File(dir,"snapshot.db").isFile());
        }finally{ReportBudgetSU2.deleteTree(files);}
    }
}
