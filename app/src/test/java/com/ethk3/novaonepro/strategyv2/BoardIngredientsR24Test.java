package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public class BoardIngredientsR24Test {
    static BoardIngredientsR24 train(ReplayDatasetR27 d,String... kinds){
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            return BoardIngredientsR24.learn(c,kinds,4);
        }
    }
    @Test public void tenthTargetUsesSeventhSourceAndForbidsSuperficialOnly(){
        long start=System.nanoTime();
        var d=BoardFieldR24Test.moving(4000,4000,9,9,6);
        var m=train(d,MutationOpsR27.ALL_KINDS);
        assertEquals(10,m.selected.get("cross").length);
        var x=m.selected.get("cross")[9];
        assertTrue(x.credit()>0.);assertEquals(10,x.target);
        assertEquals(leaf("cross",7,1),x.atom);assertTrue(x.estimate()>0.);
        assertTrue(m.end>1500);
        System.out.println("CONTROLLED_INGREDIENTS train="+m.end+" kinds="+m.selected.size()+
                " ms="+(System.nanoTime()-start)/1000000);
        var ic=new IdeaFamilyR27.Context();ic.leafWeight=new HashMap<>();
        m.focus(ic,10);
        assertTrue(ic.leafWeight.get("cross")>1.);
        var rng=new StatsR27.SplitMix(7272);
        var n=m.compose(MutationOpsR27.ALL_KINDS,10,rng,ic);
        assertNull(rangeAndCausality(n));
        assertTrue(nodes(n).contains(m.lead[9].atom));
        assertTrue(DerivedAtomR27.leakFree(n,d,10,new int[]{188,1206},377));
        try{m.compose(new String[]{"bigsmall","oddeven"},10,rng,ic);fail();}
        catch(IllegalArgumentException ok){assertEquals("INGREDIENT_NO_STRUCTURAL_SOURCE",ok.getMessage());}
    }
    @Test public void laterTrainReversalVetoesADonorButSelectNeverChangesItsAddress(){
        int n=5600;
        var base=BoardFieldR24Test.moving(n,n,8,8,2);
        var m=train(base,"cross","trans1");
        assertEquals(leaf("cross",3,1),m.selected.get("cross")[8].atom);
        assertTrue(m.selected.get("cross")[8].credit()>0.);
        assertTrue(m.late>1500);
        var changed=BoardFieldR24Test.moving(n,m.late,8,1,2);
        var veto=train(changed,"cross","trans1");
        var old=veto.selected.get("cross")[8];
        assertEquals(m.selected.get("cross")[8].atom,old.atom);
        assertTrue(old.lower(1)>0.);assertTrue(old.lower(2)<0.);assertEquals(0.,old.credit(),0.);
        var future=BoardFieldR24Test.moving(n,m.end,8,1,2);
        assertEquals(m.seal,train(future,"cross","trans1").seal);
        assertNotEquals(m.seal,veto.seal);
    }
    @Test public void changingDatasetAtSameGenerationCannotReuseOrSuppressANewPublication(){
        var owner=new ActiveIngredientsR24();
        var n=op("zscore",leaf("trans1"));
        var v=op("zscore",leaf("trans2"));
        owner.publish("A","original",List.of(n,n));owner.completed("A",3);owner.append("A",v);
        assertTrue(owner.built("A",3));assertFalse(owner.built("B",3));
        assertEquals(List.of(n,v),owner.forDataset("A"));
        assertTrue(owner.forDataset("B").isEmpty());
        owner.publish("A","original",List.of(n));assertTrue(owner.built("A",3));
        owner.publish("A","replacement",List.of());
        assertFalse(owner.built("A",3));assertEquals(List.of(v),owner.forDataset("A"));
        owner.publish("B","new",List.of(n));
        assertTrue(owner.forDataset("A").isEmpty());assertEquals(List.of(n),owner.forDataset("B"));
        owner.completed("B",3);assertTrue(owner.built("B",3));
    }
    @Test public void grammarReusesLongerValidatedComponentsWithoutBypassingDepthOrEmbeddingABoard(){
        var n=op("add",op("zscore",op("neg",leaf("trans1"))),op("zscore",leaf("cross",4,2)));
        assertTrue(n.size()>5);
        var ctx=new IdeaFamilyR27.Context();ctx.derivedLeaves=List.of(n);
        var d=BoardFieldR24Test.moving(1230,742,8,3,1);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            assertTrue(DerivedAtomR27.fieldLeakFree(n,c));
            var board=leaf(BoardProgramR24.TRANSPORT,0,0);
            assertFalse(DerivedAtomR27.fieldLeakFree(board,c));
            var rng=new StatsR27.SplitMix(7878);
            long key=0;
            for(int i=0;i<1000;i++){
                long start=rng.state;
                if(rng.nextDouble()<.1){key=start;break;}
            }
            assertTrue(key!=0);
            String[] choices={"repeat"};
            assertEquals(n,IdeaFamilyR27.Grow.tree(choices,2,1,true,ctx,new StatsR27.SplitMix(key)));
            ctx.maxDepth=3;
            assertNotEquals(n,IdeaFamilyR27.Grow.tree(choices,2,1,true,ctx,new StatsR27.SplitMix(key)));
            ctx.maxDepth=6;ctx.derivedLeaves=List.of(board);
            assertNotEquals(board,IdeaFamilyR27.Grow.tree(choices,2,1,true,ctx,new StatsR27.SplitMix(key)));
        }
    }
    @Test public void balancedExplorationDoesNotPinOnePositionOrPromoteWeakRows(){
        var d=ReplayDatasetR27.synthetic(1200,7721,null);
        var m=train(d,"trans1","trans2");
        Set<Integer> used=new HashSet<>();
        for(int i=0;i<32;i++)used.add(m.next());
        assertEquals(10,used.size());
        var e=new BoardIngredientsR24.Effect(1,leaf("cross",2,1));
        for(int i=0;i<50;i++){e.add(0,1.);e.add(1,1.);}
        assertEquals(0.,e.credit(),0.);
        for(int i=0;i<24;i++)e.add(2,1.);
        assertTrue(e.credit()>0.);
    }
}
