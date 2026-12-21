package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.Receipt;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.K;
import static com.ethk3.novaonepro.strategyv2.OrdinalCalibrationR24.*;

public final class OrdinalCalibrationR24Test {
    private static Receipt marks(){
        var r=new Receipt();
        int[] units={2,6,8,14,11,19,8,4,12,16};
        for(int i=0;i<K;i++)r.p[i]=units[i]/100.;
        r.mask=1<<5|1<<9|1<<3;return r;
    }
    @Test public void prefixScoresAndFullInformationAreThoseOfOneCategoricalOutcome(){
        var c=new OrdinalCalibrationR24();
        var ref=marks();
        for(int i=0;i<N;i++)c.weights[i]=StrictMath.sin(i+1)*1.5;
        c.apply(ref);
        var observed=new double[K][N];
        for(int j=0;j<N;j++){
            double saved=c.weights[j],h=1.e-5;
            var l=marks();var r=marks();
            c.weights[j]=saved+h;c.apply(r);
            c.weights[j]=saved-h;c.apply(l);
            for(int y=0;y<K;y++)observed[y][j]=(StrictMath.log(r.p[y])-StrictMath.log(l.p[y]))/(2*h);
            c.weights[j]=saved;
        }
        assertTrue(c.observe(ref.note,6));
        boolean offDiagonal=false;
        for(int i=0;i<N;i++){
            assertEquals(observed[6][i],c.gradient[i],1.e-7);
            double rhs=0.;
            for(int j=0;j<N;j++){
                double fisher=i==j?1.:0.;
                for(int y=0;y<K;y++)fisher+=ref.p[y]*observed[y][i]*observed[y][j];
                double matrix=c.precision[Math.max(i,j)][Math.min(i,j)];
                rhs+=matrix*c.step[j];
                if(i!=j&&Math.abs(matrix)>1.e-4)offDiagonal=true;
                assertEquals(fisher,matrix,1.e-7);
            }
            assertEquals(c.gradient[i],rhs,1.e-12);
        }
        assertTrue(offDiagonal);
    }
    @Test public void probabilityMovesWithoutChangingTheOrderedTripleOrBreakingTies(){
        var c=new OrdinalCalibrationR24();
        var first=marks();var initial=marks();c.apply(first);
        assertArrayEquals(first.p,initial.p,1.e-14);
        for(int j=0;j<100;j++){
            var r=marks();c.apply(r);assertTrue(c.observe(r.note,5));
            double sum=0.;
            for(int k=0;k<K;k++){
                sum+=r.p[k];
                assertTrue(r.p[k]>0.);
                for(int i=0;i<K;i++)assertEquals(Integer.signum(Double.compare(initial.p[k],initial.p[i])),
                        Integer.signum(Double.compare(r.p[k],r.p[i])));
            }
            assertEquals(1.,sum,1.e-12);
        }
        var last=marks();c.apply(last);
        assertTrue(last.p[5]>first.p[5]);
        c.clear();assertFalse(c.observe(last.note,3));assertEquals(0,c.steps);
        var tied=marks();tied.mask=0;c.apply(tied);assertFalse(c.observe(tied.note,5));
        assertArrayEquals(tied.p,initial.p,0.);
    }
}
