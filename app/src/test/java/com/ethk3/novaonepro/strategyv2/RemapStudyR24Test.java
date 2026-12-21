package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.RemapStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.INNER;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.OUTER;

@SuppressWarnings("unchecked")
public final class RemapStudyR24Test {
    private static final String BAD="R24_REMAP_LINEAGE";
    @Test public void changedCalendarAndChangedTripleHaveSeparateDenominators(){
        var a=new ReplayEvaluatorR27.Trace(1,0,1,2,1);
        var b=new ReplayEvaluatorR27.Trace(1,0,1,2,1);
        for(var t:List.of(a,b)){
            t.skipped[0]=false;t.k3[0]=1;t.k3[1]=3;t.k3[2]=7;
        }
        a.act[0]=true;
        assertNotEquals(a.signature(0),b.signature(0));
        assertFalse(reordered(a,b,0));
        a.act[0]=false;
        b.k3[2]=8;
        assertEquals(a.signature(0),b.signature(0));
        assertTrue(reordered(a,b,0));
        b.skipped[0]=true;
        assertThrows(IllegalStateException.class,()->reordered(a,b,0));
    }
    @Test public void budgetPrecedesDiscoveryAndAReceiptNeverSubstitutesForAProgram(){
        var d=RemapPolicyR24Test.generate(true,1210,920,925,0);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var b=budget();
            var cap=new CreationBudgetR31(3,100,100);
            assertNull(propose(c,0,6,cap,stats,BUILD));
            assertEquals("BUDGET_WAIT",read(stats,PLAN).get("state"));
            assertEquals(0,cap.spentThisGeneration());stats.clear();
            var s=propose(c,0,6,b,stats,BUILD);assertNotNull(s);
            assertEquals(OUTER,s.ast.op);assertTrue(s.meta.parents.isEmpty());
            assertEquals(b.spentThisGeneration(),((Number)read(stats,PLAN).get("cost")).longValue());
            long start=b.spentThisGeneration();
            assertTrue(admitted(reopened(stats),s,c,0,6,b,BUILD));assertEquals(start,b.spentThisGeneration());
            assertFalse(admitted(stats,s,c,0,6,cap,BUILD));
            assertFalse(admitted(stats,s,c,0,6,b,"unrelated"));
            var forged=s.withSelector(s.position,s.rule,0,.55,s.meta);
            assertFalse(admitted(stats,forged,c,0,6,b,BUILD));
            var edited=reopened(stats);read(read(edited,PLAN),"search").put("examined",1);
            assertFalse(admitted(edited,s,c,0,6,b,BUILD));
            var p=record(c,s);
            measure(stats,Collections.singletonList(p),c,BUILD);
            var report=read(stats,REVIEW);
            var sealed=reopened(stats);
            ResearchSheetR24.seal(sealed);
            var text=ResearchSheetR24.read(sealed,0,d.datasetHash);
            assertTrue(text.contains("双端配准")&&text.contains("缺上期")&&text.contains("观望"));
            assertTrue(text.contains(s.policyHash().substring(0,12)));
            var bad=reopened(sealed);
            var calendar=(List<Object>)read(read(bad,REVIEW),"process").get("selection");
            calendar.set(1,10000L);
            ResearchSheetR24.seal(bad);
            invalid(()->ResearchSheetR24.read(bad,0,d.datasetHash),"R24_INDUCTION_SELECT_EVIDENCE");
            assertEquals(ARMS.size(),((List<?>)report.get("controls")).size());
            assertEquals(false,report.get("formal"));assertEquals(false,report.get("independent"));
            p.trace=null;
            assertEquals(report.get("passed"),inspect(reopened(stats),p,c,0,6,b,BUILD)==null);
            var altered=reopened(stats);
            read(read(altered,REVIEW),"process").put("payments",Collections.emptyList());
            invalid(()->inspect(altered,p,c,0,6,b,BUILD),BAD);
            // No name or metadata change can insert an unseen readout
            // below an otherwise legal formula.
            var other=RemapPolicyR24Test.candidate(INNER,1,66);
            var foreign=other.withSelector(s.position,other.rule,0,.3,
                    IdeaFamilyR27.meta("I05","MUTATION",1,1,"unrelated",s.policyHash()));
            assertFalse(inherited(foreign,Collections.singletonMap(s.policyHash(),s)));
            var same=s.withSelector(s.position,s.rule,0,.45,foreign.meta);
            assertTrue(inherited(same,Collections.singletonMap(s.policyHash(),s)));
        }
    }
    @Test public void aRevealedRetirementGrowsOnlyItsOwnLawAndReopensAcrossTwoGenerations(){
        var d=RemapPolicyR24Test.generate(false,1280,910,7246,0);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            Map<String,Object> last=null;
            String[] wires=new String[2];Set<String> strategies=new HashSet<>();
            for(int gen=0;gen<4;gen++){
                var stats=new LinkedHashMap<String,Object>();
                if(last!=null){
                    assertNull(carry(last,c,gen,"other-build"));
                    stats.put(PREVIOUS,carry(last,c,gen,BUILD));
                    assertNotNull(stats.get(PREVIOUS));
                }
                var s=propose(c,gen,6,budget(),stats,BUILD);assertNotNull(s);
                assertEquals(law(gen),s.ast.op);
                var plan=read(stats,PLAN);
                assertEquals(wires[gen%2],plan.get("extension"));
                wires[gen%2]=(String)read(plan,"search").get("form");
                assertTrue(strategies.add(new FormulaMechanismR24(s).strategy));
                var p=record(c,s);
                var rows=Collections.singletonList(p);
                measure(stats,rows,c,BUILD);
                stats.put("birthPolicyHashes",Collections.singletonList(s.policyHash()));
                stats.put("birthBuildR24",BUILD);stats.put("datasetHash",d.datasetHash);
                BirthCohortR24.record(stats,BUILD,gen,c.split.selectSize(),rows,new SuccessiveHalvingR27.Result());
                nominate(stats,c,gen,BUILD);
                ResearchSheetR24.seal(stats);
                var display=ResearchSheetR24.read(reopened(stats),gen,d.datasetHash);
                assertTrue(display.contains(s.policyHash().substring(0,12))&&display.contains("训练尾段"));
                var question=read(read(stats,NEXT),s.ast.op);
                assertEquals(BirthCohortR24.STOP,question.get("status"));
                assertEquals(s.fullJson(),question.get("formula"));
                assertEquals(gen/2+2,MotionLineageR24.read(question,s.ast.op).degree());
                var bad=reopened(stats);
                read(bad,BirthCohortR24.KEY).put("outcomes",Collections.singletonList("SURVIVED"));
                int next=gen+1;
                invalid(()->carry(bad,c,next,BUILD),BAD);
                var fake=reopened(stats);
                var nextState=read(fake,NEXT);nextState.remove("digest");
                var item=read(nextState,s.ast.op);
                item.put("front",!Boolean.TRUE.equals(item.get("front")));
                nextState.put("digest",digest(nextState));
                invalid(()->carry(fake,c,next,BUILD),BAD);
                last=reopened(stats);
            }
        }
    }
    @Test public void realBirthAndSelectionLoopFeedsTheNextGenerationAfterProcessDeath(){
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;
        cfg.crossoverShare=cfg.mutationShare=cfg.fusionShare=0;
        var sink=new R27BirthGateTest.Recorder();
        var d=RemapPolicyR24Test.generate(true,1210,905,833,0);
        try(var cache=new FeatureCacheR27(d)){
            EvolutionLoopR27 l=new EvolutionLoopR27(cfg,cache,sink,()->6L);
            l.sourceCommit=BUILD;
            try{
                String nextHash=null;
                int active=0;
                for(int gen=0;gen<2;gen++){
                    for(int step=1;step<=9;step++){
                        if(step==1||step==3||step==5){
                            String cursor=l.snapshot();l.close();
                            l=EvolutionLoopR27.restore(cursor,cfg,cache,sink,()->6L);
                        }
                        l.step();
                    }
                    var record=ResidualFeedbackR24Test.stats(l);
                    var plan=read(record,PLAN);assertNotNull(plan);
                    assertEquals("PROPOSED",plan.get("state"));
                    assertEquals(law(gen),plan.get("law"));
                    assertEquals(nextHash,plan.get("origin"));
                    var verdict=read(record,REVIEW);assertNotNull(verdict);
                    if(Boolean.TRUE.equals(verdict.get("executed"))){
                        active++;
                        assertEquals("BORN",verdict.get("admission"));
                        assertTrue(((List<?>)record.get("birthPolicyHashes")).contains(plan.get("child")));
                    }
                    if(record.containsKey(NEXT))nextHash=(String)read(record,NEXT).get("digest");
                    if(gen==0)assertNotNull(nextHash);
                }
                assertEquals(2,active);
            }finally{l.close();}
        }
    }
}
