package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BudgetUseR35.*;

public final class BudgetUse35Test {
    static Draw select(String picked,String producer,boolean source,boolean allocation,boolean strict){
        var stats=new LinkedHashMap<String,Object>();
        var routes=new GeneratorRoutesR35(0);
        if(picked!=null){
            var child=producer==null?null:new PolicySpecR27(PolicyAstR27.leaf("repeat"),1,PolicySpecR27.Rule.ALWAYS,
                    0,.35,1,false,0,0,IdeaFamilyR27.meta("I01",producer,2,1,"controlled"));
            routes.offer("MUTATION",picked,child);
        }
        routes.publish(stats,"d",2);
        return draw(OP,stats,source,allocation,strict);
    }
    @Test public void aDrawAloneDoesNotEstablishUse(){
        assertEquals("SOURCE_CHANGED",select("M_CONST","M_CONST",false,true,false).state);
        assertEquals("SUPERSEDED",select("M_CONST","M_CONST",true,false,false).state);
        assertEquals("NO_CALLS",select(null,null,true,true,false).state);
        assertEquals("EMPTY_OUTPUT",select("M_CONST",null,true,true,true).state);
        assertEquals("OTHER_PRODUCER",select("M_PRUNE","M_CONST",true,true,true).state);
        assertEquals("UNCONFIRMED_INVOCATION",select("M_CONST","M_CONST",true,true,false).state);
        var accepted=select("M_WINDOW","M_WINDOW",true,true,true);
        assertEquals("OUTPUT",accepted.state);assertEquals(0,accepted.used);
        assertEquals(1,accepted.seats.size());assertEquals(0,accepted.first);
    }
    @Test public void noProfitWithoutMatchedTrainingAndCommonWindows(){
        var draw=select("M_WINDOW","M_WINDOW",true,true,true);
        var trial=new LinkedHashMap<String,Object>();
        trial.put("attempt",0L);trial.put("child","p");trial.put("gate","BORN");
        var trials=Collections.singletonList((Map<String,Object>)trial);
        var report=new LinkedHashMap<String,Object>();
        var grant=new HashMap<String,String>();
        assertEquals("NO_TRAINING",close(draw,trials,grant,report));
        trial.put("units",40);
        assertEquals("UNRESOLVED_GRANT",close(draw,trials,grant,report));
        grant.put("p","MIXED");
        assertEquals("MIXED_GRANT",close(draw,trials,grant,report));
        grant.put("p","REPLAY");
        assertEquals("NO_COMMON_WINDOW",close(draw,trials,grant,report));
        assertNull(((List<?>)((List<?>)report.get("results")).get(0)).get(5));
        trial.put("result",DevelopmentPairsR35.COMPLETE);trial.put("mean",-.03);
        assertEquals("PAIRED",close(draw,trials,grant,report));
        assertEquals(-.03,((List<?>)((List<?>)report.get("results")).get(0)).get(5));
        trial.put("attempt",1L);
        assertThrows(IllegalStateException.class,()->close(draw,trials,grant,report));
    }
    @Test public void oneExpertDrawWithTwoProposalsIsStillOneCall(){
        var routes=new GeneratorRoutesR35(0);
        routes.offer("EXPERT","E01/1",null);routes.offer("EXPERT","E01/1",null);
        routes.offer("EXPERT","E01/2",null);routes.reserve("FAMILY","I01",null);
        var stats=new LinkedHashMap<String,Object>();routes.publish(stats,"d",2);
        assertEquals(2,draw(EXPERT,stats,true,true,true).calls);
        assertEquals(1,draw(FAMILY,stats,true,true,true).calls);
        assertEquals(0,draw(OP,stats,true,true,true).calls);
    }
}
