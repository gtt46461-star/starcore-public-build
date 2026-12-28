package com.ethk3.novaonepro;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** A truthful negative observation is a completed read. A missing body is not. */
public final class CatalogBody35Test {
    @Test public void emptyBodiesDoNotCompleteAnAssertionOrADiagnostic() {
        int observed=0;
        for(var spec:ReportCheckRegistryCP12.checks(null)){
            boolean reference=spec.kind==ReportCatalogCP4.CheckKind.REFERENCE;
            String outcome=reference?"N/A":"PASS";
            String health=reference?"NOT_APPLICABLE":"PASS";
            for(String empty:new String[]{null,""," \t\n"}){
                var value=new ReportCatalogCP4.CheckResult("EXECUTED",outcome,health,"fixture",empty);
                assertFalse(spec.id,ReportCatalogCP4.hasCompleteResult(spec,value));
                assertFalse(spec.id,ReportCatalogCP4.isHealthy(spec,value));
            }
            var actual=new ReportCatalogCP4.CheckResult("EXECUTED",outcome,health,"fixture","controlled readback");
            assertTrue(spec.id,ReportCatalogCP4.hasCompleteResult(spec,actual));
            observed++;
        }
        assertEquals(96,observed);
    }
    @Test public void retainNegativeOutcomesWithoutReportingSourceErrorsAsSuccess(){
        var spec=ReportCheckRegistryCP12.checks(null).get(0);
        var failed=new ReportCatalogCP4.CheckResult("EXECUTED","FAIL","FAIL","owner blocked","first failure");
        assertTrue(ReportCatalogCP4.hasCompleteResult(spec,failed));
        assertFalse(ReportCatalogCP4.isHealthy(spec,failed));
        var readError=new ReportCatalogCP4.CheckResult("READ_ERROR","SOURCE_UNAVAILABLE","UNKNOWN","query failed","missing");
        assertFalse(ReportCatalogCP4.hasCompleteResult(spec,readError));
    }

    private static JSONObject contract(ReportCatalogCP4.CheckSpec spec,boolean raw)throws Exception {
        return new JSONObject().put("kind","check_contract").put("id",spec.id).put("section",spec.section)
                .put("source_path",spec.sourcePath).put("source_method",spec.sourceMethod)
                .put("query_contract",spec.queryContract).put("required",spec.required)
                .put("check_kind",spec.kind.name()).put("evidence_member",raw?spec.evidenceMember:"DIAGNOSTIC_SCOPE.json");
    }
    private static JSONObject body(ReportCatalogCP4.CheckSpec spec)throws Exception {
        boolean ref=spec.kind==ReportCatalogCP4.CheckKind.REFERENCE;
        return new JSONObject().put("kind","check_result").put("id",spec.id).put("execution_state","EXECUTED")
                .put("domain_outcome",ref?"N/A":"FAIL").put("state",ref?"N/A":"FAIL")
                .put("health",ref?"NOT_APPLICABLE":"FAIL").put("evidence","first observation")
                .put("completes_contract",true);
    }
    @Test public void allContractsAndOriginalsMustBePairedEvenAcrossPageBoundaries()throws Exception{
        for(boolean raw:new boolean[]{false,true}){
            var stream=new ReportCatalogCP4.ReadableChecksR35(raw);
            for(var spec:ReportCheckRegistryCP12.checks(null)){
                stream.accept(contract(spec,raw));
                assertThrows(IOException.class,stream::finish);
                stream.accept(body(spec));
            }
            stream.finish();
            var first=ReportCheckRegistryCP12.checks(null).get(0);
            assertThrows(IOException.class,()->stream.accept(contract(first,raw)));
        }
    }
    @Test public void wrongMemberChangedMethodHiddenFailureAndEmptyBodyStopPublication()throws Exception{
        var stream=new ReportCatalogCP4.ReadableChecksR35(false);
        var first=ReportCheckRegistryCP12.checks(null).get(0);
        assertThrows(IOException.class,()->stream.accept(contract(first,true)));
        for(String field:new String[]{"source_path","source_method","query_contract","check_kind","section","required"})
            assertThrows(field,IOException.class,()->stream.accept(contract(first,false).put(field,"wrong")));
        assertThrows(IOException.class,()->stream.accept(body(first)));
        stream.accept(contract(first,false));
        assertThrows(IOException.class,()->stream.accept(body(first).put("evidence"," ")));
        assertThrows(IOException.class,()->stream.accept(body(first).put("state","PASS")));
        assertThrows(IOException.class,()->stream.accept(body(first).put("id","RSEC-002")));
        assertThrows(IOException.class,()->stream.accept(body(first).put("completes_contract",false)));
        var failure=new JSONObject().put("id",first.id).put("kind","check_result").put("state","READ_ERROR")
                .put("domain_outcome","READ_ERROR").put("execution_state","READ_ERROR").put("completes_contract",false);
        assertThrows(IOException.class,()->stream.accept(failure));
        stream.accept(failure.put("reason","missing original"));
    }

