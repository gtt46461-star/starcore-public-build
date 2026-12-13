package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PermutationLearnerR24.*;

public final class PermutationLearnerR24Test {
    static final List<String> KINDS=Arrays.asList(ROUTE,RISK,SHARE,NET,TemporalMatrixR24.MATCH,TemporalMatrixR24.PATH);
    static double[] steady(){double[] p=new double[10];Arrays.fill(p,.1);return p;}
    static PolicySpecR27 spec(String kind,int target,int source){
        return new PolicySpecR27(PolicyAstR27.leaf(kind,source),target,PolicySpecR27.Rule.QUANTILE,0,.25,3,true,
                0,0,IdeaFamilyR27.meta("I05","TEST",0,4,"causal cross-check"));
    }
    static int[] order(int n){int[] row=new int[10];for(int j=0;j<10;j++)row[j]=(n+j)%10;return row;}
    @Test public void everyNeuralLayerMatchesCenteredFiniteDifferences(){
        Network net=new Network();net.clear();
        int[] last=order(4);
        double[] probability=new double[10],p0=steady();
        for(int j=0;j<64;j++){
            net.forward(j%10,(j+3)%10,4,p0,last,probability);
            net.learn((j+5)%10,probability,last);
        }
        net.forward(1,5,4,p0,last,probability);
        net.gradient(3,probability,last);
        double maximum=0;
        for(double[] w:new double[][]{net.input,net.hidden,net.output}){
            int tested=0;
            for(int i=0;i<w.length;i++){
                double exact;
                if(w==net.input){
                    int block=i/Network.H;
                    if(block!=1&&block!=15&&block!=24)continue;
                    exact=net.da[i%Network.H];
                }else if(w==net.hidden)exact=net.db[i/Network.H]*net.a[i%Network.H];
                else exact=net.error[i/Network.K]*net.b[i%Network.K];
                double x=w[i],eps=1e-6;
                w[i]=x+eps;net.forward(1,5,4,p0,last,probability);
                double up=-Math.log(probability[last[3]]);
                w[i]=x-eps;net.forward(1,5,4,p0,last,probability);
                double down=-Math.log(probability[last[3]]);
                w[i]=x;net.forward(1,5,4,p0,last,probability);
                double diff=Math.abs(exact-(up-down)/(2*eps));
                assertTrue(Double.toString(diff),diff<1e-7);
                maximum=Math.max(maximum,diff);tested++;
            }
            assertTrue(tested>=36);
        }
        for(double movement:net.change)assertTrue(movement>0);
        System.out.println("R24_PERMUTATION_GRADIENT coordinates=168 maximum="+maximum+
                " layerMovement="+Arrays.toString(net.change));
    }

