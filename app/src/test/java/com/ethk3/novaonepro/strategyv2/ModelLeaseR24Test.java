package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.CancellationException;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MemoryBudgetR31.*;

public class ModelLeaseR24Test {
    static MemoryBudgetR31 budget(){
        return new MemoryBudgetR31(()->new Measurement(7,"test",10000000,10000,-1,-1,-1,null,
                System.nanoTime(),0),new Config());
    }
    static final class Model {final double[][] weights=new double[192][8];}
    @Test public void interruptedOrReleasedWitnessCannotPublishOrHideHeapUsage(){
        MemoryBudgetR31 m=budget();
        Model model=new Model();
        final Lease claim=m.tryAcquire("learn",Kind.MODEL,32768,()->false).lease;
        assertNotNull(claim);
        for(int round=0;round<2;round++){
            final boolean close=round==1;
            List<Object> visit=new AbstractList<Object>(){
                public int size(){return model.weights.length;}
                public Object get(int i){
                    assertFalse("graph walked under budget monitor",Thread.holdsLock(m));
                    if(i==5){
                        if(close)claim.close();
                        else Thread.currentThread().interrupt();
                    }
                    return model.weights[i];
                }
            };
            try{
                if(close){
                    IllegalStateException e=assertThrows(IllegalStateException.class,
                            ()->claim.allocatedOwnedPrimitiveGraphR31(model,visit));
                    assertEquals("R31_MEMORY_CLOSED_ALLOCATION",e.getMessage());
                }else{
                    assertThrows(CancellationException.class,()->claim.allocatedOwnedPrimitiveGraphR31(model,visit));
                    assertFalse(claim.isClosed());
                }
            }finally{Thread.interrupted();}
        }
        assertTrue(claim.isClosed());
        assertEquals(0,((Number)m.snapshot().get("activeLeaseCount")).longValue());
    }
    @Test public void duplicateBackingOverflowAndSecondRegistrationRemainDenied(){
        MemoryBudgetR31 m=budget();
        Model model=new Model();
        try(Lease l=m.tryAcquire("learn",Kind.MODEL,32768,()->false).lease){
            assertThrows(IllegalArgumentException.class,()->l.allocatedOwnedPrimitiveGraphR31(model,
                    Arrays.asList(model.weights[1],model.weights[1])));
            assertThrows(IllegalArgumentException.class,()->l.allocatedOwnedPrimitiveGraphR31(model,
                    Collections.singletonList(new long[4097])));
            List<Object> arrays=new ArrayList<>(Arrays.asList(model.weights));
            l.allocatedOwnedPrimitiveGraphR31(model,arrays);
            assertThrows(IllegalStateException.class,()->l.allocatedOwnedPrimitiveGraphR31(model,arrays));
        }
    }
}
