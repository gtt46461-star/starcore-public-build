package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import org.junit.Test;

public final class FeatureBulkR24Test {
    @Test public void everyBitAcrossWrapPageAndCausalRestarts(){
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(5000,1777,2666,4033);
        MemoryBudgetR31 m=new MemoryBudgetR31(()->new MemoryBudgetR31.Measurement(7,"fixture",
                300000000,100000,-1,-1,-1,null,System.nanoTime(),0),new MemoryBudgetR31.Config());
        SharedFeatureStoreR31 store=new SharedFeatureStoreR31(m,8L<<20);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d,8,m,store)){
            for(int src:new int[]{1,10,6})for(int window:new int[]{32,256}){
                double[] left=cache.freq(src==1?10:src-1,window);
                double[] right=cache.freq(src==10?1:src+1,window);
                double[] freq=cache.freq(src,window);
                try(SharedFeatureStoreR31.Reader neighbors=cache.acquireLeafR31("freqnb",1,src,window);
                    SharedFeatureStoreR31.Reader gap=cache.acquireLeafR31("meangap",1,src,window)){
                    assertNotNull(neighbors);assertNotNull(gap);
                    double[] n=new double[50000],g=new double[50000];
                    neighbors.copyTo(n,0);gap.copyTo(g,0);
                    for(int i=0;i<n.length;i++){
                        double expected=.5*(left[i]+right[i]);
                        assertEquals(Double.doubleToLongBits(expected),Double.doubleToLongBits(n[i]));
                        int len=d.causal.available(i/10,window);
                        double x=freq[i],want=Double.isNaN(x)?Double.NaN:Math.min(1.0,len/(x*len+1.0)/30.0);
                        assertEquals(Double.doubleToLongBits(want),Double.doubleToLongBits(g[i]));
                    }
                    try{neighbors.meanIntoR24(g,0,257);fail("page overrun");}catch(IllegalArgumentException expected){}
                    try{neighbors.meanIntoR24(g,49999,2);fail("tail overrun");}catch(IllegalArgumentException expected){}
                }
            }
        }finally{store.close();}
    }
}
