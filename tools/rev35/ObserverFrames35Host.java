package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.OwnerFramesR35;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ObserverFrames35Host {
    private static String stalledCall(CountDownLatch release,CountDownLatch exited,AtomicInteger requests) {
        try{
            OwnerFramesR35.readerBoundary();
            while(release.getCount()!=0){
                try{release.await();}catch(InterruptedException interrupt){requests.incrementAndGet();}
            }
            return "TOO_LATE";
        }finally{exited.countDown();}
    }

    @Test public void timeoutKeepsTheCallSiteUntilItsActualExitAndTheOtherSlotStillWorks()throws Exception{
        File dir=Files.createTempDirectory("r35-observation").toFile().getCanonicalFile();
        JSONObject observation=new JSONObject();
        String id="0".repeat(64);
        CountDownLatch release=new CountDownLatch(1),exited=new CountDownLatch(1);
        AtomicInteger requests=new AtomicInteger();
        try{
            long start=System.nanoTime();
            ReportJobJournalCP12.collectObservation(dir,id,observation,"frozen",
                    ()->stalledCall(release,exited,requests));
            long elapsed=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);
            assertTrue(elapsed>=5000);
            assertEquals(1L,exited.getCount());
            assertEquals("OBSERVATION_TIMEOUT",observation.getString("frozen"));
            String trace=observation.getString("frozenError");
            if(observation.has("fullObservations")){
                JSONObject ref=observation.getJSONArray("fullObservations").getJSONObject(0);
                assertEquals("frozenError",ref.getString("key"));
                File file=ReportArchiveVerifierCP12.inside(dir,ref.getString("path"));
                assertEquals(ref.getLong("bytes"),file.length());
                assertEquals(ref.getString("sha256"),ReportArchiveCP4.hash(file));
                trace=Files.readString(file.toPath());
            }
            assertTrue(trace.startsWith("OBSERVATION_TIMEOUT_AFTER_MS=5000"));
            assertTrue(trace.contains("OWNER_SAMPLE|nanoTime="));
            assertTrue(trace.contains("ObserverFrames35Host.stalledCall"));
            assertFalse(trace.contains("TOO_LATE"));
            System.out.println("R35_TIMEOUT elapsed="+elapsed+" frames="+trace.lines().count()
                    +" file="+observation.has("fullObservations"));
            ReportJobJournalCP12.collectObservation(dir,id,observation,"available",()->"ACTUAL");
            assertEquals("ACTUAL",observation.getString("available"));
            assertFalse(observation.has("availableError"));
            assertEquals(1L,exited.getCount());
        }finally{
            release.countDown();
            assertTrue(exited.await(5,TimeUnit.SECONDS));
        }
        assertTrue(requests.get()>=1);
        assertEquals("OBSERVATION_TIMEOUT",observation.getString("frozen"));
        assertFalse(observation.toString().contains("TOO_LATE"));
    }
}
