package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public final class IntersectionSupportR24Test {
    @Test public void supportIsActualConditionalExecutionAcrossGapsAndPartialWindows() {
        int observed=0;
        for(int[] gaps:new int[][]{null,{19,586,733,1522}}){
            ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1800,9,gaps);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
                int[] w=StructureGeneratorRegistryR30.W;
                for(int a:w)for(int b:w)if(a<b){
                    int end=SplitR27.of(d,null).trainTo;
                    int[] support=IntersectionSupportR24.counts(d,end,a,b);
                    for(int p=1;p<=10;p++){
                        double[] values=cache.leaf("set_intersection_when_repeat",p,a,b);
                        int n=0;
                        for(int t=Math.max(0,end-BirthGateR27.PROBE);t<end;t++){
                            if(!Double.isFinite(values[t*10]))continue;
                            assertTrue(d.consecutive(t,b));
                            int k=0;
                            for(int j=0;j<10;j++)if(values[t*10+j]>0)k++;
                            assertEquals(3,k);
                            n++;
                        }
                        assertEquals(a+"/"+b+"@"+p,n,support[p-1]);observed+=n;
                    }
                }
            }
        }
        assertTrue(observed>0);
    }

    @Test public void suffixChangeCannotSteerSelectionAndNoSupportCannotCreateAnAction() {
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1800,9,null);
        int cut=SplitR27.of(d,null).trainTo;
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int t=0;t<d.size();t++){
            int[] numbers=d.draws[t].clone();
            if(t>=cut)for(int p=0;p<10;p++)numbers[p]=11-numbers[p];
            rows.add(new ReplayDatasetR27.Row(d.issues[t],d.ordinals[t],numbers));
        }
        ReplayDatasetR27 other=ReplayDatasetR27.of(rows);
        assertNotEquals(d.datasetHash,other.datasetHash);
        IdeaFamilyR27.Context ctx=new IdeaFamilyR27.Context();
        IdeaFamilyR27 family=new StructureGeneratorRegistryR30.ConditionalIntersection();
        try(FeatureCacheR27 first=new FeatureCacheR27(d);FeatureCacheR27 second=new FeatureCacheR27(other)){
            ctx.evaluation=new EvalContextR27(first,SplitR27.of(d,null),null);
            List<String> before=new ArrayList<>();
            for(int i=0;i<30;i++)before.add(family.propose(new StatsR27.SplitMix(i),ctx).canonical());
            ctx.evaluation=new EvalContextR27(second,SplitR27.of(other,null),null);
            for(int i=0;i<30;i++)assertEquals(before.get(i),family.propose(new StatsR27.SplitMix(i),ctx).canonical());
        }
        ReplayDatasetR27 shortData=ReplayDatasetR27.synthetic(28,11,null);
        assertArrayEquals(new int[10],IntersectionSupportR24.counts(shortData,28,8,32));
        try(FeatureCacheR27 shortCache=new FeatureCacheR27(shortData)){
            ctx.evaluation=new EvalContextR27(shortCache,SplitR27.of(shortData,null),null);
            assertArrayEquals(new int[]{8,128,512},IntersectionSupportR24.supported(ctx,8,2,3));
        }
        assertThrows(IllegalArgumentException.class,()->IntersectionSupportR24.counts(d,d.size()+1,8,32));
        assertThrows(IllegalArgumentException.class,()->IntersectionSupportR24.counts(d,cut,32,32));
    }
}
