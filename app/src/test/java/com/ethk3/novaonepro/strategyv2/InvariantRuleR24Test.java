package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.N;
import static com.ethk3.novaonepro.strategyv2.InvariantRuleR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;

@SuppressWarnings("unchecked")
public final class InvariantRuleR24Test {
    // Balanced two-axis mechanism with a duplicate coordinate, a sparse
    // decoy and an earlier action unrelated to both. Chronological blocks
    // are deliberately explicit. Does not stand for a historical win rate.
    private static List<Example> planted(int u,int v,int reverse){
        var data=new ArrayList<Example>();
        for(int period=0;period<3;period++)for(int j=0;j<384;j++){
            double[] x=new double[N];Arrays.fill(x,Double.NaN);
            x[5]=.112;x[8]=.10;
            boolean a=(j&1)==0,b=(j&2)==0;
            x[u]=a?.091:.12;x[v]=b?.088:.16;
            x[N-1]=x[v];if(j<6)x[BASE+1]=a?.093:.11;
            boolean hit=a&&b;
            if(reverse==period)hit=!hit;
            data.add(new Example(x,hit?1:0,(j&4)==0,period));
        }
        return data;
    }
    @Test public void jointlyFitsDifferentWindowsAndPersistsIndependentClauses(){
        Set<String> codes=new HashSet<>();
        for(int[] cols:new int[][]{{BASE,SetMotionR24.FIRST+7},{SetMotionR24.FIRST+10,SetMotionR24.FIRST+22}}){
            var data=planted(cols[0],cols[1],-1);
            var plan=new LinkedHashMap<String,Object>();plan.put("comparisons",6);
            var p=InvariantRuleR24.learn(data,0,plan);
            assertNotNull(plan.toString(),p);
            assertEquals(2,p.depth());assertTrue(p.usesSetMotion());assertFalse(p.anchored());
            var copy=RuleProgramR24.parse(JsonR27.parse(p.toString()));
            for(var r:data)assertEquals(r.hit==1,copy.choose(r.inputs,r.act));
            assertTrue(codes.add(copy.toString()));
            var b=new StringBuilder();var read=(Map<String,Object>)JsonR27.parse(JsonR27.write(plan));
            describe(b,read);assertTrue(b.toString().contains("进入后续对照"));
            var bad=(Map<String,Object>)read.get(KEY);var tape=(List<Object>)bad.get("veto");
            tape.set(2,0);bad.remove("seal");bad.put("seal",ResearchSignalR24.hash(bad));
            assertThrows(IllegalStateException.class,()->describe(new StringBuilder(),read));
            var alternate=InvariantRuleR24.learn(data,p.code().get(0),new LinkedHashMap<>());
            if(alternate!=null)assertNotEquals(p.code().get(0),alternate.code().get(0));
        }
    }
    @Test public void withheldIntervalCanRejectButCannotRewriteTheFrozenTree(){
        var ok=new LinkedHashMap<String,Object>();var veto=new LinkedHashMap<String,Object>();
        int u=BASE+2,v=SetMotionR24.FIRST+5;
        assertNotNull(InvariantRuleR24.learn(planted(u,v,-1),0,ok));
        assertNull(InvariantRuleR24.learn(planted(u,v,2),0,veto));
        assertFalse(veto.containsKey("code"));
        var a=(Map<?,?>)ok.get(KEY);var b=(Map<?,?>)veto.get(KEY);
        for(String key:List.of("frozen","parts","splits","fits"))assertEquals(a.get(key),b.get(key));
        describe(new StringBuilder(),veto);
        var switched=new LinkedHashMap<String,Object>();
        assertNull(InvariantRuleR24.learn(planted(u,v,1),0,switched));
        assertFalse(((Map<?,?>)switched.get(KEY)).containsKey("frozen"));
    }
    @Test public void unsupportedAndUnrevealedColumnsCannotSupplyEitherSide(){
        var data=planted(SetMotionR24.FIRST,SetMotionR24.FIRST+1,-1);
        var filtered=new ArrayList<Example>();
        for(var r:data){
            if(r.segment==0)Arrays.fill(r.inputs,BASE,N,.10);
            filtered.add(r.segment==1?new Example(r.inputs,r.hit,r.act,-1):r);
        }
        var plan=new LinkedHashMap<String,Object>();
        assertNull(InvariantRuleR24.learn(filtered,0,plan));
        assertEquals(List.of(384,0),((Map<?,?>)plan.get(KEY)).get("parts"));
        assertNull(InvariantRuleR24.learn(data,0,new LinkedHashMap<>()));
        describe(new StringBuilder(),plan);
    }
    @Test public void candidateCompilerAndNormalRulePathPayForTheFallbackOnUnstructuredInputs(){
        var d=ReplayDatasetR27.synthetic(5000,41204,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var p=RuleProgramR24Test.root();
            var seed=RuleStudyR24Test.initial(c,p);
            var stats=new LinkedHashMap<String,Object>();
            stats.put(RuleStudyR24.PREVIOUS,RuleStudyR24.carry(seed,c,1,RetiredQuestionR24Test.BUILD));
            var paid=RetiredQuestionR24Test.budget();
            RuleStudyR24.propose(c,1,paid,stats);
            var plan=(Map<String,Object>)stats.get(RuleStudyR24.KEY);
            assertTrue(plan.keySet().toString(),plan.containsKey(KEY));assertFalse(plan.containsKey("timingRepair"));
            assertEquals(RuleStudyR24.cost(c,p),paid.spentThisGeneration());
            assertTrue(((List<?>)plan.get("operations")).contains(WORK*c.split.trainTo));
            var out=new StringBuilder();describe(out,plan);
            assertTrue(out.toString().contains("联合校正"));
        }
    }
}
