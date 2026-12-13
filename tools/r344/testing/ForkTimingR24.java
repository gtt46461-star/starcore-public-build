package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Controlled host cost comparison. Run the exact same probe against both builds. */
public final class ForkTimingR24 {
    public static void main(String[] args){
        EvolutionLoopR27.Config cfg=new EvolutionLoopR27.Config();
        cfg.nullControl=false;
        long[] times=new long[11];
        try(FeatureCacheR27 cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(3000,71,null));
            EvolutionLoopR27 source=new EvolutionLoopR27(cfg,cache,null,()->100L)){
            for(int i=0;i<128;i++){
                int position=i%10+1;
                Node scores=op("add",op("zscore",leaf("cross",position,1)),
                        op("zscore",leaf("slot_match",position)));
                source.addPendingForTest(new PolicySpecR27(scores,position,PolicySpecR27.Rule.QUANTILE,
                        0,.30,1.25,true,.07,.003,new PolicySpecR27.Meta("I02","GENERATE",List.of(),2,
                         Long.MAX_VALUE-i,"恢复测量 "+i+" 本记录为隔离实验")));
            }
            source.step=3;
            String wire=source.snapshot();
            for(int i=-5;i<times.length;i++){
                long start=System.nanoTime();
                try(EvolutionLoopR27 copy=source.preparedForkR30()){
                    long duration=System.nanoTime()-start;
                    if(i>=0)times[i]=duration;
                    if(!wire.equals(copy.snapshot())||!wire.equals(source.snapshot()))
                        throw new AssertionError("FORK_DIVERGED");
                }
            }
            Arrays.sort(times);
            System.out.println("FORK128 "+StatsR27.sha256(wire)+" "+wire.length()+" "+times[5]+" "+Arrays.toString(times));
        }
    }
}
