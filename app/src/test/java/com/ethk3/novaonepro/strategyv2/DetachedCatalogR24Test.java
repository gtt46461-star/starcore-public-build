package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

public final class DetachedCatalogR24Test {
    private static final String KEY="detachedBirthProgramsR24";
    private static EvolutionLoopR27.Config config(){
        EvolutionLoopR27.Config c=new EvolutionLoopR27.Config();
        c.births=0;c.nullControl=false;c.i00PerGeneration=0;
        return c;
    }
    private static PolicySpecR27 program(int a,int b){
        return new PolicySpecR27(op("add",op("zscore",leaf("freq",a,32)),op("zscore",leaf("freq",b,32))),
                1,PolicySpecR27.Rule.ALWAYS,0,0,1,false,0,0,
                new PolicySpecR27.Meta("I01","GENERATE",Collections.emptyList(),0,4,"program catalog"));
    }
    @Test public void remembersRetiredAndReorderedProgramsButAllowsDifferentPrograms(){
        ReplayDatasetR27 data=ReplayDatasetR27.synthetic(1800,322,new int[]{601});
        PolicySpecR27 first=program(1,2),alias=program(2,1),other=program(5,6);
        assertNotEquals(first.policyHash(),alias.policyHash());
        assertEquals(FormulaIdentityR341.programR24(first),FormulaIdentityR341.programR24(alias));
        EvolutionLoopR27.Config cfg=config();
        R27BirthGateTest.Recorder sink=new R27BirthGateTest.Recorder();
        String cursor;
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            loop.step();loop.addPendingForTest(first);loop.step();loop.step();
            assertEquals("BORN",loop.pendingState(first.policyHash()));
            loop.runGeneration();
            cursor=loop.snapshot();
            Map<?,?> programs=(Map<?,?>)((Map<?,?>)JsonR27.parse(cursor)).get(KEY);
            assertEquals(first.policyHash(),programs.get(FormulaIdentityR341.programR24(first)));
        }
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvolutionLoopR27 next=EvolutionLoopR27.restore(cursor,cfg,cache,sink,()->0L)){
            next.step();next.addPendingForTest(alias);next.addPendingForTest(first);next.addPendingForTest(other);
            next.step();next.step();
            assertEquals("DUPLICATE_BEHAVIOR",next.pendingState(first.policyHash()));
            assertEquals("DUPLICATE_BEHAVIOR",next.pendingState(alias.policyHash()));
            assertEquals("BORN",next.pendingState(other.policyHash()));
        }
        assertEquals(1,Collections.frequency(sink.events,"P|"+first.policyHash()+"|BORN"));
        assertFalse(sink.events.contains("P|"+alias.policyHash()+"|BORN"));
    }
    @Test @SuppressWarnings("unchecked") public void oldCursorOpensAndMalformedIdentitiesFailClosed(){
        EvolutionLoopR27.Config cfg=config();
        R27BirthGateTest.Recorder sink=new R27BirthGateTest.Recorder();
        try(FeatureCacheR27 cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(900,71,null));
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            String cursor=loop.snapshot();
            Map<String,Object> record=(Map<String,Object>)JsonR27.parse(cursor);
            assertFalse(record.containsKey(KEY));
            try(EvolutionLoopR27 before=EvolutionLoopR27.restore(cursor,cfg,cache,sink,()->0L)){
                assertEquals(1,before.step);
            }
            String p=program(1,2).policyHash(),q=program(2,4).policyHash();
            Map<String,String> twice=new LinkedHashMap<>();twice.put(p,q);twice.put(q,q);
            for(Object bad:new Object[]{null,"",42L,Collections.singletonList(q),twice,
                    Collections.singletonMap(p,"unknown"),Collections.singletonMap("bad",p)}){
                record.put(KEY,bad);
                try(EvolutionLoopR27 invalid=EvolutionLoopR27.restore(JsonR27.write(record),cfg,cache,sink,()->0L)){
                    fail("malformed catalog");
                }catch(IllegalArgumentException expected){
                    assertTrue(expected.getMessage().startsWith("R24_DETACHED_")||"SHA256_REQUIRED".equals(expected.getMessage()));
                }
            }
        }
    }
    private static final String ACTIONS="detachedBirthActionsR24";

    @Test @SuppressWarnings("unchecked") public void laterGraphsRepeatingRetiredActionsAreRejectedAfterRestart(){
        var cfg=config();
        var sink=new R27BirthGateTest.Recorder();
        var data=ReplayDatasetR27.synthetic(1800,322,new int[]{601});
        var first=program(1,2);var other=program(5,6);
        Map<String,Object> cursor;
        String action;
        try(var cache=new FeatureCacheR27(data);var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            loop.step();loop.addPendingForTest(first);loop.step();loop.step();
            Map<String,String> admitted=(Map<String,String>)((Map<?,?>)JsonR27.parse(loop.snapshot())).get(ACTIONS);
            assertNotNull(admitted);assertEquals(1,Collections.frequency(admitted.values(),first.policyHash()));
            action=admitted.entrySet().stream().filter(e->e.getValue().equals(first.policyHash())).findFirst().get().getKey();
            assertEquals(first.policyHash(),admitted.get(action));
        }
        try(var cache=new FeatureCacheR27(data);var fresh=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            // A prior, now retired, different graph can have identical actions.
            cursor=(Map<String,Object>)JsonR27.parse(fresh.snapshot());
            cursor.put(KEY,Collections.singletonMap(FormulaIdentityR341.programR24(other),other.policyHash()));
            for(String key:new String[]{action,StatsR27.sha256("another-period-set")}){
                cursor.put(ACTIONS,Collections.singletonMap(key,other.policyHash()));
                try(var next=EvolutionLoopR27.restore(JsonR27.write(cursor),cfg,cache,sink,()->0L)){
                    next.step();next.addPendingForTest(first);next.step();next.step();
                    assertEquals(action.equals(key)?"DUPLICATE_BEHAVIOR":"BORN",next.pendingState(first.policyHash()));
                }
            }
        }
        int[] signature={11,13,19};
        assertNotEquals(FormulaCatalogR24.behavior("frame",1,signature),FormulaCatalogR24.behavior("frame",2,signature));
        assertNotEquals(FormulaCatalogR24.behavior("frame",1,signature),FormulaCatalogR24.behavior("new",1,signature));
        assertEquals("",FormulaCatalogR24.behavior("frame",1,new int[0]));
    }

    @Test @SuppressWarnings("unchecked") public void detachedActionsNeedOneAdmittedOwnerPerKey(){
        var cfg=config();var sink=new R27BirthGateTest.Recorder();
        try(var cache=new FeatureCacheR27(ReplayDatasetR27.synthetic(900,71,null));
            var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            var record=(Map<String,Object>)JsonR27.parse(loop.snapshot());
            String p=program(1,2).policyHash(),q=program(2,4).policyHash();
            record.put(ACTIONS,Collections.singletonMap(p,q));
            assertThrows(IllegalArgumentException.class,()->EvolutionLoopR27.restore(JsonR27.write(record),cfg,cache,sink,()->0L));
            record.put(KEY,Collections.singletonMap(p,q));
            Map<String,String> twice=new LinkedHashMap<>();twice.put(p,q);twice.put(q,q);
            for(Object bad:new Object[]{null,"",42L,Collections.singletonList(q),twice,
                    Collections.singletonMap(p,p),Collections.singletonMap("bad",q)}){
                record.put(ACTIONS,bad);
                assertThrows(IllegalArgumentException.class,()->EvolutionLoopR27.restore(JsonR27.write(record),cfg,cache,sink,()->0L));
            }
            record.remove(ACTIONS);
            try(var old=EvolutionLoopR27.restore(JsonR27.write(record),cfg,cache,sink,()->0L)){
                assertTrue(old.snapshot().contains(KEY));assertFalse(old.snapshot().contains(ACTIONS));
            }
        }
    }
}
