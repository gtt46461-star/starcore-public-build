package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24Test.*;

@SuppressWarnings("unchecked")
public class DiscoveryCohortR24Test {
    static DiscoveryCohortR24 restart(DiscoveryCohortR24 cohort){
        String text=JsonR27.write(cohort.snapshot());
        DiscoveryCohortR24 restored=DiscoveryCohortR24.restore(obj(JsonR27.parse(text)));
        assertEquals(text,JsonR27.write(restored.snapshot()));return restored;
    }
    static ReplayDatasetR27 multiple(){
        ReplayDatasetR27 src=ReplayDatasetR27.synthetic(3000,72831L,null);
        int[][] data=new int[src.size()][10];
        int[] last=new int[11];
        int[][][] pair=new int[2][11][11];
        StatsR27.SplitMix rng=new StatsR27.SplitMix(68941);
        for(int t=0;t<data.length;t++){
            int[] a=data[t]=src.draws[t].clone();
            if(t>40){
                int[] before=data[t-1];
                int oldest=1;
                for(int j=2;j<=10;j++)if(last[j]<last[oldest])oldest=j;
                int[] ask={rng.chance(.56)?oldest:before[1],0,0};
                int[] targets={0,3,7};
                for(int m=0;m<2;m++){
                    int p=targets[1+m],left=before[p+1],right=before[p+2];
                    int[] table=pair[m][data[t-m-1][p]];
                    int lo=0,hi=0;
                    for(int j=1;j<=10;j++){
                        if(table[j]<table[left])lo++;if(table[j]<table[right])hi++;
                    }
                    boolean first=lo<5,second=hi>=5;
                    if(first||second)ask[m+1]=first&&(!second||rng.chance(.5))?left:right;
                }
                // Keep the row a permutation. A clash goes to the first
                // target. Unmatched requests keep a genuine distractor.
                int seen=0;
                for(int i=0;i<3;i++){
                    int value=ask[i];
                    if(value==0||(seen&(1<<value))!=0)continue;
                    int j=0;while(a[j]!=value)j++;
                    int p=targets[i];a[j]=a[p];a[p]=value;seen|=1<<value;
                }
            }
            last[a[0]]=t;
            if(t>=1)pair[0][data[t-1][3]][a[3]]++;
            if(t>=2)pair[1][data[t-2][7]][a[7]]++;
        }
        return src.withDraws(data);
    }

    @Test public void independentPositionsSurviveResumeWithoutCountingTheSameMechanismTwice(){
        ReplayDatasetR27 d=multiple();
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
            DiscoveryCohortR24 pool=new DiscoveryCohortR24();CreationBudgetR31 b=budget();
            List<PolicySpecR27> proposals=pool.reserve(ctx,0,72,6,b,0);
            pool=restart(pool);
            BirthGateR27 gate=new BirthGateR27(f,ctx.split.trainTo);
            List<EvolutionLoopR27.Pending> all=new ArrayList<>();
            Set<Integer> axes=new TreeSet<>();Set<String> classes=new HashSet<>();
            for(PolicySpecR27 p:proposals){
                assertTrue(axes.add(p.position));assertTrue(pool.tracks(p));classes.add(new FormulaMechanismR24(p).idea);
                EvolutionLoopR27.Pending trial=new EvolutionLoopR27.Pending();
                BirthGateR27.Verdict check=gate.checkCandidate(p);
                assertTrue(check.detail,check.ok);assertNull(gate.duplicateOf(check.signature,p.position));
                gate.register(p,check.signature);
                trial.spec=p;trial.state="BORN";trial.trace=ctx.selectTrace(p,ctx.temperature(p));all.add(trial);
            }
            pool.measure(ctx,0,all,b,null);long paid=b.spentThisGeneration();
            pool=restart(pool);pool.measure(ctx,0,all,b,null);assertEquals(paid,b.spentThisGeneration());
            Map<String,Object> history=new LinkedHashMap<>();
            pool.finish(all,Collections.emptyList(),history);assertFalse(pool.active());
            System.out.println("R24_DISCOVERY_COHORT_TEST synthetic=true "+JsonR27.write(history));
            assertEquals(new TreeSet<>(Arrays.asList(1,4,8)),axes);
            assertEquals(2,classes.size());
            List<Map<String,Object>> records=(List<Map<String,Object>>)history.get(DiscoveryCohortR24.KEY);
            assertEquals(2,records.size());
            for(Map<String,Object> r:records){
                assertFalse((Boolean)r.get("retained"));
                assertEquals(1+((Number)r.get("axisOffset")).intValue(),((Number)r.get("axis")).intValue());
                assertEquals(25,((List<?>)obj(r.get("fit")).get("fitInnovations")).size());
                assertEquals(RegimeSwitchR24.ABI,obj(r.get("fit")).get("transportKernel"));
                assertTrue(((Number)obj(r.get("fit")).get("margin")).doubleValue()<=.5);
                for(Object arm:(List<?>)obj(r.get("fit")).get("leaveOneOut"))
                    assertTrue(((Number)obj(arm).get("margin")).doubleValue()<=.5);
            }
        }
    }
    @Test public void shortageSuppressesExtraFitsWithoutAdvancingTheirCursorsOrBreakingTheOldSnapshot(){
        ReplayDatasetR27 d=source(0,9554L);
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
            DiscoveryCohortR24 pool=DiscoveryCohortR24.restore(Collections.singletonMap(InductionLedgerR24.KEY,new InductionLedgerR24().snapshot()));
            for(int i=0;i<4;i++){
                int expected=i==0||i==1?1:i==2?2:3;
                Map<String,Object> rows=new LinkedHashMap<>();
                assertTrue(pool.reserve(ctx,i,i==0?4:72,6,budget(),i==1?.70:i==2?.3:0).isEmpty());
                pool=restart(pool);pool.finish(Collections.emptyList(),Collections.emptyList(),rows);
                List<?> extra=(List<?>)rows.getOrDefault(DiscoveryCohortR24.KEY,Collections.emptyList());
                assertEquals(expected-1,extra.size());
                if(expected>=2)assertEquals(i==2?4:5,((Number)obj(extra.get(0)).get("axis")).intValue());
                if(expected==3)assertEquals(8,((Number)obj(extra.get(1)).get("axis")).intValue());
            }
            Map<String,Object> bad=pool.snapshot();
            obj(bad.get(DiscoveryCohortR24.KEY)).remove("offset7");
            assertThrows(IllegalStateException.class,()->DiscoveryCohortR24.restore(bad));
        }
    }
}
