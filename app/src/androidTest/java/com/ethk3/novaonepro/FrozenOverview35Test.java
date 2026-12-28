package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.UUID;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Replay a separately provided, immutable private export without touching the installed DbStore. */
public final class FrozenOverview35Test {
    private static final String TAG="R35FrozenOverview";

    private static File member(File dir,String name,String expected)throws Exception{
        File file=ReportArchiveVerifierCP12.inside(dir,name);
        assertTrue(name,file.isFile());
        assertEquals(name,expected,ReportArchiveCP4.hash(file));
        return file;
    }

    @Test public void readOneVerifiedSnapshotUnderTheOriginalDeadline()throws Exception{
        var args=InstrumentationRegistry.getArguments();
        String hash=args.getString("r35Snapshot","");
        assumeTrue("requires separately provided private CP4 input",!hash.isEmpty());
        assertEquals("com.starcore.research.r13.inspection",BuildConfig.APPLICATION_ID);
        assertTrue(hash.matches("[0-9a-f]{64}"));
        File cache=InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir().getCanonicalFile();
        File dir=ReportArchiveVerifierCP12.inside(cache,"r35-overview-"+hash);
        File original=member(dir,"snapshot.db",hash);
        File runtime=member(dir,"runtime-observation.json",args.getString("r35Runtime"));
        File source=member(dir,ReportCoverageR24.SOURCE,args.getString("r35Source"));
        File journal=member(dir,"job.json",args.getString("r35Job"));
        JSONObject job=new JSONObject(ReportJobJournalCP12.readAtomic(journal,65536));
        String manifest=ReportCoverageR24.readSource(source);
        String observed=ReportJobJournalCP12.readAtomic(runtime,65536);
        assertEquals(hash,job.getString("snapshotSha"));
        assertEquals(original.length(),job.getLong("snapshotBytes"));
        assertEquals(hash,new JSONObject(manifest).getString("snapshotSha256"));
        File work=new File(cache,"r35-read-"+UUID.randomUUID());
        assertTrue(work.mkdir());
        try{
            File file=new File(work,"snapshot.db");
            try(var in=new FileInputStream(original);var out=new FileOutputStream(file)){
                byte[] bytes=new byte[65536];
                for(int n;(n=in.read(bytes))!=-1;)out.write(bytes,0,n);
                out.getFD().sync();
            }
            assertEquals(hash,ReportArchiveCP4.hash(file));
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY,
                        broken->{throw new AssertionError("corrupt private snapshot");});
                var ctx=new ReportReadContextCP4(db,job.getString("jobId"),hash,job.getLong("snapshotWallMs"),
                        new ReportReadContextCP4.RuntimeObservationCP4(observed),
                        new ReportReadContextCP4.SourceManifestCP4(manifest),new CancellationSignal(),3L<<20)){
                long start=SystemClock.elapsedRealtime();
                ctx.setCheckProgress(step->Log.i(TAG,"stepMs="+(SystemClock.elapsedRealtime()-start)+" "+step));
                var result=ctx.runCheck("RSEC-010",unused->ReportCheckRegistryCP12.run("RSEC-010",ctx),
                        null,ReportCheckSliceR344.CHECK_MS);
                long elapsed=SystemClock.elapsedRealtime()-start;
                ctx.finishArtifacts();
                assertEquals("EXECUTED",result.executionState);
                assertEquals("OBSERVED",result.domainOutcome);
                assertFalse(result.evidence.trim().isEmpty());
                var references=ReportBodyRefsR35.parse(result.evidence);
                for(var ref:references)ref.verify(work,()->!Thread.currentThread().isInterrupted());
                Log.i(TAG,"source="+BuildConfig.SOURCE_COMMIT_R26+" snapshot="+hash+" ms="+elapsed
                        +" references="+references.size()+" body="+V51ChecksumEngine.sha256(result.evidence));
            }
            assertEquals(hash,ReportArchiveCP4.hash(file));
            assertEquals(hash,ReportArchiveCP4.hash(original));
        }finally{
            // The provided inputs stay in their own directory. This UUID is test output only.
            ReportBudgetSU2.deleteTree(work);
        }
    }
}
