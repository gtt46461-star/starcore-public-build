package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Synthetic experiments are for execution and rejection checks only. */
@SuppressWarnings("unchecked")
public class DescriptorChallengeR24Test {
    static final String KEY=DescriptorChallengeR24.KEY;
    static Map<String,Object> obj(Object raw){return (Map<String,Object>)raw;}
    static String hash(Object raw){return StatsR27.sha256(JsonR27.write(raw));}
    static class Sink extends R27BirthGateTest.Recorder{
        final Map<String,String> outcome=new LinkedHashMap<>();
        @Override public void policy(PolicySpecR27 p,String status,String reason,int generation,String source){
            super.policy(p,status,reason,generation,source);
            if(p!=null&&p.meta!=null&&SymbolicInductionR24.OP.equals(p.meta.operator))
                outcome.put(p.policyHash(),status+"/"+reason);
        }
    }
    static ReplayDatasetR27 fixture(int i){
        // These three fixed compositions are positive regression controls
        // from a 5 x 5 x 5 operator grid. They are not prospective results.
        return i<0?SymbolicInductionR24Test.source(2,2352L):
               SubtreeFrontierR24Test.dataset(i/25,i/5%5,i%5,31242L,1);
    }
    static String run(int i){
        ReplayDatasetR27 d=fixture(i);
        Sink sink=new Sink();
        var cfg=BranchScheduleR24Test.config();cfg.nullControl=false;
        try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
            String snapshot;
            try(EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
                loop.sourceCommit=hash("descriptor challenge fixture").substring(0,40);
                loop.gateMaxDepth=6;
                for(int step=0;step<4;step++)loop.step();
                snapshot=loop.snapshot();
            }
            var frame=obj(JsonR27.parse(snapshot));
            var ledger=obj(frame.get(InductionLedgerR24.KEY));
            var trial=obj(ledger.get("trial"));var paired=obj(trial.get("paired"));
            String key=(String)trial.get("candidate");assertNotNull(key);
            var fit=obj(trial.get("fit"));var duel=obj(fit.get(KEY));var arm=obj(duel.get("arm"));
            assertEquals("DEVELOPMENT_GAIN",paired.get("decision"));
            assertEquals(i<0?"SELECT_DESCRIPTOR_VETO":"CLEARED",paired.get(DescriptorChallengeR24.POPULATION));
            assertEquals(true,duel.get("bothImproved"));
            assertTrue(FormulaMechanismR24.hasRelation(PolicyAstR27.parse((String)fit.get("expression"))));
            assertFalse(FormulaMechanismR24.hasRelation(PolicyAstR27.parse((String)arm.get("remaining"))));
            try(EvolutionLoopR27 loop=EvolutionLoopR27.restore(snapshot,cfg,cache,sink,()->0L)){
                assertEquals(5,loop.step);loop.step();assertEquals(6,loop.step);
                assertEquals(i>=0,loop.population.stream().anyMatch(x->key.equals(x.hash())));
                assertEquals(i<0?"RETIRED/R24_INDUCED:SELECT_DESCRIPTOR_VETO":"ACTIVE/SURVIVED_R0_R1_R2",sink.outcome.get(key));
            }
            return (String)trial.get("ideaFamily");
        }
    }
    @Test public void distinctProgramsSurviveReopenAndRealHalving(){
        Set<String> ideas=new HashSet<>();
        for(int i:new int[]{33,56,62})ideas.add(run(i));
        assertFalse(ideas.contains(null));assertTrue(ideas.size()>=2);
    }
    @Test public void internalAblationSuccessCannotOverruleAZeroPairedDifference(){
        run(-1);
    }

    private static void seal(Map<String,Object> state){
        var t=obj(state.get("trial"));Object paired=t.remove("paired");
        t.remove("receipt");t.remove("plan");t.put("plan",hash(t));
        if(paired!=null){
            t.put("paired",paired);t.put("receipt",hash(Arrays.asList(t.get("plan"),paired)));
        }
        state.remove("digest");state.put("digest",hash(state));
    }
    static String study(ReplayDatasetR27 data){
        try(FeatureCacheR27 f=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var costs=SymbolicInductionR24Test.budget();
            var study=new InductionLedgerR24();
            var entry=new EvolutionLoopR27.Pending();
            entry.spec=study.reserve(ctx,0,10,6,costs);
            assertNotNull(entry.spec);entry.state="BORN";entry.tau=ctx.temperature(entry.spec);
            entry.trace=ctx.selectTrace(entry.spec,entry.tau);
            study.measure(ctx,0,List.of(entry),costs,null);
            String saved=JsonR27.write(study.snapshot());
            var reopened=InductionLedgerR24.restore(obj(JsonR27.parse(saved)));
            assertEquals(saved,JsonR27.write(reopened.snapshot()));
            long previous=costs.spentThisGeneration();
            reopened.measure(ctx,0,List.of(entry),costs,null);
            assertEquals(previous,costs.spentThisGeneration());
            return saved;
        }
    }
    @Test public void oneReversedIntervalOrTiedGainBlocksThePopulation(){
        assertFalse(DescriptorChallengeR24.clears(.1,0));
        assertFalse(DescriptorChallengeR24.clears(0,1));
        assertFalse(DescriptorChallengeR24.clears(Double.NaN,1));
        var t=obj(obj(JsonR27.parse(study(SymbolicInductionR24Test.relational(1)))).get("trial"));
        var r=obj(obj(t.get("fit")).get(KEY));
        List<Number> gains=(List<Number>)r.get("incrementNats");
        assertTrue(gains.get(0).doubleValue()>0&&gains.get(1).doubleValue()<0);
        assertEquals(false,r.get("bothImproved"));
        assertEquals("FIT_DESCRIPTOR_VETO",obj(t.get("paired")).get(DescriptorChallengeR24.POPULATION));
    }
    @Test public void alteredReferenceRejectedEvenWhenOuterBindingsWereReissued(){
        String encoded=study(fixture(33));
        for(int i=0;i<18;i++){
            var state=obj(JsonR27.parse(encoded));var trial=obj(state.get("trial"));
            var fit=obj(trial.get("fit"));var d=obj(fit.get(KEY));
            var obs=obj(trial.get("paired"));
            var arm=obj(d.get("arm"));
            switch(i){
                case 0:fit.remove(KEY);break;
                case 1:d.put("bothImproved",false);break;
                case 2:obs.remove(DescriptorChallengeR24.POPULATION);break;
                case 3:obs.put(DescriptorChallengeR24.POPULATION,"FIT_DESCRIPTOR_VETO");break;
                case 4:arm.put("remaining",fit.get("expression"));break;
                case 5:arm.put("margin",.701);break;
                case 6:d.put("incrementNats",Arrays.asList(10,11));break;
                case 7:d.put("controlLossNats",Arrays.asList(0,0));break;
                case 8:d.put("winner",-1);break;
                case 9:d.put("fitRows",1);break;
                case 10:((List<?>)d.get("compared")).clear();break;
                case 11:obj(((List<?>)fit.get("search")).get(0)).put("relationWidth",5);break;
                case 12:fit.put("version","R24_SYMBOLIC_INDUCTION_9");break;
                case 13:fit.put("referenceVeto",true);break;
                case 14:((List<?>)obs.get("ablation")).remove(0);break;
                case 15:{
                    List<List<Object>> pool=(List<List<Object>>)d.get("compared");
                    int offset=((Number)d.get("winner")).intValue()<2?3:0;
                    Object old=pool.get(offset).get(0);
                    pool.get(offset).set(0,pool.get(offset+1).get(0));
                    pool.get(offset+1).set(0,old);
                    break;
                }
                case 16:{
                    var levels=(List<?>)fit.get("search");
                    obj(levels.get(levels.size()-1)).put("chosen","(zscore (route_mlp 9))");
                    break;
                }
                default:{
                    var pool=(List<List<Object>>)d.get("compared");
                    int last=pool.size()-1;
                    int index=last==((Number)d.get("winner")).intValue()?last-1:last;
                    pool.get(index).set(0,"(zscore (gap 10))");
                }
            }
            if(i>=15){
                d.put("frozen",hash(Arrays.asList(KEY,d.get("fitRows"),d.get("compared"),d.get("winner"),d.get("candidate"))));
            }
            seal(state);
            assertThrows("control "+i,IllegalStateException.class,()->InductionLedgerR24.restore(state));
        }
    }
    @Test public void reissuedPolicyCannotRetireOrCreditAnOlderGeneration(){
        var d=fixture(-1);
        try(var f=new FeatureCacheR27(d);
            var ctx=new EvalContextR27(f,SplitR27.of(d,null),null)){
            for(String state:List.of("BORN","DUPLICATE")){
                var costs=SymbolicInductionR24Test.budget();
                var pool=new DiscoveryCohortR24();
                var entry=new EvolutionLoopR27.Pending();
                entry.spec=pool.reserve(ctx,1,10,6,costs,0).get(0);
                entry.state=state;
                if(state.equals("BORN")){
                    entry.tau=ctx.temperature(entry.spec);
                    entry.trace=ctx.selectTrace(entry.spec,entry.tau);
                }
                pool.measure(ctx,1,List.of(entry),costs,null);
                var meta=entry.spec.meta;
                assertEquals(1,meta.generation);
                var old=new EvolutionLoopR27.Member();
                old.spec=entry.spec.withAst(entry.spec.ast,new PolicySpecR27.Meta(
                        meta.idea,meta.operator,meta.parents,0,meta.seed,"prior generation"));
                assertEquals(old.hash(),entry.spec.policyHash());
                pool=DiscoveryCohortR24.restore(obj(JsonR27.parse(JsonR27.write(pool.snapshot()))));
                var result=new LinkedHashMap<String,Object>();
                pool.finish(List.of(entry),List.of(old),result);
                var v=obj(result.get(InductionLedgerR24.KEY));
                assertEquals(false,v.get("retained"));
                assertEquals(state.equals("BORN")?"R24_INDUCED:SELECT_DESCRIPTOR_VETO":state,v.get("result"));
                assertFalse(pool.active());
            }
        }
    }


    @Test public void observerCannotSpendARehashedVetoOrBorrowAClearedFlag(){
        var data=SymbolicInductionR24Test.source(2,2352L);
        try(FeatureCacheR27 f=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var costs=SymbolicInductionR24Test.budget();
            var pool=new DiscoveryCohortR24();
            var entry=new EvolutionLoopR27.Pending();
            entry.spec=pool.reserve(ctx,0,10,6,costs,0).get(0);
            entry.state="BORN";entry.tau=ctx.temperature(entry.spec);
            entry.trace=ctx.selectTrace(entry.spec,entry.tau);
            pool.measure(ctx,0,List.of(entry),costs,null);
            assertEquals("R24_INDUCED:SELECT_DESCRIPTOR_VETO",pool.inspectSelection(ctx,entry));
            var result=new LinkedHashMap<String,Object>();
            pool.finish(List.of(entry),List.of(),result);
            var real=obj(result.get(InductionLedgerR24.KEY));
            var b=new ResearchWriteQueueR27.Batch();
            DiscoveryDutyR24.register(b,real);
            assertTrue(b.isEmpty());
            for(int turn=0;turn<3;turn++){
                var forged=obj(JsonR27.parse(JsonR27.write(real)));
                forged.put("result","RESEARCH_SURVIVOR");
                forged.put("retained",true);forged.put("excludeNext",0);
                forged.remove("feedback");
                var paired=obj(forged.get("paired"));
                if(turn>0){
                    paired.put(DescriptorChallengeR24.POPULATION,"CLEARED");
                    forged.put("receipt",hash(List.of(forged.get("plan"),paired)));
                }
                if(turn==2)obj(forged.get("fit")).put("version","R24_SYMBOLIC_INDUCTION_9");
                forged.put("feedback",hash(forged));
                assertThrows(IllegalStateException.class,()->DiscoveryDutyR24.register(b,forged));
                assertTrue(b.isEmpty());
            }
        }
    }

    @Test public void aCorruptVetoOrAcceptedTemperatureCannotReachThePopulationWriter(){
        for(int index:new int[]{-1,33}){
            var cfg=BranchScheduleR24Test.config();cfg.nullControl=false;
            try(FeatureCacheR27 f=new FeatureCacheR27(fixture(index))){
                String snapshot;
                try(var root=new EvolutionLoopR27(cfg,f,new Sink(),()->0L)){
                    root.sourceCommit=hash("challenge selection control").substring(0,40);
                    root.gateMaxDepth=6;
                    for(int step=0;step<4;step++)root.step();
                    snapshot=root.snapshot();
                }
                var saved=obj(JsonR27.parse(snapshot));
                var ledger=obj(saved.get(InductionLedgerR24.KEY));
                var trial=obj(ledger.get("trial"));
                String key=(String)trial.get("candidate");
                assertNotNull(key);
                var a=(List<?>)obj(trial.get("paired")).get("ablation");
                var arm=obj(a.get(a.size()-1));
                assertEquals(DescriptorChallengeR24.ROLE,arm.get("drop"));
                obj(arm.get("paired")).put("digest",hash("different common targets"));
                seal(ledger);
                var other=obj(saved.get(DiscoveryCohortR24.KEY));
                other.remove("binding");other.put("binding",hash(List.of(ledger,other)));
                for(int mode=0;mode<2;mode++){
                    var sink=new Sink();
                    var forged=mode==0?obj(JsonR27.parse(snapshot)):saved;
                    if(mode==0){
                        int found=0;
                        for(Object raw:(List<?>)forged.get("pending")){
                            var item=obj(raw);
                            var spec=EvolutionLoopR27.spec(item.get("spec"));
                            if(spec==null||!key.equals(spec.policyHash()))continue;
                            item.put("tau",JsonR27.num(item.get("tau"))==.25?.5:.25);
                            found++;
                        }
                        assertEquals(1,found);
                    }
                    try(var loop=EvolutionLoopR27.restore(JsonR27.write(forged),cfg,f,sink,()->0L)){
                        int count=sink.events.size();
                        assertEquals("R24_INDUCTION_SELECT_EVIDENCE",assertThrows(IllegalStateException.class,loop::step).getMessage());
                        assertEquals(5,loop.step);
                        assertEquals(count,sink.events.size());assertTrue(sink.outcome.isEmpty());
                    }
                }
                var valid=new Sink();
                try(var restored=EvolutionLoopR27.restore(snapshot,cfg,f,valid,()->0L)){
                    restored.step();
                    assertEquals(6,restored.step);
                    assertTrue(valid.outcome.get(key).startsWith(index<0?"RETIRED/":"ACTIVE/"));
                }
            }
        }
    }

    @Test public void observerRequiresOneMatchingSurvivorAndAtomicEnrollment(){
        ReplayDatasetR27 d=fixture(33);
        var cfg=BranchScheduleR24Test.config();cfg.nullControl=false;
        var sink=new Sink();
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);
            EvolutionLoopR27 loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            loop.sourceCommit=hash("descriptor challenge fixture").substring(0,40);
            loop.gateMaxDepth=6;
            var b=new ResearchWriteQueueR27.Batch();
            assertThrows(IllegalStateException.class,()->loop.registerResearchSurvivorsR24(b));
            for(int i=0;i<5;i++)loop.step();
            assertEquals(6,loop.step);
            var state=obj(JsonR27.parse(loop.snapshot()));
            var stats=obj(state.get("genStats"));
            var row=obj(stats.get(InductionLedgerR24.KEY));
            assertEquals(true,row.get("retained"));
            var member=loop.population.stream().filter(m->m.hash().equals(row.get("candidate"))).findFirst().orElseThrow();
            assertEquals(member.spec.temperature,member.tau,0);
            var ctx=loop.context();
            int gen=loop.generation;
            var single=Collections.singletonList(member);
            assertThrows(IllegalStateException.class,()->DiscoveryDutyR24.registerCurrent(b,row,ctx,gen+1,single));
            assertThrows(IllegalStateException.class,()->DiscoveryDutyR24.registerCurrent(b,row,ctx,gen,List.of()));
            assertThrows(IllegalStateException.class,()->DiscoveryDutyR24.registerCurrent(b,row,ctx,gen,List.of(member,member)));
            double tau=member.tau;
            try{
                member.tau=Math.nextUp(tau);
                assertThrows(IllegalStateException.class,()->DiscoveryDutyR24.registerCurrent(b,row,ctx,gen,single));
            }finally{member.tau=tau;}
            var old=new EvolutionLoopR27.Member();
            var m=member.spec.meta;
            old.spec=member.spec.withAst(member.spec.ast,new PolicySpecR27.Meta(m.idea,m.operator,m.parents,gen+1,m.seed,m.reason));
            old.tau=tau;
            assertEquals(member.hash(),old.hash());
            assertThrows(IllegalStateException.class,()->DiscoveryDutyR24.registerCurrent(b,row,ctx,gen,List.of(old)));
            for(String field:List.of("source","selectFrom","selectTo","generation","axis","axisOffset","cursor")){
                var foreign=new LinkedHashMap<>(row);
                foreign.put(field,"source".equals(field)?hash("different stream"):999);
                foreign.remove("feedback");foreign.put("feedback",hash(foreign));
                assertThrows(IllegalStateException.class,()->DiscoveryDutyR24.registerCurrent(b,foreign,ctx,gen,single));
                assertTrue(b.isEmpty());
            }
            var corrupt=new LinkedHashMap<>(row);corrupt.put("feedback",hash("wrong"));
            stats.put(DiscoveryCohortR24.KEY,List.of(corrupt));
            try(EvolutionLoopR27 restored=EvolutionLoopR27.restore(JsonR27.write(state),cfg,cache,sink,()->0L)){
                assertThrows(IllegalStateException.class,()->restored.registerResearchSurvivorsR24(b));
                assertTrue(b.isEmpty());
            }
            loop.registerResearchSurvivorsR24(b);
            assertEquals(1,b.ops.size());
        }
    }
}
