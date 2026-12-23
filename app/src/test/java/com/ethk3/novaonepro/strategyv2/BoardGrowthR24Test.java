package com.ethk3.novaonepro.strategyv2;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class BoardGrowthR24Test {
    @Test public void sharingIsGenerationScopedAndCannotAdmitUnseenLabels(){
        var d=BoardFieldR24Test.moving(1451,560,7,8,4);
        var split=SplitR27.of(d,null);
        int start=split.trainFrom,limit=start+split.trainSize()/4;
        int[][] other=d.draws.clone();
        for(int i=start;i<limit;i++)other[i]=d.draws[start+(i-start+19)%(limit-start)];
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null);var shuffle=new EvalContextR27(f,split,other)){
            var m=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            var order=m.relationships(start,limit);
            assertEquals(BoardProgramR24.MAX_LAG,order.size());
            assertSame(order,m.relationships(start,limit));
            assertThrows(UnsupportedOperationException.class,()->order.set(0,1));
            assertThrows(IllegalArgumentException.class,()->m.relationships(start,split.trainTo+1));
            assertNotSame(order,m.relationships(start+1,limit));
            assertNotSame(order,m.relationships(start,limit-1));
            var shuffled=new BoardGrowthR24(shuffle,CouplingGrowthR24Test.budget(),0,new LinkedHashMap<>());
            assertNotEquals(order,shuffled.relationships(start,limit));
            var next=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
            assertNotSame(order,next.relationships(start,limit));
            assertEquals(order,next.relationships(start,limit));
        }
    }
    @Test public void proposalsLearnOnAllSitesAndPreserveBothParents(){
        var d=BoardFieldR24Test.moving(1451,560,7,8,4);
        var r=new StatsR27.SplitMix(134);
        var stats=new LinkedHashMap<String,Object>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var ctx=CouplingGrowthR24Test.scope(c,0,stats);
            ctx.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
            var family=new IdeaI04CrossPositionR27();
            var a=family.propose(r,ctx);var b=family.propose(r,ctx);
            assertTrue(BoardProgramR24.root(a));assertTrue(BoardProgramR24.root(b));
            assertNotEquals(a.policyHash(),b.policyHash());
            ctx.board.bind(List.of(a,b));
            var next=CouplingGrowthR24Test.scope(c,1,new LinkedHashMap<>());
            next.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
            assertNull(ctx.board.create(r,a,null));
            var child=family.mutate(a,r,next);
            assertEquals(List.of(a.policyHash()),child.meta.parents);
            assertNotEquals(a.ast,child.ast);
            var combined=next.board.create(r,a,b);
            assertNotNull(combined);assertEquals(List.of(a.policyHash(),b.policyHash()),combined.meta.parents);
            assertNotEquals(a.ast,combined.ast);assertNotEquals(b.ast,combined.ast);
            for(var spec:List.of(a,b,child,combined)){
                var result=FormulaExecutionR24.evaluate(c,spec);
                var measure=FormulaExecutionR24.measure(c,spec,spec.meta.generation,result.trace);
                assertTrue(measure.trained());assertTrue(measure.used());assertTrue(measure.changed>0);
            }
        }
    }
    @Test public void newReplayEncodingCannotBorrowAFixedPosition()throws Exception{
        var d=BoardFieldR24Test.moving(915,398,3,9,4);
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        try(var f=new FeatureCacheR27(d)){
            var tr=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,d.size());
            var result=new EvolutionLoopR27.ReplayResultR31(1.,tr,12);
            byte[] data=EvolutionEvaluationR24.encodeReplay(result);
            assertThrows(IllegalStateException.class,()->EvolutionEvaluationR24.decodeReplay(data,d.size(),0,d.size(),1));
            var recovered=EvolutionEvaluationR24.decodeReplay(data,d.size(),0,d.size(),0).trace;
            assertArrayEquals(tr.physical,recovered.physical);
            assertArrayEquals(tr.hit,recovered.hit);assertArrayEquals(tr.k3,recovered.k3);
            var gate=new BirthGateR27(f,SplitR27.of(d,null).trainTo).checkCandidate(p);
            byte[] bytes=EvolutionEvaluationR24.encodeGate(gate,true);
            assertArrayEquals(gate.signature,EvolutionEvaluationR24.decodeGate(bytes,true).signature);
            assertThrows(IllegalStateException.class,()->EvolutionEvaluationR24.decodeGate(bytes));
        }
    }
    @Test public void liveGenerationReopensAndBindsItsActualSelection(){
        var d=BoardFieldR24Test.moving(1360,700,8,1,6);
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;cfg.births=0;cfg.minPerFamily=1;
        var sink=new R27BirthGateTest.Recorder();String before;
        try(var f=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,f,sink,()->0L)){
            loop.step();loop.step();before=loop.snapshot();
        }
        var stats=(Map<?,?>)((Map<?,?>)JsonR27.parse(before)).get("genStats");
        var list=(List<?>)stats.get(BoardGrowthR24.KEY);
        assertNotNull(list);
        // Expert seeds and native seats can use the same mathematics. Bind
        // the additional receipt by policy identity, never by family count.
        var experts=new HashSet<String>();
        for(Object item:(List<?>)((Map<?,?>)JsonR27.parse(before)).get("pending")){
            var q=(Map<?,?>)item;
            if(q.get(ExpertTraceR24.FIELD)==null)continue;
            var child=PolicySpecR27.parse((String)q.get("spec"));
            if(BoardProgramR24.root(child))assertTrue(experts.add(child.policyHash()));
        }
        assertEquals(17+experts.size(),list.stream().filter(x->((Map<?,?>)x).get("policy")!=null).count());
        Set<String> ids=new HashSet<>(),families=new HashSet<>();
        for(Object value:list){
            var row=(Map<?,?>)value;assertEquals(1023L,row.get("positions"));
            assertEquals("H_TRAIN",row.get("scope"));String id=(String)row.get("policy");
            if(id==null){
                assertEquals("ADDITIONAL_ONLY",row.get("pathRole"));
                assertTrue(Set.of("I01","I02").contains(row.get("family")));continue;
            }
            assertTrue(ids.add(id));
            assertEquals(false,row.get("formal"));assertEquals(false,row.get("independent"));
            if(experts.remove(id))continue;
            String family=(String)row.get("family");
            assertTrue(family,families.add(family));
            if(family.matches("I1[4-9]|I20"))
                assertEquals(BoardGeometryR24.law(family),row.get("domain"));
            if("I01".equals(row.get("family"))||"I02".equals(row.get("family"))){
                var records=(List<?>)stats.get(CouplingGrowthR24.KEY);
                assertEquals(2,records.size());
                var study=(Map<?,?>)records.get("I01".equals(row.get("family"))?0:1);
                assertEquals(id,study.get("policy"));assertEquals(1023L,study.get("positions"));
                assertEquals(0L,study.get("target"));assertEquals(FieldAxesR24.ABI,study.get("probe"));
                assertEquals(row.get("domain"),study.get("domain"));
                if(row.containsKey("pairedPaths"))assertEquals(study.get("arguments"),row.get("pairedPaths"));
            }
            if("I08".equals(row.get("family")))assertEquals(BoardContrastR24.OP,row.get("domain"));
            if("I09".equals(row.get("family")))assertEquals(BoardProcessR24.PRODUCT,row.get("domain"));
            if("I05".equals(row.get("family"))){
                assertEquals(BoardCohortR24.OP,row.get("domain"));
                assertEquals(BoardCohortR24.ABI,row.get("assignmentBasis"));
                var study=(Map<?,?>)((List<?>)stats.get(SubsetGrowthR24.KEY)).get(0);
                assertEquals(id,study.get("policy"));
                assertEquals(0L,study.get("target"));
                assertEquals(1023L,study.get("positions"));
                assertEquals(false,row.get("formal"));assertEquals(false,row.get("independent"));
            }
            if("I12".equals(row.get("family"))){
                assertEquals(BoardMotifR24.OP,row.get("domain"));
                assertEquals(false,row.get("formal"));assertEquals(false,row.get("independent"));
            }
        }
        assertEquals(Set.of("I01","I02","I03","I04","I05","I06","I07","I08","I09","I12","I14","I15","I16","I17","I18","I19","I20"),families);
        assertTrue(experts.isEmpty());
        try(var f=new FeatureCacheR27(d);var loop=EvolutionLoopR27.restore(before,cfg,f,sink,()->0L)){
            loop.step();loop.step();loop.step();assertEquals(6,loop.step);
            stats=(Map<?,?>)((Map<?,?>)JsonR27.parse(loop.snapshot())).get("genStats");
            var outcomes=(Map<?,?>)stats.get("boardSelectionR24");
            for(String id:ids){
                String state=(String)outcomes.get(id);assertNotNull(id,state);
                assertTrue(state,state.startsWith("RETIRED/")||state.equals("SURVIVED_SELECT"));
                assertTrue(sink.events.contains("P|"+id+"|BORN"));
            }
            loop.runGeneration();
            String current=loop.snapshot();
            try(var clone=new FeatureCacheR27(d);var resumed=EvolutionLoopR27.restore(current,cfg,clone,sink,()->0L)){
                resumed.step();resumed.step();assertEquals(3,resumed.step);
                var resumedStats=(Map<?,?>)((Map<?,?>)JsonR27.parse(resumed.snapshot())).get("genStats");
                loop.step();loop.step();assertEquals(3,loop.step);
                var warmStats=(Map<?,?>)((Map<?,?>)JsonR27.parse(loop.snapshot())).get("genStats");
                assertEquals(JsonR27.write(warmStats.get(BoardParentsR24.KEY)),
                        JsonR27.write(resumedStats.get(BoardParentsR24.KEY)));
                if(warmStats.get(BoardParentsR24.KEY) instanceof Map){
                    var parent=(Map<?,?>)warmStats.get(BoardParentsR24.KEY);
                    assertEquals(1023L,parent.get("positions"));assertEquals("H_TRAIN",parent.get("scope"));
                    for(String role:List.of("I10","I11","I13"))if(parent.containsKey(role))
                        assertNotNull(role,parent.get(role+"Result"));
                }
            }
        }
    }
}
