package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResidualFeedbackR24.*;

@SuppressWarnings("unchecked")
public final class ResidualFeedbackR24Test {
    static Map<String,Object> stats(EvolutionLoopR27 l){
        return (Map<String,Object>)((Map<?,?>)JsonR27.parse(l.snapshot())).get("genStats");
    }
    static Map<?,?> row(Map<String,Object> s,String k){
        assertTrue(k,s.get(k) instanceof Map);
        return (Map<?,?>)s.get(k);
    }
    @Test public void replayAfterEveryStepRotatesUnprovenShapesWithoutAwardingOrResetting(){
        var cfg=new EvolutionLoopR27.Config();
        cfg.nullControl=false;
        cfg.crossoverShare=cfg.fusionShare=cfg.mutationShare=0;
        var sink=new R27BirthGateTest.Recorder();
        try(FeatureCacheR27 f=new FeatureCacheR27(BranchTrialR24Test.data(false))){
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,f,sink,()->1L);
            try{
                int mask=0,paired=0,moved=0;
                Object previous=null;
                for(int i=0;i<4;i++){
                    long cost=0;
                    for(int step=1;step<=9;step++){
                        String before=loop.snapshot();
                        loop.close();
                        loop=EvolutionLoopR27.restore(before,cfg,f,sink,()->1L);
                        loop.step();
                        if(step==2)cost=loop.creation.spentThisGeneration();
                        if(step==3)assertEquals(cost,loop.creation.spentThisGeneration());
                    }
                    var journal=stats(loop);
                    var study=row(journal,ResidualGrowthR24.KEY);
                    assertEquals(previous,study.get("consumedFeedback"));
                    assertEquals(mask,((Number)study.get("excludedRelations")).intValue());
                    int kind=((Number)study.get("winner")).intValue()%4;
                    assertEquals(0,(1<<kind)&mask);
                    var tested=row(journal,PAIR);
                    assertEquals(Boolean.FALSE,tested.get("formal"));
                    if(tested.get("matched") instanceof Map)paired++;
                    var next=row(journal,NEXT);
                    previous=next.get("digest");
                    assertEquals(study.get("child"),next.get("priorChild"));
                    assertEquals(Boolean.FALSE,next.get("formal"));
                    int now=avoid(next,loop.context(),i+1);
                    if("ROTATE_UNPROVEN_RELATION".equals(next.get("outcome"))){
                        moved++;assertTrue((now&(1<<kind))!=0);
                    }else assertEquals(0,now);
                    mask=now;
                }
                assertTrue(paired>=1);assertTrue(moved>=3);
                Map<String,Object> state=stats(loop);
                assertNotNull(carry(state,loop.context(),loop.generation));
                try(FeatureCacheR27 other=new FeatureCacheR27(BranchTrialR24Test.data(true));
                        EvalContextR27 c=new EvalContextR27(other,SplitR27.of(other.data,null),null)){
                    assertNull(carry(state,c,loop.generation));
                }
                ((Map<String,Object>)state.get(NEXT)).put("avoid",15);
                try{carry(state,loop.context(),loop.generation);fail("changed exploration receipt");}
                catch(IllegalStateException expected){assertEquals("R24_RESIDUAL_RECEIPT_MISMATCH",expected.getMessage());}
            }finally{loop.close();}
        }
    }
}
