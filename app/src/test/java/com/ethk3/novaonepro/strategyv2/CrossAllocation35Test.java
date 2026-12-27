package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

@SuppressWarnings("unchecked")
public final class CrossAllocation35Test {
    private static String birth(int support,boolean adverse,boolean restart){
        var d=ReplayDatasetR27.synthetic(1100,441,null).planted(.45,192);
        var cfg=new EvolutionLoopR27.Config();
        cfg.births=56;cfg.seed=879;cfg.minPerFamily=0;cfg.mutationShare=0;
        cfg.expertShare=0;cfg.crossoverShare=.67;cfg.fusionShare=.33;cfg.nullControl=false;
        cfg.i00PerGeneration=0;
        var sink=new R27BirthGateTest.Recorder();
        try(var cache=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            loop.generation=2;
            var gate=new BirthGateR27(cache,loop.context().split.trainTo);
            for(int p=1;p<=4;p++){
                var m=new EvolutionLoopR27.Member();
                m.spec=new PolicySpecR27(PolicyAstR27.op(p%2==1?"add":"sub",PolicyAstR27.op("zscore",PolicyAstR27.leaf("cross",p+1,1)),
                        PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",1,32))),1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                        IdeaFamilyR27.meta("I04","FIXED",1,p,"CROSS_35"));
                m.tau=1;m.island="I04";
                var v=gate.check(m.spec);
                assertTrue(v.code()+":"+v.detail,v.ok);
                m.boundProbe=new TrainingProbeR35(gate,m.spec,v);m.sig=m.boundProbe.copy();
                m.boundProbe.register(gate,m.spec);loop.gateRegister(m.hash(),m.sig);
                loop.refreshKept(m);loop.population.add(m);loop.archive.put(p,new EliteArchiveR27.Elite(m.spec,0,1));
            }
            loop.step();
            for(int j=0;j<support;j++){
                assertTrue(loop.creation.creditOperator("CROSS/X_SUBTREE","ab","p"+j,"select",adverse?.2:-.06,.001));
                assertTrue(loop.creation.creditOperator("CROSS/X_INPUT","ab","q"+j,"select",adverse?-.06:.2,.001));
                assertTrue(loop.creation.creditOperator("FUSION/F_STACK","ab","r"+j,"select",adverse?-.06:.2,.001));
            }
            if(restart){
                String snapshot=loop.snapshot();
                try(var resumed=EvolutionLoopR27.restore(snapshot,cfg,cache,sink,()->0L)){
                    assertEquals(4,resumed.population.size());
                    resumed.step();return resumed.snapshot();
                }
            }
            loop.step();return loop.snapshot();
        }
    }
    private static Map<String,Object> stats(String snap){return (Map<String,Object>)((Map<?,?>)JsonR27.parse(snap)).get("genStats");}
    private static List<String> picks(Map<?,?> stats){
        var rows=(List<List<?>>)((Map<?,?>)((List<?>)stats.get("generatorRoutesR35")).get(0)).get("calls");
        var out=new ArrayList<String>();
        for(var row:rows)if("CROSS".equals(row.get(0))&&row.get(1).toString().startsWith("X_"))out.add((String)row.get(1));
        return out;
    }
    private static int count(Map<?,?> stats,String key){return ((Number)stats.get(key+"Invocations")).intValue();}
    @Test public void inadmissibleInputsStayHeldOnRecovery(){
        var d=ReplayDatasetR27.synthetic(1100,441,null);
        var cfg=new EvolutionLoopR27.Config();var sink=new R27BirthGateTest.Recorder();
        try(var cache=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            var m=new EvolutionLoopR27.Member();
            m.spec=new PolicySpecR27(PolicyAstR27.op("add",PolicyAstR27.leaf("cross",2,1),
                    PolicyAstR27.leaf("freq",1,46)),1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                    IdeaFamilyR27.meta("I04","FIXED",1,1,"CROSS_35"));
            m.tau=1;m.island="I04";loop.population.add(m);
            try(var resumed=EvolutionLoopR27.restore(loop.snapshot(),cfg,cache,sink,()->0L)){
                assertTrue(resumed.population.isEmpty());
                var wait=(List<?>)((Map<?,?>)JsonR27.parse(resumed.snapshot())).get("probeWaitR35");
                assertEquals(1,wait.size());assertEquals(m.spec.fullJson(),((Map<?,?>)wait.get(0)).get("spec"));
                System.out.println("R35_CROSS_HELD "+((Map<?,?>)wait.get(0)).get("reason"));
            }
        }
    }
    @Test public void actualCallsChangeWithoutGivingUpBranchMinimum(){
        var prior=stats(birth(0,false,false));var update=stats(birth(3,false,false));
        var fixed=picks(prior);var applied=picks(update);
        int cx=count(prior,"crossover"),fu=count(prior,"fusion");
        int cxNew=count(update,"crossover"),fuNew=count(update,"fusion");
        System.out.println("R35_CROSS_ALLOCATION cx="+cx+"->"+cxNew+" fu="+fu+"->"+fuNew+" fixed="+fixed+" applied="+applied);
        assertTrue(cx>2&&fu>2);assertTrue(fixed.size()>1);assertEquals(cx+fu,cxNew+fuNew);
        assertTrue("supported fusion has no effect on actual slots",fuNew>fu&&cxNew>=1);
        assertTrue("cross distributions never consumed",Collections.frequency(applied,"X_SUBTREE")<Collections.frequency(fixed,"X_SUBTREE"));
        var reopened=stats(birth(3,false,true));
        assertEquals(JsonR27.write(update.get("generatorRoutesR35")),JsonR27.write(reopened.get("generatorRoutesR35")));
        assertEquals(JsonR27.write(update.get("branchBudgetR35")),JsonR27.write(reopened.get("branchBudgetR35")));
    }
}
