package com.ethk3.novaonepro;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Synthetic assembly, using the real publication reader and private job after process reopen. */
public final class LegacyDelivery35AndroidTest {
    private static void publish(File dir, String expected, String actual, boolean legacy) throws Exception {
        var job=ReportCustodyR35.job(dir);
        String page="catalog-0001.jsonl",body="synthetic";
        String hash=V51ChecksumEngine.sha256(body);
        JSONObject receipt=new JSONObject().put("jobId",job.jobId).put("snapshotSha256",job.snapshotSha)
                .put("rawEvidence",false).put("reportSha256",hash)
                .put("catalogPages",1).put("catalogHashXor",V51ChecksumEngine.sha256(page+(char)0+hash));
        if(!legacy)receipt.put("legacyReportSha256R35",V51ChecksumEngine.sha256(expected));
        String sealed=receipt.toString();
        ReportJobJournalCP12.writeAtomic(new File(dir,ReportSemanticVerifierR31.RECEIPT),sealed);
        File zip=new File(dir,"delivery/fixture.zip");
        assertTrue(zip.getParentFile().isDirectory()||zip.getParentFile().mkdirs());
        try(var stream=new ZipOutputStream(new FileOutputStream(zip))){
            for(String name:new String[]{"R30_REPORT.json","R30_REPORT.md",ReportSemanticVerifierR31.RECEIPT,
                    "REPORT_DETAILS.txt","R26_REPORT.json","R27_REPORT.md","R26_POLICY_IDENTITIES.jsonl",
                    "R26_FROZEN_SURFACE.json","STORAGE_CENSUS.txt","DIAGNOSTIC_SCOPE.json",page}){
                stream.putNextEntry(new ZipEntry(name));
                String text=name.equals(ReportSemanticVerifierR31.RECEIPT)?sealed:
                        name.equals("R26_REPORT.json")?actual:body;
                stream.write(text.getBytes(StandardCharsets.UTF_8));
                stream.closeEntry();
            }
        }
        JSONObject file=new JSONObject().put("path","delivery/fixture.zip").put("bytes",zip.length())
                .put("sha256",ReportArchiveCP4.hash(zip));
        ReportJobJournalCP12.writeAtomic(new File(dir,"delivery/index.json"),new JSONObject().put("jobId",job.jobId)
                .put("format","SCREPORT_SINGLE_ZIP_R992").put("files",new JSONArray().put(file)).toString());
    }
    @Test public void differentRenderedReportCannotBeSharedOrRetired() throws Exception {
        File files=ReportCustody35Test.home();
        try {
            File dir=ReportCustody35Test.fixture(files,"READY_TO_SHARE");
            var job=ReportCustodyR35.job(dir);
            String current=new JSONObject().put("snapshotHash",job.snapshotSha).toString();
            String older=new JSONObject().put("snapshotHash",V51ChecksumEngine.sha256("previous-job")).toString();
            File original=new File(dir,"R26_REPORT.json");
            ReportJobJournalCP12.writeAtomic(original,current);
            publish(dir,current,current,false);
            ReportSemanticVerifierR31.verifyDelivery(dir,ReportCustodyR35.job(dir),()->true);
            publish(dir,current,older,false);
            IOException error=assertThrows(IOException.class,()->ReportSemanticVerifierR31.verifyDelivery(
                    dir,ReportCustodyR35.job(dir),()->true));
            assertTrue(error.getMessage(),error.getMessage().contains("ZIP_R26_DIGEST"));
            assertThrows(IOException.class,()->ReportSemanticVerifierR31.retireVerifiedCopiesR35(
                    dir,ReportCustodyR35.job(dir),()->true));
            assertEquals(current,ReportJobJournalCP12.readAtomic(original,1024));
            assertEquals(job.snapshotSha,ReportArchiveCP4.hash(new File(dir,"snapshot.db")));
            publish(dir,current,current,true);
            ReportSemanticVerifierR31.verifyDelivery(dir,ReportCustodyR35.job(dir),()->true);
        } finally {ReportBudgetSU2.deleteTree(files);}
    }
}
