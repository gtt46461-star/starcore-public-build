package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationFrameR24.*;

public final class CircuitMetricR24Test {
    private static double rectangle(double[] x,int i,int j,int y,int z){
        return x[K*i+y]+x[K*j+z]-x[K*i+z]-x[K*j+y];
    }
    // Direct, unordered-pair conditional covariance. Avoid sharing
    // either the production accumulation or the orthogonalization.
    private static double inner(double[] a,double[] b,double[] base,int t){
        double v=0.;
        for(int i=0;i<K;i++)if(i!=t)for(int u=0;u<K;u++)for(int w=0;w<K;w++)if(u!=w){
            double p=1./(1.+StrictMath.exp(rectangle(base,t,i,w,u)));
            v+=p*(1.-p)*rectangle(a,t,i,w,u)*rectangle(b,t,i,w,u)*.5;
        }
        return v;
    }
    @Test public void constrainedDifferentialMatchesEveryWeightAndNuisanceIsOrthogonal(){
        var rng=new Random(4759);
        var base=new Receipt();double[] x=new double[CELLS*WIDTH];
        var a=new double[CELLS];var b=new double[CELLS];var t=new double[CELLS];
        for(int i=0;i<x.length;i++)x[i]=rng.nextGaussian()*.3;
        for(int i=0;i<CELLS;i++){
            base.value[i]=rng.nextGaussian()*.6;a[i]=x[WIDTH*i+L];b[i]=x[WIDTH*i+B];
        }
        int[] y=CircuitPolicyR24Test.shuffle(rng);
        for(boolean rotate:new boolean[]{true,false}){
            var m=new CircuitMetricR24();var net=new ExchangeNetworkR24(true);
            var f=new Receipt();var loss=new ExchangeLossR24();
            for(int k=0;k<SIZE;k++)net.weights[k]=rng.nextGaussian()*.4;
            m.prepare(base,x,4);assertEquals(3,m.rank);
            net.issue(x,f);m.forward(f);
            for(int i=0;i<CELLS;i++)t[i]=f.value[i]-base.value[i];
            for(double[] q:new double[][]{a,b,base.value})assertEquals(0.,inner(q,t,base.value,4),1.e-11);
            assertTrue(RelationFrameR24.dot(t,t)>0.&&RelationFrameR24.dot(t,t)<K-1);
            assertThrows(IllegalArgumentException.class,()->m.forward(f));
            assertThrows(IllegalArgumentException.class,()->net.differentiate(rotate,x,y,f));
            net.differentiate(rotate,x,y,f,m);
            var grad=net.grad.clone();
            for(int i=0;i<SIZE;i++){
                double old=net.weights[i],step=1.e-5;
                net.weights[i]=old+step;var u=new Receipt();
                net.issue(x,u);m.forward(u);loss.compute(rotate,u.value,y);double d=loss.gain;
                net.weights[i]=old-step;
                net.issue(x,u);m.forward(u);loss.compute(rotate,u.value,y);d-=loss.gain;
                net.weights[i]=old;
                assertEquals("weight "+i,d/(2*step),grad[i],1.e-8);
            }
            // Later updates to current weights cannot change the gradient
            // of the issued residual. Nor may they change its projection.
            Arrays.fill(net.weights,-.4);
            m.prepare(base,x,4);net.differentiate(rotate,x,y,f,m);
            assertArrayEquals(grad,net.grad,0.);
        }
    }
    @Test public void identicalLinearDirectionsAndInterceptsCannotBecomeAnInnovation(){
        var m=new CircuitMetricR24();var base=new Receipt();var f=new Receipt();
        var x=new double[WIDTH*CELLS];var rng=new Random(9);
        for(int i=0;i<CELLS;i++){
            double q=rng.nextGaussian();
            x[i*WIDTH+L]=q;x[i*WIDTH+B]=-3*q;
            base.value[i]=q+i/K*.03;
            f.value[i]=2*q+i%K;
        }
        m.prepare(base,x,0);assertEquals(1,m.rank);
        m.forward(f);assertArrayEquals(base.value,f.value,1.e-12);
        Arrays.fill(x,0.);Arrays.fill(base.value,0.);
        m.prepare(base,x,0);assertEquals(0,m.rank);
    }
}
