package com.ethk3.novaonepro.strategyv2;

import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.function.Supplier;
import org.junit.Test;
import static org.junit.Assert.*;

/** Thread allocation measurement on a single JVM. The cursor is the
 * checkpointed control and still snapshots arrays before the first visit. */
public final class JsonCost35Test {
    private static long measure(Supplier<String> writer,String reference,String tag){
        var bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        assertTrue(bean.isThreadAllocatedMemoryEnabled());
        long id=Thread.currentThread().getId();
        assertEquals(reference,writer.get());
        long before=bean.getThreadAllocatedBytes(id),start=System.nanoTime();
        int loops=12;
        for(int i=0;i<loops;i++)assertEquals(reference,writer.get());
        long elapsed=System.nanoTime()-start,total=bean.getThreadAllocatedBytes(id)-before;
        System.out.println("R35_JSON "+tag+" chars="+reference.length()+" bytes="+total/loops+
                " meanUs="+elapsed/loops/1000);
        return total;
    }
    @Test public void primitiveBoardsAvoidAnIntermediateListPerVector(){
        var data=new TreeMap<String,Object>();
        for(int i=0;i<144;i++){
            var board=new TreeMap<String,Object>();
            int[] count=new int[100];double[] p=new double[100];
            for(int k=0;k<100;k++){count[k]=1000+i*100+k;p[k]=count[k]%10*.125;}
            board.put("count",count);board.put("sites",p);
            data.put("matrix-"+i,board);
        }
        String reference=JsonR27.writeCursorR24(data);
        long copy=measure(()->JsonR27.writeCursorR24(data),reference,"cursor");
        long direct=measure(()->JsonR27.write(data),reference,"direct");
        assertTrue("primitive array allocation regression",direct*10<copy*9);
    }
}
