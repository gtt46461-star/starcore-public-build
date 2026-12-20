package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.FactorAxesR24.*;

public final class FactorAxesR24Test {
    @Test public void jointMetricRemovesRedundantDirectionsAndUsesOnlySettledScores(){
        var axes=new FactorAxesR24();
        double[][] x=new double[DIM][K],p=new double[WIDTH][K];
        double[] base=new double[K];Arrays.fill(base,.1);
        for(int j=0;j<K;j++)x[0][j]=x[1][j]=j<5?1.:-1.;
        axes.project(x,base,p);
        assertEquals(2.,p[DIM+1][0],1.e-12);assertEquals(0.,p[DIM][3],1.e-12);
        axes.observe(x,base,1);axes.project(x,base,p);
        assertEquals(2./3,p[DIM+1][0],1.e-12);
        assertEquals(2./3,p[DIM][3],1.e-12);assertEquals(-2./3,p[DIM][8],1.e-12);
        axes.observe(x,base,9);axes.project(x,base,p);
        assertEquals(2./5,p[DIM+1][4],1.e-12);assertEquals(0.,p[DIM][3],1.e-12);
        axes.reset();axes.project(x,base,p);
        assertEquals(2.,p[DIM+1][0],1.e-12);assertEquals(0,axes.observations);
    }
    @Test public void levelShiftsAndLabelRenamingAreIrrelevantAndTiesNeverSplit(){
        double[][] x=new double[DIM][K],y=new double[DIM][K];
        double[][] p=new double[WIDTH][K],q=new double[WIDTH][K];
        double[] base=new double[K],alt=new double[K];
        for(int j=0;j<K;j++){
            base[j]=alt[K-1-j]=(j+1)/55.;
            for(int i=0;i<DIM;i++){x[i][j]=StrictMath.cos(i-j);y[i][K-1-j]=x[i][j]+i;}
        }
        var a=new FactorAxesR24();var b=new FactorAxesR24();
        for(int j=0;j<20;j++){a.observe(x,base,j%K);b.observe(y,alt,K-1-j%K);}
        a.project(x,base,p);b.project(y,alt,q);
        for(int j=0;j<K;j++)for(int k=DIM;k<WIDTH;k++)assertEquals(p[k][j],q[k][K-1-j],1.e-11);
        assertFalse(separated(1.,1.-1.e-12));assertFalse(separated(0.,0.));
        assertTrue(separated(.2,.1));
        x[0][3]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->ordered(x[0],1023,new int[K]));
    }
}
