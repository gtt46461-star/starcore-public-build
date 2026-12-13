package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class AdmissionSlicesR24Test {
    @Test public void coldPolicyHashingAndPrivateCursorCodecSurviveRepeatedParking()throws Exception{
        Set<String> exact=new TreeSet<>();
        AtomicInteger stage=new AtomicInteger(),requested=new AtomicInteger();
        try(FeatureCacheR27 cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(800,9123L,null));
            EvolutionLoopR27 loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,()->0L)){
            for(int i=0;i<360;i++){
                int target=1+i%10,source=PermutationSearchR24.reference(target,i%90);
                PolicySpecR27 p=PermutationSearchR24.policy(i/90,target,source,i%6,i,0);
                exact.add(p.policyHash());
                loop.addPendingForTest(PolicySpecR27.parse(p.fullJson()));
            }
            String cursor=loop.snapshot();int[] pauses=new int[4];
            try(CooperativeContinuationR26<Set<String>> job=new CooperativeContinuationR26<>(
                    "cold-generation",()->{
                        stage.set(1);Set<String> found=loop.admissionInputsR24();
                        stage.set(2);String saved=loop.snapshot();
                        stage.set(3);Object decoded=JsonR27.parseCursorR24(saved);
                        stage.set(0);
                        assertEquals(cursor,JsonR27.write(decoded));return found;
                    },()->stage.get()>0&&requested.get()<stage.get()*4&&requested.incrementAndGet()>0,()->{},System::nanoTime)){
                Set<String> answer=null;
                for(int i=0;i<250;i++){
                    CooperativeContinuationR26.Slice<Set<String>> turn=job.slice(200);
                    if(turn.error!=null)throw new AssertionError(turn.error);
                    if(turn.done){answer=turn.result;break;}
                    pauses[stage.get()]++;
                }
                assertEquals(360,exact.size());assertEquals(exact,answer);
                for(int i=1;i<=3;i++)assertTrue(Arrays.toString(pauses),pauses[i]>=4);
            }
        }
    }
    static FormulaIdentityR341.Behavior legacy(ReplayEvaluatorR27.Trace probe, ReplayDatasetR27 input, int start, int end) {
        List<Object> probabilities = new ArrayList<>(), decisions = new ArrayList<>();
        probabilities.add(input.datasetHash); decisions.add(input.datasetHash);
        probabilities.add(probe.position); decisions.add(probe.position);
        int supported = 0;
        for (int row = start; row < end; row++) {
            if (probe.skipped[row]) {
                probabilities.add(Arrays.asList(input.ordinals[row], "MISSING"));
                decisions.add(Arrays.asList(input.ordinals[row], "MISSING"));
                continue;
            }
            supported++;
            double[] values = probe.probabilityRows[row];
            List<String> exact = new ArrayList<>(10);
            for (double probability : values) exact.add(Long.toHexString(Double.doubleToLongBits(probability)));
            probabilities.add(Arrays.asList(input.ordinals[row], exact));
            decisions.add(Arrays.asList(input.ordinals[row], probe.act[row], probe.k3[row * 3],
                    probe.k3[row * 3 + 1], probe.k3[row * 3 + 2]));
        }
        return new FormulaIdentityR341.Behavior(StatsR27.sha256(JsonR27.write(probabilities)),
                StatsR27.sha256(JsonR27.write(decisions)), supported);
    }

    @Test public void streamingMatchesOriginalDigestAcrossSkippedSubnormalAndFullProbes(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(2224,849L,null);
        StatsR27.SplitMix r=new StatsR27.SplitMix(811L);
        ReplayEvaluatorR27.Trace t=new ReplayEvaluatorR27.Trace(d.size(),0,d.size(),6,1,true);
        for(int i=0;i<d.size();i++){
            t.probabilityRows[i]=new double[10];
            if(i%7==0)continue;
            t.skipped[i]=false;t.act[i]=r.chance(.29);
            t.k3[3*i]=1;t.k3[3*i+1]=r.nextInt(4)+2;t.k3[3*i+2]=8;
            for(int j=0;j<10;j++)t.probabilityRows[i][j]=Double.longBitsToDouble(r.nextLong());
            t.probabilityRows[i][0]=0;t.probabilityRows[i][1]=-0.0;t.probabilityRows[i][2]=Double.MIN_VALUE;
        }
        for(int n:new int[]{0,1,15,16,17,499,500,2048,2223}){
            FormulaIdentityR341.Behavior a=legacy(t,d,1,n+1);
            FormulaIdentityR341.Behavior b=FormulaIdentityR341.fingerprint(t,d,1,n+1);
            assertEquals(a.supported,b.supported);
            assertEquals(a.probabilitySha256,b.probabilitySha256);
            assertEquals(a.decisionSha256,b.decisionSha256);
        }
    }
}
