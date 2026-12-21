package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PositionFlowR24.*;

public final class PositionFlowR24Test {
    static int idx(int[] a,int digit){
        for(int j=0;j<K;j++)if(a[j]==digit)return j;
        throw new AssertionError();
    }
    static int agree(int[][] a,int i,int t,int lag){
        int hits=0;
        for(int j=0;j<K;j++){
            int s=idx(a[i-1],a[i-1-lag][j]);
            int z=idx(a[t-1],a[t-1-lag][j]);
            if(s==z)hits++;
        }
        return hits;
    }
    // Direct enumeration of all visible past triples, with no tensors.
    static double[] contrast(int[][] d,int t,int k,int lag){
        long sum=0;int n=0;
        long[] success=new long[K];int[] count=new int[K];
        for(int i=1+lag;i<t;i++){
            int hits=agree(d,i,t,lag);
            int source=idx(d[i-1],d[i][k]);
            sum+=hits;n++;count[source]++;success[source]+=hits;
        }
        double[] out=new double[K];
        for(int j=0;j<K;j++)out[d[t-1][j]-1]=success[j]*n-count[j]*sum;
        double lo=Arrays.stream(out).min().getAsDouble(),hi=Arrays.stream(out).max().getAsDouble();
        for(int i=0;i<K;i++)out[i]=hi==lo?0.:(2*out[i]-hi-lo)/(hi-lo);
        return out;
    }
    static int[] rename(int[] a,int[] order){
        int[] b=new int[K];for(int i=0;i<K;i++)b[i]=1+order[a[i]-1];return b;
    }
    @Test public void bothContractionsAgreeWithScalarHistoryAtEveryIssue(){
        int n=213;
        var d=ReplayDatasetR27.synthetic(n,169,null);
        var c=new OrbitSpectrumR24.Clock(d);
        var flow=new PositionFlowR24(3);var renamed=new PositionFlowR24(3);
        var f=new Frame();var u=new Frame();
        int[] map={3,5,1,6,4,2,0,9,7,8};
        double[] p={.01,.02,.03,.04,.01,.12,.13,.14,.26,.24},q=p.clone();
        for(int j=0;j<K;j++)q[map[j]]=p[j];
        double[] x=new double[K*W],y=x.clone();
        for(int t=0;t<n;t++){
            assertFalse(c.advance(t));
            assertEquals(t>0,f.freeze(c));
            u.depth=f.depth;
            if(u.depth>0){
                System.arraycopy(rename(f.source,map),0,u.source,0,K);
                System.arraycopy(f.p,0,u.p,0,K);System.arraycopy(f.q,0,u.q,0,K);
            }
            assertEquals(flow.design(f,p,x),renamed.design(u,q,y));
            for(int w=0;w<W;w++)for(int k=0;k<K;k++)assertEquals(x[w*K+k],y[w*K+map[k]],0.);
            if(t>=3)for(int lag=1;lag<=2;lag++)assertArrayEquals(contrast(d.draws,t,2,lag),
                    Arrays.copyOfRange(x,(9+lag)*K,(10+lag)*K),1.e-12);
            flow.learn(f,d.draws[t]);renamed.learn(u,rename(d.draws[t],map));
            assertEquals(t,flow.observations);
            for(int i=0;i<K;i++){
                int a=0,b=0;
                for(int j=0;j<K;j++){a+=flow.moves[K*i+j];b+=flow.moves[K*j+i];}
                assertEquals(t,a);assertEquals(t,b);
            }
        }
        assertEquals(n-2,flow.lag1);assertEquals(n-3,flow.lag2);
        flow.clear();assertEquals(0,flow.observations);assertArrayEquals(new int[K*K],flow.moves);
    }
    @Test public void lateMissingAndBrokenContextsAreDifferentFromZeros(){
        var d=RankSurfaceR24Test.data(211,110,79,18,-1,false);
        var c=new OrbitSpectrumR24.Clock(d);var f=new Frame();
        for(int i=0;i<=112;i++){
            c.advance(i);f.freeze(c);
            if(i==80||i==110)assertEquals(0,f.depth);
            if(i==81||i==111)assertEquals(1,f.depth);
            if(i==82||i==112)assertEquals(2,f.depth);
        }
        assertThrows(IllegalArgumentException.class,()->new PositionFlowR24(0));
        var flow=new PositionFlowR24(2);
        assertThrows(RuntimeException.class,()->flow.learn(f,new int[K]));
        var x=new double[W*K];var p=new double[K];Arrays.fill(p,.1);
        assertEquals(0,flow.design(new Frame(),p,x));assertArrayEquals(new double[K*W],x,0.);
    }
}
