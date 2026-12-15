package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.function.Consumer;
import org.junit.Test;

import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24Test.*;
import static org.junit.Assert.*;

/** Planted signal controls only. Never independent performance evidence. */
public final class InductionReadbackR24Test {
    private static String hash(Object v){return StatsR27.sha256(JsonR27.write(v));}
    private static List<?> items(Map<String,Object> x,String k){return (List<?>)x.get(k);}
    private static Map<String,Object> first(Map<String,Object> x,String k){return obj(items(x,k).get(0));}
    private static Map<String,Object> snapshot(String text){return obj(JsonR27.parse(text));}

    private static Map<String,Object> reseal(Map<String,Object> state){
        Map<String,Object> t=obj(state.get("trial"));
        Object paired=t.remove("paired");
        t.remove("receipt");t.remove("plan");
        t.put("plan",hash(t));
        if(paired!=null){
            t.put("paired",paired);
            t.put("receipt",hash(Arrays.asList(t.get("plan"),paired)));
        }
        state.remove("digest");state.put("digest",hash(state));
        return snapshot(JsonR27.write(state));
    }
    private static void rejected(String original,Consumer<Map<String,Object>> rewrite){
        var state=snapshot(original);
        rewrite.accept(obj(obj(state.get("trial")).get("paired")));
        var edited=reseal(state);
        assertNotEquals(original,JsonR27.write(edited));
        assertEquals("R24_INDUCTION_SELECT_EVIDENCE",assertThrows(IllegalStateException.class,
                ()->InductionLedgerR24.restore(edited)).getMessage());
    }
    private static class Study implements AutoCloseable {
        final FeatureCacheR27 cache;
        final EvalContextR27 ctx;
        final EvolutionLoopR27.Pending row=new EvolutionLoopR27.Pending();
        final List<EvolutionLoopR27.Pending> submitted=Collections.singletonList(row);
        final String state;
        final long spent;
        final CreationBudgetR31 costs;
        Study(boolean good,String status,long capacity){
            ReplayDatasetR27 d=SubtreeFrontierR24Test.dataset(2,good?4:3,good?3:0,31242L,1);
            cache=new FeatureCacheR27(d);
            ctx=new EvalContextR27(cache,SplitR27.of(d,null),null);
            var ledger=new InductionLedgerR24();
            row.spec=ledger.reserve(ctx,1,10,6,budget());
            assertNotNull(row.spec);
            row.state=status;
            if("BORN".equals(status)){
                row.tau=ctx.temperature(row.spec);
                row.trace=ctx.selectTrace(row.spec,row.tau);
            }else row.reason="EXERCISE_REJECTION";
            costs=new CreationBudgetR31(27,capacity,capacity);
            ledger.measure(ctx,1,submitted,costs,null);
            spent=costs.spentThisGeneration();
            state=JsonR27.write(ledger.snapshot());
        }
        InductionLedgerR24 read(){
            var ledger=InductionLedgerR24.restore(snapshot(state));
            assertEquals(state,JsonR27.write(ledger.snapshot()));
            ledger.measure(ctx,1,submitted,costs,null);
            assertEquals(spent,costs.spentThisGeneration());
            ledger.verifyCursor(5,1,ctx.data.datasetHash,submitted);
            return ledger;
        }
        @Override public void close(){try{ctx.close();}finally{cache.close();}}
    }
    @Test public void oppositeOutcomesCannotBeReversedEvenWithFreshHashes(){
        int count=0;
        for(boolean keep:new boolean[]{false,true})try(Study s=new Study(keep,"BORN",1L<<30)){
            var real=s.read();
            assertEquals(!keep,real.retired(s.row.spec));
            if(keep)real.verifyRetained(s.ctx,s.row);
            List<Consumer<Map<String,Object>>> probes=Arrays.asList(
                x->{x.put("retained",!keep);x.put("decision",keep?"CONTROL_NOT_CLEARED":"DEVELOPMENT_GAIN");},
                x->x.remove("ablation"),
                x->Collections.swap(items(x,"ablation"),0,1),
                x->{var a=first(x,"ablation");a.put("gain",!Boolean.TRUE.equals(a.get("gain")));},
                x->first(x,"ablation").put("control",s.row.spec.policyHash()),
                x->first(x,"ablation").put("drop","DROP_UNRELATED"),
                x->obj(x.get("candidate")).put("hits",-1),
                x->obj(x.get("candidate")).put("rate",1.0),
                x->obj(x.get("candidate")).put("valid",0),
                x->obj(x.get("frequency")).put("minimumRate720",0.0),
                x->obj(x.get("strict")).put("unscored",1.25),
                x->x.put("strictComparable",!Boolean.TRUE.equals(x.get("strictComparable"))),
                x->obj(x.get("vsFrequency")).put("hitDifference",0.000001),
                x->obj(x.get("vsStrict")).put("commonActions",Integer.MAX_VALUE),
                x->obj(first(x,"ablation").get("paired")).put("meanUtilityDifference",2.0),
                x->first(obj(x.get("chronology")),"shifts").put("offset",2),
                x->first(obj(x.get("chronology")),"folds").put("actions",0),
                x->obj(obj(x.get("chronology")).get("later")).put("logGainNats",0.0),
                x->obj(x.get("chronology")).put("attempt",22),
                x->obj(x.get("chronology")).put("usable",-1),
                x->obj(x.get("chronology")).put("verdict","ALTERED"),
                x->x.put("ablationCost",1),
                x->x.put("controlCost",1),
                x->x.put("chronologyCost",0),
                x->x.put("explore",!Boolean.TRUE.equals(x.get("explore"))),
                x->{x.clear();x.put("retained",true);x.put("decision","DEVELOPMENT_GAIN");}
            );
            for(Consumer<Map<String,Object>> p:probes){rejected(s.state,p);count++;}
            assertEquals(!keep,s.read().retired(s.row.spec));
        }
        assertEquals(52,count);
    }

