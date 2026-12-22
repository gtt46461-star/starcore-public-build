package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.*;
import static com.ethk3.novaonepro.strategyv2.PathStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.PathInductionR24.*;
import com.ethk3.novaonepro.TargetIssueResolver;

public final class PathStudyR24Test {
    static final String BUILD=StatsR27.sha256("frozen-source-under-test");
    static CreationBudgetR31 allowance(){return new CreationBudgetR31(21,1L<<40,1L<<32);}
    static ReplayDatasetR27 tape(int n){
        long first=TargetIssueResolver.sequenceOrdinalSU1("202607020024");
        int[][] labels=OrthogonalPathR24Test.regime(n,false).draws;
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<n;i++){
            long ord=first+i,t=1782950400000L+i*60000L;
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ord),ord,
                    labels[i],t,t+2000,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static List<EvolutionLoopR27.Pending> paid(EvalContextR27 c,List<PolicySpecR27> proposals){
        var list=new ArrayList<EvolutionLoopR27.Pending>();
        for(var s:proposals){
            var p=new EvolutionLoopR27.Pending();p.state="BORN";p.spec=s;p.tau=1;
            p.trace=c.selectTrace(s,p.tau);list.add(p);
        }
        return list;
    }
    @Test public void sealedHistoryCanBeReopenedAndCounterfactualsCannotEarnAFutureCertificate()throws Exception{
        var prior=PathArchiveR24Test.original();
        var d=tape(5000);
        var stats=new LinkedHashMap<String,Object>();var budget=allowance();
        PathArchiveR24.Source original=(a,b)->prior;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var proposals=propose(c,0,10,budget,stats,BUILD,original,false);
            assertEquals(3,proposals.size());
            long cost=budget.spentThisGeneration();assertTrue(cost>0);
            assertEquals(PathArchiveR24.BUILT,row(stats.get(PLAN)).get("original"));
            var disk=row(JsonR27.parse(JsonR27.write(stats)));
            var checked=reopen(c,0,budget,disk,BUILD,original);
            assertEquals(3,checked.size());assertEquals(cost,budget.spentThisGeneration());
            for(var s:proposals){
                assertTrue(checked.contains(s.fullJson()));assertTrue(legal(s.ast));
                assertFalse(inherited(s.withMeta(IdeaFamilyR27.meta("I06","OTHER",0,0,"none")),Collections.emptyMap()));
            }
            assertTrue(reopen(c,0,budget,disk,BUILD,(a,b)->null).isEmpty());
            var pending=paid(c,proposals);
            measure(disk,pending,c,0,BUILD);
            var reloaded=row(JsonR27.parse(JsonR27.write(disk)));
            for(var p:pending){
                var x=row(row(row(reloaded.get(RESULT)).get("children")).get(p.spec.ast.op));
                assertEquals(9,row(x.get("controls")).size());
                assertTrue(row(x.get("controls")).keySet().containsAll(Arrays.asList("SCALAR","TRANSFER","UNCONDITIONAL",
                        "LONG","SHORT","NO_COMPETITION","ON_TIME","RANK_ONLY","DIRECT")));
                assertTrue(contested(p.spec.ast.op));
                assertNotNull(x.get("windowResponse"));assertNotNull(x.get("windowChanges"));
                assertTrue(routed(p.spec.ast.op));
                assertNotNull(x.get("channels"));assertNotNull(x.get("changedPicks"));
                assertTrue(row(x.get("summary")).containsKey("rate"));
                assertEquals(Boolean.TRUE.equals(x.get("extend")),inspect(reloaded,p,c,0,BUILD)==null);
            }
            assertEquals(Boolean.FALSE,row(reloaded.get(RESULT)).get("independent"));
            assertEquals(Boolean.FALSE,row(reloaded.get(RESULT)).get("formal"));
            reloaded.put("generation",0L);reloaded.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(reloaded);
            String json=JsonR27.write(reloaded);
            String rendered=DiscoverySummaryR24.describe(0,d.datasetHash,json);
            assertTrue(rendered,rendered.contains("末 8000 个期号")&&rendered.contains("位置路径组合")&&
                    rendered.contains("筛选段命中")&&rendered.contains("主导期数")&&rendered.contains("窗口分歧"));
            var large=new LinkedHashMap<>(reloaded);
            large.put("unprojectedRunDetails","完整".repeat(DiscoverySummaryR24.BYTE_CAP/5));
            byte[] bytes=JsonR27.write(large).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(bytes.length>DiscoverySummaryR24.BYTE_CAP);
            var bySection=DiscoverySectionsR24.describe(0,d.datasetHash,part->
                    DiscoveryPagesR24.project(bytes.length,from->
                            Arrays.copyOfRange(bytes,from,Math.min(bytes.length,from+DiscoveryPagesR24.PAGE)),part),true);
            assertEquals(rendered,bySection);
            var prev=carry(reloaded,c,1,BUILD);assertNotNull(prev);
            var next=new LinkedHashMap<String,Object>();next.put(PREVIOUS,prev);
            var children=propose(c,1,10,allowance(),next,BUILD,original,false);
            assertFalse(children.isEmpty());
            for(var s:children)assertFalse(s.meta.parents.isEmpty());
            var evidence=row(row(row(reloaded.get(RESULT)).get("children")).get(proposals.get(0).ast.op));
            row(evidence.get("summary")).put("hits",9999);
            assertThrows(IllegalStateException.class,()->inspect(reloaded,pending.get(0),c,0,BUILD));
            assertThrows(IllegalStateException.class,()->carry(reloaded,c,1,BUILD));
        }
    }
    @Test public void withheldChangesDoNotAlterFormationAndUnavailableBudgetsDoNotBecomeProof(){
        var d=tape(4000);var split=SplitR27.of(d,null);
        int[][] edited=d.draws.clone();
        for(int i=split.trainTo;i<edited.length;i++)edited[i]=d.draws[2];
        Set<String> observed=new LinkedHashSet<>();
        for(var data:Arrays.asList(d,d.withDraws(edited))){
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                var empty=new LinkedHashMap<String,Object>();
                assertTrue(propose(c,0,10,new CreationBudgetR31(1,1,1),empty,BUILD,(a,b)->null,false).isEmpty());
                assertTrue(empty.isEmpty());
                var group=propose(c,0,10,allowance(),empty,BUILD,(a,b)->null,false);
                assertEquals(3,group.size());
                for(var s:group)observed.add(s.fullJson());
                assertEquals(3,observed.size());
            }
        }
    }
    @Test public void restartBeforeEachPaidStepReproducesThePlanAndFeedsTheNextBirth()throws Exception{
        var d=tape(1210);
        var old=PathArchiveR24Test.original();
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        var sink=new R27BirthGateTest.Recorder();
        try(var cache=new FeatureCacheR27(d)){
            var loop=new EvolutionLoopR27(cfg,cache,sink,()->79L);
            loop.sourceCommit=BUILD;
            try{
                for(int stage=1;stage<=9;stage++){
                    if(stage==3||stage==4||stage==5){
                        String json=loop.snapshot();loop.close();
                        loop=EvolutionLoopR27.restore(json,cfg,cache,sink,()->79L);
                    }
                    if(stage==2||stage==3)loop.pathSourceR24=(start,at)->old;
                    loop.step();
                }
                var stats=ResidualFeedbackR24Test.stats(loop);
                var plan=row(stats.get(PLAN));
                var outcome=row(stats.get(RESULT));
                var claims=row(plan.get("children"));var reviews=row(outcome.get("children"));
                assertEquals(3,claims.size());assertEquals(claims.keySet(),reviews.keySet());
                int trained=0;
                for(var x:reviews.values()){
                    var review=row(x);
                    if("EXPOSED_SELECT".equals(review.get("state")))trained++;
                    else System.out.println("PROBE STOP "+review.get("stage")+" "+review.get("reason"));
                }
                assertTrue(trained>0);
                String json=loop.snapshot();loop.close();
                loop=EvolutionLoopR27.restore(json,cfg,cache,sink,()->79L);
                loop.step();loop.pathSourceR24=(start,at)->old;loop.step();
                var next=ResidualFeedbackR24Test.stats(loop);
                assertEquals(digest(outcome),row(next.get(PLAN)).get("feedback"));
                System.out.println("PROBE PATH RESTART paid="+trained+" next="+row(row(next.get(PLAN)).get("children")).size());
            }finally{loop.close();}
        }
    }
    @Test public void directionMismatchPreventsTransferAndOnlyMeasuredParentsCanFuse(){
        var a=new Coordinates();var b=new Coordinates();
        a.early=a.late=b.early=b.late=120;
        a.variance[0]=a.variance[5]=b.variance[0]=4;a.response[0]=a.response[5]=3;
        b.response[0]=-2;assertFalse(transfer(a,b));
        b.response[0]=2;assertTrue(transfer(a,b));
        a.response[0]=-3;assertFalse(transfer(a,b));
        var d=tape(1700);long at=d.causal.before(1000);
        var t=PathArchiveR24.train(d,0,1000,at);
        var x=new Parent(1,2,StatsR27.sha256("x"),true);
        var y=new Parent(3,4,StatsR27.sha256("y"),true);
        var z=induce(ORDER,0,3,null,t,at,x,y);
        assertNotNull(z);assertEquals(2,z.parents.size());assertTrue(z.origin.contains("重组"));
        var weak=induce(ORDER,0,3,null,t,at,new Parent(1,2,x.id,false),y);
        assertNotNull(weak);assertEquals(1,weak.parents.size());assertNotEquals(z.ast,weak.ast);
    }
}
