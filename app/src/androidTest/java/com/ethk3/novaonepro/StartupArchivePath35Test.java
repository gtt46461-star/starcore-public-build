package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static com.ethk3.novaonepro.StartupCapacity35Test.*;
import static com.ethk3.novaonepro.StartupStageJournalR341.*;
import static org.junit.Assert.*;

public final class StartupArchivePath35Test {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    private static void rejected(File dir,Path link,Path data)throws Exception{
        try{archiveDirectoryR35(dir,link.toFile(),data.toFile());fail("unsafe redirect");}
        catch(IOException expected){assertEquals("R35_JOURNAL_LINK",expected.getMessage());}
    }

    @Test public void onlySystemAliasForExactPackageCanReachClosedSegments()throws Exception{
        Path data=temp.newFolder("data").toPath().toRealPath();
        Path alias=Files.createSymbolicLink(data.resolveSibling("0"),data);
        Path base=Files.createDirectories(data.resolve(BuildConfig.APPLICATION_ID).resolve("no_backup/r341-startup"));
        Path root=alias.resolve(BuildConfig.APPLICATION_ID).resolve("no_backup/r341-startup");
        File archive=archiveDirectoryR35(root.toFile(),alias.toFile(),data.toFile());
        assertEquals(base.resolve("closed-frames").toFile(),archive);
        assertFalse(archive.exists());
        assertEquals(archive,archiveDirectoryR35(base.toFile(),alias.toFile(),data.toFile()));
        Path other=temp.newFolder("elsewhere").toPath().toRealPath();
        rejected(root.toFile(),alias,other);
        rejected(alias.resolve(BuildConfig.APPLICATION_ID+"x/no_backup/r341-startup").toFile(),alias,data);
        rejected(root.resolve("../elsewhere").toFile(),alias,data);
        rejected(Files.createSymbolicLink(base.resolveSibling("redirect"),other).toFile(),alias,data);
        Files.createSymbolicLink(archive.toPath(),other);
        rejected(root.toFile(),alias,data);
        rejected(base.toFile(),alias,data);
        assertEquals(0,other.toFile().list().length);
    }

    @Test public void rotateAtCapacityThenVerifyAfterReopenWithReportReader()throws Exception{
        android.content.Context app=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        // Keep the complete path the platform supplies. In particular do not
        // canonicalize the prefix before exercising the actual journal owner.
        File storage=new File(app.getCacheDir(),"startup-capacity-"+UUID.randomUUID());
        File root=new File(storage,"r341-startup");
        assertTrue(root.mkdirs());
        File hot=new File(root,"research.frames");
        byte[] source=image(42,159);
        write(hot,source);
        StartupStageJournalR341 j=open(root,"research",CLOCK,ID);
        String marker="OBSERVABILITY_DEGRADED|lastSequence=42318|type=IOException";
        try(RandomAccessFile f=new RandomAccessFile(new File(root,"research.reserve"),"rw")){
            f.writeInt(marker.length());f.writeBytes(marker);
        }
        for(int i=0;i<12;i++){
            Token t=j.begin("research","a"+i,Stage.RETENTION_UNIT,null);
            assertTrue(t.beginReceipt.durable);
            assertTrue(j.end(t,Outcome.WAIT_RESOURCE,"retry",0).durable);
        }
        var snapshot=open(root,"research",CLOCK,ID).snapshot();
        assertEquals("AVAILABLE",snapshot.get("state"));
        assertFalse(snapshot.containsKey("emergency"));
        assertEquals(42342L,((Number)snapshot.get("lastSequence")).longValue());
        assertTrue(((List<?>)snapshot.get("openTokens")).isEmpty());
        File[] segments=archivedFrames(root,"research");
        assertEquals(1,segments.length);
        byte[] closed=StartupArchiveR35.original(segments[0]);
        assertEquals(archiveHash(segments[0]),StatsR27.sha256(closed));
        List<Map<String,Object>> all=new ArrayList<>(readArchive(segments[0]));
        for(Object row:(List<?>)snapshot.get("frames"))all.add((Map<String,Object>)row);
        Set<Long> seen=new HashSet<>();int references=0,emergencies=0;
        for(Map<String,Object> row:all){
            assertTrue(seen.add(((Number)row.get("sequence")).longValue()));
            if(archiveHash(segments[0]).equals(row.get("closedSegmentSha256")))references++;
            if(marker.equals(row.get("previousEmergencyR35")))emergencies++;
        }
        assertEquals(1,references);assertEquals(1,emergencies);
        assertEquals(342,seen.size());
        for(long n=42001;n<=42342;n++)assertTrue(seen.contains(n));
        for(Map<String,Object> old:decodeClosedR35(source))assertTrue(all.contains(old));
        android.content.Context isolated=new android.content.ContextWrapper(app){
            @Override public File getNoBackupFilesDir(){return storage;}
        };
        StringWriter plans=new StringWriter();
        var receipt=ReportAttachmentClosureCP12.captureStartupFailureOriginalsR342(isolated,plans,()->true);
        assertTrue(plans.toString().contains(archiveHash(segments[0])));
        assertEquals(1,receipt.getLong("closedSegmentsReferenced"));
        assertEquals(1,receipt.getLong("verifiedClosedSegments"));
        assertEquals(0,receipt.getLong("closedSegmentsUnavailable"));
        try(RandomAccessFile corrupt=new RandomAccessFile(segments[0],"rw")){
            corrupt.seek(2);int old=corrupt.readUnsignedByte();corrupt.seek(2);corrupt.writeByte(old^1);
        }
        plans=new StringWriter();
        var invalid=ReportAttachmentClosureCP12.captureStartupFailureOriginalsR342(isolated,plans,()->true);
        assertEquals(1,invalid.getLong("closedSegmentsReferenced"));
        assertEquals(1,invalid.getLong("closedSegmentsUnavailable"));
        assertEquals(0,invalid.getLong("verifiedClosedSegments"));
        assertFalse(plans.toString().contains(archiveHash(segments[0])));
        System.out.println("R35_PATH_READBACK frames="+seen.size()+" originals=318 segments=1 missing=0");
    }
}
