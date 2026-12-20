package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AllocationLossR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;

public final class AllocationHistoryR24Test {
    @Test public void binaryCarryRetainsTheLatestBreakEvenAtPowersOfTwo(){
        var h=new AllocationHistoryR24();var a=new AllocationLossR24();
        var b=new double[D];a.information[0]=2.;
        for(int i=0;i<10000;i++){
            a.gradient[0]=i<512?1.:-1.;
            h.accept(a,2,b);
            if(i==1023){
                h.fit(2,true);assertEquals(0.,h.beta[0],0.);assertEquals(1024,h.selected);
                h.fit(2,false);assertEquals(512,h.start);assertEquals(512,h.selected);
                assertEquals(-512./1025,h.beta[0],1.e-12);
            }
        }
        h.fit(2,true);
        assertEquals(10000,h.receipts());assertEquals(-8976./20001,h.beta[0],1.e-12);
        h.reset();h.fit(D,false);assertEquals(0,h.receipts());
        assertArrayEquals(new double[D],h.beta,0.);
    }
    @Test public void removalDiscardsAllCrossTermsAndIssuedOffsetIsUsedExactlyOnce(){
        var h=new AllocationHistoryR24();var a=new AllocationLossR24();
        double[] b={.5,-.25,.3,-.1,.07};
        for(int i=0;i<D;i++){
            a.gradient[i]=2+i;
            for(int j=0;j<D;j++)a.information[i*D+j]=(i==j?1.:0.)+.5;
        }
        for(int t=0;t<17;t++)h.accept(a,D,b);
        h.fit(D,true);
        for(int i=0;i<D;i++){
            double left=h.beta[i],right=17*a.gradient[i];
            for(int j=0;j<D;j++){
                left+=17*a.information[i*D+j]*h.beta[j];
                right+=17*a.information[i*D+j]*b[j];
            }
            assertEquals(right,left,1.e-9);
        }
        h.discardFrom(2);
        h.fit(D,false);assertTrue(Math.abs(h.beta[0])>.01);
        for(int i=2;i<D;i++)assertEquals(0.,h.beta[i],0.);
    }
}
