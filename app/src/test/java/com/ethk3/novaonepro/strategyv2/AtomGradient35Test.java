package com.ethk3.novaonepro.strategyv2;

import java.nio.ByteBuffer;
import org.junit.Test;
import static org.junit.Assert.*;

/** Independent centered differences under an identical dropout stream.
 * Read back the actual first and second moments from the checkpoint. */
public final class AtomGradient35Test {
    private static final double[][] X={{.33,.6,-.15},{.78,-.32,.41},{.4,.13,-.42}};
    private static final int[] Y={0,1,1}, LABEL={5,9,-1};
    private static final long STREAM=431;
    private static double cost(AtomNetR27 net,boolean dropout){
        StatsR27.SplitMix r=dropout?new StatsR27.SplitMix(STREAM):null;
        double result=0;
        for(int i=0;i<X.length;i++){
            var o=net.forward(X[i],r);
            result-=Math.log(Y[i]==1?o.pHit:1-o.pHit);
            if(LABEL[i]>=0)result-=.5*Math.log(o.pClass[LABEL[i]]);
        }
        result/=X.length;
        double[][] p=net.params();
        for(int i=0;i<p.length;i+=2)for(double v:p[i])result+=.5*1e-4*v*v;
        return result;
    }
    private static void check(boolean dropout){
        var net=new AtomNetR27(3,2605);
        var after=net.copy();
        after.trainBatch(X,Y,LABEL,.0005,dropout?new StatsR27.SplitMix(STREAM):null);
        byte[] original=after.encode();
        var read=ByteBuffer.wrap(AtomNetR27.decode(original).encode());
        read.position(8);assertEquals(1,read.getLong());
        double eps=1e-6,ss=0,worst=0;
        int seen=0;
        for(double[] p:net.params()){
            int n=p.length,offset=read.position();
            for(int k=0;k<n;k++){
                double before=p[k];
                p[k]=before+eps;double plus=cost(net,dropout);
                p[k]=before-eps;double minus=cost(net,dropout);
                p[k]=before;
                double numerical=(plus-minus)/(2*eps);
                double m=read.getDouble(offset+8*(n+k)),v=read.getDouble(offset+8*(2*n+k));
                assertEquals("moment "+seen,numerical,m/.1,2e-8);
                assertEquals("square "+seen,numerical*numerical,v/.001,2e-8);
                worst=Math.max(worst,Math.abs(numerical-m/.1));
                ss+=numerical*numerical;seen++;
                double weight=read.getDouble(offset+8*k);
                assertEquals(before-.0005*(m/(1-.9))/(Math.sqrt(v/(1-.999))+1e-8),weight,1e-15);
            }
            read.position(offset+3*n*8);
        }
        assertEquals(net.parameterCount(),seen);assertFalse(read.hasRemaining());
        assertEquals(Math.sqrt(ss),after.lastStep().gradientNorm,2e-8);
        System.out.println("ATOM_GRADIENT coordinates="+seen+" dropout="+dropout+" worst="+worst);
    }
    @Test public void checkSharedLayersAndBothHeads(){check(false);}
    @Test public void checkSharedLayersAndBothHeadsWithDropout(){check(true);}
    @Test public void invalidLastPositionDoesNotAdvanceAnyLayerOrStream(){
        var net=new AtomNetR27(3,2605);
        var rng=new StatsR27.SplitMix(STREAM);
        byte[] before=net.encode();
        assertThrows(IllegalArgumentException.class,()->net.trainBatch(X,Y,new int[]{5,9,10},.0005,rng));
        assertTrue(java.util.Arrays.equals(before,net.encode()));assertEquals(STREAM,rng.state);
        assertNull(net.lastStep());
    }
}
