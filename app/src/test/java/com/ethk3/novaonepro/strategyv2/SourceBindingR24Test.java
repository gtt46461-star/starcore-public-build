package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static org.junit.Assert.*;

public final class SourceBindingR24Test {
    private static PolicySpecR27 spec(Node x,int slot){
        return SymbolicInductionR24.executable(x,slot,1,0,"R24_TEST_BINDING");
    }
    @Test public void onlyTheActualSelfReferenceCollapsesAndNoReceiptIsRewritten(){
        for(int slot=1;slot<=10;slot++){
            Node a=leaf("trans1"),b=leaf("crosscond",slot),c=leaf("crosscond",slot%10+1);
            for(String op:new String[]{"add",RankSurfaceR24.JOINT,AllocationPolicyR24.CYCLE,HankelScreenR24.PATH}){
                var g=leaf("gap",slot);
                var x=spec(op(op,a,g),slot);var y=spec(op(op,b,g),slot);var z=spec(op(op,c,g),slot);
                String before=y.fullJson(),proof=y.policyHash();
                assertNotEquals(x.policyHash(),proof);
                assertNotEquals(FormulaIdentityR341.originalProgramR24(y),FormulaIdentityR341.programR24(x));
                assertEquals(FormulaIdentityR341.programR24(y),FormulaIdentityR341.programR24(x));
                assertEquals(FormulaIdentityR341.normalizedPolicy(y),FormulaIdentityR341.normalizedPolicy(x));
                assertNotEquals(FormulaIdentityR341.programR24(y),FormulaIdentityR341.programR24(z));
                assertFalse(FormulaIdentityR341.graphChangeR24(x,y));
                var k=new FormulaMechanismR24(y);
                assertEquals(new FormulaMechanismR24(x).strategy,k.strategy);
                assertNotEquals(new FormulaMechanismR24(z).strategy,k.strategy);
                assertEquals(FormulaMechanismR24.BOUND,k.taxonomy);
                assertEquals(k.strategy,FormulaMechanismR24.replay(y,k.taxonomy).strategy);
                assertEquals(new FormulaMechanismR24(z).strategy,
                        FormulaMechanismR24.replay(y,FormulaMechanismR24.KEY).strategy);
                assertThrows(IllegalArgumentException.class,()->FormulaMechanismR24.replay(z,k.taxonomy));
                assertEquals(before,y.fullJson());assertEquals(proof,y.policyHash());
            }
            var x=spec(a,slot);var old=spec(leaf(ReceiptMatrixR24.TRANSITION,slot),slot);
            assertEquals(new FormulaMechanismR24(x).strategy,new FormulaMechanismR24(old).strategy);
            assertNotEquals(FormulaIdentityR341.programR24(x),FormulaIdentityR341.programR24(old));
            var rnd=new PolicySpecR27(a,slot,PolicySpecR27.Rule.RANDOM,0.,.23,1.,false,0.,0.,x.meta);
            assertNotEquals(FormulaIdentityR341.programR24(rnd),FormulaIdentityR341.programR24(rnd.withAst(b,rnd.meta)));
        }
    }
    @Test public void actualGeneratorsUseAnExternalSourceWithoutMovingTheRandomStream(){
        var r=new StatsR27.SplitMix(92341);
        var prior=new StatsR27.SplitMix(92341);
        for(int position=1;position<=10;position++){
            var seen=new HashSet<Integer>();
            for(int j=0;j<512;j++){
                var x=IdeaFamilyR27.Grow.leaf("crosscond",position,r);
                if(!prior.chance(.5))IdeaFamilyR27.Grow.pos(prior);
                assertEquals(prior.state,r.state);
                assertEquals("crosscond",x.op);assertNotEquals(position,x.ints[0]);
                assertTrue(x.ints[0]>=1&&x.ints[0]<=10);
                seen.add(x.ints[0]);
            }
            assertEquals(9,seen.size());
        }
        var x=op("zscore",leaf("trans2"));var y=op("zscore",leaf("trans2"));
        for(String name:new String[]{"min","max"})assertSame(x,SourceBindingR24.join(name,x,y));
        for(String name:new String[]{"add","sub","mul"})assertNotEquals(x,SourceBindingR24.join(name,x,y));
    }
    @Test public void targetBindingMatchesTheScoringEngineAcrossGapsAndLateLabels(){
        int n=453;
        var d=RankSurfaceR24Test.data(n,93,282,11,-1,false);
        try(var cache=new FeatureCacheR27(d)){
            for(int p=1;p<=10;p++)
                assertArrayEquals(cache.leaf("trans1",p,0,0),cache.leaf("crosscond",p,p,0),0.);
        }
        for(String name:new String[]{RankSurfaceR24.JOINT,AllocationPolicyR24.CYCLE,HankelScreenR24.PATH}){
            var original=op(name,leaf("crosscond",1),leaf("gap",1));
            var equivalent=op(name,leaf("trans1"),leaf("gap",1));
            var a=HankelStreamR24Test.replay(original,d,n,RankSurfaceR24.Cut.FULL,null);
            var b=HankelStreamR24Test.replay(equivalent,d,n,RankSurfaceR24.Cut.FULL,null);
            assertArrayEquals(name,a,b,0.);
            assertTrue(name,Arrays.stream(a).anyMatch(Double::isFinite));
        }
    }
}
