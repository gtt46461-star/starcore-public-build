package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.TrajectoryTreeR24Test.relational;

public final class TrajectoryStudyR24Test {
    @Test public void fitCreatesActualDifferentPathsAndRereadsTheFiveContrasts(){
        Set<String> choices=new HashSet<>();
        for(boolean encounter:new boolean[]{false,true}){
            var d=relational(5000,3381,encounter,5500);
            try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var stats=new LinkedHashMap<String,Object>();
                long n=cost(c);var low=new CreationBudgetR31(1,n-1,n-1);
                assertNull(propose(c,1,6,low,stats));assertEquals(0,low.spentThisGeneration());
                assertEquals("BUDGET_WAIT",read(stats,KEY).get("state"));
                var b=RetiredQuestionR24Test.budget();
                var s=propose(c,1,6,b,stats);assertNotNull(String.valueOf(stats.get(KEY)),s);
                choices.add(s.ast.op);
                var plan=read(stats,KEY);
                System.out.println("TRAIL_INDUCED "+encounter+" "+s.ast+" "+plan.get("trainGain")+" "+plan.get("trainRank"));
                assertTrue(tracks(s));assertEquals(n,b.spentThisGeneration());
                assertTrue(((Number)((Map<?,?>)plan.get("growth")).get("freshComparisons")).longValue()>0);
                assertEquals(40,((List<?>)plan.get("firstSteps")).size());
                assertTrue(((List<?>)plan.get("trials")).size()<=TrajectoryInductionR24.MAX_TRIALS);
                assertTrue(admitted(reopened(stats),s,c,1,6,b));
                assertEquals(n,b.spentThisGeneration());assertFalse(admitted(stats,s,c,1,6,low));
                var fake=reopened(stats);read(fake,KEY).put("trainRank",100.);
                assertFalse(admitted(fake,s,c,1,6,b));
                var p=record(c,s);assertTrue(p.trace.changedTrainingStepsR24>0);
                var cold=TrajectoryInductionR24.trace(c,s,c.split.trainFrom,c.split.selectTo,TrajectoryTreeR24.Cut.FULL);
                assertArrayEquals(p.trace.k3,cold.k3);assertArrayEquals(p.trace.act,cold.act);
                assertArrayEquals(p.trace.pActual,cold.pActual,0);
                measure(stats,Collections.singletonList(p),c);
                var result=read(stats,PAIR);
                assertEquals(false,result.get("formal"));assertEquals(5,((List<?>)result.get("controls")).size());
                boolean ready=Boolean.TRUE.equals(result.get("passed"));
                assertEquals(ready,inspect(reopened(stats),p,c,1,6,b)==null);
                var wrong=reopened(stats);read(wrong,PAIR).put("passed",true);
                read(wrong,PAIR).put("scope","BORROWED");
                assertThrows(IllegalStateException.class,()->inspect(wrong,p,c,1,6,b));
                finish(stats,Collections.emptyList(),c,1);
                var memory=carry(reopened(stats),c,2);
                var front=new Frontier(memory,c,2);
                assertEquals(1,Long.bitCount(front.avoided[0]));
                assertEquals(0,front.extend[0]);
                read(stats,NEXT).put("retainedChoice",true);
                assertThrows(IllegalStateException.class,()->carry(stats,c,2));
            }
        }
        assertEquals(2,choices.size());
    }
    @Test public void noLateAnswerCanChangeTheInducedStructure(){
        var a=ReceiptMatrixR24Test.mixed(4200,240, -1,7164);
        int limit=SplitR27.of(a,null).trainTo;
        var b=ReceiptMatrixR24Test.mixed(4200,240,limit+30,7164);
        List<String> programs=new ArrayList<>();
        for(var rows:Arrays.asList(a,b)){
            try(var f=new FeatureCacheR27(rows);var c=new EvalContextR27(f,SplitR27.of(rows,null),null)){
                Map<String,Object> stats=new LinkedHashMap<>();
                var x=propose(c,1,6,RetiredQuestionR24Test.budget(),stats);
                assertNotNull(String.valueOf(stats.get(KEY)),x);
                programs.add(x.fullJson());
                read(stats,KEY).remove("dataset");
                programs.add(JsonR27.write(read(stats,KEY)));
            }
        }
        assertEquals(programs.get(0),programs.get(2));assertEquals(programs.get(1),programs.get(3));
    }
    @Test public void expiryIsPerRelationAndPerTarget(){
        var f=new Frontier(null,null,1);
        for(int key:new int[]{1,81}){
            for(int a=0;a<10;a++)for(int dir=0;dir<2;dir++){
                f.update(3,(key+8*a+dir)<<16|25+dir,false);
                for(int j=0;j<10;j++)if(j!=3)assertEquals(0,f.avoided[j]);
            }
            assertEquals(0,f.avoided[3]);
        }
        f.update(3,1<<16|25,true);assertEquals(1<<16|25,f.extend[3]);
        f.update(3,2<<16|26,false);assertEquals(1<<16|25,f.extend[3]);
        f.update(3,1<<16|25,false);assertEquals(0,f.extend[3]);
        assertThrows(IllegalStateException.class,()->f.update(3,1<<16|25,false));
    }
}
