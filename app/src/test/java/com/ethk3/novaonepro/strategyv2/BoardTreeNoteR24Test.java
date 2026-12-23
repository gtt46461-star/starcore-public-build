package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotionTreeR24.*;

public final class BoardTreeNoteR24Test {
    static String run(ReplayDatasetR27 d,boolean expected){
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
            var rng=new StatsR27.SplitMix(27);
            var proposed=new ArrayList<PolicySpecR27>();
            var entered=new ArrayList<SuccessiveHalvingR27.Candidate>();
            var nativePath=g.create(rng,null,null,BoardSequenceR24.PATH);
            assertNotNull(nativePath);
            proposed.add(nativePath);
            var candidate=g.create(rng,null,null,OP);
            assertEquals(2,g.trials.size());
            var trial=g.trials.get(1);
            assertEquals("I07",trial.get("family"));
            assertEquals("ORDINAL",trial.get("trajectoryStart"));
            assertEquals("H_TRAIN",trial.get("scope"));
            assertEquals(1023,trial.get("positions"));
            assertEquals(OP,trial.get("domain"));
            assertNotNull(String.valueOf(trial.get("state")),trial.get(BoardTreeNoteR24.KEY));
            var measured=new BoardTreeNoteR24.Record(trial.get(BoardTreeNoteR24.KEY));
            System.out.printf(Locale.ROOT,"PROBE tree generation expected=%b state=%s issued=%d settled=%d nominated=%d tested=%d passed=%d depth=%d adjusted=%d graded=%d changed=%d gain=%d%n",
                    expected,trial.get("state"),measured.issued,measured.settled,measured.nominated,measured.judged,measured.passed,
                    measured.depth,measured.applied,measured.graded,measured.changed,measured.gain);
            assertEquals(expected,measured.used());
            if(expected){
                assertEquals("PROPOSED",trial.get("state"));
                assertNotNull(candidate);
                assertTrue(member(candidate.ast));
                assertEquals(0,candidate.position);
                assertEquals(1023L,candidate.inputs().get("positions"));
                assertEquals(List.of(10L,100L,1000L,4096L),candidate.inputs().get("windows"));
                assertNotEquals(nativePath.policyHash(),candidate.policyHash());
                assertTrue(FormulaMechanismR24.applicationInput(candidate));
                assertEquals(candidate.policyHash(),PolicySpecR27.parse(candidate.fullJson()).policyHash());
                assertTrue(FormulaDescriptionR24.windows(candidate.ast).contains(DETAIL));
                var gate=new BirthGateR27(f,c.split.trainTo).checkCandidate(candidate);
                assertTrue(gate.detail,gate.ok);
                proposed.add(candidate);
                entered.add(new SuccessiveHalvingR27.Candidate(candidate,c.selectTrace(candidate,1.),1.));
            }else{
                assertEquals("NO_CONDITIONAL_EFFECT",trial.get("state"));
                assertNull(candidate);
                assertEquals(0,measured.passed);
            }
            g.bind(proposed);
            assertEquals(expected?candidate.policyHash():null,trial.get("policy"));
            var selected=SuccessiveHalvingR27.run(entered,c.split,d);
            BoardProcessNoteR24.record(stats,0,d.datasetHash,selected);
            stats.put("generation",0L);stats.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(stats);
            String json=JsonR27.write(stats);
            String info=DiscoverySummaryR24.describe(0,d.datasetHash,json);
            assertTrue(info.contains("整盘迁移条件树 · 训练研究 1 条 · 形成候选 "+(expected?1:0)));
            assertTrue(info.contains("收到整盘反馈 "+measured.settled+" 次"));
            assertTrue(info.contains("改变至少一行三码 "+measured.changed+" 次"));
            assertTrue(info.contains("此处不计正式成绩"));
            return JsonR27.write(trial.get(BoardTreeNoteR24.KEY));
        }
    }
    @Test public void ordinaryAndConditionalLawsArePaidAndReadBackTogether(){
        run(BoardMotionTreeR24Test.changing(3481),true);
    }
    @Test public void repeatedGeometryDoesNotBuyAnUnchangedPolicyIdentity(){
        var d=ReplayDatasetR27.synthetic(1450,109,null);
        var x=d.draws.clone();
        for(int t=0;t<x.length;t++)x[t]=d.draws[0].clone();
        run(d.withDraws(x),false);
    }
}
