package com.ethk3.novaonepro.r952;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.r952.TrainingScanR24.*;
import java.io.*;
import java.util.*;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TrainingScanR24Test {
    private Request request;
    private byte[] raw;
    private final Map<String,Object> protocol=new TreeMap<>();
    private static String hash(String s){return V51ChecksumEngine.sha256(s);}
    private static final int ROWS=687;
    @Before public void create()throws Exception{
        Map<String,Object> header=new TreeMap<>();
        header.put("revision","SCDEV1");header.put("game","PK10");header.put("build","test");
        header.put("scheduleRevision","fixture");header.put("bindings",Collections.emptyList());
        header.put("sourceManifestHash",hash("isolated"));
        DevelopmentInputCP9.Header expected=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(header));
        List<Models.Draw> draws=new ArrayList<>();
        long start=TargetIssueResolver.sequenceOrdinalSU1("202611260001");
        for(int i=0;i<ROWS;i++){
            Models.Draw draw=new Models.Draw();
            draw.issue=TargetIssueResolver.fromSequenceOrdinalSU1(start+i);draw.openTime=1780000000000L+i*60000;
            for(int j=0;j<10;j++)draw.numbers[j]=(i+j)%10+1;
            draws.add(draw);
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        DevelopmentInputCP9.Receipt r=DevelopmentInputCP9.write(out,expected,draws);
        raw=out.toByteArray();
        DevelopmentInputCP9.Split s=DevelopmentInputCP9.splitR24(ROWS,20);
        protocol.put("header",expected.canonical);protocol.put("inputHash",r.inputHash);
        protocol.put("trainFirst",draws.get(s.trainFirst).issue);protocol.put("trainLast",draws.get(s.trainEnd-1).issue);
        protocol.put("validationFirst",draws.get(s.validationFirst).issue);protocol.put("validationLast",draws.get(s.validationEnd-1).issue);
        request=new Request(hash("test task"),r.inputHash,hash(StrictCanonicalJson.writeContext(protocol)),r.byteCount,20,s.trainN,protocol);
    }
    private static Progress next(Request q,byte[] data,Progress p)throws IOException{
        ByteArrayInputStream stream=new ByteArrayInputStream(data);
        assertEquals(p.offset,stream.skip(p.offset));
        return TrainingScanR24.read(stream,q,p,Long.MAX_VALUE);
    }
    @Test public void everyCheckpointRestartsWithoutReReadingThePrefix()throws IOException{
        Progress p=Progress.start(request);
        assertSame(p,TrainingScanR24.read(new ByteArrayInputStream(raw),request,p,0));
        int pages=0;
        while(!p.complete()){
            Progress n=next(request,raw,p);
            assertTrue(n.rows>p.rows&&n.rows<=p.rows+128&&n.offset>p.offset);
            p=new Progress(request,n.count,n.rows,n.offset,n.prior,n.time,n.checkpoint());pages++;
            assertEquals(n.hash,p.hash);
        }
        assertEquals(6,pages);assertEquals(ROWS,p.rows);assertEquals(raw.length,p.offset);
        MemoryBudgetCP4 mem=new MemoryBudgetCP4(DevelopmentInputCP9.RETAINED_BUDGET);
        try(DevelopmentInputCP9.Input full=DevelopmentInputCP9.read(new ByteArrayInputStream(raw),
                raw.length,request.input,request.header,mem)){
            assertEquals(full.rowCount(),p.rows);assertEquals(full.issue(ROWS-1),p.prior);
            assertEquals(full.openTime(ROWS-1),p.time);
        }
        assertEquals(0,mem.used());
    }
    @Test public void tamperedStateRowsTailOrLengthAreRefused()throws IOException{
        Progress first=next(request,raw,Progress.start(request));
        byte[] invalid=first.checkpoint();invalid[0]^=1;
        assertThrows(IllegalArgumentException.class,()->new Progress(request,first.count,first.rows,
                first.offset,first.prior,first.time,invalid));
        for(int offset:new int[]{(int)first.offset+12,(int)first.offset+30,raw.length-1}){
            byte[] bad=raw.clone();bad[offset]^=1;
            assertThrows(IllegalArgumentException.class,()->finish(bad,first));
        }
        assertThrows(IOException.class,()->finish(Arrays.copyOf(raw,raw.length-1),first));
        assertThrows(IllegalArgumentException.class,()->finish(Arrays.copyOf(raw,raw.length+1),first));
        protocol.put("validationFirst","202611260001");
        Request wrong=new Request(request.task,request.input,hash(StrictCanonicalJson.writeContext(protocol)),
                request.bytes,20,request.trainN,protocol);
        assertThrows(IllegalArgumentException.class,()->{
            Progress p=Progress.start(wrong);while(!p.complete())p=next(wrong,raw,p);
        });
    }
    private void finish(byte[] b,Progress p)throws IOException{while(!p.complete())p=next(request,b,p);}
}
