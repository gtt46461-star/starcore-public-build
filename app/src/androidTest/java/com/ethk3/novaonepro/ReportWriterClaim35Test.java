package com.ethk3.novaonepro;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import org.junit.Test;

import static com.ethk3.novaonepro.ReportJobJournalCP12.tryClaim;
import static org.junit.Assert.*;

public final class ReportWriterClaim35Test {
    private static File directory()throws IOException{
        return Files.createTempDirectory("r35-report-writer-").toFile().getCanonicalFile();
    }

    @Test public void failedOpenCanRetryAndStaleCloseCannotRetireNewOwner()throws Exception{
        File files=directory();
        File obstruction=new File(ReportDirectoriesCP12.root(files),"job.lock");
        assertTrue(obstruction.mkdir());
        assertThrows(IOException.class,()->tryClaim(files));
        assertTrue(obstruction.delete());
        ReportJobJournalCP12 old=tryClaim(files);
        assertNotNull(old);
        old.close();
        try(var fresh=tryClaim(files)){
            assertNotNull(fresh);
            old.close();
            assertThrows(IOException.class,old::assertOwned);
            assertNull(tryClaim(files));
            fresh.assertOwned();
        }
    }

    @Test public void canonicalDirectoryIsExclusiveButOtherFoldersStayIndependent()throws Exception{
        File files=directory();
        File alias=new File(new File(files.getParentFile(),"."),files.getName());
        try(var first=tryClaim(files);var second=tryClaim(directory())){
            assertNotNull(first);
            assertNotNull(second);
            assertNull(tryClaim(alias));
            first.assertOwned();
            second.assertOwned();
        }
        try(var reopened=tryClaim(alias)){assertNotNull(reopened);}
    }

    @Test public void simultaneousWritersHandOffOnlyAfterOwnerCloses()throws Exception{
        File files=directory();
        var pool=Executors.newFixedThreadPool(6);
        var start=new CountDownLatch(1);
        var attempts=new ArrayList<Future<ReportJobJournalCP12>>();
        var owners=new ArrayList<ReportJobJournalCP12>();
        try{
            for(int i=0;i<6;++i)attempts.add(pool.submit(()->{start.await();return tryClaim(files);}));
            start.countDown();
            for(var attempt:attempts){
                var owner=attempt.get(20,TimeUnit.SECONDS);
                if(owner!=null)owners.add(owner);
            }
            assertEquals(1,owners.size());
            owners.get(0).assertOwned();
            assertNull(tryClaim(files));
        }finally{
            pool.shutdownNow();
            for(var owner:owners)owner.close();
        }
        try(var restarted=tryClaim(files)){assertNotNull(restarted);}
    }
}
