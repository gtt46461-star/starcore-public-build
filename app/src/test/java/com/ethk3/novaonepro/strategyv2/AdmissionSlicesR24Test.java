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
}
