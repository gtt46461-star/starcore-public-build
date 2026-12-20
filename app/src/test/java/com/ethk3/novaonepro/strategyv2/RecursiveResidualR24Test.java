package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24Test.*;

/** Planted and IID controls only. None of these draws qualify a live policy. */
@SuppressWarnings("unchecked")
public final class RecursiveResidualR24Test {
    private static ReplayDatasetR27 multi(int type,int seed){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,seed,null);
        if(type==0)return d;
        int[][] draws=new int[d.size()][];
        StatsR27.SplitMix rng=new StatsR27.SplitMix(seed+101290);
        for(int t=0;t<d.size();t++){
            int[] row=draws[t]=d.draws[t].clone();
            if(t<3)continue;
            int[] x=draws[t-1],y=draws[t-2],z=draws[t-3];
            int ctx=0;
            while(y[ctx]!=x[1])ctx++;
            int band=rng.nextInt(100),want;
            if(band<32)want=x[(ctx+5)%10];
            else if(type==2)want=band<49?y[3]:band<66?z[7]:band<83?z[5]:y[8];
            else if(type==5)want=band<66?y[4]:z[7];
            else throw new IllegalArgumentException();
            int k=0;while(row[k]!=want)k++;
            row[k]=row[0];row[0]=want;
        }
        return d.withDraws(draws);
    }

    private static Map<String,Object> growth(Map<String,Object> stats){
        return (Map<String,Object>)detail(stats).get(RecursiveResidualR24.KEY);
    }

    @Test public void learnsJointCorrectionsAndReadmitsOnlyTheMeasuredGraph(){
        ReplayDatasetR27 d=multi(2,700);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var evidence=new LinkedHashMap<String,Object>();
            var paid=budget();
            PolicySpecR27 parent=source();
            PolicySpecR27 child=ResidualGrowthR24.propose(c,parent,0,6,paid,evidence);
            assertNotNull(child);
            assertEquals(Collections.singletonList(parent.policyHash()),child.meta.parents);
            assertNotEquals(parent.policyHash(),child.policyHash());
            assertTrue(BirthGateR27.fitsR24(child.ast,6));
            assertTrue(FormulaMechanismR24.hasRelation(child.ast));
            assertEquals(ResidualGrowthR24.cost(c),paid.spentThisGeneration());
            Map<String,Object> r=growth(evidence);
            assertEquals("FROZEN_FOR_OUTER_PROBE",r.get("result"));
            assertEquals(2,r.get("levels"));
            assertEquals(Boolean.FALSE,r.get("formal"));
            assertEquals(10*(int)detail(evidence).get("fitRows"),r.get("checkedScores"));
            List<Double> gains=(List<Double>)r.get("dropParentThenEachStage");
            assertEquals(3,gains.size());
            for(double gain:gains)assertTrue(gain>0);
            assertTrue((double)detail(evidence).get("unitTemperatureLogGain")>0);
            var pending=new EvolutionLoopR27.Pending();
            pending.spec=parent;pending.state="BORN";
            var one=Collections.singletonList(pending);
            var replayed=(Map<String,Object>)JsonR27.parse(JsonR27.write(detail(evidence)));
            assertSame(parent,ResidualGrowthR24.admitted(replayed,null,child,one,c,0,6,paid));
            assertEquals(ResidualGrowthR24.cost(c),paid.spentThisGeneration());
            ((Map<String,Object>)replayed.get(RecursiveResidualR24.KEY)).put("levels",1);
            assertNull(ResidualGrowthR24.admitted(replayed,null,child,one,c,0,6,paid));
        }
    }

    @Test public void tailChangesCannotReselectOrChangeTheTrainOnlyGraph(){
        var d=multi(2,702);
        var original=new LinkedHashMap<String,Object>();
        var p=fit(d,original);
        var r=growth(original);
        assertEquals("FROZEN_FOR_OUTER_PROBE",r.get("result"));
        int cut=(int)detail(original).get("cut");
        var changed=new LinkedHashMap<String,Object>();
        assertEquals(cut,r.get("checkTo"));
        assertEquals(p.fullJson(),fit(shift(d,cut,2,3),changed).fullJson());
        assertEquals(JsonR27.write(r),JsonR27.write(growth(changed)));
        assertNotEquals(detail(original).get("unitTemperatureLogGain"),detail(changed).get("unitTemperatureLogGain"));
        changed.clear();
        fit(shift(d,(int)r.get("checkFrom"),2,3),changed);
        assertEquals(JsonR27.write(r.get("rounds")),JsonR27.write(growth(changed).get("rounds")));
        assertNotEquals("FROZEN_FOR_OUTER_PROBE",growth(changed).get("result"));
    }

    @Test public void noiseAndSufficientSingleStageAreNotRecursiveDiscoveries(){
        for(int type:new int[]{0,5})for(int seed=700;seed<704;seed++){
            var stats=new LinkedHashMap<String,Object>();
            assertNotNull(fit(multi(type,seed),stats));
            var r=growth(stats);
            assertEquals("NO_RECURSIVE_GAIN",r.get("result"));
            assertTrue((int)r.get("levels")<=1);
            assertFalse(r.containsKey("checkedScores"));
        }
    }
    private static EvolutionLoopR27.Pending admission(EvalContextR27 c,PolicySpecR27 spec){
        var item=new EvolutionLoopR27.Pending();item.spec=spec;item.state="BORN";
        var measured=FormulaExecutionR24.evaluate(c,spec);
        item.tau=measured.tau;item.trace=measured.trace;
        return item;
    }
    @Test public void originalPairedOutcomesAreRequiredBeforePopulationAndAfterRestart(){
        int passed=0,blocked=0;
        for(int type:new int[]{2,0})for(int seed=700;seed<706;seed++){
            var d=multi(type,seed);
            try(FeatureCacheR27 f=new FeatureCacheR27(d);
                EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var parent=admission(c,source());
                var paid=budget();
                var stats=new LinkedHashMap<String,Object>();
                var policy=ResidualGrowthR24.propose(c,parent.spec,0,6,paid,stats);
                assertNotNull(policy);
                var child=admission(c,policy);
                var pair=Arrays.asList(parent,child);
                ResidualFeedbackR24.measure(stats,pair,c);
                var saved=(Map<String,Object>)JsonR27.parse(JsonR27.write(stats));
                var recorded=(Map<String,Object>)saved.get(ResidualFeedbackR24.PAIR);
                assertEquals("R24_RESIDUAL:NO_SIMULTANEOUS_PARENT",ResidualFeedbackR24.inspect(
                        saved,Collections.singletonList(child),child,c,0,6,paid));
                String verdict=ResidualFeedbackR24.inspect(saved,pair,child,c,0,6,paid);
                parent.trace=child.trace=null;
                assertEquals(verdict,ResidualFeedbackR24.inspect(saved,pair,child,c,0,6,paid));
                if(verdict==null){
                    passed++;assertEquals(2,type);
                    double previous=child.tau;child.tau*=2;
                    assertThrows(IllegalStateException.class,()->ResidualFeedbackR24.inspect(saved,pair,child,c,0,6,paid));
                    child.tau=previous;
                    recorded.put("matched",Collections.emptyMap());
                    assertThrows(IllegalStateException.class,()->ResidualFeedbackR24.inspect(saved,pair,child,c,0,6,paid));
                }else{
                    blocked++;
                    assertTrue(verdict.startsWith("R24_RESIDUAL:NO_"));
                    recorded.put("pairedImprovement",true);
                    detail(saved).put("unitTemperatureLogGain",500.);
                    recorded.put("plan",StatsR27.sha256(JsonR27.write(detail(saved))));
                    assertThrows(IllegalStateException.class,()->ResidualFeedbackR24.inspect(saved,pair,child,c,0,6,paid));
                }
            }
        }
        assertTrue("missing genuine improvement",passed>0);
        assertTrue("no held-back trial",blocked>=6);
    }
}
