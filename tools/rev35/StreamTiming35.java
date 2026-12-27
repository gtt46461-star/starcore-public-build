package com.ethk3.novaonepro;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.zip.*;
import java.io.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** CPU samples only. This does not run an actual full-deadline owner or issue a decision. */
public final class StreamTiming35 {
    static final class Level extends GZIPOutputStream {
        Level(OutputStream s,int compression)throws IOException{
            super(s,32768);
            def.setLevel(compression);
        }
    }
    static void levels(byte[] original,java.lang.management.ThreadMXBean clock)throws Exception{
        byte[] frame;
        try(var in=new GZIPInputStream(new ByteArrayInputStream(original))){frame=in.readAllBytes();}
        for(int level:new int[]{1,2,3,4,5,6}){
            var samples=new long[6];
            int length=0;
            for(int i=0;i<samples.length;i++){
                long a=clock.getCurrentThreadCpuTime();
                var output=new ByteArrayOutputStream(262144);
                try(var z=new Level(output,level)){z.write(frame);}
                samples[i]=(clock.getCurrentThreadCpuTime()-a)/1000;
                length=output.size();
                try(var in=new GZIPInputStream(new ByteArrayInputStream(output.toByteArray()))){
                    assertArrayEquals(frame,in.readAllBytes());
                }
            }
            System.out.println("R35_STREAM_LEVEL level="+level+" length="+length+" cpuUs="+Arrays.toString(samples));
        }
    }
    @Test public void verifyBothUnalteredStreamsOnOriginalProductionSurfaces()throws Exception{
        var clock=ManagementFactory.getThreadMXBean();
        assertTrue(clock.isCurrentThreadCpuTimeSupported());
        for(boolean flat:new boolean[]{false,true}){
            var result=SurfaceReplay35Test.runNumerical(flat);
            var actions=K3ActionSpaceEngine.actionSpaceHash(result.actions);
            var oracle=DeferredEvidenceSnapshotR36.encode(DeferredEvidenceSnapshotR36.fromRuntimeResult(result,null));
            var restart=PreparedCanonicalCodecR335.encode(result);
            assertArrayEquals(restart,PreparedCanonicalCodecR335.encode(PreparedCanonicalCodecR335.decode(restart)));
            if(!flat)levels(oracle,clock);
            int n=20;
            long[] snapshotCpu=new long[n],restartCpu=new long[n],wall=new long[n];
            for(int i=-3;i<n;i++){
                long begin=System.nanoTime(),a=clock.getCurrentThreadCpuTime();
                var stream=DeferredEvidenceSnapshotR36.encodeRuntimeResult(result,null,actions);
                long b=clock.getCurrentThreadCpuTime();
                byte[] prepared=PreparedCanonicalCodecR335.encode(result);
                long c=clock.getCurrentThreadCpuTime(),end=System.nanoTime();
                assertArrayEquals(oracle,stream.bytes);
                assertArrayEquals(restart,prepared);
                if(i>=0){
                    snapshotCpu[i]=(b-a)/1000;restartCpu[i]=(c-b)/1000;wall[i]=(end-begin)/1000;
                }
            }
            System.out.println("R35_STREAM_ORIGINAL flat="+flat+" gzip="+oracle.length+" full="+restart.length+
                    " snapshotUs="+Arrays.toString(snapshotCpu)+" preparedUs="+Arrays.toString(restartCpu)+
                    " wallUs="+Arrays.toString(wall));
        }
    }
}
