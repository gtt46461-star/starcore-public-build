package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.*;
import static com.ethk3.novaonepro.strategyv2.AllocationLossR24.*;

public final class AllocationLossR24Test {
    static final int[] labels={4,3,1,10,7,9,2,5,6,8};
    static double[][] fields(int n){
        Random r=new Random(3415);double[][] x=new double[n][];
        for(int j=0;j<n;j++)x[j]=AllocationInputR24Test.values(r);
        return x;
    }
    static AllocationLossR24 evaluate(double[] b,double[][] x,boolean triple){
        var a=new AllocationLossR24();double[] score=new double[CELLS];
        for(int k=0;k<b.length;k++)for(int i=0;i<CELLS;i++)score[i]+=b[k]*x[k][i];
        a.observe(x,b.length,score,labels,triple);return a;
    }
    @Test public void likelihoodScoreAndCurvatureMatchAllFiniteDifferences(){
        double[][] x=fields(D);
        for(boolean triple:new boolean[]{false,true}){
            double[] b={.37,-.25,.16,-.48,.09};
            var a=evaluate(b,x,triple);
            assertEquals(triple?120:45,a.terms);
            assertEquals(1.,a.terms*a.weight,1.e-13);
            for(int j=0;j<b.length;j++){
                double h=1.e-5;
                b[j]+=h;var high=evaluate(b,x,triple);
                b[j]-=2*h;var low=evaluate(b,x,triple);b[j]+=h;
                assertEquals(a.gradient[j],(high.gain-low.gain)/(2*h),1.e-8);
                for(int k=0;k<b.length;k++)assertEquals(a.information[j*D+k],
                        (low.gradient[k]-high.gradient[k])/(2*h),1.e-8);
            }
        }
    }
    @Test public void swapsAreDistinctFromCyclesAndEveryConstantEndpointEffectCancels(){
        var f=fields(D);var x=f[0];
        for(int i=0;i<CELLS;i++)x[i]=2.*(i/N)-3.*(i%N);
        var b=new double[]{1.,.3,-.2,.4,.2};
        var a=evaluate(b,f,false);var c=evaluate(b,f,true);
        assertNotEquals(a.gain,c.gain,.001);
        for(var m:Arrays.asList(a,c)){
            assertEquals(0.,m.gradient[0],0.);
            for(int j=0;j<D;j++)assertEquals(0.,m.information[j],0.);
        }
        assertEquals(0.,evaluate(new double[D],f,true).gain,1.e-14);
        var duplicate=labels.clone();duplicate[0]=labels[2];
        assertThrows(IllegalArgumentException.class,()->a.observe(f,D,x,duplicate,false));
        duplicate[0]=0;
        assertThrows(IllegalArgumentException.class,()->a.observe(f,D,x,duplicate,true));
    }
}
