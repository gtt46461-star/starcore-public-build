package com.ethk3.novaonepro;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ReportJobJournalCP12.*;

/** Real files, lock handoff and durable job parsing. No ZIP completeness claims here. */
public class ReportOwnerPointerR24AndroidTest {
    static String id(String value){return V51ChecksumEngine.sha256(value);}
    static File sandbox()throws IOException{
        return Files.createTempDirectory("r24-report-pointers").toFile().getCanonicalFile();
    }
    static String read(File f)throws Exception{return readAtomic(f,4096);}
    static String selected(File f)throws Exception{return new JSONObject(read(f)).getString("jobId");}
    static ReportJobJournalCP12 claim(File files)throws Exception{
        ReportJobJournalCP12 owner=tryClaim(files);
        assertNotNull(owner);
        return owner;
    }

    @Test public void aBackgroundPageNeverReplacesTheExportAfterPauseOrRestart()throws Exception{
        File files=sandbox(),export,worker;
        String first=id("report"),page=id("retention"),release=id("version"),old;
        try(ReportJobJournalCP12 j=claim(files)){
            assertNull(tryClaim(files));
            assertNull(j.current());
            export=new File(j.root(),EXPORT_R24);worker=new File(j.root(),OWNER_R24);
            Job user=j.recoverOrCreateR31(first,release,"FULL_REPORT");
            old=read(export);
            assertEquals(user.jobId,selected(worker));
            Job retention=j.recoverOrCreateR31(page,release,"RETENTION_PAGE");
            assertEquals(old,read(export));assertEquals(retention.jobId,selected(worker));
            assertEquals(first,latestFullReport(j.root()).jobId);
            assertThrows(IOException.class,()->j.recoverOrCreateR31(page,release,"FULL_REPORT"));
            assertThrows(IOException.class,()->j.recoverOrCreateR31(first,id("wrong"),"FULL_REPORT"));
            j.transition(retention,Stage.PAUSED,System.currentTimeMillis());
        }
        try(ReportJobJournalCP12 j=claim(files)){
            assertEquals("PAUSED",j.current().stage);assertEquals(page,j.current().jobId);
            assertEquals(old,read(export));
            j.recoverOrCreateR31(first,release,"FULL_REPORT");
            assertEquals(first,j.current().jobId);assertEquals(old,read(export));
            assertEquals("PAUSED",j.recoverOrCreateR31(page,release,"RETENTION_PAGE").stage);
            assertEquals(page,j.current().jobId);
            j.forgetCurrent(first);
            assertFalse(export.exists());assertEquals(page,j.current().jobId);
            j.forgetCurrent(page);
            assertNull(j.current());assertFalse(worker.exists());
        }
    }

    @Test public void legacyRetentionMigratesWithoutCreatingASecondRequest()throws Exception{
        File files=sandbox(),export,worker,requests;
        String value,old,job=id("new"),page=id("page"),release=id("r");
        try(ReportJobJournalCP12 j=claim(files)){
            export=new File(j.root(),EXPORT_R24);worker=new File(j.root(),OWNER_R24);
            requests=new File(j.root(),"jobs");
            j.create(new Job(id("old"),id("old-request"),release,"FULL_REPORT",10));
            j.create(new Job(job,id("new-request"),release,"FULL_REPORT",20));
            old=read(export);
            j.create(new Job(page,id("page-request"),release,"RETENTION_PAGE",30));
            value=read(worker);
            // Previous releases had a single locator pointing at the last page.
            writeAtomic(export,value);assertTrue(worker.delete());
        }
        try(ReportJobJournalCP12 j=claim(files)){
            assertEquals(page,j.current().jobId);
            assertEquals(value,read(worker));assertEquals(old,read(export));
            assertEquals(job,latestFullReport(j.root()).jobId);
            assertEquals(3,requests.list().length);
            // Crash following the authoritative rename, before the second rename.
            writeAtomic(export,value);
        }
        try(ReportJobJournalCP12 j=claim(files)){
            assertEquals(page,j.current().jobId);assertEquals(old,read(export));
            Job selected=j.recoverOrCreateR31(id("new-request"),release,"FULL_REPORT");
            assertEquals(job,selected.jobId);assertTrue(export.delete());
        }
        try(ReportJobJournalCP12 j=claim(files)){
            assertEquals(job,j.current().jobId);assertEquals(old,read(export));
            assertEquals(3,requests.list().length);
            assertEquals(id("new-request"),j.current().requestId);
        }
    }

    @Test public void aRetentionOnlyStoreStaysEmptyAndWrongRequestIsQuarantined()throws Exception{
        File files=sandbox();
        try(ReportJobJournalCP12 j=claim(files)){
            File export=new File(j.root(),EXPORT_R24),worker=new File(j.root(),OWNER_R24);
            Job page=j.recoverOrCreateR31(id("background"),id("v"),"RETENTION_PAGE");
            assertFalse(export.exists());
            writeAtomic(export,read(worker));assertTrue(worker.delete());
            assertEquals(page.jobId,j.current().jobId);assertFalse(export.exists());
            File body=new File(j.directory(page),"job.json");
            String original=readAtomic(body,MAX_JSON);
            String forged=new JSONObject(read(worker)).put("requestId",id("misbound")).toString();
            writeAtomic(worker,forged);
            assertNull(j.current());assertFalse(worker.exists());assertFalse(export.exists());
            File[] evidence=new File(j.root(),"quarantine").listFiles();
            assertNotNull(evidence);assertEquals(1,evidence.length);
            assertEquals(forged,new JSONObject(read(evidence[0])).getString("originalPointer"));
            assertEquals(original,readAtomic(body,MAX_JSON));
            assertEquals(page.jobId,j.recoverOrCreateR31(page.requestId,page.releaseHash,page.mode).jobId);
        }
    }

    @Test public void concurrentDiagnosticsPinTheCommittedInodeAndLeaveThePendingRenameAlone()throws Exception{
        File files=sandbox();
        try(ReportJobJournalCP12 j=claim(files)){
            Job user=j.recoverOrCreateR31(id("user"),id("release"),"FULL_REPORT");
            for(String path:new String[]{OWNER_R24,EXPORT_R24}){
                File committed=new File(j.root(),path),pending=new File(j.root(),path+".new");
                String original=read(committed);
                byte[] partial="{\"requestId\":".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                Files.write(pending.toPath(),partial);
                assertEquals(user.jobId,selected(committed));
                assertEquals(user.requestId,new JSONObject(read(committed)).getString("requestId"));
                assertArrayEquals(partial,Files.readAllBytes(pending.toPath()));
                assertTrue(pending.delete());
                File backup=new File(j.root(),path+".bak");
                assertTrue(committed.renameTo(backup));
                assertEquals(original,read(committed));
                assertTrue(committed.isFile());
            }
            assertEquals(user.jobId,j.current().jobId);
        }
    }
}
