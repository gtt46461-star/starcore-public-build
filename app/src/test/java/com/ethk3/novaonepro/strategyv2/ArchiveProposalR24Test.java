package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.BranchTrialR24Test.*;

public final class ArchiveProposalR24Test {
    @Test public void acceptedEnvelopeUsesTheSameDepthNodeAndConstantCaps(){
        Node a=leaf("trans1");
        for(int i=0;i<5;i++)a=op("tanh",a);
        assertTrue(BirthGateR27.fitsR24(a,6));
        assertFalse(BirthGateR27.fitsR24(a,5));
        assertFalse(BirthGateR27.fitsR24(op("tanh",a),12));
        Node many=leaf("trans1");
        for(int i=0;i<5;i++)many=op("add",many,many);
        assertTrue(many.size()>BirthGateR27.MAX_NODES);
        assertFalse(BirthGateR27.fitsR24(many,6));
        Node constants=constant(.2);
        for(int i=0;i<4;i++)constants=op("add",constants,constants);
        assertTrue(constants.size()<BirthGateR27.MAX_NODES);
        assertFalse(BirthGateR27.fitsR24(constants,6));
        var ctx=new IdeaFamilyR27.Context();var p=signalParent(1);
        var saturated=p.withAst(a,p.meta);
        assertNull(MutationOpsR27.mutate(saturated,"M_GATE",new StatsR27.SplitMix(21),ctx,null));
        var rng=new StatsR27.SplitMix(54);int proposed=0;
        for(int n=0;n<120;n++)for(String edit:List.of("M_WRAP","M_GATE","M_SUBTREE")){
            PolicySpecR27 q=MutationOpsR27.mutate(p,edit,rng,ctx,null);
            if(q==null)continue;
            proposed++;
            assertTrue(BirthGateR27.fitsR24(q.ast,ctx.maxDepth));
            assertEquals(List.of(p.policyHash()),q.meta.parents);
        }
        assertTrue(proposed>160);
    }

    @Test public void archiveMixIsOnlyANominationAndNeedsAMeasuredCommonTrial(){
        try(FeatureCacheR27 f=new FeatureCacheR27(data(true));
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(f.data,null),null)){
            var a=signalParent(1,.6);var b=signalParent(2,.6);
            var ctx=new IdeaFamilyR27.Context();ctx.generation=1;
            ctx.archive=List.of(a,b);ctx.evaluation=c;
            var fam=new IdeaI11ComplementaryEnsembleR27();
            for(int i=0;i<50;i++){
                var generated=fam.propose(new StatsR27.SplitMix(i),ctx);
                assertFalse(generated.meta.operator.equals("F_STACK"));
                assertTrue(generated.meta.parents.isEmpty());
                assertTrue(BirthGateR27.fitsR24(generated.ast,ctx.maxDepth));
            }
            assertEquals(1,ctx.nominatedR24.size());
            assertEquals(Set.of(a.policyHash(),b.policyHash()),new HashSet<>(ctx.nominatedR24.get(0)));
            var eligible=ctx.nominatedR24;
            var budget=ResidualGrowthR24Test.budget();
            var good=BranchScheduleR24.attempt(true,ctx.archive,Collections.emptySet(),c,
                    1,47L,null,budget,eligible,6);
            assertNotNull(good);
            assertEquals(0,good.record.get("selectedI11Nomination"));
            var actual=BranchScheduleR24.proposed(good);
            assertNotNull(actual);assertTrue(BranchUpdateR24.complete(actual));
            assertEquals("REVIEW_AT_BIRTH_GATE",good.record.get("state"));
            assertEquals(Boolean.FALSE,good.record.get("qualification"));
            assertEquals(new HashSet<>(eligible.get(0)),new HashSet<>(actual.meta.parents));
            assertFalse(BranchScheduleR24.canStudy(a,b,1,3));
            assertNull(BranchScheduleR24.attempt(true,ctx.archive,Collections.emptySet(),c,1,47L,null,budget,eligible,3));
            assertNull(BranchScheduleR24.attempt(true,List.of(a),Collections.emptySet(),c,1,47L,null,budget,eligible,6));
            var tiny=new CreationBudgetR31(1,50,50);
            var no=BranchScheduleR24.attempt(true,ctx.archive,Collections.emptySet(),c,
                    1,47L,null,tiny,eligible,6);
            assertNull(BranchScheduleR24.proposed(no));
            assertEquals("DEFERRED_COMPARISON_BUDGET",no.record.get("state"));
            var forged=BranchScheduleR24.attempt(true,ctx.archive,Collections.emptySet(),c,
                    1,47L,null,tiny,List.of(List.of(a.policyHash(),a.policyHash()),
                    List.of(b.policyHash(),StatsR27.sha256("absent"))),6);
            assertEquals(-1,forged.record.get("selectedI11Nomination"));
        }
    }

    @Test public void noUnmeasuredBlendCanClaimTwoLiveParents(){
        var ctx=new IdeaFamilyR27.Context();ctx.generation=1;ctx.archive=List.of(signalParent(1),signalParent(2));
        var fam=new IdeaI11ComplementaryEnsembleR27();PolicySpecR27 draft=null;
        for(int i=0;i<100;i++){
            var candidate=fam.propose(new StatsR27.SplitMix(i),ctx);
            if(candidate.meta.operator.equals("F_STACK")){draft=candidate;break;}
        }
        assertNotNull(draft);
        var sink=new R27BirthGateTest.Recorder();
        try(FeatureCacheR27 f=new FeatureCacheR27(data(false));
            EvolutionLoopR27 l=new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,sink,()->3L)){
            l.addPendingForTest(draft);l.stepGate();
            assertEquals("REJECTED",l.pendingState(draft.policyHash()));
            assertTrue(sink.events.isEmpty());
        }
    }
}
