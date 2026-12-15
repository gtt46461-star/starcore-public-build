package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Local readback against pre-existing ZIPs. Writes only a distinct temporary test directory. */
public class ReportCoverageReplayR24 {
    static String read(ZipFile z,String key)throws Exception {
        ZipEntry e=z.getEntry(key);
        int bound=ReportCoverageR24.SOURCE.equals(key)?ReportCoverageR24.RESULT_BYTES:
                ReportCoverageR24.ORIGINAL.equals(key)?ReportCoverageR24.INPUT_BYTES:ReportJobJournalCP12.MAX_JSON;
        if(e==null||e.getSize()<0||e.getSize()>bound)throw new IOException(key);
        try(InputStream stream=z.getInputStream(e)){return new String(stream.readAllBytes(),StandardCharsets.UTF_8);}
    }
    @Test public void recountActualZIPs()throws Exception {
        for(String path:System.getProperty("r24.inputs").split(File.pathSeparator)){
            File input=new File(path);
            try(ZipFile z=new ZipFile(input)){
                JSONObject receipt=new JSONObject(read(z,ReportSemanticVerifierR31.RECEIPT));
                String job=receipt.getString("jobId"),snapshot=receipt.getString("snapshotSha256");
                File scratch=java.nio.file.Files.createTempDirectory("source-coverage").toFile();
                File raw=new File(scratch,ReportCoverageR24.SOURCE);
                String text=read(z,z.getEntry(ReportCoverageR24.ORIGINAL)==null?ReportCoverageR24.SOURCE:ReportCoverageR24.ORIGINAL);
                ReportJobJournalCP12.writeSourceAtomic(raw,text);
                String original=ReportArchiveCP4.hash(raw);
                ReportJobJournalCP12.writeAtomic(new File(scratch,"inputs-complete.json"),new JSONObject()
                    .put("sourceSha256",original).put("snapshotSha256",snapshot).toString());
                StringWriter members=new StringWriter();
                ReportCoverageR24 tally=new ReportCoverageR24();
                Map<String,Object> checked=new TreeMap<>();
                int pages=0;
                for(ZipEntry entry:Collections.list(z.entries())){
                    if(!entry.getName().matches("catalog-[0-9]{4,}[.]jsonl"))continue;
                    pages++;
                    try(BufferedReader lines=new BufferedReader(new InputStreamReader(z.getInputStream(entry),StandardCharsets.UTF_8))){
                        for(String s;(s=lines.readLine())!=null;){
                            JSONObject row=new JSONObject(s);
                            if(!"check_result".equals(row.optString("kind")))continue;
                            tally.observe(row);
                            assertNull(checked.put(row.getString("id"),JsonR27.parse(s)));
                        }
                    }
                }
                assertEquals(receipt.getInt("catalogPages"),pages);
                Map<String,Object> actual=ReportSemanticVerifierR31.assessChecksR342(checked);
                assertEquals(JsonR27.write(JsonR27.parse(receipt.getJSONObject("checkAssessmentR342").getJSONObject("execution").toString())),
                        JsonR27.write(actual.get("execution")));
                tally.append(scratch,job,snapshot,members,()->true);
                assertEquals(original,ReportArchiveCP4.hash(raw));
                File output=new File(scratch,ReportCoverageR24.SEALED);
                String result=ReportCoverageR24.readSource(output);
                ReportCoverageR24.verify((Map<?,?>)JsonR27.parse(result),actual,job,snapshot);
                assertEquals(ReportCoverageR24.SOURCE,new JSONObject(members.toString()).getString("name"));
                if(z.getEntry(ReportCoverageR24.ORIGINAL)!=null) {
                    assertEquals(result,read(z,ReportCoverageR24.SOURCE));
                    assertEquals(original,receipt.getString("sourceInputSha256R24"));
                    assertEquals(ReportArchiveCP4.hash(output),receipt.getString("sourceOutputSha256R24"));
                }
                ReportJobJournalCP12.writeAtomic(raw,"{}");
                try {tally.append(scratch,job,snapshot,members,()->true);fail("changed original");}
                catch(IOException refused){assertEquals("REPORT_COVERAGE_SOURCE_CHANGED",refused.getMessage());}
                assertEquals(result,ReportCoverageR24.readSource(output));
                System.out.println("R24_RECOUNT "+input.getName()+" "+ReportArchiveCP4.hash(input)
                        +" pages="+pages+" "+new JSONObject(result).getJSONObject("coverageR24").getInt("executed")
                        +" measured="+(z.getEntry(ReportCoverageR24.ORIGINAL)!=null?"DELIVERED_COVERAGE":"PRE_UPGRADE_RECOUNT"));
                for(File file:Objects.requireNonNull(scratch.listFiles()))assertTrue(file.delete());
                assertTrue(scratch.delete());
            }
        }
    }
}
