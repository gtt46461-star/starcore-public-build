package com.ethk3.novaonepro;

import java.io.*;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

/** Exercises the snapshot -> truth constructor -> RSEC-307/309 text renderer boundary. */
public final class TruthTextR24Test {
    @Rule public TemporaryFolder sandbox = new TemporaryFolder();
    private final Map<String,File> written = new HashMap<>();
    private final Set<ReportTextCP12> active = new HashSet<>();
    private final ReportTextCP12.Context context = new ReportTextCP12.Context(){
        public void checkpoint(){}
        public File jobDirectory(){return sandbox.getRoot();}
        public void trackRenderer(ReportTextCP12 value){assertTrue(active.add(value));}
        public void releaseRenderer(ReportTextCP12 value){assertTrue(active.remove(value));}
        public void recordTextArtifact(File file,String sha,long bytes){
            assertEquals("report-text-"+sha+".txt",file.getName());
            assertEquals(bytes,file.length());
            written.put(sha,file);
        }
    };
    private static String normalize(String raw) throws Exception {
        Method explicit=RuntimeTruthSnapshotR906.class.getDeclaredMethod("explicit",String.class,String.class);
        explicit.setAccessible(true);
        return (String)explicit.invoke(null,raw,"EMPTY");
    }
    private String body(String ref) throws Exception {
        assertTrue(ref.startsWith(ReportTextCP12.REF_BEGIN));
        assertTrue(ref.endsWith(ReportTextCP12.REF_END));
        String[] parts=ref.substring(ReportTextCP12.REF_BEGIN.length(),ref.length()-1).split("[|]",-1);
        assertEquals(3,parts.length);
        File file=written.get(parts[1]);
        assertNotNull(file);
        assertEquals(file.getName(),parts[0]);
        assertEquals(file.length(),Long.parseLong(parts[2]));
        assertEquals(ReportArchiveCP4.hash(file),parts[1]);
        assertTrue(active.isEmpty());
        return new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8);
    }
    @Test public void spilledResearchAndFunnelResolveIntoOneWholeReference() throws Exception {
        String detail="研究快照｜训练→首用\n".repeat(2400);
        String funnel="业务漏斗14阶段｜来源＝同一快照";
        String token=new ReportTextCP12(context).append(detail).toString();
        assertEquals(detail,body(token));
        String composite=token+"\n"+funnel;
        assertEquals(composite,normalize(composite));
        assertEquals(composite,RuntimeTruthSnapshotR906.safeSnapshotCP4(null,"\t"+composite+"\r\n"));
        assertEquals(token,normalize(" "+token+"\t"));
        assertEquals("顺序\n"+token,normalize("\t顺序\n"+token));
        for(int i=0;i<2;i++){
            String raw=new ReportTextCP12(context).append(normalize(composite)).toString();
            assertEquals(detail+"\n"+funnel,body(raw));
            assertEquals(2,written.size());
        }
    }
    @Test public void handlesSplitSurrogatesAndNestedMembers() throws Exception {
        String a="x".repeat(16383)+"🔬"+"来源".repeat(1024);
        String b="🤖".repeat(8999);
        String x=new ReportTextCP12(context).append(a).toString();
        String y=new ReportTextCP12(context).append(b).toString();
        assertEquals(a+b,body(new ReportTextCP12(context).append(normalize(x+y)).toString()));
    }
    @Test public void keepPriorShortTextSemantics() throws Exception {
        assertEquals("EMPTY",normalize(null));
        assertEquals("EMPTY",normalize("  \r\n"));
        assertEquals("短正文",normalize(" \t短正文 \n"));
        assertEquals("短正文",RuntimeTruthSnapshotR906.explicitSnapshotCP4(null," \n短正文\r","empty"));
        assertEquals("short",new ReportTextCP12(context).append("short").toString());
        assertTrue(written.isEmpty());
    }
    @Test public void cannotAliasPayloadUnderUnrelatedDigestName() throws Exception {
        String ref=new ReportTextCP12(context).append("x".repeat(18000)).toString();
        File file=written.values().iterator().next();
        String alias="report-text-"+"0".repeat(64)+".txt";
        Files.copy(file.toPath(),new File(sandbox.getRoot(),alias).toPath());
        String wrong=ref.replace(file.getName(),alias);
        assertThrows(ReportReadContextCP4.ReportReadFailureCP4.class,
                ()->new ReportTextCP12(context).append(wrong));
        assertThrows(ReportReadContextCP4.ReportReadFailureCP4.class,
                ()->new ReportTextCP12(context).append(ref.substring(0,ref.length()-1)));
        Files.write(file.toPath(),"y".repeat(18000).getBytes(StandardCharsets.UTF_8));
        assertThrows(ReportReadContextCP4.ReportReadFailureCP4.class,
                ()->new ReportTextCP12(context).append(ref));
        assertEquals(1,written.size());
    }
}
