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
    @Test public void onePublishedPriorCanChangeThePaidOperatorButCannotSpendAnExtraSeed(){
        var d=ReplayDatasetR27.synthetic(1024,337,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var source=new AtomSamplingR24.Source("run",d.datasetHash,"operator",7,
                    Map.of(20,"HARMFUL",60,"USEFUL"));
            var ic=new IdeaFamilyR27.Context();ic.evaluation=c;
            ic.board=new BoardGrowthR24(c,new CreationBudgetR31(6,1L<<40,1L<<32),0,new HashMap<>());
            ic.sampling=new AtomSamplingR24(source);ic.leafWeight=source.weights;
            // A fixed interval in the inverse CDF. Its equal-prior question
            // is a graph and its weighted question is path composition.
            int index=13;long original=0;
            while(original<128){
                double u=new StatsR27.SplitMix(BoardAtomPriorR24.seed(original,0,index)).nextDouble();
                if(u>.51&&u<.58)break;
                original++;
            }
            assertTrue(original<128);
            ic.sampling.begin("I09",index);
            var rng=new StatsR27.SplitMix(original);
            var p=new IdeaI09SymbolicFormulaR27().propose(rng,ic);
            ic.sampling.finish(p);
            assertNotNull(p);
            assertEquals(original,rng.state);
            assertEquals(BoardProcessR24.PRODUCT,BoardPreferenceR24.base(p.ast));
            assertEquals(0,p.position);assertTrue(BoardProgramR24.contract(p));
            assertEquals(1,ic.sampling.sampled);assertEquals(1,ic.sampling.changed);
            assertEquals(p.policyHash(),ic.sampling.examples.get(0).get("submitted"));
            var grant=ic.board.issued.get(p.ast);
            assertNotNull(grant);
            assertTrue(((Number)grant.get("units")).longValue()>0);
            var note=new LinkedHashMap<String,Object>();
            note.put("generation",0);note.put("dataset",d.datasetHash);
            BoardAtomPriorR24.publish(note,ic.board.trials);
            var payload=InductionReadbackR24.row(JsonR27.parse(JsonR27.write(note)));
            var text=new StringBuilder();
            BoardAtomPriorR24.append(text,payload,d.datasetHash,0);
            assertTrue(text.toString().contains("改变研究方向 1 次"));
            assertThrows(RuntimeException.class,()->BoardAtomPriorR24.append(text,payload,d.datasetHash,1));
            assertThrows(RuntimeException.class,()->BoardAtomPriorR24.append(text,payload,"other",0));
            var forged=new ArrayList<Object>((List<?>)grant.get(BoardAtomPriorR24.KEY));
            forged.set(11,BoardAdaptiveR24.GRAPH);
            grant.put(BoardAtomPriorR24.KEY,forged);
            assertThrows(RuntimeException.class,()->BoardAtomPriorR24.publish(note,ic.board.trials));
            ic.sampling.begin("I09",index);ic.leafWeight=Map.of();
            assertThrows(RuntimeException.class,()->new BoardAtomPriorR24(27,ic));
        }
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
