package com.ethk3.novaonepro.strategyv2;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class TypedAssemblyR24Test {
    static PolicySpecR27 exact(){
        return SetIntersectionPolicyR30.spec(1,32,128,IdeaFamilyR27.meta("I14","GENERATE",1,7,"Root"));
    }
    static void legal(PolicySpecR27 p){
        assertEquals(Collections.emptyList(),PolicyContractR30.violations(p));
        assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
    }
    @Test public void failedSetCanNarrowAtTheDeclaredRootOnly(){
        var c=new IdeaFamilyR27.Context();c.generation=2;c.champion=exact();c.failureCluster="REGIME_LOW";
        var result=new IdeaI10FailureRepairR27().propose(new StatsR27.SplitMix(438043528643539L),c);
        legal(result);
        assertEquals("set_intersection_when_repeat",result.ast.op);
        assertEquals(List.of(c.champion.policyHash()),result.meta.parents);
        assertArrayEquals(c.champion.ast.ints,result.ast.ints);
        assertEquals("set_intersection",c.champion.ast.op);
        assertFalse(PolicyContractR30.violations(result.withAst(PolicyAstR27.op("zscore",result.ast),result.meta)).isEmpty());
    }
    @Test public void scoreTreeCannotWrapASetEvenWithDerivedDonors(){
        var c=new IdeaFamilyR27.Context();
        c.derivedLeaves=List.of(exact().ast);
        for(int i=0;i<300;i++){
            var child=new IdeaI11ComplementaryEnsembleR27().propose(new StatsR27.SplitMix(i),c);
            legal(child);
        }
    }
    @Test public void exactAdaptiveOrOversizedParentsNeverBecomeScoringSubtrees(){
        var c=new IdeaFamilyR27.Context();
        var a=BranchUpdateR24Test.parent(1);var b=BranchUpdateR24Test.parent(2);
        var adaptive=BranchUpdateR24Test.child(a,b);
        var deep=a.ast;
        while(deep.depth()<8)deep=PolicyAstR27.op("tanh",deep);
        var large=a.withAst(deep,a.meta);
        c.archive=List.of(exact(),adaptive,large);
        for(var p:c.archive){
            c.champion=p;c.failureCluster="REGIME_HIGH";
            for(int i=0;i<50;i++){
                var rng=new StatsR27.SplitMix(i);
                var repair=new IdeaI10FailureRepairR27().propose(rng,c);
                legal(repair);assertTrue(repair.meta.parents.isEmpty());
                var stack=new IdeaI11ComplementaryEnsembleR27().propose(rng,c);
                legal(stack);assertTrue(stack.meta.parents.isEmpty());
            }
        }
    }
    @Test public void realScoreRepairAndSamePositionCombinationRemainAvailable(){
        var c=new IdeaFamilyR27.Context();
        var a=BranchUpdateR24Test.parent(1);var b=BranchUpdateR24Test.parent(2);
        c.champion=a;c.failureCluster="REGIME_LOW";c.archive=List.of(exact(),a,b);
        boolean mixed=false;
        for(int i=0;i<48;i++){
            var r=new StatsR27.SplitMix(i);
            var repair=new IdeaI10FailureRepairR27().propose(r,c);legal(repair);
            assertEquals("if",repair.ast.op);assertEquals(List.of(a.policyHash()),repair.meta.parents);
            var fusion=new IdeaI11ComplementaryEnsembleR27().propose(r,c);legal(fusion);
            if("F_STACK".equals(fusion.meta.operator)){
                mixed=true;assertEquals(Set.of(a.policyHash(),b.policyHash()),new HashSet<>(fusion.meta.parents));
            }
        }
        assertTrue(mixed);
    }

    @Test public void selectorNeverOverridesASetOrTwoOnlineBranches(){
        var selector=new IdeaI13SelectorOnlyR27();var c=new IdeaFamilyR27.Context();
        var a=BranchUpdateR24Test.parent(1);var b=BranchUpdateR24Test.parent(2);
        for(var p:List.of(exact(),BranchUpdateR24Test.child(a,b))){
            c.archive=List.of(p);
            var r=new StatsR27.SplitMix(438043528643539L);
            var proposal=selector.propose(r,c);legal(proposal);
            assertTrue(proposal.meta.parents.isEmpty());
            assertNull(selector.mutate(p,r,c));
        }
        c.archive=List.of(exact(),a);var r=new StatsR27.SplitMix(438043528643539L);
        var result=selector.propose(r,c);legal(result);
        assertEquals(List.of(a.policyHash()),result.meta.parents);
        assertTrue(result.ast.equals(a.ast));
    }
}
