package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SuccessiveHalvingR27.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;

public class RetiredQuestionR24Test {
    static final String BUILD="771021fbc43c5eaf6aecdf761c06e064e27593e7";
    static ReplayDatasetR27 change(int seed,double train,double select){
        var d=ReplayDatasetR27.synthetic(6000,seed,null);
        int[][] y=new int[d.size()][];
        var r=new StatsR27.SplitMix(seed*91L);var split=SplitR27.of(d,null);
        for(int i=0;i<y.length;i++){
            int[] row=y[i]=d.draws[i].clone();
            if(i==0||!r.chance(i<split.trainTo?train:select))continue;
            int value=y[i-1][1];
            for(int j=0;j<10;j++)if(row[j]==value){row[j]=row[0];row[0]=value;break;}
        }
        return d.withDraws(y);
    }
    static PolicySpecR27 base(double temperature){
        return new PolicySpecR27(leaf("crosscond",2),1,PolicySpecR27.Rule.SCORE_QUANTILE,
                0,.32,temperature,true,.003,.015,IdeaFamilyR27.meta("I03","GENERATE",0,831,"matrix"));
    }
    static Candidate execute(EvalContextR27 c,PolicySpecR27 s){
        var a=FormulaExecutionR24.evaluate(c,s);return new Candidate(s,a.trace,a.tau);
    }
    static Map<String,Object> question(EvalContextR27 c,Result r){
        List<EvolutionLoopR27.Pending> issued=new ArrayList<>();
        List<String> ids=new ArrayList<>();
        List<Candidate> entries=new ArrayList<>(r.retired);entries.addAll(r.survivors);
        for(Candidate x:entries){
            var p=new EvolutionLoopR27.Pending();p.spec=x.spec;p.state="BORN";issued.add(p);ids.add(p.spec.policyHash());
        }
        Map<String,Object> before=new LinkedHashMap<>();
        before.put("birthBuildR24",BUILD);before.put("birthPolicyHashes",ids);before.put("datasetHash",c.data.datasetHash);
        BirthCohortR24.record(before,BUILD,0,c.split.selectSize(),issued,r);
        ConfidenceRepairR24.nominate(before,r,c,0);EpisodeStudyR24.nominate(before,r,c,0);
        return reopened(before);
    }
    static CreationBudgetR31 budget(){return new CreationBudgetR31(19,1L<<40,1L<<32);}
    static void invalid(Runnable r,String marker){
        try{r.run();fail();}catch(IllegalStateException expected){assertEquals(marker,expected.getMessage());}
    }
    @Test public void calibrationFailureCanFundOneVariantNotAFamilyOrAFreeReplay(){
        for(int seed:new int[]{1636,279}){
            var d=change(seed,.055,.135);
            try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                var p=base(3);var a=execute(c,p);var r=run(Collections.singletonList(a),c.split);
                assertEquals("R1",a.retiredRound);assertEquals("BRIER_WORSE_THAN_CONSTANT_0_30",a.retiredReason);
                var before=question(c,r);
                assertNull(ConfidenceRepairR24.carry(before,c,1,"different_build"));
                var stats=new LinkedHashMap<String,Object>();
                stats.put(ConfidenceRepairR24.PREVIOUS,ConfidenceRepairR24.carry(before,c,1,BUILD));
                var empty=new CreationBudgetR31(1,1,1);
                assertNull(ConfidenceRepairR24.propose(c,1,empty,stats));
                assertEquals(0,empty.spentThisGeneration());
                assertEquals("BUDGET_WAIT",read(stats,ConfidenceRepairR24.KEY).get("state"));
                var b=budget();var s=ConfidenceRepairR24.propose(c,1,b,stats);
                assertNotNull(s);assertFalse(MutationOpsR27.structural(s.meta.operator));
                assertTrue(s.temperature<a.temperature);assertTrue(s.lr<p.lr);
                assertEquals(new FormulaMechanismR24(p).strategy,new FormulaMechanismR24(s).strategy);
                long paid=b.spentThisGeneration();assertTrue(paid>0);
                var reopened=reopened(stats);
                assertEquals(p.policyHash(),ConfidenceRepairR24.admitted(reopened,s,c,1,b).policyHash());
                var pending=record(c,s);
                ConfidenceRepairR24.measure(reopened,Collections.singletonList(pending),c);
                var cold=reopened(reopened);
                assertEquals(seed==1636,ConfidenceRepairR24.inspect(cold,pending,c,1,b)==null);
                assertEquals(paid,b.spentThisGeneration());assertEquals(1,r.retired.size());
                assertEquals(Boolean.FALSE,read(cold,ConfidenceRepairR24.PAIR).get("formal"));
                read(cold,ConfidenceRepairR24.PAIR).put("passed",true);
                read(cold,ConfidenceRepairR24.PAIR).put("variant","tampered");
                invalid(()->ConfidenceRepairR24.inspect(cold,pending,c,1,b),"R24_READOUT_BINDING");
                read(before,BirthCohortR24.KEY).put("outcomes",Collections.singletonList("SURVIVED"));
                invalid(()->ConfidenceRepairR24.carry(before,c,1,BUILD),"R24_READOUT_BINDING");
            }
        }
    }
    @Test public void actualRetirementCanStartResearchWithoutRevivingTheFailedOriginal(){
        var d=change(279,.055,.135);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var all=new ArrayList<Candidate>();
            var a=base(.25);
            for(double rate:new double[]{.12,.18,.22,.26,.32,.38,.41,.45,.50,.55}){
                var p=a.withSelector(a.position,a.rule,0,rate,a.meta);
                all.add(execute(c,p));
            }
            var result=run(all,c.split);
            var prior=question(c,result);assertNotNull(prior.get(EpisodeStudyR24.NEXT));
            var stats=new LinkedHashMap<String,Object>();
            stats.put(EpisodeStudyR24.PREVIOUS,EpisodeStudyR24.carry(prior,c,1,BUILD));
            var empty=new CreationBudgetR31(4,100,100);
            assertNull(EpisodeStudyR24.propose(c,1,6,empty,stats));
            assertEquals(0,empty.spentThisGeneration());
            var b=budget();var s=EpisodeStudyR24.propose(c,1,6,b,stats);
            assertNotNull(s);assertNotEquals(a.ast.toString(),s.ast.toString());
            var p=EpisodeStudyR24.admitted(reopened(stats),s,c,1,6,b);
            assertNotNull(p);assertEquals(s.meta.parents,Collections.singletonList(p.policyHash()));
            assertTrue(result.retired.stream().anyMatch(x->x.spec.policyHash().equals(p.policyHash())));
            // This cohort supplies a recorded rank drift. Rebuild the
            // distinct assignment graph and price each control directly.
            assertTrue(read(prior,EpisodeStudyR24.NEXT).containsKey(ActionDriftR24.KEY));
            assertEquals(ClockExchangeR24.NAME,s.ast.op);
            assertEquals(p.rate,s.rate,0.);assertEquals(p.lr,s.ast.kids[2].param,0.);
            long per=CreationBudgetR31.costUnits(p,1)+RankDestinationR24.WORK+ClockExchangeR24.UNITS+2048L;
            long expected=(33L*c.split.trainTo+39L*c.split.selectTo)*per+
                    2L*ChronologyControlR24.units(c.split.selectSize());
            assertEquals(expected,b.spentThisGeneration());
            assertEquals(expected,EpisodeStudyR24.cost(c,p,true));
            var pending=record(c,s);
            EpisodeStudyR24.measure(stats,Collections.singletonList(pending),c);
            var cold=reopened(stats);
            var receipt=read(cold,EpisodeStudyR24.PAIR);
            assertEquals(9,((List<?>)receipt.get("controls")).size());
            assertTrue(receipt.containsKey("exchange")&&receipt.containsKey("sameSchedule"));
            assertTrue(receipt.containsKey("destination"));
            ResearchSheetR24.seal(cold);
            var actual=ResearchSheetR24.read(cold,1,d.datasetHash);
            assertTrue(actual,actual.contains("整列去向")&&actual.contains("移除交互")&&actual.contains("仅短中期")&&actual.contains("同出手")&&actual.contains("移除窗口学习"));
            var wrong=reopened(cold);var note=read(wrong,RankDestinationNoteR24.KEY);
            note.put("through",159);note.remove("seal");note.put("seal",ResearchSignalR24.hash(note));
            ResearchSheetR24.seal(wrong);
            assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(wrong,1,d.datasetHash));
            assertEquals(RankDestinationR24.ABI,((List<?>)receipt.get("destination")).get(0));
            assertEquals(receipt.get("passed"),EpisodeStudyR24.inspect(cold,pending,c,1,6,b)==null);
            receipt.put("passed",true);receipt.put("controls",Collections.emptyList());
            invalid(()->EpisodeStudyR24.inspect(cold,pending,c,1,6,b),"R24_EPISODE_BINDING");
            read(prior,EpisodeStudyR24.NEXT).put("parent",a.policyHash()+"x");
            invalid(()->EpisodeStudyR24.carry(prior,c,1,BUILD),"R24_EPISODE_BINDING");
        }
    }
}
