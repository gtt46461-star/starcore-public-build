package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;

public final class LagSetLossR24Test {
    static double[] probs(double[] z){
        double sum=0.;var p=new double[K];
        for(int i=0;i<K;i++)sum+=p[i]=Math.exp(z[i]);
        for(int i=0;i<K;i++)p[i]/=sum;
        return p;
    }
    static double brute(double[] p,int y,double[] x){
        Arrays.fill(x,0.);double sum=0.,loss=0.;int n=0;
        for(int i=0;i<K;i++)for(int j=0;j<i;j++)for(int k=0;k<j;k++){
            n++;
            double h=Math.exp(K*(p[i]+p[j]+p[k]));
            sum+=h;x[i]+=h;x[j]+=h;x[k]+=h;
        }
        assertEquals(120,n);
        for(int i=0;i<K;i++){x[i]/=sum;loss+=x[i]*(p[i]-(i==y?1.:0.));}
        return loss-Math.log(sum)/K;
    }
    @Test public void oneHundredAndTwentyTriplesWithTiesAndCoincidentVertices(){
        var model=new LagSetLossR24();var rng=new Random(23262);
        var expected=new double[K];var z=new double[K];
        for(int n=0;n<14;n++){
            if(n==1)z[6]=40.;
            if(n>1)for(int i=0;i<K;i++)z[i]=rng.nextGaussian();
            var p=probs(z);double[] note=new double[K+7];System.arraycopy(p,0,note,5,K);
            var zero=new double[K];
            for(int y=0;y<K;y++){
                double l=brute(p,y,expected);
                assertEquals(l,model.differentiate(note,5,y),3.e-14);
                assertArrayEquals(expected,model.inclusion,3.e-14);
                for(int i=0;i<K;i++){
                    double g=model.gradient[i],e=1.e-5,a=z[i];zero[i]+=p[y]*g;
                    z[i]=a+e;double plus=brute(probs(z),y,expected);
                    z[i]=a-e;double minus=brute(probs(z),y,expected);z[i]=a;
                    assertEquals((plus-minus)/(2.*e),g,2.e-9);
                }
            }
            assertArrayEquals(new double[K],zero,1.e-13);
        }
    }
    @Test public void delayedSetGradientReallyAffectsWeightsButKeepsOneObservation(){
        var a=new LagFactorsR24();var b=new LagFactorsR24();var x=new float[LagCalendarR24.FEATURES*K];
        var tape=new double[LagFactorsR24.SNAPSHOT];
        for(int k=0;k<K;k++)x[k]=(k-5)/5.f;
        a.w[0]=b.w[0]=.7;int mask=a.issue(x,0,tape,0,false);
        for(int y=0;y<5;y++){
            a.accept(x,0,tape,0,mask,3,false,true);
            b.accept(x,0,tape,0,mask,3,false,false);
        }
        assertEquals(5,a.updates);assertEquals(a.updates,b.updates);
        assertNotEquals(a.w[0],b.w[0],1.e-8);
        try{new LagSetLossR24().differentiate(new double[K],0,2);fail();}catch(IllegalArgumentException ok){}
    }
}