    @Test public void aTruncatedOrEscapedReferenceIsNotACompleteOriginal()throws Exception{
        var first=ReportCheckRegistryCP12.checks(null).get(0);
        String hash="a".repeat(64);
        String ref=ReportTextCP12.REF_BEGIN+"report-text-"+hash+".txt|"+hash+"|127"+ReportTextCP12.REF_END;
        var stream=new ReportCatalogCP4.ReadableChecksR35(false);
        stream.accept(contract(first,false));
        for(String bad:new String[]{ref.substring(0,ref.length()-1),ref.substring(1),
                ref.replace("report-text-","../report-text-"),ref.replace("|127","|0"),
                ref.replace("|127","|0127"),ref.replace("|127","|99999999999999999999"),
                ref.replace("|"+hash,"|"+"b".repeat(64)),"text"+ref+"more"+ref.substring(1)})
            assertThrows(IOException.class,()->stream.accept(body(first).put("evidence",bad)));
        stream.accept(body(first).put("evidence","text"+ref+"more"+ref));
    }

    private static void write(File file,byte[] data)throws Exception {
        try(FileOutputStream out=new FileOutputStream(file)){out.write(data);}
    }
    @Test public void referencesMustResolveToTheOriginalBeforeAndAfterRestart()throws Exception{
        File dir=ReportCustody35Test.home();
        try{
            byte[] data="历史输入和传递回执".repeat(3000).getBytes(StandardCharsets.UTF_8);
            String hash=V51ChecksumEngine.sha256(new String(data,StandardCharsets.UTF_8));
            String name="report-text-"+hash+".txt";
            String token=ReportTextCP12.REF_BEGIN+name+"|"+hash+"|"+data.length+ReportTextCP12.REF_END;
            var ref=ReportBodyRefsR35.parse(token).get(0);
            File body=new File(dir,name);
            assertThrows(IOException.class,()->ref.verify(dir,()->true));
            write(body,data);
            ref.verify(dir,()->true);
            assertThrows(InterruptedIOException.class,()->ref.verify(dir,()->false));
            assertEquals("正文附件 RSEC-010 "+name+" "+data.length+" 字节\n",ref.location("RSEC-010"));
            var refs=new ReportBodyRefsR35();
            refs.collect(token+" / "+token);
            assertThrows(IOException.class,()->refs.freeze(dir,()->true));
            File plan=new File(dir,"render-artifacts.jsonl");
            try(Writer w=new OutputStreamWriter(new FileOutputStream(plan),StandardCharsets.UTF_8)){
                for(int i=0;i<3;i++)ReportMemberPlanCP12.append(w,name,name,hash,data.length);
            }
            String frozen=refs.freeze(dir,()->true);
            assertThrows(InterruptedIOException.class,()->refs.freeze(dir,()->false));
            var reopened=new ReportBodyRefsR35();
            assertNotEquals(frozen,reopened.digest());
            reopened.observe(name,body.length(),ReportArchiveCP4.hash(body));
            assertEquals(frozen,reopened.digest());
            assertEquals(V51ChecksumEngine.sha256(hash+" "+data.length+"\n"),frozen);
            assertThrows(IOException.class,()->reopened.observe(name,body.length()+1,hash));
            data[1]^=1;
            write(body,data);
            assertThrows(IOException.class,()->ref.verify(dir,()->true));
            assertThrows(IOException.class,()->refs.observe(name,body.length(),ReportArchiveCP4.hash(body)));
            try(Writer w=new OutputStreamWriter(new FileOutputStream(plan),StandardCharsets.UTF_8)){
                ReportMemberPlanCP12.append(w,name,"other.txt",hash,data.length);
            }
            assertThrows(IOException.class,()->refs.freeze(dir,()->true));
        }finally{ReportBudgetSU2.deleteTree(dir);}
    }
    @Test public void blankOrUndecodableEvidenceCannotHideBehindACorrectAddress()throws Exception{
        File dir=ReportCustody35Test.home();
        try{
            for(byte[] data:new byte[][]{" \t\u3000\n".getBytes(StandardCharsets.UTF_8),{65,(byte)255}}){
                File tmp=new File(dir,"payload");
                write(tmp,data);
                String hash=ReportArchiveCP4.hash(tmp);
                var ref=new ReportBodyRefsR35.Reference(hash,data.length);
                assertTrue(tmp.renameTo(new File(dir,ref.name)));
                assertThrows(IOException.class,()->ref.verify(dir,()->true));
            }
        }finally{ReportBudgetSU2.deleteTree(dir);}
    }

