package com.ethk3.novaonepro;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

import static org.junit.Assert.*;

/** Host-only two-JVM check. FileLock.isValid() alone cannot tell us if a peer was excluded. */
public final class ReportClaim35Host {
    private static boolean peer(File files,boolean abandon) throws Exception {
        ProcessBuilder builder=new ProcessBuilder(
                new File(System.getProperty("java.home"),"bin/java").getPath(),
                "-XX:ActiveProcessorCount=1","-cp",System.getProperty("java.class.path"),
                ReportClaim35Host.class.getName(),abandon?"abandon":"claim",files.getCanonicalPath());
        builder.redirectError(ProcessBuilder.Redirect.INHERIT);
        Process child=builder.start();
        try{
            assertTrue("no response from report peer",child.waitFor(20, TimeUnit.SECONDS));
            assertEquals(0,child.exitValue());
            String line=new String(child.getInputStream().readAllBytes(),StandardCharsets.UTF_8).trim();
            assertTrue(line,line.equals("OWNED")||line.equals("BUSY"));
            return line.equals("OWNED");
        }finally{
            if(child.isAlive())child.destroyForcibly();
        }
    }

    @Test public void localContentionKeepsTheKernelLockUntilRelease()throws Exception{
        File files=Files.createTempDirectory("rev35-report-claim-").toFile().getCanonicalFile();
        try(var owner=ReportJobJournalCP12.tryClaim(files)){
            assertNotNull(owner);
            assertFalse(peer(files,false));
            var waiter=new FutureTask<Boolean>(()->{
                try(var contender=ReportJobJournalCP12.tryClaim(files)){
                    return contender!=null;
                }
            });
            new Thread(waiter,"report-local-contender").start();
            assertFalse(waiter.get(15,TimeUnit.SECONDS));
            owner.assertOwned();
            assertFalse("a local retry released the process lock",peer(files,false));
        }
        assertTrue(peer(files,false));
    }

    @Test public void exitedProcessCannotKeepItsReportClaim()throws Exception{
        File files=Files.createTempDirectory("rev35-report-exit-").toFile().getCanonicalFile();
        assertTrue(peer(files,true));
        try(var reclaimed=ReportJobJournalCP12.tryClaim(files)){
            assertNotNull(reclaimed);
            assertFalse(peer(files,false));
            reclaimed.assertOwned();
        }
        assertTrue(peer(files,false));
    }

    public static void main(String[] args)throws Exception{
        if(args.length!=2||!("abandon".equals(args[0])||"claim".equals(args[0])))
            throw new IllegalArgumentException("expected mode and disposable report directory");
        var claim=ReportJobJournalCP12.tryClaim(new File(args[1]));
        if(claim==null){System.out.println("BUSY");return;}
        claim.assertOwned();
        // In the crash-recovery case only process exit releases the descriptor.
        if(!"abandon".equals(args[0]))claim.close();
        System.out.println("OWNED");
    }
}
