package com.ethk3.novaonepro.strategyv2;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.HankelModeR24.*;

public final class HankelModeR24Test {
    @Test public void simultaneousCrossTermSurvivesZeroIndividualCorrelations(){
        int n=9;
        var fit=new HankelModeR24(false);fit.begin(n);
        var wrong=new HankelModeR24(true);wrong.begin(n);
        int[] linear=new int[n];
        for(int i=0;i<1<<n;i++){
            double[] x=new double[n];
            for(int k=0;k<n;k++)x[k]=(i&1<<k)==0?1.:-1.;
            int response=(int)(x[3]*x[8]);
            for(int j=0;j<n;j++)linear[j]+=response*x[j];
            fit.observe(x,x,.6*response,-.8*response);
            wrong.observe(x,x,.6*response,-.8*response);
        }
        assertArrayEquals(new int[n],linear);
        var m=fit.propose();assertNotNull(m);assertNull(wrong.propose());
        var rng=new Random(8031);
        for(int k=0;k<200;k++){
            double[] x=rng.doubles(n,-1.,1.).toArray();
            assertTrue(m.value(x,null)*x[3]*x[8]*(.6*m.first-.8*m.second)>0.);
        }
        assertEquals(0.,m.mean,1.e-12);
    }
    @Test public void pathReversalChangesTheResponseWhileTheSetOfPointsIsIdentical(){
        var dynamic=new HankelModeR24(true);dynamic.begin(7);
        var staticFit=new HankelModeR24(false);staticFit.begin(7);
        var x=new double[7];var y=x.clone();x[1]=1.;y[6]=1.;
        for(int t=0;t<100;t++){
            int i=(t&1)==0?1:-1;
            x[1]=(t&2)==0?1.:-1.;y[6]=i*x[1];
            for(int k=0;k<2;k++){
                var a=k==0?x:y;var b=k==0?y:x;
                int sign=k==0?i:-i;
                dynamic.observe(a,b,-sign,sign);
                staticFit.observe(a,b,-sign,sign);
            }
        }
        var m=dynamic.propose();assertNull(staticFit.propose());assertNotNull(m);
        assertEquals(0.,m.mean,1.e-12);
        assertEquals(0.,m.value(y,y),0.);
        assertEquals(m.value(x,y),-m.value(y,x),0.);
        assertTrue(x[1]*y[6]*m.value(x,y)*m.first<0.);
        assertEquals(1.,m.first*m.first+m.second*m.second,1.e-12);
        assertEquals(0.,m.first+m.second,1.e-12);
        double kept=m.value(x,y);
        dynamic.begin(5);assertNull(dynamic.propose());assertEquals(0,dynamic.observed());
        assertEquals(kept,m.value(x,y),0.);
    }
    @Test public void bothSidesUseTheFullMetricWithSingularChannelsAndUnequalScales(){
        int n=29,count=300;
        for(boolean oriented:new boolean[]{false,true}){
            var fit=new HankelModeR24(oriented);fit.begin(n);
            var rng=new Random(855);double[][] x=new double[count+1][];
            for(int i=0;i<x.length;i++){
                x[i]=rng.doubles(n,-.5,.5).toArray();
                x[i][7]=x[i][8]=x[i][6];
                x[i][3]=x[i][5]*.02;
                if(i>0)fit.observe(x[i],x[i-1],rng.nextGaussian(),rng.nextGaussian());
            }
            Mode m=fit.propose();assertNotNull(m);
            double lambda=1.,mean=0.;
            for(int i=1;i<x.length;i++){
                double fresh=dot(x[i],x[i],n);
                lambda+=(oriented?(fresh+dot(x[i-1],x[i-1],n))*.5:fresh)/count;
                mean+=m.raw(x[i],x[i-1])/count;
            }
            assertEquals(mean,m.mean,1.e-11);
            for(double[] v:new double[][]{m.a,m.b}){
                double norm=lambda*dot(v,v,n);
                for(int i=1;i<x.length;i++){
                    double y=dot(v,x[i],n),p=dot(v,x[i-1],n);
                    norm+=oriented?(y*y+p*p)*.5:y*y;
                }
                assertEquals(count,norm,1.e-8);
                assertEquals(v[6],v[7],1.e-11);
            }
            assertThrows(IllegalArgumentException.class,()->fit.observe(x[1],x[0],Double.NaN,1.));
            x[1][4]=2.;
            assertThrows(IllegalArgumentException.class,()->fit.observe(x[1],x[0],1.,1.));
            assertEquals(count,fit.observed());
        }
    }
}
