package com.ethk3.novaonepro;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ReportJobJournalCP12.*;

public class DeliveryLeaseR24AndroidTest {
    private static final long NOW=1797352000123L;
    private static final String ID=V51ChecksumEngine.sha256("lease-job");
    private static File ready(String stage)throws Exception {
        File root=Files.createTempDirectory("r24-delivery-lease").toFile().getCanonicalFile();
        File job=new File(root,ID);
        assertTrue(new File(job,"delivery").mkdirs());
        Job state=new Job(ID,ID,ID,"FULL_REPORT",NOW-1);
        state.manifestSha=V51ChecksumEngine.sha256("contract");
        state.stage=stage;
        writeAtomic(new File(job,"job.json"),state.json().toString());
        JSONObject idx=new JSONObject().put("jobId",ID).put("manifestSha256",state.manifestSha)
                .put("evidenceComplete",false).put("checksComplete",false).put("allChecksPassed",false);
        File index=new File(job,"delivery/index.json");
        writeAtomic(index,idx.toString());
        writeAtomic(new File(job,"published.json"),new JSONObject()
                .put("deliveryIndexSha256",ReportArchiveCP4.hash(index,()->true)).toString());
        return job;
    }
    private static void assertUnpinned(File job)throws Exception{
        try(RandomAccessFile io=new RandomAccessFile(new File(job,"share.lock"),"rw");
            FileLock lock=io.getChannel().tryLock()){
            assertNotNull(lock);
        }
    }

    @Test public void contentionDefersWithoutGrantThenReadsSamePublishedIndex()throws Exception {
        File job=ready("READY_TO_SHARE"),lease=new File(job,"share-until.json");
        try(RandomAccessFile io=new RandomAccessFile(new File(job,"share.lock"),"rw");
            FileLock lock=io.getChannel().tryLock()){
            assertNotNull(lock);
            IOException busy=assertThrows(ReportPublicationCP12.ShareBusyR31.class,
                    ()->ReportPublicationCP12.grantedDeliveryR24(job,NOW));
            assertTrue(ReportPublicationCP12.retryDelivery(busy));
            assertFalse(lease.exists());
        }
        try(ReportPublicationCP12.Lease other=ReportPublicationCP12.shared(job)){
            JSONObject index=ReportPublicationCP12.grantedDeliveryR24(job,NOW+1);
            assertEquals(ID,index.getString("jobId"));
            assertFalse(index.getBoolean("allChecksPassed"));
            assertEquals(NOW+1+86400000L,new JSONObject(readAtomic(lease,4096)).getLong("expiresWallMs"));
        }
        assertUnpinned(job);
    }

    @Test public void notReadyAndChangedIndexNeverGrantOrRetry()throws Exception {
        for(String stage:new String[]{"VERIFYING","READY_TO_SHARE"}){
            File job=ready(stage);
            if(stage.equals("READY_TO_SHARE")){
                File index=new File(job,"delivery/index.json");
                writeAtomic(index,new JSONObject(readAtomic(index,65536)).put("extra","modified").toString());
            }
            IOException denied=assertThrows(IOException.class,()->ReportPublicationCP12.grantedDeliveryR24(job,NOW));
            assertEquals(stage.equals("VERIFYING")?"REPORT_SHARE_NOT_READY":"REPORT_DELIVERY_INDEX_INTEGRITY",denied.getMessage());
            assertFalse(ReportPublicationCP12.retryDelivery(denied));
            assertFalse(new File(job,"share-until.json").exists());
            assertUnpinned(job);
        }
    }
}
