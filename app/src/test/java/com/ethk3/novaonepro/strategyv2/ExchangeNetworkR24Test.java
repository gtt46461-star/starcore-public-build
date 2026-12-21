package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.RelationFrameR24.*;
import static com.ethk3.novaonepro.strategyv2.ExchangeNetworkR24.*;

public final class ExchangeNetworkR24Test {
    private static int[] outcome(){
        return new int[]{6,3,1,0,2,5,8,9,7,4};
    }
    static double[] input(){
        var a=new double[CELLS*WIDTH];var r=new Random(71);
        for(int i=0;i<a.length;i++)a[i]=.45*r.nextGaussian();
        return a;
    }
    static double score(double[] energy,int[] answer){
        double s=0.;
        for(int i=0;i<K;i++)s+=energy[K*i+answer[i]];
        return s;
    }
    static double brute(boolean triple,double[] energy,int[] y){
        double original=score(energy,y);
        double sum=0.;int n=0;
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            if(!triple){
                int[] alt=y.clone();alt[i]=y[j];alt[j]=y[i];
                sum+=StrictMath.log(2./(1.+StrictMath.exp(score(energy,alt)-original)));n++;
            }else for(int k=j+1;k<K;k++){
                int[] alt=y.clone();alt[i]=y[j];alt[j]=y[k];alt[k]=y[i];
                int[] rev=y.clone();rev[i]=y[k];rev[k]=y[j];rev[j]=y[i];
                sum+=StrictMath.log(3./(1.+StrictMath.exp(score(energy,alt)-original)
                        +StrictMath.exp(score(energy,rev)-original)));n++;
            }
        }
        assertEquals(triple?120:45,n);return sum/n;
    }
    @Test public void allConditionalGradientsAgreeWithExplicitPermutationLikelihood(){
        var r=new Random(78911);var x=input();int[] y=outcome();
        for(boolean triple:new boolean[]{false,true})for(boolean deep:new boolean[]{false,true}){
            var net=new ExchangeNetworkR24(deep);
            var f=new Receipt();
            net.issue(x,f);net.differentiate(triple,x,y,f);
            assertEquals(0.,net.loss.gain,1e-14);
            assertEquals(triple?240:45,net.loss.alternatives);
            for(int i=0;i<SIZE;i++)net.weights[i]+=r.nextGaussian()*.34;
            net.issue(x,f);net.differentiate(triple,x,y,f);
            assertEquals(brute(triple,f.value,y),net.loss.gain,1e-13);
            for(int i=0;i<K;i++){
                double row=0.,column=0.;
                for(int j=0;j<K;j++){row+=net.loss.change[K*i+j];column+=net.loss.change[K*j+i];}
                assertEquals(0.,row,1e-14);assertEquals(0.,column,1e-14);
            }
            double eps=1.e-6;
            for(int i=0;i<SIZE;i++){
                double p=net.weights[i];
                net.weights[i]=p+eps;net.issue(x,f);double plus=brute(triple,f.value,y);
                net.weights[i]=p-eps;net.issue(x,f);double minus=brute(triple,f.value,y);
                net.weights[i]=p;
                assertEquals("weight "+i,(plus-minus)/(2.*eps),net.grad[i],3.e-9);
                if(!deep&&i>=WIDTH)assertEquals(0.,net.grad[i],0.);
            }
        }
    }
    @Test public void delayedDifferentiationUsesTheIssuedWeightsAndNeverCrossesAnEpoch(){
        int[] y=outcome();double[] x=input();
        var net=new ExchangeNetworkR24(true);
        var initial=new Receipt();var late=new Receipt();var soon=new Receipt();
        net.issue(x,initial);assertTrue(net.learn(true,x,y,initial));
        net.issue(x,late);net.differentiate(true,x,y,late);
        double[] grad=net.grad.clone();
        net.issue(x,soon);assertTrue(net.learn(false,x,y,soon));
        net.issue(x,soon);net.differentiate(true,x,y,soon);
        assertFalse(Arrays.equals(grad,net.grad));
        assertTrue(net.learn(true,x,y,late));
        assertArrayEquals(grad,net.grad,0.);
        net.reset();double[] before=net.weights.clone();
        assertFalse(net.learn(true,x,y,late));assertArrayEquals(before,net.weights,0.);
        assertEquals(0,net.steps);net.issue(x,soon);
        int[] corrupted=y.clone();corrupted[0]=corrupted[3];
        assertThrows(IllegalArgumentException.class,()->net.learn(true,x,corrupted,soon));
        assertArrayEquals(before,net.weights,0.);
    }
}
