package com.ethk3.novaonepro;

import com.ethk3.novaonepro.TypedAtomMoleculeGraphR930.Value;
import java.lang.management.ManagementFactory;
import org.junit.Test;
import static org.junit.Assert.*;

/** Host-only heap regression for the ten-way scoring nodes in the R952 sandbox. */
public final class GraphHeap35Test {
    @Test public void predictionValuesKeepTheirFrozenIdentityWithinTheHostHeapBudget() {
        var meter=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        assertTrue(meter.isThreadAllocatedMemoryEnabled());
        long thread=Thread.currentThread().getId();
        double[] input={.6,-.3,.1,-0.,Double.MIN_NORMAL,Double.MIN_VALUE,10.,19.,0.,Double.NaN};
        boolean[] mask={true,true,true,true,true,true,false,true,true,false};
        String source=V51ChecksumEngine.sha256("CP4");
        int n=8192;
        String[] gold=new String[256];
        for(int i=0;i<gold.length;i++){
            input[0]=i/257.;
            StringBuilder s=new StringBuilder("R958_VALUE2|202612250333|1798382823000|").append(source);
            for(int j=0;j<input.length;j++)
                s.append('|').append(mask[j]?1:0).append(':').append(Long.toHexString(Double.doubleToLongBits(input[j])));
            gold[i]=V51ChecksumEngine.sha256(s.toString());
        }
        for(int turn=0;turn<2;turn++){
            long bytes=meter.getThreadAllocatedBytes(thread);
            long start=meter.getCurrentThreadCpuTime();
            for(int i=0;i<n;i++){
                input[0]=(i&255)/257.;
                var v=new Value(input,mask,"202612250333",1798382823000L,i,source);
                assertEquals(gold[i&255],v.valueHash);
            }
            long cpu=meter.getCurrentThreadCpuTime()-start;
            long average=(meter.getThreadAllocatedBytes(thread)-bytes)/n;
            System.out.println("R35_GRAPH turn="+turn+" count="+n+" bytes="+average+" cpuNs="+cpu/n);
            // Two primitive snapshots and SHA-256 bytes/text fit without a full canonical copy.
            if(turn==1)assertTrue("CP4 duplicated temporary graph bytes "+average,average<768);
        }
    }
}
