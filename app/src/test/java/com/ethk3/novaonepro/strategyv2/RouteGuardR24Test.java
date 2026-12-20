package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class RouteGuardR24Test {
    private final Node state=leaf("regime",128),a=leaf("trans1"),b=leaf("crosscond",7),
            c=leaf("freq",7,32),level=constant(.1);
    private Node gate(double threshold,Node u,Node v){
        return op("if",state,constant(threshold),u,v);
    }
    @Test public void identicalTestsAndImpliedBranchesAreExcludedInNewPrograms(){
        assertEquals(RouteGuardR24.EQUAL,RouteGuardR24.reject(gate(.1,b,b)));
        for(Node bad:new Node[]{gate(.1,gate(.1,a,b),c),gate(.1,a,gate(.1,b,c)),
                gate(.1,gate(.08,a,b),c),gate(.1,b,gate(.16,c,a)),
                gate(.1,op("if",b,level,c,gate(.1,b,c)),a)})
            assertEquals(bad.toString(),RouteGuardR24.REPEAT,RouteGuardR24.reject(bad));
        for(Node ok:new Node[]{gate(.1,gate(.13,a,b),c),gate(.1,b,gate(.08,a,c)),
                gate(.1,a,op("ema",.2,gate(.1,b,c))),
                op("if",a,level,b,op("rank",op("if",a,level,c,b)))})
            assertNull(ok.toString(),RouteGuardR24.reject(ok));
        assertEquals(gate(.1,a,c).toString(),RouteGuardR24.route(state,level,gate(.1,a,b),gate(.1,b,c)).toString());
    }
    @Test public void ordinalTiesDoNotMakeNewInformation(){
        for(Node key:new Node[]{state,level,op("zscore",state),op("sub",level,state)})
            assertEquals(RouteGuardR24.TIE,RouteGuardR24.reject(op("rank",key)));
        assertNull(RouteGuardR24.reject(op("rank",op("mul",state,b))));
    }
    @Test public void repairActuallyReplacesOnlyTheWeakArmAndKeepsItsFrozenParent(){
        var family=new IdeaI10FailureRepairR27();
        PolicySpecR27 p=PermutationSearchR24.frequency(7).withAst(gate(.1,a,b),
                IdeaFamilyR27.meta("I10","GENERATE",0,3,"parent"));
        String saved=p.fullJson();
        var ctx=new IdeaFamilyR27.Context();
        ctx.generation=1;ctx.champion=p;
        for(String why:new String[]{"REGIME_LOW","REGIME_HIGH"}){
            ctx.failureCluster=why;
            int kept=why.endsWith("LOW")?2:3;
            int checked=0;
            for(int i=0;i<40;i++){
                var q=family.propose(new StatsR27.SplitMix(i),ctx);
                if(!"REPAIR".equals(q.meta.operator))continue;
                assertEquals(p.policyHash(),q.meta.parents.get(0));
                assertEquals(p.rule,q.rule);
                assertEquals(p.ast.kids[kept].toString(),q.ast.kids[kept].toString());
                assertNull(RouteGuardR24.reject(q.ast));
                checked++;
            }
            assertTrue(checked>0);
        }
        assertEquals(saved,p.fullJson());
    }
    @Test public void rootClockSelectedBeforeAdmissionAndNoChangeToParent(){
        var family=new IdeaI03TransitionChainR27();
        ReplayDatasetR27 data=CausalRowsR24Test.dataset(1200,300,101,1201);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var context=new IdeaFamilyR27.Context();context.evaluation=c;
            int clocks=0;
            for(int seed=10;seed<50;seed++){
                var baseline=family.generate(new StatsR27.SplitMix(seed),context);
                var test=family.propose(new StatsR27.SplitMix(seed),context);
                assertEquals(baseline.ast.toString(),test.ast.toString());
                if(baseline.rule==PolicySpecR27.Rule.QUANTILE){
                    assertTrue(ScoreCalendarR24.uses(test));
                    assertEquals(ScoreCalendarR24.register(baseline).policyHash(),test.policyHash());
                    clocks++;
                }else assertEquals(baseline.policyHash(),test.policyHash());
            }
            assertTrue(clocks>0);
        }
    }
}