    // Replay a persisted catalog without opening a second database connection.
    private static ReportCatalogCP4.Result pages(File... files)throws Exception {
        var type=ReportCatalogCP4.Result.class;
        for(var ctor:type.getDeclaredConstructors())if(ctor.getParameterTypes().length==12){
            ctor.setAccessible(true);
            var result=ctor.newInstance(null,java.util.Collections.emptyMap(),null,0L,0L,0L,
                    (long)ReportCheckRegistryCP12.checks(null).size(),0L,0L,true,true,false);
            var copy=type.getDeclaredConstructor(type,java.util.List.class);
            copy.setAccessible(true);
            return copy.newInstance(result,java.util.Arrays.asList(files));
        }
        throw new AssertionError("missing catalog constructor");
    }

    private static final class ReadProgress implements ReportNativeCP4.Control {
        long completed, stopAfter=Long.MAX_VALUE;
        int samples;
        @Override public boolean shouldContinue(){return completed<stopAfter;}
        @Override public void onIndexProgress(String section,long rows){
            assertEquals("写入检测目录",section);
            assertTrue(rows>completed);
            completed=rows;
            samples++;
        }
    }

    @Test public void advanceOnlyAfterValidatedRowsAndStopBeforeTheNextRow()throws Exception{
        File dir=ReportCustody35Test.home();
        try{
            write(new File(dir,ReportCoverageR24.SOURCE),"{}".getBytes(StandardCharsets.UTF_8));
            File schema=new File(dir,"catalog-0001.jsonl"), checks=new File(dir,"catalog-0002.jsonl");
            StringBuilder prefix=new StringBuilder(), pairs=new StringBuilder();
            for(int i=0;i<129;i++)prefix.append("{\"kind\":\"pragma_row\",\"i\":").append(i).append("}\n");
            for(var spec:ReportCheckRegistryCP12.checks(null)){
                pairs.append(contract(spec,false)).append('\n').append(body(spec)).append('\n');
            }
            write(schema,prefix.toString().getBytes(StandardCharsets.UTF_8));
            write(checks,pairs.toString().getBytes(StandardCharsets.UTF_8));
            var input=pages(schema,checks);
            ReadProgress run=new ReadProgress();
            File details=ReportCatalogCP4.writeReadableSummary(dir,input,run);
            assertTrue(details.length()>pairs.length());
            assertEquals(129+2L*ReportCheckRegistryCP12.checks(null).size(),run.completed);
            assertTrue(run.samples>1&&run.samples<run.completed);
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                    new FileInputStream(details),StandardCharsets.UTF_8))){
                String original=pairs.substring(0,pairs.indexOf("\n"));
                String line;
                while((line=reader.readLine())!=null&&!line.equals(checks.getName()+"#L1")){}
                assertNotNull(line);
                assertEquals(original,reader.readLine());
            }

            // A bad second page must never be credited, even after a restart.
            write(checks,"{\"kind\":\"check_result\"}\n".getBytes(StandardCharsets.UTF_8));
            ReadProgress malformed=new ReadProgress();
            IOException bad=assertThrows(IOException.class,
                    ()->ReportCatalogCP4.writeReadableSummary(dir,input,malformed));
            assertTrue(bad.getMessage(),bad.getMessage().contains("REPORT_CHECK_ORDER"));
            assertEquals(129,malformed.completed);
            ReadProgress cancelled=new ReadProgress();
            cancelled.stopAfter=64;
            assertThrows(InterruptedIOException.class,
                    ()->ReportCatalogCP4.writeReadableSummary(dir,input,cancelled));
            assertEquals(64,cancelled.completed);
        }finally{ReportBudgetSU2.deleteTree(dir);}
    }
}
