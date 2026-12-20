package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24Test.planted;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.BondStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.BondStudyR24Test.paid;

public class OrbitStudyR24Test {
    @Test public void designThenColdReconstructAndCheckEveryArm(){
        var d=planted(5000);
        for(String channel:Arrays.asList(KERNEL,TRANSPORT)){
            try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var stats=new LinkedHashMap<String,Object>();
                long charge=cost(c,channel);
                var low=new CreationBudgetR31(83,charge,charge-1);
                assertNull(propose(c,1,6,channel,low,stats));assertEquals(0,low.spentThisGeneration());
                assertEquals("BUDGET_WAIT",read(stats,KEY+channel).get("state"));
                var budget=paid();var s=propose(c,1,6,channel,budget,stats);
                var plan=read(stats,KEY+channel);
                System.out.println("R24_SYNTHETIC_ASSIGNMENT "+channel+" "+plan.get("periods")+" "+plan.get("choice")+" "+plan.get("state"));
                assertNotNull(String.valueOf(plan.get("state")),s);
                if(TRANSPORT.equals(channel))assertArrayEquals(new int[]{pair(1,2),25},s.ast.ints);
                assertEquals(charge,budget.spentThisGeneration());
                assertTrue(((List<?>)plan.get("comparisons")).size()<=OrbitFitR24.MAX_WORDS);
                assertTrue(((List<?>)plan.get("distances")).size()<=OrbitFitR24.MAX_SCALES);
                assertEquals(3,((List<?>)plan.get("held")).size());
                assertTrue(admitted(reopened(stats),s,c,1,6,budget));
                assertFalse(admitted(stats,s,c,1,6,low));
                var broken=reopened(stats);read(broken,KEY+channel).put("periods",Arrays.asList(1,1));
                assertFalse(admitted(broken,s,c,1,6,budget));
                var p=record(c,s);assertTrue(p.trace.changedTrainingStepsR24>0);
                var direct=orbit(c,s,c.split.selectTo,OrbitMemoryR24.Cut.FULL,null);
                assertArrayEquals(p.trace.act,direct.act);assertArrayEquals(p.trace.k3,direct.k3);
                assertArrayEquals(p.trace.pActual,direct.pActual,0);
                measure(stats,Collections.singletonList(p),c);
                var decision=read(stats,PAIR+channel);
                assertEquals(false,decision.get("formal"));
                var controls=(List<?>)decision.get("controls");
                assertEquals(8,controls.size());
                var names=new HashSet<>();
                for(Object item:controls)assertTrue(names.add(((Map<?,?>)item).get("arm")));
                assertTrue(names.contains("ORDER_TWO")&&names.contains("TARGET_ONLY"));
                assertEquals(decision.get("passed"),inspect(reopened(stats),p,c,1,6,budget)==null);
                finish(stats,Collections.emptyList(),c,1);
                var history=carry(reopened(stats),c,2);assertNotNull(history);
                var later=new LinkedHashMap<String,Object>();
                int old=(int)plan.get("path");
                var cuts=ArrivalStudyR24.cuts(d,c.split.trainFrom,c.split.trainTo);
                var different=OrbitFitR24.select(c,11,channel,s.position,old,0,cuts,later);
                assertNotEquals(old,later.get("path"));
                if(different!=null)assertNotEquals(s.policyHash(),different.policyHash());
                var next=new LinkedHashMap<String,Object>();
                next.put(PREVIOUS,history);
                var second=propose(c,2,6,channel,paid(),next);
                var resumed=read(next,KEY+channel);
                assertEquals(Arrays.asList(old),resumed.get("blockedAssignments"));
                assertNotEquals(old,resumed.get("path"));
                if(second!=null)assertNotEquals(s.ast,second.ast);
                read(stats,KEY+channel).put("formal",true);
                assertThrows(IllegalStateException.class,()->carry(stats,c,2));
            }
        }
    }
    @Test public void cannotLearnFromAnswersThatArrivedAfterDesign(){
        var a=ReceiptMatrixR24Test.mixed(4900,891,-1,722);
        var b=ReceiptMatrixR24Test.mixed(4900,891,SplitR27.of(a,null).trainTo+1,722);
        for(String kind:Arrays.asList(KERNEL,TRANSPORT)){
            List<String> evidence=new ArrayList<>();
            for(var d:Arrays.asList(a,b)){
                var stats=new LinkedHashMap<String,Object>();
                try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                    var s=propose(c,2,6,kind,paid(),stats);
                    var plan=read(stats,KEY+kind);
                    plan.remove("clock");assertTrue(plan.containsKey("comparisons"));
                    evidence.add(JsonR27.write(plan)+(s==null?"":s.fullJson()));
                }
            }
            assertEquals(evidence.get(0),evidence.get(1));
        }
    }
    @Test public void recoverDistantAndReverseRelationsWithoutTryingForecastRates(){
        List<String> misses=new ArrayList<>();
        for(int[] pattern:new int[][]{{4,-16},{-8,2},{-3,5},{7,11}}){
            var data=OrbitMemoryR24Test.planted(5000,pattern[0],pattern[1],7804L);
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                int a=Math.abs(pattern[0]),b=Math.abs(pattern[1]);
                int periods=pair(Math.min(a,b),Math.max(a,b));
                int word=PermutationWordR24.append((a<b?1:3)+(pattern[0]<0?1:0),(a<b?3:1)+(pattern[1]<0?1:0));
                var m=new LinkedHashMap<String,Object>();
                var slices=ArrivalStudyR24.cuts(data,c.split.trainFrom,c.split.trainTo);
                var s=OrbitFitR24.select(c,2,TRANSPORT,7,0,0,slices,m);
                var tag=Arrays.toString(pattern)+" "+m.get("leading")+" "+m.get("choice");
                System.out.println("R24_HIDDEN_COORDINATES "+tag);
                if(s==null||!Arrays.equals(new int[]{periods,word},s.ast.ints))misses.add(tag);
            }
        }
        assertEquals(Collections.emptyList(),misses);
    }
    @Test public void allReachableDistancesAreScheduledAndNoTinyHistoryCanFakeSupport(){
        var union=new HashSet<Integer>();
        for(int gen=1;gen<=128;gen++){
            var codes=OrbitFitR24.resolution(gen,576,3000);
            for(int i=1;i<=24;i++)assertTrue(codes.contains(i));
            assertTrue(codes.size()<=OrbitFitR24.MAX_SCALES);
            union.addAll(codes);
        }
        assertEquals(255,union.size());
        assertFalse(OrbitFitR24.validKey(KERNEL,-3));
        assertFalse(OrbitFitR24.validKey(TRANSPORT,OrbitFitR24.key(pair(1,3),0)));
    }
}
