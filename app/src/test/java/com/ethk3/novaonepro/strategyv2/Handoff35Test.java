package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class Handoff35Test {
    static final class History extends R27BirthGateTest.Recorder{
        final List<Map<String,Object>> rows=new ArrayList<>();
        @Override @SuppressWarnings("unchecked") public void generation(Map<String,Object> g){
            rows.add((Map<String,Object>)JsonR27.parse(JsonR27.write(g)));
        }
    }
    static History run(){
        var history=new History();
        var d=ReplayDatasetR27.synthetic(1400,42,null);
        try(var f=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,history,()->0L)){
            var a=AllAttempts35Test.add(loop,1);var b=AllAttempts35Test.add(loop,2);
            a.sig=new int[]{1,2};b.sig=new int[]{1,2};b.island="I02";
            loop.champion=a.spec;loop.championTau=a.tau;
            for(int g=0;g<3;g++){
                loop.generation=g;loop.step=1;loop.step();
                if(g==1){
                    loop.previousChampion=a.spec;loop.previousTau=a.tau;
                    loop.champion=b.spec;loop.championTau=b.tau;
                }
                if(g==2)b.sig=new int[]{3,4};
                loop.stepHoldout();assertNull(loop.pendingConfirmation);
                loop.stepRecord();
            }
        }
        return history;
    }
    @Test public void noHoldoutCannotIssueFakeOrDuplicateSuccession(){
        var h=run();
        assertEquals(0,h.events.stream().filter(e->e.contains("CHAMPION_FROZEN_FOR_CONFIRMATION")).count());
        assertFalse(h.rows.get(0).containsKey("pairedImprovementReceiptR31"));
        assertTrue(h.rows.get(1).containsKey("pairedImprovementReceiptR31"));
        assertFalse(h.rows.get(2).containsKey("pairedImprovementReceiptR31"));
    }
    @Test public void eachSerializedGenerationContainsItsOwnSimilarity(){
        var h=run();
        assertEquals(3,h.rows.size());
        assertEquals(1.,h.rows.get(0).get("islandChampionSimilarity"));
        assertEquals(1.,h.rows.get(1).get("islandChampionSimilarity"));
        assertEquals(0.,h.rows.get(2).get("islandChampionSimilarity"));
    }
}
