package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.LagProjectionR24.*;

public final class LagProjectionR24Test {
    @Test public void actualProductsUseBothObservedDatesAndNoAdjacentCancellations(){
        long code=compose(edge(0,2),edge(3,1),edge(2,4));
        var w=new LagWordR24(code);
        var d=CircuitPolicyR24Test.planted(80,80,216,80,-1,0,0);
        var cache=w.new Coordinates(d,80);
        for(int k:new int[]{37,36,35,34})cache.release(k);
        assertFalse(cache.prepare(37));assertFalse(cache.prepare(31));
        cache.release(33);assertTrue(cache.prepare(37));
        for(int i=0;i<K;i++){
            int s=i;
            for(int[] l:new int[][]{{37,35},{34,36},{35,33}}){
                int y=d.draws[l[0]][s];s=0;
                while(d.draws[l[1]][s]!=y)s++;
            }
            assertEquals(s,cache.permutation[370+i]);assertEquals(i,cache.back[370+s]);
        }
        cache.clear(38);assertFalse(cache.prepare(37));
        assertThrows(IllegalArgumentException.class,()->compose(edge(0,1),edge(1,0)));
        assertThrows(IllegalArgumentException.class,()->compose(edge(2,1),edge(3,2)));
        assertThrows(IllegalArgumentException.class,()->compose(edge(0,0)));
        assertEquals(topology(code),topology(compose(edge(0,4),edge(6,3),edge(4,7))));
        assertNotEquals(topology(code),topology(compose(edge(2,0),edge(3,1),edge(2,4))));
    }
    static void accumulate(int j,int used,int[] perm,long[] sums){
        if(j<K){
            for(int i=0;i<K;i++)if((used&(1<<i))==0){perm[j]=i;accumulate(j+1,used|(1<<i),perm,sums);}
            return;
        }
        int f=0,c=0;
        for(int i=0;i<K;i++){
            if(i==perm[i])f++;
            else if(perm[i]<i&&perm[perm[i]]==i)c++;
        }
        int x=pair(f,c,false),y=pair(f,c,true);
        sums[0]++;sums[1]+=x;sums[2]+=y;sums[3]+=(f-1)*x;sums[4]+=(f-1)*y;
        sums[5]+=x*y;sums[6]+=x*x;sums[7]+=y*y;
    }
    @Test public void tracesHaveUnitNormAndAreMutuallyOrthogonalOnAllTenSlotPermutations(){
        assertEquals(35,pair(10,0,false));assertEquals(36,pair(10,0,true));
        long[] sums=new long[8];accumulate(0,0,new int[K],sums);
        assertArrayEquals(new long[]{3628800,0,0,0,0,0,3628800,3628800},sums);
    }
    // Explicit 45-pair traces and Gram-Schmidt on the observed sample
    // matrix. No production character formulas or normal equations here.
    static void verify(int seed,boolean signed,boolean singular){
        var rnd=new Random(seed);var fit=new LagProjectionR24();
        int n=179;double[][] columns=new double[5][n];int[] truth=new int[n];
        for(int i=0;i<n;i++){
            var p=CircuitPolicyR24Test.shuffle(rnd);
            if(i<52||singular)for(int k=0;k<K;k++)p[k]=k;
            int f=0,r=0,pairs=0;
            for(int a=0;a<K;a++){
                if(p[a]==a)f++;
                for(int b=a+1;b<K;b++){
                    int trace=p[a]==a&&p[b]==b?1:p[a]==b&&p[b]==a?(signed?-1:1):0;
                    pairs+=trace;if(a==3||b==3)r+=trace;
                }
            }
            columns[0][i]=1.;columns[1][i]=f-1;columns[2][i]=p[3]==3?9:-1;
            columns[3][i]=pairs-f+(signed?1:0);columns[4][i]=r;
            truth[i]=rnd.nextInt(K);
            System.arraycopy(p,0,fit.q,0,K);fit.add(3,truth[i],signed);
            for(int j=0;j<5;j++)assertEquals(columns[j][i],fit.list[j],0.);
        }
        double[] out=new double[50];int rank=fit.project(out,0);
        assertEquals(singular?1:31,rank);assertEquals(n,fit.samples);
        for(int j=0;j<5;j++){
            double[] v=columns[j];
            for(int k=0;k<j;k++){
                double product=0.;for(int i=0;i<n;i++)product+=columns[k][i]*v[i];
                for(int i=0;i<n;i++)v[i]-=product*columns[k][i];
            }
            double norm=0.;for(double z:v)norm+=z*z;
            if(norm<1e-9)Arrays.fill(v,0.);
            else for(int i=0;i<n;i++)v[i]/=Math.sqrt(norm);
            for(int k=0;k<K;k++){
                double expected=0.;
                for(int i=0;i<n;i++)expected+=v[i]*((truth[i]==k?1.:0.)-.1);
                assertEquals(expected*Math.sqrt(K),out[j*K+k],1e-10);
            }
        }
    }
    @Test public void populationOrthogonalityDoesNotSubstituteForEmpiricalResidualization(){
        for(boolean signed:new boolean[]{true,false})for(boolean constant:new boolean[]{false,true})
            verify(48489,signed,constant);
    }
}
