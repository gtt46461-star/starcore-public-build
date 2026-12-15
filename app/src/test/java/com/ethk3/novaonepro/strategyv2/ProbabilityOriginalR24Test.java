package com.ethk3.novaonepro.strategyv2;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;

public final class ProbabilityOriginalR24Test {
    @Test public void partialDoubleCannotBecomeALegalTenEntryVector() {
        byte[] old=StoreR27.pack(new double[]{.25,.25,.25,.25,0,0,0,0,0,0});
        assertEquals(80,old.length);assertEquals(10,StoreR27.unpack(old).length);
        for(int n:new int[]{79,81,82,83,84,85,86,87}){
            try{StoreR27.unpack(Arrays.copyOf(old,n));fail("discarded trailing bytes "+n);}
            catch(IllegalArgumentException missing){assertTrue(missing.getMessage().contains("PARTIAL_DOUBLE"));}
        }
        assertEquals(0,StoreR27.unpack(new byte[0]).length);
        assertEquals(11,StoreR27.unpack(new byte[88]).length);
    }
    @Test public void exactlyOriginalTenDoublesAndNeverASentinelAsAPrediction(){
        double[] p={.25,.25,.25,.125,.125,0,0,0,0,0};
        byte[] old=StoreR27.pack(p);
        String h=StatsR27.sha256(old);
        assertArrayEquals(old,ProbabilityOriginalR24.encode(p));
        assertArrayEquals(p,ProbabilityOriginalR24.decode(old,h,1e-9),0);
        assertTrue(ProbabilityOriginalR24.abstention(new byte[80]));
        assertFalse(ProbabilityOriginalR24.valid(new byte[80],1e-6));
        assertFalse(ProbabilityOriginalR24.abstention(old));
        for(int n:new int[]{0,72,79,80,81,82,83,84,85,86,87,88}){
            var trial=Arrays.copyOf(old,n);
            assertEquals("raw="+n,n==80,ProbabilityOriginalR24.valid(trial,1e-6));
            System.out.println("R24_ORIGINAL_TEN bytes="+n+" accepted="+ProbabilityOriginalR24.valid(trial,1e-6));
        }
        for(double bad:new double[]{-Double.MIN_VALUE,-.1,Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,1.01,.0001}){
            double[] q=p.clone();q[9]=bad;
            assertFalse(ProbabilityOriginalR24.valid(StoreR27.pack(q),1e-6));
            try{ProbabilityOriginalR24.encode(q);fail("bad="+bad);}catch(IllegalArgumentException rejected){}
        }
        assertFalse(ProbabilityOriginalR24.valid(old,Double.NaN));
        assertFalse(ProbabilityOriginalR24.valid(old,.01));
        byte[] changed=old.clone();changed[7]^=1;
        assertTrue(ProbabilityOriginalR24.valid(changed,1e-6));
        try{ProbabilityOriginalR24.decode(changed,h,1e-6);fail("one bit");}
        catch(IllegalArgumentException correct){assertEquals(ProbabilityOriginalR24.HASH,correct.getMessage());}
        assertArrayEquals(old,StoreR27.pack(ProbabilityOriginalR24.decode(old,h,1e-6)));
    }
}
