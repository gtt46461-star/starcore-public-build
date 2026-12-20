package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24.*;

/** The programmed correlations are isolated diagnostics, never a qualification sample. */
@SuppressWarnings("unchecked")
public class ResidualGrowthR24Test {
    static CreationBudgetR31 budget(){return new CreationBudgetR31(13,1L<<36,1L<<32);}
    static PolicySpecR27 source(){return PermutationSearchR24.policy(0,1,2,0,1,0);}
    static PolicySpecR27 fit(ReplayDatasetR27 data,Map<String,Object> evidence){
        try(FeatureCacheR27 f=new FeatureCacheR27(data);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            return propose(c,source(),0,6,budget(),evidence);
        }
    }
    static Map<String,Object> detail(Map<String,Object> outer){
        return (Map<String,Object>)outer.get(KEY);
    }
    static ReplayDatasetR27 shift(ReplayDatasetR27 data,int start,int lag,int src){
        int[][] values=new int[data.size()][];
        for(int t=0;t<values.length;t++){
            values[t]=data.draws[t].clone();
            if(t<Math.max(lag,start)||t%5==0)continue;
            int wanted=values[t-lag][src-1],k=0;
            while(values[t][k]!=wanted)k++;
            values[t][k]=values[t][0];values[t][0]=wanted;
        }
        return data.withDraws(values);
    }
    @Test public void chronologicalFitCannotSeeTailOrConfirmationAndUsesDifferentPrograms(){
        ReplayDatasetR27 d=BranchTrialR24Test.data(false);
        int end=SplitR27.of(d,null).trainTo;
        Set<String> policies=new HashSet<>();
        for(int src:new int[]{3,6,9}){
            ReplayDatasetR27 signal=shift(d,0,2,src);
            var evidence=new LinkedHashMap<String,Object>();
            var child=fit(signal,evidence);
            assertNotNull(child);
            assertEquals(Collections.singletonList(source().policyHash()),child.meta.parents);
            assertEquals(OP,child.meta.operator);
            assertTrue(child.ast.toString(),child.ast.toString().contains(PolicyAstR27.leaf("cross",src,2).toString()));
            assertEquals(Collections.emptyList(),PolicyContractR30.violations(child));
            var r=detail(evidence);
            assertEquals("EXPLORATORY_TRAIN_ONLY",r.get("scope"));
            assertEquals(Boolean.FALSE,r.get("formal"));
            assertEquals(1200,r.get("searched"));
            assertTrue(((Number)r.get("pairedRows")).intValue()>24);
            var changed=new LinkedHashMap<String,Object>();
            int cut=(int)r.get("cut");
            var other=fit(shift(signal,cut,3,7),changed);
            assertEquals(child.fullJson(),other.fullJson());
            assertEquals(r.get("score"),detail(changed).get("score"));
            assertNotEquals(r.get("unitTemperatureLogGain"),detail(changed).get("unitTemperatureLogGain"));
            changed.clear();
            assertEquals(child.fullJson(),fit(shift(signal,end,3,7),changed).fullJson());
            assertEquals(r.get("unitTemperatureLogGain"),detail(changed).get("unitTemperatureLogGain"));
            assertTrue(policies.add(child.policyHash()));
        }
    }

    @Test public void twoLagCollisionsUseOneMassAndContrastsCancel(){
        Statistic[] cells={new Statistic(),new Statistic(),new Statistic(),new Statistic()};
        double[] p={.1,.2,.3,.4};
        observe(cells,0,1,1,1,p);
        assertEquals(0,cells[0].active);assertEquals(0,cells[3].active);
        for(int i:new int[]{1,2}){
            assertEquals(.8,cells[i].gradient,1e-9);
            assertEquals(.16,cells[i].information,1e-9);
        }
        observe(cells,0,0,2,2,p);
        assertEquals(-.8,cells[0].gradient,1e-9);assertEquals(.36,cells[0].information,1e-9);
        assertEquals(.6,cells[3].gradient,1e-9);assertEquals(.24,cells[3].information,1e-9);
        assertEquals(1,cells[2].active);
        Set<String> unique=new HashSet<>();
        for(int k=0;k<1200;k++){
            var node=expression(k);
            assertNull(PolicyAstR27.rangeAndCausality(node));assertTrue(unique.add(node.toString()));
        }
    }

    @Test public void reopensFromRecordedParentAndFailsClosedOnSuppressedParentOrChangedMeasurement(){
        ReplayDatasetR27 d=BranchTrialR24Test.data(false);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var evidence=new LinkedHashMap<String,Object>();
            var paid=budget();
            var parent=source();var child=propose(c,parent,0,6,paid,evidence);
            assertNotNull(child);
            var receipt=(Map<String,Object>)JsonR27.parse(JsonR27.write(detail(evidence)));
            var p=new EvolutionLoopR27.Pending();
            p.spec=parent;p.state="BORN";
            List<EvolutionLoopR27.Pending> one=Collections.singletonList(p);
            assertNull(admitted(receipt,null,child,one,c,0,6,budget()));
            assertSame(parent,admitted(receipt,null,child,one,c,0,6,paid));
            assertEquals(cost(c),paid.spentThisGeneration());
            assertNull(admitted(receipt,null,child,one,c,1,6,paid));
            assertNull(admitted(receipt,null,child,Collections.emptyList(),c,0,6,paid));
            p.state="REJECTED";assertNull(admitted(receipt,null,child,one,c,0,6,paid));
            p.state="BORN";receipt.put("gradient",666);
            assertNull(admitted(receipt,null,child,one,c,0,6,paid));
            assertNull(propose(c,parent,0,3,budget(),evidence));
            CreationBudgetR31 tiny=new CreationBudgetR31(1,1000,1000);
            assertNull(propose(c,parent,0,6,tiny,evidence));
            assertEquals(1,tiny.deferredTotal());assertEquals(0,tiny.spentThisGeneration());
        }
    }

    @Test public void coldStartActuallyWritesAdmittedParentThenDistinctChildAfterRestart(){
        var cfg=new EvolutionLoopR27.Config();
        var sink=new R27BirthGateTest.Recorder();
        try(FeatureCacheR27 f=new FeatureCacheR27(BranchTrialR24Test.data(false))){
            String bytes;
            try(EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,f,sink,()->1L)){
                loop.step();loop.step();bytes=loop.snapshot();
            }
            try(EvolutionLoopR27 loop=EvolutionLoopR27.restore(bytes,cfg,f,sink,()->1L)){
                loop.step();
                var data=(Map<String,Object>)JsonR27.parse(loop.snapshot());
                var stats=(Map<String,Object>)data.get("genStats");
                var m=detail(stats);
                assertNotNull(m);String child=(String)m.get("child"),parent=(String)m.get("parent");
                assertNotEquals(child,parent);assertEquals("BORN",stats.get("residualGateR24"));
                assertEquals("BORN",loop.pendingState(parent));
                assertEquals("BORN",loop.pendingState(child));
                assertEquals(1,Collections.frequency(sink.events,"L|"+child+"|"+parent+"|PARENT"));
                assertTrue(sink.events.indexOf("P|"+parent+"|BORN")>=0);
                assertTrue(sink.events.indexOf("P|"+child+"|BORN")>sink.events.indexOf("P|"+parent+"|BORN"));
                assertEquals(cfg.births,((Number)stats.get("submittedProposals")).intValue());
            }
        }
    }
}
