package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class AtomSamplingR24Test {
    @Test public void instrumentationDoesNotPerturbSelectionOrTheNextMutation(){
        Map<Integer,String> raw=new TreeMap<>();raw.put(40,"HARMFUL");raw.put(60,"USEFUL");
        AtomSamplingR24.Source s=new AtomSamplingR24.Source("r","d","test",1,raw);
        IdeaFamilyR27.Context ctx=new IdeaFamilyR27.Context();ctx.leafWeight=s.weights;
        String[] pool={"trans1","gap","knn"};
        StatsR27.SplitMix recorded=new StatsR27.SplitMix(208),reference=new StatsR27.SplitMix(208);
        ctx.sampling=new AtomSamplingR24(s);ctx.sampling.begin("I09",0);
        int changed=0;
        for(int i=0;i<200;i++){
            String k=IdeaFamilyR27.Grow.pick(pool,ctx,recorded);
            double u=reference.nextDouble();
            assertEquals(recorded.state,reference.state);
            assertEquals(pool[AtomSamplingR24.select(pool,s.weights,u)],k);
            if(!pool[AtomSamplingR24.select(pool,Collections.emptyMap(),u)].equals(k))changed++;
        }
        assertEquals(changed,ctx.sampling.changed);assertTrue(changed>20);
        assertEquals(20,ctx.sampling.examples.size());assertEquals(200,ctx.sampling.sampled);
        assertEquals(reference.nextDouble(),recorded.nextDouble(),0);
    }
    @Test public void realGeneratorsWriteThePickRecordThroughTheEvolutionCursor(){
        EvolutionLoopR27.Config cfg=BranchScheduleR24Test.config();
        try(FeatureCacheR27 f=new FeatureCacheR27(BranchTrialR24Test.data(true));
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,f,new R27BirthGateTest.Recorder(),()->0L)){
            Map<Integer,String> raw=new TreeMap<>();raw.put(40,"HARMFUL");raw.put(60,"USEFUL");
            loop.atomSourceR24=new AtomSamplingR24.Source("r",loop.context().data.datasetHash,"operator",1,raw);
            loop.leafWeight=loop.atomSourceR24.weights;
            loop.step();loop.step();
            Map<?,?> saved=(Map<?,?>)JsonR27.parse(loop.snapshot());
            Map<?,?> picks=(Map<?,?>)((Map<?,?>)saved.get("genStats")).get(AtomSamplingR24.KEY);
            assertEquals("r",picks.get("run"));
            assertTrue(((Number)picks.get("sampled")).intValue()>0);
            assertEquals(loop.context().data.datasetHash,picks.get("dataset"));
        }
    }
}
