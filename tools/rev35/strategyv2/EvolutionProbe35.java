package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Pinned inherited H06 inputs, no result feeds back into the evolution loop. */
public final class EvolutionProbe35 extends R27BirthGateTest.Recorder {
    final Map<String,Integer> outcomes=new TreeMap<>();
    @Override public void policy(PolicySpecR27 spec,String status,String reason,int generation,String dataset){
        String type=BoardProgramR24.root(spec)?"BOARD_":"OTHER_";
        outcomes.merge(type+status,1,Integer::sum);
    }
    @Override public void generation(Map<String,Object> m){
        System.out.println("EVOLUTION_GENERATION bytes="+JsonR27.write(m).getBytes(java.nio.charset.StandardCharsets.UTF_8).length+" "+m.keySet());
        System.out.println("EVOLUTION_CONTROL "+JsonR27.write(m.get("nullPipelineR30")));
        for(String key:new String[]{BoardNominationR24.KEY,StableSelectionR24.KEY,"funnel","stats","selection"}){
            if(m.containsKey(key))System.out.println("EVOLUTION_"+key+" "+JsonR27.write(m.get(key)));
        }
    }
    @SuppressWarnings("unchecked")
    private void inspect(EvolutionLoopR27 loop,int stage) throws ReflectiveOperationException {
        var pf=EvolutionLoopR27.class.getDeclaredField("pending");pf.setAccessible(true);
        Map<String,Integer> counts=new TreeMap<>();
        for(var p:(List<EvolutionLoopR27.Pending>)pf.get(loop)){
            String key=p.spec==null?"NULL":(BoardProgramR24.root(p.spec)?"BOARD_":"OTHER_")+
                    (p.spec.meta==null?"UNBOUND":p.spec.meta.operator);
            counts.merge(key+"|"+p.state+"|"+p.reason,1,Integer::sum);
        }
        var gf=EvolutionLoopR27.class.getDeclaredField("genStats");gf.setAccessible(true);
        for(var e:((Map<?,?>)gf.get(loop)).entrySet()){
            String v=JsonR27.write(e.getValue());
            System.out.println("EVOLUTION_G"+stage+" "+e.getKey()+"="+v.substring(0,Math.min(v.length(),1024)));
        }
        System.out.println("EVOLUTION_PENDING_"+stage+" "+JsonR27.write(counts));
    }
    @Test public void report() throws Exception {
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(5000,11,new int[]{700,1900}).planted(.4,5);
        var evidence=new R30EvolutionConfirmIntegrationTest.MemoryEvidence();
        var cfg=new EvolutionLoopR27.Config();cfg.births=64;cfg.seed=6;
        var seen=new HashSet<String>();
        try(var cache=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,cache,this,()->0L)){
            for(int n=0;n<Integer.getInteger("r35.probe",2);n++){
                outcomes.clear();
                do{
                    int before=loop.step;
                    long t=System.nanoTime();
                    loop.step();
                    if(before>=2&&before<=5)inspect(loop,before);
                    System.out.println("EVOLUTION_CURSOR bytes="+loop.snapshot().getBytes(java.nio.charset.StandardCharsets.UTF_8).length+
                            " generation="+n+" step="+before+" nullSeed="+loop.nullEvolution.lastSeed);
                    if(before==Integer.getInteger("r35.stop",0))return;
                    System.out.println("EVOLUTION_TICK generation="+n+" step="+before+" next="+loop.step+
                            " wallMs="+(System.nanoTime()-t)/1_000_000+" members="+loop.population.size()+
                            " outcomes="+outcomes);
                }while(loop.step!=1);
                int boards=0;
                for(var m:loop.population)if(BoardProgramR24.root(m.spec))boards++;
                System.out.println("EVOLUTION_FIELD count="+boards+" champion="+
                        (loop.champion==null?"none":loop.champion.fullJson()));
                var offered=loop.pendingConfirmation;
                if(offered!=null&&seen.add(offered.key)){
                    String frozen=loop.champion.fullJson();
                    long stream=loop.rng.state;
                    var measured=FrozenConfirmationR30.evaluate(offered,loop.context(),loop.ledger(),evidence);
                    System.out.println("EVOLUTION_HELDOUT "+JsonR27.write(measured.report));
                    assertEquals(frozen,loop.champion.fullJson());
                    assertEquals(stream,loop.rng.state);
                }else System.out.println("EVOLUTION_NO_NEW_HOLDOUT");
            }
        }
    }
}
