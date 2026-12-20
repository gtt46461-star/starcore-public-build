package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.ArrivalStudyR24.*;

@SuppressWarnings("unchecked")
public final class ArrivalStudyR24Test {
    static ReplayDatasetR27 late(int every,int seed){
        var data=change(seed,.055,.135);
        var time=CausalRowsR24Test.dataset(data.size(),-1,-1,Integer.MAX_VALUE);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        for(int i=0;i<time.size();i++){
            long at=time.openTimeR31[i];
            rows.add(new ReplayDatasetR27.Row(time.issues[i],time.ordinals[i],data.draws[i].clone(),at,
                    at+(every>0&&i%every==6?61000:500),ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void layoutRespondsToVisibilityWithoutDependingOnAHeldResult(){
        var a=ReceiptMatrixR24Test.mixed(1600,500,-1,2048);
        var b=ReceiptMatrixR24Test.mixed(1600,500,1086,2048);
        int[] u=cuts(a,50,1400);
        assertNotNull(u);assertArrayEquals(u,cuts(b,50,1400));
        assertEquals(50,u[0]);assertEquals(1400,u[4]);
        int[] counts=new int[4];
        for(int i=0;i<4;i++){
            assertTrue(u[i+1]>u[i]);
            for(int t=u[i];t<u[i+1];t++)if(a.causal.depth(t)>0)counts[i]++;
        }
        assertEquals(u[5],Arrays.stream(counts).sum());
        assertEquals(Math.min(512,u[5]/4),counts[3]);
        assertTrue(Math.abs(counts[1]-counts[2])<=1);
        assertNull(cuts(a,0,380));assertThrows(IllegalArgumentException.class,()->cuts(a,500,100));
    }
    @Test public void creditTracksDistinctEffectsAndCannotBeWonByIncreasingVolume(){
        var d=ReplayDatasetR27.synthetic(600,444,null);
        var p=new ReplayEvaluatorR27.Trace(600,0,600,1,1);
        var q=new ReplayEvaluatorR27.Trace(600,0,600,1,1);
        for(int t=0;t<600;t++){
            p.skipped[t]=q.skipped[t]=false;
            p.act[t]=q.act[t]=true;
            p.hit[t]=(byte)(t%4==0?1:0);q.hit[t]=(byte)(t%2==0?1:0);
            q.k3[t*3]=4;
            p.pActual[t]=.08;q.pActual[t]=.14;p.pHit[t]=.6;q.pHit[t]=.5;
        }
        var good=new ArrivalFitnessR24.Fold();var reverse=new ArrivalFitnessR24.Fold();
        for(int t=0;t<600;t++){
            good.add(p,q,d,t);reverse.add(q,p,d,t);
        }
        assertTrue(good.stronger());assertTrue(good.value()>0);assertFalse(reverse.stronger());
        var extra=new ArrivalFitnessR24.Fold();
        for(int t=0;t<600;t++){
            p.act[t]=t%2==0;q.hit[t]=p.hit[t];extra.add(p,q,d,t);
        }
        assertEquals(300,extra.added);assertTrue(extra.value()<0);assertFalse(extra.stronger());
    }
    @Test public void subgraphSearchRetainsClockIdentityAndRejectsRecursiveClocks(){
        var a=op("mul",leaf("crosscond",4),leaf("fdecay",2,32));
        var b=op("mul",leaf("trans2"),leaf("gap",3));
        var source=op("if",leaf("regime",128),constant(.1),a,b);
        var ideas=ArrivalGraphR24.designs(source,6);
        assertTrue(ideas.size()>=5&&ideas.size()<=ArrivalGraphR24.LIMIT);
        assertEquals(ideas.size(),new HashSet<>(ideas).size());
        assertTrue(ArrivalGraphR24.designs(source,2).isEmpty());
        for(var n:ideas){
            assertNotEquals(source,n);assertTrue(ArrivalPathR24.present(n));
            assertTrue(ArrivalGraphR24.designs(n,6).isEmpty());
            assertNull(rangeAndCausality(n));assertEquals(type(source),type(n));
        }
        assertFalse(MutationOpsR27.structural(CLOCK));assertTrue(MutationOpsR27.structural(OP));
    }
    @Test public void repeatedDelayWithoutMeritNeverFundsAnUpgrade(){
        var d=late(17,1636);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            assertTrue(ScoreCalendarR24.delayedTrain(c));
            var a=execute(c,base(3));
            var r=SuccessiveHalvingR27.run(Collections.singletonList(a),c.split);
            assertEquals("BRIER_WORSE_THAN_CONSTANT_0_30",a.retiredReason);
            assertTrue(new PolicyContrastR24(a.trace,c).net<0);
            assertNull(ConfidenceRepairR24.carry(question(c,r),c,1,BUILD));
        }
    }
    @Test public void delayedCohortReopensFromExactFailureAndCannotBuyConfirmation(){
        var d=late(71,279);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            assertTrue(ScoreCalendarR24.delayedTrain(c));
            var p=base(3);var a=execute(c,p);
            var r=SuccessiveHalvingR27.run(Collections.singletonList(a),c.split);
            var before=question(c,r);
            var stats=new LinkedHashMap<String,Object>();
            var previous=ConfidenceRepairR24.carry(before,c,1,BUILD);
            assertNotNull(String.valueOf(a.retiredReason),previous);
            stats.put(ConfidenceRepairR24.PREVIOUS,previous);
            var empty=new CreationBudgetR31(1,1,1);
            assertNull(propose(c,1,6,empty,stats));
            assertEquals("BUDGET_WAIT",read(stats,KEY).get("state"));
            var fund=budget();
            var s=propose(c,1,6,fund,stats);
            assertNotNull(String.valueOf(stats.get(KEY)),s);
            assertTrue(tracks(s)&&ArrivalPathR24.present(s.ast));
            long charged=fund.spentThisGeneration();assertTrue(charged>0);
            var again=reopened(stats);
            assertEquals(p.policyHash(),admitted(again,s,c,1,6,fund).policyHash());
            assertEquals(charged,fund.spentThisGeneration());
            assertNull(admitted(again,s,c,1,6,empty));
            var changed=reopened(stats);read(changed,KEY).put("child",p.policyHash());
            assertNull(admitted(changed,s,c,1,6,fund));
            var pending=record(c,s);
            measure(again,Collections.singletonList(pending),c);
            var v=read(again,PAIR);
            assertEquals(false,v.get("formal"));
            assertEquals(2,((List<?>)v.get("controls")).size());
            assertFalse((Boolean)v.get("passed"));
            assertNotNull(inspect(again,pending,c,1,6,fund));
            v.put("passed",true);
            invalid(()->inspect(again,pending,c,1,6,fund),"R24_ARRIVAL_BINDING");
        }
        var timely=late(0,279);
        try(var f=new FeatureCacheR27(timely);var c=new EvalContextR27(f,SplitR27.of(timely,null),null)){
            var b=budget();
            assertNull(propose(c,1,6,b,new LinkedHashMap<>()));
            assertEquals(0,b.spentThisGeneration());
        }
    }
}