    @Test public void freshAndRestoredPrefixAreIdenticalToActualReplayAndNextDecision(){
        ReplayDatasetR27 in=ReplayDatasetR27.synthetic(744,7935,new int[]{312});
        Set<String> hashes=new HashSet<>(),actions=new HashSet<>();
        try(FeatureCacheR27 cache=new FeatureCacheR27(in)){
            for(String kind:KINDS){
                long start=System.nanoTime();
                PolicySpecR27 p=spec(kind,6,3);
                PolicySpecR27 reopened=PolicySpecR27.parse(p.fullJson());
                assertEquals(p.policyHash(),reopened.policyHash());
                assertTrue(p.fullJson(),PolicyContractR30.violations(p).isEmpty());
                assertTrue(RepairCompatibilityR30R1.requiresNewParser(p));
                assertTrue(hashes.add(p.policyHash()));
                assertFalse(PolicyContractR30.violations(spec(kind,1,11)).isEmpty());
                double[] scores=ReplayEvaluatorR27.scores(p,cache);
                assertArrayEquals(scores,cache.leaf(kind,6,3,0),0);
                int last=in.size()-1;
                ReplayEvaluatorR27.Trace replay=ReplayEvaluatorR27.run(p,cache,in.draws,2,420,in.size());
                assertFalse(replay.skipped[last]);
                double[] next=ReplayEvaluatorR27.predictNext(reopened,cache,2);
                for(int i=0;i<10;i++)assertEquals(replay.lastProbs[i],next[i],0);
                for(int i=0;i<3;i++)assertEquals(replay.k3[last*3+i],next[10+i],0);
                assertEquals(replay.act[last]?1:0,next[13],0);
                PermutationLearnerR24 m=new PermutationLearnerR24(kind,6,3,Cut.FULL);
                double[] row=new double[10];int used=0;
                for(int i=0;i<in.size();i++){
                    if(in.causal.reset(i))m.clear();
                    m.copy(row,0);double sum=0;
                    for(int k=0;k<10;k++){
                        assertEquals(scores[10*i+k],row[k],0);
                        if(in.causal.depth(i)<WARM)assertTrue(Double.isNaN(row[k]));
                        else{assertTrue(row[k]>0&&row[k]<1);sum+=row[k];}
                    }
                    if(in.causal.depth(i)>=WARM){assertEquals(1,sum,1e-12);used++;}
                    m.reveal(in.draws[i]);
                }
                assertEquals(in.size()-2*WARM,used);
                assertEquals(in.causal.depth(last),m.adaptations());
                if(kind.equals(NET))for(int k=0;k<3;k++)assertTrue(m.layerChange(k)>0);
                if(kind.equals(SHARE))assertTrue(m.weightMotion()>0);
                assertTrue(actions.add(StatsR27.sha256(Arrays.toString(replay.k3))));
                System.out.println("R24_PERMUTATION_OWNER kind="+kind+" rows="+used+
                        " passes=5 groupNanos="+(System.nanoTime()-start)+" policy="+p.policyHash());
            }
            assertEquals(6,actions.size());
        }
    }
    @Test public void unknownEndLateGapAndNullLabelsAreNotMixed(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(768,1748,null);
        ReplayDatasetR27 late=CausalRowsR24Test.dataset(300,60,186,300);
        int[][] changed=d.draws.clone(),shuffled=d.draws.clone();
        for(int i=0;i<d.size();i++){
            if(i>=400)changed[i]=d.draws[(i+61)%d.size()];
            shuffled[i]=d.draws[(i+67)%d.size()];
        }
        try(FeatureCacheR27 c=new FeatureCacheR27(d)){
            for(String kind:KINDS){
                PolicySpecR27 p=spec(kind,4,3);
                double[] original=ReplayEvaluatorR27.scores(p,c);
                try(PolicyAstR27.ScopedScoresR31 swap=PolicyAstR27.evalLabeledR24(p.ast,c,4,changed,668);
                    PolicyAstR27.ScopedScoresR31 nullCase=PolicyAstR27.evalLabeledR24(p.ast,c,4,shuffled,668)){
                    int early=0,after=0;
                    for(int i=120;i<d.size()*10;i++){
                        if(i>=6680){assertTrue(Double.isNaN(swap.at(i)));assertTrue(Double.isNaN(nullCase.at(i)));continue;}
                        if(i<4010)assertEquals(original[i],swap.at(i),0);
                        else if(Math.abs(original[i]-swap.at(i))>1e-12)after++;
                        if(Math.abs(original[i]-nullCase.at(i))>1e-12)early++;
                    }
                    assertTrue(early>200);assertTrue(after>200);
                }
                double[] a=new double[late.size()*10];
                fill(late,kind,2,7,Cut.FULL,a);
                for(int from:new int[]{0,60,187}){
                    for(int i=from;i<from+WARM;i++)assertTrue(Double.isNaN(a[10*i]));
                    assertTrue(Double.isFinite(a[10*(from+WARM)]));
                }
                assertArrayEquals(original,ReplayEvaluatorR27.scores(p,c),0);
            }
        }
    }
    @Test public void componentSuppressionChangesPredictionsAndNoUpdateCannotClaimLearning(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(800,37529,null);
        for(String law:KINDS){
            double[] on=new double[8000],off=new double[8000],ablation=new double[8000];
            Cut cut=NET.equals(law)?Cut.NO_NEURAL:ROUTE.equals(law)?Cut.NO_ROUTE:
                    SHARE.equals(law)?Cut.NO_SHARE:RISK.equals(law)?Cut.NO_RISK:
                    TemporalMatrixR24.MATCH.equals(law)?Cut.NO_ASSIGNMENT:Cut.NO_CONTEXT;
            fill(d,law,3,8,Cut.FULL,on);fill(d,law,3,8,cut,ablation);fill(d,law,3,8,Cut.NO_UPDATE,off);
            int changed=0;double total=0;
            for(int i=320;i<800;i++){
                double delta=0;
                for(int k=i*10;k<i*10+10;k++){
                    assertEquals(.1,off[k],0);
                    delta+=Math.abs(ablation[k]-on[k]);
                }
                total+=delta;
                if(delta>1e-10)changed++;
            }
            assertTrue(law,changed>450);
            System.out.println("R24_PERMUTATION_CUT law="+law+" arm="+cut+" changed="+changed+
                    " l1="+total+" rows=480 purpose=ENGINEERING_SYNTHETIC");
        }
    }
}
