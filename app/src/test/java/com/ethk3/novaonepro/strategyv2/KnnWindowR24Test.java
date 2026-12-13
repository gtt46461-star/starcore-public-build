package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class KnnWindowR24Test {
    // Frozen pre-optimization oracle. Does the full W comparisons per pair.
    static double[] scalar(ReplayDatasetR27 data, int tp, int w, int k) {
        int n=data.size();double[] v=new double[n*10];Arrays.fill(v,Double.NaN); int col = tp - 1;
        for (int t = w; t < n; t++) {
            CooperativeContinuationR26.poll();
            if (!data.causal.consecutive(t, w)) continue;
            int from = Math.max(t-data.causal.depth(t)+w, t - 1000);
            int[] dist = new int[Math.max(0, t - from)]; int[] at = new int[dist.length]; int m = 0;
            for (int s = from; s < t; s++) {

                if (!data.causal.consecutive(s, w)) continue;
                int d = 0; for (int j = 1; j <= w; j++) if (data.draws[s - j][col] != data.draws[t - j][col]) d++;
                dist[m] = d; at[m] = s; m++;
            }
            if (m == 0) continue;
            double[] h = new double[10]; Arrays.fill(h, 0.5); double tot = 5;
            // partial selection by distance, then by recency (deterministic)
            for (int d = 0; d <= w && tot - 5 < k; d++)
                for (int i = m - 1; i >= 0 && tot - 5 < k; i--) if (dist[i] == d) { h[data.draws[at[i]][col] - 1]++; tot++; }
            for (int j = 0; j < 10; j++) v[t * 10 + j] = h[j] / tot;
        }
        return v;
    }


    static void check(ReplayDatasetR27 data,int position,int w,int k){
        try(FeatureCacheR27 c=new FeatureCacheR27(data)){
            double[] expected=scalar(data,position,w,k),got=c.knn(position,w,k);
            for(int i=0;i<got.length;i++)if(Double.doubleToLongBits(got[i])!=Double.doubleToLongBits(expected[i]))
                fail("Mismatch row="+i/10+" number="+i%10+" w="+w+" k="+k+" tp="+position+" expected="+expected[i]+" got="+got[i]);
        }
    }
    @Test public void everyCellMatchesTheFullHammingDefinitionIncludingGapsAndRecencyTies(){
        for(int[] gaps:new int[][]{null,{0,2,7,16,279,280,437,995,1145}}){
            ReplayDatasetR27 data=ReplayDatasetR27.synthetic(1210,1245,gaps);
            for(int w:new int[]{1,2,3,4,5,6,7,8,32,64})check(data,1+w%10,w,1+w%23);
            check(data,10,4,1050);
        }
        ReplayDatasetR27 wrap=ReplayDatasetR27.synthetic(6307,118,new int[]{1024,2046,5500});
        for(int w:new int[]{2,4,6})check(wrap,9,w,60);
        ReplayDatasetR27 tied=ReplayDatasetR27.synthetic(422,127,null);
        for(int t=0;t<tied.size();t++)Arrays.fill(tied.draws[t],1+(t%9));
        check(tied,10,6,7);check(tied,10,17,7);check(tied,1,21,3);
    }
    @Test public void targetAndFutureLabelsNeverEnterTheNearestWindows(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1270,331,null);
        double[] before;
        try(FeatureCacheR27 c=new FeatureCacheR27(d)){before=c.knn(4,53,21);}
        for(int i=1124;i<d.size();i++)Arrays.fill(d.draws[i],10);
        try(FeatureCacheR27 c=new FeatureCacheR27(d)){
            double[] after=c.knn(4,53,21);
            assertArrayEquals(Arrays.copyOf(before,11250),Arrays.copyOf(after,11250),0);
            assertFalse(Arrays.equals(before,after));
        }
    }
}
