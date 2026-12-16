package com.ethk3.novaonepro.r952;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.*;

public final class BoundReceiptR24Test {
    @Rule public final TemporaryFolder root=new TemporaryFolder();
    private static final String M="d".repeat(64);
    private Map<String,Object> write(String raw)throws Exception {
        byte[] bytes=raw.getBytes(UTF_8);
        String h=TrainingCasCP12.hex(TrainingCasCP12.sha().digest(bytes));
        Files.write(path(h),bytes);
        return new TreeMap<>(Map.of("hash",h,"byteCount",(long)bytes.length));
    }
    private Path path(String h){return root.getRoot().toPath().resolve(h+TrainingCasCP12.BOUND_SUFFIX);}
    private String row(String key,int value){
        return StrictCanonicalJson.writeContext(Map.of("manifestHash",M,"target",key,"drawAt",73L,
                "value",value,"text","位置λ✓".repeat(1051)));
    }
    private String read(BoundReceiptR24 r,Map<String,Object> ref,String target)throws IOException{
        BoundReceiptR24.Match hit=r.find(root.getRoot(),ref,target,73,M);
        return hit==null?null:hit.canonical;
    }
    @Test public void forwardBackwardDuplicateAndOtherFileUseFirstExactMatch()throws Exception {
        StringBuilder raw=new StringBuilder("SCBIND1\n");
        for(int i=0;i<32;i++)raw.append(row("2026112700"+(10+i),i)).append('\n');
        Map<String,Object> ref=write(raw.toString());
        BoundReceiptR24 live=new BoundReceiptR24();
        for(int i=0;i<32;i++){
            String target="2026112700"+(10+i);
            String first=read(live,ref,target);
            assertEquals(row(target,i),first);
            assertEquals(read(new BoundReceiptR24(),ref,target),first);
        }
        assertNull(read(live,ref,"202611270042"));
        assertEquals(row("202611270011",1),read(live,ref,"202611270011"));
        // A previously scanned higher issue must still win after a backward turn.
        Map<String,Object> odd=write("SCBIND1\n"+row("C",1)+"\n"+row("A",2)+"\n"+row("C",3)+"\n");
        assertEquals(row("A",2),read(live,odd,"A"));
        assertEquals(row("C",1),read(live,odd,"C"));
        assertEquals(row("C",1),read(live,odd,"C"));
        Map<String,Object> other=write("SCBIND1\n"+row("D",4)+"\n");
        assertEquals(row("D",4),read(live,other,"D"));
    }
    @Test public void reopensFullSealAndValidatesEveryTargetEvenOnResume()throws Exception{
        BoundReceiptR24 live=new BoundReceiptR24();
        String a=row("A",1),b=row("B",2);
        String raw="SCBIND1\n"+a+"\n"+b+"\n";
        Map<String,Object> ref=write(raw);
        assertEquals(a,read(live,ref,"A"));
        assertThrows(IllegalArgumentException.class,()->live.find(root.getRoot(),ref,"B",74,M));
        assertThrows(IllegalArgumentException.class,()->live.find(root.getRoot(),ref,"B",73,"f".repeat(64)));
        Map<String,Object> wrongSize=new TreeMap<>(ref);
        wrongSize.put("byteCount",raw.getBytes(UTF_8).length-1L);
        assertThrows(IllegalArgumentException.class,()->read(live,wrongSize,"B"));
        byte[] bytes=raw.getBytes(UTF_8);
        bytes[9]^=1;
        Files.write(path((String)ref.get("hash")),bytes);
        assertEquals("TRAIN_CAS_HASH",assertThrows(IllegalArgumentException.class,
                ()->read(live,ref,"B")).getMessage());
        assertEquals(b,read(live,write(raw),"B"));
        for(String invalid:List.of("XCBIND1\n"+b+"\n","SCBIND1\n"+b,"SCBIND1\n "+b+"\n",
                "SCBIND1\n{\"target\":\"A\",\"target\":\"B\"}\n"+b+"\n")){
            Map<String,Object> bad=write(invalid);
            assertThrows(IllegalArgumentException.class,()->read(live,bad,"B"));
        }
    }
    @Test public void boundedBulkReaderRetainsStrictUtf8AndNewlines()throws Exception{
        BoundReceiptR24 live=new BoundReceiptR24();
        String max="x".repeat(HistoricalTrainingReceiptCP12.MAX_LINE);
        InputStream input=new ByteArrayInputStream((max+"\n\n尾巴\n").getBytes(UTF_8)){
            @Override public synchronized int read(){throw new AssertionError("single byte on raw file");}
        };
        assertEquals(max,live.read(input));assertEquals("",live.read(input));
        assertEquals("尾巴",live.read(input));assertNull(live.read(input));
        for(byte[] bad:List.of(new byte[]{-1,'\n'},new byte[]{-32,-128,-128,'\n'},
                (max+"x\n").getBytes(UTF_8),"truncated".getBytes(UTF_8))){
            assertThrows(IllegalArgumentException.class,()->new BoundReceiptR24().read(new ByteArrayInputStream(bad)));
        }
    }
}
