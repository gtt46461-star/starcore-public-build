package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;

public final class HankelTraceR24Test {
    static double[] moments(double u,double v){
        return new double[]{u,v,u*v,(u*u-1.)/Math.sqrt(2.),(v*v-1.)/Math.sqrt(2.)};
    }
    @Test public void everyScaleMatchesVisibleLabelsAtTheirOriginalIndices(){
        int n=10000;var tape=new HankelTraceR24(n);
        var rng=new Random(5191);int[] release=new int[n];
        double[][] z=new double[n][];
        for(int i=0;i<n;i++){
            int lag=rng.nextInt(7)==0?2+rng.nextInt(12):1;
            release[i]=i%11==1?n+1:i+lag;
            z[i]=moments(rng.nextGaussian(),rng.nextGaussian());
        }
        int first=0,sizes=0;
        double[] actual=new double[TERMS];
        for(int t=0;t<n;t++){
            boolean gap=t==49||t==1499;
            tape.advance(t,gap);
            if(gap)first=t;
            for(int i=Math.max(first,t-14);i<t;i++)if(release[i]==t){
                tape.record(i,z[i][0],z[i][1],true,true);
                int at=i;
                assertThrows(IllegalArgumentException.class,()->tape.record(at,0.,0.,true,true));
            }
            if(t>121&&t<9999&&t%47!=0&&!gap)continue;
            double[] expected=new double[TERMS];
            int mask=0;
            for(int k=0;k<SCALES&&(1<<k)<=t-first;k++){
                int from=t-(1<<k),half=(t-from)/2;
                double[] a=new double[WIDTH],b=new double[WIDTH];
                int m=0,p=0;
                for(int i=from;i<t;i++)if(release[i]<=t){
                    boolean early=i<from+half;
                    if(early)m++;else p++;
                    for(int j=0;j<WIDTH;j++)(early?a:b)[j]+=z[i][j];
                }
                if(p==0||k>0&&m==0)continue;
                mask|=1<<k;
                for(int j=0;j<WIDTH;j++){
                    double v=k==0?b[j]:(b[j]/p-a[j]/m)*Math.sqrt((double)m*p/(m+p));
                    expected[k*WIDTH+j]=v/Math.sqrt(1.+v*v);
                }
            }
            assertEquals(mask,tape.read(actual));
            assertArrayEquals("tick "+t,expected,actual,1.e-10);sizes|=mask;
        }
        assertEquals((1<<SCALES)-1,sizes);
    }
    @Test public void absolutelyNothingCrossesAHardBreak(){
        var full=new HankelTraceR24(512);var suffix=new HankelTraceR24(413);
        for(int t=0;t<99;t++){
            full.advance(t,false);
            if(t>0)full.record(t-1,Math.sin(t),Math.cos(4.*t),true,true);
        }
        double[] a=new double[TERMS],b=a.clone();
        for(int t=0;t<413;t++){
            int s=t+99;full.advance(s,t==0);suffix.advance(t,false);
            assertThrows(IllegalArgumentException.class,()->full.record(98,0.,0.,false,false));
            assertThrows(IllegalArgumentException.class,()->full.record(s,1.,2.,true,true));
            if(t>0&&t%4!=0){
                double u=Math.cos(3.*t),v=Math.sin(7.*t);
                full.record(s-1,u,v,true,true);suffix.record(t-1,u,v,true,true);
            }
            assertEquals(suffix.read(a),full.read(b));assertArrayEquals(a,b,0.);
        }
        assertThrows(IllegalArgumentException.class,()->full.advance(512,false));
    }
}
