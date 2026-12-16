package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.CancellationException;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Deterministic research controls. A different formula does not by itself earn a second seat. */
public final class ObserverTrajectoryR24Test {
    private static EvolutionLoopR27.Member evaluate(EvolutionLoopR27 loop,Node formula,int position){
        EvolutionLoopR27.Member m=new EvolutionLoopR27.Member();
        m.spec=new PolicySpecR27(formula,position,PolicySpecR27.Rule.ALWAYS,0,0,1,false,0,0,
                IdeaFamilyR27.meta("I01","TEST",0,30,"probe"));
        m.tau=1;m.island=EvolutionLoopR27.island(m.spec);
        loop.refresh(m);loop.population.add(m);
        return m;
    }
    private static Map<String,String> registered(int n){
        Map<String,String> result=new LinkedHashMap<>();
        for(int i=0;i<n;i++)result.put("registered"+i,"protected"+i);
        return result;
    }

    @Test public void immutablePublicationQueueSkipsAliasesAndRespectsEveryReservation(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(5000,7731L,null);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvolutionLoopR27 loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,()->111L)){
            Node f=leaf("freq",2,32);
            var first=evaluate(loop,f,2);
            var alias=evaluate(loop,op("mul",constant(2),f),2);
            var distinct=evaluate(loop,f,3);
            var x=new PolicyContrastR24(first.trace,loop.context());
            var y=new PolicyContrastR24(alias.trace,loop.context());
            assertTrue(x.actions>0);assertNotEquals(first.hash(),alias.hash());
            assertEquals(x.actionsHash,y.actionsHash);
            assertNotNull(first.selectActionsR24);
            assertEquals(first.selectActionsR24,alias.selectActionsR24);
            assertNotEquals(first.selectActionsR24,distinct.selectActionsR24);
            Map<String,Object> audit=ObserverTrajectoryR24.census(loop.population);
            assertEquals(2,audit.get("distinctTracks"));assertEquals(1,audit.get("repeatedTracks"));
            assertEquals(0,audit.get("unmeasured"));
            first.u=3;alias.u=2;distinct.u=1;
            String a=RuntimeR27.observerId(first.hash()),b=RuntimeR27.observerId(alias.hash()),
                    c=RuntimeR27.observerId(distinct.hash());
            var reference=RuntimeR27.explorationR30(loop.population,registered(22));
            assertEquals(List.of(a,c),new ArrayList<>(reference.keySet()));
            RuntimeCoordinatorR26.Claim claim=new RuntimeCoordinatorR26.Claim("r27-evolution","unit",11,0);
            var frozen=ObserverPublicationStoreR31.freeze(loop,claim,()->false);
            try(frozen){
                Collections.reverse(loop.population);alias.u=5;
                alias.selectActionsR24="nextGeneration";
                var chosen=frozen.allocate(registered(19),2,1,()->false);
                assertEquals(List.of(a,c),chosen.ids);
                assertEquals(1,chosen.grouping.get("sameTrajectory"));
                assertEquals(2,chosen.grouping.get("capacity"));
                assertEquals(0,chosen.grouping.get("unmeasured"));
                assertThrows(UnsupportedOperationException.class,()->chosen.ids.add(b));
                assertEquals(List.of(a),frozen.allocate(registered(20),2,1,()->false).ids);
                assertTrue(frozen.allocate(registered(21),2,1,()->false).ids.isEmpty());
                assertEquals(List.of(b,c),frozen.allocate(Map.of("protected",first.hash()),0,0,()->false).ids);
                assertEquals(List.of(b,c),frozen.allocate(Map.of(a,"anotherBase"),0,0,()->false).ids);
                assertThrows(CancellationException.class,()->frozen.allocate(Map.of(),0,0,()->true));
                assertThrows(IllegalArgumentException.class,()->frozen.allocate(Map.of(),-1,1,()->false));
                try(var next=ObserverPublicationStoreR31.freeze(loop,claim,()->false)){
                    assertNotEquals(frozen.rankHash,next.rankHash);
                    assertEquals(List.of(b,a,c),next.allocate(Map.of(),0,0,()->false).ids);
                }
            }
            assertThrows(CancellationException.class,()->frozen.allocate(Map.of(),0,0,()->false));
        }
    }

    @Test public void digestUsesEverySelectChoiceButNoOutcomeAndNoFutureRow(){
        var data=ReplayDatasetR27.synthetic(5000,216L,null);
        try(var cache=new FeatureCacheR27(data);
            var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,()->120L)){
            var m=evaluate(loop,leaf("freq",2,32),2);
            var ctx=loop.context();var t=m.trace;
            String original=m.selectActionsR24;
            int i=ctx.split.selectFrom;
            while(i<ctx.split.selectTo&&(t.skipped[i]||!t.act[i]))i++;
            assertTrue(i<ctx.split.selectTo);
            t.hit[i]^=1;t.u[i]+=11;
            data.ordinals[ctx.split.holdoutFrom]+=2000;
            assertEquals(original,ObserverTrajectoryR24.signature(m,ctx));
            long ordinal=data.ordinals[i];data.ordinals[i]++;
            assertNotEquals(original,ObserverTrajectoryR24.signature(m,ctx));data.ordinals[i]=ordinal;
            int a=t.k3[i*3],b=t.k3[i*3+1],c=t.k3[i*3+2];
            t.k3[i*3]=b;t.k3[i*3+1]=a;
            assertEquals(original,ObserverTrajectoryR24.signature(m,ctx));
            t.k3[i*3]=a;
            assertThrows(IllegalArgumentException.class,()->ObserverTrajectoryR24.signature(m,ctx));
            int replacement=0;while(replacement==a||replacement==b||replacement==c)replacement++;
            t.k3[i*3]=replacement;
            assertNotEquals(original,ObserverTrajectoryR24.signature(m,ctx));
            t.act[i]=false;
            String abstained=ObserverTrajectoryR24.signature(m,ctx);assertNotEquals(original,abstained);
            t.skipped[i]=true;
            assertNotEquals(abstained,ObserverTrajectoryR24.signature(m,ctx));
            Arrays.fill(t.skipped,true);assertNull(ObserverTrajectoryR24.signature(m,ctx));
            m.tau=0.88;
            assertThrows(IllegalArgumentException.class,()->ObserverTrajectoryR24.signature(m,ctx));
        }
    }

    @Test public void restorationAndHistoryRebindRemeasureTheProgram(){
        var cfg=new EvolutionLoopR27.Config();
        try(var cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(5000,219L,null));
            var next=new FeatureCacheR27(ReplayDatasetR27.synthetic(5000,771L,null));
            var loop=new EvolutionLoopR27(cfg,cache,null,()->101L)){
            String key=evaluate(loop,leaf("freq",2,32),2).selectActionsR24;
            assertNotNull(key);
            String saved=loop.snapshot();
            try(var reopened=EvolutionLoopR27.restore(saved,cfg,cache,null,()->111L)){
                var member=reopened.population.get(0);
                assertEquals(key,member.selectActionsR24);
                reopened.rebind(next);
                assertNotEquals(key,member.selectActionsR24);
                assertEquals(member.selectActionsR24,ObserverTrajectoryR24.signature(member,reopened.context()));
            }
        }
    }

    @Test public void ineligibleRowDoesNotConsumeAnActionAndUnknownDoesNotImplyEquality(){
        var seats=new ObserverTrajectoryR24.Seats(registered(20),1,0);
        assertFalse(seats.take("bad","bad",Double.NaN,"A"));
        assertFalse(seats.take("bad","bad",Double.POSITIVE_INFINITY,"A"));
        assertTrue(seats.take("active","one",1,"A"));
        assertFalse(seats.take("active","two",1,"B"));
        assertFalse(seats.take("alias","two",1,"A"));
        assertTrue(seats.take("uncertain1","different",1,null));
        assertTrue(seats.take("uncertain2","other",1,null));
        assertTrue(seats.full());assertFalse(seats.take("x","fifth",1,"B"));
        assertEquals(2,seats.report().get("unmeasured"));
        assertEquals(1,seats.report().get("sameTrajectory"));
    }
}
