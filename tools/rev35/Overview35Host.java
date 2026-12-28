package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.util.Objects;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Reopen a private CP4 snapshot with its own clock, owner and runtime observation.
 * The host can verify the content, not a device's 20-second timing gate. */
public final class Overview35Host {
    @Test public void reopenOriginalRsec010()throws Exception {
        File dir=new File(Objects.requireNonNull(System.getenv("REV35_REPORT_DIR"),
                "private report directory required")).getCanonicalFile();
        int repeats=Integer.parseInt(System.getenv().getOrDefault("REV35_OVERVIEW_RUNS","1"));
        assertTrue(repeats>=1&&repeats<=10);
        String first=null;
        for(int run=0;run<repeats;run++){
            File output=run==0?dir:new File(dir,"reopen-"+run);
            if(run!=0){
                Files.createDirectory(output.toPath());
                // Only shared input is an immutable, hash-verified snapshot.
                Files.createLink(new File(output,"snapshot.db").toPath(),new File(dir,"snapshot.db").toPath());
            }
            String evidence=check(dir,output);
            if(run==0)first=evidence;
            else assertEquals(first,evidence);
        }
    }

    private static String check(File input,File dir)throws Exception {
        var source=Files.readString(new File(input,ReportCoverageR24.SOURCE).toPath());
        var observation=Files.readString(new File(input,"runtime-observation.json").toPath());
        var job=new JSONObject(Files.readString(new File(input,"job.json").toPath()));
        File path=new File(dir,"snapshot.db");
        var hash=ReportArchiveCP4.hash(path);
        assertEquals(new JSONObject(source).getString("snapshotSha256"),hash);
        assertEquals(job.getString("snapshotSha"),hash);
        var clock=ManagementFactory.getThreadMXBean();
        String digest;
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(path.toString(),null,SQLiteDatabase.OPEN_READONLY);
            ReportReadContextCP4 ctx=new ReportReadContextCP4(db,job.getString("jobId"),hash,job.getLong("snapshotWallMs"),
                    new ReportReadContextCP4.RuntimeObservationCP4(observation),
                    new ReportReadContextCP4.SourceManifestCP4(source),new CancellationSignal(),3L<<20)){
            long start=System.nanoTime(),cpu=clock.getCurrentThreadCpuTime();
            ctx.setCheckProgress(s->System.out.println("STEP "+(System.nanoTime()-start)+" "+(clock.getCurrentThreadCpuTime()-cpu)+" "+s));
            var result=ctx.runCheck("RSEC-010",unused->ReportCheckRegistryCP12.run("RSEC-010",ctx),
                    null,ReportCheckSliceR344.CHECK_MS);
            long elapsedNs=System.nanoTime()-start;
            long cpuNs=clock.getCurrentThreadCpuTime()-cpu;
            ctx.finishArtifacts();
            assertEquals("EXECUTED",result.executionState);
            assertEquals("OBSERVED",result.domainOutcome);
            assertNotNull(result.evidence);
            assertFalse(result.evidence.trim().isEmpty());
            for(var ref:ReportBodyRefsR35.parse(result.evidence))ref.verify(dir,()->true);
            Files.writeString(new File(dir,"evidence.txt").toPath(),result.evidence);
            digest=V51ChecksumEngine.sha256(result.evidence);
            System.out.println("RSEC010_REOPENED "+elapsedNs+" "+cpuNs+" "+digest);
        }
        assertEquals(hash,ReportArchiveCP4.hash(path));
        return digest;
    }
}