    @Test public void deferredAndRejectedStudiesReopenWithoutInventingAnOutcome(){
        for(String state:Arrays.asList("BORN","REJECTED","DUPLICATE_BEHAVIOR","DEFERRED_CREATION_BUDGET")){
            try(Study s=new Study(true,state,1)){
                var ledger=s.read();
                assertEquals(0,s.spent);
                assertTrue(ledger.retired(s.row.spec));
                assertEquals("R24_INDUCED:"+("BORN".equals(state)?"DEFERRED_ABLATIONS":"NOT_REPLAYED"),ledger.reason());
                rejected(s.state,x->x.put("retained",true));
                rejected(s.state,x->x.put("ablation",Collections.emptyList()));
                rejected(s.state,x->x.put("explore",true));
                assertTrue(s.read().retired(s.row.spec));
            }
        }
    }
    @Test public void bindOwnerGenerationPhaseAndCandidateActionsBeforeHalving(){
        try(Study s=new Study(true,"BORN",1L<<30)){
            InductionLedgerR24 ledger=s.read();
            String source=s.ctx.data.datasetHash;
            assertThrows(IllegalStateException.class,()->ledger.verifyCursor(4,1,source,s.submitted));
            assertThrows(IllegalStateException.class,()->ledger.verifyCursor(5,2,source,s.submitted));
            assertThrows(IllegalStateException.class,()->ledger.verifyCursor(5,1,hash(source),s.submitted));
            s.row.state="REJECTED";
            assertThrows(IllegalStateException.class,()->ledger.verifyCursor(5,1,source,s.submitted));
            s.row.state="BORN";
            s.read().verifyRetained(s.ctx,s.row);
            var changed=snapshot(s.state);
            var trial=obj(changed.get("trial"));
            var score=obj(obj(trial.get("paired")).get("candidate"));
            score.put("actionHash",hash("other valid trace"));
            // The digest has the right shape. Only the actual SELECT result can refute it.
            var altered=InductionLedgerR24.restore(reseal(changed));
            assertEquals("R24_INDUCTION_SELECT_EVIDENCE",assertThrows(IllegalStateException.class,
                    ()->altered.verifyRetained(s.ctx,s.row)).getMessage());
            changed=snapshot(s.state);trial=obj(changed.get("trial"));
            trial.put("frequency",trial.get("strict"));
            var forged=reseal(changed);
            assertThrows(IllegalStateException.class,()->InductionLedgerR24.restore(forged));
            changed=snapshot(s.state);trial=obj(changed.get("trial"));
            trial.remove("paired");
            var unmeasured=InductionLedgerR24.restore(reseal(changed));
            assertThrows(IllegalStateException.class,()->unmeasured.verifyCursor(5,1,source,s.submitted));
            unmeasured.verifyCursor(4,1,source,s.submitted);
            s.read().verifyRetained(s.ctx,s.row);
        }
    }
}
