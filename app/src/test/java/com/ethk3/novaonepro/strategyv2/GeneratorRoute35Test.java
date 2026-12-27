package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

@SuppressWarnings("unchecked")
public final class GeneratorRoute35Test {
    @Test public void sameSlotsFromProposalToColdSelection()throws Exception{
        var d=ReplayDatasetR27.synthetic(1100,441,null).planted(.45,192);
        var cfg=new EvolutionLoopR27.Config();
        cfg.births=47;cfg.minPerFamily=1;cfg.mutationShare=.46;
        cfg.expertShare=.12;cfg.crossoverShare=.17;cfg.fusionShare=.25;cfg.nullControl=false;
        cfg.i00PerGeneration=0;
        var sink=new R27BirthGateTest.Recorder();
        String wire;
        try(var cache=new FeatureCacheR27(d)){
            try(var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
                loop.generation=2;
                for(int p=1;p<=2;p++){
                    var parent=new EvolutionLoopR27.Member();
                    parent.spec=new PolicySpecR27(PolicyAstR27.op("add",PolicyAstR27.leaf("cross",2,p),PolicyAstR27.leaf("repeat")),
                            p,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,IdeaFamilyR27.meta("I04","FIXED",1,1,"G05"));
                    parent.tau=1;parent.island="I04";loop.population.add(parent);
                    loop.archive.put(p,new EliteArchiveR27.Elite(parent.spec,0,1));
                }
                loop.step();loop.step();wire=loop.snapshot();
            }
            var state=(Map<?,?>)JsonR27.parse(wire);
            var initial=(Map<?,?>)state.get("genStats");
            var tape=(List<?>)initial.get("generatorRoutesR35");
            assertNotNull("missing generator calls, empty attempts and producer identities",tape);
            var calls=(List<List<?>>)((Map<?,?>)tape.get(0)).get("calls");
            var slots=new TreeMap<Integer,Integer>();var routes=new TreeSet<String>();int vacant=0;
            for(int attempt=0;attempt<calls.size();attempt++){
                var row=calls.get(attempt);
                routes.add((String)row.get(0));
                int slot=((Number)row.get(2)).intValue();
                if(slot<0){vacant++;assertNull(row.get(4));}
                else assertNull(slots.put(slot,attempt));
            }
            assertTrue(routes.toString(),routes.containsAll(Arrays.asList("FAMILY","EXPERT","MUTATION","FUSION")));
            assertEquals(((List<?>)state.get("pending")).size(),slots.size());
            assertTrue(vacant>0);
            var broken=(Map<String,Object>)JsonR27.parse(wire);
            var badTape=(List<?>)((Map<?,?>)broken.get("genStats")).get("generatorRoutesR35");
            var badRows=(List<List<Object>>)((Map<?,?>)badTape.get(0)).get("calls");
            badRows.get(0).set(2,4L);
            assertThrows(IllegalStateException.class,()->{
                try(var retry=EvolutionLoopR27.restore(JsonR27.write(broken),cfg,cache,sink,()->0L)){retry.step();}
            });
            for(int step=3;step<=5;step++){
                try(var resumed=EvolutionLoopR27.restore(wire,cfg,cache,sink,()->0L)){
                    assertEquals(step,resumed.step);resumed.step();wire=resumed.snapshot();
                    var stats=(Map<?,?>)((Map<?,?>)JsonR27.parse(wire)).get("genStats");
                    assertEquals(JsonR27.write(tape),JsonR27.write(stats.get("generatorRoutesR35")));
                    if(step==3)continue;
                    var pairs=(Map<?,?>)((List<?>)stats.get("developmentPairsR35")).get(0);
                    assertEquals(tape.get(1),pairs.get("routes"));
                    var trials=(List<Map<?,?>>)pairs.get("trials");
                    assertEquals(slots.size(),trials.size());
                    for(int i=0;i<trials.size();i++){
                        var row=trials.get(i);
                        int attempt=((Number)row.get("attempt")).intValue();
                        assertEquals(slots.get(i).intValue(),attempt);
                        if(row.containsKey("child"))assertEquals(row.get("child"),calls.get(attempt).get(4));
                    }
                    if(step==5){
                        var debit=(Map<?,?>)((List<?>)stats.get("developmentDebitsR35")).get(0);
                        assertEquals(slots.size(),((List<?>)debit.get("outcomes")).size());
                        System.out.println("R35_GENERATORS routes="+routes+" empty="+vacant+" slots="+slots.size()+" debit="+debit.get("debited"));
                    }
                }
            }
        }
    }
}
