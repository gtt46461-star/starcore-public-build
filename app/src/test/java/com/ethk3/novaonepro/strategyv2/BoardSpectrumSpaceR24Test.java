package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardSpectrumSpaceR24.*;

public final class BoardSpectrumSpaceR24Test {
    // Independent lexicographic enumeration is a test oracle only.
    private static boolean next(int[] x){
        int u=K-2;
        while(u>=0&&x[u]>x[u+1])--u;
        if(u<0)return false;
        int v=K-1;
        while(x[v]<x[u])--v;
        int a=x[v];x[v]=x[u];x[u]=a;
        for(int i=u+1,j=K-1;i<j;i++,j--){a=x[i];x[i]=x[j];x[j]=a;}
        return true;
    }
    @Test public void eachEdgeCountsEveryLegalBoardExactlyOnce(){
        var cycles=space(false);var order=space(true);
        int[] x={0,1,2,3,4,5,6,7,8,9};
        int[][] byCycle=new int[BINS][K*K],byRank=new int[BINS][K*K];
        int seen=0;
        do{
            int rank=0,components=0,visited=0,length=0;
            for(int i=0;i<K;i++){
                for(int j=0;j<i;j++)if(x[j]>x[i])rank++;
                if((visited&(1<<i))!=0)continue;
                ++components;int k=i;
                while((visited&(1<<k))==0){
                    if(i==0)++length;
                    visited|=1<<k;k=x[k];
                }
            }
            int c=bin(length,components-1);
            if((seen&1023)==0){
                assertEquals(rank,order.classify(x,0));
                assertEquals(c,cycles.classify(x,0));
            }
            ++seen;
            for(int i=0;i<K;i++){
                ++byRank[rank][i*K+x[i]];
                ++byCycle[c][i*K+x[i]];
            }
        }while(next(x));
        assertEquals(TOTAL,seen);
        for(int i=0;i<BINS;i++){
            assertArrayEquals(byCycle[i],cycles.edges[i]);
            assertArrayEquals(byRank[i],order.edges[i]);
            assertEquals(order.size[i],order.size[BINS-i-1]);
        }
        for(var law:List.of(cycles,order))for(int k=0;k<K*K;k++){
            int all=0;for(int b=0;b<BINS;b++)all+=law.edges[b][k];
            assertEquals(TOTAL/K,all);
        }
        assertEquals(1,order.size[0]);
        assertEquals(1,cycles.size[bin(1,9)]);
        assertEquals(362880,cycles.size[bin(K,0)]);
        assertEquals(1,cycles.classify(new int[]{1,2,3,4,5,6,7,8,0,9},1));
    }
    @Test public void pivotIsFixedByPastRatherThanChosenFromResult(){
        int[] y={1,2,0,4,3,6,7,8,9,5};
        var law=space(false);
        assertEquals(bin(3,2),law.classify(y,0));
        assertEquals(bin(5,2),law.classify(y,9));
        assertEquals(bin(2,2),law.classify(y,4));
        for(int a=0;a<K;a++){
            int[] z=new int[K];
            for(int i=0;i<K;i++)z[reindex(i,a)]=reindex(y[i],a);
            assertEquals(law.classify(y,a),law.classify(z,0));
        }
        y[0]=2;
        for(var side:List.of(space(false),space(true))){
            try{side.classify(y,0);fail("duplicate");}catch(IllegalArgumentException expected){}
        }
    }
}
