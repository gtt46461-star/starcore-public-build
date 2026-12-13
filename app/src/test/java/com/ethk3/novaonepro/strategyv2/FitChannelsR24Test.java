package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class FitChannelsR24Test {
    @Test public void sparseFitIsBitIdenticalIncludingLagAcrossNonconsecutiveSamples(){
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(3000,17261,null);
        SplitR27 split=SplitR27.of(data,null);
        int[][] shuffled=data.draws.clone();Collections.shuffle(Arrays.asList(shuffled),new Random(3418));
        List<String> kinds=new ArrayList<>(Arrays.asList(PermutationSearchR24.LAWS));
        kinds.add(TemporalMatrixR24.PATH);kinds.add(TemporalMatrixR24.MATCH);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
            for(int[][] labels:new int[][][]{data.draws,shuffled})try(EvalContextR27 c=new EvalContextR27(cache,split,labels)){
                int[] rows={91,92,420,421,424,670,707};
                for(String name:kinds){
                    Node leaf=leaf(name,6);
                    double[][] channels=SymbolicInductionR24.fitChannels(c,leaf,3,rows,6,70);
                    for(int k=0;k<=1;k++){
                        Node op=op("zscore",k==0?leaf:op("lagdiff",leaf));
                        try(ScopedScoresR31 full=PolicyAstR27.evalLabeledR24(op,cache,3,labels,671)){
                            for(int t=0;t<6;t++)for(int j=0;j<10;j++)
                                assertEquals(name,Double.doubleToLongBits(full.at(rows[t]*10+j)),Double.doubleToLongBits(channels[k][10*t+j]));
                            for(int j=60;j<70;j++)assertEquals(0,channels[k][j],0);
                        }
                    }
                    assertThrows(IllegalArgumentException.class,()->SymbolicInductionR24.fitChannels(c,leaf,3,new int[]{split.trainTo},1,10));
                    assertThrows(IllegalArgumentException.class,()->SymbolicInductionR24.fitChannels(c,leaf,3,new int[]{125,91},2,20));
                }
            }
        }
    }
}
