package com.ethk3.novaonepro.strategyv2;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomCalibrationR24.*;
import static com.ethk3.novaonepro.strategyv2.AtomReliabilityR24.*;

public final class AtomCalibrationR24Test {
    @Test public void fixedGridPreservesRankingAndRejectsInsufficientSupport(){
        double[] p={.33,.19,.14,.10,.09,.05,.04,.03,.02,.01};
        for(int t=0;t<5;t++){
            double[] q=scale(p,t);
            assertEquals(1,java.util.Arrays.stream(q).sum(),1e-14);
            assertEquals(7,new Position(.30,q,7).rankedK3);
        }
        assertEquals(-1,temperature(new double[]{1,2,0,0,1},29));
        assertEquals(0,temperature(new double[]{1,2,1,1,1},30));
        assertEquals(4,temperature(new double[]{1,3,4,5,.9},30));
        assertThrows(IllegalArgumentException.class,()->temperature(new double[]{0,0,0,0,Double.NaN},31));
        assertEquals("SHADOW_PICK",decision(new Position(.1,p,11),true));
        assertEquals("SHADOW_ABSTAIN",decision(new Position(.99,p,56),true));
        assertEquals("UNSELECTED",decision(new Position(.99,p,7),false));
    }
    @Test public void emptyInitialStateRoundTripsAndRejectsMutatedSupport()throws Exception{
        Fit f=new Fit();byte[] b=f.encode();
        assertEquals(0,Fit.decode(b).complete);b[3]=1;
        assertThrows(IllegalArgumentException.class,()->Fit.decode(b));
        assertThrows(IllegalArgumentException.class,()->Fit.decode(new byte[1293]));
    }
}
