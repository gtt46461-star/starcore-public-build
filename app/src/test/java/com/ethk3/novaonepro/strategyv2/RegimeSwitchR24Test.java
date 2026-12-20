package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RegimeSwitchR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Fixtures test detection, not independent accuracy. The model never sees the regime index. */
public final class RegimeSwitchR24Test {
    static ReplayDatasetR27 process(int type,int rows,int seed){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(rows,seed,null);
        int[][] data=new int[rows][];
        StatsR27.SplitMix gen=new StatsR27.SplitMix(seed+100);
        int stay=0,hot=0;
        for(int t=0;t<rows;t++){
            int[] r=data[t]=d.draws[t].clone();
            if(t<2||type==0)continue;
            int[] a=data[t-1],b=data[t-2];
            int j=0;
            switch(type){
                case 1:j=(t/32)%2==0?4:7;break;
                case 2:while(b[j]!=a[1])j++;j=(j+3)%10;break;
                case 4:
                    if(stay--<=0){stay=6+gen.nextInt(130);hot=(hot+1+gen.nextInt(9))%10;}
                    if(gen.nextInt(10)<4)continue;
                    j=hot;break;
                case 3:while(b[j]!=a[7])j++;break;
                default:throw new IllegalArgumentException();
            }
            int k=0;while(r[k]!=a[j])k++;
            r[k]=r[0];r[0]=a[j];
        }
        return d.withDraws(data);
    }
    static double[] series(ReplayDatasetR27 d,Cut cut,Audit audit){
        double[] values=new double[10*d.size()];
        RegimeSwitchR24.fill(d,1,2,cut,values,d.draws,d.size(),audit);
        return values;
    }
    private static double loss(ReplayDatasetR27 d,double[] p,int start){
        double nll=0;
        for(int i=start;i<d.size();i++){
            double sum=0;
            for(int k=0;k<10;k++)sum+=p[i*10+k];
            assertEquals(1.,sum,2e-12);
            nll-=StrictMath.log(p[i*10+d.draws[i][0]-1]);
        }
        return nll;
    }
    @Test public void switchingContextAndCompositionHaveIndependentEffects(){
        Cut[] drop={Cut.FROZEN,Cut.NO_DURATION,Cut.NO_CONTEXT,Cut.NO_COMPOSITION,Cut.LONG_ONLY};
        for(int t=1;t<=4;t++){
            ReplayDatasetR27 d=process(t,1440,8725);
            Audit stats=new Audit();
            double[] x=series(d,Cut.FULL,stats);
            double nll=loss(d,x,100);
            assertTrue("structural contrast "+t,nll+100<loss(d,series(d,drop[t],null),100));
            assertTrue("adaptive weights "+t,nll<loss(d,series(d,Cut.NO_SWITCH,null),100));
            assertEquals(1437,stats.settled);
            assertEquals(1,stats.pending);
            assertTrue(stats.motion>0);
            if(t==2||t==3)assertEquals(t-1,stats.method);
            if(t==1)assertEquals(3,stats.method);
        }
    }
    @Test public void labelReachesOnlyFollowingVisibleDecisionsIncludingLateArrivals(){
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(300,-1,85,300);
        Audit a=new Audit();
        double[] x=series(d,Cut.FULL,a);
        int[][] y=d.draws.clone();
        y[85]=y[85].clone();int tmp=y[85][0];y[85][0]=y[85][5];y[85][5]=tmp;
        double[] z=new double[x.length];
        RegimeSwitchR24.fill(d,1,2,Cut.FULL,z,y,d.size(),null);
        assertArrayEquals(Arrays.copyOf(x,870),Arrays.copyOf(z,870),0);
        assertTrue(Double.isNaN(x[860]));
        assertTrue(Double.isFinite(x[870]));
        assertFalse(Arrays.equals(Arrays.copyOfRange(x,870,880),Arrays.copyOfRange(z,870,880)));
        assertEquals(1,a.delayed);assertEquals(0,a.resets);
        assertEquals(a.frozen,a.settled+a.expired+a.pending);
        assertEquals(1,a.pending);
        assertEquals(296,a.settled);
        assertEquals(0,a.expired);
    }
    @Test public void boundedPendingQueueDropsOldLabelsAndClearsAtRealGaps(){
        ReplayDatasetR27 raw=CausalRowsR24Test.dataset(300,203,-1,300);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int t=0;t<raw.size();t++){
            if(t!=70){rows.add(raw.rowR31(t));continue;}
            rows.add(new ReplayDatasetR27.Row(raw.issues[t],raw.ordinals[t],raw.draws[t],
                    raw.openTimeR31[t],raw.openTimeR31[170],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        ReplayDatasetR27 d=ReplayDatasetR27.of(rows);
        Audit audit=new Audit();
        double[] x=series(d,Cut.FULL,audit);
        assertEquals(1,audit.resets);
        assertEquals(2,audit.expired); // the missing issue and the pending issue at the break
        assertEquals(0,audit.delayed);
        assertEquals(audit.frozen,audit.pending+audit.expired+audit.settled);
        assertTrue(Double.isNaN(x[710])&&Double.isNaN(x[720])&&Double.isFinite(x[730]));
        assertArrayEquals(Arrays.copyOfRange(x,2030,3000),series(d.tail(97),Cut.FULL,null),0);
        int[][] shuffled=d.draws.clone();shuffled[70]=d.draws[71];
        double[] z=new double[x.length];
        RegimeSwitchR24.fill(d,1,2,Cut.FULL,z,shuffled,d.size(),null);
        assertArrayEquals(x,z,0);
    }
    @Test public void chronologyFreshScopesNullLabelsAndGoldenIdentity(){
        ReplayDatasetR27 d=process(2,530,885);
        double[] base=series(d,Cut.FULL,null);
        Node n=parse("("+OP+" 2)");
        assertNull(rangeAndCausality(n));
        assertEquals("RANGE:"+OP,rangeAndCausality(leaf(OP,11)));
        assertTrue(PermutationLearnerR24.present(n));
        assertTrue(FormulaMechanismR24.hasRelation(n));
        assertTrue(RepairCompatibilityR30R1.requiresNewParser(PermutationLearnerR24Test.spec(OP,1,2)));
        assertTrue(FeatureCacheR27.targetDependent(OP));
        int[][] labels=process(0,d.size(),77).draws;
        double[] check=new double[base.length];
        RegimeSwitchR24.fill(d,1,2,Cut.FULL,check,labels,210,null);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            ScopedScoresR31 live=evalRealtimeScopedR31(n,f,1);
            ScopedScoresR31 shuffled=evalLabeledR24(n,f,1,labels,210)){
            assertArrayEquals(base,live.copyForPublicCaller(),0);
            assertArrayEquals(check,shuffled.copyForPublicCaller(),0);
            assertTrue(Double.isNaN(check[2100]));
            assertFalse(Arrays.equals(Arrays.copyOf(base,2100),Arrays.copyOf(check,2100)));
            assertArrayEquals(base,eval(n,f,1),0);
            assertArrayEquals(base,f.leaf(OP,1,2,0),0);
        }
        ReplayDatasetR27 perturbed=R27LeakageTest.perturbFrom(d,188,9196L);
        assertArrayEquals(Arrays.copyOf(base,1890),Arrays.copyOf(series(perturbed,Cut.FULL,null),1890),0);
        assertEquals((d.size()-100)*StrictMath.log(10),loss(d,series(d,Cut.FROZEN,null),100),1e-8);
        for(String law:PermutationLearnerR24Test.KINDS){
            double[] old=new double[base.length];
            PermutationLearnerR24.fill(d,law,1,2,PermutationLearnerR24.Cut.FULL,old);
            assertFalse(law,Arrays.equals(base,old));
        }
    }
    @Test public void livePlaceholderAndReplayAgreeWithMissedDeadlinesAndReopen(){
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(360,278,245,360);
        PolicySpecR27 p=PermutationLearnerR24Test.spec(OP,1,2);
        var restored=PolicySpecR27.parse(p.fullJson());
        assertEquals(p.policyHash(),restored.policyHash());
        assertTrue(PolicyContractR30.violations(restored).isEmpty());
        int compared=0,unavailable=0;
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        try(FeatureCacheR27 full=new FeatureCacheR27(d)){
            for(int i=0;i<d.size();i++){
                if(i>=204){
                    var expected=ReplayEvaluatorR27.run(p,full,d.draws,2,i,i+1);
                    int[] hidden=PermutationLearnerR24Test.order((i*7)%10);
                    for(int j=0;j<10;j++)hidden[j]++;
                    var live=ReplayDatasetR27.of(rows).append(new ReplayDatasetR27.Row(
                            "PLACEHOLDER",d.ordinals[i],hidden));
                    try(var current=new FeatureCacheR27(live)){
                        double[] out=ReplayEvaluatorR27.predictNext(restored,current,2);
                        if(expected.skipped[i]){
                            for(double value:out)assertTrue(Double.isNaN(value));
                            unavailable++;
                        }else{
                            assertArrayEquals(expected.lastProbs,Arrays.copyOf(out,10),0);
                            for(int j=0;j<3;j++)assertEquals(expected.k3[3*i+j],out[10+j],0);
                            assertEquals(expected.act[i]?1:0,out[13],0);
                            compared++;
                        }
                    }
                }
                rows.add(d.rowR31(i));
            }
        }
        assertEquals(141,compared);
        assertEquals(15,unavailable); // one late predecessor, 2 missing edges + 12 warm-up rows
    }
    @Test public void relabelingAllSymbolsPreservesTheEntireProbabilityTensor(){
        ReplayDatasetR27 data=process(4,960,777);
        int[][] permuted=new int[data.size()][10];
        for(int i=0;i<data.size();i++)for(int j=0;j<10;j++)
            permuted[i][j]=(3*(data.draws[i][j]-1)+7)%10+1;
        double[] a=series(data,Cut.FULL,null),b=series(data.withDraws(permuted),Cut.FULL,null);
        for(int i=0;i<data.size();i++)for(int y=0;y<10;y++)assertEquals(a[i*10+y],b[i*10+(3*y+7)%10],0);
    }
}
