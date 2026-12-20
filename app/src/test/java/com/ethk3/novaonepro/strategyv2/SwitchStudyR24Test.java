package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SwitchStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;

@SuppressWarnings("unchecked")
public final class SwitchStudyR24Test {
    // Synthetic intervention, isolated from every immutable development
    // archive. Exactly one of two conditional transition matrices is
    // informative at a time. The code under test is given neither law.
    static ReplayDatasetR27 planted(int other,boolean switching,int stop,int seed){
        var d=ReplayDatasetR27.synthetic(6400,seed,null);
        var rng=new StatsR27.SplitMix(seed+17021);
        int[][] rows=new int[d.size()][];
        for(int i=0;i<d.size();i++){
            int[] row=rows[i]=d.draws[i].clone();
            if(i==0||i>=stop)continue;
            boolean a=switching?(i&1)==0:rng.chance(.5);
            int source=rows[i-1][a?1:other-1]-1;
            int value=1+(source+(a?0:4)+rng.nextInt(3))%10;
            for(int j=0;j<10;j++)if(row[j]==value){
                row[j]=row[0];row[0]=value;break;
            }
        }
        return d.withDraws(rows);
    }
    static EvolutionLoopR27.Member seed(int pos){
        var item=new EvolutionLoopR27.Member();
        item.spec=new PolicySpecR27(leaf("crosscond",pos),1,PolicySpecR27.Rule.ALWAYS,0,0,
                1,true,0,0,IdeaFamilyR27.meta("I03","GENERATE",0,42,"test matrix"));
        item.island="I03";return item;
    }
    static CreationBudgetR31 budget(){return new CreationBudgetR31(29,1L<<40,1L<<32);}
    @Test public void recoversUnspecifiedComponentAndCanActuallyClearAllThreeComparisons(){
        int wins=0;
        for(int other:new int[]{3,7,10}){
            var d=planted(other,true,6400,2193);
            try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                var pool=Collections.singletonList(seed(2));var paid=budget();
                Map<String,Object> stats=new LinkedHashMap<>();
                var s=propose(c,pool,1,6,paid,stats);
                assertNotNull(""+read(stats,KEY),s);
                assertEquals(leaf("crosscond",other).toString(),s.ast.kids[1].toString());
                assertTrue(admitted(reopened(stats),pool,s,c,1,6,paid));
                assertEquals(cost(c,pool.get(0).spec),paid.spentThisGeneration());
                var p=record(c,s);
                measure(stats,Collections.singletonList(p),c);
                var cold=reopened(stats);
                p.trace=null;
                String result=inspect(cold,pool,p,c,1,6,paid);
                var study=read(cold,PAIR);
                assertEquals(false,study.get("formal"));
                assertEquals(3,((List<?>)study.get("controls")).size());
                System.out.println("TEST_SWITCH "+other+" "+result+" "+JsonR27.write(study.get("full")));
                if(result==null){
                    wins++;
                    var touched=reopened(cold);
                    read(touched,PAIR).put("controls",Collections.emptyList());
                    assertThrows(IllegalStateException.class,()->inspect(touched,pool,p,c,1,6,paid));
                    var survivor=seed(2);survivor.spec=s;
                    finish(cold,Collections.singletonList(survivor),c,1);
                    assertEquals(true,read(cold,NEXT).get("survived"));
                    assertNotNull(carry(reopened(cold),c,2));
                }
            }
        }
        assertTrue("earned development gain",wins>=2);
    }
}
