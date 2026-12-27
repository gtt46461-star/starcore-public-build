package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import java.util.*;
import org.junit.Test;

@SuppressWarnings("unchecked")
public final class BoardRecovery35Test {
    // Equal exposure with all three submitted digits fixed. Only the
    // controlled permutation changes. The first physical site misses,
    // the second independently specified site covers the missing digit.
    static ReplayDatasetR27 fixture(int veto){return fixture(veto,true);}
    static ReplayDatasetR27 fixture(int veto,boolean varying){
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        var rng=new StatsR27.SplitMix(38192);
        for(int t=0;t<1440;t++){
            int[] z=ReplayDatasetR27.randomPermutation(rng);
            if(!varying||t<240){
                place(z,0,t<veto?7:2);
                place(z,1,1);
            }else if(t%4!=0){
                // Break tied site ranks after the fixed diagnostic blocks.
                place(z,6,rows.get(t-1).numbers[3]);
            }
            long at=1740000000000L+60000L*t;
            String issue=String.format(Locale.ROOT,"20250220%04d",t+1);
            rows.add(new ReplayDatasetR27.Row(issue,com.ethk3.novaonepro.TargetIssueResolver.sequenceOrdinalSU1(issue),z,at,at+10,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static void place(int[] z,int i,int k){
        int j=0;while(z[j]!=k)j++;
        z[j]=z[i];z[i]=k;
    }
    static EvolutionLoopR27.Member member(EvalContextR27 c,int pos,String law){
        var m=BoardParentsR24Test.path(c,law,pos,0);
        m.island="I04";
        for(int t=m.trace.from;t<m.trace.to;t++){
            m.trace.physical[t]=(byte)pos;
            m.trace.hit[t]=(byte)(c.data.draws[t][pos-1]<=3?1:0);
        }
        m.kept=new MemberChoicesR24(m,c);
        m.trace=null;
        return m;
    }
    @Test public void stableExposureWithRepeatedMatureMissesReachesActualRepair(){
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;cfg.minPerFamily=1;cfg.births=16;
        cfg.i00PerGeneration=0;cfg.expertShare=0;cfg.seed=111;
        var data=fixture(Integer.MAX_VALUE);
        try(var f=new FeatureCacheR27(data);var loop=new EvolutionLoopR27(cfg,f,new R27BirthGateTest.Recorder(),()->0L)){
            loop.generation=1;loop.step();
            var a=member(loop.context(),1,TRANSPORT);var b=member(loop.context(),2,POOL);
            loop.population.add(a);loop.population.add(b);
            loop.step();
            var raw=(Map<?,?>)JsonR27.parse(loop.snapshot());
            var stats=(Map<?,?>)raw.get("genStats");
            var entry=(List<?>)stats.get("boardFailureR35");
            assertNotNull("stable decisions with repeated actual misses never diagnosed",entry);
            var report=(Map<?,?>)entry.get(0);
            assertEquals(a.hash(),report.get("parent"));
            assertEquals("ATTEMPTED",report.get("status"));
            var repair=(Map<?,?>)report.get("I10");
            assertEquals("PROPOSED",repair.get("state"));
            var rows=(List<List<?>>)((Map<?,?>)((List<?>)stats.get("generatorRoutesR35")).get(0)).get("calls");
            assertTrue(rows.stream().anyMatch(row->"FAMILY".equals(row.get(0))&&"I10".equals(row.get(1))&&repair.get("child").equals(row.get(4))));
            assertEquals(-1L,((Number)report.get("previous")).longValue());
            System.out.println("R35_REPAIR_PARENT site=1 ceased="+report.get("through")+" repair="+repair);
        }
    }
}
