package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.io.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Local controlled performance and format check. No future or device claim. */
public class AtomRestartR24Test {
    @Test public void measuredCheckpointRoundTripAndContinuation()throws Exception{
        var d=new RankR24Test.Data(288);
        var s=d.initial;
        for(int i=0;i<8;i++)s.work(d.rows::get);
        assertEquals("TRAIN",s.phase);s.trainingMs=0;
        byte[] frozen=s.encode();
        String id=StatsR27.sha256(frozen);
        int n=25;
        long[] ms=new long[n],write=new long[n];
        AtomNetSessionR30 clone=null;
        for(int i=-7;i<n;i++){
            long t=System.nanoTime();
            byte[] frame=s.encode();
            long u=System.nanoTime();
            clone=AtomNetSessionR30.decode(frame,StatsR27.sha256(frame));
            long v=System.nanoTime();
            if(i>=0){ms[i]=v-u;write[i]=u-t;}
            assertArrayEquals(frozen,frame);
            assertArrayEquals(frozen,clone.encode());
        }
        Arrays.sort(ms);Arrays.sort(write);
        System.out.println("PROBE CHECKPOINT_CPU_FIXTURE input="+s.input+" samples="+s.pretrainSamples+
                " size="+frozen.length+" encodeNs="+write[n/2]+" restoreNs="+ms[n/2]+" sha="+id);
        clone.work(d.rows::get);
        assertArrayEquals(frozen,s.encode());
        s.work(d.rows::get);
        s.trainingMs=clone.trainingMs=0;
        assertArrayEquals(clone.encode(),s.encode());
        System.out.println("PROBE NEXT_GRADIENT "+StatsR27.sha256(s.encode()));
    }

    @Test public void replayBufferRestoresEveryExampleAndRollback()throws Exception{
        var d=new RankR24Test.Data(288);
        var s=d.initial;
        s.work(d.rows::get);
        s.trainer.checkpoint=s.trainer.net.encode();
        assertTrue(s.trainer.buffer.isEmpty());
        for(int i=0;i<AtomNetTrainerR27.REPLAY;i++)
            s.trainer.buffer.add(d.rows.get(i%d.rows.size()));
        ModelArtifactR29 model=new ModelArtifactR29(s.trainer,s.ftrl,s.datasetHash,s.observedThrough);
        byte[] reference=model.encode();
        long[] write=new long[7],read=new long[7];
        for(int i=-2;i<write.length;i++){
            long start=System.nanoTime();
            byte[] frame=model.encode();
            long encoded=System.nanoTime();
            ModelArtifactR29 copy=ModelArtifactR29.decode(frame,StatsR27.sha256(frame));
            long end=System.nanoTime();
            if(i>=0){write[i]=encoded-start;read[i]=end-encoded;}
            assertEquals(AtomNetTrainerR27.REPLAY,copy.trainer.buffer.size());
            assertArrayEquals(reference,frame);
            assertArrayEquals(reference,copy.encode());
        }
        Arrays.sort(write);Arrays.sort(read);
        System.out.println("PROBE REPLAY_CPU_FIXTURE samples="+s.trainer.buffer.size()+
                " size="+reference.length+" encodeNs="+write[3]+" restoreNs="+read[3]+" sha="+StatsR27.sha256(reference));
    }

