package com.ethk3.novaonepro;

import java.lang.management.ManagementFactory;
import java.security.MessageDigest;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

/** Allocations of the real, closed restart stream, excluding the decoder. */
public final class PreparedCost35Test {
    @Test public void flatAndNonFlatProductionRowsPreserveEveryReference() throws Exception {
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        long id=Thread.currentThread().getId();
        assertTrue(bean.isThreadAllocatedMemoryEnabled());
        for(boolean flat:new boolean[]{false,true}){
            var result=SurfaceReplay35Test.runNumerical(flat);
            assertEquals(1200,result.actions.length);
            var original=PreparedCanonicalCodecR335.encode(result);
            var reopened=PreparedCanonicalCodecR335.decode(original);
            assertArrayEquals(original,PreparedCanonicalCodecR335.encode(reopened));
            long before=bean.getThreadAllocatedBytes(id),cpu=bean.getCurrentThreadCpuTime();
            int count=12;
            for(int i=0;i<count;i++){
                byte[] bytes=PreparedCanonicalCodecR335.encode(result);
                assertTrue(Arrays.equals(original,bytes));
            }
            cpu=bean.getCurrentThreadCpuTime()-cpu;
            long per=(bean.getThreadAllocatedBytes(id)-before)/count;
            var hash=java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
            System.out.println("R35_RESTART flat="+flat+" full="+original.length+" sha="+hash+
                    " meanCpuUs="+cpu/count/1000+" meanAllocatedBytes="+per);
            assertTrue("more than three full buffers per original restart image",per<3L*original.length);
        }
    }
}
