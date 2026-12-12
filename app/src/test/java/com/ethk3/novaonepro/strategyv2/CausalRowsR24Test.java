package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class CausalRowsR24Test {
    static final long BASE=1700000000000L;
    static ReplayDatasetR27 dataset(int n,int gapAt,int lateAt,int changeAt){
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<n;i++){
            int ordinal=i+1430+(gapAt>=0&&i>=gapAt?1:0);
            int seq=(ordinal-1)%1440+1;
            String issue=java.time.LocalDate.of(2020,1,1).plusDays((ordinal-1)/1440)
                    .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)+String.format(Locale.ROOT,"%04d",seq);
            int[] draw=new int[10];
            for(int k=0;k<10;k++)draw[k]=(k+i*i+(i>=changeAt?1:0))%10+1;
            long open=BASE+ordinal*60000L;
            rows.add(new ReplayDatasetR27.Row(issue,ordinal,draw,open,open+(i==lateAt?60001:500),
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void twoClocksAndThreeIndependentExclusions(){
        ReplayDatasetR27 d=dataset(180,80,115,180);
        assertEquals("202001011440",d.issues[10]);assertEquals("202001020001",d.issues[11]);
        assertEquals(11,d.causal.depth(11));assertEquals(0,d.causal.depth(80));
        assertEquals(1,d.causal.delayed);assertEquals(1,d.causal.gaps);assertTrue(d.causal.reset(116));
        CausalRowsR24.Window late=d.causal.window(116,24,d.openTimeR31[116]-5000,"P1");
        assertEquals(23,late.visible);assertEquals(0,late.contiguous);assertNull(late.lastIssue);
        assertEquals(24,d.causal.window(117,24,d.openTimeR31[117]-5000,"P1").contiguous);
        CausalRowsR24.Window gap=d.causal.window(90,24,d.openTimeR31[90]-5000,"P1");
        assertEquals("GAP",gap.stop);assertEquals(10,gap.contiguous);
        assertThrows(IllegalArgumentException.class,()->d.causal.window(90,24,d.openTimeR31[90]-4999,"P1"));
        assertFalse(dataset(100,-1,69,100).causal.label(69));
    }
    @Test public void parameterClockWindowScopeAndTargetDoNotCollide(){
        ReplayDatasetR27 a=dataset(240,-1,-1,240);
        long at=a.openTimeR31[140]-5000;
        String key=a.causal.window(140,128,at,"F1/P3").identity;
        assertEquals(key,dataset(260,-1,-1,140).causal.window(140,128,at,"F1/P3").identity);
        assertNotEquals(key,dataset(240,-1,-1,139).causal.window(140,128,at,"F1/P3").identity);
        assertNotEquals(key,a.causal.window(140,128,at-1,"F1/P3").identity);
        assertNotEquals(key,a.causal.window(140,128,at,"F1/P4").identity);
        assertNotEquals(key,a.causal.window(140,127,at,"F1/P3").identity);
        ReplayDatasetR27 dup=ReplayDatasetR27.of(Arrays.asList(a.rowR31(0),a.rowR31(0),a.rowR31(1)));
        assertThrows(IllegalArgumentException.class,()->dup.causal.window(1,1,a.openTimeR31[1]-5000,"F1"));
    }
    @Test public void allRollingLeavesRestartExactlyLikeFreshHistory(){
        ReplayDatasetR27 d=dataset(110,37,70,110);
        for(int start:new int[]{37,71})try(FeatureCacheR27 full=new FeatureCacheR27(d);
            FeatureCacheR27 tail=new FeatureCacheR27(d.tail(d.size()-start))){
            for(String leaf:new String[]{"freq","freqnb","fdecay","gap","gaprank","meangap","trans1","trans2",
                    "cross","crosscond","repeat","neighbor","bigsmall","oddeven","sumbucket","regime","knn"}) {
                double[] x=full.leaf(leaf,4,3,8),y=tail.leaf(leaf,4,3,8);
                assertArrayEquals(leaf+" at "+start,y,Arrays.copyOfRange(x,start*10,x.length),0);
            }
        }
    }
    @Test public void futurePermutationsDoNotChangeTrainingSelectionOrProbe(){
        ReplayDatasetR27 a=dataset(5000,643,3000,5000);
        SplitR27 s=SplitR27.of(a,null);
        PolicySpecR27 p=new PolicySpecR27(PolicyAstR27.leaf("freq",3,128),3,PolicySpecR27.Rule.QUANTILE,
                0,.2,1.0,true,.02,.01,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(a);EvalContextR27 ctx=new EvalContextR27(cache,s,null)){
            double tau=ctx.temperature(p);
            ReplayEvaluatorR27.Trace trace=ctx.selectTrace(p,tau);
            for(int point:new int[]{s.trainTo,s.selectTo,s.holdoutTo,4999,2500}){
                ReplayDatasetR27 b=dataset(5000,643,3000,point);
                assertNotEquals(a.datasetHash,b.datasetHash);
                try(FeatureCacheR27 other=new FeatureCacheR27(b);EvalContextR27 compare=new EvalContextR27(other,s,null)){
                    if(point>=s.trainTo){
                        assertEquals(BehaviorSignatureR30.probes(a,s).hash,BehaviorSignatureR30.probes(b,s).hash);
                        assertEquals(tau,compare.temperature(p),0);
                    }
                    int end=Math.min(s.selectTo,point+1);
                    assertArrayEquals(Arrays.copyOf(ctx.scores(p),end*10),Arrays.copyOf(compare.scores(p),end*10),0);
                    ReplayEvaluatorR27.Trace perturbed=compare.selectTrace(p,tau);
                    assertArrayEquals(Arrays.copyOf(trace.k3,3*end),Arrays.copyOf(perturbed.k3,3*end));
                    assertArrayEquals(Arrays.copyOf(trace.act,end),Arrays.copyOf(perturbed.act,end));
                }
            }
        }
    }

    @Test public void realRollingLeafCopiesEqualFullRebuildAtFiveThousand(){
        ReplayDatasetR27 both=dataset(5001,3450,4166,5001);
        List<ReplayDatasetR27.Row> first=new ArrayList<>();
        for(int i=0;i<5000;i++)first.add(both.rowR31(i));
        ReplayDatasetR27 prev=ReplayDatasetR27.of(first),next=both.tail(5000);
        ReplayDatasetR27.Row slot=new ReplayDatasetR27.Row("PLACEHOLDER",both.ordinals[5000]+1,new int[]{1,2,3,4,5,6,7,8,9,10});
        ReplayDatasetR27 extended=next.append(slot);
        assertTrue(extended.causal.label(4999));
        MemoryBudgetR31 memory=MemoryBudgetR31.processBudget();
        SharedFeatureStoreR31 store=new SharedFeatureStoreR31(memory,8L<<20);
        try(FeatureCacheR27 a=new FeatureCacheR27(prev,6,memory,store);
            FeatureCacheR27 b=new FeatureCacheR27(extended,6,memory,store);
            FeatureCacheR27 full=new FeatureCacheR27(extended)){
            a.bindSharedFeaturesR31("same");b.bindSharedFeaturesR31("same");
            b.bindRollingLeavesR344(a,1,4999);
            for(String name:new String[]{"repeat","cross"}){
                try(SharedFeatureStoreR31.Reader old=a.acquireLeafR31(name,1,3,2);
                    SharedFeatureStoreR31.Reader found=b.acquireLeafR31(name,1,3,2)){
                    double[] expected=full.leaf(name,1,3,2);
                    assertEquals(expected.length,found.length());
                    for(int i=0;i<expected.length;i++)assertEquals(expected[i],found.doubleAt(i),0);
                }
            }
            assertEquals(9995L,b.memorySnapshotR31().get("rollingCopiedLeafRowsR344"));
        }finally{store.recycleUnpinnedR31();}
    }
}