    @Test public void streamedManifestPreservesScalarBoundariesAndResumeBytes()throws Exception{
        class Store implements ChunkedCheckpointR26.Store{
            final Map<String,byte[]> parts=new TreeMap<>();
            public String put(byte[] b){
                String id=StatsR27.sha256(b);parts.put(id,b);return id;
            }
            public InputStream open(String id){return new ByteArrayInputStream(parts.get(id));}
        }
        byte[] values=new byte[1_100_017];
        new Random(42720).nextBytes(values);
        Arrays.fill(values,3000,303000,(byte)0);
        Store single=new Store(),group=new Store();
        byte[] before=ChunkedCheckpointR26.write(out->{
            for(int i=7;i<values.length-1;i++)out.writeByte(values[i]);
        },single);
        byte[] after=ChunkedCheckpointR26.write(out->{
            // Interleaved odd fragments must preserve the same carry state.
            int at=7;
            for(int len:new int[]{1,4094,13005,262144,0,11,8192,68931}){
                out.write(values,at,len);at+=len;
                out.writeByte(values[at++]);
            }
            out.write(values,at,values.length-1-at);
        },group);
        assertArrayEquals(before,after);assertEquals(single.parts.keySet(),group.parts.keySet());
        assertTrue(single.parts.size()>4);
        for(String part:single.parts.keySet())assertArrayEquals(single.parts.get(part),group.parts.get(part));
        try(var in=ChunkedCheckpointR26.open(after,group)){
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] page=new byte[997];
            for(int n;(n=in.read(page))!=-1;)bytes.write(page,0,n);
            assertArrayEquals(Arrays.copyOfRange(values,7,values.length-1),bytes.toByteArray());
        }
        assertThrows(IndexOutOfBoundsException.class,()->ChunkedCheckpointR26.write(out->
                out.write(values,values.length-8,9),group));
    }
    private static DataInputStream stream(byte[] src){return new DataInputStream(new ByteArrayInputStream(src));}

    @Test public void bulkDoublesAndHashMatchOriginalScalarEncodingAcrossPages()throws Exception{
        double[] row=new double[4097];
        for(int i=0;i<row.length;i++)row[i]=Math.sin(i);
        row[0]=-0.0;row[1024]=Double.MIN_VALUE;row[2049]=Double.MAX_VALUE;
        AtomWireR24 wire=new AtomWireR24();
        ByteArrayOutputStream block=new ByteArrayOutputStream(),reference=new ByteArrayOutputStream();
        DataOutputStream scalar=new DataOutputStream(reference),dst=new DataOutputStream(block);
        for(double v:row)scalar.writeDouble(v);
        wire.doubles(dst,row);
        assertArrayEquals(reference.toByteArray(),block.toByteArray());
        double[] restored=new double[row.length];
        wire.readFinite(stream(block.toByteArray()),restored);
        assertArrayEquals(row,restored,0);
        assertEquals(Long.MIN_VALUE,Double.doubleToRawLongBits(restored[0]));
        byte[] truncated=Arrays.copyOf(block.toByteArray(),block.size()-1);
        assertThrows(EOFException.class,()->wire.readFinite(stream(truncated),restored));
        row[4096]=Double.longBitsToDouble(0xfff0000000000001L);
        block.reset();reference.reset();
        for(double v:row)scalar.writeDouble(v);
        wire.doubles(dst,row);
        assertArrayEquals(reference.toByteArray(),block.toByteArray());
        assertThrows(IOException.class,()->wire.readFinite(stream(block.toByteArray()),restored));
        reference.reset();
        scalar.write("R342_ATOMNET_PARAMETERS_1".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        double[][] layers={new double[511],new double[0],row,new double[]{2,3.25,-0.0}};
        for(double[] layer:layers){
            scalar.writeLong(layer.length);
            for(double v:layer)scalar.writeDouble(v);
        }
        assertEquals(StatsR27.sha256(reference.toByteArray()),AtomNetR27.parameterHashR342(layers));
    }

    @Test public void shuffledRowsCheckDuplicatesAcrossPagesAndTruncation()throws Exception{
        AtomWireR24 wire=new AtomWireR24();
        for(int length:new int[]{1,2047,2048,2049,35600}){
            ByteArrayOutputStream block=new ByteArrayOutputStream(),reference=new ByteArrayOutputStream();
            DataOutputStream scalar=new DataOutputStream(reference);
            int[] arr=new int[length],out=new int[length];
            for(int i=0;i<length;i++)scalar.writeInt(arr[i]=length-i-1);
            wire.order(new DataOutputStream(block),arr);
            byte[] encoded=block.toByteArray();
            assertArrayEquals(reference.toByteArray(),encoded);
            wire.readPermutation(stream(encoded),out);
            assertArrayEquals(arr,out);
            assertThrows(EOFException.class,()->wire.readPermutation(stream(Arrays.copyOf(encoded,encoded.length-1)),out));
            for(int bad:new int[]{-1,length,length>1?arr[0]:2}){
                java.nio.ByteBuffer.wrap(encoded).putInt(encoded.length-4,bad);
                assertThrows(IOException.class,()->wire.readPermutation(stream(encoded),out));
            }
        }
    }

    @Test public void restoredNetworkRejectsCorruptMomentsEvenWithValidLength()throws Exception{
        byte[] bytes=new RankR24Test.Data(288).initial.trainer.net.encode();
        for(double bad:new double[]{-0.1,Double.NaN,Double.POSITIVE_INFINITY}){
            java.nio.ByteBuffer.wrap(bytes).putDouble(bytes.length-8,bad);
            assertThrows(IOException.class,()->ModelArtifactR29.network(bytes));
        }
        assertThrows(IOException.class,()->ModelArtifactR29.network(Arrays.copyOf(bytes,bytes.length-1)));
    }
}
