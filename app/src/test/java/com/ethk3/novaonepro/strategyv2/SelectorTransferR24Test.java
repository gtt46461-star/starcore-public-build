package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.SelectorTransferR24.*;

@SuppressWarnings("unchecked")
public final class SelectorTransferR24Test {
    private static Map<String,Object> recorded(EvalContextR27 c,PolicySpecR27 parent,boolean timing){
        var t=ActionDriftR24Test.trace(c,56,37,timing);
        t.changedTrainingStepsR24=0;t.fittedSamplesR24=0;
        var stats=new LinkedHashMap<String,Object>();
        ActionDriftLedgerR24.offer(stats,c,0,parent,t);
        var review=new LinkedHashMap<String,Object>();review.put("executed",true);review.put("formal",false);
        if(timing){
            var inverted=ActionDriftR24Test.trace(c,56,37,false);
            assertThrows(IllegalStateException.class,()->capture(stats,review,c,parent,t,inverted));
            assertFalse(review.containsKey(KEY));
        }
        capture(stats,review,c,parent,t,t);
        var item=new LinkedHashMap<String,Object>();item.put("policy",parent.policyHash());
        bind(stats,item,review);
        if(timing){
            assertNotNull(question(item,parent));
            assertThrows(IllegalStateException.class,()->question(item,RetiredQuestionR24Test.base(.51)));
            assertThrows(IllegalStateException.class,()->bind(stats,new LinkedHashMap<>(),review));
        }
        return (Map<String,Object>)JsonR27.parse(JsonR27.write(item));
    }
    @Test public void theParentCanChangeTheSolverButNeverSuppliesAnOutcomeForItsFit(){
        var d=ReplayDatasetR27.synthetic(5000,7951,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var parent=RetiredQuestionR24Test.base(.5);
            var old=recorded(c,parent,true);
            int stop=c.split.trainTo-512;
            for(String key:List.of("origin","direction")){
                var plan=new LinkedHashMap<String,Object>();plan.put("generation",2);plan.put("dataset",d.datasetHash);
                var direction=new LinkedHashMap<String,Object>();
                direction.put("parent",parent.policyHash());direction.put(KEY,question(old,parent));plan.put(key,direction);
                var units=new ArrayList<Long>();charge(plan,units,stop);
                assertEquals(List.of(InvariantRuleR24.WORK*stop),units);
                var p=RetiredQuestionR24Test.base(1);
                var child=CircuitSelectorR24.fit(c,p,stop,parent,plan);
                assertNotNull(child);
                var predicate=(Map<String,Object>)plan.get("predicate");
                assertTrue(predicate.containsKey(InvariantRuleR24.KEY));assertFalse(predicate.containsKey(RuleTensorR24.KEY));
                var out=new StringBuilder();describe(out,plan,predicate);
                assertTrue(out.toString().contains("继承时机问题"));
                predicate.put(KEY,"swapped");assertThrows(IllegalStateException.class,()->describe(out,plan,predicate));
                plan.put("generation",0);assertThrows(IllegalStateException.class,()->from(plan));
                plan.put("generation",1);plan.put("dataset","different");assertThrows(IllegalStateException.class,()->from(plan));
            }
        }
    }
    @Test public void replacementWithoutTimingFailureRetiresOnlyThePredecessorsQuestion(){
        var d=ReplayDatasetR27.synthetic(5000,7951,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var old=RetiredQuestionR24Test.base(.5);
            var child=RetiredQuestionR24Test.base(.51);
            var previous=recorded(c,old,true);
            var copy=new LinkedHashMap<>(previous);
            bind(Map.of(),copy,Map.of("executed",false,"formal",false));
            assertNotNull(question(copy,old));
            copy.put("policy",child.policyHash());
            assertThrows(IllegalStateException.class,()->question(copy,child));
            assertThrows(IllegalStateException.class,()->bind(Map.of(),copy,
                Map.of("executed",true,"formal",false,KEY,previous.get(KEY))));
            assertThrows(IllegalStateException.class,()->bind(Map.of(),copy,
                Map.of("executed",true,"formal",true)));
            assertEquals(previous.get(KEY),copy.get(KEY));
            bind(Map.of(),copy,Map.of("executed",true,"formal",false));
            var restored=(Map<?,?>)JsonR27.parse(JsonR27.write(copy));
            assertNull(question(restored,child));assertFalse(restored.containsKey(KEY));
            assertEquals(child.policyHash(),restored.get("policy"));
            assertNotNull(question(previous,old));
        }
    }
    @Test public void aRankingFailureCannotTriggerASelectorChange(){
        var d=ReplayDatasetR27.synthetic(5000,84271,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var parent=RetiredQuestionR24Test.base(.5);
            assertNull(question(recorded(c,parent,false),parent));
            var units=new ArrayList<Long>();charge(new LinkedHashMap<>(),units,1000);assertTrue(units.isEmpty());
        }
    }
}
