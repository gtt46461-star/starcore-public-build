package com.ethk3.novaonepro;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.lang.management.ManagementFactory;
import org.junit.Test;
import static org.junit.Assert.*;

/** Disposable host control directory. No user report or Android storage is opened. */
public final class CancelProbe35Host {
    private static final String R="ab".repeat(32),T="01".repeat(32);
    static final class Root extends File {
        int roots;
        Root() throws IOException {super(Files.createTempDirectory("r35-cancel-").toRealPath().toString());}
        @Override public String getCanonicalPath()throws IOException{roots++;return super.getCanonicalPath();}
    }
    @Test public void commonControlIdentityReadsOneMarkerAndObservesTheNextPoll()throws Exception{
        Root root=new Root();
        assertFalse(ReportTaskControlR69.cancelled(root,R,R));
        int first=root.roots;
        assertFalse(ReportTaskControlR69.cancelled(root,R,T));
        assertTrue(Files.createDirectory(root.toPath().resolve("control-r69")).toFile().isDirectory());
        File marker=new File(root,"control-r69/cancel-"+T+".json");
        Files.writeString(marker.toPath(),"{\"requestId\":\""+T+"\"}");
        assertTrue(ReportTaskControlR69.cancelled(root,R,T));
        assertFalse(ReportTaskControlR69.cancelled(root,R,R));
        assertTrue(ReportTaskControlR69.cancelled(root,T,T));
        assertTrue(ReportTaskControlR69.cancelled(new File(root.getPath()),T,R));
        Files.writeString(marker.toPath(),"{\"requestId\":\""+R+"\"}");
        assertThrows(IOException.class,()->ReportTaskControlR69.cancelled(root,R,T));
        assertEquals("duplicate request and transfer names must resolve once",1,first);
    }
    @Test public void exactIdentitiesAreRequiredBeforeResolvingEitherMarker()throws Exception{
        Root root=new Root();
        Files.createDirectory(root.toPath().resolve("control-r69"));
        Files.writeString(new File(root,"control-r69/cancel-"+R+".json").toPath(),"{\"requestId\":\""+R+"\"}");
        for(String bad:new String[]{null,"",T+"a",R.toUpperCase(Locale.ROOT),T.substring(1),"../"+T,"８"+T.substring(1),T+"\n","g"+T.substring(1)}){
            assertThrows(IOException.class,()->ReportTaskControlR69.cancelled(root,R,bad));
            assertThrows(IOException.class,()->ReportTaskControlR69.cancelled(root,bad,T));
            assertThrows(IllegalArgumentException.class,()->ReportJobJournalCP12.isCancellationRequested(root,bad));
        }
        assertTrue(ReportTaskControlR69.cancelled(root,R,T));
    }
    @Test public void symlinkSwapBusyLeaseAndLegacyCommandsRemainVisible()throws Exception{
        Root root=new Root();
        var file=new File(root,"cancel-command.lock");
        try(var io=new RandomAccessFile(file,"rw");var lease=io.getChannel().lock()){
            var e=assertThrows(ReportJobJournalCP12.CancellationLockBusyR334.class,
                    ()->ReportJobJournalCP12.isCancellationRequested(root,T));
            assertEquals("READ",e.operation);
            assertEquals("FILE",e.layer);
            assertTrue(lease.isValid());
        }
        assertFalse(ReportJobJournalCP12.isCancellationRequested(root,T));
        Files.writeString(root.toPath().resolve("cancel.json"),"{\"jobId\":\""+T+"\",\"cancel\":true}");
        assertTrue(ReportJobJournalCP12.isCancellationRequested(new File(root.getPath()),T));
        assertFalse(ReportJobJournalCP12.isCancellationRequested(root,R));
        var commands=Files.createDirectory(root.toPath().resolve("cancel-commands"));
        Files.writeString(commands.resolve(R+".json"),"{\"jobId\":\""+R+"\",\"cancel\":true}");
        assertTrue(ReportJobJournalCP12.isCancellationRequested(root,R));
        var other=Files.createTempDirectory("r35-cancel-elsewhere");
        Files.createSymbolicLink(root.toPath().resolve("control-r69"),other);
        assertThrows(IOException.class,()->ReportTaskControlR69.cancelled(root,R,R));
    }
    @Test public void hotPathStillReadsEveryTime()throws Exception{
        Root root=new Root();
        var clock=ManagementFactory.getThreadMXBean();
        for(int pass=0;pass<5;pass++){
            long start=System.nanoTime(),cpu=clock.getCurrentThreadCpuTime();
            for(int i=0;i<200;i++){
                assertFalse(ReportTaskControlR69.cancelled(root,R,R));
                assertFalse(ReportJobJournalCP12.isCancellationRequested(root,R));
            }
            System.out.println("R35_CONTROL cost200 wallNs="+(System.nanoTime()-start)+" cpuNs="+
                (clock.getCurrentThreadCpuTime()-cpu)+" rootLookups="+root.roots);
            root.roots=0;
        }
    }
}
