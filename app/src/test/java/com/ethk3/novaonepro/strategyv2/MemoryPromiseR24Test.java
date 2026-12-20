package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MemoryBudgetR31.*;

/** Controlled measurements straddling the exact admission boundary. */
public class MemoryPromiseR24Test {
    static final long M=1L<<20;
    @Test public void researchAdmitsOnlyNewlyObservedSpaceAfterPendingPromises(){
        for(long freed:new long[]{0L,12*M-1,12*M,40*M}){
            long[] held={160*M};
            var b=new MemoryBudgetR31(()->{
                long at=System.nanoTime();
                return new Measurement(1,"LAB_CONTROL",512*M,held[0],-1,-1,-1,false,at,at);
            },new Config());
            long available=(long)b.snapshot().get("optionalUnallocatedHeadroomBytes");
            long promised=available-4*M;
            var owner=b.tryAcquire("test-live-promise",Kind.CHECKPOINT,promised,()->false);
            assertTrue(owner.acquired());
            try{
                assertEquals(4*M,b.snapshot().get("optionalUnallocatedHeadroomBytes"));
                held[0]-=freed;
                var request=b.tryAcquire("test-research",Kind.RESEARCH,16*M,()->false);
                try{
                    assertEquals(freed>=12*M?WaitReason.NONE:WaitReason.DECLARED_CAPACITY,request.reason);
                    long extra=freed>=12*M?16*M:0L;
                    assertEquals(promised+extra,b.snapshot().get("pendingJavaAllocationBytes"));
                    assertEquals(4*M+freed-extra,b.snapshot().get("optionalUnallocatedHeadroomBytes"));
                    assertFalse(owner.lease.isClosed());
                }finally{if(request.acquired())request.lease.close();}
                assertEquals(promised,b.snapshot().get("pendingJavaAllocationBytes"));
            }finally{owner.lease.close();}
            assertEquals(0L,b.snapshot().get("pendingJavaAllocationBytes"));
        }
    }
}
