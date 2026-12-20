package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;

public class OrbitSpectrumR24Test {
    private long count,population;
    private final long[] avg=new long[CHANNELS];
    private final long[][] cross=new long[CHANNELS][CHANNELS];
    private void visit(int[] part,int left,int min){
        if(left!=0){
            for(int j=min;j<=left;j++){
                part[j]++;visit(part,left-j,j);part[j]--;
            }
            return;
        }
        int[] p=new int[K];
        int cursor=0;
        long degree=3628800;
        for(int i=1;i<=K;i++)for(int j=1;j<=part[i];j++){
            degree/=j*i;
            for(int t=0;t<i;t++)p[cursor+t]=cursor+(t+1)%i;
            cursor+=i;
        }
        assertEquals(K,cursor);
        var x=new OrbitSpectrumR24.Character();
        x.reference(DrawAlgebraR24.identity());
        int[] z=x.compare(p);
        count++;population+=degree;
        for(int a=0;a<CHANNELS;a++){
            avg[a]+=degree*z[a];
            for(int b=0;b<CHANNELS;b++)cross[a][b]+=degree*z[a]*z[b];
        }
        // Independent trace, actually enumerate all fixed unordered
        // subsets and orientations of their induced internal permutation.
        int[] even=new int[6],odd=new int[6];
        for(int s=0;s<1024;s++){
            int n=Integer.bitCount(s);
            if(n>5)continue;
            int acted=0,inversions=0;
            for(int i=0;i<K;i++)if((s&1<<i)!=0){
                acted|=1<<p[i];
                for(int j=i+1;j<K;j++)if((s&1<<j)!=0&&p[i]>p[j])inversions++;
            }
            if(s==acted){even[n]++;odd[n]+=(inversions&1)==0?1:-1;}
        }
        assertEquals(even[1]-1,z[0]);
        assertEquals(odd[1]-1,z[0]);
        for(int k=2;k<=5;k++){
            assertEquals(even[k]-even[k-1],z[2*k-3]);
            if(k<=4)assertEquals(odd[k],z[2*k-2]+z[2*k-4]);
        }
        if(part[1]==10)assertArrayEquals(RANK,z);
    }
    @Test public void entirePermutationSpaceHasOrthogonalPureInteractions(){
        visit(new int[11],K,1);
        assertEquals(42,count);assertEquals(3628800,population);
        for(int i=0;i<CHANNELS;i++){
            assertEquals(0,avg[i]);
            for(int j=0;j<CHANNELS;j++)assertEquals(i==j?population:0,cross[i][j]);
        }
    }
    @Test public void genuineIntervalsAndSignedActions(){
        int clocks=pair(2,17);
        assertTrue(valid(TRANSPORT,clocks,25));
        assertFalse(valid(TRANSPORT,clocks,9));
        assertFalse(valid(TRANSPORT,clocks,17));
        assertFalse(valid(TRANSPORT,65536+clocks,25));
        assertFalse(valid(KERNEL,clocks,33));
        assertEquals(1144,span(255));
        var d=ReplayDatasetR27.synthetic(100,39,null);
        var c=new Clock(d);var f=new Frame();
        for(int i=0;i<18;i++){
            c.advance(i);assertFalse(f.read(c,clocks,25));
        }
        c.advance(18);assertTrue(f.read(c,clocks,25));assertEquals(0,f.rows[1]);
        c.advance(19);
        assertTrue(f.read(c,clocks,25));
        int[] out=new int[K];
        f.apply(25,out);
        for(int j=0;j<K;j++){
            int u=f.moves[0][j];
            assertEquals(d.draws[18][j],d.draws[16][u]);
            assertEquals(d.draws[18][u],d.draws[1][out[j]]);
        }
        assertFalse(f.read(c,clocks,41));
        c.advance(20);assertTrue(f.read(c,clocks,41));
        assertThrows(IllegalArgumentException.class,()->c.advance(22));
    }
}
