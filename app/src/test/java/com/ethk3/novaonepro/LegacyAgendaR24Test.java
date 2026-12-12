package com.ethk3.novaonepro;
import java.nio.file.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyAgendaR24Test {
    @Test public void originalTeacherSampleAndRetirementRemainDistinct()throws Exception{
        Path base=Files.isDirectory(Paths.get("app/src"))?Paths.get(""):Paths.get("..");
        byte[] content=Files.readAllBytes(base.resolve("app/src/main/assets/"+HistoricalGenomeImportR967.ASSET));
        HistoricalGenomeImportR967.Archive archive=HistoricalGenomeImportR967.decode(content,HistoricalGenomeImportR967.SOURCE_SHA,125);
        int teacher=0,sampled=0,empty=0,retired=0,admissible=0;
        for(int i=0;i<125;i++){
            String s=archive.rows.get(i);String[] f=s.split("\t",-1);
            LegacyAgendaR24.Entry e=new LegacyAgendaR24.Entry("row"+i,V51ChecksumEngine.sha256(s),s);
            assertEquals(Integer.parseInt(f[23]),e.n);
            if(e.cohort.equals("F23_ORIGINAL")){
                teacher++;assertEquals(0,i);assertEquals(0,e.n);assertEquals("0",f[18]);assertEquals("29",f[10]);
                assertEquals("72",f[9]);assertEquals("202609041421",e.through);
                assertFalse(LegacyAgendaR24.visible(e.through,e.stateAt,e.through,Long.MAX_VALUE));
                assertFalse(LegacyAgendaR24.visible(e.through,e.stateAt,"202609060001",e.stateAt));
                assertTrue(LegacyAgendaR24.visible(e.through,e.stateAt,"202609100001",e.stateAt+1));
            }else if(e.n>0)sampled++;else empty++;
            if(LegacyFlowR24.unavailable(f[19])||RetiredProgramsR24.contains(f[3])){
                retired++;assertEquals("ORIGINAL_RETIRED_OR_DISPUTED",e.reason);
            }
            if(e.reason.isEmpty()){assertTrue(e.mechanism.matches("[0-9a-f]{64}"));admissible++;}
        }
        assertEquals(1,teacher);assertEquals(114,sampled);assertEquals(10,empty);assertTrue(retired>=62);
        System.out.println("R24_ARCHIVE_STRATA original="+teacher+" withOldN="+sampled+" otherZero="+empty
                +" unavailable="+retired+" preliminaryOnly="+admissible);
    }
    @Test public void missingWorkerKeyDoesNotEraseInventory(){
        assertEquals("WORKER_KEY_MISSING|inventory_rows=125|inventory=REGISTERED",LegacyAgendaR24.status("",125));
        assertTrue(LegacyAgendaR24.status("",1).endsWith("=PARTIAL"));
        assertTrue(LegacyAgendaR24.status("",-1).endsWith("=UNKNOWN"));
        assertEquals("HOLD|inventory_rows=125",LegacyAgendaR24.status("HOLD",125));
        assertThrows(IllegalStateException.class,()->new LegacyAgendaR24.Entry("R","wrong","other bytes"));
    }
}
