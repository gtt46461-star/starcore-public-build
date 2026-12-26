package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;
import java.util.zip.CRC32;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class StartupCapacity35Test {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    static final RuntimeObservationScopeR341.Clock CLOCK=new RuntimeObservationScopeR341.Clock(){
        public long wall(){return 1800000001000L;}
        public long monotonic(){return 1000;}
    };
    static final RuntimeObservationScopeR341 ID=new RuntimeObservationScopeR341(
            "a".repeat(64),"b".repeat(40),"new-process","boot","db",CLOCK.wall(),CLOCK.monotonic(),null);

    // Materialize actual 414 wire records in one pass, including per-frame CRC.
    static byte[] image(int ordinal,int pairs)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(bytes)){
            for(int n=0;n<pairs*2;n++){
                int seq=ordinal*1000+n+1;
                String record="{\"schema\":\"R341_STARTUP_FRAME_1\",\"sequence\":"+seq+
                        ",\"token\":\"pair-"+ordinal+"-"+n/2+"\",\"record\":\""+(n%2==0?"BEGIN":"END")+
                        "\",\"sourceCommit\":\"414\",\"stage\":\"RUNTIME_BASE\",\"outcome\":\"VERIFIED\",\"attempt\":\""+
                        "old-".repeat(157)+"\"}";
                byte[] raw=record.getBytes("UTF-8");
                CRC32 crc=new CRC32();crc.update(raw);
                out.writeInt(raw.length);out.writeInt((int)crc.getValue());out.write(raw);
            }
        }
        return bytes.toByteArray();
    }
    static void write(File path,byte[] raw)throws Exception{
        try(FileOutputStream out=new FileOutputStream(path)){out.write(raw);}
    }
    @Test public void closesAnotherSegmentAfterSharedProtectionBudgetIsReached()throws Exception{
        File root=temp.newFolder("startup").getCanonicalFile();
        File archives=new File(root,"closed-frames");
        assertTrue(archives.mkdir());
        long total=0;
        Set<String> prior=new HashSet<>();
        for(int i=0;i<42;i++){
            byte[] bytes=image(i,124);
            String sha=StatsR27.sha256(bytes);
            File path=new File(archives,(i%2==0?"service":"research")+"-"+sha+".frames");
            write(path,bytes);prior.add(sha);total+=bytes.length;
        }
        assertTrue(total+" below minimum",total>8000000);
        byte[] hot=image(42,159);
        System.out.println("SYNTHETIC closed=42 bytes="+total+" hot="+hot.length);
        assertTrue(hot.length<258048);
        write(new File(root,"service.frames"),hot);
        StartupStageJournalR341 journal=StartupStageJournalR341.open(root,"service",CLOCK,ID);
        for(int i=0;i<15;i++){
            var t=journal.begin("service","new-"+i,StartupStageJournalR341.Stage.CRITICAL_OPEN,null);
            if(!t.beginReceipt.durable)System.out.println("SYNTHETIC refused="+journal.snapshot().get("writeError"));
            assertTrue(t.beginReceipt.durable);
            boolean end=journal.end(t,StartupStageJournalR341.Outcome.VERIFIED,"ok",0).durable;
            if(!end)System.out.println("SYNTHETIC end refused="+journal.snapshot().get("writeError"));
            assertTrue(end);
        }
        File packed=null;
        Set<String> found=new HashSet<>();long physical=0;
        for(String name:new String[]{"service","research"}){
            for(File f:StartupStageJournalR341.archivedFrames(root,name)){
                String hash=StartupStageJournalR341.archiveHash(f);
                assertTrue(found.add(hash));physical+=f.length();
                if("lossless-r35".equals(f.getParentFile().getName())){
                    packed=f;
                    assertEquals(hash,StatsR27.sha256(StartupArchiveR35.original(StartupArchiveR35.logical(f))));
                }
                assertFalse(StartupStageJournalR341.readArchive(f).isEmpty());
            }
        }
        assertTrue(found.containsAll(prior));assertTrue(found.size()>42);
        assertTrue(physical<=8L<<20);
        var reopened=StartupStageJournalR341.open(root,"service",CLOCK,ID).snapshot();
        assertEquals("AVAILABLE",reopened.get("state"));
        assertEquals(42000L+318+30,reopened.get("lastSequence"));
        assertNotNull(packed);
        byte[] original=StartupArchiveR35.original(packed);
        File bad=packed;
        try(RandomAccessFile f=new RandomAccessFile(bad,"rw")){f.setLength(f.length()/2);}
        assertThrows(IOException.class,()->StartupStageJournalR341.readArchive(bad));
        assertTrue(bad.isFile());assertTrue(original.length>0);
        System.out.println("SYNTHETIC retained original digests="+prior.size()+" after="+found.size()+" bytes="+physical);
    }

    @Test public void emergencyIsNotClearedUntilSameMarkerIsReadFromDurableFrame()throws Exception{
        File root=temp.newFolder("recovery").getCanonicalFile();
        var j=StartupStageJournalR341.open(root,"service",CLOCK,ID);
        String prior="OBSERVABILITY_DEGRADED|lastSequence=0|type=R341_JOURNAL_PROTECTED_CAPACITY";
        try(RandomAccessFile f=new RandomAccessFile(new File(root,"service.reserve"),"rw")){
            f.writeInt(prior.length());f.writeBytes(prior);
        }
        assertEquals("OBSERVABILITY_DEGRADED",j.snapshot().get("state"));
        var token=j.begin("test","a",StartupStageJournalR341.Stage.OWNER_BEGIN,null);
        assertTrue(token.beginReceipt.durable);
        var view=StartupStageJournalR341.open(root,"service",CLOCK,ID).snapshot();
        assertEquals("AVAILABLE",view.get("state"));
        assertEquals(prior,((Map<?,?>)((List<?>)view.get("frames")).get(0)).get("previousEmergencyR35"));
    }
}
