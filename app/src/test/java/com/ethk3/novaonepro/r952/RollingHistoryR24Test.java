package com.ethk3.novaonepro.r952;
import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public final class RollingHistoryR24Test {
    @Test public void boundaryPreservesAllThreePartitions(){
        DevelopmentInputCP9.Split s=DevelopmentInputCP9.splitR24(5000,4579);
        assertEquals(4579,s.trainFirst);assertEquals(300,s.trainN);
        assertEquals(4879,s.embargo);assertEquals(4880,s.validationFirst);
        assertEquals(120,s.validationEnd-s.validationFirst);
        for(boolean bound:new boolean[]{false,true})
            assertEquals(5000,DevelopmentProductionCP12.historyReadLimitR72(4579,bound));
    }
    @Test public void permanentlyImpossibleIsDistinctFromUnavailable(){
        for(int h:new int[]{4580,5000}){
            assertEquals(DevelopmentInputCP9.INCOMPATIBLE,assertThrows(IllegalArgumentException.class,
                ()->DevelopmentInputCP9.splitR24(5000,h)).getMessage());
            for(boolean bound:new boolean[]{false,true})
                assertEquals(DevelopmentInputCP9.INCOMPATIBLE,assertThrows(DevelopmentProductionCP12.Wait.class,
                    ()->DevelopmentProductionCP12.selectHistoryCP12(Collections.emptyList(),h,bound)).reason);
        }
        assertEquals("WAIT_HISTORY",assertThrows(IllegalArgumentException.class,
            ()->DevelopmentInputCP9.splitR24(4999,4579)).getMessage());
        assertEquals("WAIT_HISTORY",assertThrows(DevelopmentProductionCP12.Wait.class,
            ()->DevelopmentProductionCP12.selectHistoryCP12(Collections.emptyList(),4579,false)).reason);
    }
}
