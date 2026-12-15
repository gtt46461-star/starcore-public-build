package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.CheckMetricCrosswalkR31;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReportSourceBoundR24AndroidTest {
    static String input(String snapshot,int bytes)throws Exception{
        JSONObject x=new JSONObject().put("coverage","PENDING_CATALOG_READBACK")
                .put("snapshotSha256",snapshot).put("retentionMeasuresR344",new JSONObject().put("tables","保留"));
        int missing=bytes-x.toString().getBytes(StandardCharsets.UTF_8).length;
        StringBuilder s=new StringBuilder("保留");
        while(missing>=3){s.append('数');missing-=3;}
        while(missing-->0)s.append('z');
        x.getJSONObject("retentionMeasuresR344").put("tables",s.toString());
        String result=x.toString();
        assertEquals(bytes,result.getBytes(StandardCharsets.UTF_8).length);
        return result;
    }

    @Test public void inputAndSealedOutputHaveSeparateLimitsAndDoNotReplaceEachOther()throws Exception{
        File dir=java.nio.file.Files.createTempDirectory("R24-source-bounds").toFile().getCanonicalFile();
        File raw=new File(dir,ReportCoverageR24.SOURCE),sealed=new File(dir,ReportCoverageR24.SEALED);
        File other=new File(dir,"job.json");
        String snapshot=ReportCoverageR24AndroidTest.HASH,job=ReportCoverageR24AndroidTest.JOB;
        try{
            assertEquals(65536,ReportJobJournalCP12.MAX_JSON);
            for(int bytes:new int[]{65535,65536,65537,70200,ReportCoverageR24.INPUT_BYTES}){
                String value=input(snapshot,bytes);
                ReportJobJournalCP12.writeSourceAtomic(raw,value);
                assertEquals(value,new ReportReadContextCP4.SourceManifestCP4(ReportCoverageR24.readSource(raw)).json);
                if(bytes>65536){
                    assertThrows(IOException.class,()->ReportJobJournalCP12.writeAtomic(other,value));
                    assertFalse(other.exists());
                }
                String hash=ReportArchiveCP4.hash(raw);
                ReportJobJournalCP12.writeAtomic(new File(dir,"inputs-complete.json"),new JSONObject()
                        .put("snapshotSha256",snapshot).put("sourceSha256",hash).toString());
                ReportCoverageR24 counts=new ReportCoverageR24();
                Map<String,Object> checks=new TreeMap<>();
                for(int k=0;k<96;k++){
                    String state=k==0?"READ_ERROR":"EXECUTED";
                    String id=CheckMetricCrosswalkR31.checks().get(k).id;
                    counts.observe(new JSONObject().put("id",id).put("kind","check_result").put("execution_state",state));
                    checks.put(id,Collections.singletonMap("execution_state",state));
                }
                counts.append(dir,job,snapshot,new StringWriter(),()->true);
                assertEquals(hash,ReportArchiveCP4.hash(raw));
                assertTrue(sealed.length()>bytes);
                String result=ReportCoverageR24.readSource(sealed);
                ReportCoverageR24.verify((Map<?,?>)JsonR27.parse(result),
                        ReportSemanticVerifierR31.assessChecksR342(checks),job,snapshot);
                var received=new JSONObject(result);
                assertEquals(new JSONObject(value).getJSONObject("retentionMeasuresR344").getString("tables"),
                        received.getJSONObject("retentionMeasuresR344").getString("tables"));
                assertEquals(1,received.getJSONObject("coverageR24").getInt("readErrors"));
                assertEquals(hash,received.getJSONObject("coverageR24").getString("inputSha256"));
            }
            String bad=input(snapshot,ReportCoverageR24.INPUT_BYTES+1);
            assertTrue(bad.length()<ReportCoverageR24.INPUT_BYTES);
            assertThrows(IllegalArgumentException.class,()->new ReportReadContextCP4.SourceManifestCP4(bad));
            String before=ReportArchiveCP4.hash(raw),closed=ReportArchiveCP4.hash(sealed);
            assertThrows(IOException.class,()->ReportJobJournalCP12.writeSourceAtomic(raw,bad));
            assertThrows(IOException.class,()->ReportJobJournalCP12.writeSourceAtomic(sealed,
                    input(snapshot,ReportCoverageR24.RESULT_BYTES+1)));
            assertThrows(IOException.class,()->ReportJobJournalCP12.writeSourceAtomic(other,"{}"));
            assertThrows(IOException.class,()->ReportCoverageR24.readSource(other));
            assertFalse(other.exists());
            assertEquals(before,ReportArchiveCP4.hash(raw));
            assertEquals(closed,ReportArchiveCP4.hash(sealed));
            try(FileOutputStream file=new FileOutputStream(raw,true)){file.write(' ');}
            assertThrows(IOException.class,()->ReportCoverageR24.readSource(raw));
        }finally{
            for(File file:Objects.requireNonNull(dir.listFiles()))assertTrue(file.delete());
            assertTrue(dir.delete());
        }
    }
}
